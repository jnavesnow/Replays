package com.analogy.clipdeck

import com.analogy.clipdeck.sdk.core.trueskate.AppTab
import com.analogy.clipdeck.sdk.core.trueskate.AppTabState
import com.analogy.clipdeck.sdk.core.trueskate.ClipFilter
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackLogic
import com.analogy.clipdeck.sdk.core.trueskate.PlaybackSpeed
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateCatalog
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClipFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrueSkateLogicTest {
    @Test
    fun catalogOnlyAcceptsTrueSkateSources() {
        assertTrue(
            TrueSkateCatalog.isTrueSkateVideo(
                displayName = "clip.mp4",
                ownerPackage = TrueSkateCatalog.PACKAGE_NAME,
            ),
        )
        assertTrue(
            TrueSkateCatalog.isTrueSkateVideo(
                displayName = "ts_line_01.mp4",
                relativePath = "DCIM/Camera",
                mimeType = "video/mp4",
            ),
        )
        assertTrue(
            TrueSkateCatalog.isTrueSkateVideo(
                displayName = "session.mp4",
                tags = listOf("TrueSkate"),
            ),
        )
        assertFalse(TrueSkateCatalog.isTrueSkateVideo("random_gameplay.mp4", "DCIM/Camera", "video/mp4"))
        assertFalse(TrueSkateCatalog.isTrueSkateVideo("clip.mp4", mimeType = "image/png"))
    }

    @Test
    fun onlyTrueSkateRemovesForeignClips() {
        val clips = listOf(
            clip("ts", sourcePackage = TrueSkateCatalog.PACKAGE_NAME),
            clip("other", sourcePackage = "com.other.game"),
        )
        assertEquals(listOf("ts"), TrueSkateClipFilter.onlyTrueSkate(clips).map { it.id })
    }

    @Test
    fun filtersCoverHomeChips() {
        val clips = listOf(
            clip("favorite", isFavorite = true, isSlowMo = true, spotTag = "Park", trickTag = "Grind"),
            clip("line", isFavorite = false, isSlowMo = false, spotTag = "Spot / Stairs", trickTag = "Line"),
            clip("plain", isFavorite = false, isSlowMo = false, spotTag = "Street", trickTag = "Trick"),
        )
        assertEquals(3, TrueSkateClipFilter.apply(clips, ClipFilter.ALL).size)
        assertEquals(2, TrueSkateClipFilter.apply(clips, ClipFilter.SPOT_OR_PARK).size)
        assertEquals(3, TrueSkateClipFilter.apply(clips, ClipFilter.LINE_TRICK).size)
        assertEquals(listOf("favorite"), TrueSkateClipFilter.apply(clips, ClipFilter.SLOW_MO).map { it.id })
        assertEquals(listOf("favorite"), TrueSkateClipFilter.apply(clips, ClipFilter.FAVORITES).map { it.id })
    }

    @Test
    fun playbackLogicCyclesSpeedsAndFormats() {
        assertEquals(PlaybackSpeed.HALF, PlaybackLogic.nextSpeed(PlaybackSpeed.QUARTER))
        assertEquals(PlaybackSpeed.NORMAL, PlaybackLogic.nextSpeed(PlaybackSpeed.HALF))
        assertEquals(PlaybackSpeed.QUARTER, PlaybackLogic.nextSpeed(PlaybackSpeed.NORMAL))
        assertEquals(2, PlaybackLogic.repeatMode(true))
        assertEquals(0, PlaybackLogic.repeatMode(false))
        assertEquals(0f, PlaybackLogic.volume(true))
        assertEquals(1f, PlaybackLogic.volume(false))
        assertEquals("0:07", PlaybackLogic.formatDuration(7_999L))
    }

    @Test
    fun bottomNavHasExactlyFourSingleLineTabs() {
        assertEquals(listOf("Home", "Chat", "Messages", "Settings"), AppTab.entries.map { it.label })
        val state = AppTabState()
        state.select(AppTab.MESSAGES)
        assertTrue(state.isSelected(AppTab.MESSAGES))
        assertFalse(state.isSelected(AppTab.HOME))
    }

    private fun clip(
        id: String,
        sourcePackage: String = TrueSkateCatalog.PACKAGE_NAME,
        isFavorite: Boolean = false,
        isSlowMo: Boolean = false,
        spotTag: String = "Spot / Street",
        trickTag: String = "Trick",
    ) = TrueSkateClip(
        id = id,
        uri = "content://media/$id",
        displayName = "$id.mp4",
        sourcePackage = sourcePackage,
        isFavorite = isFavorite,
        isSlowMo = isSlowMo,
        spotTag = spotTag,
        trickTag = trickTag,
    )
}
