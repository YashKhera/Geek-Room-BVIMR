package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChapterRepository
import com.example.data.Meeting
import com.example.data.MeetingStatus
import com.example.data.QrPayload
import com.example.data.RsvpResponse
import com.example.data.UiState
import com.example.data.encodeQr
import com.example.ui.components.QrImage
import com.example.ui.components.addToPhoneCalendar
import com.example.ui.room.CodeText
import com.example.ui.room.FieldLabel
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomQuietButton
import com.example.ui.room.RoomSwitcher
import com.example.ui.viewmodel.ChapterViewModel
import com.example.ui.viewmodel.CommunityViewModel
import kotlinx.coroutines.delay

/** RSVP, minutes, calendar and QR controls shown inside the meeting sheet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingTools(
    meeting: Meeting,
    canManage: Boolean,
    currentUserId: String,
    code: String?,
    chapterVm: ChapterViewModel,
    communityVm: CommunityViewModel,
    onEdit: (Meeting) -> Unit
) {
    val context = LocalContext.current
    val rsvpState by remember(meeting.id) { communityVm.rsvps(meeting.id) }
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)
    val rsvps = (rsvpState as? UiState.Success)?.data.orEmpty()
    var showQr by remember { mutableStateOf(false) }
    var editMinutes by remember { mutableStateOf(false) }
    val isLive = meeting.statusEnum == MeetingStatus.LIVE

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canManage && isLive) RoomButton("Show check-in QR", Modifier.fillMaxWidth()) { showQr = true }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canManage) RoomQuietButton("Edit meeting") { onEdit(meeting) }
            if (canManage) RoomQuietButton(if (meeting.minutes.isBlank()) "Write minutes" else "Edit minutes") { editMinutes = true }
            meeting.startsAt?.takeIf { meeting.statusEnum == MeetingStatus.SCHEDULED }?.let { startsAt ->
                RoomQuietButton("Add to phone calendar") { addToPhoneCalendar(context, meeting.title, meeting.venue, startsAt) }
            }
        }

        if (meeting.statusEnum != MeetingStatus.CLOSED) {
            val mine = rsvps.firstOrNull { it.memberUid == currentUserId }?.responseEnum
            FieldLabel("Are you coming?")
            RoomSwitcher(
                RsvpResponse.entries, mine,
                text = { it.label },
                role = Role.RadioButton
            ) { communityVm.setRsvp(meeting.id, it) }
            if (!canManage && rsvps.isNotEmpty()) Muted(RsvpResponse.entries.joinToString(", ") { option -> "${option.label}: ${rsvps.count { it.responseEnum == option }}" })
            (rsvpState as? UiState.Error)?.let { Muted(it.message) }
        }
        if (canManage && rsvps.isNotEmpty()) {
            RsvpResponse.entries.forEach { option ->
                val names = rsvps.filter { it.responseEnum == option }.map { it.memberName }.sorted()
                if (names.isNotEmpty()) Muted("${option.label} (${names.size}): ${names.joinToString(", ")}")
            }
        }

        if (meeting.minutes.isNotBlank()) {
            Text("Minutes", style = MaterialTheme.typography.titleMedium)
            Text(meeting.minutes, style = MaterialTheme.typography.bodyLarge)
        }
    }

    if (showQr && isLive) CheckInQrDialog(meeting, code, chapterVm) { showQr = false }

    if (editMinutes) {
        var text by remember { mutableStateOf(meeting.minutes) }
        FormDialog(
            title = "Meeting minutes",
            saveLabel = "Save",
            canSave = text.trim() != meeting.minutes,
            onDismiss = { editMinutes = false },
            onSave = { communityVm.saveMinutes(meeting, text) { editMinutes = false } }
        ) {
            Field("Decisions, discussion and next steps", text, singleLine = false) { text = it.take(4000) }
        }
    }
}

/** Changes the code while it is open, so a photo of the QR is useless a minute later. */
@Composable
private fun CheckInQrDialog(meeting: Meeting, code: String?, chapterVm: ChapterViewModel, onDismiss: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(meeting.id) {
        while (true) {
            chapterVm.rotateMeetingCode(meeting)
            delay(ChapterRepository.CODE_ROTATION_SECONDS * 1000)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check in: ${meeting.title}") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (code == null) {
                    CircularProgressIndicator()
                } else {
                    QrImage(encodeQr(QrPayload.CheckIn(meeting.id, code)), Modifier.fillMaxWidth().aspectRatio(1f))
                    CodeText(code, large = true)
                }
                Muted("In the app, tap Check in and scan this, or type the code. It changes every 30 seconds.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
