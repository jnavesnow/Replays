package com.analogy.clipdeck.sdk.android.youtube

import com.analogy.clipdeck.sdk.core.youtube.TrueSkateGate
import com.analogy.clipdeck.sdk.core.youtube.YouTubeBlacklist
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage
import com.analogy.clipdeck.sdk.core.youtube.YouTubeTrueSkateQuery

class DemoYouTubeFeedDataSource : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage {
        val kept = DEMO.filter { TrueSkateGate.accepts(it, YouTubeBlacklist.DEFAULT_TAGS) }
        return YouTubeSearchPage(
            clips = kept,
            audit = YouTubeFetchAudit(
                mode = "Demo",
                query = query,
                operation = "search",
                rawRendererCount = DEMO.size,
                parsedCount = kept.size,
                duplicateInPageCount = DEMO.size - DEMO.distinctBy { it.videoId }.size,
            ),
        )
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        YouTubeSearchPage(
            audit = YouTubeFetchAudit(
                mode = "Demo",
                query = query,
                operation = "loadMore",
                error = "demo source has no continuation pages",
            ),
        )

    private companion object {
        val DEMO: List<YouTubeClip> = listOf(
            create("njuaYMW6kvg", "True Skate Early Access Realistic Gameplay", "JL Nightmare", "today", 0, "realistic physics, flip trick, line"),
            create("srvSgo_Wbsc", "True Skate: Realistic Footage #1 | The Berrics", "True Skate", "3 years ago", 1_095, "realistic, park, grind"),
            create("6fPEBFfHVmA", "True Skate Clips (Realistic Mode)", "SkateLab", "5 years ago", 1_826, "realistic clips, trick, line"),
            create("UTBylE2aFUA", "True Skate - Berrics Line", "LineHunter", "9 years ago", 3_286, "berrics line, grind, flip"),
            create("kS5KY3exUJk", "Realistic | True Skate montage", "True Skate", "12 years ago", 4_380, "realistic montage, slow motion"),
            create("D1R9trNu8-c", "True Skate: 60 Second Berrics Line", "SkateBro", "8 years ago", 2_920, "line, spot, park"),
            create("CEFX4xk_yIY", "True Skate - Best Tricks 2014-2020", "TrickArchive", "6 years ago", 2_190, "tricks, grind, flip"),
        ).distinctBy { it.videoId }

        fun create(
            videoId: String,
            title: String,
            channel: String,
            publishedText: String,
            daysAgo: Long,
            description: String,
        ): YouTubeClip {
            val views = 12 + daysAgo % 90
            val comments = (views / 3).coerceAtLeast(1)
            val base = YouTubeClip(
                videoId = videoId,
                title = title,
                channel = channel,
                description = description,
                durationText = "4:${(12 + daysAgo % 40).toString().padStart(2, '0')}",
                publishedText = publishedText,
                publishedAtMillis = System.currentTimeMillis() - daysAgo * 86_400_000L,
                viewCountText = "${views}K views",
                viewCount = views * 1_000L,
                commentCountText = "${comments}K comments",
                rating = (4.3f + (daysAgo % 7) * 0.1f).coerceAtMost(4.9f),
            )
            val tags = YouTubeTrueSkateQuery.matchedTags(base) + description.split(",")
            return base.copy(tags = tags.distinct(), matchedTrueSkateTags = YouTubeTrueSkateQuery.matchedTags(base))
        }
    }
}
