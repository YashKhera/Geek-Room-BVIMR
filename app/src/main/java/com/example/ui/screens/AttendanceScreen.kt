package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.attendanceSummaries
import com.example.data.domainLabel
import com.example.ui.components.AttendanceBadge
import com.example.ui.components.BrandedProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MeetingStatusBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MonoTag
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GeekOrange
import com.example.ui.theme.GeekTeal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    currentUserId: String,
    isAdmin: Boolean,
    leadDomain: String,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>,
    members: List<MemberProfile>,
    meetingCodes: Map<String, String>,
    onOpenCheckIn: (Meeting) -> Unit,
    onCreateMeeting: () -> Unit,
    onUpdateMeetingStatus: (String, MeetingStatus) -> Unit,
    onMarkAttendance: (Meeting, MemberProfile, AttendanceStatus) -> Unit,
    meetingTools: @Composable (Meeting, Boolean) -> Unit
) {
    fun canManage(meeting: Meeting) = isAdmin || (leadDomain.isNotBlank() && meeting.domain == leadDomain)
    val canCreate = isAdmin || leadDomain.isNotBlank()
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeMeetingSheet by remember { mutableStateOf<Meeting?>(null) }

    val tabs = listOf("Sessions", "My Log", "Analytics")

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canCreate) {
                FloatingActionButton(
                    onClick = onCreateMeeting,
                    containerColor = GeekTeal,
                    contentColor = Color(0xFF041D21),
                    modifier = Modifier.testTag("create_meeting_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Schedule meeting")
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
                    text = "Attendance Hub",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Track meeting roll calls, live check-in codes & participation rates.",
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
                        modifier = Modifier.testTag("attendance_tab_${label.lowercase().replace(" ", "_")}")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            AnimatedContent(targetState = selectedTab, label = "attendance_tab_content") { tab ->
                when (tab) {
                    0 -> SessionsTab(
                        currentUserId = currentUserId,
                        canCreate = canCreate,
                        canManage = ::canManage,
                        meetings = meetings,
                        attendance = attendance,
                        meetingCodes = meetingCodes,
                        onOpenCheckIn = onOpenCheckIn,
                        onOpenMeetingDetail = { activeMeetingSheet = it },
                        onCreateMeeting = onCreateMeeting
                    )

                    1 -> MyAttendanceLogTab(
                        currentUserId = currentUserId,
                        attendance = attendance
                    )

                    else -> AttendanceAnalyticsTab(
                        meetings = meetings,
                        attendance = attendance,
                        members = members
                    )
                }
            }
        }
    }

    activeMeetingSheet?.let { selected ->
        val freshMeeting = meetings.firstOrNull { it.id == selected.id } ?: selected
        val managing = canManage(freshMeeting)
        val meetingRecords = attendance.filter { it.meetingId == freshMeeting.id }
            .associateBy { it.memberUid }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { activeMeetingSheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MeetingStatusBadge(freshMeeting.statusEnum)
                            if (managing) MonoTag("CODE: ${meetingCodes[freshMeeting.id] ?: "…"}", accent = GeekOrange)
                        }
                        Text(freshMeeting.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        if (freshMeeting.agenda.isNotBlank()) {
                            Text(freshMeeting.agenda, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${freshMeeting.meetingDateLabel} · ${freshMeeting.venue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item { meetingTools(freshMeeting, managing) }

                if (managing) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Session State", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MeetingStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = freshMeeting.statusEnum == st,
                                        onClick = { onUpdateMeetingStatus(freshMeeting.id, st) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    val presentCount = meetingRecords.values.count {
                        it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE
                    }
                    SectionHeader(
                        title = "Roll Call ($presentCount present)",
                        codeTag = "//logs"
                    )
                }

                if (managing && members.isNotEmpty()) {
                    items(members, key = { it.id }) { member ->
                        val rec = meetingRecords[member.id]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MemberAvatar(member.displayName, member.photoUrl, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text(member.chapterRole, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (rec != null) AttendanceBadge(rec.statusEnum)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        AttendanceStatus.PRESENT to "P",
                                        AttendanceStatus.LATE to "L",
                                        AttendanceStatus.EXCUSED to "E",
                                        AttendanceStatus.ABSENT to "A"
                                    ).forEach { (st, code) ->
                                        FilterChip(
                                            selected = rec?.statusEnum == st,
                                            onClick = { onMarkAttendance(freshMeeting, member, st) },
                                            label = { Text(code) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val recordsList = meetingRecords.values.toList()
                    if (recordsList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.HowToReg,
                                title = "No check-ins yet",
                                message = "Use the session check-in code once the meeting goes live."
                            )
                        }
                    } else {
                        items(recordsList, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MemberAvatar(rec.memberName, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.memberName, style = MaterialTheme.typography.titleSmall)
                                        Text(rec.methodEnum.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    AttendanceBadge(rec.statusEnum)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionsTab(
    currentUserId: String,
    canCreate: Boolean,
    canManage: (Meeting) -> Boolean,
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>,
    meetingCodes: Map<String, String>,
    onOpenCheckIn: (Meeting) -> Unit,
    onOpenMeetingDetail: (Meeting) -> Unit,
    onCreateMeeting: () -> Unit
) {
    if (meetings.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.CalendarMonth,
            title = "No meetings scheduled",
            message = if (canCreate) "Tap + to schedule your first Geek Room BVIMR meeting with a check-in code."
            else "Chapter meetings and live attendance sessions will appear here.",
            actionLabel = if (canCreate) "Schedule Meeting" else null,
            onAction = if (canCreate) onCreateMeeting else null
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(meetings, key = { it.id }) { mtg ->
            val count = attendance.count {
                it.meetingId == mtg.id &&
                    (it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE)
            }
            val checkedIn = attendance.any { it.meetingId == mtg.id && it.memberUid == currentUserId }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (mtg.statusEnum == MeetingStatus.LIVE) GeekTeal.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onOpenMeetingDetail(mtg) }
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
                        MeetingStatusBadge(mtg.statusEnum)
                        MonoTag("$count checked in", accent = TerminalGreen)
                    }
                    if (mtg.domain.isNotBlank()) MonoTag(domainLabel(mtg.domain))
                    Text(mtg.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (mtg.agenda.isNotBlank()) {
                        Text(
                            mtg.agenda,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = "Time", tint = GeekTeal, modifier = Modifier.size(15.dp))
                            Text(mtg.meetingDateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = "Venue", tint = GeekOrange, modifier = Modifier.size(15.dp))
                            Text(mtg.venue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (canManage(mtg)) {
                        MonoTag("SESSION CODE: ${meetingCodes[mtg.id] ?: "…"}", accent = GeekOrange)
                    }

                    if (mtg.statusEnum == MeetingStatus.LIVE && !checkedIn) {
                        Button(
                            onClick = { onOpenCheckIn(mtg) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GeekTeal, contentColor = Color(0xFF041D21)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("session_checkin_${mtg.id}")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "Check in", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check In Now", fontWeight = FontWeight.Bold)
                        }
                    } else if (checkedIn) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Checked in", tint = TerminalGreen, modifier = Modifier.size(18.dp))
                            Text("You're marked for this session", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily), color = TerminalGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyAttendanceLogTab(
    currentUserId: String,
    attendance: List<AttendanceRecord>
) {
    val myLogs = remember(attendance, currentUserId) {
        attendance.filter { it.memberUid == currentUserId }
    }
    if (myLogs.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.HowToReg,
            title = "No attendance history yet",
            message = "Check in during a live Geek Room BVIMR meeting to start building your participation streak."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(myLogs, key = { it.id }) { log ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(log.meetingTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "${log.methodEnum.label} · ${log.domainEnum.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AttendanceBadge(log.statusEnum)
                }
            }
        }
    }
}

@Composable
private fun AttendanceAnalyticsTab(
    meetings: List<Meeting>,
    attendance: List<AttendanceRecord>,
    members: List<MemberProfile>
) {
    if (meetings.isEmpty() && members.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.Analytics,
            title = "Not enough data yet",
            message = "Once meetings and check-ins are logged, live attendance participation bars will render here."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionHeader(title = "By Meeting", codeTag = "//turnout") }
        items(meetings, key = { it.id }) { mtg ->
            val present = attendance.count {
                it.meetingId == mtg.id &&
                    (it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE)
            }
            val denom = members.size.coerceAtLeast(1)
            val pct = ((present * 100f) / denom).toInt().coerceIn(0, 100)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(mtg.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$present / ${members.size} ($pct%)", style = MaterialTheme.typography.labelMedium, color = GeekTeal)
                    }
                    BrandedProgressBar(progress = pct / 100f)
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(title = "Top Active Members", codeTag = "//streak")
        }
        val summaries = attendanceSummaries(members, meetings, attendance)
        val ranked = members.map { it to summaries.getValue(it.id) }
            .sortedByDescending { it.second.attended }.take(12)

        items(ranked, key = { it.first.id }) { (member, summary) ->
            val pct = summary.percent ?: 0
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MemberAvatar(member.displayName, member.photoUrl, size = 32.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(member.chapterRole, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${summary.attended}/${summary.attended + summary.absent}", style = MaterialTheme.typography.labelMedium, color = GeekOrange)
                    }
                    BrandedProgressBar(progress = pct / 100f, height = 6.dp)
                }
            }
        }
    }
}
