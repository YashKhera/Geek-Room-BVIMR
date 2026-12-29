package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.room.BrandRow
import com.example.ui.room.RoomData
import com.example.ui.room.RoomScene
import com.example.ui.room.rememberRoomScene
import com.example.ui.theme.LocalRoomColors
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        // Wait for first frame transaction to commit before binding Credential Manager IPC
        withFrameNanos { }
        delay(350L)
        attemptAutoSignIn(
            context = context,
            credentialManager = CredentialManager.create(context),
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { }
        )
    }

    val signIn = {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = CredentialManager.create(context),
            scope = scope,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            onAuthCancelled = { isLoading = false }
        )
    }
    // Nobody is signed in, so there is no chapter data to show: the lamp is on and the hooks are free.
    val scene = rememberRoomScene()
    AuthContent(isLoading, errorMessage, signIn) { modifier ->
        RoomScene(
            state = scene,
            data = RoomData(live = true),
            night = LocalRoomColors.current.dark,
            onOpen = null,
            description = "The Geek Room, with the lamp on.",
            modifier = modifier
        )
    }
}

@Composable
internal fun AuthContent(isLoading: Boolean, errorMessage: String?, onSignIn: () -> Unit, room: @Composable (Modifier) -> Unit) {
    val colors = LocalRoomColors.current
    val panel: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.background(colors.band).padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Come on in", style = MaterialTheme.typography.displayMedium, color = colors.onBand, modifier = Modifier.semantics { heading() })
            Text(
                "Meetings, events, projects and people of Geek Room BVIMR, in one place.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onBand
            )
            if (errorMessage != null) {
                Text(
                    errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.small)
                        .padding(12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Button(
                onClick = onSignIn,
                enabled = !isLoading,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.bandAction,
                    contentColor = colors.onBandAction,
                    disabledContainerColor = colors.bandAction.copy(alpha = .6f),
                    disabledContentColor = colors.onBandAction
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 54.dp).testTag("google_sign_in_button")
            ) { Text(if (isLoading) "Signing in" else "Sign in with Google", style = MaterialTheme.typography.labelLarge) }
            Text(
                "New here, or only coming to an event? Sign in the same way.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onBand
            )
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (maxWidth >= 640.dp) {
            Column(Modifier.widthIn(max = 1100.dp).align(Alignment.Center).verticalScroll(rememberScrollState()).padding(16.dp)) {
                BrandRow()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    room(Modifier.weight(1.3f).aspectRatio(1.3f))
                    panel(Modifier.weight(1f).clip(MaterialTheme.shapes.small))
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().heightIn(min = maxHeight).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                BrandRow()
                room(Modifier.fillMaxWidth().padding(vertical = 12.dp).aspectRatio(1.2f))
                panel(Modifier.fillMaxWidth())
            }
        }
    }
}
