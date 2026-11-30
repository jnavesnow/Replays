package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackLogic
import com.analogy.clipdeck.sdk.core.youtube.YouTubeEraFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ClipDeckViewModel) {
    val blacklist by viewModel.blacklist.collectAsStateWithLifecycle()
    val cutoffDate by viewModel.eraCutoffDate.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val export by viewModel.export.collectAsStateWithLifecycle()
    var newTag by rememberSaveable { mutableStateOf("") }
    var cutoffInput by rememberSaveable(cutoffDate) { mutableStateOf(cutoffDate) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ClipDeck Settings", style = MaterialTheme.typography.titleLarge)

        Text("YouTube tag blacklist", style = MaterialTheme.typography.titleMedium)
        Text("Titles, tags, channels, and descriptions matching these terms are hidden instantly.")
        Row(modifier = Modifier.fillMaxWidth()) {
            TextField(
                value = newTag,
                onValueChange = { newTag = it },
                label = { Text("Add tag") },
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                viewModel.addBlacklistTag(newTag)
                newTag = ""
            }) { Text("Add") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            blacklist.forEach { tag ->
                FilterChip(
                    selected = true,
                    onClick = { viewModel.removeBlacklistTag(tag) },
                    label = { Text("$tag ×", maxLines = 1) },
                )
            }
        }
        Button(onClick = { viewModel.resetBlacklist() }) { Text("Restore Defaults") }

        Text("App era cutoff", style = MaterialTheme.typography.titleMedium)
        Text(
            "New Era (Post-App) starts on this date (UTC); earlier clips appear in Pre-App Archive. Format: yyyy-MM-dd.",
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = cutoffInput,
                onValueChange = { cutoffInput = it },
                label = { Text("Cutoff date") },
                singleLine = true,
                isError = YouTubeEraFilter.parseCutoff(cutoffInput) == null,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { viewModel.setEraCutoff(cutoffInput) }) { Text("Save") }
        }
        Button(onClick = { viewModel.resetEraCutoff() }) {
            Text("Use default (${YouTubeEraFilter.DEFAULT_CUTOFF_DATE})")
        }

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
            Text("Include True Skate metadata", modifier = Modifier.weight(1f))
            Switch(
                checked = export.includeMetadata,
                onCheckedChange = { viewModel.setExportPreferences(export.copy(includeMetadata = it)) },
            )
        }
    }
}
