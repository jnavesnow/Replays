package com.analogy.clipdeck.sdk.core.trueskate

import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip

data class CrewMessage(
    val id: String,
    val author: String,
    val text: String,
    val clip: YouTubeClip? = null,
    val timestampMillis: Long = 0L,
)

data class DirectThread(
    val id: String,
    val peer: String,
    val messages: List<CrewMessage> = emptyList(),
)
