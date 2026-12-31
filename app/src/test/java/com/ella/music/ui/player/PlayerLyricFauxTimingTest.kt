package com.ella.music.ui.player

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLyricFauxTimingTest {
    @Test
    fun englishUsesSyllablesInsteadOfSpellingLength() {
        val words = LyricLine(0, "bright river me", endMs = 1200).withPlayerFauxWordTiming().words
        val lengths = words.map { it.endMs - it.startMs }
        assertTrue(lengths[1] > lengths[0])
        assertEquals(lengths[0], lengths[2])
    }

    @Test
    fun punctuationLeavesARealGapAndPreservesUnspacedWords() {
        val text = "等，等……Now,go!"
        val words = LyricLine(100, text, endMs = 2200).withPlayerFauxWordTiming().words
        assertEquals(listOf("等，", "等……", "Now,", "go!"), words.map { it.text })
        val gaps = words.zipWithNext { a, b -> b.startMs - a.endMs }
        assertTrue(gaps[0] > 0 && gaps[1] > gaps[0] && gaps[2] > 0)
        assertEquals(2200L, words.last().endMs)
    }

    @Test
    fun shortLineDoesNotSweepThroughAnInstrumentalAndFollowsLocalPace() {
        fun endAt(step: Long) = listOf(
            LyricLine(0, "春夏秋冬"), LyricLine(step, "东西南北"),
            LyricLine(step * 2, "再见"), LyricLine(step * 2 + 15000, "下一句")
        ).withPlayerFauxWordTiming()[2].words.last().endMs - step * 2
        val quick = endAt(800)
        val slow = endAt(2000)
        assertTrue(quick in 600L..1600L && slow > quick && slow < 2500L)
    }

    @Test
    fun smallKanaAreShorterAndPunctuationDoesNotBecomeAVocal() {
        val words = LyricLine(0, "きゃ・ろ", endMs = 900).withPlayerFauxWordTiming().words
        assertEquals(listOf("き", "ゃ・", "ろ"), words.map { it.text })
        assertTrue(words[1].endMs - words[1].startMs < words[0].endMs)
    }

    @Test
    fun explicitEndsAndAuthoredRestsSurviveEvenAcrossLongBreaks() {
        val original = LyricLine(0, "a b", listOf(LyricWord("a ", 0, 150), LyricWord("b", 900, 1200)))
        val lines = listOf(original, LyricLine(2000, "回家", endMs = 9000), LyricLine(15000, "走"))
            .withPlayerFauxWordTiming()
        assertEquals(original, lines.first())
        assertEquals(9000L, lines[1].words.last().endMs)
        assertTrue(lines[1].words.first().endMs < 4500L)
        assertTrue(lines.last().words.single().endMs < 18000L)
        assertEquals(lines, lines.withPlayerFauxWordTiming())
    }

    @Test
    fun longerBackingDoesNotExtendTheLead() {
        val backing = listOf(LyricWord("Oh", 1000, 5000))
        val line = LyricLine(100, "主唱", endMs = 1800, backgroundText = "Oh", backgroundWords = backing)
            .withPlayerFauxWordTiming()
        assertEquals(1800L, line.words.last().endMs)
        assertEquals(backing, line.backgroundWords)
    }

    @Test
    fun tooLittleTimeForEvenOneMillisecondPerCharacterKeepsLineTiming() {
        val line = LyricLine(500, "来不及", endMs = 502)
        assertEquals(line, line.withPlayerFauxWordTiming())
    }

    @Test
    fun crowdedLinesNeverOverlapOrRunPastTheBoundary() {
        val words = LyricLine(0, "a celebration,你啊", endMs = 5).withPlayerFauxWordTiming().words
        assertEquals(4, words.size)
        assertTrue(words.all { it.endMs > it.startMs })
        assertTrue(words.zipWithNext().all { (a, b) -> a.endMs <= b.startMs })
        assertEquals(5L, words.last().endMs)
    }

    @Test
    fun preservesPunctuationAndSplitsEnglishByWordAndChineseByCharacter() {
        val line = LyricLine(1000, "“你好，” Go home", endMs = 4000).withPlayerFauxWordTiming()
        assertEquals(listOf("“你", "好，” ", "Go ", "home"), line.words.map { it.text })
        assertEquals(4000L, line.words.last().endMs)
        assertEquals("“你好，” Go home", line.words.toAppleMusicRenderWords(line.text, 1200).joinToString("") { it.word.text })
    }

    @Test
    fun simultaneousVocalsShareTheNextDistinctBoundaryAndSingleWordsStillSweep() {
        val lines = listOf(
            LyricLine(1000, "Hello"),
            LyricLine(1000, "你好"),
            LyricLine(2200, "Go home", endMs = 4000)
        ).withPlayerFauxWordTiming()
        assertEquals(listOf(LyricWord("Hello", 1000, 2200)), lines[0].words)
        assertEquals(listOf(1600L, 2200L), lines[1].words.map { it.endMs })
        assertEquals(listOf(LyricWord("Go ", 2200, 2800), LyricWord("home", 2800, 4000)), lines[2].words)
    }

    @Test
    fun skipsUntimedCreditsOpeningCardsAndInstrumentalBreaks() {
        val static = listOf(LyricLine(0, "Song title"), LyricLine(0, "Artist name"))
        assertTrue(static.withPlayerFauxWordTiming().all { it.words.isEmpty() })
        val timed = listOf(LyricLine(0, "Opening title", isOpeningMetadata = true), LyricLine(500, "♪"))
        assertTrue(timed.withPlayerFauxWordTiming().all { it.words.isEmpty() })
    }
}
