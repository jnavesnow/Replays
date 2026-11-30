package com.analogy.clipdeck.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.analogy.clipdeck.AppContainer
import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.trueskate.ClipFilter
import com.analogy.clipdeck.sdk.core.trueskate.ExportPreferences
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PickerTarget {
    data object Chat : PickerTarget
    data class Direct(val threadId: String) : PickerTarget
}

class ClipDeckViewModel(private val container: AppContainer) : ViewModel() {
    val tab: StateFlow<AppTab> = container.library.tabState.tab
    val clips = container.library.visibleClips
    val allClips = container.library.clips
    val filter = container.library.filter
    val playback = container.library.playback
    val export = container.library.export
    val permissionGranted = container.library.permissionGranted
    val chat = container.chat.chat
    val threads = container.chat.threads

    private val _selectedClip = MutableStateFlow<TrueSkateClip?>(null)
    val selectedClip: StateFlow<TrueSkateClip?> = _selectedClip.asStateFlow()

    private val _pickerTarget = MutableStateFlow<PickerTarget?>(null)
    val pickerTarget: StateFlow<PickerTarget?> = _pickerTarget.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<TrueSkateClip?>(null)
    val pendingAttachment: StateFlow<TrueSkateClip?> = _pendingAttachment.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
        viewModelScope.launch { container.library.clips.collect { clips -> container.chat.bindClips(clips) } }
    }

    fun selectTab(tab: AppTab) = container.library.tabState.select(tab)

    fun setFilter(filter: ClipFilter) = container.library.setFilter(filter)

    fun refresh() {
        container.library.refresh()
        _message.value = if (container.library.clips.value.isEmpty()) {
            "No True Skate clips yet. Record in com.trueaxis.trueskate, then tap Scan."
        } else {
            "Found ${container.library.clips.value.size} True Skate clip(s)."
        }
    }

    fun toggleFavorite(clipId: String) = container.library.toggleFavorite(clipId)

    fun openPlayer(clip: TrueSkateClip) {
        _selectedClip.value = clip
    }

    fun closePlayer() {
        _selectedClip.value = null
    }

    fun setSpeed(speed: PlaybackSpeed) = container.library.setSpeed(speed)

    fun setLoop(loop: Boolean) = container.library.setLoop(loop)

    fun setMuted(muted: Boolean) = container.library.setMuted(muted)

    fun setExportPreferences(value: ExportPreferences) = container.library.setExportPreferences(value)

    fun clearThumbnailCache() {
        container.thumbnails.clear()
        _message.value = "True Skate thumbnail cache cleared."
    }

    fun openPicker(target: PickerTarget) {
        _pickerTarget.value = target
    }

    fun attachClip(clip: TrueSkateClip) {
        _pendingAttachment.value = clip
        _pickerTarget.value = null
        _message.value = "Attached ${clip.displayName}. Press send to post."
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

    fun shareClip(context: Context, clip: TrueSkateClip) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(clip.uri))
            putExtra(Intent.EXTRA_SUBJECT, clip.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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
