package com.example.ui.room

import androidx.compose.ui.graphics.Color
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ChapterEvent
import com.example.data.EventStatus
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.MemberStatus
import com.example.data.ProjectStatus
import com.example.data.attendanceStatusFor
import com.example.data.closedMeetings
import com.example.ui.theme.RoomPaint

/** One hook on the wall. The tag hangs only when the person is [here]. */
data class RoomPerson(val id: String, val name: String, val here: Boolean) {
    val initials: String get() = initialsOf(name)
}

/** Tomato is happening now and marigold is still being planned. Sky would vanish on the blue wall, so what is next hangs white. */
data class RoomBanner(val title: String, val ready: Int, val status: EventStatus = EventStatus.PLANNING) {
    val color: Color get() = when (status) {
        EventStatus.ONGOING -> RoomPaint.Tomato
        EventStatus.PLANNING -> RoomPaint.Marigold
        EventStatus.UPCOMING, EventStatus.COMPLETED -> RoomPaint.White
    }
}

data class RoomBuild(val title: String, val shipped: Boolean)

/** Everything the room shows. Built only from chapter data, never filled in. */
data class RoomData(
    /** The live meeting or, when there is none, the last one that closed. */
    val meeting: Meeting? = null,
    val live: Boolean = false,
    val people: List<RoomPerson> = emptyList(),
    val banners: List<RoomBanner> = emptyList(),
    val builds: List<RoomBuild> = emptyList()
) {
    val here: List<RoomPerson> get() = people.filter { it.here }
}

fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "GR" }

const val ROOM_BANNERS = 3
const val ROOM_BUILDS = 8

fun roomFrom(
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>,
    events: List<ChapterEvent>,
    projects: List<MemberProject>
): RoomData {
    val liveMeeting = meetings.firstOrNull { it.statusEnum == MeetingStatus.LIVE }
    val meeting = liveMeeting ?: closedMeetings(meetings).lastOrNull()
    val records = attendance.filter { it.meetingId == meeting?.id }.associateBy { it.memberUid }
    val people = if (meeting == null) emptyList() else members
        .filter { it.statusEnum == MemberStatus.ACTIVE }
        .mapNotNull { member ->
            // Null means this meeting was not for them, so they get no hook.
            val status = attendanceStatusFor(member, meeting, records[member.id]) ?: return@mapNotNull null
            RoomPerson(
                id = member.id,
                name = member.displayName,
                here = status == AttendanceStatus.PRESENT || status == AttendanceStatus.LATE
            )
        }
    return RoomData(
        meeting = meeting,
        live = liveMeeting != null,
        people = people,
        banners = events.filter { it.statusEnum != EventStatus.COMPLETED }
            .take(ROOM_BANNERS).map { RoomBanner(it.title, it.progressInt, it.statusEnum) },
        builds = projects.filter { it.statusEnum != ProjectStatus.ARCHIVED }
            .sortedByDescending { it.featured }
            .take(ROOM_BUILDS).map { RoomBuild(it.title, it.statusEnum == ProjectStatus.SHIPPED) }
    )
}

/** The room in a sentence, for TalkBack. */
fun RoomData.describe(): String = buildList {
    if (meeting != null) {
        // No hooks means the list of people is not here yet, so no count is claimed.
        if (people.isEmpty()) add(if (live) "${meeting.title} is live." else "The last meeting was ${meeting.title}.")
        else add(if (live) "${meeting.title} is live. ${here.size} of ${people.size} people are in the room."
            else "At the last meeting, ${meeting.title}, ${here.size} of ${people.size} people came.")
    }
    banners.forEach { add("${it.title} is ${it.ready} percent ready.") }
    if (builds.isNotEmpty()) add("${builds.count { it.shipped }} shipped builds and ${builds.count { !it.shipped }} in progress on the bench.")
}.joinToString(" ").ifBlank { "The Geek Room, waiting for its first meeting." }
