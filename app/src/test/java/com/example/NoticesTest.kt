package com.example

import com.example.data.Announcement
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.notify.pendingNotices
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticesTest {
  private val now = Timestamp(1_000_000, 0)
  private fun inHours(hours: Long) = Timestamp(now.seconds + hours * 3600, 0)
  private fun keys(
    announcements: List<Announcement> = emptyList(),
    tasks: List<EventAssignment> = emptyList(),
    meetings: List<Meeting> = emptyList(),
    seen: Set<String> = emptySet()
  ) = pendingNotices(now, "me", "APP_DEV", announcements, tasks, meetings, seen).map { it.key.split("_").take(2).joinToString("_") }

  @Test
  fun `announcements skip my own and other domains`() {
    val items = listOf(
      Announcement(id = "all"), Announcement(id = "app", domain = "APP_DEV"),
      Announcement(id = "web", domain = "WEB_DEV"), Announcement(id = "mine", createdByUid = "me")
    )
    assertEquals(listOf("news_all", "news_app"), keys(announcements = items))
  }

  @Test
  fun `meetings remind a day before and again just before`() {
    val meetings = listOf(
      Meeting(id = "a", startsAt = inHours(1)), Meeting(id = "b", startsAt = inHours(20)),
      Meeting(id = "c", startsAt = inHours(30)), Meeting(id = "d", startsAt = inHours(1), status = "CLOSED"),
      Meeting(id = "e")
    )
    assertEquals(listOf("soon_a", "day_b"), keys(meetings = meetings))
  }

  @Test
  fun `tasks notify when assigned, due and overdue, but only once`() {
    val tasks = listOf(EventAssignment(id = "t", dueAt = inHours(5)), EventAssignment(id = "u", dueAt = inHours(-3)))
    assertEquals(listOf("task_t", "task_u", "due_t", "overdue_u"), keys(tasks = tasks))
    val seen = pendingNotices(now, "me", "", emptyList(), tasks, emptyList(), emptySet()).map { it.key }.toSet()
    assertTrue(keys(tasks = tasks, seen = seen).isEmpty())
  }
}
