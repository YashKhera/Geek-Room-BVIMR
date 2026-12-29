package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.ChapterEvent
import com.example.data.ChapterResource
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.MemberReview
import com.example.data.isRosterOnlyId
import com.example.ui.room.Arrival
import com.example.ui.room.ChapterArrival
import com.example.ui.room.CodeText
import com.example.ui.room.DeleteButton
import com.example.ui.room.EditButton
import com.example.ui.room.ListPadding
import com.example.ui.room.Pennant
import com.example.ui.room.PersonTag
import com.example.ui.room.ReadyBar
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomChoices
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomFab
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomPage
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSearch
import com.example.ui.room.SheetHeading
import com.example.ui.room.SheetText
import com.example.ui.room.StatusTag

private enum class AdminSection(val label: String) {
    OVERVIEW("Overview"), MEETINGS("Meetings"), EVENTS("Events"), ROLES("Roles"), ROSTER("Roster"), RESOURCES("Resources")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminScreen(
    isAdmin: Boolean,
    arrived: ChapterArrival,
    members: List<MemberProfile>,
    meetings: List<Meeting>,
    events: List<ChapterEvent>,
    assignments: List<EventAssignment>,
    resources: List<ChapterResource>,
    currentUserId: String,
    meetingCodes: Map<String, String>,
    memberReview: MemberReview,
    onApproveMember: (String, String?) -> Unit,
    onLinkRosterEntry: (String, String) -> Unit,
    onSeedStarterData: () -> Unit,
    onAddMember: () -> Unit,
    onEditMember: (MemberProfile) -> Unit,
    onRemoveMember: (String) -> Unit,
    onAddMeeting: () -> Unit,
    onEditMeeting: (Meeting) -> Unit,
    onToggleMeetingLive: (Meeting) -> Unit,
    onDeleteMeeting: (String) -> Unit,
    onAddEvent: () -> Unit,
    onEditEvent: (ChapterEvent) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onAddAssignment: () -> Unit,
    onEditAssignment: (EventAssignment) -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onAddResource: () -> Unit,
    onEditResource: (ChapterResource) -> Unit,
    onDeleteResource: (String) -> Unit,
    adminTools: @Composable () -> Unit
) {
    if (!isAdmin) {
        RoomPage("Admin") { RoomNote("Admins only", "Ask a chapter admin if you need something changed here.") }
        return
    }

    var section by rememberSaveable { mutableStateOf(AdminSection.OVERVIEW) }
    var rosterQuery by rememberSaveable { mutableStateOf("") }
    val deletion = rememberDeleteQuestion()
    var removing by remember { mutableStateOf<MemberProfile?>(null) }
    removing?.let { member ->
        ConfirmDialog(
            title = "Remove ${member.displayName}?",
            text = if (isRosterOnlyId(member.id)) "This deletes the roster entry and its contact details."
            else "They lose access to the app, and their profile and contact details are erased. " +
                "You can let them back in later from Roster.",
            confirmLabel = "Remove",
            onDismiss = { removing = null }
        ) { onRemoveMember(member.id) }
    }

    RoomPage(
        title = "Admin",
        controlsBeside = true,
        controls = { RoomChoices(AdminSection.entries, section, { it.label }, edge = 16.dp) { section = it } },
        fab = when (section) {
            AdminSection.OVERVIEW -> null
            AdminSection.MEETINGS -> { { RoomFab("New meeting", onClick = onAddMeeting) } }
            AdminSection.EVENTS -> { { RoomFab("New event", onClick = onAddEvent) } }
            AdminSection.ROLES -> { { RoomFab("Give a role", onClick = onAddAssignment) } }
            AdminSection.ROSTER -> { { RoomFab("Add member", onClick = onAddMember) } }
            AdminSection.RESOURCES -> { { RoomFab("New resource", onClick = onAddResource) } }
        }
    ) {
        // A new list for each section, so it opens at the top.
        key(section) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
                when (section) {
                    AdminSection.OVERVIEW -> {
                        if (!arrived.members.complete) item { WaitingNote(arrived.members) }
                        reviews(memberReview, onApproveMember, onLinkRosterEntry) { id, name ->
                            deletion.ask("Decline $name?", "They will not get into the app. You can let them in later from Roster.", "Decline") { onRemoveMember(id) }
                        }
                        // An empty list proves nothing until it has arrived, so examples are only offered then.
                        val started = arrived.meetings + arrived.events + arrived.resources
                        if (started.complete && meetings.isEmpty() && events.isEmpty() && resources.isEmpty()) item {
                            SheetHeading("Start with an example")
                            SheetText("Adds one meeting, one event and one resource that you can edit or delete.")
                            RoomButton(
                                "Add starter content",
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("seed_starter_data_button"),
                                onClick = onSeedStarterData
                            )
                        }
                        item {
                            SheetHeading("Add new")
                            FlowRow(
                                Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoomQuietButton("Meeting", onClick = onAddMeeting)
                                RoomQuietButton("Event", onClick = onAddEvent)
                                RoomQuietButton("Role", onClick = onAddAssignment)
                                RoomQuietButton("Member", onClick = onAddMember)
                                RoomQuietButton("Resource", Modifier.testTag("admin_add_resource_button"), onClick = onAddResource)
                            }
                        }
                        if (events.isNotEmpty()) item {
                            val average = events.map { it.progressInt }.average().toInt()
                            Spacer(Modifier.height(14.dp))
                            RoomRow("Readiness across all events", detail = "${events.size} in total", below = { ReadyBar(average) }) {
                                Text("$average%", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        item {
                            SheetHeading("Tools")
                            adminTools()
                        }
                    }

                    AdminSection.MEETINGS -> {
                        emptyOr(meetings, arrived.meetings, "No meetings yet", "Plan the first one with the button below.", RoomArt.HOOKS)
                        items(meetings, key = { "adm_m_${it.id}" }) { meeting ->
                            RoomRow(
                                meeting.title,
                                detail = listOf(meeting.meetingDateLabel, meeting.venue).filter { it.isNotBlank() }.joinToString(", "),
                                detailLines = 2,
                                below = {
                                    if (meeting.statusEnum != MeetingStatus.CLOSED) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Muted("Check-in code")
                                            CodeText(meetingCodes[meeting.id])
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RoomQuietButton(
                                            if (meeting.statusEnum == MeetingStatus.LIVE) "Close meeting" else "Go live",
                                            Modifier.weight(1f)
                                        ) { onToggleMeetingLive(meeting) }
                                        EditButton("meeting") { onEditMeeting(meeting) }
                                        DeleteButton("meeting") {
                                            deletion.ask("Delete this meeting?", "${meeting.title} will be removed for everyone.") { onDeleteMeeting(meeting.id) }
                                        }
                                    }
                                }
                            ) { StatusTag(meeting.statusEnum) }
                            RoomDivider()
                        }
                    }

                    AdminSection.EVENTS -> {
                        emptyOr(events, arrived.events, "No events yet", "Create the first one with the button below.", RoomArt.RODS)
                        items(events, key = { "adm_e_${it.id}" }) { event ->
                            RoomRow(
                                event.title,
                                detail = "${event.eventDateLabel}\n${event.statusEnum.label}",
                                detailLines = 3,
                                leading = { Pennant(event.progressInt, event.statusEnum) }
                            ) {
                                EditButton("event") { onEditEvent(event) }
                                DeleteButton("event") {
                                    deletion.ask("Delete this event?", "${event.title} will be removed for everyone.") { onDeleteEvent(event.id) }
                                }
                            }
                            RoomDivider()
                        }
                    }

                    AdminSection.ROLES -> {
                        emptyOr(assignments, arrived.roles, "No roles yet", "Give someone a role in an event with the button below.", RoomArt.HOOKS)
                        items(assignments, key = { "adm_a_${it.id}" }) { role ->
                            RoomRow(
                                role.memberName,
                                detail = "${role.roleTitle}, ${role.eventTitle}\n${role.taskDescription}",
                                detailLines = 3,
                                below = { StatusTag(role.statusEnum) }
                            ) {
                                EditButton("role") { onEditAssignment(role) }
                                DeleteButton("role") {
                                    deletion.ask("Delete this role?", "${role.memberName} will no longer be ${role.roleTitle} for ${role.eventTitle}.") { onDeleteAssignment(role.id) }
                                }
                            }
                            RoomDivider()
                        }
                    }

                    AdminSection.ROSTER -> {
                        if (!arrived.members.complete) item { WaitingNote(arrived.members) }
                        if (members.size > SEARCH_FROM) item {
                            RoomSearch("Search by name or role", rosterQuery, Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { rosterQuery = it }
                        }
                        val wanted = rosterQuery.trim()
                        val shown = members.filter { it.displayName.contains(wanted, ignoreCase = true) || it.chapterRole.contains(wanted, ignoreCase = true) }
                        if (members.isNotEmpty() && shown.isEmpty()) item { SheetText("Nobody matches.") }
                        items(shown, key = { "adm_u_${it.id}" }) { member ->
                            RoomRow(
                                member.displayName,
                                detail = "${member.chapterRole}\n${member.tierEnum.label}, ${member.domainEnum.label}",
                                detailLines = 3,
                                leading = { PersonTag(member.displayName, member.photoUrl) }
                            ) {
                                EditButton("member") { onEditMember(member) }
                                if (member.id != currentUserId) DeleteButton("member") { removing = member }
                            }
                            RoomDivider()
                        }
                        if (memberReview.removed.isNotEmpty()) item { SheetHeading("Removed members", note = "${memberReview.removed.size}") }
                        items(memberReview.removed, key = { "adm_x_${it.id}" }) { member ->
                            RoomRow(member.displayName) { RoomQuietButton("Let back in") { onApproveMember(member.id, null) } }
                            RoomDivider()
                        }
                    }

                    AdminSection.RESOURCES -> {
                        emptyOr(resources, arrived.resources, "No resources yet", "Add a handbook, template or brand kit link with the button below.", RoomArt.BOARD)
                        items(resources, key = { "adm_r_${it.id}" }) { resource ->
                            RoomRow(resource.title, detail = resource.categoryEnum.label) {
                                EditButton("resource") { onEditResource(resource) }
                                DeleteButton("resource") {
                                    deletion.ask("Delete this resource?", "${resource.title} will be removed for everyone.") { onDeleteResource(resource.id) }
                                }
                            }
                            RoomDivider()
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.emptyOr(list: List<*>, arrival: Arrival, title: String, text: String, art: RoomArt) {
    if (!arrival.complete) item { WaitingNote(arrival) }
    else if (list.isEmpty()) item { RoomNote(title, text, art) }
}

/** People waiting at the door, and people who may be on the roster twice. */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.reviews(
    review: MemberReview,
    onApprove: (String, String?) -> Unit,
    onLink: (String, String) -> Unit,
    onDecline: (String, String) -> Unit
) {
    if (review.joinRequests.isNotEmpty()) item { SheetHeading("Join requests", note = "${review.joinRequests.size}") }
    items(review.joinRequests, key = { "adm_j_${it.member.id}" }) { request ->
        val match = request.rosterMatch
        RoomRow(
            request.member.displayName,
            detail = listOfNotNull(
                request.email.ifBlank { null },
                match?.let { "Matches roster entry: ${it.displayName}, ${it.chapterRole}. Approving links the two." }
            ).joinToString("\n"),
            detailLines = 5,
            leading = { PersonTag(request.member.displayName, request.member.photoUrl) },
            below = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoomButton(if (match != null) "Approve and link" else "Approve") { onApprove(request.member.id, match?.id) }
                    RoomQuietButton("Decline") { onDecline(request.member.id, request.member.displayName) }
                }
            }
        )
        RoomDivider()
    }
    if (review.duplicates.isNotEmpty()) item { SheetHeading("Possible duplicates", note = "${review.duplicates.size}") }
    items(review.duplicates, key = { "adm_d_${it.member.id}" }) { duplicate ->
        RoomRow(
            duplicate.member.displayName,
            detail = "${duplicate.email}\nSame email as roster entry: ${duplicate.rosterEntry.displayName}, " +
                "${duplicate.rosterEntry.chapterRole}. Check it is the same person before linking.",
            detailLines = 6,
            below = { RoomButton("Link profiles") { onLink(duplicate.rosterEntry.id, duplicate.member.id) } }
        )
        RoomDivider()
    }
}
