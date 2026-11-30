package com.analogy.clipdeck.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.clipdeck.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.clipdeck.sdk.core.youtube.FeedSortOption
import com.analogy.clipdeck.sdk.core.youtube.YouTubeEra
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedAudit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ClipDeckViewModel,
    thumbnails: YouTubeThumbnailCache,
    favoritesOnly: Boolean = false,
) {
    val clips by (if (favoritesOnly) viewModel.favorites else viewModel.clips)
        .collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val era by viewModel.era.collectAsStateWithLifecycle()
    val cutoffDate by viewModel.eraCutoffDate.collectAsStateWithLifecycle()
    val audit by viewModel.feedAudit.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val loadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val allCaughtUp by viewModel.isAllCaughtUp.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var sortExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(favoritesOnly, allCaughtUp, loadingMore, listState, viewModel) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisibleIndex = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisibleIndex to info.totalItemsCount
        }.collect { (lastVisibleIndex, totalItems) ->
            if (
                !favoritesOnly &&
                !allCaughtUp &&
                !loadingMore &&
                totalItems > 0 &&
                lastVisibleIndex >= totalItems - 4
            ) {
                viewModel.loadMore()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            if (favoritesOnly) "Star" else "True Skate Sandbox",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            modifier = Modifier.padding(12.dp),
        )

        if (!favoritesOnly) {
            FeedAuditPill(audit)

            Text(
                "Clip era",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(YouTubeEra.entries) { item ->
                    FilterChip(
                        selected = era == item,
                        onClick = { viewModel.setEra(item) },
                        label = { Text(item.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
            Text(
                "New Era starts $cutoffDate (UTC); earlier clips are Pre-App.",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        if (favoritesOnly) {
            Text(
                "Favorite True Skate clips",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    FilterChip(
                        selected = true,
                        onClick = { sortExpanded = true },
                        label = { Text(sort.label, maxLines = 1, softWrap = false) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Sort options",
                            )
                        },
                    )
                    DropdownMenu(
                        expanded = sortExpanded,
                        onDismissRequest = { sortExpanded = false },
                        modifier = Modifier.wrapContentSize(Alignment.TopEnd),
                    ) {
                        FeedSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label, maxLines = 1, softWrap = false) },
                                onClick = {
                                    sortExpanded = false
                                    viewModel.setSort(option)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (refreshing && clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (clips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (favoritesOnly) {
                        "No favorite clips yet. Tap the star on a video to add it."
                    } else {
                        "No clips for this era, cutoff, or sort. Try another one."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(clips, key = { _, clip -> clip.videoId + clip.title }) { _, clip ->
                    YouTubeClipCard(
                        clip = clip,
                        thumbnails = thumbnails,
                        onPlay = { viewModel.openPlayer(clip) },
                        onFavorite = { viewModel.toggleFavorite(clip.videoId) },
                    )
                }
                if (!favoritesOnly && loadingMore && !allCaughtUp) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Text(
                                "Loading more clips...",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
                if (!favoritesOnly && allCaughtUp) {
                    item {
                        Text(
                            "All caught up",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedAuditPill(audit: YouTubeFeedAudit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        FilterChip(
            selected = expanded,
            onClick = { expanded = !expanded },
            label = {
                Text(
                    audit.summary(),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = "Feed audit",
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = if (expanded) "Collapse feed audit" else "Expand feed audit",
                )
            },
        )

        if (expanded) {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("fetcher: ${audit.fetcherMode}", style = MaterialTheme.typography.labelSmall)
                    Text("query: ${audit.lastQuery.ifBlank { "none" }}", style = MaterialTheme.typography.labelSmall)
                    Text("raw fetched: ${audit.rawFetched}", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "dropped by True Skate: ${audit.drops.nonTrueSkate}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        "dropped by blacklist: ${audit.drops.blacklist}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text("dropped by era: ${audit.drops.era}", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "dropped by sort window: ${audit.drops.sortWindow}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        "dropped by category: ${audit.drops.feedFilter}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        "final visible: ${audit.visiblePostFilter}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text("nextPageToken: ${audit.tokenStatus}", style = MaterialTheme.typography.labelSmall)
                    if (audit.errors.isNotEmpty()) {
                        Text(
                            "errors: ${audit.errors.joinToString(" | ")}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText("ClipDeckFeedAudit", audit.details()),
                                )
                                Toast.makeText(context, "Copied ClipDeckFeedAudit", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Text("[📋 Copy Feed Diagnostic]")
                    }
                }
            }
        }
    }
}
