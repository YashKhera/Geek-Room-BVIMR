package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.ChapterEvent
import com.example.data.ChapterResource
import com.example.data.EventAssignment
import com.example.data.Meeting
import com.example.data.MemberProfile
import com.example.ui.components.AnimatedKpiCard
import com.example.ui.components.BrandedProgressBar
import com.example.ui.components.ContributionBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EventStatusBadge
import com.example.ui.components.GeekRoomLogoBadge
import com.example.ui.components.MeetingStatusBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MonoTag
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TierBadge
import com.example.ui.components.formatWhen
import com.example.ui.theme.GeekOrange
import com.example.ui.theme.GeekOrangeContainer
import com.example.ui.theme.GeekTeal
import com.example.ui.theme.GeekTealContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalGreenContainer
import com.example.ui.viewmodel.ChapterDashboardStats

@Composable
fun DashboardScreen(
    currentUserId: String,
    currentMember: MemberProfile?,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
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
    onNavigateAdmin: () -> Unit,
    onOpenCheckIn: (Meeting) -> Unit,
    onUpdateMyTask: (EventAssignment) -> Unit,
    onOpenEvent: (ChapterEvent) -> Unit,
    homeTools: @Composable () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val liveMeeting = stats.liveMeeting
    val alreadyCheckedInLive = liveMeeting != null && attendance.any {
        it.meetingId == liveMeeting.id && it.memberUid == currentUserId
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header + Account Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    GeekRoomLogoBadge(modifier = Modifier.size(width = 44.dp, height = 30.dp))
                    Column {
                        Text(
                            text = "GEEK ROOM BVIMR",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "</> chapter.internal.hub",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onEditProfile,
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit my profile",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Welcome Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    GeekTeal.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    GeekOrange.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MemberAvatar(
                                name = currentMember?.displayName ?: "GR",
                                photoUrl = currentMember?.photoUrl.orEmpty(),
                                size = 50.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back,",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = currentMember?.displayName ?: "Chapter Member",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (currentMember != null) {
                                TierBadge(currentMember.tierEnum)
                                MonoTag(currentMember.chapterRole, accent = MaterialTheme.colorScheme.onSurface)
                            }
                            if (isAdmin) {
                                StatusPill("ADMIN", GeekOrange, GeekOrangeContainer, leadingDot = true)
                            }
                        }
                    }
                }
            }
        }

        // Live Meeting Check-In Spotlight
        if (liveMeeting != null) {
            item {
                AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (alreadyCheckedInLive) TerminalGreenContainer.copy(alpha = 0.55f)
                        else GeekTealContainer.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.5.dp,
                            if (alreadyCheckedInLive) TerminalGreen.copy(alpha = 0.55f)
                            else GeekTeal.copy(alpha = 0.7f)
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
                                MeetingStatusBadge(liveMeeting.statusEnum)
                                Text(
                                    text = liveMeeting.meetingDateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = liveMeeting.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LocationOn,
                                    contentDescription = "Venue",
                                    tint = GeekTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = liveMeeting.venue,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (alreadyCheckedInLive) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.TaskAlt,
                                        contentDescription = "Checked in",
                                        tint = TerminalGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Attendance recorded for this session",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TerminalGreen
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onOpenCheckIn(liveMeeting) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GeekTeal,
                                        contentColor = Color(0xFF041D21)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("home_live_checkin_button")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = "Check in", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Check In with Meeting Code", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 Bento KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnimatedKpiCard(
                        title = "Members",
                        value = stats.totalMembers,
                        subtitle = "${stats.coreCount} core · ${stats.crewCount} crew",
                        icon = Icons.Rounded.Groups,
                        accent = GeekTeal,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigatePeople
                    )
                    AnimatedKpiCard(
                        title = "Attendance",
                        value = stats.overallAttendancePercent,
                        suffix = "%",
                        subtitle = "Your score: ${stats.myAttendancePercent}%",
                        icon = Icons.Rounded.HowToReg,
                        accent = TerminalGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateAttendance
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnimatedKpiCard(
                        title = "Events",
                        value = stats.activeEventsCount,
                        subtitle = "${events.size} total planned",
                        icon = Icons.Rounded.Event,
                        accent = GeekOrange,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEvents
                    )
                    AnimatedKpiCard(
                        title = "Projects",
                        value = stats.totalProjectsCount,
                        subtitle = "${stats.shippedProjectsCount} shipped builds",
                        icon = Icons.Rounded.Code,
                        accent = GeekTeal,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEvents
                    )
                }
            }
        }

        item { homeTools() }

        // Admin Shortcut Banner
        if (isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GeekOrangeContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, GeekOrange.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onNavigateAdmin)
                        .testTag("home_admin_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GeekOrange.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = "Admin panel", tint = GeekOrange)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Open Admin Control Panel", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                if (joinRequestCount > 0) "Join requests waiting: $joinRequestCount"
                                else "Manage roster, events, task maps, meetings & resources", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // My Assigned Event Tasks
        item {
            SectionHeader(
                title = "My Event Tasks",
                codeTag = "//tasks",
                actionLabel = "All Events",
                onAction = onNavigateEvents
            )
        }
        if (myAssignments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.TaskAlt,
                    title = "No event tasks assigned yet",
                    message = "When the Core team maps your role to an upcoming Geek Room BVIMR event, your responsibilities appear here."
                )
            }
        } else {
            items(myAssignments.take(3), key = { it.id }) { task ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onUpdateMyTask(task) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.roleTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ContributionBadge(task.statusEnum)
                        }
                        MonoTag(task.eventTitle, accent = GeekOrange)
                        Text(
                            text = task.taskDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        task.dueAt?.let { Text("Due ${formatWhen(it)}", style = MaterialTheme.typography.bodySmall, color = GeekOrange) }
                    }
                }
            }
        }

        // Active Events Progress
        item {
            SectionHeader(
                title = "Event Roadmap",
                codeTag = "//events",
                actionLabel = "View Map",
                onAction = onNavigateEvents
            )
        }
        if (events.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Event,
                    title = "No events scheduled yet",
                    message = if (isAdmin) "Head to the Admin Panel to create your first hackathon, workshop, or speaker session."
                    else "Upcoming Geek Room BVIMR events and role maps will sync here live.",
                    actionLabel = if (isAdmin) "Open Admin" else null,
                    onAction = if (isAdmin) onNavigateAdmin else null
                )
            }
        } else {
            items(events.take(3), key = { it.id }) { event ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenEvent(event) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EventStatusBadge(event.statusEnum)
                            Text(
                                text = "${event.progressInt}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = GeekTeal
                            )
                        }
                        Text(event.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = "${event.eventDateLabel} · ${event.venue} · Lead: ${event.leadName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        BrandedProgressBar(progress = event.progressInt / 100f)
                    }
                }
            }
        }

        // Chapter Resources
        if (resources.isNotEmpty()) {
            item {
                SectionHeader(title = "Chapter Resources", codeTag = "//docs")
            }
            items(resources, key = { it.id }) { res ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                val normalized = if (res.url.startsWith("http")) res.url else "https://${res.url}"
                                uriHandler.openUri(normalized)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.FolderSpecial, contentDescription = res.title, tint = GeekTeal, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(res.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(res.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
