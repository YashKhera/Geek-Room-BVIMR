package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.AttendanceSummary
import com.example.data.ChapterDomain
import com.example.data.ChapterEvent
import com.example.data.ChapterRepository
import com.example.data.ChapterResource
import com.example.data.ContributionStatus
import com.example.data.EventAssignment
import com.example.data.EventStatus
import com.example.data.EventType
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MeetingType
import com.example.data.MemberContact
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.MemberReview
import com.example.data.MemberStatus
import com.example.data.MemberTier
import com.example.data.OwnProfile
import com.example.data.ProjectStatus
import com.example.data.ResourceCategory
import com.example.data.UiState
import com.example.data.attendanceSummaries
import com.example.data.buildMemberReview
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChapterDashboardStats(
    val totalMembers: Int = 0,
    val coreCount: Int = 0,
    val crewCount: Int = 0,
    val totalMeetings: Int = 0,
    val liveMeeting: Meeting? = null,
    val overallAttendancePercent: Int = 0,
    val myAttendancePercent: Int = 0,
    val activeEventsCount: Int = 0,
    val shippedProjectsCount: Int = 0,
    val totalProjectsCount: Int = 0
)

/** Firestore reports listener errors wrapped in a CancellationException; those are not cancellations. */
private fun Throwable.isPlainCancellation(): Boolean =
    this is CancellationException && generateSequence<Throwable>(this) { it.cause }.none { it is FirebaseFirestoreException }

/** Whether the signed-in user may use the app yet. */
sealed interface AccessState {
    data object Loading : AccessState
    data object Approved : AccessState
    data object Pending : AccessState

    /** Signed in without asking to join, for example to register for an event. */
    data object Guest : AccessState
    data object Removed : AccessState
    data class Error(val message: String) : AccessState
}

private sealed interface ProfileSetup {
    data object Running : ProfileSetup
    data object Done : ProfileSetup
    data class Failed(val message: String) : ProfileSetup
}

