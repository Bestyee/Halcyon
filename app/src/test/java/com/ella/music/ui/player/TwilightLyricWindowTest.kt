package com.ella.music.ui.player

import com.ella.music.data.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TwilightLyricWindowTest {
    private val window = TwilightLyricWindow(
        listOf(
            LyricLine(0, "Credits", isOpeningMetadata = true),
            LyricLine(1000, "First"),
            LyricLine(2000, " "),
            LyricLine(3000, "Middle", translation = "Translation"),
            LyricLine(4000, "♪"),
            LyricLine(5000, "", backgroundText = "Last")
        )
    )

    private fun rows(sourceIndex: Int): List<String> {
        val center = window.centerAt(sourceIndex)
        return (center - 1..center + 1).map(window::textAt)
    }

    @Test
    fun currentLineStaysBetweenAdjacentLyricsAcrossGaps() {
        assertEquals(listOf("First", "Middle", "Last"), rows(3))
        assertEquals(rows(3), rows(4))
    }

    @Test
    fun missingNeighborsStayBlankAtBothEnds() {
        assertEquals(listOf("", "First", "Middle"), rows(1))
        assertEquals(rows(1), rows(-1))
        assertEquals(listOf("Middle", "Last", ""), rows(5))
    }

    @Test
    fun metadataAndInstrumentalMarkersAloneDoNotCreateRows() {
        assertTrue(TwilightLyricWindow(listOf(
            LyricLine(0, "Credits", isOpeningMetadata = true),
            LyricLine(1000, "♫")
        )).isEmpty)
    }

    @Test
    fun bilingualLineKeepsTranslationAttachedToTheCurrentEntry() {
        val center = window.centerAt(3)
        val entry = window.entryAt(center)
        assertEquals("Middle", entry?.primary)
        assertEquals("Translation", entry?.translation)
    }
}
