package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.MemberProfile
import com.example.data.attendanceSummaries
import com.example.data.domainLabel
import com.example.data.turnoutOf
import com.example.ui.room.Arrival
import com.example.ui.room.ChapterArrival
import com.example.ui.room.CodeText
import com.example.ui.room.FieldLabel
import com.example.ui.room.ListPadding
import com.example.ui.room.PersonTag
import com.example.ui.room.ReadyBar
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomBottomSheet
import com.example.ui.room.RoomDivider
import com.example.ui.room.RoomFab
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomPage
import com.example.ui.room.RoomRow
import com.example.ui.room.RoomSearch
import com.example.ui.room.RoomSwitcher
import com.example.ui.room.SheetHeading
import com.example.ui.room.SheetText
import com.example.ui.room.StatusTag
import com.example.ui.room.bandButtonColors
import com.example.ui.theme.LocalRoomColors

/** Lists longer than this get a search field. */
internal const val SEARCH_FROM = 10

private val AttendanceTabs = listOf("Sessions", "My Log", "Analytics")

private fun came(records: List<AttendanceRecord>, meetingId: String) = records.count {
    it.meetingId == meetingId && (it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE)
}

private fun whenAndWhere(meeting: Meeting) = listOf(meeting.meetingDateLabel, meeting.venue).filter { it.isNotBlank() }.joinToString(", ")

@Composable
fun AttendanceScreen(
    currentUserId: String,
    isAdmin: Boolean,
    leadDomain: String,
    arrived: ChapterArrival,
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var openMeeting by remember { mutableStateOf<Meeting?>(null) }

    RoomPage(
        title = "Attendance",
        controls = {
            RoomSwitcher(
                AttendanceTabs, AttendanceTabs[selectedTab], { it },
                modifier = Modifier.padding(horizontal = 16.dp),
                tag = { Modifier.testTag("attendance_tab_${it.lowercase().replace(" ", "_")}") }
            ) { selectedTab = AttendanceTabs.indexOf(it) }
        },
        controlsBeside = true,
        fab = if (canCreate && selectedTab == 0) {
            { RoomFab("New meeting", Modifier.testTag("create_meeting_fab"), onCreateMeeting) }
        } else null
    ) {
        AnimatedContent(targetState = selectedTab, label = "attendance_tab_content") { tab ->
            when {
                tab == 0 -> if (!arrived.meetings.complete) WaitingNote(arrived.meetings) else SessionsTab(
                    currentUserId, canCreate, ::canManage, meetings, attendance, arrived.attendance, meetingCodes, onOpenCheckIn
                ) { openMeeting = it }
                !(if (tab == 1) arrived.attendance else arrived.turnout).complete ->
                    WaitingNote(if (tab == 1) arrived.attendance else arrived.turnout)
                tab == 1 -> MyLogTab(attendance.filter { it.memberUid == currentUserId })
                else -> AnalyticsTab(meetings, attendance, members)
            }
        }
    }

    openMeeting?.let { selected ->
        val meeting = meetings.firstOrNull { it.id == selected.id } ?: selected
        RoomBottomSheet(onDismiss = { openMeeting = null }) {
            MeetingDetail(
                meeting = meeting,
                managing = canManage(meeting),
                code = meetingCodes[meeting.id],
                records = attendance.filter { it.meetingId == meeting.id }.associateBy { it.memberUid },
                members = members,
                arrived = arrived.attendance + arrived.members,
                onUpdateStatus = { onUpdateMeetingStatus(meeting.id, it) },
                onMark = { member, status -> onMarkAttendance(meeting, member, status) },
                tools = { meetingTools(meeting, canManage(meeting)) }
            )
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
    attendanceArrived: Arrival,
    meetingCodes: Map<String, String>,
    onCheckIn: (Meeting) -> Unit,
    onOpen: (Meeting) -> Unit
) {
    if (meetings.isEmpty()) {
        RoomNote(
            "No meetings yet",
            if (canCreate) "Plan the first one. Members check in with its code or QR." else "Meetings show up here as soon as they are planned.",
            RoomArt.HOOKS
        )
        return
    }
    val mine = remember(attendance, currentUserId) { attendance.filter { it.memberUid == currentUserId }.associateBy { it.meetingId } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        if (attendanceArrived.error != null) item { FailedNote(attendanceArrived.error, "Attendance did not load") }
        items(meetings, key = { it.id }) { meeting ->
            val record = mine[meeting.id]
            val code: (@Composable () -> Unit)? = if (!canManage(meeting) || meeting.statusEnum == MeetingStatus.CLOSED) null else {
                {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Muted("Check-in code")
                        CodeText(meetingCodes[meeting.id])
                    }
                }
            }
            if (meeting.statusEnum == MeetingStatus.LIVE) {
                LiveSession(meeting, came(attendance, meeting.id), attendanceArrived, record, meetingCodes[meeting.id].takeIf { canManage(meeting) }, onCheckIn, onOpen)
            } else {
                RoomRow(
                    title = meeting.title,
                    detail = listOfNotNull(
                        whenAndWhere(meeting),
                        domainLabel(meeting.domain).takeIf { meeting.domain.isNotBlank() },
                        meeting.agenda.takeIf { it.isNotBlank() }
                    ).joinToString("\n"),
                    detailLines = 4,
                    onClick = { onOpen(meeting) },
                    below = code
                ) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusTag(meeting.statusEnum)
                        if (meeting.statusEnum == MeetingStatus.CLOSED && attendanceArrived.complete) Muted("${came(attendance, meeting.id)} came")
                        if (record != null) Muted("You: ${record.statusEnum.label.lowercase()}")
                    }
                }
                RoomDivider()
            }
        }
    }
}

