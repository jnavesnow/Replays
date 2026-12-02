package com.analogy.trueskatereplays.sdk.core.trueskate

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTab(val label: String, val icon: String) {
    HOME("Home", "⌂"),
    CHAT("Chat", "◍"),
    STAR("Star", "★"),
    NOTIFICATIONS("Notifications", "🔔"),
    SETTINGS("Settings", "⚙"),
}

enum class AppDestination {
    HOME,
    MESSAGES,
    STAR,
    NOTIFICATIONS,
    SETTINGS,
}

val AppTab.destination: AppDestination
    get() = when (this) {
        AppTab.HOME -> AppDestination.HOME
        AppTab.CHAT -> AppDestination.MESSAGES
        AppTab.STAR -> AppDestination.STAR
        AppTab.NOTIFICATIONS -> AppDestination.NOTIFICATIONS
        AppTab.SETTINGS -> AppDestination.SETTINGS
    }

class AppTabState(initial: AppTab = AppTab.HOME) {
    private val _tab = MutableStateFlow(initial)
    val tab: StateFlow<AppTab> = _tab.asStateFlow()

    fun select(tab: AppTab) {
        _tab.value = tab
    }

    fun isSelected(tab: AppTab): Boolean = _tab.value == tab
}
