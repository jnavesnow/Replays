package com.analogy.clipdeck.ui

import android.media.MediaMetadataRetriever
import com.analogy.clipdeck.AppContainer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.analogy.clipdeck.sdk.android.AndroidClipRecorder
import com.analogy.clipdeck.sdk.core.ClipComment
import com.analogy.clipdeck.sdk.core.ClipDraft
import com.analogy.clipdeck.sdk.core.FeedTab
import com.analogy.clipdeck.sdk.core.PublishOutcome
import com.analogy.clipdeck.sdk.core.UserIdentity
import com.analogy.clipdeck.sdk.core.YouTubePrivacy
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ClipDeckViewModel(private val container: AppContainer) : ViewModel() {
    val feedState: StateFlow<com.analogy.clipdeck.sdk.core.FeedUiState> = container.feedState.state
    val identity: StateFlow<UserIdentity> = combine(
        container.identityProvider.observeIdentity(),
        container.youtubeLinks.observeLink(),
    ) { appIdentity, link -> UserIdentity(appIdentity.appIdentity, link) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserIdentity.anonymous())

    val recordingPath = MutableStateFlow<String?>(null)
    val trimRange = MutableStateFlow(AndroidClipRecorder.TrimRange(0L, 30_000L))
    val busy = MutableStateFlow(false)

    init {
        viewModelScope.launch { container.captureResults.collect { intent -> if (intent != null) beginRecording(intent) } }
        viewModelScope.launch { container.googleResults.collect { intent -> if (intent != null) completeGoogleLink(intent) } }
        viewModelScope.launch { container.identityProvider.ensureSignedIn() }
        viewModelScope.launch { container.feedState.refresh() }
    }

    fun selectTab(tab: FeedTab) = container.feedState.selectTab(tab)

    fun clearMessage() = container.feedState.setMessage(null)

    fun refresh() {
        viewModelScope.launch { container.feedState.refresh() }
    }

    fun observeComments(clipId: String): Flow<List<ClipComment>> = container.repository.observeComments(clipId)

    fun toggleLike(clipId: String) {
        val delta = if (likedClips.add(clipId)) 1 else -1
        viewModelScope.launch { container.repository.like(clipId, delta) }
    }

    private val likedClips = mutableSetOf<String>()

    fun addComment(clipId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val current = identity.value.appIdentity
            container.repository.addComment(clipId, current.uid, current.displayName ?: "You", text.trim())
        }
    }

    fun flag(clipId: String) {
        viewModelScope.launch {
            val decision = container.repository.flag(clipId, identity.value.appIdentity.uid)
            container.feedState.setMessage(
                if (decision.hidden) "Off-topic report accepted. Clip hidden after 3 flags."
                else "Off-topic report recorded (${decision.flagCount}/3).",
            )
        }
    }

    fun blockCreator(creatorId: String) {
        container.moderation.blockCreator(creatorId)
        container.feedState.setMessage("Creator blocked. Their clips are hidden from your feed.")
    }

    fun unblockCreator(creatorId: String) = container.moderation.unblockCreator(creatorId)

    fun acceptTerms() = container.moderation.acceptTerms()

    fun stopRecording() {
        viewModelScope.launch {
            val result = container.recorder.stop()
            result.onSuccess { file ->
                recordingPath.value = file.absolutePath
                trimRange.value = AndroidClipRecorder.TrimRange(0L, durationMillis(file).coerceAtMost(60_000L))
                container.feedState.setMessage("Recording ready. Trim and publish below.")
            }.onFailure { error ->
                container.feedState.setMessage("Recording failed: ${error.message}")
            }
        }
    }

    fun updateTrimStart(startMs: Long) {
        trimRange.value = trimRange.value.copy(startMs = startMs.coerceAtMost(trimRange.value.endMs - 1_000L).coerceAtLeast(0L))
    }

    fun updateTrimEnd(endMs: Long) {
        trimRange.value = trimRange.value.copy(endMs = endMs.coerceAtLeast(trimRange.value.startMs + 1_000L).coerceAtMost(60_000L))
    }

    fun applyTrim() {
        val path = recordingPath.value ?: return
        val source = File(path)
        val target = File(container.outputDirectory, "trimmed_${System.currentTimeMillis()}.mp4")
        viewModelScope.launch {
            val result = container.recorder.trim(source, target, trimRange.value)
            result.onSuccess { recordingPath.value = it.absolutePath }
                .onFailure { container.feedState.setMessage("Trim failed: ${it.message}") }
        }
    }

    fun publish(title: String, privacy: YouTubePrivacy) {
        val path = recordingPath.value ?: return
        viewModelScope.launch {
            busy.value = true
            val duration = durationSeconds(File(path))
            val outcome = container.uploader.publish(
                com.analogy.clipdeck.sdk.core.ClipPublishRequest(
                    filePath = path,
                    title = title.ifBlank { "ClipDeck replay" },
                    durationSeconds = duration,
                    privacy = privacy,
                ),
            )
            when (outcome) {
                is PublishOutcome.Success -> {
                    val author = identity.value.appIdentity
                    container.repository.submit(
                        ClipDraft(
                            creatorId = author.uid,
                            creatorName = author.displayName ?: "You",
                            title = title.ifBlank { "ClipDeck replay" },
                            videoId = outcome.videoId,
                            durationSeconds = duration,
                        ),
                    )
                    container.feedState.setMessage("Published as ${privacy.name.lowercase()}: ${outcome.url}")
                    recordingPath.value = null
                }
                is PublishOutcome.Failure -> container.feedState.setMessage(outcome.message)
            }
            busy.value = false
        }
    }

    fun revokeYouTubeLink() {
        viewModelScope.launch {
            container.youtubeLinks.revoke()
            container.feedState.setMessage("YouTube channel link revoked.")
        }
    }

    private suspend fun beginRecording(intent: android.content.Intent) {
        val file = File(container.outputDirectory, "replay_${System.currentTimeMillis()}.mp4")
        val result = container.recorder.start(intent, file)
        result.onFailure { container.feedState.setMessage("Capture could not start: ${it.message}") }
    }

    private suspend fun completeGoogleLink(intent: android.content.Intent) {
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(intent).getResult(ApiException::class.java)
            account.idToken?.let { container.identityProvider.signInWithGoogleToken(it) }
            container.youtubeLinks.linkAccount(account)
            container.feedState.setMessage("YouTube channel linked. Uploads default to Unlisted.")
        } catch (error: Exception) {
            container.feedState.setMessage("Google sign-in failed: ${error.message}")
        }
    }

    private fun durationMillis(file: File): Long = try {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(file.absolutePath)
        val value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        retriever.release()
        value
    } catch (error: Exception) {
        0L
    }

    private fun durationSeconds(file: File): Int = durationMillis(file).div(1_000L).toInt().coerceIn(1, 180)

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
