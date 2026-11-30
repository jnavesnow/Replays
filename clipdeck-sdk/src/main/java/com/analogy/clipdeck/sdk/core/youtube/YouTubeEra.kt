package com.analogy.clipdeck.sdk.core.youtube

import java.time.LocalDate
import java.time.ZoneOffset

enum class YouTubeEra(val label: String) {
    NEW_ERA("New Era (Post-App)"),
    PRE_APP("Pre-App Archive"),
    ALL_TIME("All-Time"),
}

object YouTubeEraFilter {
    const val DEFAULT_CUTOFF_DATE = "2025-01-01"

    val defaultCutoffMillis: Long = requireNotNull(parseCutoff(DEFAULT_CUTOFF_DATE))

    fun parseCutoff(date: String): Long? = runCatching {
        LocalDate.parse(date.trim()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }.getOrNull()

    fun matches(clip: YouTubeClip, era: YouTubeEra, cutoffMillis: Long): Boolean {
        val published = clip.publishedAtMillis ?: return era == YouTubeEra.ALL_TIME
        return when (era) {
            YouTubeEra.NEW_ERA -> published >= cutoffMillis
            YouTubeEra.PRE_APP -> published < cutoffMillis
            YouTubeEra.ALL_TIME -> true
        }
    }

    fun apply(
        clips: List<YouTubeClip>,
        era: YouTubeEra,
        cutoffMillis: Long,
    ): List<YouTubeClip> = clips.filter { matches(it, era, cutoffMillis) }
}
