package com.analogy.clipdeck.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.analogy.clipdeck.AppContainer
import com.analogy.clipdeck.sdk.core.trueskate.AppTab

@Composable
fun ClipDeckApp(container: AppContainer) {
    val viewModel: ClipDeckViewModel = viewModel(factory = ClipDeckViewModelFactory(container))
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val selectedClip by viewModel.selectedClip.collectAsStateWithLifecycle()

    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                bottomBar = {
                    Surface(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                        tonalElevation = 3.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppTab.entries.forEach { item ->
                                val selected = tab == item
                                val color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { viewModel.selectTab(item) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box {
                                        Icon(
                                            imageVector = tabIcon(item, selected),
                                            contentDescription = item.label,
                                            tint = color,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Text(
                                        item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(top = 2.dp),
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
                        AppTab.CHAT -> MessagesScreen(viewModel, container.thumbnails)
                        AppTab.STAR -> HomeScreen(viewModel, container.thumbnails, favoritesOnly = true)
                        AppTab.NOTIFICATIONS -> NotificationsScreen(viewModel, container.thumbnails)
                        AppTab.SETTINGS -> SettingsScreen(viewModel)
                    }
                    ClipPickerSheet(viewModel, container.thumbnails)
                }
            }
            if (selectedClip != null) {
                YouTubePlayerScreen(viewModel, container.thumbnails)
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
