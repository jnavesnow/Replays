package com.analogy.clipdeck.sdk.core.trueskate

data class TrueSkateClip(
    val id: String,
    val uri: String,
    val displayName: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val addedAtMillis: Long = 0L,
    val spotTag: String = "Spot / Street",
    val trickTag: String = "Trick",
    val isFavorite: Boolean = false,
    val isSlowMo: Boolean = false,
    val sourcePackage: String = TrueSkateCatalog.PACKAGE_NAME,
) {
    companion object {
        fun fromMedia(
            id: String,
            uri: String,
            displayName: String,
            durationMs: Long,
            sizeBytes: Long,
            addedAtMillis: Long,
        ): TrueSkateClip {
            val (spot, trick) = TrueSkateCatalog.inferTags(displayName)
            return TrueSkateClip(
                id = id,
                uri = uri,
                displayName = displayName,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
                addedAtMillis = addedAtMillis,
                spotTag = spot,
                trickTag = trick,
                isSlowMo = displayName.contains("slow", ignoreCase = true),
            )
        }
    }
}

data class CrewMessage(
    val id: String,
    val author: String,
    val text: String,
    val clip: TrueSkateClip? = null,
    val timestampMillis: Long = 0L,
)

data class DirectThread(
    val id: String,
    val peer: String,
    val messages: List<CrewMessage> = emptyList(),
)

data class ExportPreferences(
    val includeMetadata: Boolean = true,
    val format: String = "MP4",
)

enum class ClipFilter(val label: String) {
    ALL("All"),
    SPOT_OR_PARK("Spot / Park"),
    LINE_TRICK("Line / Trick"),
    SLOW_MO("Slow-Mo"),
    FAVORITES("Favorites"),
}

object TrueSkateClipFilter {
    fun apply(clips: List<TrueSkateClip>, filter: ClipFilter): List<TrueSkateClip> = when (filter) {
        ClipFilter.ALL -> clips
        ClipFilter.SPOT_OR_PARK -> clips.filter {
            it.spotTag.contains("spot", ignoreCase = true) || it.spotTag.contains("park", ignoreCase = true)
        }
        ClipFilter.LINE_TRICK -> clips.filter {
            it.trickTag.contains("line", ignoreCase = true) || it.trickTag.contains("trick", ignoreCase = true) ||
                it.trickTag.contains("grind", ignoreCase = true) || it.trickTag.contains("flip", ignoreCase = true)
        }
        ClipFilter.SLOW_MO -> clips.filter { it.isSlowMo || it.trickTag.contains("slow", ignoreCase = true) }
        ClipFilter.FAVORITES -> clips.filter { it.isFavorite }
    }

    fun onlyTrueSkate(clips: List<TrueSkateClip>): List<TrueSkateClip> =
        clips.filter { it.sourcePackage == TrueSkateCatalog.PACKAGE_NAME }
}
