package com.analogy.clipdeck.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.analogy.clipdeck.AppContainer
import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.youtube.ExportPreferences
import com.analogy.clipdeck.sdk.core.youtube.FeedSortOption
import com.analogy.clipdeck.sdk.core.youtube.TrueSkateGate
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedAudit
import com.analogy.clipdeck.sdk.core.youtube.YouTubeVideoId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PickerTarget {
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
    val sort = container.feed.sort
    val feedAudit: StateFlow<YouTubeFeedAudit> = container.feed.audit
    val playback = container.feed.playback
    val export = container.feed.export
    val isRefreshing = container.feed.isRefreshing
    val isLoadingMore = container.feed.isLoadingMore
    val isAllCaughtUp = container.feed.isAllCaughtUp
    val threads = container.messages.threads

    private val _selectedClip = MutableStateFlow<YouTubeClip?>(null)
    val selectedClip: StateFlow<YouTubeClip?> = _selectedClip.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private val _pickerTarget = MutableStateFlow<PickerTarget?>(null)
    val pickerTarget: StateFlow<PickerTarget?> = _pickerTarget.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<YouTubeClip?>(null)
    val pendingAttachment: StateFlow<YouTubeClip?> = _pendingAttachment.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { container.feed.allClips.collect { clips -> container.messages.bindClips(clips) } }
    }

    fun selectTab(tab: AppTab) = container.feed.tabState.select(tab)

    fun setSort(value: FeedSortOption) {
        container.feed.setSort(value)
        refresh()
        _message.value = "Sorting by ${value.label}."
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
        refresh()
        _message.value = "Blacklisted '$tag'."
    }

    fun blockTag(tag: String) = addBlacklistTag(tag.trim())

    fun removeBlacklistTag(tag: String) {
        container.feed.removeBlacklistTag(tag)
        refresh()
        _message.value = "Removed '$tag' from blacklist."
    }

    fun resetBlacklist() {
        container.feed.resetBlacklist()
        refresh()
        _message.value = "Restored default blacklist tags."
    }

    fun copyUploadTags(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            _message.value = "Clipboard unavailable."
            return
        }
        val tags = "True Skate #trueskate"
        clipboard.setPrimaryClip(ClipData.newPlainText("ClipDeckUploadTags", tags))
        Toast.makeText(context, "Upload tags copied", Toast.LENGTH_SHORT).show()
        _message.value = "Upload tags copied."
    }

    fun toggleFavorite(videoId: String) = container.feed.toggleFavorite(videoId)

    fun openPlayer(clip: YouTubeClip) {
        val videoId = YouTubeVideoId.extract(clip.videoId) ?: clip.videoId
        _selectedClip.value = if (videoId == clip.videoId) clip else clip.copy(videoId = videoId)
        _playerError.value = null
    }

    fun closePlayer() {
        _selectedClip.value = null
        _playerError.value = null
    }

    fun setPlayerError(message: String) {
        _playerError.value = message
    }

    fun clearPlayerError() {
        _playerError.value = null
    }

    fun openInYouTube(context: Context) {
        val selected = _selectedClip.value ?: return
        val videoId = YouTubeVideoId.extract(selected.videoId) ?: return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun blockSelectedTag() {
        val selected = _selectedClip.value ?: return
        blockTag(TrueSkateGate.suggestedBlockTag(selected, container.feed.blacklist.value))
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

    fun sendDirect(threadId: String, text: String) {
        container.messages.sendDirect(threadId, text, _pendingAttachment.value)
        _pendingAttachment.value = null
        _message.value = "Message sent."
    }

    fun clearMessage() {
        _message.value = null
    }

    fun shareClip(context: Context, clip: YouTubeClip) {
        val videoId = YouTubeVideoId.extract(clip.videoId) ?: clip.videoId
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/watch?v=$videoId")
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
