package com.analogy.clipdeck.sdk.android.trueskate

import com.analogy.clipdeck.sdk.core.trueskate.DirectMessage
import com.analogy.clipdeck.sdk.core.trueskate.DirectThread
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MessagesRepository {
    private val _threads = MutableStateFlow(
        listOf(
            DirectThread(
                "dm-1",
                "SkateBro",
                listOf(
                    DirectMessage("dm-1-1", "SkateBro", "Send me your park run when you can.", null, 1_735_690_000_000L),
                ),
            ),
            DirectThread(
                "dm-2",
                "LineHunter",
                listOf(
                    DirectMessage("dm-2-1", "LineHunter", "I attached my best line.", null, 1_735_698_000_000L),
                    DirectMessage("dm-2-2", "You", "Nice, watching it in 0.25x now.", null, 1_735_699_000_000L),
                ),
            ),
            DirectThread(
                "dm-3",
                "GrindGuru",
                listOf(
                    DirectMessage("dm-3-1", "GrindGuru", "Park session this weekend?", null, 1_735_695_000_000L),
                ),
            ),
        ),
    )
    val threads: StateFlow<List<DirectThread>> = _threads.asStateFlow()

    fun bindClips(clips: List<YouTubeClip>) {
        if (clips.isEmpty()) return
        _threads.value = _threads.value.map { thread ->
            thread.copy(
                messages = thread.messages.map { message ->
                    if (message.id == "dm-2-1") {
                        message.copy(clip = clips.getOrNull(1) ?: clips.firstOrNull())
                    } else {
                        message
                    }
                },
            )
        }
    }

    fun sendDirect(threadId: String, text: String, clip: YouTubeClip?) {
        if (text.isBlank() && clip == null) return
        _threads.value = _threads.value.map { thread ->
            if (thread.id != threadId) {
                thread
            } else {
                thread.copy(
                    messages = thread.messages + DirectMessage(
                        id = "dm-${System.currentTimeMillis()}",
                        author = "You",
                        text = text.trim(),
                        clip = clip,
                        timestampMillis = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }
}
