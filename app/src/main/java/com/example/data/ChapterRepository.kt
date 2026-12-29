package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

data class OwnProfile(val profile: MemberProfile?, val hasPendingWrites: Boolean)

class ChapterRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing Geek Room BVIMR data.")

    private fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logStreamErrors(operation: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, operation, path)
            }
            throw error
        }

    // ------------------------------------------------------------------
    // Real-Time Snapshot Streams (all aligned with firestore.rules filters)
    // ------------------------------------------------------------------
    fun observeMembers(uid: String): Flow<List<MemberProfile>> = flow {
        val path = "members"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<MemberProfile> { it.tierEnum.ordinal }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    /** The signed-in user's own profile, readable even before an admin approves them. */
    fun observeOwnProfile(uid: String): Flow<OwnProfile> = flow {
        emitAll(
            db.collection("members").document(uid)
                .snapshots()
                .map { snap ->
                    OwnProfile(
                        profile = if (snap.exists()) {
                            snap.toObject(MemberProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null,
                        hasPendingWrites = snap.metadata.hasPendingWrites()
                    )
                }
                .logStreamErrors(OperationType.GET, "members/$uid", uid)
        )
    }

    /** All codes for admins; a domain lead passes [leadDomain] and gets their own domain's. */
    fun observeMeetingCodes(uid: String, leadDomain: String?): Flow<Map<String, String>> = flow {
        val path = "meeting_codes"
        val codes = db.collection(path)
        emitAll(
            (if (leadDomain == null) codes else codes.whereEqualTo("domain", leadDomain))
                .snapshots()
                .map { snap -> snap.documents.associate { it.id to it.getString("code").orEmpty() } }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeOwnContact(uid: String): Flow<MemberContact?> = flow {
        val path = "member_contacts/$uid"
        emitAll(
            db.collection("member_contacts").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MemberContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logStreamErrors(OperationType.GET, path, uid)
        )
    }

    fun observeAllContactsForAdmin(uid: String): Flow<List<MemberContact>> = flow {
        val path = "member_contacts"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAdminDoc(uid: String): Flow<Boolean> = flow {
        if (isCurrentUserBootstrappedAdmin()) {
            emit(true)
            return@flow
        }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    fun observeMeetings(uid: String): Flow<List<Meeting>> = flow {
        val path = "meetings"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Meeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<Meeting> {
                                when (it.statusEnum) {
                                    MeetingStatus.LIVE -> 0
                                    MeetingStatus.SCHEDULED -> 1
                                    MeetingStatus.CLOSED -> 2
                                }
                            }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> = flow {
        val path = "attendance"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeEvents(uid: String): Flow<List<ChapterEvent>> = flow {
        val path = "events"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChapterEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ChapterEvent> {
                                when (it.statusEnum) {
                                    EventStatus.ONGOING -> 0
                                    EventStatus.UPCOMING -> 1
                                    EventStatus.PLANNING -> 2
                                    EventStatus.COMPLETED -> 3
                                }
                            }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAssignments(uid: String): Flow<List<EventAssignment>> = flow {
        val path = "event_assignments"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EventAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeProjects(uid: String): Flow<List<MemberProject>> = flow {
        val path = "projects"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<MemberProject> { it.featured }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeResources(uid: String): Flow<List<ChapterResource>> = flow {
        val path = "resources"
        emitAll(
            db.collection(path)
                .whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChapterResource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.title.lowercase() }
                }
                .logStreamErrors(OperationType.LIST, path, uid)
        )
    }

    // ------------------------------------------------------------------
    // First-login profile bootstrap (respects RBAC rules)
    // ------------------------------------------------------------------
    /**
     * Creates the profile only when [requestToJoin] is set: people who just want to register for an
     * event should not turn up as join requests.
     */
    suspend fun ensureMemberProfile(user: FirebaseUser, requestToJoin: Boolean): Result<Unit> = runCatchingMutation(
        OperationType.WRITE,
        "members/${user.uid}"
    ) {
        val uid = requireUserId()
        check(uid == user.uid) { "Authenticated user mismatch." }
        val memberRef = db.collection("members").document(uid)
        val snap = memberRef.get().await()
        val isBootAdmin = isCurrentUserBootstrappedAdmin()

        if (snap.exists() && !isBootAdmin &&
            enumFromRaw(snap.getString("status"), MemberStatus.ACTIVE) == MemberStatus.REMOVED
        ) {
            return@runCatchingMutation
        }

        // Admins always get a profile, even if they were made admin before joining.
        if (!snap.exists() && !isBootAdmin && !requestToJoin &&
            !db.collection("admins").document(uid).get().await().exists()
        ) {
            return@runCatchingMutation
        }

        if (!snap.exists()) {
            val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Geek Member")
                .trim().take(80).padEnd(2, '_')
            val payload = mapOf<String, Any?>(
                "chapterId" to CHAPTER_ID_BVIMR,
                "userId" to uid,
                "displayName" to safeName,
                "tier" to if (isBootAdmin) MemberTier.CORE.name else MemberTier.MEMBER.name,
                "chapterRole" to if (isBootAdmin) "Chapter Lead" else DEFAULT_CHAPTER_ROLE,
                "domain" to if (isBootAdmin) ChapterDomain.APP_DEV.name else ChapterDomain.WEB_DEV.name,
                "yearBranch" to "",
                "bio" to if (isBootAdmin) "Leading Geek Room BVIMR chapter operations & community tech." else "",
                "githubUrl" to "",
                "linkedinUrl" to "",
                "discordHandle" to "",
                "photoUrl" to user.photoUrl?.toString()?.take(500).orEmpty(),
                "skills" to if (isBootAdmin) listOf("Kotlin", "Jetpack Compose", "Community") else emptyList<String>(),
                "status" to if (isBootAdmin) MemberStatus.ACTIVE.name else MemberStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            memberRef.set(payload).await()
        }

        ensureOwnContact(user)
    }

    private suspend fun ensureOwnContact(user: FirebaseUser) {
        val uid = user.uid
        val contactRef = db.collection("member_contacts").document(uid)
        val contactSnap = contactRef.get().await()
        val safeEmail = (user.email ?: "member@geekroom.local").take(180)
        if (!contactSnap.exists()) {
            val contactPayload = mapOf(
                "userId" to uid,
                "email" to safeEmail,
                "phone" to "",
                "emergencyNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            contactRef.set(contactPayload).await()
        }
    }

    // ------------------------------------------------------------------
    // Members & Contacts CRUD
    // ------------------------------------------------------------------
    suspend fun updateOwnProfile(
        displayName: String,
        domain: ChapterDomain,
        yearBranch: String,
        bio: String,
        githubUrl: String,
        linkedinUrl: String,
        discordHandle: String,
        skills: List<String>,
        phone: String,
        email: String,
        alumniNote: String
    ): Result<Unit> = runCatchingMutation(OperationType.UPDATE, "members/${auth.currentUser?.uid}") {
        val uid = requireUserId()
        val cleanName = displayName.trim().take(80)
        require(cleanName.length >= 2) { "Name must be at least 2 characters." }
        val cleanSkills = skills.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)

        db.collection("members").document(uid).update(
            mapOf(
                "displayName" to cleanName,
                "domain" to domain.name,
                "yearBranch" to yearBranch.trim().take(60),
                "bio" to bio.trim().take(400),
                "githubUrl" to githubUrl.trim().take(240),
                "linkedinUrl" to linkedinUrl.trim().take(240),
                "discordHandle" to discordHandle.trim().take(80),
                "skills" to cleanSkills,
                "alumniNote" to alumniNote.trim().take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val contactEmail = email.trim().ifBlank { auth.currentUser?.email ?: "member@geekroom.local" }.take(180)
        require(contactEmail.length >= 3) { "Valid email is required." }
        // Someone restored after removal has a profile but no contact document yet.
        auth.currentUser?.let { ensureOwnContact(it) }
        db.collection("member_contacts").document(uid).update(
            mapOf(
                "email" to contactEmail,
                "phone" to phone.trim().take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveMemberByAdmin(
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
        skills: List<String>,
        email: String,
        phone: String,
        leadDomain: String
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "members/${existingId ?: "new"}") {
        requireUserId()
        val cleanName = displayName.trim().take(80)
        val cleanRole = chapterRole.trim().take(60)
        require(cleanName.length >= 2) { "Member name must be at least 2 characters." }
        require(cleanRole.length >= 2) { "Role title must be at least 2 characters." }
        val cleanSkills = skills.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)

        val docId = existingId?.takeIf { it.isNotBlank() } ?: newRosterId(db.collection("members").document().id)
        val docRef = db.collection("members").document(docId)

        if (existingId.isNullOrBlank()) {
            docRef.set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "userId" to docId,
                    "displayName" to cleanName,
                    "tier" to tier.name,
                    "chapterRole" to cleanRole,
                    "domain" to domain.name,
                    "yearBranch" to yearBranch.trim().take(60),
                    "bio" to bio.trim().take(400),
                    "githubUrl" to githubUrl.trim().take(240),
                    "linkedinUrl" to linkedinUrl.trim().take(240),
                    "discordHandle" to discordHandle.trim().take(80),
                    "photoUrl" to "",
                    "skills" to cleanSkills,
                    "leadDomain" to leadDomain,
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "tier" to tier.name,
                    "chapterRole" to cleanRole,
                    "domain" to domain.name,
                    "status" to status.name,
                    "yearBranch" to yearBranch.trim().take(60),
                    "bio" to bio.trim().take(400),
                    "githubUrl" to githubUrl.trim().take(240),
                    "linkedinUrl" to linkedinUrl.trim().take(240),
                    "discordHandle" to discordHandle.trim().take(80),
                    "skills" to cleanSkills,
                    "leadDomain" to leadDomain,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val cleanEmail = email.trim().take(180)
        if (cleanEmail.length >= 3) {
            val contactRef = db.collection("member_contacts").document(docId)
            val contactSnap = contactRef.get().await()
            if (contactSnap.exists()) {
                contactRef.update(
                    mapOf(
                        "email" to cleanEmail,
                        "phone" to phone.trim().take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                contactRef.set(
                    mapOf(
                        "userId" to docId,
                        "email" to cleanEmail,
                        "phone" to phone.trim().take(30),
                        "emergencyNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    /** Lets a pending person in, or restores a removed one. */
    suspend fun approveMember(memberId: String): Result<Unit> = runCatchingMutation(
        OperationType.UPDATE, "members/$memberId"
    ) {
        requireUserId()
        db.collection("members").document(memberId).update(
            mapOf("status" to MemberStatus.ACTIVE.name, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    /**
     * Moves everything recorded against an admin-created roster entry onto the person's login
     * profile, then deletes the entry. The entry goes last, so a run that fails halfway can
     * simply be repeated.
     */
    suspend fun linkRosterEntry(rosterId: String, memberId: String): Result<Unit> = runCatchingMutation(
        OperationType.WRITE, "members/$memberId"
    ) {
        val adminUid = requireUserId()
        require(isRosterOnlyId(rosterId) && !isRosterOnlyId(memberId)) { "These profiles cannot be linked." }
        val members = db.collection("members")
        val contacts = db.collection("member_contacts")
        val roster = members.document(rosterId).get(Source.SERVER).await().toObject(MemberProfile::class.java)
        val login = members.document(memberId).get(Source.SERVER).await().toObject(MemberProfile::class.java)
        checkNotNull(roster) { "That roster entry no longer exists." }
        checkNotNull(login) { "That member no longer exists." }

        // Attendance IDs contain the member ID, so each record is copied and the old one deleted.
        val oldAttendance = db.collection("attendance")
            .whereEqualTo("memberUid", rosterId).get(Source.SERVER).await()
        val ownAttendance = db.collection("attendance")
            .whereEqualTo("memberUid", memberId).get(Source.SERVER).await()
            .documents.associateBy { it.getString("meetingId").orEmpty() }
        val attended = setOf(AttendanceStatus.PRESENT.name, AttendanceStatus.LATE.name)
        val moves = oldAttendance.documents.map<DocumentSnapshot, (WriteBatch) -> Unit> { old ->
            val meetingId = old.getString("meetingId").orEmpty()
            val own = ownAttendance[meetingId]
            { batch ->
                if (own == null) {
                    val copy = old.data.orEmpty() - "submittedCode" + mapOf(
                        "memberUid" to memberId,
                        "memberName" to login.displayName,
                        "markedByUid" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(db.collection("attendance").document("${meetingId}_$memberId"), copy)
                } else if (old.getString("status") in attended && own.getString("status") !in attended) {
                    batch.update(
                        own.reference,
                        mapOf(
                            "status" to old.getString("status"),
                            "markedByUid" to adminUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.delete(old.reference)
            }
        }

        val assignments = db.collection("event_assignments")
            .whereEqualTo("memberUid", rosterId).get(Source.SERVER).await()
            .documents.map<DocumentSnapshot, (WriteBatch) -> Unit> { doc ->
                { batch ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "memberUid" to memberId,
                            "memberName" to login.displayName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        val ledEvents = db.collection("events")
            .whereEqualTo("leadUid", rosterId).get(Source.SERVER).await()
            .documents.map<DocumentSnapshot, (WriteBatch) -> Unit> { doc ->
                { batch ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "leadUid" to memberId,
                            "leadName" to login.displayName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        val sharedProjects = db.collection("projects")
            .whereArrayContains("collaboratorUids", rosterId).get(Source.SERVER).await()
            .documents.map<DocumentSnapshot, (WriteBatch) -> Unit> { doc ->
                { batch ->
                    val uids = (doc.get("collaboratorUids") as? List<*>).orEmpty()
                        .map { if (it == rosterId) memberId else it }
                    batch.update(
                        doc.reference,
                        mapOf("collaboratorUids" to uids.distinct(), "updatedAt" to doc.get("updatedAt"))
                    )
                }
            }
        commitInChunks(moves + assignments + ledEvents + sharedProjects)

        val rosterPhone = contacts.document(rosterId).get(Source.SERVER).await().getString("phone").orEmpty()
        val loginContact = contacts.document(memberId).get(Source.SERVER).await()
        val finish = db.batch()
        finish.update(
            members.document(memberId),
            mergedProfileFields(roster, login) + ("updatedAt" to FieldValue.serverTimestamp())
        )
        if (loginContact.exists() && loginContact.getString("phone").isNullOrBlank() && rosterPhone.isNotBlank()) {
            finish.update(
                loginContact.reference,
                mapOf("phone" to rosterPhone, "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        finish.delete(members.document(rosterId))
        finish.delete(contacts.document(rosterId))
        finish.commit().await()
    }

    /** Each write may add up to two operations; Firestore allows 500 per batch. */
    private suspend fun commitInChunks(writes: List<(WriteBatch) -> Unit>) {
        writes.chunked(200).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { write -> write(batch) }
            batch.commit().await()
        }
    }

    /**
     * Roster-only entries are deleted. People with a login keep a stripped REMOVED profile:
     * deleting it would let the app create a new one at their next sign-in.
     */
    suspend fun removeMember(memberId: String): Result<Unit> = runCatchingMutation(
        OperationType.DELETE, "members/$memberId"
    ) {
        val uid = requireUserId()
        require(memberId.isNotBlank())
        require(memberId != uid) { "You cannot remove yourself." }
        val memberRef = db.collection("members").document(memberId)
        val batch = db.batch()
        if (isRosterOnlyId(memberId)) {
            batch.delete(memberRef)
        } else {
            batch.update(
                memberRef,
                mapOf(
                    "status" to MemberStatus.REMOVED.name,
                    "tier" to MemberTier.MEMBER.name,
                    "chapterRole" to DEFAULT_CHAPTER_ROLE,
                    "yearBranch" to "",
                    "bio" to "",
                    "githubUrl" to "",
                    "linkedinUrl" to "",
                    "discordHandle" to "",
                    "photoUrl" to "",
                    "skills" to emptyList<String>(),
                    "leadDomain" to "",
                    "alumniNote" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("admins").document(memberId))
        }
        batch.delete(db.collection("member_contacts").document(memberId))
        batch.commit().await()
    }

    // ------------------------------------------------------------------
    // Meetings & Attendance
    // ------------------------------------------------------------------
    suspend fun saveMeeting(
        existingId: String?,
        title: String,
        agenda: String,
        dateLabel: String,
        venue: String,
        type: MeetingType,
        checkInCode: String,
        status: MeetingStatus,
        startsAt: Timestamp?,
        domain: String
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "meetings/${existingId ?: "new"}") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(100)
        val cleanVenue = venue.trim().take(100)
        val cleanDate = dateLabel.trim().take(60)
        val cleanCode = checkInCode.trim().uppercase().replace(" ", "").take(12)
        require(cleanTitle.length >= 2) { "Meeting title is required." }
        require(cleanDate.length >= 2) { "Date & time label is required." }
        require(cleanVenue.length >= 2) { "Venue is required." }
        require(cleanCode.length in 4..12) { "Check-in code must be 4 to 12 characters." }

        val isNew = existingId.isNullOrBlank()
        val meetingRef = if (isNew) db.collection("meetings").document()
        else db.collection("meetings").document(existingId.orEmpty())
        val fields = mapOf(
            "title" to cleanTitle,
            "agenda" to agenda.trim().take(500),
            "meetingDateLabel" to cleanDate,
            "startsAt" to startsAt,
            "domain" to domain,
            "venue" to cleanVenue,
            "meetingType" to type.name,
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        if (isNew) {
            batch.set(
                meetingRef,
                fields + mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(meetingRef, fields + (LEGACY_CODE_FIELD to FieldValue.delete()))
        }
        batch.setMeetingCode(meetingRef.id, cleanCode, domain)
        batch.commit().await()
    }

    /** Codes live in their own admin-only collection: every member can read /meetings. */
    private fun WriteBatch.setMeetingCode(meetingId: String, code: String, domain: String) {
        set(
            db.collection("meeting_codes").document(meetingId),
            mapOf("code" to code, "previousCode" to "", "domain" to domain, "updatedAt" to FieldValue.serverTimestamp())
        )
    }

    /**
     * Older versions stored the code on the meeting itself, where all members could read it.
     * Removes that field and issues a new private code wherever one is missing.
     */
    suspend fun moveLegacyMeetingCodes(): Result<Unit> =
        runCatchingMutation(OperationType.WRITE, "meeting_codes") {
            requireUserId()
            val withCode = db.collection("meeting_codes").get(Source.SERVER).await().documents.map { it.id }.toSet()
            val writes = db.collection("meetings").whereEqualTo("chapterId", CHAPTER_ID_BVIMR)
                .get(Source.SERVER).await().documents
                .filter { it.contains(LEGACY_CODE_FIELD) || it.id !in withCode }
                .map<DocumentSnapshot, (WriteBatch) -> Unit> { doc ->
                    { batch ->
                        if (doc.contains(LEGACY_CODE_FIELD)) {
                            batch.update(
                                doc.reference,
                                mapOf(
                                    LEGACY_CODE_FIELD to FieldValue.delete(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        if (doc.id !in withCode) {
                            batch.setMeetingCode(doc.id, generateCheckInCode(), doc.getString("domain").orEmpty())
                        }
                    }
                }
            commitInChunks(writes)
        }

    /**
     * Replaces the code shown as a QR. The old one keeps working until the next change, so a scan
     * made just before is still accepted. Returns without changes if another organiser's phone
     * rotated it moments ago.
     */
    suspend fun rotateMeetingCode(meeting: Meeting): Result<Unit> =
        runCatchingMutation(OperationType.UPDATE, "meeting_codes/${meeting.id}") {
            requireUserId()
            val ref = db.collection("meeting_codes").document(meeting.id)
            val next = generateCheckInCode()
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val ageSeconds = Timestamp.now().seconds - (snap.getTimestamp("updatedAt")?.seconds ?: 0L)
                if (ageSeconds !in 0L until CODE_ROTATION_SECONDS - 5) {
                    tx.set(
                        ref,
                        mapOf(
                            "code" to next,
                            "previousCode" to snap.getString("code").orEmpty(),
                            "domain" to meeting.domain,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
        }

    /** Best effort: the action has already been saved, so a failed log entry is not shown as an error. */
    suspend fun logActivity(actorName: String, action: String) {
        runCatchingMutation(OperationType.CREATE, "activity_log") {
            db.collection("activity_log").document().set(
                mapOf(
                    "actorUid" to requireUserId(),
                    "actorName" to actorName.trim().take(80).ifBlank { "Geek Member" },
                    "action" to action.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateMeetingStatus(meetingId: String, status: MeetingStatus): Result<Unit> =
        runCatchingMutation(OperationType.UPDATE, "meetings/$meetingId") {
            requireUserId()
            db.collection("meetings").document(meetingId).update(
                mapOf(
                    "status" to status.name,
                    LEGACY_CODE_FIELD to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun deleteMeeting(meetingId: String): Result<Unit> =
        runCatchingMutation(OperationType.DELETE, "meetings/$meetingId") {
            requireUserId()
            db.batch()
                .delete(db.collection("meetings").document(meetingId))
                .delete(db.collection("meeting_codes").document(meetingId))
                .commit().await()
        }

    suspend fun checkInWithCode(
        meeting: Meeting,
        enteredCode: String,
        memberName: String,
        memberDomain: String
    ): Result<Unit> = runCatchingMutation(OperationType.CREATE, "attendance/${meeting.id}_${auth.currentUser?.uid}") {
        val uid = requireUserId()
        val normalized = enteredCode.trim().uppercase().replace(" ", "")
        require(meeting.statusEnum == MeetingStatus.LIVE) { "This meeting is not open for check-in right now." }
        require(normalized.length in 4..12) { "Check-in code must be 4 to 12 characters." }
        val docId = "${meeting.id}_$uid"
        val docRef = db.collection("attendance").document(docId)
        val snap = docRef.get().await()
        if (snap.exists()) {
            throw IllegalStateException("Your attendance is already recorded for this meeting.")
        }
        // The app never sees the real code; firestore.rules compares the proof with it.
        val batch = db.batch()
        batch.set(
            db.collection("check_in_proofs").document(docId),
            mapOf(
                "meetingId" to meeting.id,
                "memberUid" to uid,
                "code" to normalized,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            docRef,
            mapOf(
                "chapterId" to CHAPTER_ID_BVIMR,
                "meetingId" to meeting.id,
                "meetingTitle" to meeting.title.take(100),
                "memberUid" to uid,
                "memberName" to memberName.trim().take(80).ifBlank { "Geek Member" },
                "domain" to memberDomain.take(30).ifBlank { ChapterDomain.WEB_DEV.name },
                "status" to AttendanceStatus.PRESENT.name,
                "checkInMethod" to CheckInMethod.CODE.name,
                "note" to "",
                "markedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            throw IllegalStateException("Wrong check-in code, or check-in has just closed.", e)
        }
    }

    suspend fun markAttendanceByAdmin(
        meeting: Meeting,
        member: MemberProfile,
        status: AttendanceStatus,
        note: String = ""
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "attendance/${meeting.id}_${member.id}") {
        val adminUid = requireUserId()
        val docId = "${meeting.id}_${member.id}"
        val docRef = db.collection("attendance").document(docId)
        val existing = docRef.get().await()
        if (existing.exists()) {
            docRef.update(
                mapOf(
                    "status" to status.name,
                    "note" to note.trim().take(240),
                    "markedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "meetingId" to meeting.id,
                    "meetingTitle" to meeting.title.take(100),
                    "memberUid" to member.id,
                    "memberName" to member.displayName.take(80),
                    "domain" to member.domain.take(30),
                    "status" to status.name,
                    "checkInMethod" to CheckInMethod.ADMIN.name,
                    "note" to note.trim().take(240),
                    "markedByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // ------------------------------------------------------------------
    // Events & Role/Task Mapping
    // ------------------------------------------------------------------
    suspend fun saveEvent(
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
        registrationOpen: Boolean
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "events/${existingId ?: "new"}") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(100)
        val cleanDesc = description.trim().take(800)
        require(cleanTitle.length >= 2) { "Event title is required." }
        require(cleanDesc.length >= 2) { "Event description is required." }
        val safeProgress = progressPercent.coerceIn(0, 100)

        if (existingId.isNullOrBlank()) {
            db.collection("events").document().set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim().take(120),
                    "description" to cleanDesc,
                    "eventDateLabel" to dateLabel.trim().take(60).ifBlank { "TBD" },
                    "startsAt" to startsAt,
                    "registrationOpen" to registrationOpen,
                    "venue" to venue.trim().take(100).ifBlank { "BVIMR Campus" },
                    "eventType" to type.name,
                    "status" to status.name,
                    "leadUid" to leadUid.ifBlank { uid },
                    "leadName" to leadName.trim().take(80).ifBlank { "Chapter Lead" },
                    "progressPercent" to safeProgress,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            db.collection("events").document(existingId).update(
                mapOf(
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim().take(120),
                    "description" to cleanDesc,
                    "eventDateLabel" to dateLabel.trim().take(60).ifBlank { "TBD" },
                    "startsAt" to startsAt,
                    "registrationOpen" to registrationOpen,
                    "venue" to venue.trim().take(100).ifBlank { "BVIMR Campus" },
                    "eventType" to type.name,
                    "status" to status.name,
                    "leadUid" to leadUid.ifBlank { uid },
                    "leadName" to leadName.trim().take(80).ifBlank { "Chapter Lead" },
                    "progressPercent" to safeProgress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> =
        runCatchingMutation(OperationType.DELETE, "events/$eventId") {
            requireUserId()
            db.collection("events").document(eventId).delete().await()
        }

    suspend fun saveAssignment(
        existingId: String?,
        event: ChapterEvent,
        member: MemberProfile,
        roleTitle: String,
        taskDescription: String,
        status: ContributionStatus,
        domain: String,
        dueAt: Timestamp?
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "event_assignments/${existingId ?: "new"}") {
        val uid = requireUserId()
        val cleanRole = roleTitle.trim().take(80)
        val cleanTask = taskDescription.trim().take(500)
        require(cleanRole.length >= 2) { "Role title must be at least 2 characters." }
        require(cleanTask.length >= 2) { "Please describe the task for this event role." }

        if (existingId.isNullOrBlank()) {
            db.collection("event_assignments").document().set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "eventId" to event.id,
                    "eventTitle" to event.title.take(100),
                    "memberUid" to member.id,
                    "memberName" to member.displayName.take(80),
                    "roleTitle" to cleanRole,
                    "taskDescription" to cleanTask,
                    "domain" to domain,
                    "dueAt" to dueAt,
                    "contributionStatus" to status.name,
                    "assignedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            db.collection("event_assignments").document(existingId).update(
                mapOf(
                    "eventTitle" to event.title.take(100),
                    "memberUid" to member.id,
                    "memberName" to member.displayName.take(80),
                    "roleTitle" to cleanRole,
                    "taskDescription" to cleanTask,
                    "domain" to domain,
                    "dueAt" to dueAt,
                    "contributionStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateOwnAssignmentTask(
        assignmentId: String,
        taskDescription: String,
        status: ContributionStatus
    ): Result<Unit> = runCatchingMutation(OperationType.UPDATE, "event_assignments/$assignmentId") {
        requireUserId()
        val cleanTask = taskDescription.trim().take(500)
        require(cleanTask.length >= 2) { "Task description cannot be empty." }
        db.collection("event_assignments").document(assignmentId).update(
            mapOf(
                "taskDescription" to cleanTask,
                "contributionStatus" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteAssignment(assignmentId: String): Result<Unit> =
        runCatchingMutation(OperationType.DELETE, "event_assignments/$assignmentId") {
            requireUserId()
            db.collection("event_assignments").document(assignmentId).delete().await()
        }

    // ------------------------------------------------------------------
    // Projects Showcase
    // ------------------------------------------------------------------
    suspend fun saveProject(
        existingId: String?,
        ownerName: String,
        title: String,
        summary: String,
        techStack: List<String>,
        repoUrl: String,
        demoUrl: String,
        status: ProjectStatus,
        featured: Boolean,
        isAdmin: Boolean,
        collaboratorUids: List<String>,
        lookingForTeammates: Boolean,
        teammateNote: String
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "projects/${existingId ?: "new"}") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(90)
        val cleanSummary = summary.trim().take(500)
        require(cleanTitle.length >= 2) { "Project title must be at least 2 characters." }
        require(cleanSummary.length >= 2) { "Project summary must be at least 2 characters." }
        val cleanStack = techStack.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(8)

        if (existingId.isNullOrBlank()) {
            db.collection("projects").document().set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "ownerUid" to uid,
                    "ownerName" to ownerName.trim().take(80).ifBlank { "Geek Member" },
                    "title" to cleanTitle,
                    "summary" to cleanSummary,
                    "techStack" to cleanStack,
                    "repoUrl" to repoUrl.trim().take(240),
                    "demoUrl" to demoUrl.trim().take(240),
                    "collaboratorUids" to collaboratorUids.distinct().take(8),
                    "lookingForTeammates" to lookingForTeammates,
                    "teammateNote" to teammateNote.trim().take(200),
                    "status" to status.name,
                    "featured" to if (isAdmin) featured else false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "techStack" to cleanStack,
                "repoUrl" to repoUrl.trim().take(240),
                "demoUrl" to demoUrl.trim().take(240),
                "collaboratorUids" to collaboratorUids.distinct().take(8),
                "lookingForTeammates" to lookingForTeammates,
                "teammateNote" to teammateNote.trim().take(200),
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isAdmin) updates["featured"] = featured
            db.collection("projects").document(existingId).update(updates).await()
        }
    }

    suspend fun toggleProjectFeatured(projectId: String, featured: Boolean): Result<Unit> =
        runCatchingMutation(OperationType.UPDATE, "projects/$projectId") {
            requireUserId()
            db.collection("projects").document(projectId).update(
                mapOf("featured" to featured, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun deleteProject(projectId: String): Result<Unit> =
        runCatchingMutation(OperationType.DELETE, "projects/$projectId") {
            requireUserId()
            db.collection("projects").document(projectId).delete().await()
        }

    // ------------------------------------------------------------------
    // Resources Manager (Admin CRUD)
    // ------------------------------------------------------------------
    suspend fun saveResource(
        existingId: String?,
        title: String,
        category: ResourceCategory,
        url: String,
        summary: String
    ): Result<Unit> = runCatchingMutation(OperationType.WRITE, "resources/${existingId ?: "new"}") {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(100)
        val cleanUrl = url.trim().take(300)
        val cleanSummary = summary.trim().take(300)
        require(cleanTitle.length >= 2) { "Resource title is required." }
        require(cleanUrl.length >= 4) { "Valid resource URL is required." }
        require(cleanSummary.length >= 2) { "Short description is required." }

        if (existingId.isNullOrBlank()) {
            db.collection("resources").document().set(
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "url" to cleanUrl,
                    "summary" to cleanSummary,
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            db.collection("resources").document(existingId).update(
                mapOf(
                    "title" to cleanTitle,
                    "category" to category.name,
                    "url" to cleanUrl,
                    "summary" to cleanSummary,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteResource(resourceId: String): Result<Unit> =
        runCatchingMutation(OperationType.DELETE, "resources/$resourceId") {
            requireUserId()
            db.collection("resources").document(resourceId).delete().await()
        }

    // ------------------------------------------------------------------
    // Optional Admin Starter Template Initializer
    // ------------------------------------------------------------------
    suspend fun initializeStarterChapterData(adminName: String): Result<Unit> =
        runCatchingMutation(OperationType.CREATE, "chapter_starter") {
            val uid = requireUserId()
            val batch = db.batch()
            val ts = FieldValue.serverTimestamp()

            val mtgRef = db.collection("meetings").document("starter_all_hands")
            batch.set(
                mtgRef,
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to "Geek Room BVIMR Weekly Sync",
                    "agenda" to "Attendance check-in, upcoming event milestone updates, and domain demos.",
                    "meetingDateLabel" to "Every Friday · 4:00 PM",
                    "venue" to "Seminar Hall B, BVIMR",
                    "meetingType" to MeetingType.ALL_HANDS.name,
                    "status" to MeetingStatus.LIVE.name,
                    "createdByUid" to uid,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            batch.setMeetingCode(mtgRef.id, generateCheckInCode(), "")

            val eventRef = db.collection("events").document("starter_hackathon")
            batch.set(
                eventRef,
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to "CodeKshetra Sprint",
                    "subtitle" to "BVIMR Chapter Flagship Buildathon",
                    "description" to "Collaborative campus hackathon with mentorship rounds, open-source tracks, and live project demos.",
                    "eventDateLabel" to "Next Month · 9:00 AM",
                    "venue" to "BVIMR Main Auditorium",
                    "eventType" to EventType.HACKATHON.name,
                    "status" to EventStatus.PLANNING.name,
                    "leadUid" to uid,
                    "leadName" to adminName.take(80).ifBlank { "Chapter Lead" },
                    "progressPercent" to 25,
                    "createdByUid" to uid,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            val res1 = db.collection("resources").document("starter_brand_kit")
            batch.set(
                res1,
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to "Geek Room Brand Kit",
                    "category" to ResourceCategory.BRAND_KIT.name,
                    "url" to "https://geekroom.in",
                    "summary" to "Official logos, color tokens, and event slide deck templates for chapter leads.",
                    "updatedByUid" to uid,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            val res2 = db.collection("resources").document("starter_handbook")
            batch.set(
                res2,
                mapOf(
                    "chapterId" to CHAPTER_ID_BVIMR,
                    "title" to "Core Crew Playbook",
                    "category" to ResourceCategory.PLAYBOOK.name,
                    "url" to "https://github.com/geekroom-in",
                    "summary" to "Checklists for hosting workshops, managing registrations, and post-event reports.",
                    "updatedByUid" to uid,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )

            batch.commit().await()
        }

    private suspend inline fun runCatchingMutation(
        operationType: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, operationType, path)
        Result.failure(e)
    }

    companion object {
        const val CODE_ROTATION_SECONDS = 30L
        private const val LEGACY_CODE_FIELD = "checkInCode"

        // No 0/O or 1/I: people copy these off a projector.
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val secureRandom = SecureRandom()

        fun generateCheckInCode(): String =
            (1..6).map { CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)] }.joinToString("")
    }
}
