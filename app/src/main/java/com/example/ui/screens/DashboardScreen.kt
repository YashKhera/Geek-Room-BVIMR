package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.ChapterEvent
import com.example.data.ChapterResource
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.ui.components.formatWhen
import com.example.ui.room.Arrival
import com.example.ui.room.BrandRow
import com.example.ui.room.ChapterArrival
import com.example.ui.room.NameTag
import com.example.ui.room.ReadyBar
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomData
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomHeading
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomScene
import com.example.ui.room.RoomSheet
import com.example.ui.room.RoomSpot
import com.example.ui.room.bandButtonColors
import com.example.ui.room.initialsOf
import com.example.ui.room.rememberRoomScene
import com.example.ui.theme.LocalRoomColors
import com.example.ui.viewmodel.ChapterDashboardStats

private val Edge = 16.dp

@Composable
fun DashboardScreen(
    currentUserId: String,
    currentMember: MemberProfile?,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    arrived: ChapterArrival,
    room: RoomData,
    meetings: List<Meeting>,
    joinRequestCount: Int,
    stats: ChapterDashboardStats,
    events: List<ChapterEvent>,
    myAssignments: List<EventAssignment>,
    attendance: List<AttendanceRecord>,
    resources: List<ChapterResource>,
    onToggleTheme: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateAttendance: () -> Unit,
    onNavigatePeople: () -> Unit,
    onNavigateEvents: () -> Unit,
    onNavigateProjects: () -> Unit,
    onNavigateAdmin: () -> Unit,
    onOpenCheckIn: (Meeting) -> Unit,
    onUpdateMyTask: (EventAssignment) -> Unit,
    onOpenEvent: (ChapterEvent) -> Unit,
    homeTools: @Composable () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val liveMeeting = stats.liveMeeting
    val myRecord = liveMeeting?.let { live -> attendance.firstOrNull { it.meetingId == live.id && it.memberUid == currentUserId } }
    val nextMeeting = remember(meetings) {
        meetings.filter { it.statusEnum == MeetingStatus.SCHEDULED }
            .minByOrNull { it.startsAt?.seconds ?: Long.MAX_VALUE }
    }
    val scene = rememberRoomScene()
    val roomView: @Composable (Modifier) -> Unit = { modifier ->
        RoomScene(
            state = scene,
            data = room,
            night = isDarkTheme,
            onOpen = { spot ->
                when (spot) {
                    RoomSpot.PEOPLE -> onNavigateAttendance()
                    RoomSpot.EVENTS -> onNavigateEvents()
                    RoomSpot.PROJECTS -> onNavigateProjects()
                }
            },
            modifier = modifier,
            waiting = arrived.all.loading
        )
    }
    val nowBand: @Composable (Modifier) -> Unit = { modifier ->
        NowBand(arrived, liveMeeting, myRecord, nextMeeting, onOpenCheckIn, onNavigateAttendance, modifier)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 640.dp
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item(key = "header") {
                HomeHeader(currentMember, isAdmin, isDarkTheme, onToggleTheme, onEditProfile, onSignOut)
            }
            item(key = "room") {
                if (wide) {
                    Row(Modifier.padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically) {
                        roomView(Modifier.weight(1.25f).aspectRatio(1.3f))
                        nowBand(Modifier.weight(1f).clip(MaterialTheme.shapes.small))
                    }
                } else {
                    roomView(Modifier.fillMaxWidth().aspectRatio(1.33f))
                }
            }
            if (!wide) item(key = "now") { nowBand(Modifier) }

            arrived.all.error?.let { message ->
                item(key = "error") {
                    Column(Modifier.padding(horizontal = Edge, vertical = 12.dp)) { FailedNote(message, "Some of this page did not load") }
                }
            }

            if (room.here.isNotEmpty()) item(key = "people") { InTheRoom(room, currentUserId, onNavigateAttendance) }

            item(key = "tasks") {
                Section {
                    RoomHeading("My tasks", action = "All events", onAction = onNavigateEvents)
                    when {
                        myAssignments.isNotEmpty() -> RoomSheet {
                            myAssignments.take(3).forEachIndexed { i, task ->
                                if (i > 0) RoomDivider()
                                RoomRow(
                                    title = task.roleTitle,
                                    detail = listOfNotNull(task.eventTitle, task.dueAt?.let { "Due ${formatWhen(it)}" }).joinToString("\n"),
                                    detailLines = 3,
                                    onClick = { onUpdateMyTask(task) },
                                    below = task.taskDescription.takeIf { it.isNotBlank() }?.let { text ->
                                        { Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                    }
                                ) { Text(task.statusEnum.label, style = MaterialTheme.typography.labelMedium) }
                            }
                        }
                        !arrived.roles.complete -> Waiting(arrived.roles)
                        else -> RoomNote("No tasks for you yet", "When the Core Team gives you a role in an event, it shows up here.", RoomArt.BENCH)
                    }
                }
            }

            item(key = "events") {
                Section {
                    RoomHeading("Event readiness", action = "See events", onAction = onNavigateEvents)
                    when {
                        events.isNotEmpty() -> RoomSheet {
                            events.take(3).forEachIndexed { i, event ->
                                if (i > 0) RoomDivider()
                                RoomRow(
                                    title = event.title,
                                    detail = listOf(event.statusEnum.label, event.eventDateLabel, event.venue)
                                        .filter { it.isNotBlank() }.joinToString(", ") +
                                        if (event.leadName.isNotBlank()) "\nLead: ${event.leadName}" else "",
                                    detailLines = 3,
                                    onClick = { onOpenEvent(event) },
                                    below = { ReadyBar(event.progressInt) }
                                ) { Text("${event.progressInt}%", style = MaterialTheme.typography.titleLarge) }
                            }
                        }
                        !arrived.events.complete -> Waiting(arrived.events)
                        isAdmin -> RoomNote("No events yet", "Create the first hackathon, workshop or speaker session.", RoomArt.RODS, "Open Admin", onNavigateAdmin)
                        else -> RoomNote("No events yet", "Upcoming events and their roles will show up here.", RoomArt.RODS)
                    }
                }
            }

            item(key = "tools") { Section { homeTools() } }

            item(key = "chapter") {
                Section {
                    RoomHeading("The chapter")
                    RoomSheet {
                        ChapterRow("Members", arrived.members, "${stats.coreCount} Core Team, ${stats.crewCount} Crew", "${stats.totalMembers}", onNavigatePeople)
                        RoomDivider()
                        // A first meeting that is still live has no turnout yet.
                        if (meetings.none { it.statusEnum == MeetingStatus.CLOSED }) {
                            ChapterRow("Attendance", arrived.turnout, "Starts after the first meeting closes", "", onNavigateAttendance)
                        } else {
                            ChapterRow("Attendance", arrived.turnout, "Yours is ${stats.myAttendancePercent}%", "${stats.overallAttendancePercent}%", onNavigateAttendance)
                        }
                        RoomDivider()
                        ChapterRow("Events", arrived.events, "${events.size} in total", "${stats.activeEventsCount} active", onNavigateEvents)
                        RoomDivider()
                        ChapterRow("Projects", arrived.projects, "${stats.shippedProjectsCount} shipped", "${stats.totalProjectsCount}", onNavigateProjects)
                        if (isAdmin) {
                            RoomDivider()
                            RoomRow(
                                title = "Admin",
                                detail = if (joinRequestCount > 0) "Join requests waiting: $joinRequestCount"
                                else "Roster, meetings, events, roles and resources",
                                icon = Icons.Outlined.Tune,
                                onClick = onNavigateAdmin,
                                modifier = Modifier.testTag("home_admin_shortcut")
                            ) { Forward() }
                        }
                    }
                }
            }

            if (resources.isNotEmpty()) {
                item(key = "resources") {
                    Section {
                        RoomHeading("Resources")
                        RoomSheet {
                            resources.forEachIndexed { i, res ->
                                if (i > 0) RoomDivider()
                                RoomRow(
                                    title = res.title,
                                    detail = res.summary,
                                    detailLines = 2,
                                    onClick = {
                                        runCatching { uriHandler.openUri(if (res.url.startsWith("http")) res.url else "https://${res.url}") }
                                    }
                                ) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Opens a link", modifier = Modifier.size(20.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(Modifier.padding(start = Edge, end = Edge, top = 18.dp)) { content() }
}

@Composable
private fun Forward() = Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))

@Composable
private fun Waiting(arrival: Arrival) = RoomSheet { if (arrival.error != null) RoomRow("Did not load") else LoadingRow() }

@Composable
private fun ChapterRow(title: String, arrival: Arrival, detail: String, value: String, onClick: () -> Unit) {
    val shown = if (arrival.error != null) "Did not load" else if (arrival.loading) "Loading" else detail
    RoomRow(title, detail = shown, onClick = onClick) {
        if (value.isNotEmpty() && arrival.complete) Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun HomeHeader(
    member: MemberProfile?,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    BrandRow {
        Box {
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClickLabel = "Open account menu") { open = true }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 10.dp)
                    .testTag("account_menu_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    member?.displayName?.trim()?.substringBefore(' ')?.take(12)?.ifBlank { null } ?: "Account",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                if (member != null) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(member.chapterRole.ifBlank { null }, member.tierEnum.label, "Admin".takeIf { isAdmin })
                                .distinct().joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val item: @Composable (String, ImageVector, String, () -> Unit) -> Unit = { label, icon, tag, action ->
                    DropdownMenuItem(
                        text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = { Icon(icon, contentDescription = null) },
                        onClick = {
                            open = false
                            action()
                        },
                        modifier = Modifier.testTag(tag)
                    )
                }
                item("Edit my profile", Icons.Outlined.Edit, "edit_profile_button", onEditProfile)
                item(
                    if (isDarkTheme) "Turn the lights on" else "Turn the lights off",
                    if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    "theme_toggle_button",
                    onToggleTheme
                )
                item("Sign out", Icons.AutoMirrored.Outlined.Logout, "sign_out_button", onSignOut)
            }
        }
    }
}

/** What is happening now: check in, or see what is next. */
@Composable
private fun NowBand(
    arrived: ChapterArrival,
    live: Meeting?,
    myRecord: AttendanceRecord?,
    next: Meeting?,
    onCheckIn: (Meeting) -> Unit,
    onOpenAttendance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRoomColors.current
    val meeting = live ?: next
    val line = when {
        live != null -> listOf("Live now", live.venue)
        next != null -> listOf("Next", next.startsAt?.let { formatWhen(it) } ?: next.meetingDateLabel, next.venue)
        else -> emptyList()
    }.filter { it.isNotBlank() }.joinToString(", ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.band)
            .then(if (live == null) Modifier.clickable(onClickLabel = "Open attendance", onClick = onOpenAttendance) else Modifier)
            .padding(horizontal = Edge, vertical = 16.dp)
    ) {
        if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.onBand)
        Text(
            meeting?.title ?: when {
                arrived.meetings.error != null -> "Meetings did not load"
                arrived.meetings.loading -> "Opening the room"
                else -> "No meeting planned"
            },
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onBand
        )
        if (live == null) return@Column
        Spacer(Modifier.height(12.dp))
        if (myRecord == null) {
            Button(
                onClick = { onCheckIn(live) },
                // Whether this person is already in is not known until attendance arrives.
                enabled = !arrived.attendance.loading,
                shape = MaterialTheme.shapes.small,
                colors = bandButtonColors(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("home_live_checkin_button")
            ) { Text(if (arrived.attendance.loading) "Loading" else "Check in", style = MaterialTheme.typography.labelLarge) }
        } else {
            Row(
                Modifier.heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.onBand)
                Text(
                    when (myRecord.statusEnum) {
                        AttendanceStatus.PRESENT -> "You are checked in"
                        AttendanceStatus.LATE -> "You are checked in, marked late"
                        AttendanceStatus.EXCUSED -> "You are marked excused"
                        AttendanceStatus.ABSENT -> "You are marked absent"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onBand
                )
            }
        }
    }
}

/** Name tags of the people who came, the user's own first. */
@Composable
private fun InTheRoom(room: RoomData, currentUserId: String, onOpenAttendance: () -> Unit) {
    val here = remember(room, currentUserId) { room.here.sortedByDescending { it.id == currentUserId } }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Open attendance", onClick = onOpenAttendance)
            .padding(horizontal = Edge)
            .padding(top = 10.dp, bottom = 6.dp)
    ) {
        RoomHeading(if (room.live) "In the room" else "At the last meeting", note = "${here.size} of ${room.people.size}")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val slots = ((maxWidth + 14.dp) / (58.dp + 14.dp)).toInt().coerceIn(3, 10)
            val shown = if (here.size > slots) here.take(slots - 1) else here
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = if (here.size >= slots) Arrangement.SpaceBetween else Arrangement.spacedBy(14.dp)
            ) {
                shown.forEachIndexed { i, person ->
                    NameTag(initialsOf(person.name), person.name, i, swing = room.live && person.id == currentUserId)
                }
                val more = here.size - shown.size
                if (more > 0) NameTag("+$more", "and $more more", 1)
            }
        }
    }
}
