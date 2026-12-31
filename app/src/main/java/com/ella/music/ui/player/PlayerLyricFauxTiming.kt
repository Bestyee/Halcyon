package com.ella.music.ui.player

import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
import com.ella.music.data.model.primaryEndMs
import kotlin.math.roundToLong

private const val DEFAULT_SYLLABLE_MS = 360L

internal fun List<LyricLine>.withPlayerFauxWordTiming(): List<LyricLine> {
    val start = firstOrNull()?.timeMs ?: return this
    if ((size > 1 || start == 0L) && all {
        it.timeMs == start && it.endMs == null && it.backgroundEndMs == null && it.words.isEmpty()
    }) return this

    var nextIndex = 0
    val phrases = mapIndexed { index, line ->
        nextIndex = maxOf(nextIndex, index + 1)
        while (nextIndex < size && this[nextIndex].timeMs <= line.timeMs) nextIndex++
        line.estimatePhrase(getOrNull(nextIndex))
    }
    if (phrases.all { it == null }) return this
    return mapIndexed { index, line ->
        val phrase = phrases[index] ?: return@mapIndexed line
        // Nearby longer lines are less sensitive to individual held notes and instrumental gaps.
        val nearby = (maxOf(0, index - 3)..minOf(lastIndex, index + 3))
            .mapNotNull { if (it == index) null else phrases[it]?.syllableMs }
            .sorted()
        val pace = if (nearby.isEmpty()) {
            DEFAULT_SYLLABLE_MS
        } else {
            (nearby[nearby.lastIndex / 2] + nearby[nearby.size / 2]) / 2
        }
        phrase.applyTo(line, pace)
    }
}

internal fun LyricLine.withPlayerFauxWordTiming(nextLine: LyricLine? = null): LyricLine =
    estimatePhrase(nextLine)?.applyTo(this, DEFAULT_SYLLABLE_MS) ?: this

private data class VocalUnit(val text: String, val weight: Double, val pauseMs: Long)

private data class Phrase(
    val units: List<VocalUnit>,
    val backing: Boolean,
    val start: Long,
    val available: Long,
    val knownEnd: Boolean,
    val hasBoundary: Boolean
) {
    private val weight = units.sumOf { it.weight }
    private val rests = units.sumOf { it.pauseMs }
    val syllableMs = if (hasBoundary && weight >= 4) {
        ((available - rests) / weight).roundToLong().takeIf { it in 120..600 }
    } else null

    fun applyTo(line: LyricLine, pace: Long): LyricLine {
        // The next line's onset is an upper bound. Leave room for a breath or a longer break.
        val breath = ((available - 1200) / 12).coerceIn(0L, 180L)
        val duration = if (knownEnd) available else minOf(
            available - breath, (pace * weight).roundToLong() + rests + 480L
        )
        if (duration < units.size) return line
        val pauseBudget = minOf(rests, duration / 5, duration - units.size)
        val sung = duration - pauseBudget
        // Reserve surplus time for the last note instead of stretching every consonant.
        val stretchLimit = if (knownEnd) 600.0 else pace * 1.15
        val body = minOf(sung, maxOf(1200L, (stretchLimit * weight).roundToLong()))
            .coerceAtLeast(units.size.toLong())
        var elapsedWeight = 0.0
        var elapsedRest = 0L
        var offset = start
        val words = units.mapIndexed { index, unit ->
            elapsedWeight += unit.weight
            val end = if (index == units.lastIndex) start + duration else {
                // Reserve one millisecond per unit before rounding cumulative boundaries.
                start + elapsedRest + index + 1 + ((body - units.size) * elapsedWeight / weight).roundToLong()
            }
            val word = LyricWord(unit.text, offset, end)
            val pause = if (rests == 0L) 0L else unit.pauseMs * pauseBudget / rests
            elapsedRest += pause
            offset = end + pause
            word
        }
        return if (backing) line.copy(backgroundWords = words, hasExplicitWordTiming = true)
        else line.copy(words = words, hasExplicitWordTiming = true)
    }
}

private fun LyricLine.estimatePhrase(next: LyricLine?): Phrase? {
    if (hasExplicitWordTiming || isOpeningMetadata) return null
    val backing = text.isMusicSymbolOnly()
    if (backing && backgroundWords.isNotEmpty()) return null
    val units = splitVocalUnits(if (backing) backgroundText.orEmpty() else text)
    if (units.isEmpty()) return null
    val start = if (backing) backgroundStartMs ?: timeMs else words.singleOrNull()?.startMs ?: timeMs
    val explicitEnd = if (backing) backgroundEndMs ?: endMs else words.singleOrNull()?.endMs ?: endMs
    // A backing vocal can outlast the lead. Keep the lead's own end for its sweep.
    val end = minOf(primaryEndMs(nextLine = next), explicitEnd ?: Long.MAX_VALUE)
    if (end <= start) return null
    val knownEnd = explicitEnd != null && explicitEnd > start
    return Phrase(units, backing, start, end - start, knownEnd, knownEnd || next != null)
}

private fun splitVocalUnits(text: String): List<VocalUnit> {
    val units = mutableListOf<VocalUnit>()
    var first = -1
    var last = 0
    var inWord = false
    fun emit(until: Int) {
        if (first < 0) return
        val token = text.substring(first, last)
        val suffix = text.substring(last, until)
        val pause = when {
            until == text.length -> 0L
            suffix.any { it in "…—。！？!?；;." } -> 230L
            suffix.any { it in "，、,:：\n" } -> 120L
            else -> 0L
        }
        val slice = text.substring(if (units.isEmpty()) 0 else first, until)
        units += VocalUnit(slice, token.syllableWeight(), pause)
    }
    var index = 0
    while (index < text.length) {
        val point = text.codePointAt(index)
        val next = index + Character.charCount(point)
        if (Character.isLetterOrDigit(point)) {
            val separate = when (Character.UnicodeScript.of(point)) {
                Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA,
                Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HANGUL -> true
                else -> point == 'ー'.code
            }
            if (separate || !inWord) {
                emit(index)
                first = index
            }
            last = next
            inWord = !separate
        } else if (point != '\''.code && point != '’'.code && Character.getType(point) != Character.NON_SPACING_MARK.toInt()) {
            inWord = false
        }
        index = next
    }
    emit(text.length)
    return units
}

private val lightWords = setOf("a", "an", "the", "and", "of", "to", "in", "for")

private fun String.syllableWeight(): Double {
    if (length == 1 && first() in "ぁぃぅぇぉゃゅょっァィゥェォャュョッ") return 0.45
    if (none { it in 'A'..'Z' || it in 'a'..'z' }) return 1.0
    val word = lowercase()
    if (word in lightWords) return 0.75
    var groups = 0
    var vowel = false
    for ((index, ch) in word.withIndex()) {
        val current = ch in "aeiou" || (ch == 'y' && index > 0)
        if (current && !vowel) groups++
        vowel = current
    }
    if (word.endsWith('e') && word.length > 2 && word[word.length - 2] !in "aeiouy" &&
        !(word.endsWith("le") && word[word.length - 3] !in "aeiouy")
    ) groups--
    return groups.coerceAtLeast(1).toDouble()
}
