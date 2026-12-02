package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.trueskatereplays.sdk.android.youtube.YouTubeThumbnailCache

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipPickerSheet(
    viewModel: TrueSkateReplaysViewModel,
    thumbnails: YouTubeThumbnailCache,
) {
    val target by viewModel.pickerTarget.collectAsStateWithLifecycle()
    if (target == null) return
    val clips by viewModel.allClips.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = { viewModel.dismissPicker() },
        containerColor = TrueSkateReplaysBlack.Surface,
        contentColor = TrueSkateReplaysBlack.TextPrimary,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text("Attach a True Skate YouTube clip")
            LazyColumn {
                items(clips, key = { it.videoId + it.title }) { clip ->
                    YouTubeClipCard(
                        clip = clip,
                        thumbnails = thumbnails,
                        compact = true,
                        onPlay = { viewModel.attachClip(clip) },
                        onFavorite = { viewModel.toggleFavorite(clip.videoId) },
                    )
                }
            }
        }
    }
}
