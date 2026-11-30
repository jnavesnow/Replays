package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.analogy.clipdeck.AppContainer
import com.analogy.clipdeck.sdk.core.trueskate.AppTab

@Composable
fun ClipDeckApp(
    container: AppContainer,
    onRequestImport: () -> Unit,
) {
    val viewModel: ClipDeckViewModel = viewModel(factory = ClipDeckViewModelFactory(container))
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val selectedClip by viewModel.selectedClip.collectAsStateWithLifecycle()

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            bottomBar = {
                NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                    AppTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { viewModel.selectTab(item) },
                            icon = { Text(item.icon) },
                            label = { Text(item.label, maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when (tab) {
                    AppTab.HOME -> HomeScreen(viewModel, container.thumbnails, onRequestImport)
                    AppTab.CHAT -> ChatScreen(viewModel, container.thumbnails)
                    AppTab.MESSAGES -> MessagesScreen(viewModel, container.thumbnails)
                    AppTab.SETTINGS -> SettingsScreen(viewModel)
                }
                if (selectedClip != null) {
                    LightweightPlayerSheet(viewModel)
                }
                ClipPickerSheet(viewModel, container.thumbnails)
            }
        }
    }
}
