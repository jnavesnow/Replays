package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.analogy.trueskatereplays.sdk.android.youtube.YouTubeThumbnailCache
import com.analogy.trueskatereplays.sdk.core.youtube.FeedSortOption
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: TrueSkateReplaysViewModel,
    thumbnails: YouTubeThumbnailCache,
    favoritesOnly: Boolean = false,
) {
    val clips by (if (favoritesOnly) viewModel.favorites else viewModel.clips)
        .collectAsStateWithLifecycle()
    val followedChannels by viewModel.followedChannels.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val refreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val loadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val allCaughtUp by viewModel.isAllCaughtUp.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var sortExpanded by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val filteredClips = remember(query, clips) { filterClips(clips, query) }
    val refreshState = rememberPullToRefreshState()
    val hapticFeedback = LocalHapticFeedback.current
    var refreshThresholdReached by remember { mutableStateOf(false) }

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

    LaunchedEffect(refreshState.distanceFraction) {
        val reached = refreshState.distanceFraction >= 1f
        if (reached && !refreshThresholdReached) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        refreshThresholdReached = reached
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (favoritesOnly) {
                Text(
                    text = "Favourites",
                    color = TrueSkateReplaysBlack.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Replays",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                val widestSortLabel = remember { FeedSortOption.entries.maxBy { sortOptionLabel(it).length }.let(::sortOptionLabel) }
                Box(modifier = Modifier.weight(1f).wrapContentSize(Alignment.TopStart)) {
                    FilterChip(
                        selected = true,
                        onClick = { sortExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text(
                                    text = widestSortLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = Color.Transparent,
                                )
                                Text(
                                    text = sortOptionLabel(sort),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        },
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
                        modifier = Modifier.wrapContentSize(Alignment.TopStart),
                    ) {
                        FeedSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        sortOptionLabel(option),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                onClick = {
                                    sortExpanded = false
                                    viewModel.setSort(option)
                                },
                            )
                        }
                    }
                }
            }

            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    color = TrueSkateReplaysBlack.TextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                ),
                cursorBrush = SolidColor(TrueSkateReplaysBlack.TextPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TrueSkateReplaysBlack.ChatSurface, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search clips",
                            tint = TrueSkateReplaysBlack.TextTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    "Search clips...",
                                    color = TrueSkateReplaysBlack.TextTertiary,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = TrueSkateReplaysBlack.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                },
            )
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { viewModel.refresh() },
            state = refreshState,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            indicator = {},
        ) {
            val density = LocalDensity.current
            val rawFraction = refreshState.distanceFraction.coerceAtLeast(0f)
            val dampedFraction = if (rawFraction <= 1f) rawFraction else 1f + (rawFraction - 1f) * 0.35f
            val pullOffset = with(density) { dampedFraction * 56.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .align(Alignment.TopCenter),
                contentAlignment = Alignment.Center,
            ) {
                if (refreshing && clips.isNotEmpty()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = TrueSkateReplaysBlack.Accent,
                        strokeWidth = 2.dp,
                    )
                } else if (!refreshing) {
                    val progress = refreshState.distanceFraction.coerceIn(0f, 1f)
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = TrueSkateReplaysBlack.TextSecondary,
                        modifier = Modifier.size(24.dp).graphicsLayer {
                            alpha = progress
                            rotationZ = progress * 180f
                        },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = pullOffset },
            ) {
                if (refreshing && clips.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (favoritesOnly) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text("Followed channels", style = MaterialTheme.typography.titleMedium, color = TrueSkateReplaysBlack.TextPrimary)
                        }
                        if (followedChannels.isEmpty()) {
                            item {
                                Text("No followed channels yet. Tap Follow on a video.", style = MaterialTheme.typography.bodySmall, color = TrueSkateReplaysBlack.TextSecondary)
                            }
                        } else {
                            itemsIndexed(followedChannels.toList().sorted()) { _, channel ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(channel, modifier = Modifier.weight(1f), color = TrueSkateReplaysBlack.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TextButton(onClick = { viewModel.toggleFollowChannel(channel) }) {
                                        Text("Following", color = TrueSkateReplaysBlack.Accent)
                                    }
                                }
                            }
                        }
                        item {
                            Text("Starred clips", style = MaterialTheme.typography.titleMedium, color = TrueSkateReplaysBlack.TextPrimary, modifier = Modifier.padding(top = 8.dp))
                        }
                        if (filteredClips.isEmpty()) {
                            item {
                                Text("No favourite clips yet. Tap the star on a video.", style = MaterialTheme.typography.bodySmall, color = TrueSkateReplaysBlack.TextSecondary)
                            }
                        } else {
                            itemsIndexed(filteredClips, key = { _, clip -> "fav-${clip.videoId}" }) { _, clip ->
                                YouTubeClipCard(
                                    clip = clip,
                                    thumbnails = thumbnails,
                                    onPlay = { viewModel.openPlayer(clip) },
                                    onFavorite = { viewModel.toggleFavorite(clip.videoId) },
                                )
                            }
                        }
                    }
                } else if (clips.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "No True Skate clips loaded yet. Pull to refresh.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else if (filteredClips.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "No clips match \"${query.trim()}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TrueSkateReplaysBlack.TextSecondary,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(filteredClips, key = { _, clip -> clip.videoId + clip.title }) { _, clip ->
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
    }
}

@Composable
private fun searchFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = TrueSkateReplaysBlack.ChatSurface,
    unfocusedContainerColor = TrueSkateReplaysBlack.ChatSurface,
    disabledContainerColor = TrueSkateReplaysBlack.ChatSurface,
    focusedTextColor = TrueSkateReplaysBlack.TextPrimary,
    unfocusedTextColor = TrueSkateReplaysBlack.TextPrimary,
    disabledTextColor = TrueSkateReplaysBlack.TextTertiary,
    cursorColor = TrueSkateReplaysBlack.TextPrimary,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)

private fun sortOptionLabel(option: FeedSortOption): String =
    if (option == FeedSortOption.MOST_RECENT) "Recents" else option.label

private fun filterClips(clips: List<YouTubeClip>, query: String): List<YouTubeClip> {
    val term = query.trim()
    if (term.isBlank()) return clips
    return clips.filter { clip ->
        clip.title.contains(term, ignoreCase = true) ||
            clip.channel.contains(term, ignoreCase = true) ||
            clip.description.contains(term, ignoreCase = true) ||
            clip.tags.any { it.contains(term, ignoreCase = true) } ||
            clip.matchedTrueSkateTags.any { it.contains(term, ignoreCase = true) }
    }
}
