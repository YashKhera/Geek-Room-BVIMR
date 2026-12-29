package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.ChapterEvent
import com.example.data.EventAssignment
import com.example.data.MemberProject
import com.example.data.ProjectStatus
import com.example.ui.components.formatWhen
import com.example.ui.room.Arrival
import com.example.ui.room.BuildBox
import com.example.ui.room.ChapterArrival
import com.example.ui.room.DeleteButton
import com.example.ui.room.EditButton
import com.example.ui.room.ListPadding
import com.example.ui.room.Pennant
import com.example.ui.room.PersonTag
import com.example.ui.room.ReadyBar
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomBottomSheet
import com.example.ui.room.RoomChip
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomFab
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomPage
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSwitcher
import com.example.ui.room.RoomTag
import com.example.ui.room.RowActions
import com.example.ui.room.SheetHeading
import com.example.ui.room.SheetText
import com.example.ui.room.StatusTag
import com.example.ui.room.Tone
import com.example.ui.room.largeText

private val HubTabs = listOf("Events & Roles", "Projects")

@Composable
fun EventsProjectsScreen(
    currentUserId: String,
    isAdmin: Boolean,
    leadDomain: String,
    arrived: ChapterArrival,
    memberNames: Map<String, String>,
    events: List<ChapterEvent>,
    assignments: List<EventAssignment>,
    projects: List<MemberProject>,
    showProjects: Boolean,
    onShowProjects: (Boolean) -> Unit,
    initialSelectedEvent: ChapterEvent? = null,
    onClearInitialEvent: () -> Unit = {},
    onCreateEvent: () -> Unit,
    onEditEvent: (ChapterEvent) -> Unit,
    onMapRoleForEvent: (ChapterEvent) -> Unit,
    onEditAssignment: (EventAssignment) -> Unit,
    onUpdateMyTask: (EventAssignment) -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onCreateProject: () -> Unit,
    onEditProject: (MemberProject) -> Unit,
    onToggleFeatured: (MemberProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    eventTools: @Composable (ChapterEvent) -> Unit
) {
    fun canManage(assignment: EventAssignment) = isAdmin || (leadDomain.isNotBlank() && assignment.domain == leadDomain)
    var activeEvent by remember(initialSelectedEvent) { mutableStateOf(initialSelectedEvent) }
    val deletion = rememberDeleteQuestion()

    RoomPage(
        title = if (showProjects) "Projects" else "Events",
        controls = {
            RoomSwitcher(
                HubTabs, HubTabs[if (showProjects) 1 else 0], { it },
                modifier = Modifier.padding(horizontal = 16.dp),
                tag = { Modifier.testTag("hub_tab_${HubTabs.indexOf(it)}") }
            ) { onShowProjects(it == HubTabs[1]) }
        },
        controlsBeside = true,
        fab = when {
            showProjects -> { { RoomFab("New project", Modifier.testTag("create_project_fab"), onCreateProject) } }
            isAdmin -> { { RoomFab("New event", Modifier.testTag("create_event_fab"), onCreateEvent) } }
            else -> null
        }
    ) {
        AnimatedContent(targetState = showProjects, label = "events_projects_tab") { projectsShown ->
            when {
                !(if (projectsShown) arrived.projects else arrived.events).complete ->
                    WaitingNote(if (projectsShown) arrived.projects else arrived.events)
                projectsShown -> ProjectList(
                    projects, memberNames,
                    canEdit = { isAdmin || it.ownerUid == currentUserId },
                    onToggleFeatured = if (isAdmin) onToggleFeatured else null,
                    onEdit = onEditProject,
                    onDelete = { deletion.ask("Delete this project?", "${it.title} will be removed for everyone.") { onDeleteProject(it.id) } }
                )
                else -> EventList(events, assignments.takeIf { arrived.roles.complete }, isAdmin) { activeEvent = it }
            }
        }
    }

    activeEvent?.let { selected ->
        val event = events.firstOrNull { it.id == selected.id } ?: selected
        RoomBottomSheet(onDismiss = {
            activeEvent = null
            onClearInitialEvent()
        }) {
            EventDetail(
                event = event,
                roles = assignments.filter { it.eventId == event.id },
                rolesArrived = arrived.roles,
                currentUserId = currentUserId,
                onEditEvent = if (isAdmin) { { onEditEvent(event) } } else null,
                onAddRole = if (isAdmin || leadDomain.isNotBlank()) { { onMapRoleForEvent(event) } } else null,
                canManage = ::canManage,
                onEditRole = onEditAssignment,
                onUpdateMine = onUpdateMyTask,
                onDeleteRole = { role ->
                    deletion.ask("Delete this role?", "${role.memberName} will no longer be ${role.roleTitle} for ${event.title}.") { onDeleteAssignment(role.id) }
                },
                tools = { eventTools(event) }
            )
        }
    }
}

@Composable
private fun EventList(events: List<ChapterEvent>, assignments: List<EventAssignment>?, isAdmin: Boolean, onOpen: (ChapterEvent) -> Unit) {
    if (events.isEmpty()) {
        RoomNote(
            "No events yet",
            if (isAdmin) "Create a hackathon, workshop or meetup, then give people their roles." else "Events and their roles show up here once they are planned.",
            RoomArt.RODS
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        items(events, key = { it.id }) { event ->
            val roles = assignments?.count { it.eventId == event.id }
            RoomRow(
                event.title,
                detail = listOf(
                    event.subtitle,
                    listOf(event.typeEnum.label, event.eventDateLabel, event.venue).filter { it.isNotBlank() }.joinToString(", "),
                    when (roles) { null -> ""; 0 -> "No roles given yet"; 1 -> "1 role given"; else -> "$roles roles given" },
                    event.description
                ).filter { it.isNotBlank() }.joinToString("\n"),
                detailLines = 6,
                leading = { Pennant(event.progressInt, event.statusEnum) },
                onClick = { onOpen(event) }
            ) { StatusTag(event.statusEnum) }
            RoomDivider()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectList(
    projects: List<MemberProject>,
    memberNames: Map<String, String>,
    canEdit: (MemberProject) -> Boolean,
    onToggleFeatured: ((MemberProject) -> Unit)?,
    onEdit: (MemberProject) -> Unit,
    onDelete: (MemberProject) -> Unit
) {
    var onlyOpenTeams by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    if (projects.isEmpty()) {
        RoomNote("The bench is empty", "Add an app, an experiment or a hackathon prototype for the chapter to see.", RoomArt.BENCH)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                RoomChip("Looking for teammates (${projects.count { it.lookingForTeammates }})", onlyOpenTeams) { onlyOpenTeams = !onlyOpenTeams }
            }
        }
        val shown = projects.filter { !onlyOpenTeams || it.lookingForTeammates }
        if (shown.isEmpty()) item { SheetText("No project is looking for teammates right now.") }
        itemsIndexed(shown, key = { _, it -> it.id }) { i, project ->
            val collaborators = project.collaboratorUids.mapNotNull { memberNames[it] }
            RoomRow(
                project.title,
                detail = "By ${project.ownerName}" + if (collaborators.isEmpty()) "" else ", with ${collaborators.joinToString(", ")}",
                detailLines = 3,
                leading = { BuildBox(project.statusEnum == ProjectStatus.SHIPPED, i) },
                below = {
                    Text(project.summary, style = MaterialTheme.typography.bodyMedium)
                    if (project.lookingForTeammates) {
                        Text(
                            "Looking for teammates" + if (project.teammateNote.isBlank()) "" else ": ${project.teammateNote}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    if (project.techStack.isNotEmpty()) Muted(project.techStack.joinToString(", "))
                    val links = listOf("Repo" to project.repoUrl, "Demo" to project.demoUrl).filter { it.second.isNotBlank() }
                    if (links.isNotEmpty() || canEdit(project) || onToggleFeatured != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            links.forEach { (name, url) ->
                                RoomQuietButton("Open ${name.lowercase()}") { runCatching { uriHandler.openUri(webLink(url)) } }
                            }
                            // Kept together, so they wrap as a group on a narrow phone.
                            RowActions {
                                if (onToggleFeatured != null) {
                                    IconButton(onClick = { onToggleFeatured(project) }) {
                                        Icon(
                                            if (project.featured) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            contentDescription = if (project.featured) "Stop featuring" else "Feature this project"
                                        )
                                    }
                                }
                                if (canEdit(project)) {
                                    EditButton("project") { onEdit(project) }
                                    DeleteButton("project") { onDelete(project) }
                                }
                            }
                        }
                    }
                }
            ) {
                Column(horizontalAlignment = if (largeText()) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusTag(project.statusEnum)
                    if (project.featured) RoomTag("Featured", Tone.MARKED)
                }
            }
            RoomDivider()
        }
    }
}

@Composable
internal fun EventDetail(
    event: ChapterEvent,
    roles: List<EventAssignment>,
    rolesArrived: Arrival,
    currentUserId: String,
    onEditEvent: (() -> Unit)?,
    onAddRole: (() -> Unit)?,
    canManage: (EventAssignment) -> Boolean,
    onEditRole: (EventAssignment) -> Unit,
    onUpdateMine: (EventAssignment) -> Unit,
    onDeleteRole: (EventAssignment) -> Unit,
    tools: @Composable () -> Unit
) {
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusTag(event.statusEnum)
                    Spacer(Modifier.weight(1f))
                    if (onEditEvent != null) EditButton("event", onEditEvent)
                }
                Text(event.title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Muted(
                    listOf(
                        listOf(event.eventDateLabel, event.venue).filter { it.isNotBlank() }.joinToString(", "),
                        if (event.leadName.isBlank()) "" else "Lead: ${event.leadName}"
                    ).filter { it.isNotBlank() }.joinToString("\n")
                )
                Text(event.description, style = MaterialTheme.typography.bodyLarge)
                Text("${event.progressInt}% ready", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                ReadyBar(event.progressInt)
            }
        }
        item { Box(Modifier.padding(vertical = 12.dp)) { tools() } }
        item {
            RoomDivider()
            SheetHeading("Roles", note = "${roles.size}".takeIf { rolesArrived.complete }, action = "Give a role".takeIf { onAddRole != null }, onAction = { onAddRole?.invoke() })
            if (!rolesArrived.complete) WaitingNote(rolesArrived)
            else if (roles.isEmpty()) SheetText("Nobody has a role in this event yet.")
        }
        items(roles, key = { it.id }) { role ->
            val manage = canManage(role)
            RoomRow(
                role.memberName,
                detail = role.roleTitle,
                detailLines = 2,
                leading = { PersonTag(role.memberName) },
                onClick = when {
                    manage -> { { onEditRole(role) } }
                    role.memberUid == currentUserId -> { { onUpdateMine(role) } }
                    else -> null
                },
                below = {
                    Text(role.taskDescription, style = MaterialTheme.typography.bodyMedium)
                    role.dueAt?.let { Muted("Due ${formatWhen(it)}") }
                    if (manage) RowActions {
                        EditButton("role") { onEditRole(role) }
                        DeleteButton("role") { onDeleteRole(role) }
                    }
                }
            ) { StatusTag(role.statusEnum) }
            RoomDivider()
        }
    }
}
