package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.techBlueprintBackground
import com.example.ui.theme.GeekTeal
import com.example.ui.viewmodel.AccessState

/** Shown instead of the app until the signed-in user has access. */
@Composable
fun AccessScreen(
    state: AccessState,
    email: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .techBlueprintBackground()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).testTag("access_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val (title, message) = when (state) {
                AccessState.Loading, AccessState.Approved -> "Loading your profile" to ""
                AccessState.Pending -> "Waiting for approval" to
                    "Your request to join Geek Room BVIMR has been sent. This page opens the app as soon as an admin approves you."
                AccessState.Removed -> "No access" to
                    "Your membership has been removed. Contact a chapter admin if you think this is a mistake."
                is AccessState.Error -> "Could not load your profile" to state.message
            }
            if (state is AccessState.Loading) CircularProgressIndicator(color = GeekTeal)
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            if (message.isNotEmpty()) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (email.isNotBlank()) {
                Text(
                    "Signed in as $email",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state is AccessState.Error) {
                Button(onClick = onRetry) { Text("Try again") }
            }
            TextButton(onClick = onSignOut) { Text("Sign out") }
        }
    }
}
