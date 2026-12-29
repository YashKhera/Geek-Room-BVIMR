package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/** Announcements, RSVPs, event registration, money, gallery and the other chapter tools. */
class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun user(): FirebaseUser =
        auth.currentUser ?: throw IllegalStateException("Please sign in again.")

    // ------------------------------------------------------------------
    // Streams. Each one costs reads only while a screen is showing it.
    // ------------------------------------------------------------------
    private inline fun <reified T : Any> Query.asState(): Flow<UiState<List<T>>> =
        snapshots()
            .map<_, UiState<List<T>>> {
                UiState.Success(it.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
            .onStart { emit(UiState.Loading) }
            .catch { error ->
                val firestoreError = generateSequence<Throwable>(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException }
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error, "Could not load this list.")))
            }

    fun announcements(): Flow<UiState<List<Announcement>>> =
        db.collection("announcements").orderBy("createdAt", Query.Direction.DESCENDING).limit(50).asState()

    fun rsvps(meetingId: String): Flow<UiState<List<Rsvp>>> =
        db.collection("rsvps").whereEqualTo("meetingId", meetingId).asState()

    fun openEvents(): Flow<UiState<List<ChapterEvent>>> =
        db.collection("events").whereEqualTo("registrationOpen", true).asState<ChapterEvent>().map { state ->
            if (state is UiState.Success) UiState.Success(state.data.filter { it.statusEnum != EventStatus.COMPLETED }) else state
        }

    fun ownRegistrations(): Flow<UiState<List<EventRegistration>>> =
        db.collection("registrations").whereEqualTo("uid", user().uid).asState()

    fun registrations(eventId: String): Flow<UiState<List<EventRegistration>>> =
        db.collection("registrations").whereEqualTo("eventId", eventId).asState()

    fun ownFeedback(): Flow<UiState<List<EventFeedback>>> =
        db.collection("event_feedback").whereEqualTo("uid", user().uid).asState()

    fun feedback(eventId: String): Flow<UiState<List<EventFeedback>>> =
        db.collection("event_feedback").whereEqualTo("eventId", eventId).asState()

    fun finance(eventId: String): Flow<UiState<List<FinanceEntry>>> =
        db.collection("finance_entries").whereEqualTo("eventId", eventId).asState()

    fun activity(): Flow<UiState<List<ActivityEntry>>> =
        db.collection("activity_log").orderBy("createdAt", Query.Direction.DESCENDING).limit(100).asState()

    fun admins(): Flow<UiState<List<AdminRecord>>> = db.collection("admins").asState()

    fun gallery(): Flow<UiState<List<GalleryItem>>> =
        db.collection("gallery").orderBy("createdAt", Query.Direction.DESCENDING).limit(100).asState()

    fun coreTeams(): Flow<UiState<List<CoreTeamRecord>>> =
        db.collection("core_teams").orderBy("createdAt", Query.Direction.DESCENDING).asState()

    // ------------------------------------------------------------------
    // Announcements, minutes and RSVPs
    // ------------------------------------------------------------------
    suspend fun saveAnnouncement(
        existingId: String?,
        title: String,
        body: String,
        domain: String,
        pinned: Boolean,
        authorName: String
    ): Result<Unit> = mutate(OperationType.WRITE, "announcements/${existingId ?: "new"}") {
        val cleanTitle = title.trim().take(100)
        val cleanBody = body.trim().take(1000)
        require(cleanTitle.length >= 2 && cleanBody.length >= 2) { "Add a title and a message." }
        val fields = mapOf(
            "title" to cleanTitle,
            "body" to cleanBody,
            "domain" to domain,
            "pinned" to pinned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val announcements = db.collection("announcements")
        if (existingId == null) {
            announcements.document().set(
                fields + mapOf(
                    "createdByUid" to user().uid,
                    "createdByName" to authorName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            announcements.document(existingId).update(fields).await()
        }
    }

    suspend fun delete(collection: String, id: String): Result<Unit> =
        mutate(OperationType.DELETE, "$collection/$id") {
            user()
            db.collection(collection).document(id).delete().await()
        }

    suspend fun saveMinutes(meetingId: String, minutes: String): Result<Unit> =
        mutate(OperationType.UPDATE, "meetings/$meetingId") {
            user()
            db.collection("meetings").document(meetingId).update(
                mapOf("minutes" to minutes.trim().take(4000), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun setRsvp(meetingId: String, memberName: String, response: RsvpResponse): Result<Unit> {
        val uid = auth.currentUser?.uid.orEmpty()
        return mutate(OperationType.WRITE, "rsvps/${meetingId}_$uid") {
            db.collection("rsvps").document("${meetingId}_${user().uid}").set(
                mapOf(
                    "meetingId" to meetingId,
                    "memberUid" to user().uid,
                    "memberName" to memberName,
                    "response" to response.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // ------------------------------------------------------------------
    // Event registration, entry and feedback
    // ------------------------------------------------------------------
    suspend fun register(event: ChapterEvent, name: String, phone: String, college: String): Result<Unit> =
        mutate(OperationType.CREATE, "registrations/${event.id}") {
            val user = user()
            val cleanName = name.trim().take(80)
            val cleanCollege = college.trim().take(100)
            require(cleanName.length >= 2) { "Enter your full name." }
            require(cleanCollege.length >= 2) { "Enter your college and course." }
            db.collection("registrations").document("${event.id}_${user.uid}").set(
                mapOf(
                    "eventId" to event.id,
                    "eventTitle" to event.title,
                    "eventDateLabel" to event.eventDateLabel,
                    "uid" to user.uid,
                    "name" to cleanName,
                    "email" to user.email.orEmpty(),
                    "phone" to phone.trim().take(30),
                    "college" to cleanCollege,
                    "passToken" to newPassToken(),
                    "checkedIn" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    /** Admits the holder of a scanned pass once, and returns their name. */
    suspend fun admit(eventId: String, pass: QrPayload.Pass): Result<String> =
        mutate(OperationType.UPDATE, "registrations/${pass.registrationId}") {
            user()
            val ref = db.collection("registrations").document(pass.registrationId)
            db.runTransaction { tx ->
                val registration = tx.get(ref).toObject(EventRegistration::class.java)
                val problem = when {
                    registration == null || registration.passToken != pass.token -> "This pass is not valid."
                    registration.eventId != eventId -> "This pass is for ${registration.eventTitle}."
                    registration.checkedIn -> "${registration.name} is already checked in."
                    else -> null
                }
                if (problem == null) {
                    tx.update(ref, mapOf("checkedIn" to true, "updatedAt" to FieldValue.serverTimestamp()))
                }
                problem to registration?.name.orEmpty()
            }.await().let { (problem, name) ->
                check(problem == null) { problem.orEmpty() }
                name
            }
        }

    suspend fun setAdmitted(registrationId: String, checkedIn: Boolean): Result<Unit> =
        mutate(OperationType.UPDATE, "registrations/$registrationId") {
            user()
            db.collection("registrations").document(registrationId).update(
                mapOf("checkedIn" to checkedIn, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun saveFeedback(eventId: String, rating: Int, comment: String): Result<Unit> =
        mutate(OperationType.WRITE, "event_feedback/$eventId") {
            require(rating in 1..5) { "Choose a rating from 1 to 5." }
            val uid = user().uid
            db.collection("event_feedback").document("${eventId}_$uid").set(
                mapOf(
                    "eventId" to eventId,
                    "uid" to uid,
                    "rating" to rating,
                    "comment" to comment.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // ------------------------------------------------------------------
    // Money, gallery, admins and handover
    // ------------------------------------------------------------------
    suspend fun addFinanceEntry(
        eventId: String,
        kind: FinanceKind,
        title: String,
        amountPaise: Long,
        authorName: String
    ): Result<Unit> = mutate(OperationType.CREATE, "finance_entries") {
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.length >= 2) { "Say what this amount is for." }
        db.collection("finance_entries").document().set(
            mapOf(
                "eventId" to eventId,
                "kind" to kind.name,
                "title" to cleanTitle,
                "amountPaise" to amountPaise,
                "createdByUid" to user().uid,
                "createdByName" to authorName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun addGalleryItem(title: String, url: String, eventTitle: String, authorName: String): Result<Unit> =
        mutate(OperationType.CREATE, "gallery") {
            val cleanTitle = title.trim().take(100)
            val cleanUrl = url.trim()
            require(cleanTitle.length >= 2) { "Add a title." }
            require(cleanUrl.startsWith("https://") && cleanUrl.length in 10..500) { "The link must start with https://" }
            db.collection("gallery").document().set(
                mapOf(
                    "title" to cleanTitle,
                    "url" to cleanUrl,
                    "eventTitle" to eventTitle.take(100),
                    "addedByUid" to user().uid,
                    "addedByName" to authorName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun addAdmin(member: MemberProfile, email: String): Result<Unit> =
        mutate(OperationType.CREATE, "admins/${member.id}") {
            user()
            require(!isRosterOnlyId(member.id)) { "${member.displayName} has to sign in to the app first." }
            require(email.trim().length >= 3) { "There is no email on file for ${member.displayName}." }
            db.collection("admins").document(member.id).set(
                mapOf(
                    "email" to email.trim().take(180),
                    "label" to member.chapterRole.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun removeAdmin(uid: String): Result<Unit> = mutate(OperationType.DELETE, "admins/$uid") {
        require(uid != user().uid) { "You cannot remove your own admin access." }
        db.collection("admins").document(uid).delete().await()
    }

    /** Saves the outgoing core team to history and moves everyone in one step. */
    suspend fun handOver(
        label: String,
        coreTeam: List<MemberProfile>,
        choices: Map<String, HandoverChoice>
    ): Result<Unit> = mutate(OperationType.WRITE, "core_teams") {
        val uid = user().uid
        val cleanLabel = label.trim().take(40)
        require(cleanLabel.length >= 2) { "Name the outgoing team, for example 2026-27." }
        require(coreTeam.isNotEmpty()) { "There is no core team to hand over." }
        require((choices[uid] ?: HandoverChoice.STAY) == HandoverChoice.STAY) {
            "You cannot hand over your own place. Ask another admin to do it."
        }
        val batch = db.batch()
        batch.set(
            db.collection("core_teams").document(),
            mapOf(
                "label" to cleanLabel,
                "team" to coreTeam.map { "${it.displayName}, ${it.chapterRole}" }.take(100),
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        coreTeam.forEach { member ->
            val choice = choices[member.id] ?: HandoverChoice.STAY
            if (choice == HandoverChoice.STAY) return@forEach
            val alumni = choice == HandoverChoice.ALUMNI
            batch.update(
                db.collection("members").document(member.id),
                mapOf(
                    "tier" to MemberTier.MEMBER.name,
                    "chapterRole" to if (alumni) "Alumni" else DEFAULT_CHAPTER_ROLE,
                    "status" to if (alumni) MemberStatus.ALUMNI.name else member.statusEnum.name,
                    "leadDomain" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("admins").document(member.id))
        }
        batch.commit().await()
    }

    // ------------------------------------------------------------------
    // One-off reads for background reminders
    // ------------------------------------------------------------------
    suspend fun announcementsSince(since: Timestamp): List<Announcement> =
        db.collection("announcements").whereGreaterThan("createdAt", since).get().await()
            .toObjects(Announcement::class.java)

    suspend fun meetingsBetween(from: Timestamp, to: Timestamp): List<Meeting> =
        db.collection("meetings").whereGreaterThan("startsAt", from).whereLessThan("startsAt", to).get().await()
            .toObjects(Meeting::class.java)

    suspend fun openTasks(uid: String): List<EventAssignment> =
        db.collection("event_assignments")
            .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
            .whereEqualTo("memberUid", uid)
            .whereIn("contributionStatus", listOf(ContributionStatus.ASSIGNED.name, ContributionStatus.IN_PROGRESS.name))
            .get().await()
            .toObjects(EventAssignment::class.java)

    private suspend inline fun <T> mutate(
        operationType: OperationType,
        path: String,
        crossinline block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, operationType, path)
        Result.failure(e)
    }

    private companion object {
        val random = SecureRandom()
        const val TOKEN_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        fun newPassToken(): String = (1..24).map { TOKEN_CHARS[random.nextInt(TOKEN_CHARS.length)] }.joinToString("")
    }
}
