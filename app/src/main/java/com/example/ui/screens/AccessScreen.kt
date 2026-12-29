package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.room.BrandRow
import com.example.ui.room.RoomSheet
import com.example.ui.theme.LocalRoomColors
import com.example.ui.viewmodel.AccessState

/** What someone sees between signing in and being let into the room. */
@Composable
fun AccessScreen(
    state: AccessState,
    email: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onRequestToJoin: () -> Unit,
    openEvents: @Composable () -> Unit
) {
    val colors = LocalRoomColors.current
    val (title, message) = when (state) {
        AccessState.Loading, AccessState.Approved -> "Opening the room" to ""
        AccessState.Guest -> "Welcome" to
            "Part of Geek Room BVIMR? Ask to join and an admin will approve you. Here for an event? Register below."
        AccessState.Pending -> "Waiting for approval" to
            "Your request to join has been sent. The room opens here as soon as an admin approves you."
        AccessState.Removed -> "No access" to
            "Your membership has been removed. Contact a chapter admin if you think this is a mistake."
        is AccessState.Error -> "Could not load your profile" to state.message
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(Modifier.widthIn(max = 560.dp).verticalScroll(rememberScrollState()).testTag("access_screen")) {
            BrandRow { TextButton(onClick = onSignOut) { Text("Sign out", color = MaterialTheme.colorScheme.onBackground) } }
            Column(
                Modifier.fillMaxWidth().padding(top = 10.dp).background(colors.band).padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = colors.onBand, modifier = Modifier.semantics { heading() })
                if (state is AccessState.Loading) {
                    LinearProgressIndicator(color = colors.bandAction, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                }
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodyLarge, color = colors.onBand)
                if (email.isNotBlank()) Text("Signed in as $email", style = MaterialTheme.typography.bodySmall, color = colors.onBand)
                val action: Triple<String, () -> Unit, String>? = when (state) {
                    is AccessState.Error -> Triple("Try again", onRetry, "retry_profile")
                    AccessState.Guest -> Triple("Request to join", onRequestToJoin, "request_to_join")
                    else -> null
                }
                if (action != null) {
                    Button(
                        onClick = action.second,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.bandAction, contentColor = colors.onBandAction),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 52.dp).testTag(action.third)
                    ) { Text(action.first, style = MaterialTheme.typography.labelLarge) }
                }
            }
            if (state is AccessState.Guest || state is AccessState.Pending || state is AccessState.Removed) {
                RoomSheet(Modifier.padding(16.dp)) { openEvents() }
            }
        }
    }
}
