package com.analogy.clipdeck.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(viewModel: ClipDeckViewModel) {
    val state by viewModel.feedState.collectAsStateWithLifecycle()
    val identity by viewModel.identity.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun openLink(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

        Text("Legal & Privacy", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { openLink("https://www.youtube.com/t/terms") }) {
            Text("YouTube Terms of Service")
        }
        Button(onClick = { openLink("https://policies.google.com/privacy") }) {
            Text("Google Privacy Policy")
        }

        Text("Blocked Creators", style = MaterialTheme.typography.titleMedium)
        if (state.blockedCreators.isEmpty()) {
            Text("No creators blocked.")
        } else {
            state.blockedCreators.forEach { creatorId ->
                Row {
                    Text(creatorId, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.unblockCreator(creatorId) }) {
                        Text("Unblock")
                    }
                }
            }
        }

        Text("YouTube Channel", style = MaterialTheme.typography.titleMedium)
        Text(if (identity.canUploadToYouTube) "Linked" else "Not linked")
        Button(
            onClick = { viewModel.revokeYouTubeLink() },
            enabled = identity.canUploadToYouTube,
        ) {
            Text("Revoke YouTube Link")
        }
    }
}
