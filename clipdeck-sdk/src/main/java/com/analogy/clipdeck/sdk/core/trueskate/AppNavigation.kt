package com.analogy.clipdeck.sdk.core.trueskate

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTab(val label: String, val icon: String) {
    HOME("Home", "⌂"),
    CHAT("Chat", "◍"),
    FAVORITES("Favorites", "★"),
    MESSAGES("Messages", "✉"),
    SETTINGS("Settings", "⚙"),
}

class AppTabState(initial: AppTab = AppTab.HOME) {
    private val _tab = MutableStateFlow(initial)
    val tab: StateFlow<AppTab> = _tab.asStateFlow()

    fun select(tab: AppTab) {
        _tab.value = tab
    }

    fun isSelected(tab: AppTab): Boolean = _tab.value == tab
}
