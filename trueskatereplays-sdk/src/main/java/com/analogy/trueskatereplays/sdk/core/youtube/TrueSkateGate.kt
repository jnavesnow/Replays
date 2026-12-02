package com.analogy.trueskatereplays.sdk.core.youtube

import java.util.Locale

object YouTubeTagExtractor {
    private val hashtagPattern = Regex("#[A-Za-z0-9_]+")

    fun hashtags(clip: YouTubeClip): List<String> {
        val haystack = listOf(clip.title, clip.description).plus(clip.tags).joinToString(" ")
        return hashtagPattern.findAll(haystack)
            .map { it.value.lowercase(Locale.US) }
            .distinct()
            .toList()
    }

    fun displayTags(clip: YouTubeClip): List<String> =
        (clip.tags + hashtags(clip))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.US) }
            .take(8)
}

object TrueSkateGate {
    private val positivePattern = Regex("\\btrue\\s+skate\\b|\\btrueskate\\b", RegexOption.IGNORE_CASE)
    private val positiveLabels = setOf("true skate", "trueskate", "#trueskate")

    fun metadata(clip: YouTubeClip): String =
        (listOf(clip.title, clip.channel, clip.description) + clip.tags + YouTubeTagExtractor.hashtags(clip))
            .joinToString(" ")

    fun containsPositive(text: String): Boolean = positivePattern.containsMatchIn(text)

    fun isTrueSkate(clip: YouTubeClip): Boolean = containsPositive(metadata(clip))

    fun isFutureUpload(clip: YouTubeClip, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val published = clip.publishedAtMillis ?: return false
        return published > nowMillis
    }

    fun accepts(
        clip: YouTubeClip,
        blacklist: List<String> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (isFutureUpload(clip, nowMillis)) return false
        val text = metadata(clip)
        return containsPositive(text) && !TrueSkateBlacklistGate.rejects(text, blacklist)
    }

    fun matchedTags(clip: YouTubeClip): List<String> =
        if (containsPositive(metadata(clip))) listOf("True Skate") else emptyList()

    fun suggestedBlockTag(clip: YouTubeClip, blacklist: List<String> = emptyList()): String {
        val text = metadata(clip)
        val matchedPreset = TrueSkateBlacklistGate.matchedEntries(text, blacklist).firstOrNull()
        if (!matchedPreset.isNullOrBlank()) return matchedPreset
        val candidates = YouTubeTagExtractor.displayTags(clip) + clip.channel
        return candidates.firstOrNull { candidate ->
            val label = candidate.trim()
            label.isNotBlank() &&
                label.lowercase(Locale.US) !in positiveLabels &&
                !containsPositive(label) &&
                blacklist.none { TrueSkateBlacklistGate.matchesEntry(label, it) } &&
                !TrueSkateBlacklistGate.rejects(label, emptyList())
        }?.trim() ?: clip.channel.trim().ifBlank { "True Skate" }
    }
}
