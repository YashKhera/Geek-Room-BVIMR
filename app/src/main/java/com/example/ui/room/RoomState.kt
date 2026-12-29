package com.example.ui.room

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import com.example.data.UiState
import kotlinx.coroutines.delay

/** Whether what a screen is about to say can be trusted: an empty list proves nothing until it has arrived. */
data class Arrival(val loading: Boolean = false, val error: String? = null) {
    val complete: Boolean get() = !loading && error == null

    /** For anything worked out from both lists. */
    operator fun plus(other: Arrival) = Arrival(loading || other.loading, error ?: other.error)

    companion object {
        fun of(state: UiState<*>) = Arrival(state is UiState.Loading, (state as? UiState.Error)?.message)
    }
}

/** One [Arrival] for each list the app shell loads, so a list that fails only affects what needs it. */
data class ChapterArrival(
    val members: Arrival = Arrival(),
    val meetings: Arrival = Arrival(),
    val attendance: Arrival = Arrival(),
    val events: Arrival = Arrival(),
    val roles: Arrival = Arrival(),
    val projects: Arrival = Arrival(),
    val resources: Arrival = Arrival()
) {
    val all: Arrival get() = members + meetings + attendance + events + roles + projects + resources
    val turnout: Arrival get() = members + meetings + attendance
}

/** Asks for the lists that failed again. Null where there is nothing to ask. */
val LocalRetry = staticCompositionLocalOf<(() -> Unit)?> { null }

/** The answer to the last thing the user did, for sheets and dialogs that cover the main window. */
data class RoomFeedback(
    val busy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val snackbars: SnackbarHostState? = null,
    val clear: () -> Unit = {}
)

val LocalFeedback = compositionLocalOf { RoomFeedback() }

/** Long enough for a slow connection. After it the button works again, because offline saves never answer. */
private const val SEND_WAIT_MS = 10_000L

/** [active] from the tap until the answer, so one tap cannot save twice. [slow] when no answer came. */
class Sending internal constructor(val active: Boolean, private val late: Boolean, val start: () -> Unit) {
    val slow: String? get() = if (late) "No answer yet. Check your connection before you try again." else null
}

@Composable
fun rememberSending(): Sending {
    val feedback = LocalFeedback.current
    var sent by remember { mutableStateOf(false) }
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { feedback.clear() }
    LaunchedEffect(feedback.busy) {
        if (!feedback.busy) {
            sent = false
            late = false
        }
    }
    LaunchedEffect(sent) {
        if (sent) {
            delay(SEND_WAIT_MS)
            sent = false
            late = true
        }
    }
    return Sending(sent && feedback.busy, late) {
        feedback.clear()
        sent = true
        late = false
    }
}