/** The meeting happening now keeps the band it has on Home. */
@Composable
private fun LiveSession(
    meeting: Meeting,
    cameCount: Int,
    attendanceArrived: Arrival,
    record: AttendanceRecord?,
    code: String?,
    onCheckIn: (Meeting) -> Unit,
    onOpen: (Meeting) -> Unit
) {
    val colors = LocalRoomColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.band)
            .clickable(onClickLabel = "Open meeting") { onOpen(meeting) }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            listOf("Live now", meeting.venue, domainLabel(meeting.domain).takeIf { meeting.domain.isNotBlank() }.orEmpty())
                .filter { it.isNotBlank() }.joinToString(", "),
            style = MaterialTheme.typography.bodyMedium, color = colors.onBand
        )
        Text(meeting.title, style = MaterialTheme.typography.headlineMedium, color = colors.onBand)
        if (meeting.agenda.isNotBlank()) {
            Text(meeting.agenda, style = MaterialTheme.typography.bodyMedium, color = colors.onBand, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val facts = listOfNotNull("$cameCount checked in".takeIf { attendanceArrived.complete }, code?.let { "Code: $it" })
        if (facts.isNotEmpty()) Text(facts.joinToString(". "), style = MaterialTheme.typography.titleSmall, color = colors.onBand)
        if (record == null) {
            Button(
                onClick = { onCheckIn(meeting) },
                // Whether this person is already in is not known until attendance arrives.
                enabled = !attendanceArrived.loading,
                shape = MaterialTheme.shapes.small,
                colors = bandButtonColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp).testTag("session_checkin_${meeting.id}")
            ) { Text(if (attendanceArrived.loading) "Loading" else "Check in", style = MaterialTheme.typography.labelLarge) }
        } else {
            Text("You are marked ${record.statusEnum.label.lowercase()}", style = MaterialTheme.typography.labelLarge, color = colors.onBand)
        }
    }
}

@Composable
private fun MyLogTab(records: List<AttendanceRecord>) {
    if (records.isEmpty()) {
        RoomNote("Nothing in your log yet", "Check in at a live meeting and it is recorded here.", RoomArt.HOOKS)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        items(records, key = { it.id }) { record ->
            RoomRow(record.meetingTitle, detail = "${record.methodEnum.label}, ${record.domainEnum.label}") { StatusTag(record.statusEnum) }
            RoomDivider()
        }
    }
}

