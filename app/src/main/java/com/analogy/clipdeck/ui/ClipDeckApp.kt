package com.analogy.clipdeck.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.analogy.clipdeck.AppContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipDeckApp(
    container: AppContainer,
    onRequestCapture: () -> Unit,
    onRequestGoogleLink: () -> Unit,
) {
    val viewModel: ClipDeckViewModel = viewModel(factory = ClipDeckViewModelFactory(container))
    var screen by rememberSaveable { mutableStateOf(Screen.FEED) }
    var showCaptureSheet by rememberSaveable { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = screen == Screen.FEED,
                        onClick = { screen = Screen.FEED },
                        icon = { Text("≡") },
                        label = { Text("Feed") },
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { showCaptureSheet = true },
                        icon = { Text("+") },
                        label = { Text("Capture") },
                    )
                    NavigationBarItem(
                        selected = screen == Screen.SETTINGS,
                        onClick = { screen = Screen.SETTINGS },
                        icon = { Text("⚙") },
                        label = { Text("Settings") },
                    )
                }
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { showCaptureSheet = true }) {
                    Text("+")
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (screen) {
                    Screen.FEED -> FeedScreen(viewModel)
                    Screen.SETTINGS -> SettingsScreen(viewModel)
                }
                if (showCaptureSheet) {
                    ModalBottomSheet(onDismissRequest = { showCaptureSheet = false }) {
                        CapturePublishSheet(
                            viewModel = viewModel,
                            onRequestCapture = onRequestCapture,
                            onRequestGoogleLink = onRequestGoogleLink,
                        )
                    }
                }
            }
        }
    }
}

private enum class Screen { FEED, SETTINGS }
