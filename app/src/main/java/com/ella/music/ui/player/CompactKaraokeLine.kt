package com.ella.music.ui.player

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.ella.music.data.model.LyricWord

@Composable
internal fun CompactKaraokeLine(
    text: String,
    words: List<LyricWord>,
    position: State<Long>,
    color: Color,
    size: Int,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    font: FontFamily? = null,
    alignEnd: Boolean = false,
    centered: Boolean = false,
    wordLiftEnabled: Boolean = true
) {
    val alignment = when {
        centered -> TextAlign.Center
        alignEnd -> TextAlign.End
        else -> TextAlign.Start
    }
    CompositionLocalProvider(LocalKaraokeWordGlow provides true) {
        TimedLyricText(
            text = text,
            words = words,
            positionMs = Long.MIN_VALUE,
            positionClock = position,
            active = true,
            style = TextStyle(
                color = color, fontSize = size.sp, fontWeight = weight,
                fontFamily = font, textAlign = alignment
            ),
            contentColor = color,
            wordLiftEnabled = wordLiftEnabled,
            wordLiftScale = 0.8f,
            sustainGlowScale = 0.7f,
            unsungAlpha = 0.46f,
            singleLine = true,
            wordFocusScroll = true,
            lineStartMs = words.first().startMs,
            lineEndMs = words.last().endMs,
            modifier = modifier.fillMaxWidth().semantics { contentDescription = text }
        )
    }
}
