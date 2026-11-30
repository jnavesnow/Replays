package com.analogy.clipdeck.sdk.android.trueskate

import com.analogy.clipdeck.sdk.core.trueskate.CrewMessage
import com.analogy.clipdeck.sdk.core.trueskate.DirectThread
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TrueSkateChatRepository {
    private val _chat = MutableStateFlow(
        listOf(
            CrewMessage("crew-1", "SkateBro", "Who landed the mega ramp line last night?", null, 1_735_700_000_000L),
            CrewMessage("crew-2", "LineHunter", "Here is the clip, check the 0.5x flip.", null, 1_735_700_060_000L),
            CrewMessage("crew-3", "GrindGuru", "That grind was clean. Slow-mo and learn it!", null, 1_735_700_120_000L),
        ),
    )
    val chat: StateFlow<List<CrewMessage>> = _chat.asStateFlow()

    private val _threads = MutableStateFlow(
        listOf(
            DirectThread(
                "dm-1",
                "SkateBro",
                listOf(CrewMessage("dm-1-1", "SkateBro", "Send me your park run when you can.", null, 1_735_690_000_000L)),
            ),
            DirectThread(
                "dm-2",
                "LineHunter",
                listOf(
                    CrewMessage("dm-2-1", "LineHunter", "I attached my best line.", null, 1_735_698_000_000L),
                    CrewMessage("dm-2-2", "You", "Nice, watching it in 0.25x now.", null, 1_735_699_000_000L),
                ),
            ),
            DirectThread(
                "dm-3",
                "GrindGuru",
                listOf(CrewMessage("dm-3-1", "GrindGuru", "Park session this weekend?", null, 1_735_695_000_000L)),
            ),
        ),
    )
    val threads: StateFlow<List<DirectThread>> = _threads.asStateFlow()

    fun bindClips(clips: List<TrueSkateClip>) {
        if (clips.isEmpty()) return
        _chat.value = _chat.value.map { message ->
            if (message.id == "crew-2") message.copy(clip = clips.firstOrNull()) else message
        }
        _threads.value = _threads.value.map { thread ->
            thread.copy(
                messages = thread.messages.map { message ->
                    if (message.id == "dm-2-1") message.copy(clip = clips.getOrNull(1) ?: clips.firstOrNull()) else message
                },
            )
        }
    }

    fun sendChat(text: String, clip: TrueSkateClip?) {
        if (text.isBlank() && clip == null) return
        _chat.value = _chat.value + CrewMessage(
            id = "crew-${System.currentTimeMillis()}",
            author = "You",
            text = text.trim(),
            clip = clip,
            timestampMillis = System.currentTimeMillis(),
        )
    }

    fun sendDirect(threadId: String, text: String, clip: TrueSkateClip?) {
        if (text.isBlank() && clip == null) return
        _threads.value = _threads.value.map { thread ->
            if (thread.id != threadId) {
                thread
            } else {
                thread.copy(
                    messages = thread.messages + CrewMessage(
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
