package com.analogy.trueskatereplays.sdk.core.trueskate

import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip

data class DirectMessage(
    val id: String,
    val author: String,
    val text: String,
    val clip: YouTubeClip? = null,
    val timestampMillis: Long = 0L,
)

data class DirectThread(
    val id: String,
    val peer: String,
    val messages: List<DirectMessage> = emptyList(),
    val unreadCount: Int = 0,
)
