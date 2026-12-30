package com.ella.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import kotlin.math.sin

@Composable
internal fun TwilightVinylPlayer(
    song: Song?,
    playing: Boolean,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    loading: Boolean,
    font: FontFamily?,
    showTranslation: Boolean = true,
    currentPosition: Long,
    duration: Long,
    allowTapSeek: Boolean,
    queueExpanded: Boolean,
    reserveStatus: Boolean,
    reserveNavigation: Boolean,
    swipeModifier: Modifier,
    onPlayPause: () -> Unit,
    onMenu: () -> Unit,
    onArtist: () -> Unit,
    onLyrics: () -> Unit,
    onSeek: (Float) -> Unit,
    artwork: @Composable () -> Unit,
    video: @Composable () -> Unit,
    controls: @Composable () -> Unit
) {
    val active = playing && LocalPlayerSurfaceActive.current
    var expanded by remember(playing) { mutableStateOf(!playing) }
    val showControls = expanded || queueExpanded
    val toggle = { expanded = !expanded }
    val toggleLabel = stringResource(R.string.player_toggle_transport_controls)
    val playLabel = stringResource(R.string.desktop_lyric_play_pause)
    val moreLabel = stringResource(R.string.player_more_actions)

    Box(Modifier.fillMaxSize().twilightSky().playerNoIndicationClick(toggle)) {
        Column(
            Modifier.fillMaxSize()
                .then(if (reserveStatus) Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility) else Modifier)
                .then(if (reserveNavigation) Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.035f))
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(0.48f),
                contentAlignment = Alignment.Center
            ) {
                val diameter = minOf(maxWidth * 0.635f, maxHeight * 0.88f)
                Box(
                    Modifier.size(diameter)
                        .then(swipeModifier)
                        .semantics { contentDescription = playLabel }
                        .playerNoIndicationClick(onPlayPause, onMenu)
                ) {
                    TwilightRecord(active, playing, artwork)
                }
                video()
            }
            Column(
                Modifier.fillMaxWidth().weight(0.135f).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TwilightText(
                    song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_not_playing),
                    19, FontWeight.SemiBold, 0.98f, null,
                    Modifier.fillMaxWidth().semantics { contentDescription = moreLabel }
                        .playerNoIndicationClick(onMenu).padding(vertical = 5.dp)
                )
                song?.artist?.takeIf { it.isNotBlank() }?.let {
                    TwilightText(it, 15, FontWeight.Normal, 0.8f, null,
                        Modifier.fillMaxWidth().playerNoIndicationClick(onArtist).padding(vertical = 4.dp))
                }
            }
            Box(Modifier.fillMaxWidth().weight(0.125f), contentAlignment = Alignment.Center) {
                if (showControls) {
                    Box(Modifier.widthIn(max = 450.dp).padding(horizontal = 20.dp)) { controls() }
                } else {
                    Box(
                        Modifier.size(100.dp, 48.dp).semantics { contentDescription = toggleLabel }
                            .playerNoIndicationClick(toggle),
                        contentAlignment = Alignment.Center
                    ) { TwilightBars(active) }
                }
            }
            Box(
                Modifier.weight(0.225f).fillMaxWidth().playerNoIndicationClick(onLyrics).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                TwilightLyrics(lyrics, lyricIndex, loading, font, showTranslation)
            }
            CompositionLocalProvider(LocalPlayerContentColor provides Color.White) {
                GlowSeekBar(
                    value = if (duration > 0L) currentPosition.toFloat() / duration else 0f,
                    onSeek = onSeek,
                    allowTapSeek = allowTapSeek,
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                )
            }
        }
    }
}

private fun Modifier.twilightSky() = drawWithCache {
    val dusk = Brush.verticalGradient(
        0f to Color(0xFF5782A7), 0.46f to Color(0xFFA499AF),
        0.72f to Color(0xFFB78EA6), 1f to Color(0xFFA6759D)
    )
    val sunset = Brush.radialGradient(
        listOf(Color(0xFFDDE6B48C), Color(0x80E6B9AD), Color(0x00E6B9AD)),
        Offset(size.width * 1.12f, size.height * 0.31f), size.height * 0.57f
    )
    val rose = Brush.radialGradient(
        listOf(Color(0x9FCE838F), Color(0x00CE838F)),
        Offset(size.width * 0.85f, size.height), size.width * 0.78f
    )
    val edge = Brush.verticalGradient(0.92f to Color.Transparent, 1f to Color(0xB2211423))
    onDrawBehind {
        drawRect(dusk)
        drawRect(sunset)
        drawRect(rose)
        drawRect(edge)
    }
}