@Composable
private fun AnalyticsTab(meetings: List<Meeting>, attendance: List<AttendanceRecord>, members: List<MemberProfile>) {
    val held = remember(members, meetings, attendance) {
        meetings.filter { it.statusEnum != MeetingStatus.SCHEDULED }.map { it to turnoutOf(it, members, attendance) }
    }
    if (held.isEmpty()) {
        RoomNote("Not enough data yet", "Turnout shows up here after the first meeting.", RoomArt.HOOKS)
        return
    }
    val ranked = remember(members, meetings, attendance) {
        val summaries = attendanceSummaries(members, meetings, attendance)
        members.map { it to summaries.getValue(it.id) }.sortedByDescending { it.second.attended }.take(12)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item { SheetHeading("Turnout by meeting") }
        items(held, key = { it.first.id }) { (meeting, turnout) ->
            RoomRow(
                meeting.title,
                detail = "${turnout.came} of ${turnout.expected} expected",
                below = { ReadyBar(turnout.percent) }
            ) { Text("${turnout.percent}%", style = MaterialTheme.typography.titleLarge) }
        }
        item {
            RoomDivider()
            SheetHeading("Most regular members")
        }
        items(ranked, key = { "rank_${it.first.id}" }) { (member, summary) ->
            RoomRow(
                member.displayName,
                detail = "${member.chapterRole}, ${summary.attended} of ${summary.attended + summary.absent} meetings",
                detailLines = 2,
                leading = { PersonTag(member.displayName, member.photoUrl) },
                below = { ReadyBar(summary.percent ?: 0) }
            ) { Text(summary.percent?.let { "$it%" } ?: "None yet", style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
internal fun MeetingDetail(
    meeting: Meeting,
    managing: Boolean,
    code: String?,
    records: Map<String, AttendanceRecord>,
    members: List<MemberProfile>,
    arrived: Arrival,
    onUpdateStatus: (MeetingStatus) -> Unit,
    onMark: (MemberProfile, AttendanceStatus) -> Unit,
    tools: @Composable () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = members.filter { it.displayName.contains(query.trim(), ignoreCase = true) }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusTag(meeting.statusEnum)
                Text(meeting.title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Muted(whenAndWhere(meeting))
                if (meeting.agenda.isNotBlank()) Text(meeting.agenda, style = MaterialTheme.typography.bodyLarge)
                if (managing) {
                    FieldLabel("Meeting is", Modifier.padding(top = 6.dp))
                    RoomSwitcher(MeetingStatus.entries, meeting.statusEnum, { it.label }, role = Role.RadioButton, onSelect = onUpdateStatus)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Muted("Check-in code")
                        CodeText(code)
                    }
                }
            }
        }
        item { Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { tools() } }
        item {
            val present = records.values.count { it.statusEnum == AttendanceStatus.PRESENT || it.statusEnum == AttendanceStatus.LATE }
            RoomDivider()
            SheetHeading("Roll call", note = "$present here".takeIf { arrived.complete })
        }
        if (!arrived.complete) {
            item { WaitingNote(arrived) }
        } else if (managing && members.isNotEmpty()) {
            if (members.size > SEARCH_FROM) item {
                RoomSearch("Search by name", query, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { query = it }
            }
            if (shown.isEmpty()) item { SheetText("Nobody has that name.") }
            items(shown, key = { it.id }) { member ->
                RoomRow(
                    member.displayName,
                    detail = member.chapterRole,
                    leading = { PersonTag(member.displayName, member.photoUrl) },
                    below = {
                        RoomSwitcher(
                            AttendanceStatus.entries, records[member.id]?.statusEnum, { it.label },
                            role = Role.RadioButton, textStyle = MaterialTheme.typography.labelMedium
                        ) { onMark(member, it) }
                    }
                )
                RoomDivider()
            }
        } else if (records.isEmpty()) {
            item { SheetText("Nobody has checked in yet. When the meeting is live, use its code or QR.") }
        } else {
            items(records.values.toList(), key = { it.id }) { record ->
                RoomRow(record.memberName, detail = record.methodEnum.label, leading = { PersonTag(record.memberName) }) {
                    StatusTag(record.statusEnum)
                }
                RoomDivider()
            }
        }
    }
}
