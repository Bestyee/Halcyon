package com.ella.music.ui.player

import com.ella.music.data.SettingsManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerCoverPageBackBehaviorTest {
    @Test
    fun twilightVinylFullLyricsConsumeBackToReturnToDisc() {
        assertTrue(
            shouldInterceptTwilightLyricsBack(
                readingLyrics = true,
                playerPageStyle = SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL
            )
        )
    }

    @Test
    fun twilightVinylDiscViewDoesNotConsumeBack() {
        assertFalse(
            shouldInterceptTwilightLyricsBack(
                readingLyrics = false,
                playerPageStyle = SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL
            )
        )
    }

    @Test
    fun halfDiscAndHalcyonDoNotUseTwilightLyricsBackHandler() {
        assertFalse(
            shouldInterceptTwilightLyricsBack(
                readingLyrics = true,
                playerPageStyle = SettingsManager.PLAYER_PAGE_STYLE_HALF_DISC
            )
        )
        assertFalse(
            shouldInterceptTwilightLyricsBack(
                readingLyrics = true,
                playerPageStyle = SettingsManager.PLAYER_PAGE_STYLE_HALCYON
            )
        )
    }
}