@Composable
private fun TwilightText(
    text: String, size: Int, weight: FontWeight, alpha: Float, font: FontFamily?, modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = Color.White.copy(alpha = alpha), fontWeight = weight, fontFamily = font,
            textAlign = TextAlign.Center, shadow = Shadow(Color(0x44241530), Offset(0f, 2f), 8f)
        ),
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = size.sp, stepSize = 1.sp),
        maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

internal data class TwilightLyricEntry(
    val sourceIndex: Int,
    val primary: String,
    val translation: String? = null
)

internal class TwilightLyricWindow(lyrics: List<LyricLine>) {
    private val lines: List<TwilightLyricEntry> = lyrics.mapIndexedNotNull { index, line ->
        if (line.isOpeningMetadata) return@mapIndexedNotNull null
        val primary = (line.text.takeUnless { it.isMusicSymbolOnly() } ?: line.backgroundText.orEmpty())
            .trim()
            .takeUnless { it.isMusicSymbolOnly() }
            ?: return@mapIndexedNotNull null
        val translation = line.translation
            ?.trim()
            ?.takeUnless { it.isEmpty() || it.isMusicSymbolOnly() || it == primary }
        TwilightLyricEntry(sourceIndex = index, primary = primary, translation = translation)
    }

    val isEmpty get() = lines.isEmpty()

    fun centerAt(sourceIndex: Int): Int {
        val match = lines.binarySearchBy(sourceIndex) { it.sourceIndex }
        // During an interlude retain the last sung line. Before the first cue, preview line one.
        return if (match >= 0) match else (-match - 2).coerceAtLeast(0)
    }

    fun entryAt(position: Int): TwilightLyricEntry? = lines.getOrNull(position)

    fun textAt(position: Int): String = lines.getOrNull(position)?.primary.orEmpty()
}

