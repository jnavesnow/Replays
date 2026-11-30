package com.analogy.clipdeck

import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.youtube.PopularWindow
import com.analogy.clipdeck.sdk.core.youtube.PublishedTimeParser
import com.analogy.clipdeck.sdk.core.youtube.YouTubeBlacklist
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFeedFilterEngine
import com.analogy.clipdeck.sdk.core.youtube.YouTubePopularFilter
import com.analogy.clipdeck.sdk.core.youtube.YouTubeViewCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeFeedLogicTest {
    private val now = 2_000_000_000_000L
    private val day = 86_400_000L

    @Test
    fun blacklistMatchesTitleChannelDescriptionAndTags() {
        val clips = listOf(
            clip("title", title = "TRUE SKATE HACK line"),
            clip("channel", channel = "ModMenuChannel"),
            clip("description", description = "best clickbait trick"),
            clip("tags", tags = listOf("True Skate", "cheat")),
            clip("clean", title = "True Skate realistic line"),
        )
        val tags = listOf("hack", "mod menu", "clickbait", "cheat")
        assertEquals(listOf("clean"), YouTubeBlacklist.filter(clips, tags).map { it.videoId })
    }

    @Test
    fun defaultBlacklistDropsClickbaitAndUnrelatedVideos() {
        val clips = listOf(
            clip("new", title = "True Skate realistic line"),
            clip("spam", title = "True Skate MOD MENU giveaway"),
            clip("other", title = "Minecraft skate park"),
        )
        val filtered = YouTubeBlacklist.filter(clips, YouTubeBlacklist.DEFAULT_TAGS)
        assertEquals(listOf("new"), filtered.map { it.videoId })
    }

    @Test
    fun popularWindowLabelsAreExact() {
        assertEquals(
            listOf("Day", "Week", "Month", "Year", "Alltime"),
            PopularWindow.entries.map { it.label },
        )
    }

    @Test
    fun dayWindowKeepsOnlyRecentClipsSortedByViews() {
        val clips = listOf(
            clip("older", published = now - 2 * day, views = 99_000L),
            clip("recent", published = now - day / 2, views = 4_000L),
            clip("top", published = now - 2 * 3_600_000L, views = 250_000L),
        )
        val result = YouTubePopularFilter.apply(clips, PopularWindow.DAY, now)
        assertEquals(listOf("top", "recent"), result.map { it.videoId })
    }

    @Test
    fun yearWindowExcludesOlderClips() {
        val clips = listOf(
            clip("recent", published = now - 10 * day, views = 1L),
            clip("old", published = now - 400 * day, views = 9_999L),
        )
        val result = YouTubePopularFilter.apply(clips, PopularWindow.YEAR, now)
        assertEquals(listOf("recent"), result.map { it.videoId })
    }

    @Test
    fun alltimeIncludesUnknownDatesAndSortsByViews() {
        val clips = listOf(
            clip("known", published = now - 10 * day, views = 1_000L),
            clip("unknown", published = null, views = 9_000L),
        )
        val result = YouTubePopularFilter.apply(clips, PopularWindow.ALLTIME, now)
        assertEquals(listOf("unknown", "known"), result.map { it.videoId })
        assertFalse(YouTubePopularFilter.matches(clips[1], PopularWindow.DAY, now))
    }

    @Test
    fun viewCountParsesCompactYouTubeLabels() {
        assertEquals(1_200L, YouTubeViewCount.parse("1.2K views"))
        assertEquals(3_000_000L, YouTubeViewCount.parse("3M views"))
    }

    @Test
    fun ratingTextAlwaysUsesOneDecimal() {
        assertEquals("4.6", clip("rating").copy(rating = 4.60000004f).ratingText)
        assertEquals("4.7", clip("rating").copy(rating = 4.7f).ratingText)
    }

    @Test
    fun publishedTimeParserHandlesRelativeAndAbsoluteDates() {
        assertEquals(now - 3 * 86_400_000L, PublishedTimeParser.parse("3 days ago", now))
        assertEquals(now - 2 * 31_536_000_000L, PublishedTimeParser.parse("Streamed 2 years ago", now))
        assertNull(PublishedTimeParser.parse("", now))
    }

    @Test
    fun homeFiltersAndBottomNavLabelsAreExact() {
        assertEquals(
            listOf("All", "Spot / Park", "Line / Trick", "Realistic", "Slow-Mo"),
            YouTubeFeedFilter.entries.map { it.label },
        )
        val clips = listOf(
            clip("park", title = "True Skate realistic park line"),
            clip("slow", title = "True Skate slow motion flip"),
            clip("plain", title = "True Skate clip"),
        )
        assertEquals(3, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.ALL).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.SPOT_OR_PARK).size)
        assertEquals(2, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.LINE_TRICK).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.REALISTIC).size)
        assertEquals(1, YouTubeFeedFilterEngine.apply(clips, YouTubeFeedFilter.SLOW_MO).size)
        assertEquals(
            listOf("Home", "Chat", "Favorites", "Messages", "Settings"),
            AppTab.entries.map { it.label },
        )
        assertTrue(clips.isNotEmpty())
    }

    private fun clip(
        videoId: String,
        title: String = "True Skate $videoId",
        channel: String = "True Skate",
        description: String = "",
        tags: List<String> = emptyList(),
        published: Long? = now - 3_600_000L,
        views: Long = 1_000L,
    ) = YouTubeClip(
        videoId = videoId,
        title = title,
        channel = channel,
        description = description,
        tags = tags,
        publishedAtMillis = published,
        publishedText = if (published == null) "" else "recent",
        viewCount = views,
        viewCountText = "$views views",
    )
}
