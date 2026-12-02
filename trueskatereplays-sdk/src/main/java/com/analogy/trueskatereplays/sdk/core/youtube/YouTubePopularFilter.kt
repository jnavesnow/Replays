package com.analogy.trueskatereplays.sdk.core.youtube

import java.text.SimpleDateFormat
import java.util.Locale

enum class PopularWindow(val label: String, val durationMillis: Long?) {
    DAY("Day", 86_400_000L),
    WEEK("Week", 7 * 86_400_000L),
    MONTH("Month", 30 * 86_400_000L),
    YEAR("Year", 365 * 86_400_000L),
    ALLTIME("Alltime", null),
}

object YouTubeViewCount {
    private val pattern = Regex("([\\d.,]+)\\s*([KMB]?)", RegexOption.IGNORE_CASE)

    fun parse(text: String): Long {
        val match = pattern.find(text.trim()) ?: return 0L
        val amount = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return 0L
        val multiplier = when (match.groupValues[2].uppercase()) {
            "K" -> 1_000L
            "M" -> 1_000_000L
            "B" -> 1_000_000_000L
            else -> 1L
        }
        return (amount * multiplier).toLong()
    }
}

object YouTubePopularFilter {
    fun matches(clip: YouTubeClip, window: PopularWindow, nowMillis: Long): Boolean {
        val duration = window.durationMillis ?: return true
        val published = clip.publishedAtMillis ?: return false
        return published >= nowMillis - duration
    }

    fun apply(
        clips: List<YouTubeClip>,
        window: PopularWindow,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<YouTubeClip> = clips
        .filter { matches(it, window, nowMillis) }
        .sortedWith(
            compareByDescending<YouTubeClip> { it.viewCount }
                .thenByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
        )
}

object PublishedTimeParser {
    private val relative = Regex(
        "(?:streamed|premiered)?\\s*(\\d+)\\s*(second|minute|hour|day|week|month|year)s?\\s*ago",
        RegexOption.IGNORE_CASE,
    )
    private val dateFormats = listOf(
        SimpleDateFormat("MMM d, yyyy", Locale.US),
        SimpleDateFormat("d MMM yyyy", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US),
    )

    fun parse(text: String, nowMillis: Long = System.currentTimeMillis()): Long? {
        val value = text.trim()
        if (value.isBlank()) return null
        relative.find(value)?.let { match ->
            val amount = match.groupValues[1].toLongOrNull() ?: return null
            val unitMillis = when (match.groupValues[2].lowercase()) {
                "second" -> 1_000L
                "minute" -> 60_000L
                "hour" -> 3_600_000L
                "day" -> 86_400_000L
                "week" -> 604_800_000L
                "month" -> 2_592_000_000L
                "year" -> 31_536_000_000L
                else -> return null
            }
            return nowMillis - amount * unitMillis
        }
        dateFormats.forEach { format ->
            synchronized(format) {
                runCatching { format.parse(value)?.time }.getOrNull()
            }?.let { return it }
        }
        return null
    }
}
