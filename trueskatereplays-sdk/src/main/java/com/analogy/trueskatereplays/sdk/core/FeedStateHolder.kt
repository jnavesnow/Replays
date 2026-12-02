package com.analogy.trueskatereplays.sdk.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val tab: FeedTab = FeedTab.TRENDING,
    val clips: List<ClipItem> = emptyList(),
    val blockedCreators: Set<String> = emptySet(),
    val termsAccepted: Boolean = false,
    val isRefreshing: Boolean = false,
    val message: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FeedStateHolder(
    private val repository: ClipFeedRepository,
    private val moderation: ModerationManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val selectedTab = MutableStateFlow(FeedTab.TRENDING)
    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(
                selectedTab.flatMapLatest { tab -> repository.observe(tab) },
                moderation.snapshot,
            ) { clips, moderationState ->
                FeedUiState(
                    tab = selectedTab.value,
                    clips = clips,
                    blockedCreators = moderationState.blockedCreatorIds,
                    termsAccepted = moderationState.acceptedTermsVersion == ModerationManager.CURRENT_TERMS_VERSION,
                )
            }.collect { next ->
                _state.value = next.copy(
                    isRefreshing = _state.value.isRefreshing,
                    message = _state.value.message,
                )
            }
        }
    }

    fun selectTab(tab: FeedTab) {
        selectedTab.value = tab
        _state.update { it.copy(tab = tab) }
    }

    suspend fun refresh() {
        _state.update { it.copy(isRefreshing = true) }
        val result = repository.refresh()
        _state.update {
            it.copy(
                isRefreshing = false,
                message = if (result.isFailure) {
                    "Firebase unavailable - showing offline curated feed"
                } else {
                    "Feed is up to date"
                },
            )
        }
    }

    fun setMessage(message: String?) {
        _state.update { it.copy(message = message) }
    }

    fun close() {
        scope.cancel()
    }
}
