package com.analogy.trueskatereplays.sdk.core

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    private class FixedTime(private val now: Long = 1_700_000_000_000L) : TimeProvider {
        override fun nowMillis(): Long = now
    }

    @Test
    fun validator_acceptsGamingCategoryAndShortClip() {
        val result = YouTubeMetadataValidator.validate("20", 60, listOf("#True Skate ReplaysReplay"))
        assertTrue(result.valid)
        assertTrue(result.reasons.isEmpty())
    }

    @Test
    fun validator_rejectsNonGamingCategoryAndLongClip() {
        val result = YouTubeMetadataValidator.validate("10", 181, listOf("#True Skate ReplaysReplay"))
        assertFalse(result.valid)
        assertEquals(2, result.reasons.size)
    }

    @Test
    fun moderation_gatesEulaAndBlocksCreator() {
        val moderation = ModerationManager()
        assertFalse(moderation.hasAcceptedTerms())
        moderation.acceptTerms()
        assertTrue(moderation.hasAcceptedTerms())

        moderation.blockCreator("creator-nova")
        assertTrue(moderation.isCreatorBlocked("creator-nova"))
        moderation.unblockCreator("creator-nova")
        assertFalse(moderation.isCreatorBlocked("creator-nova"))
    }

    @Test
    fun moderation_autoHidesAfterThreeDistinctFlags() {
        val moderation = ModerationManager()
        val first = moderation.flagClip("seed-1", "viewer-a")
        val second = moderation.flagClip("seed-1", "viewer-b")
        val third = moderation.flagClip("seed-1", "viewer-c")
        val duplicate = moderation.flagClip("seed-1", "viewer-c")

        assertFalse(first.hidden)
        assertFalse(second.hidden)
        assertTrue(third.hidden)
        assertEquals(3, third.flagCount)
        assertEquals(3, duplicate.flagCount)
    }

    @Test
    fun repository_observesTabsFromOfflineSeed() = runBlocking {
        val repository = ClipFeedRepository(timeProvider = FixedTime())
        val trending = repository.observe(FeedTab.TRENDING).first()
        val curated = repository.observe(FeedTab.CURATED_HIGHLIGHTS).first()

        assertEquals(6, trending.size)
        assertEquals(3, curated.size)
        assertTrue(curated.all { it.isCurated })
        assertTrue(trending.first().likeCount >= trending.last().likeCount)
    }

    @Test
    fun feedStateHolder_reflectsAcceptedTerms() = runBlocking {
        val moderation = ModerationManager()
        val repository = ClipFeedRepository(timeProvider = FixedTime(), moderation = moderation)
        val holder = FeedStateHolder(repository, moderation)

        assertFalse(holder.state.first().termsAccepted)
        moderation.acceptTerms()
        assertTrue(withTimeout(2_000L) { holder.state.first { it.termsAccepted } }.termsAccepted)
        holder.close()
    }
}
