package com.analogy.trueskatereplays.sdk.core.youtube

import java.util.Locale

object TrueSkateBlacklistGate {
    val PRESET_TAGS: List<String> = listOf(
        "ea", "ea skate", "skate.", "skate 1", "skate 2", "skate 3", "skate 4",
        "session", "sessions", "session skate sim", "sessions skate sim",
        "skater xl", "skaterxl", "#skaterxl",
        "touchgrind", "touchgrind skate", "touchgrind skate 2", "touchgrind bmx", "#touchgrind",
        "fingerboard", "tech deck", "tony hawk", "thps", "mod apk", "hack", "unlimited money",
        "hockey", "ice hockey", "nhl", "hockey game", "hockey goalie", "hockey highlights", "hockey fight",
        "street hockey", "roller hockey", "field hockey", "air hockey", "hockey puck", "hockey stick",
        "travis ridgen",
    )

    private val COMPETING_FAMILIES: List<List<String>> = listOf(
        listOf("ea", "ea skate", "skate.", "skate 1", "skate 2", "skate 3", "skate 4"),
        listOf("session", "sessions", "session skate sim", "sessions skate sim"),
        listOf("skater xl", "skaterxl", "#skaterxl"),
        listOf("touchgrind", "touchgrind skate", "touchgrind skate 2", "touchgrind bmx", "#touchgrind"),
    )

    private val tokenPattern = Regex(
        "[A-Z]+(?=[A-Z][a-z])|[A-Z]?[a-z]+|[0-9]+|[A-Z]+",
    )

    fun matchedEntries(text: String, userBlacklist: List<String> = emptyList()): List<String> =
        (PRESET_TAGS + userBlacklist).filter { matchesEntry(text, it) }

    fun rejects(text: String, userBlacklist: List<String> = emptyList()): Boolean {
        if (matchedEntries(text, userBlacklist).isNotEmpty()) return true
        return COMPETING_FAMILIES.count { family -> family.any { matchesEntry(text, it) } } >= 2
    }

    fun matchesEntry(text: String, entry: String): Boolean {
        val needle = entry.trim().lowercase(Locale.US)
        if (needle.isBlank()) return false
        val normalized = normalize(text)
        if (needle.any { it == '#' || it == '.' || it == '-' }) {
            return normalized.contains(needle)
        }
        val wanted = tokens(needle)
        if (wanted.isEmpty()) return false
        val haystack = tokens(text)
        return haystack.indices.any { start ->
            start + wanted.size <= haystack.size &&
                (0 until wanted.size).all { offset -> haystack[start + offset] == wanted[offset] }
        }
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.US).replace(Regex("\\s+"), " ").trim()

    private fun tokens(value: String): List<String> =
        tokenPattern.findAll(value).map { it.value.lowercase(Locale.US) }.toList()
}
