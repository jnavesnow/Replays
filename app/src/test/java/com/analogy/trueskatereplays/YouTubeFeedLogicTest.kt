package com.analogy.trueskatereplays

import com.analogy.trueskatereplays.sdk.core.trueskate.AppDestination
import com.analogy.trueskatereplays.sdk.core.trueskate.AppTab
import com.analogy.trueskatereplays.sdk.core.trueskate.destination
import com.analogy.trueskatereplays.sdk.core.youtube.FeedSortOption
import com.analogy.trueskatereplays.sdk.core.youtube.PublishedTimeParser
import com.analogy.trueskatereplays.sdk.core.youtube.TrueSkateBlacklistGate
import com.analogy.trueskatereplays.sdk.core.youtube.TrueSkateGate
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeBlacklist
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeDropCounts
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFeedAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFeedSorter
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubePaginator
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchPage
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeTagExtractor
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeTrueSkateQuery
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeVideoId
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeViewCount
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
            clip("title", title = "True Skate hack line"),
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
            clip("spam", title = "True Skate HACK giveaway"),
            clip("other", title = "Minecraft skate park"),
        )
        val filtered = YouTubeBlacklist.filter(clips, YouTubeBlacklist.DEFAULT_TAGS)
        assertEquals(listOf("new"), filtered.map { it.videoId })
    }

    @Test
    fun strictPositiveGateRequiresTrueSkateOrHashtag() {
        assertTrue(TrueSkateGate.accepts(clip("a", title = "True Skate line"), nowMillis = now))
        assertTrue(TrueSkateGate.accepts(clip("b", title = "#trueskate line"), nowMillis = now))
        assertFalse(TrueSkateGate.accepts(clip("c", title = "Skate 3 line"), nowMillis = now))
        assertFalse(TrueSkateGate.accepts(clip("d", title = "true-skate line"), nowMillis = now))
        assertFalse(TrueSkateGate.accepts(clip("e", title = "Skateboarding clip"), nowMillis = now))
    }

    @Test
    fun falsePositiveGateRejectsCompetingGamesAndSpam() {
        val clips = listOf(
            clip("ea", title = "True Skate EA Skate 4 line"),
            clip("session", title = "True Skate Session skate sim"),
            clip("skaterxl", title = "True Skate #skaterxl #trueskate line"),
            clip("touchgrind", title = "True Skate #touchgrind line"),
            clip("spam", title = "True Skate #trueskate #EA Skate #Session"),
            clip("mod", title = "True Skate MOD APK line"),
            clip("clean", title = "True Skate #trueskate realistic line"),
        )
        val kept = clips.filter { TrueSkateGate.accepts(it, emptyList(), now) }.map { it.videoId }
        assertEquals(listOf("clean"), kept)
    }

    @Test
    fun multiCompetingTagsAreRejectedEvenWithTrueSkateHashtag() {
        val clip = clip(
            "spam",
            title = "True Skate #trueskate #skaterxl #touchgrind #EA",
        )
        assertFalse(TrueSkateGate.accepts(clip, emptyList(), now))
    }

    @Test
    fun futureUploadsAreRejected() {
        assertFalse(TrueSkateGate.accepts(clip("future", published = now + day), emptyList(), now))
        assertTrue(TrueSkateGate.accepts(clip("past", published = now - day), emptyList(), now))
    }

    @Test
    fun trueSkateQueriesAreExact() {
        assertEquals(
            listOf("True Skate", "#trueskate", "True Skate shorts"),
            YouTubeTrueSkateQuery.QUERIES,
        )
    }

    @Test
    fun presetBlacklistIsExact() {
        assertEquals(
            listOf(
                "ea", "ea skate", "skate.", "skate 1", "skate 2", "skate 3", "skate 4",
                "session", "sessions", "session skate sim", "sessions skate sim",
                "skater xl", "skaterxl", "#skaterxl",
                "touchgrind", "touchgrind skate", "touchgrind skate 2", "touchgrind bmx", "#touchgrind",
                "fingerboard", "tech deck", "tony hawk", "thps", "mod apk", "hack", "unlimited money",
                "hockey", "ice hockey", "nhl", "hockey game", "hockey goalie", "hockey highlights", "hockey fight",
                "street hockey", "roller hockey", "field hockey", "air hockey", "hockey puck", "hockey stick",
                "travis ridgen",
            ),
            TrueSkateBlacklistGate.PRESET_TAGS,
        )
    }

    @Test
    fun feedAuditSummaryAndDetailsAreCopyable() {
        val audit = YouTubeFeedAudit(
            fetcherMode = "Innertube Live",
            parsedCount = 112,
            rawRendererCount = 112,
            visiblePostFilter = 48,
            drops = YouTubeDropCounts(
                nonTrueSkate = 10,
                falsePositive = 14,
                duplicate = 20,
                blacklist = 14,
                sortWindow = 6,
            ),
        )
        assertEquals("48 clips loaded · 112 fetched · 64 filtered", audit.summary())
        assertTrue(audit.details().contains("True Skate ReplaysFeedAudit"))
        assertTrue(audit.details().contains("falsePositive:14"))
        assertTrue(audit.details().contains("nextPageToken="))
    }

    @Test
    fun multiPageTokensAccumulateAndDeduplicateByVideoId() {
        val first = YouTubeSearchPage(
            clips = listOf(clip("a"), clip("b")),
            nextPageToken = "token-2",
        )
        val second = YouTubeSearchPage(
            clips = listOf(clip("b"), clip("c")),
            nextPageToken = null,
        )
        var accumulated = YouTubePaginator.merge(emptyList(), first)
        var tokens = YouTubePaginator.advance(List(3) { null }, 0, first)
        assertTrue(YouTubePaginator.hasMore(tokens))

        accumulated = YouTubePaginator.merge(accumulated, second)
        tokens = YouTubePaginator.advance(tokens, 0, second)

        assertEquals(listOf("a", "b", "c"), accumulated.map { it.videoId })
        assertFalse(YouTubePaginator.hasMore(tokens))
    }

    @Test
    fun sortLabelsAndTimeframesAreExact() {
        assertEquals(
            listOf("Relevant", "Popular", "Most Recent", "Day", "Week", "Month", "Oldest"),
            FeedSortOption.entries.map { it.label },
        )
        assertEquals(FeedSortOption.POPULAR, FeedSortOption.DEFAULT)
    }

    @Test
    fun mostRecentAndOldestSortByPublishedDate() {
        val clips = listOf(
            clip("old", published = now - 10 * day),
            clip("new", published = now - day / 2),
            clip("unknown", published = null),
        )
        assertEquals(
            listOf("old", "new", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.RELEVANT, now).map { it.videoId },
        )
        assertEquals(
            listOf("new", "old", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.MOST_RECENT, now).map { it.videoId },
        )
        assertEquals(
            listOf("old", "new", "unknown"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.OLDEST, now).map { it.videoId },
        )
    }

    @Test
    fun dayWeekAndMonthFilterByTimeframe() {
        val clips = listOf(
            clip("today", published = now - 3_600_000L),
            clip("two-days", published = now - 2 * day),
            clip("old", published = now - 40 * day),
        )
        assertEquals(
            listOf("today"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.DAY, now).map { it.videoId },
        )
        assertEquals(
            listOf("today", "two-days"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.WEEK, now).map { it.videoId },
        )
        assertEquals(
            listOf("today", "two-days"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.MONTH, now).map { it.videoId },
        )
    }

    @Test
    fun popularSortsByViewsAndTimeframesExcludeOldVideos() {
        val clips = listOf(
            clip("old-popular", published = now - 400 * day, views = 5_000_000L),
            clip("month-hit", published = now - 20 * day, views = 100_000L),
            clip("week-hit", published = now - 3 * day, views = 50_000L),
            clip("day-hit", published = now - 2 * 3_600_000L, views = 10_000L),
        )
        assertEquals(
            listOf("old-popular", "month-hit", "week-hit", "day-hit"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.POPULAR, now).map { it.videoId },
        )
        assertEquals(
            listOf("day-hit"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.DAY, now).map { it.videoId },
        )
        assertEquals(
            listOf("day-hit", "week-hit"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.WEEK, now).map { it.videoId },
        )
        assertEquals(
            listOf("day-hit", "week-hit", "month-hit"),
            YouTubeFeedSorter.apply(clips, FeedSortOption.MONTH, now).map { it.videoId },
        )
    }

    @Test
    fun viewCountParsesCompactYouTubeLabels() {
        assertEquals(1_200L, YouTubeViewCount.parse("1.2K views"))
        assertEquals(3_000_000L, YouTubeViewCount.parse("3M views"))
    }

    @Test
    fun clipHasNoFakeRatingField() {
        val c = clip("rating")
        assertEquals("", c.likeCountText)
        assertEquals("", c.commentCountText)
    }

    @Test
    fun publishedTimeParserHandlesRelativeAndAbsoluteDates() {
        assertEquals(now - 3 * day, PublishedTimeParser.parse("3 days ago", now))
        assertEquals(now - 2 * 31_536_000_000L, PublishedTimeParser.parse("Streamed 2 years ago", now))
        assertNull(PublishedTimeParser.parse("", now))
    }

    @Test
    fun bottomNavLabelsAndChatRoutingAreExact() {
        assertEquals(
            listOf("Home", "Chat", "Star", "Notifications", "Settings"),
            AppTab.entries.map { it.label },
        )
        assertEquals(AppDestination.MESSAGES, AppTab.CHAT.destination)
        assertEquals(1, AppTab.CHAT.ordinal)
        assertEquals(AppTab.STAR.ordinal + 1, AppTab.NOTIFICATIONS.ordinal)
    }

    @Test
    fun canonicalVideoIdHandlesYouTubeUrlForms() {
        assertEquals("njuaYMW6kvg", YouTubeVideoId.extract("https://www.youtube.com/watch?v=njuaYMW6kvg&t=12"))
        assertEquals("njuaYMW6kvg", YouTubeVideoId.extract("https://youtu.be/njuaYMW6kvg?si=abc"))
        assertEquals("njuaYMW6kvg", YouTubeVideoId.extract("https://www.youtube.com/shorts/njuaYMW6kvg"))
        assertEquals("njuaYMW6kvg", YouTubeVideoId.extract("https://www.youtube.com/embed/njuaYMW6kvg"))
        assertEquals("njuaYMW6kvg", YouTubeVideoId.extract("njuaYMW6kvg"))
        assertNull(YouTubeVideoId.extract("not a youtube url"))
    }

    @Test
    fun tagExtractorSurfacesHashtagsForBlocking() {
        val clip = clip(
            "tags",
            title = "True Skate #trueskate line",
            description = "Clean line #Line #Grind",
            tags = listOf("True Skate", "trick"),
        )
        assertTrue(YouTubeTagExtractor.hashtags(clip).contains("#line"))
        assertTrue(YouTubeTagExtractor.displayTags(clip).contains("#grind"))
        assertEquals("mod apk", TrueSkateGate.suggestedBlockTag(clip("mod", title = "True Skate MOD APK line")))
    }

    private fun clip(
        videoId: String,
        title: String = "True Skate $videoId",
        channel: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        published: Long? = null,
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
