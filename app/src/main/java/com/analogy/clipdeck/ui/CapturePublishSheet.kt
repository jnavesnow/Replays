package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.core.YouTubePrivacy

@Composable
fun CapturePublishSheet(
    viewModel: ClipDeckViewModel,
    onRequestCapture: () -> Unit,
    onRequestGoogleLink: () -> Unit,
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val identity by viewModel.identity.collectAsStateWithLifecycle()
    val recordingPath by viewModel.recordingPath.collectAsStateWithLifecycle()
    val trim by viewModel.trimRange.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf(YouTubePrivacy.UNLISTED) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Quick Capture & Publish", style = MaterialTheme.typography.titleLarge)

        if (!feedState.termsAccepted) {
            Text("Accept the EULA / UGC Terms before your first post. You must own the gameplay you upload.")
            Button(onClick = { viewModel.acceptTerms() }) {
                Text("Accept EULA & UGC Terms")
            }
        } else {
            if (identity.youtubeLink == null) {
                Button(onClick = onRequestGoogleLink) {
                    Text("Link YouTube Channel (optional)")
                }
                Text("Without a linked channel you can still capture and trim clips locally.")
            } else {
                Text("Linked channel: ${identity.youtubeLink?.channelTitle ?: identity.youtubeLink?.channelId}")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRequestCapture) {
                    Text("Record replay")
                }
                if (recordingPath != null) {
                    Button(onClick = { viewModel.stopRecording() }) {
                        Text("Stop recording")
                    }
                }
            }

            recordingPath?.let { path ->
                Text("Recording saved: ${path.substringAfterLast('/')}")
                Text("Trim start: ${trim.startMs / 1000}s")
                Slider(
                    value = trim.startMs.toFloat(),
                    onValueChange = { viewModel.updateTrimStart(it.toLong()) },
                    valueRange = 0f..60_000f,
                )
                Text("Trim end: ${trim.endMs / 1000}s")
                Slider(
                    value = trim.endMs.toFloat(),
                    onValueChange = { viewModel.updateTrimEnd(it.toLong()) },
                    valueRange = 0f..60_000f,
                )
                Button(onClick = { viewModel.applyTrim() }) {
                    Text("Apply trim preview")
                }

                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Clip title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { privacy = YouTubePrivacy.UNLISTED },
                        colors = if (privacy == YouTubePrivacy.UNLISTED) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                    ) {
                        Text("Unlisted (default)")
                    }
                    Button(
                        onClick = { privacy = YouTubePrivacy.PUBLIC },
                        colors = if (privacy == YouTubePrivacy.PUBLIC) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
                    ) {
                        Text("Public")
                    }
                }

                Button(
                    onClick = { viewModel.publish(title, privacy) },
                    enabled = !busy && identity.canUploadToYouTube,
                ) {
                    Text(if (busy) "Publishing…" else "Publish to YouTube")
                }
                if (!identity.canUploadToYouTube) {
                    Text("Link your YouTube channel to enable publishing.")
                }
            }
        }
    }
}