data class FeedbackMessage(
    val text: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterViewModel(
    private val repository: ChapterRepository,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableSharedFlow<FeedbackMessage>(extraBufferCapacity = 8)
    val feedback: SharedFlow<FeedbackMessage> = _feedback.asSharedFlow()

    private val retries = MutableSharedFlow<Unit>()

    /** Asks again for the lists that failed. The ones that loaded are left alone. */
    fun retryFailed() {
        viewModelScope.launch { retries.emit(Unit) }
    }

    private val profileSetup = MutableStateFlow<ProfileSetup>(ProfileSetup.Running)

    fun setUpProfile(requestToJoin: Boolean = false) {
        val user = firebaseUser ?: return
        profileSetup.value = ProfileSetup.Running
        viewModelScope.launch {
            repository.ensureMemberProfile(user, requestToJoin)
                .onSuccess { profileSetup.value = ProfileSetup.Done }
                .onFailure { error ->
                    profileSetup.value =
                        ProfileSetup.Failed(friendlyFirestoreMessage(error, "Could not set up your profile."))
                }
        }
    }

    val accessState: StateFlow<AccessState> = combine(
        repository.observeAdminDoc(currentUserId),
        repository.observeOwnProfile(currentUserId).catch { error ->
            if (error.isPlainCancellation()) throw error
            emit(OwnProfile(null, hasPendingWrites = false))
        },
        profileSetup
    ) { admin, own, setup ->
        // A profile this device has only just written may still be rejected by the server.
        val profile = own.profile?.takeIf { !own.hasPendingWrites || setup is ProfileSetup.Done }
        when {
            admin -> AccessState.Approved
            profile != null -> when {
                profile.statusEnum.hasAccess -> AccessState.Approved
                profile.statusEnum == MemberStatus.REMOVED -> AccessState.Removed
                else -> AccessState.Pending
            }
            setup is ProfileSetup.Failed -> AccessState.Error(setup.message)
            setup is ProfileSetup.Done && own.profile == null -> AccessState.Guest
            else -> AccessState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AccessState.Loading
    )

    val isAdmin: StateFlow<Boolean> = repository.observeAdminDoc(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(false)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = false
        )

    /** Includes pending and removed people; screens should use [membersState]. */
    private val allMembersState: StateFlow<UiState<List<MemberProfile>>> =
        repository.observeMembers(currentUserId).asUiState("members")

    val membersState: StateFlow<UiState<List<MemberProfile>>> = allMembersState
        .map { state ->
            if (state is UiState.Success) UiState.Success(state.data.filter { it.statusEnum.hasAccess }) else state
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val ownContact: StateFlow<MemberContact?> =
        repository.observeOwnContact(currentUserId)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = null
            )

    val adminContactsMap: StateFlow<Map<String, MemberContact>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllContactsForAdmin(currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .map { list -> list.associateBy { it.id.ifBlank { it.userId } } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyMap()
        )

    val memberReview: StateFlow<MemberReview> = combine(allMembersState, adminContactsMap) { state, contacts ->
        buildMemberReview((state as? UiState.Success)?.data.orEmpty(), contacts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = MemberReview()
    )

    val meetingsState: StateFlow<UiState<List<Meeting>>> =
        repository.observeMeetings(currentUserId).asUiState("meetings")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId).asUiState("attendance")

    val eventsState: StateFlow<UiState<List<ChapterEvent>>> =
        repository.observeEvents(currentUserId).asUiState("events")

    val assignmentsState: StateFlow<UiState<List<EventAssignment>>> =
        repository.observeAssignments(currentUserId).asUiState("event assignments")

    val projectsState: StateFlow<UiState<List<MemberProject>>> =
        repository.observeProjects(currentUserId).asUiState("projects")

    val resourcesState: StateFlow<UiState<List<ChapterResource>>> =
        repository.observeResources(currentUserId).asUiState("resources")

    val currentMember: StateFlow<MemberProfile?> = allMembersState
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull { it.id == currentUserId || it.userId == currentUserId }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = null
        )

    /** Domain this user leads, or blank. */
    val leadDomain: StateFlow<String> = currentMember
        .map { member -> member?.leadDomain?.takeIf { member.statusEnum == MemberStatus.ACTIVE }.orEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ""
        )

    /** Check-in codes by meeting ID: all for admins, their own domain's for leads, none for others. */
    val meetingCodes: StateFlow<Map<String, String>> = combine(isAdmin, leadDomain) { admin, domain ->
        when {
            admin -> repository.observeMeetingCodes(currentUserId, leadDomain = null)
            domain.isNotBlank() -> repository.observeMeetingCodes(currentUserId, domain)
            else -> flowOf(emptyMap())
        }
    }
        .flatMapLatest { codes ->
            codes.catch { error ->
                if (error.isPlainCancellation()) throw error
                emit(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyMap()
        )

    val dashboardStats: StateFlow<ChapterDashboardStats> = combine(
        membersState,
        meetingsState,
        attendanceState,
        eventsState,
        projectsState
    ) { mState, mtgState, attState, evtState, projState ->
        val members = (mState as? UiState.Success)?.data.orEmpty()
        val meetings = (mtgState as? UiState.Success)?.data.orEmpty()
        val attendance = (attState as? UiState.Success)?.data.orEmpty()
        val events = (evtState as? UiState.Success)?.data.orEmpty()
        val projects = (projState as? UiState.Success)?.data.orEmpty()

        val activeMembers = members.filter { it.statusEnum == MemberStatus.ACTIVE }
        val summaries = attendanceSummaries(activeMembers, meetings, attendance)
        val overallPct = summaries.values.fold(AttendanceSummary()) { sum, next -> sum + next }.percent ?: 0
        val myPct = summaries[currentUserId]?.percent ?: 0

        ChapterDashboardStats(
            totalMembers = members.size,
            coreCount = activeMembers.count { it.tierEnum == MemberTier.CORE },
            crewCount = activeMembers.count { it.tierEnum == MemberTier.CREW },
            totalMeetings = meetings.size,
            liveMeeting = meetings.firstOrNull { it.statusEnum == MeetingStatus.LIVE },
            overallAttendancePercent = overallPct,
            myAttendancePercent = myPct,
            activeEventsCount = events.count { it.statusEnum != EventStatus.COMPLETED },
            shippedProjectsCount = projects.count { it.statusEnum == ProjectStatus.SHIPPED },
            totalProjectsCount = projects.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ChapterDashboardStats()
    )

    // Kept below the flows it uses: property initialisers run top to bottom.
    init {
        setUpProfile()
        viewModelScope.launch {
            isAdmin.first { it }
            repository.moveLegacyMeetingCodes()
        }
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .retryWhen { error, _ ->
                if (error.isPlainCancellation()) return@retryWhen false
                val rootError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull() ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load $label.")))
                retries.first()
                emit(UiState.Loading)
                true
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun memberName(id: String): String =
        (allMembersState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }?.displayName ?: "a member"

    private fun meetingTitle(id: String): String =
        (meetingsState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }?.title ?: "a meeting"

    /** [log] is what the admin activity log records once the change is saved. */
    private fun launchMutation(successText: String, log: String? = null, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val res = block()
                res.onSuccess {
                    _feedback.emit(FeedbackMessage(successText, isError = false))
                    if (log != null) repository.logActivity(currentMember.value?.displayName.orEmpty(), log)
                }.onFailure { err ->
                    _feedback.emit(
                        FeedbackMessage(
                            friendlyFirestoreMessage(err, "Action failed. Please try again."),
                            isError = true
                        )
                    )
                }
            } finally {
                _busy.value = false
            }
        }
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------
    fun updateOwnProfile(
        displayName: String,
        domain: ChapterDomain,
        yearBranch: String,
        bio: String,
        githubUrl: String,
        linkedinUrl: String,
        discordHandle: String,
        skillsText: String,
        phone: String,
        email: String,
        alumniNote: String,
        onDone: () -> Unit = {}
    ) {
        val skills = skillsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        launchMutation("Profile saved!") {
            repository.updateOwnProfile(
                displayName, domain, yearBranch, bio, githubUrl, linkedinUrl, discordHandle, skills, phone, email, alumniNote
            ).also { if (it.isSuccess) onDone() }
        }
    }

    fun saveMemberByAdmin(
        existingId: String?,
        displayName: String,
        tier: MemberTier,
        chapterRole: String,
        domain: ChapterDomain,
        status: MemberStatus,
        yearBranch: String,
        bio: String,
        githubUrl: String,
        linkedinUrl: String,
        discordHandle: String,
        skillsText: String,
        email: String,
        phone: String,
        leadDomain: String,
        onDone: () -> Unit = {}
    ) {
        val skills = skillsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        launchMutation(
            if (existingId.isNullOrBlank()) "Member added to roster." else "Member updated.",
            log = "${if (existingId.isNullOrBlank()) "Added" else "Edited"} member $displayName (${tier.label}, $chapterRole)"
        ) {
            repository.saveMemberByAdmin(
                existingId, displayName, tier, chapterRole, domain, status,
                yearBranch, bio, githubUrl, linkedinUrl, discordHandle, skills, email, phone, leadDomain
            ).also { if (it.isSuccess) onDone() }
        }
    }

    fun removeMember(memberId: String) = launchMutation("Member removed.", log = "Removed ${memberName(memberId)}") {
        repository.removeMember(memberId)
    }

    /** Approves a join request or restores a removed member, linking a roster entry if given. */
    fun approveMember(memberId: String, rosterId: String? = null) = launchMutation(
        "Member approved!", log = "Approved ${memberName(memberId)}"
    ) {
        if (rosterId == null) repository.approveMember(memberId)
        else repository.linkRosterEntry(rosterId, memberId)
    }

    fun linkRosterEntry(rosterId: String, memberId: String) = launchMutation(
        "Profiles linked!", log = "Linked a roster entry to ${memberName(memberId)}"
    ) {
        repository.linkRosterEntry(rosterId, memberId)
    }

    fun saveMeeting(
        existingId: String?,
        title: String,
        agenda: String,
        dateLabel: String,
        venue: String,
        type: MeetingType,
        checkInCode: String,
        status: MeetingStatus,
        startsAt: Timestamp?,
        domain: String,
        onDone: () -> Unit = {}
    ) = launchMutation(
        if (existingId.isNullOrBlank()) "Meeting scheduled!" else "Meeting updated!",
        log = "${if (existingId.isNullOrBlank()) "Scheduled" else "Edited"} meeting $title"
    ) {
        repository.saveMeeting(existingId, title, agenda, dateLabel, venue, type, checkInCode, status, startsAt, domain)
            .also { if (it.isSuccess) onDone() }
    }

    fun updateMeetingStatus(meetingId: String, status: MeetingStatus) =
        launchMutation(
            "Meeting is now ${status.label}.", log = "Set ${meetingTitle(meetingId)} to ${status.label}"
        ) {
            repository.updateMeetingStatus(meetingId, status)
        }

    fun deleteMeeting(meetingId: String) = launchMutation(
        "Meeting deleted.", log = "Deleted meeting ${meetingTitle(meetingId)}"
    ) {
        repository.deleteMeeting(meetingId)
    }

    /** Quiet unless it fails: this runs every half minute while the QR is on screen. */
    suspend fun rotateMeetingCode(meeting: Meeting) {
        repository.rotateMeetingCode(meeting).onFailure { error ->
            _feedback.emit(FeedbackMessage(friendlyFirestoreMessage(error, "Could not refresh the code."), isError = true))
        }
    }

    fun checkInWithCode(meeting: Meeting, enteredCode: String, onDone: () -> Unit = {}) {
        val memberName = currentMember.value?.displayName
            ?: firebaseUser?.displayName
            ?: firebaseUser?.email?.substringBefore("@")
            ?: "Geek Member"
        val memberDomain = currentMember.value?.domain ?: ChapterDomain.WEB_DEV.name
        launchMutation("Checked in to ${meeting.title}!") {
            repository.checkInWithCode(meeting, enteredCode, memberName, memberDomain)
                .also { if (it.isSuccess) onDone() }
        }
    }

    fun markAttendanceByAdmin(meeting: Meeting, member: MemberProfile, status: AttendanceStatus) =
        launchMutation(
            "${member.displayName} marked ${status.label}.",
            log = "Marked ${member.displayName} ${status.label} at ${meeting.title}"
        ) {
            repository.markAttendanceByAdmin(meeting, member, status)
        }

    fun saveEvent(
        existingId: String?,
        title: String,
        subtitle: String,
        description: String,
        dateLabel: String,
        venue: String,
        type: EventType,
        status: EventStatus,
        leadUid: String,
        leadName: String,
        progressPercent: Int,
        startsAt: Timestamp?,
        registrationOpen: Boolean,
        onDone: () -> Unit = {}
    ) = launchMutation(
        if (existingId.isNullOrBlank()) "Event created!" else "Event updated!",
        log = "${if (existingId.isNullOrBlank()) "Created" else "Edited"} event $title"
    ) {
        repository.saveEvent(
            existingId, title, subtitle, description, dateLabel, venue,
            type, status, leadUid, leadName, progressPercent, startsAt, registrationOpen
        ).also { if (it.isSuccess) onDone() }
    }

    fun deleteEvent(eventId: String) = launchMutation("Event deleted.", log = "Deleted an event") {
        repository.deleteEvent(eventId)
    }

    fun saveAssignment(
        existingId: String?,
        event: ChapterEvent,
        member: MemberProfile,
        roleTitle: String,
        taskDescription: String,
        status: ContributionStatus,
        domain: String,
        dueAt: Timestamp?,
        onDone: () -> Unit = {}
    ) = launchMutation(
        if (existingId.isNullOrBlank()) "Role mapped to ${member.displayName}!" else "Role mapping updated!",
        log = "Gave ${member.displayName} the role $roleTitle for ${event.title}"
    ) {
        repository.saveAssignment(existingId, event, member, roleTitle, taskDescription, status, domain, dueAt)
            .also { if (it.isSuccess) onDone() }
    }

    fun updateOwnAssignmentTask(
        assignmentId: String,
        taskDescription: String,
        status: ContributionStatus,
        onDone: () -> Unit = {}
    ) = launchMutation("Task progress updated!") {
        repository.updateOwnAssignmentTask(assignmentId, taskDescription, status)
            .also { if (it.isSuccess) onDone() }
    }

    fun deleteAssignment(assignmentId: String) = launchMutation("Role mapping removed.", log = "Removed an event role") {
        repository.deleteAssignment(assignmentId)
    }

    fun saveProject(
        existingId: String?,
        title: String,
        summary: String,
        techStackText: String,
        repoUrl: String,
        demoUrl: String,
        status: ProjectStatus,
        featured: Boolean,
        collaboratorUids: List<String>,
        lookingForTeammates: Boolean,
        teammateNote: String,
        onDone: () -> Unit = {}
    ) {
        val ownerName = currentMember.value?.displayName
            ?: firebaseUser?.displayName
            ?: "Geek Member"
        val stack = techStackText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        launchMutation(if (existingId.isNullOrBlank()) "Project published!" else "Project updated!") {
            repository.saveProject(
                existingId, ownerName, title, summary, stack, repoUrl, demoUrl, status, featured, isAdmin.value,
                collaboratorUids, lookingForTeammates, teammateNote
            ).also { if (it.isSuccess) onDone() }
        }
    }

    fun toggleProjectFeatured(project: MemberProject) = launchMutation(
        if (!project.featured) "Project featured!" else "Removed from featured."
    ) {
        repository.toggleProjectFeatured(project.id, !project.featured)
    }

    fun deleteProject(projectId: String) = launchMutation("Project deleted.") {
        repository.deleteProject(projectId)
    }

    fun saveResource(
        existingId: String?,
        title: String,
        category: ResourceCategory,
        url: String,
        summary: String,
        onDone: () -> Unit = {}
    ) = launchMutation(
        if (existingId.isNullOrBlank()) "Resource added!" else "Resource updated!",
        log = "${if (existingId.isNullOrBlank()) "Added" else "Edited"} resource $title"
    ) {
        repository.saveResource(existingId, title, category, url, summary)
            .also { if (it.isSuccess) onDone() }
    }

    fun deleteResource(resourceId: String) = launchMutation("Resource deleted.", log = "Deleted a resource") {
        repository.deleteResource(resourceId)
    }

    fun initializeStarterChapterData() {
        val adminName = currentMember.value?.displayName
            ?: firebaseUser?.displayName
            ?: "Chapter Lead"
        launchMutation("Starter meeting, event & brand resources added!") {
            repository.initializeStarterChapterData(adminName)
        }
    }

    private companion object {
        const val TAG = "ChapterVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
