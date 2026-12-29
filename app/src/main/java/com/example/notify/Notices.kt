package com.example.notify

import com.example.data.Announcement
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.google.firebase.Timestamp

data class Notice(val key: String, val title: String, val text: String)

private const val HOUR = 3600L

/**
 * What to notify about now. [seen] holds the keys already shown. Keys of dated items include the
 * date, so moving a meeting or deadline reminds people again.
 */
fun pendingNotices(
    now: Timestamp,
    uid: String,
    domain: String,
    announcements: List<Announcement>,
    tasks: List<EventAssignment>,
    meetings: List<Meeting>,
    seen: Set<String>
): List<Notice> {
    fun isForMe(itemDomain: String) = itemDomain.isBlank() || itemDomain == domain

    val news = announcements
        .filter { it.createdByUid != uid && isForMe(it.domain) }
        .map { Notice("news_${it.id}", it.title, it.body) }

    val assigned = tasks.map { Notice("task_${it.id}", "New task: ${it.roleTitle}", "${it.eventTitle}: ${it.taskDescription}") }

    val due = tasks.mapNotNull { task ->
        val at = task.dueAt?.seconds ?: return@mapNotNull null
        when (at - now.seconds) {
            in 0L..24 * HOUR ->
                Notice("due_${task.id}_$at", "Due within a day: ${task.roleTitle}", task.eventTitle)
            in -24 * HOUR until 0L ->
                Notice("overdue_${task.id}_$at", "Overdue: ${task.roleTitle}", task.eventTitle)
            else -> null
        }
    }

    val soon = meetings
        .filter { it.statusEnum != MeetingStatus.CLOSED && isForMe(it.domain) }
        .mapNotNull { meeting ->
            val at = meeting.startsAt?.seconds ?: return@mapNotNull null
            val text = "${meeting.meetingDateLabel} · ${meeting.venue}"
            when (at - now.seconds) {
                in 0L..2 * HOUR -> Notice("soon_${meeting.id}_$at", "Starting soon: ${meeting.title}", text)
                in 2 * HOUR + 1..24 * HOUR -> Notice("day_${meeting.id}_$at", "Coming up: ${meeting.title}", text)
                else -> null
            }
        }

    return (news + assigned + due + soon).filter { it.key !in seen }
}
