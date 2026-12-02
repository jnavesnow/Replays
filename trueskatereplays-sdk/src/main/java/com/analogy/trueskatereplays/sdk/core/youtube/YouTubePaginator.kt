package com.analogy.trueskatereplays.sdk.core.youtube

object YouTubePaginator {
    fun merge(existing: List<YouTubeClip>, page: YouTubeSearchPage): List<YouTubeClip> =
        mergeByVideoId(existing, page.clips)

    fun mergeByVideoId(
        existing: List<YouTubeClip>,
        incoming: List<YouTubeClip>,
    ): List<YouTubeClip> {
        val merged = LinkedHashMap<String, YouTubeClip>()
        for (clip in existing + incoming) {
            val current = merged[clip.videoId]
            merged[clip.videoId] = when {
                current == null -> clip
                richness(clip) > richness(current) ->
                    clip.copy(isFavorite = clip.isFavorite || current.isFavorite)
                else -> current.copy(isFavorite = current.isFavorite || clip.isFavorite)
            }
        }
        return merged.values.toList()
    }

    private fun richness(clip: YouTubeClip): Int = listOf(
        clip.title,
        clip.channel,
        clip.description,
        clip.publishedText,
        clip.viewCountText,
        clip.durationText,
    ).count { it.isNotBlank() } + clip.tags.size + clip.matchedTrueSkateTags.size

    fun advance(
        tokens: List<String?>,
        pageIndex: Int,
        page: YouTubeSearchPage,
    ): List<String?> = tokens.toMutableList().also {
        if (pageIndex in it.indices) it[pageIndex] = page.nextPageToken
    }

    fun hasMore(tokens: List<String?>): Boolean = tokens.any { !it.isNullOrBlank() }
}