@Composable
private fun TwilightLyrics(
    lyrics: List<LyricLine>,
    index: Int,
    loading: Boolean,
    font: FontFamily?,
    showTranslation: Boolean
) {
    val window = remember(lyrics) { TwilightLyricWindow(lyrics) }
    if (window.isEmpty) {
        if (!loading) TwilightText(stringResource(R.string.player_no_lyrics), 15, FontWeight.Medium, 0.76f, font)
        return
    }
    AnimatedContent(
        targetState = window.centerAt(index),
        transitionSpec = {
            val direction = if (targetState >= initialState) 1 else -1
            (slideInVertically(tween(320)) { direction * it / 3 } + fadeIn(tween(260))) togetherWith
                (slideOutVertically(tween(320)) { -direction * it / 3 } + fadeOut(tween(210)))
        },
        contentAlignment = Alignment.Center,
        label = "vinylLyrics"
    ) { center ->
        Column(Modifier.fillMaxWidth().heightIn(max = 152.dp).fillMaxHeight()) {
            for (offset in -1..1) {
                val current = offset == 0
                val entry = window.entryAt(center + offset)
                val translated = entry?.translation?.takeIf { showTranslation && it.isNotBlank() }
                val showBilingualCurrent = current && translated != null
                Box(
                    modifier = Modifier.fillMaxWidth().weight(if (showBilingualCurrent) 1.65f else 1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (entry != null) {
                        if (showBilingualCurrent) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                TwilightText(
                                    text = entry.primary,
                                    size = 18,
                                    weight = FontWeight.Bold,
                                    alpha = 1f,
                                    font = font,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                TwilightText(
                                    text = translated,
                                    size = 15,
                                    weight = FontWeight.SemiBold,
                                    alpha = 0.92f,
                                    font = font,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            TwilightText(
                                text = entry.primary,
                                size = if (current) 19 else 15,
                                weight = if (current) FontWeight.Bold else FontWeight.Medium,
                                alpha = if (current) 1f else 0.62f,
                                font = font,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwilightBars(active: Boolean) {
    val phase = if (active) {
        rememberInfiniteTransition(label = "vinylBars").animateFloat(
            0f, 6.2831855f, infiniteRepeatable(tween(1900, easing = LinearEasing)), label = "phase"
        )
    } else null
    Canvas(Modifier.size(66.dp, 14.dp)) {
        val step = size.width / 12
        val t = phase?.value ?: 0f
        repeat(12) { i ->
            val h = size.height * (0.52f + 0.26f * sin(t * 2 - i * 0.86f) + 0.19f * sin(t * 3 + i * 1.41f))
            drawRect(Color(0xDFFFFFFF), Offset(step * (i + 0.18f), size.height - h), Size(step * 0.64f, h))
        }
    }
}

@Composable
private fun TwilightRecord(active: Boolean, playing: Boolean, artwork: @Composable () -> Unit) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            rotation.snapTo(rotation.value % 360f)
            rotation.animateTo(rotation.value + 360f, infiniteRepeatable(tween(28_000, easing = LinearEasing)))
        }
    }
    val armAngle = animateFloatAsState(
        if (playing) 0f else -21f, tween(600, easing = FastOutSlowInEasing), label = "tonearm"
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val r = size.width / 2
            drawCircle(Color(0x240F0818), r * 1.08f)
            drawCircle(Color(0xFF100E12), r)
            drawCircle(Brush.linearGradient(listOf(Color(0xFF282526), Color(0xFF151316))), r * 0.994f)
            repeat(70) { i ->
                drawCircle(
                    if (i % 9 == 0) Color(0x6007050A) else Color(0x0FFFFFFF),
                    r * (0.677f + i * 0.0045f), style = Stroke(r * 0.00165f)
                )
            }
            val glint = Color(0x55FFFFFF)
            val clear = Color(0x00FFFFFF)
            drawCircle(
                Brush.sweepGradient(
                    0f to Color(0x0FFFFFFF), 0.037f to glint, 0.095f to clear,
                    0.46f to clear, 0.537f to glint, 0.595f to clear,
                    0.96f to clear, 1f to Color(0x0FFFFFFF)
                ), r * 0.991f
            )
            drawCircle(Color(0xFF0E0C11), r * 0.676f)
        }
        Box(
            Modifier.fillMaxSize(0.633f).graphicsLayer { rotationZ = rotation.value }.clip(CircleShape),
            contentAlignment = Alignment.Center
        ) { artwork() }
        // The arm extends beyond the platter. Keep the pivot fixed as the stylus lifts.
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 1000f, pivot = Offset.Zero) {
                val pivot = Offset(1058f, 84f)
                drawCircle(Color(0x24130C19), 64f, pivot)
                drawCircle(Color(0xFF494245), 49f, pivot)
                rotate(armAngle.value, pivot) { drawTonearm() }
                drawCircle(Brush.linearGradient(listOf(Color(0xFFB2ACAA), Color(0xFF403D40)),
                    pivot - Offset(34f, 34f), pivot + Offset(30f, 30f)), 37f, pivot)
                drawCircle(Color(0xFF141215), 29f, pivot)
                drawCircle(Brush.sweepGradient(listOf(Color(0xFF171518), Color(0xFF474246),
                    Color(0xFF100E11), Color(0xFF393738), Color(0xFF171518)), pivot), 25f, pivot)
            }
        }
    }
}

private fun DrawScope.drawTonearm() {
    val top = Offset(1095f, -65f)
    val joint = Offset(955f, 514f)
    val head = Offset(875f, 668f)
    fun shaft(color: Color, width: Float, shift: Offset) {
        drawLine(color, top + shift, joint + shift, width, StrokeCap.Round)
        drawLine(color, joint + shift, head + shift, width, StrokeCap.Round)
    }
    shaft(Color(0x20100714), 35f, Offset(7f, 7f))
    shaft(Color(0x40100714), 23f, Offset(4f, 4f))
    shaft(Color(0xFF242126), 19f, Offset.Zero)
    shaft(Color(0xFF737175), 12f, Offset(-2f, 0f))
    shaft(Color(0xFFC4C0C2), 5f, Offset(-4f, 0f))
    rotate(28f, head) {
        drawLine(Color(0xFFA8A4A3), head - Offset(0f, 22f), head + Offset(68f, -22f), 8f, StrokeCap.Round)
        drawRoundRect(Color(0xFF211F22), head - Offset(30f, 43f), Size(60f, 86f), CornerRadius(12f))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF797678), Color(0xFFEBE8E4)),
            head - Offset(20f, 40f), head + Offset(20f, 32f)),
            head - Offset(25f, 39f), Size(50f, 77f), CornerRadius(9f))
        for (x in listOf(-18f, 4f)) {
            drawRoundRect(Color(0xFF201E22), head + Offset(x, 7f), Size(14f, 16f), CornerRadius(3f))
        }
    }
}
