package com.analogy.trueskatereplays.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.analogy.trueskatereplays.AppContainer
import com.analogy.trueskatereplays.ChatMessage
import com.google.firebase.auth.FirebaseAuth
import com.analogy.trueskatereplays.sdk.core.trueskate.AppTab
import com.analogy.trueskatereplays.sdk.core.trueskate.PlaybackSpeed
import com.analogy.trueskatereplays.sdk.core.youtube.ExportPreferences
import com.analogy.trueskatereplays.sdk.core.youtube.FeedSortOption
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeVideoId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

sealed interface PickerTarget {
    data class Direct(val threadId: String) : PickerTarget
}

class TrueSkateReplaysViewModel(private val container: AppContainer) : ViewModel() {
    val tab: StateFlow<AppTab> = container.feed.tabState.tab
    val clips = container.feed.visibleClips
    val allClips = container.feed.allClips
    val favorites: StateFlow<List<YouTubeClip>> = allClips
        .map { clips -> clips.filter { it.isFavorite }.sortedByDescending { it.viewCount } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val followedChannels = container.feed.followedChannels
    val sort = container.feed.sort
    val playback = container.feed.playback
    val export = container.feed.export
    val isRefreshing = container.feed.isRefreshing
    val isLoadingMore = container.feed.isLoadingMore
    val isAllCaughtUp = container.feed.isAllCaughtUp
    val threads = container.messages.threads

    private val _activeChatThread = MutableStateFlow<ChatThread?>(null)
    val activeChatThread: StateFlow<ChatThread?> = _activeChatThread.asStateFlow()

    private val _hiddenChatIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenChatIds: StateFlow<Set<String>> = _hiddenChatIds.asStateFlow()

    val chatMessages = container.chat.messages
    val chatHandle = container.chat.handle
    val mutedUsers = container.chat.mutedUsers

    private val _authUid = MutableStateFlow(FirebaseAuth.getInstance().currentUser?.uid)
    val authUid: StateFlow<String?> = _authUid.asStateFlow()

    private val _canSendChat = MutableStateFlow(true)
    val canSendChat: StateFlow<Boolean> = _canSendChat.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val uid = auth.currentUser?.uid
        _authUid.value = uid
        if (uid == null) {
            container.chat.stopListening()
        } else {
            container.chat.startListening { error -> _message.value = error }
        }
    }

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
        FirebaseAuth.getInstance().addAuthStateListener(authListener)
        viewModelScope.launch { container.feed.allClips.collect { clips -> container.messages.bindClips(clips) } }
    }

    override fun onCleared() {
        FirebaseAuth.getInstance().removeAuthStateListener(authListener)
        container.chat.stopListening()
        super.onCleared()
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

    fun toggleFavorite(videoId: String) = container.feed.toggleFavorite(videoId)

    fun toggleFollowChannel(channel: String) = container.feed.toggleFollowChannel(channel)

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

    fun openChatThread(thread: ChatThread) {
        container.messages.markRead(thread.id)
        _activeChatThread.value = thread
    }

    fun closeChatThread() {
        _activeChatThread.value = null
    }

    fun deleteChatThread(threadId: String) {
        container.messages.deleteThread(threadId)
        _hiddenChatIds.value = _hiddenChatIds.value + threadId
        if (_activeChatThread.value?.id == threadId) _activeChatThread.value = null
    }

    fun startDirectChat(friend: ChatFriend) {
        val thread = container.messages.ensureThread(friend.displayName)
        container.messages.markRead(thread.id)
        _activeChatThread.value = ChatThread(thread.id, friend.displayName)
        _message.value = "Chat opened with ${friend.displayName}."
    }

    fun sendDirect(threadId: String, text: String) {
        container.messages.sendDirect(threadId, text, _pendingAttachment.value)
        _pendingAttachment.value = null
        _message.value = "Message sent."
    }

    fun setChatHandle(value: String) = container.chat.setHandle(value)

    fun toggleMuteUser(uid: String) = container.chat.toggleMute(uid)

    fun sendChat(text: String) {
        val body = text.trim()
        if (!_canSendChat.value) return
        val uid = _authUid.value
        if (uid == null) {
            _message.value = "Signing in to chat..."
            return
        }
        if (body.length !in 1..280) {
            _message.value = "Messages must be 1-280 characters."
            return
        }
        _canSendChat.value = false
        container.chat.sendMessage(uid, container.chat.handle.value, body) { success, error ->
            if (success) {
                _message.value = "Message sent."
                viewModelScope.launch {
                    delay(2_000)
                    _canSendChat.value = true
                }
            } else {
                _message.value = error ?: "Message failed to send."
                _canSendChat.value = true
            }
        }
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

class TrueSkateReplaysViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TrueSkateReplaysViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TrueSkateReplaysViewModel(container) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
