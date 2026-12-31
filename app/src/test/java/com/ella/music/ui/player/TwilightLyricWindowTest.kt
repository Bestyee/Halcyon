package com.ella.music.ui.player

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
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
    fun keepsUnevenWordCuesAndFillsOnlyTheLineTimedRows() {
        val lyrics = listOf(
            LyricLine(1000, "春风", listOf(LyricWord("春", 1000, 1100), LyricWord("风", 1600, 2000))),
            LyricLine(2000, "晚安", translation = "Good night"),
            LyricLine(3000, "♪"),
            LyricLine(6000, "Next")
        )
        val window = TwilightLyricWindow(lyrics)
        assertEquals(listOf(1100L, 2000L), window.entryAt(0)!!.words.map { it.endMs })
        assertEquals(1600L, window.entryAt(0)!!.words.last().startMs)
        assertEquals(listOf(LyricWord("晚", 2000, 2500), LyricWord("安", 2500, 3000)), window.entryAt(1)!!.words)
        assertEquals("Good night", window.entryAt(1)!!.translation)
        assertTrue(lyrics[1].words.isEmpty())
    }

    @Test
    fun usesBackingVocalCuesWhenTheMainLineIsEmpty() {
        val window = TwilightLyricWindow(listOf(
            LyricLine(1000, "", backgroundText = "Oh no", backgroundStartMs = 1250, backgroundEndMs = 2250),
            LyricLine(3000, "", backgroundText = "Again", backgroundWords = listOf(LyricWord("Again", 3120, 3520)))
        ))
        assertEquals(listOf(LyricWord("Oh ", 1250, 1750), LyricWord("no", 1750, 2250)), window.entryAt(0)!!.words)
        assertEquals(3120L, window.entryAt(1)!!.words.single().startMs)
    }

    @Test
    fun bilingualLineKeepsTranslationAttachedToTheCurrentEntry() {
        val center = window.centerAt(3)
        val entry = window.entryAt(center)
        assertEquals("Middle", entry?.primary)
        assertEquals("Translation", entry?.translation)
    }
}
