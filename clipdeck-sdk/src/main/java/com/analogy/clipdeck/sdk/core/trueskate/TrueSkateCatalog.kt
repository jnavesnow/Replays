package com.analogy.clipdeck.sdk.core.trueskate

object TrueSkateCatalog {
    const val PACKAGE_NAME = "com.trueaxis.trueskate"

    val FOLDER_TOKENS = listOf("true skate", "trueskate", "true_skate", "true-skate")
    val FILENAME_PATTERNS = listOf(
        Regex("(?i)true[ _-]?skate"),
        Regex("(?i)ts[ _-]?(line|trick|run|replay|clip|scrape)"),
    )
    val TAG_TOKENS = listOf("trueskate", "true skate", "true-skate", "true_skate")

    fun pathIndicatesTrueSkate(path: String): Boolean =
        FOLDER_TOKENS.any { path.contains(it, ignoreCase = true) } ||
            FILENAME_PATTERNS.any { it.containsMatchIn(path) }

    fun tagsIndicateTrueSkate(tags: List<String>): Boolean =
        tags.any { tag -> TAG_TOKENS.any { token -> tag.contains(token, ignoreCase = true) } }

    fun isTrueSkateVideo(
        displayName: String,
        relativePath: String = "",
        mimeType: String? = null,
        ownerPackage: String? = null,
        tags: List<String> = emptyList(),
    ): Boolean {
        if (mimeType != null && !mimeType.startsWith("video/", ignoreCase = true)) return false
        if (ownerPackage == PACKAGE_NAME) return true
        val combined = "$relativePath/$displayName"
        return pathIndicatesTrueSkate(combined) || tagsIndicateTrueSkate(tags)
    }

    fun inferTags(displayName: String): Pair<String, String> {
        val name = displayName.lowercase()
        val spot = when {
            name.contains("park") -> "Park"
            name.contains("ramp") -> "Spot / Ramp"
            name.contains("stairs") -> "Spot / Stairs"
            else -> "Spot / Street"
        }
        val trick = when {
            name.contains("slow") -> "Slow-Mo Line"
            name.contains("line") -> "Line"
            name.contains("grind") -> "Grind"
            name.contains("flip") -> "Flip Trick"
            else -> "Trick"
        }
        return spot to trick
    }
}
