package com.analogy.clipdeck.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.analogy.clipdeck.AppContainer
import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.youtube.ExportPreferences
import com.analogy.clipdeck.sdk.core.youtube.PopularWindow
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PickerTarget {
    data object Chat : PickerTarget
    data class Direct(val threadId: String) : PickerTarget
}

class ClipDeckViewModel(private val container: AppContainer) : ViewModel() {
    val tab: StateFlow<AppTab> = container.feed.tabState.tab
    val clips = container.feed.visibleClips
    val allClips = container.feed.allClips
    val favorites: StateFlow<List<YouTubeClip>> = allClips
        .map { clips -> clips.filter { it.isFavorite }.sortedByDescending { it.viewCount } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val blacklist = container.feed.blacklist
    val window = container.feed.window
    val filter = container.feed.filter
    val playback = container.feed.playback
    val export = container.feed.export
    val isRefreshing = container.feed.isRefreshing
    val isLoadingMore = container.feed.isLoadingMore
    val chat = container.chat.chat
    val threads = container.chat.threads

    private val _selectedClip = MutableStateFlow<YouTubeClip?>(null)
    val selectedClip: StateFlow<YouTubeClip?> = _selectedClip.asStateFlow()

    private val _pickerTarget = MutableStateFlow<PickerTarget?>(null)
    val pickerTarget: StateFlow<PickerTarget?> = _pickerTarget.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<YouTubeClip?>(null)
    val pendingAttachment: StateFlow<YouTubeClip?> = _pendingAttachment.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { container.feed.allClips.collect { clips -> container.chat.bindClips(clips) } }
    }

    fun selectTab(tab: AppTab) = container.feed.tabState.select(tab)

    fun setFilter(filter: YouTubeFeedFilter) = container.feed.setFilter(filter)

    fun setWindow(value: PopularWindow) {
        container.feed.setWindow(value)
        _message.value = "Showing most popular True Skate clips from ${value.label.lowercase()}."
    }

    fun refresh() {
        viewModelScope.launch {
            container.feed.refresh()
        }
    }

    fun loadMore() {
        viewModelScope.launch {
            container.feed.loadMore()
        }
    }

    fun addBlacklistTag(tag: String) {
        container.feed.addBlacklistTag(tag)
        _message.value = "Blacklisted '$tag'."
    }

    fun removeBlacklistTag(tag: String) {
        container.feed.removeBlacklistTag(tag)
        _message.value = "Removed '$tag' from blacklist."
    }

    fun resetBlacklist() {
        container.feed.resetBlacklist()
        _message.value = "Restored default blacklist tags."
    }

    fun toggleFavorite(videoId: String) = container.feed.toggleFavorite(videoId)

    fun openPlayer(clip: YouTubeClip) {
        _selectedClip.value = clip
    }

    fun closePlayer() {
        _selectedClip.value = null
    }

    fun setSpeed(speed: PlaybackSpeed) = container.feed.setSpeed(speed)

    fun setLoop(loop: Boolean) = container.feed.setLoop(loop)

    fun setMuted(muted: Boolean) = container.feed.setMuted(muted)

    fun setExportPreferences(value: ExportPreferences) = container.feed.setExportPreferences(value)

    fun clearThumbnailCache() {
        container.thumbnails.clear()
        _message.value = "YouTube thumbnail cache cleared."
    }

    fun openPicker(target: PickerTarget) {
        _pickerTarget.value = target
    }

    fun attachClip(clip: YouTubeClip) {
        _pendingAttachment.value = clip
        _pickerTarget.value = null
        _message.value = "Attached ${clip.title}. Press send to post."
    }

    fun dismissPicker() {
        _pickerTarget.value = null
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun sendChat(text: String) {
        container.chat.sendChat(text, _pendingAttachment.value)
        _pendingAttachment.value = null
        _message.value = "Posted to True Skate Crew Chat."
    }

    fun sendDirect(threadId: String, text: String) {
        container.chat.sendDirect(threadId, text, _pendingAttachment.value)
        _pendingAttachment.value = null
        _message.value = "Message sent."
    }

    fun clearMessage() {
        _message.value = null
    }

    fun shareClip(context: Context, clip: YouTubeClip) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, clip.watchUrl)
            putExtra(Intent.EXTRA_SUBJECT, clip.title)
        }
        context.startActivity(Intent.createChooser(intent, "Share True Skate clip"))
    }
}

class ClipDeckViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ClipDeckViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ClipDeckViewModel(container) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
