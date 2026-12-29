package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ChapterDomain
import com.example.data.ChapterEvent
import com.example.data.EventStatus
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.MemberProject
import com.example.data.ProjectStatus
import com.example.ui.room.Arrival
import com.example.ui.room.ChapterArrival
import com.example.ui.room.RoomSpot
import com.example.ui.room.describe
import com.example.ui.room.initialsOf
import com.example.ui.room.roomFrom
import com.example.ui.room.roomSpotAt
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomModelTest {
    private val domains = ChapterDomain.entries
    private val members = listOf(
        MemberProfile(id = "a", displayName = "Asha Rao", domain = domains[0].name),
        MemberProfile(id = "b", displayName = "Bilal Khan", domain = domains[1].name),
        MemberProfile(id = "c", displayName = "Chitra", domain = domains[0].name)
    )
    private val old = Meeting(id = "old", title = "Old", status = MeetingStatus.CLOSED.name, startsAt = Timestamp(100, 0))
    private val recent = Meeting(id = "recent", title = "Recent", status = MeetingStatus.CLOSED.name, startsAt = Timestamp(200, 0))
    private fun record(meeting: String, member: String, status: AttendanceStatus) =
        AttendanceRecord(meetingId = meeting, memberUid = member, status = status.name)

    @Test
    fun `live meeting hangs tags only for people who came`() {
        val live = Meeting(id = "live", status = MeetingStatus.LIVE.name)
        val room = roomFrom(
            members, listOf(old, live),
            listOf(record("live", "a", AttendanceStatus.LATE), record("live", "b", AttendanceStatus.EXCUSED), record("old", "c", AttendanceStatus.PRESENT)),
            emptyList(), emptyList()
        )
        assertTrue(room.live)
        assertEquals(3, room.people.size)
        assertEquals(listOf("a"), room.here.map { it.id })
    }

    @Test
    fun `domain meeting has no hook for other domains`() {
        val live = Meeting(id = "live", status = MeetingStatus.LIVE.name, domain = domains[0].name)
        assertEquals(listOf("a", "c"), roomFrom(members, listOf(live), emptyList(), emptyList(), emptyList()).people.map { it.id })
    }

    @Test
    fun `falls back to the latest closed meeting and then to an empty room`() {
        assertEquals("recent", roomFrom(members, listOf(recent, old), emptyList(), emptyList(), emptyList()).meeting?.id)
        val empty = roomFrom(members, emptyList(), emptyList(), emptyList(), emptyList())
        assertNull(empty.meeting)
        assertTrue(empty.people.isEmpty())
    }

    @Test
    fun `finished events and archived projects are left out`() {
        val events = listOf(ChapterEvent(title = "Done", status = EventStatus.COMPLETED.name), ChapterEvent(title = "Next", progressPercent = 40))
        val projects = listOf(MemberProject(title = "Gone", status = ProjectStatus.ARCHIVED.name), MemberProject(title = "App", status = ProjectStatus.SHIPPED.name))
        val room = roomFrom(members, emptyList(), emptyList(), events, projects)
        assertEquals(listOf("Next"), room.banners.map { it.title })
        assertEquals(listOf("App"), room.builds.map { it.title })
    }

    @Test
    fun `initials survive odd names`() {
        assertEquals("AR", initialsOf("  asha   rao verma "))
        assertEquals("GR", initialsOf("  "))
    }

    @Test
    fun `taps land on what is drawn there`() {
        val size = Size(390f, 292f)
        assertEquals(RoomSpot.PEOPLE, roomSpotAt(Offset(90f, 110f), size))
        assertEquals(RoomSpot.EVENTS, roomSpotAt(Offset(270f, 80f), size))
        assertEquals(RoomSpot.PROJECTS, roomSpotAt(Offset(255f, 145f), size))
        assertNull(roomSpotAt(Offset(195f, 250f), size))
        assertNull(roomSpotAt(Offset(10f, 10f), size))
    }

    @Test
    fun `a number needs every list it is worked out from`() {
        val failed = ChapterArrival(attendance = Arrival(error = "offline"), events = Arrival(loading = true))
        assertEquals("offline", failed.turnout.error)
        assertFalse(failed.turnout.complete)
        assertTrue(failed.all.loading)
        assertTrue((failed.members + failed.meetings).complete)
    }

    @Test
    fun `no turnout is claimed when the people are not known`() {
        val meeting = Meeting(id = "a", title = "Core Sync", status = "LIVE")
        val text = roomFrom(emptyList(), listOf(meeting), emptyList(), emptyList(), emptyList()).describe()
        assertEquals("Core Sync is live.", text)
    }
}
