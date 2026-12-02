package com.analogy.trueskatereplays.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.analogy.trueskatereplays.AppContainer
import com.analogy.trueskatereplays.sdk.core.trueskate.AppTab

@Composable
fun TrueSkateReplaysApp(container: AppContainer) {
    val viewModel: TrueSkateReplaysViewModel = viewModel(factory = TrueSkateReplaysViewModelFactory(container))
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val selectedClip by viewModel.selectedClip.collectAsStateWithLifecycle()

    MaterialTheme(colorScheme = TrueSkateReplaysBlackColorScheme) {
        Box(modifier = Modifier.fillMaxSize().background(TrueSkateReplaysBlack.Canvas)) {
            Scaffold(
                containerColor = TrueSkateReplaysBlack.Canvas,
                contentColor = TrueSkateReplaysBlack.TextPrimary,
                bottomBar = {
                    Surface(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                        color = TrueSkateReplaysBlack.Surface,
                        contentColor = TrueSkateReplaysBlack.TextPrimary,
                        tonalElevation = 3.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(TrueSkateReplaysBlack.Border),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppTab.entries.forEach { item ->
                                val selected = tab == item
                                val color = if (selected) {
                                    TrueSkateReplaysBlack.Accent
                                } else {
                                    TrueSkateReplaysBlack.TextSecondary
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { viewModel.selectTab(item) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = tabIcon(item, selected),
                                        contentDescription = item.label,
                                        tint = color,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    when (tab) {
                        AppTab.HOME -> HomeScreen(viewModel, container.thumbnails)
                        AppTab.CHAT -> MessagesScreen(viewModel)
                        AppTab.STAR -> HomeScreen(viewModel, container.thumbnails, favoritesOnly = true)
                        AppTab.NOTIFICATIONS -> NotificationsScreen(viewModel, container.thumbnails)
                        AppTab.SETTINGS -> SettingsScreen(viewModel)
                    }
                    ClipPickerSheet(viewModel, container.thumbnails)
                }
            }
            if (selectedClip != null) {
                YouTubePlayerSheet(viewModel) { }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> Icons.Rounded.Home
    AppTab.CHAT -> Icons.AutoMirrored.Rounded.Chat
    AppTab.STAR -> Icons.Rounded.Star
    AppTab.NOTIFICATIONS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
    AppTab.SETTINGS -> Icons.Rounded.Settings
}
