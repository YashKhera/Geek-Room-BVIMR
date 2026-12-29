package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.ChapterEvent
import com.example.data.ChapterRepository
import com.example.data.CommunityRepository
import com.example.data.EventFeedback
import com.example.data.EventRegistration
import com.example.data.FinanceEntry
import com.example.data.FinanceKind
import com.example.data.GalleryItem
import com.example.data.HandoverChoice
import com.example.data.Meeting
import com.example.data.MemberProfile
import com.example.data.QrPayload
import com.example.data.Rsvp
import com.example.data.RsvpResponse
import com.example.data.UiState
import com.example.data.friendlyFirestoreMessage
import com.example.data.parseQr
import com.example.data.parseRupees
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything beyond the core roster, meetings, events and projects. Also used by guests. */
class CommunityViewModel(
    private val chapter: ChapterRepository,
    private val repository: CommunityRepository,
    val user: FirebaseUser
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableSharedFlow<FeedbackMessage>(extraBufferCapacity = 8)
    val feedback: SharedFlow<FeedbackMessage> = _feedback.asSharedFlow()

    /** Set by the app shell once the member's profile has loaded. */
    var memberName: String = ""
    private val myName: String
        get() = memberName.ifBlank { user.displayName.orEmpty() }.trim().take(80).ifBlank { "Geek Member" }

    private val retries = MutableSharedFlow<Unit>()

    /** Asks again for the lists that failed. The ones that loaded are left alone. */
    fun retryFailed() {
        viewModelScope.launch { retries.emit(Unit) }
    }

    /** The repository ends a list after reporting an error, so starting it again is the retry. */
    private fun <T> Flow<UiState<List<T>>>.retrying(): Flow<UiState<List<T>>> = flow {
        while (true) {
            emitAll(this@retrying)
            retries.first()
        }
    }

    private fun <T> Flow<UiState<List<T>>>.shared(): StateFlow<UiState<List<T>>> =
        retrying().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcements = repository.announcements().shared()
    val openEvents = repository.openEvents().shared()
    val ownRegistrations = repository.ownRegistrations().shared()
    val ownFeedback = repository.ownFeedback().shared()
    val activity = repository.activity().shared()
    val admins = repository.admins().shared()
    val gallery = repository.gallery().shared()
    val coreTeams = repository.coreTeams().shared()

    // Per-item lists: call inside remember(id) { } so recomposition does not restart them.
    fun rsvps(meetingId: String): Flow<UiState<List<Rsvp>>> = repository.rsvps(meetingId).retrying()
    fun registrations(eventId: String): Flow<UiState<List<EventRegistration>>> = repository.registrations(eventId).retrying()
    fun feedbackFor(eventId: String): Flow<UiState<List<EventFeedback>>> = repository.feedback(eventId).retrying()
    fun finance(eventId: String): Flow<UiState<List<FinanceEntry>>> = repository.finance(eventId).retrying()

    private fun <T> run(
        success: (T) -> String,
        log: String? = null,
        onDone: () -> Unit = {},
        block: suspend () -> Result<T>
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                    .onSuccess {
                        onDone()
                        _feedback.emit(FeedbackMessage(success(it)))
                        if (log != null) chapter.logActivity(myName, log)
                    }
                    .onFailure {
                        _feedback.emit(
                            FeedbackMessage(friendlyFirestoreMessage(it, "That did not work. Please try again."), true)
                        )
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun showError(message: String) {
        _feedback.tryEmit(FeedbackMessage(message, isError = true))
    }

    fun saveAnnouncement(
        existing: Announcement?, title: String, body: String, domain: String, pinned: Boolean, onDone: () -> Unit
    ) = run<Unit>(
        { if (existing == null) "Announcement posted!" else "Announcement updated!" },
        log = "${if (existing == null) "Posted" else "Edited"} announcement ${title.trim()}",
        onDone = onDone
    ) { repository.saveAnnouncement(existing?.id, title, body, domain, pinned, myName) }

    fun deleteAnnouncement(item: Announcement) =
        run<Unit>({ "Announcement deleted." }, log = "Deleted announcement ${item.title}") {
            repository.delete("announcements", item.id)
        }

    fun saveMinutes(meeting: Meeting, minutes: String, onDone: () -> Unit) =
        run<Unit>({ "Minutes saved!" }, log = "Edited minutes of ${meeting.title}", onDone = onDone) {
            repository.saveMinutes(meeting.id, minutes)
        }

    fun setRsvp(meetingId: String, response: RsvpResponse) =
        run<Unit>({ "RSVP saved: ${response.label}" }) { repository.setRsvp(meetingId, myName, response) }

    fun register(event: ChapterEvent, name: String, phone: String, college: String, onDone: () -> Unit) =
        run<Unit>({ "You're registered for ${event.title}!" }, onDone = onDone) {
            repository.register(event, name, phone, college)
        }

    fun cancelRegistration(registration: EventRegistration) =
        run<Unit>({ "Registration cancelled." }) { repository.delete("registrations", registration.id) }

    /** Answers [onResult] instead of the message bar, because the entry desk keeps each result on screen. */
    fun admitScannedPass(event: ChapterEvent, scanned: String, onResult: (FeedbackMessage) -> Unit) {
        val pass = parseQr(scanned) as? QrPayload.Pass
        if (pass == null) {
            onResult(FeedbackMessage("That is not an event pass.", isError = true))
            return
        }
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.admit(event.id, pass)
                    .onSuccess { onResult(FeedbackMessage("$it is checked in.")) }
                    .onFailure {
                        onResult(FeedbackMessage(friendlyFirestoreMessage(it, "That did not work. Please try again."), true))
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun setAdmitted(registration: EventRegistration, checkedIn: Boolean) =
        run<Unit>({ if (checkedIn) "${registration.name} is checked in." else "Check-in undone." }) {
            repository.setAdmitted(registration.id, checkedIn)
        }

    fun saveFeedback(eventId: String, rating: Int, comment: String, onDone: () -> Unit) =
        run<Unit>({ "Thanks for the feedback!" }, onDone = onDone) { repository.saveFeedback(eventId, rating, comment) }

    fun addFinanceEntry(event: ChapterEvent, kind: FinanceKind, title: String, amount: String, onDone: () -> Unit) {
        val paise = parseRupees(amount)
        if (paise == null) {
            showError("Enter an amount like 1250 or 1250.50.")
            return
        }
        run<Unit>(
            { "${kind.label} added." },
            log = "Added ${kind.label.lowercase()} \"${title.trim()}\" of ₹${amount.trim()} to ${event.title}",
            onDone = onDone
        ) { repository.addFinanceEntry(event.id, kind, title, paise, myName) }
    }

    fun deleteFinanceEntry(event: ChapterEvent, entry: FinanceEntry) =
        run<Unit>(
            { "Entry deleted." },
            log = "Deleted ${entry.kindEnum.label.lowercase()} \"${entry.title}\" from ${event.title}"
        ) { repository.delete("finance_entries", entry.id) }

    fun addGalleryItem(title: String, url: String, eventTitle: String, onDone: () -> Unit) =
        run<Unit>({ "Added to the gallery!" }, onDone = onDone) {
            repository.addGalleryItem(title, url, eventTitle, myName)
        }

    fun deleteGalleryItem(item: GalleryItem) =
        run<Unit>({ "Removed from the gallery." }) { repository.delete("gallery", item.id) }

    fun addAdmin(member: MemberProfile, email: String) =
        run<Unit>({ "${member.displayName} is now an admin." }, log = "Made ${member.displayName} an admin") {
            repository.addAdmin(member, email)
        }

    fun removeAdmin(uid: String, name: String) =
        run<Unit>({ "$name is no longer an admin." }, log = "Removed $name as admin") { repository.removeAdmin(uid) }

    fun handOver(label: String, coreTeam: List<MemberProfile>, choices: Map<String, HandoverChoice>, onDone: () -> Unit) =
        run<Unit>({ "Handover complete!" }, log = "Handed over core team ${label.trim()}", onDone = onDone) {
            repository.handOver(label, coreTeam, choices)
        }
}
