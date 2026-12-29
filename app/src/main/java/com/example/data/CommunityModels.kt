package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class RsvpResponse(val label: String) {
    GOING("Going"),
    MAYBE("Maybe"),
    NOT_GOING("Can't make it")
}

enum class FinanceKind(val label: String) {
    BUDGET("Budget"),
    INCOME("Income"),
    EXPENSE("Expense")
}

/** What happens to a core team member at the yearly handover. */
enum class HandoverChoice(val label: String) {
    STAY("Stays"),
    MEMBER("To member"),
    ALUMNI("To alumni")
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val domain: String = "",
    val pinned: Boolean = false,
    val createdByUid: String = "",
    val createdByName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Rsvp(
    @DocumentId val id: String = "",
    val meetingId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val response: String = ""
) {
    val responseEnum: RsvpResponse get() = enumFromRaw(response, RsvpResponse.MAYBE)
}

@Keep
@IgnoreExtraProperties
data class EventRegistration(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val eventDateLabel: String = "",
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val college: String = "",
    val passToken: String = "",
    val checkedIn: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EventFeedback(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val uid: String = "",
    val rating: Long = 0L,
    val comment: String = ""
)

@Keep
@IgnoreExtraProperties
data class FinanceEntry(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val kind: String = FinanceKind.EXPENSE.name,
    val title: String = "",
    val amountPaise: Long = 0L,
    val createdByName: String = "",
    val createdAt: Timestamp? = null
) {
    val kindEnum: FinanceKind get() = enumFromRaw(kind, FinanceKind.EXPENSE)
}

@Keep
@IgnoreExtraProperties
data class ActivityEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GalleryItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val url: String = "",
    val eventTitle: String = "",
    val addedByUid: String = "",
    val addedByName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoreTeamRecord(
    @DocumentId val id: String = "",
    val label: String = "",
    val team: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)
