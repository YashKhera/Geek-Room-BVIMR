package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.ui.room.Arrival
import com.example.ui.room.LocalFeedback
import com.example.ui.room.LocalRetry
import com.example.ui.room.RoomArt
import com.example.ui.room.RoomButton
import com.example.ui.room.RoomField
import com.example.ui.room.RoomNote
import com.example.ui.room.RoomRow
import com.example.ui.room.rememberSending
import com.example.ui.theme.LocalRoomColors

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** A list on its way: the bar moves, so it does not read as an ordinary row. */
@Composable
internal fun LoadingRow() {
    RoomRow("Loading", detail = "Getting the latest from the chapter", below = {
        LinearProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            trackColor = LocalRoomColors.current.track,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            modifier = Modifier.fillMaxWidth()
        )
    })
}

@Composable
internal fun FailedNote(message: String, title: String = "This did not load") {
    val retry = LocalRetry.current
    // The shared network message is written for saving; nothing was being saved here.
    val reason = if (message.startsWith("Network unavailable")) "Check your connection, then try again." else message
    RoomNote(title, reason, action = "Try again".takeIf { retry != null }, onAction = { retry?.invoke() })
}

/** Stands in for a list that is still on the way, or could not be loaded. */
@Composable
internal fun WaitingNote(arrival: Arrival) {
    if (arrival.error != null) FailedNote(arrival.error) else LoadingRow()
}

/** Loading, error and empty handling for one list. Not lazy, so it can sit inside other lists. */
@Composable
internal fun <T> Loaded(
    state: UiState<List<T>>,
    emptyTitle: String,
    emptyText: String,
    art: RoomArt = RoomArt.BOARD,
    content: @Composable (List<T>) -> Unit
) {
    when (state) {
        UiState.Loading -> LoadingRow()
        is UiState.Error -> FailedNote(state.message)
        is UiState.Success -> if (state.data.isEmpty()) RoomNote(emptyTitle, emptyText, art) else content(state.data)
    }
}

/** What went wrong with the last try, inside the dialog that is covering the main window. */
@Composable
internal fun DialogError(own: String? = null) {
    val feedback = LocalFeedback.current
    val message = own ?: feedback.message.takeIf { feedback.isError } ?: return
    Text(
        message,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
internal fun ConfirmDialog(title: String, text: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Asks before something is deleted. One per screen; [ask] opens it. */
@Stable
internal class DeleteQuestion {
    internal class Question(val title: String, val text: String, val label: String, val onDelete: () -> Unit)

    internal var open by mutableStateOf<Question?>(null)

    fun ask(title: String, text: String, label: String = "Delete", onDelete: () -> Unit) {
        open = Question(title, text, label, onDelete)
    }
}

@Composable
internal fun rememberDeleteQuestion(): DeleteQuestion {
    val state = remember { DeleteQuestion() }
    state.open?.let { ConfirmDialog(it.title, it.text, it.label, { state.open = null }, it.onDelete) }
    return state
}

/** Small form in a dialog that scrolls when the keyboard is open. */
@Composable
internal fun FormDialog(
    title: String,
    saveLabel: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sending = rememberSending()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
                DialogError(sending.slow)
            }
        },
        confirmButton = {
            RoomButton(if (sending.active) "Saving" else saveLabel, enabled = canSave && !sending.active) {
                sending.start()
                onSave()
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun Field(label: String, value: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    RoomField(label, value, lines = if (singleLine) 1 else 6, onChange = onChange)
}

/** Links are often saved without the https part. */
internal fun webLink(url: String): String = if (url.startsWith("http")) url else "https://$url"
