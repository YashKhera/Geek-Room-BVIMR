package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CHAPTER_ID_BVIMR = "bvimr"
const val DEFAULT_CHAPTER_ROLE = "Member"
const val BOOTSTRAPPED_ADMIN_EMAIL = "yashkhera8678@gmail.com"

inline fun <reified T : Enum<T>> enumFromRaw(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

enum class MemberTier(val label: String) {
    CORE("Core Team"),
    CREW("Crew"),
    MEMBER("Member")
}

enum class ChapterDomain(val label: String, val shortCode: String) {
    APP_DEV("App Dev", "APP"),
    WEB_DEV("Web Dev", "WEB"),
    AI_ML("AI & ML", "AI"),
    UI_UX("UI / UX", "UX"),
    DSA_CP("DSA & CP", "DSA"),
    CLOUD_DEVOPS("Cloud & DevOps", "OPS"),
    MANAGEMENT("Management", "MGT"),
    MEDIA("Media & PR", "PR")
}

enum class MemberStatus(val label: String, val hasAccess: Boolean) {
    /** Signed in, waiting for an admin to let them in. */
    PENDING("Pending", false),
    ACTIVE("Active", true),
    ALUMNI("Alumni", true),
    INACTIVE("Inactive", true),

    /** Kept as a marker so a removed person cannot sign in and get a fresh profile. */
    REMOVED("Removed", false)
}

enum class MeetingType(val label: String) {
    ALL_HANDS("All Hands"),
    CORE_SYNC("Core Sync"),
    DOMAIN_JAM("Domain Jam"),
    WORKSHOP("Workshop"),
    EVENT_PREP("Event Prep")
}

enum class MeetingStatus(val label: String) {
    SCHEDULED("Scheduled"),
    LIVE("Live Now"),
    CLOSED("Closed")
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    LATE("Late"),
    EXCUSED("Excused"),
    ABSENT("Absent")
}

enum class CheckInMethod(val label: String) {
    CODE("Self Code"),
    ADMIN("Admin Roll Call")
}

enum class EventType(val label: String) {
    HACKATHON("Hackathon"),
    WORKSHOP("Workshop"),
    SPEAKER_SESSION("Speaker"),
    CODE_SPRINT("Code Sprint"),
    COMMUNITY_MEET("Meetup")
}

enum class EventStatus(val label: String) {
    PLANNING("Planning"),
    UPCOMING("Upcoming"),
    ONGOING("Ongoing"),
    COMPLETED("Completed")
}

enum class ContributionStatus(val label: String) {
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    BLOCKED("Blocked")
}

enum class ProjectStatus(val label: String) {
    PLANNING("Planning"),
    IN_PROGRESS("Building"),
    SHIPPED("Shipped"),
    ARCHIVED("Archived")
}

enum class ResourceCategory(val label: String) {
    HANDBOOK("Handbook"),
    TEMPLATE("Template"),
    BRAND_KIT("Brand Kit"),
    PLAYBOOK("Playbook"),
    LINK("Resource Link")
}

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    val label: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val userId: String = "",
    val displayName: String = "",
    val tier: String = MemberTier.MEMBER.name,
    val chapterRole: String = "Member",
    val domain: String = ChapterDomain.WEB_DEV.name,
    val yearBranch: String = "",
    val bio: String = "",
    val githubUrl: String = "",
    val linkedinUrl: String = "",
    val discordHandle: String = "",
    val photoUrl: String = "",
    val skills: List<String> = emptyList(),
    /** Domain this person leads, as a [ChapterDomain] name. Blank for everyone else. Admin-set. */
    val leadDomain: String = "",
    /** What an alum does now, e.g. "SDE at Example". */
    val alumniNote: String = "",
    val status: String = MemberStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tierEnum: MemberTier get() = enumFromRaw(tier, MemberTier.MEMBER)
    val domainEnum: ChapterDomain get() = enumFromRaw(domain, ChapterDomain.WEB_DEV)
    val statusEnum: MemberStatus get() = enumFromRaw(status, MemberStatus.ACTIVE)
}

@Keep
@IgnoreExtraProperties
data class MemberContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phone: String = "",
    val emergencyNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Meeting(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val title: String = "",
    val agenda: String = "",
    val meetingDateLabel: String = "",
    /** Missing on meetings saved before the app had a date picker. */
    val startsAt: Timestamp? = null,
    /** A [ChapterDomain] name, or blank when the meeting is for the whole chapter. */
    val domain: String = "",
    val minutes: String = "",
    val venue: String = "",
    val meetingType: String = MeetingType.ALL_HANDS.name,
    val status: String = MeetingStatus.SCHEDULED.name,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: MeetingType get() = enumFromRaw(meetingType, MeetingType.ALL_HANDS)
    val statusEnum: MeetingStatus get() = enumFromRaw(status, MeetingStatus.SCHEDULED)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val meetingId: String = "",
    val meetingTitle: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val domain: String = ChapterDomain.WEB_DEV.name,
    val status: String = AttendanceStatus.PRESENT.name,
    val checkInMethod: String = CheckInMethod.CODE.name,
    val note: String = "",
    val markedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AttendanceStatus get() = enumFromRaw(status, AttendanceStatus.PRESENT)
    val methodEnum: CheckInMethod get() = enumFromRaw(checkInMethod, CheckInMethod.CODE)
    val domainEnum: ChapterDomain get() = enumFromRaw(domain, ChapterDomain.WEB_DEV)
}

@Keep
@IgnoreExtraProperties
data class ChapterEvent(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    val eventDateLabel: String = "",
    val startsAt: Timestamp? = null,
    /** Lets anyone with a Google account, member or not, see and register for the event. */
    val registrationOpen: Boolean = false,
    val venue: String = "",
    val eventType: String = EventType.HACKATHON.name,
    val status: String = EventStatus.PLANNING.name,
    val leadUid: String = "",
    val leadName: String = "",
    val progressPercent: Long = 0L,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: EventType get() = enumFromRaw(eventType, EventType.HACKATHON)
    val statusEnum: EventStatus get() = enumFromRaw(status, EventStatus.PLANNING)
    val progressInt: Int get() = progressPercent.toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class EventAssignment(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val eventId: String = "",
    val eventTitle: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val roleTitle: String = "",
    val taskDescription: String = "",
    val domain: String = "",
    val dueAt: Timestamp? = null,
    val contributionStatus: String = ContributionStatus.ASSIGNED.name,
    val assignedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ContributionStatus get() = enumFromRaw(contributionStatus, ContributionStatus.ASSIGNED)
}

@Keep
@IgnoreExtraProperties
data class MemberProject(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val ownerUid: String = "",
    val ownerName: String = "",
    val title: String = "",
    val summary: String = "",
    val techStack: List<String> = emptyList(),
    val repoUrl: String = "",
    val demoUrl: String = "",
    val collaboratorUids: List<String> = emptyList(),
    val lookingForTeammates: Boolean = false,
    val teammateNote: String = "",
    val status: String = ProjectStatus.IN_PROGRESS.name,
    val featured: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ProjectStatus get() = enumFromRaw(status, ProjectStatus.IN_PROGRESS)
}

@Keep
@IgnoreExtraProperties
data class ChapterResource(
    @DocumentId val id: String = "",
    val chapterId: String = CHAPTER_ID_BVIMR,
    val title: String = "",
    val category: String = ResourceCategory.HANDBOOK.name,
    val url: String = "",
    val summary: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ResourceCategory get() = enumFromRaw(category, ResourceCategory.HANDBOOK)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
