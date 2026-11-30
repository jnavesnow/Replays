package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackLogic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ClipDeckViewModel) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val export by viewModel.export.collectAsStateWithLifecycle()
    val permission by viewModel.permissionGranted.collectAsStateWithLifecycle()
    val clips by viewModel.allClips.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ClipDeck Settings", style = MaterialTheme.typography.titleLarge)

        Text("True Skate scanning", style = MaterialTheme.typography.titleMedium)
        Text("Package: com.trueaxis.trueskate")
        Text("Video access: ${if (permission) "Granted" else "Needed"} · ${clips.size} clip(s) found")
        Button(onClick = { viewModel.refresh() }) { Text("Scan True Skate folder") }

        Text("Default playback", style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Loop clips", modifier = Modifier.weight(1f))
            Switch(checked = playback.loop, onCheckedChange = { viewModel.setLoop(it) })
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Muted by default", modifier = Modifier.weight(1f))
            Switch(checked = playback.muted, onCheckedChange = { viewModel.setMuted(it) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlaybackLogic.SPEEDS.forEach { speed ->
                FilterChip(
                    selected = playback.speed == speed,
                    onClick = { viewModel.setSpeed(speed) },
                    label = { Text(speed.label) },
                )
            }
        }

        Text("Thumbnail cache", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { viewModel.clearThumbnailCache() }) { Text("Clear thumbnail cache") }

        Text("Export preferences", style = MaterialTheme.typography.titleMedium)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Include spot / trick metadata", modifier = Modifier.weight(1f))
            Switch(
                checked = export.includeMetadata,
                onCheckedChange = { viewModel.setExportPreferences(export.copy(includeMetadata = it)) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("MP4", "Original").forEach { format ->
                FilterChip(
                    selected = export.format == format,
                    onClick = { viewModel.setExportPreferences(export.copy(format = format)) },
                    label = { Text(format) },
                )
            }
        }
    }
}
