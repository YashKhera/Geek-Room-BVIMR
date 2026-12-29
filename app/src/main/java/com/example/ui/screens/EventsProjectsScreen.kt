package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChapterEvent
import com.example.data.EventAssignment
import com.example.data.MemberProject
import com.example.ui.components.BrandedProgressBar
import com.example.ui.components.ContributionBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventStatusBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MonoTag
import com.example.ui.components.ProjectStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatWhen
import com.example.ui.theme.GeekOrange
import com.example.ui.theme.GeekOrangeContainer
import com.example.ui.theme.GeekTeal

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventsProjectsScreen(
    currentUserId: String,
    isAdmin: Boolean,
    leadDomain: String,
    memberNames: Map<String, String>,
    events: List<ChapterEvent>,
    assignments: List<EventAssignment>,
    projects: List<MemberProject>,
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
    var onlyOpenTeams by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeEvent by remember(initialSelectedEvent) { mutableStateOf(initialSelectedEvent) }
    val tabs = listOf("Events & Roles", "Projects")

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (selectedTab == 0 && isAdmin) {
                FloatingActionButton(
                    onClick = onCreateEvent,
                    containerColor = GeekOrange,
                    contentColor = Color(0xFF280E00),
                    modifier = Modifier.testTag("create_event_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create event")
                }
            } else if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = onCreateProject,
                    containerColor = GeekTeal,
                    contentColor = Color(0xFF041D21),
                    modifier = Modifier.testTag("create_project_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Publish project")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = if (selectedTab == 0) "Events & Role Map" else "Member Projects",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (selectedTab == 0) "Map roles, responsibilities & task progress per event."
                    else "Explore software, AI & design builds by Geek Room BVIMR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("hub_tab_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            AnimatedContent(targetState = selectedTab, label = "events_projects_tab") { tab ->
                if (tab == 0) {
                    if (events.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Event,
                            title = "No events planned yet",
                            message = if (isAdmin) "Tap + to create a hackathon, workshop, or meetup and start mapping crew roles."
                            else "Planned Geek Room BVIMR events and role assignments will show up here.",
                            actionLabel = if (isAdmin) "Create Event" else null,
                            onAction = if (isAdmin) onCreateEvent else null
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(events, key = { it.id }) { event ->
                                val mapped = assignments.filter { it.eventId == event.id }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { activeEvent = event }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            EventStatusBadge(event.statusEnum)
                                            MonoTag(event.typeEnum.label, accent = GeekOrange)
                                        }
                                        Text(event.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                        if (event.subtitle.isNotBlank()) {
                                            Text(event.subtitle, style = MaterialTheme.typography.bodySmall, color = GeekTeal)
                                        }
                                        Text(
                                            event.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = "Venue", tint = GeekOrange, modifier = Modifier.size(15.dp))
                                            Text(
                                                "${event.eventDateLabel} · ${event.venue}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            MonoTag("${mapped.size} roles mapped", accent = MaterialTheme.colorScheme.onSurface)
                                            Text("${event.progressInt}% ready", style = MaterialTheme.typography.labelMedium, color = GeekTeal)
                                        }
                                        BrandedProgressBar(progress = event.progressInt / 100f)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val uriHandler = LocalUriHandler.current
                    if (projects.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Code,
                            title = "Showcase is empty",
                            message = "Publish your apps, AI experiments, open-source tools, or hackathon prototypes to inspire the chapter.",
                            actionLabel = "Add Project",
                            onAction = onCreateProject
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = onlyOpenTeams,
                                    onClick = { onlyOpenTeams = !onlyOpenTeams },
                                    label = { Text("Looking for teammates (${projects.count { it.lookingForTeammates }})") }
                                )
                            }
                            items(projects.filter { !onlyOpenTeams || it.lookingForTeammates }, key = { it.id }) { proj ->
                                val canEdit = isAdmin || proj.ownerUid == currentUserId
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (proj.featured) GeekOrange.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                ProjectStatusBadge(proj.statusEnum)
                                                if (proj.featured) {
                                                    StatusPill("FEATURED", GeekOrange, GeekOrangeContainer)
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isAdmin) {
                                                    IconButton(onClick = { onToggleFeatured(proj) }) {
                                                        Icon(
                                                            imageVector = if (proj.featured) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                            contentDescription = "Toggle featured",
                                                            tint = GeekOrange
                                                        )
                                                    }
                                                }
                                                if (canEdit) {
                                                    IconButton(onClick = { onEditProject(proj) }) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit project")
                                                    }
                                                    IconButton(onClick = { onDeleteProject(proj.id) }) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete project", tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        }
                                        Text(proj.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                                        Text(proj.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        val collaborators = proj.collaboratorUids.mapNotNull { memberNames[it] }
                                        if (collaborators.isNotEmpty()) {
                                            Text("With ${collaborators.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (proj.lookingForTeammates) {
                                            Text(
                                                "Looking for teammates" + if (proj.teammateNote.isBlank()) "" else ": ${proj.teammateNote}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = GeekOrange
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            proj.techStack.forEach { tech -> MonoTag(tech) }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                MemberAvatar(proj.ownerName, size = 28.dp)
                                                Text(
                                                    "by ${proj.ownerName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (proj.repoUrl.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                runCatching {
                                                                    val url = if (proj.repoUrl.startsWith("http")) proj.repoUrl else "https://${proj.repoUrl}"
                                                                    uriHandler.openUri(url)
                                                                }
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(Icons.Rounded.Code, contentDescription = "Repo", tint = GeekTeal, modifier = Modifier.size(14.dp))
                                                            Text("Repo", style = MaterialTheme.typography.labelSmall, color = GeekTeal)
                                                        }
                                                    }
                                                }
                                                if (proj.demoUrl.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                runCatching {
                                                                    val url = if (proj.demoUrl.startsWith("http")) proj.demoUrl else "https://${proj.demoUrl}"
                                                                    uriHandler.openUri(url)
                                                                }
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Demo", tint = GeekOrange, modifier = Modifier.size(14.dp))
                                                            Text("Demo", style = MaterialTheme.typography.labelSmall, color = GeekOrange)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Event Role Map Detail Sheet
    activeEvent?.let { selected ->
        val freshEvent = events.firstOrNull { it.id == selected.id } ?: selected
        val mapped = assignments.filter { it.eventId == freshEvent.id }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = {
                activeEvent = null
                onClearInitialEvent()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EventStatusBadge(freshEvent.statusEnum)
                            if (isAdmin) {
                                IconButton(onClick = { onEditEvent(freshEvent) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit event")
                                }
                            }
                        }
                        Text(freshEvent.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(freshEvent.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MonoTag("${freshEvent.eventDateLabel} · ${freshEvent.venue} · Lead: ${freshEvent.leadName}")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Readiness", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${freshEvent.progressInt}%", style = MaterialTheme.typography.labelMedium, color = GeekTeal)
                        }
                        BrandedProgressBar(progress = freshEvent.progressInt / 100f)
                    }
                }

                item { eventTools(freshEvent) }

                if (isAdmin || leadDomain.isNotBlank()) {
                    item {
                        Button(
                            onClick = { onMapRoleForEvent(freshEvent) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GeekOrange, contentColor = Color(0xFF280E00)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AssignmentInd, contentDescription = "Map role", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Map Member Role & Task", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    SectionHeader(title = "Mapped Crew Roles (${mapped.size})", codeTag = "//roles")
                }

                if (mapped.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AssignmentInd,
                            title = "No roles mapped yet",
                            message = "Assign core or crew members to this event with a clear explanation of what task each person owns."
                        )
                    }
                } else {
                    items(mapped, key = { it.id }) { item ->
                        val isMine = item.memberUid == currentUserId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = canManage(item) || isMine) {
                                    if (canManage(item)) onEditAssignment(item) else onUpdateMyTask(item)
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MemberAvatar(item.memberName, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.memberName, style = MaterialTheme.typography.titleSmall)
                                        Text(item.roleTitle, style = MaterialTheme.typography.bodySmall, color = GeekTeal)
                                    }
                                    ContributionBadge(item.statusEnum)
                                }
                                Text(item.taskDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                item.dueAt?.let { Text("Due ${formatWhen(it)}", style = MaterialTheme.typography.bodySmall, color = GeekOrange) }
                                if (canManage(item)) {
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(onClick = { onEditAssignment(item) }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit assignment")
                                        }
                                        IconButton(onClick = { onDeleteAssignment(item.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete assignment", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
        }
    }
}
