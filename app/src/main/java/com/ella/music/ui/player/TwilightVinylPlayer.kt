@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ella.music.ui.player

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
import com.ella.music.data.model.Song
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.PlayerQueueListIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs

private const val TWILIGHT_AUTO_HIDE_MS = 4_000L
private const val TWILIGHT_BROWSE_HOLD_MS = 3_200L
private val TwilightFavoritePink = Color(0xFFFF8191)

internal fun shouldInterceptTwilightLyricsBack(
    readingLyrics: Boolean,
    playerPageStyle: Int
): Boolean = readingLyrics &&
    SettingsManager.normalizePlayerPageStyle(playerPageStyle) == SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL

@Composable
internal fun TwilightVinylPlayer(
    song: Song?,
    coverBitmap: Bitmap?,
    playing: Boolean,
    isFavorite: Boolean,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    loading: Boolean,
    font: FontFamily?,
    wordLiftEnabled: Boolean,
    showTranslation: Boolean = true,
    currentPosition: Long,
    duration: Long,
    allowTapSeek: Boolean,
    queueExpanded: Boolean,
    reserveStatus: Boolean,
    reserveNavigation: Boolean,
    swipeModifier: Modifier,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleTranslation: () -> Unit,
    onMenu: () -> Unit,
    onArtist: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekMs: (Long) -> Unit,
    artwork: @Composable () -> Unit,
    queueSheet: @Composable () -> Unit
) {
    val active = playing && LocalPlayerSurfaceActive.current
    val palette = rememberTwilightCoverPalette(song, coverBitmap)
    val window = remember(lyrics) { TwilightLyricWindow(lyrics) }
    var reading by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlPulse by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrollParallaxPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(window.isEmpty) {
        if (window.isEmpty && reading) reading = false
    }
    LaunchedEffect(playing) {
        if (!playing) {
            controlsVisible = true
        } else if (!reading) {
            controlPulse++
        }
    }
    LaunchedEffect(reading, controlsVisible, playing, scrubbing, queueExpanded, controlPulse) {
        if (!playing || reading || !controlsVisible || scrubbing || queueExpanded) return@LaunchedEffect
        delay(TWILIGHT_AUTO_HIDE_MS)
        controlsVisible = false
    }

    BackHandler(
        enabled = shouldInterceptTwilightLyricsBack(
            readingLyrics = reading,
            playerPageStyle = SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL
        )
    ) {
        reading = false
        controlsVisible = true
        controlPulse++
    }

    val flutedBitmap = rememberFrostedFlutedBitmap(song, coverBitmap, palette, enabled = reading)
    val energy by rememberTwilightAudioEnergy(playing = playing, active = active)
    val quiet = !controlsVisible && playing && !queueExpanded
    val safeDuration = duration.coerceAtLeast(1L)
    val progress = (currentPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val playLabel = stringResource(R.string.desktop_lyric_play_pause)
    val moreLabel = stringResource(R.string.player_more_actions)
    val toggleLabel = stringResource(R.string.player_toggle_transport_controls)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .playerNoIndicationClick {
                controlsVisible = !controlsVisible
                if (controlsVisible) controlPulse++
            }
    ) {
        TwilightSkyBackground(palette = palette)
        AnimatedVisibility(
            visible = reading,
            enter = fadeIn(tween(380)),
            exit = fadeOut(tween(300))
        ) {
            FrostedFlutedBackground(
                flutedBitmap = flutedBitmap,
                palette = palette,
                energy = energy,
                verticalShiftPx = scrollParallaxPx
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (reserveStatus) Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility) else Modifier)
                .then(if (reserveNavigation) Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility) else Modifier)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: collapses in Vinyl quiet mode, remains softly visible in Full Lyrics quiet mode.
            val headerAlpha by animateFloatAsState(
                targetValue = when {
                    !quiet -> 1f
                    reading -> 0.72f
                    else -> 0f
                },
                animationSpec = tween(260),
                label = "twHeadAlpha"
            )
            TwilightHeaderBar(
                reading = reading,
                song = song,
                active = active,
                hasTranslations = window.hasTranslations,
                showTranslation = showTranslation,
                artwork = artwork,
                onBackOrDismiss = {
                    if (reading) {
                        reading = false
                        controlsVisible = true
                        controlPulse++
                    } else {
                        onDismiss()
                    }
                },
                onReturnToDisc = {
                    reading = false
                    controlsVisible = true
                    controlPulse++
                },
                onToggleTranslation = onToggleTranslation,
                onMenu = onMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = headerAlpha }
            )

            if (reading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    TwilightCenteredLyricsList(
                        window = window,
                        lyricIndex = lyricIndex,
                        currentPosition = currentPosition,
                        loading = loading,
                        font = font,
                        wordLiftEnabled = wordLiftEnabled,
                        showTranslation = showTranslation,
                        active = active,
                        palette = palette,
                        onSeekMs = onSeekMs,
                        onBlankTap = {
                            if (playing) {
                                controlsVisible = !controlsVisible
                                if (controlsVisible) controlPulse++
                            }
                        },
                        onParallaxChange = { scrollParallaxPx = it }
                    )
                }
            } else {
                Spacer(Modifier.weight(0.03f))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.50f),
                    contentAlignment = Alignment.Center
                ) {
                    val diameter = minOf(maxWidth * 0.76f, maxHeight * 0.90f)
                    Box(
                        modifier = Modifier
                            .size(diameter)
                            .then(swipeModifier)
                            .semantics { contentDescription = playLabel }
                            .playerNoIndicationClick(onPlayPause, onMenu)
                    ) {
                        TwilightRecord(
                            active = active,
                            playing = playing,
                            artwork = artwork,
                            showTonearm = true,
                            grooveProgress = progress
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TwilightText(
                        text = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_not_playing),
                        size = 22,
                        weight = FontWeight.Bold,
                        alpha = 0.98f,
                        font = font,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = moreLabel }
                            .playerNoIndicationClick(onMenu)
                            .padding(vertical = 3.dp)
                    )
                    song?.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                        TwilightText(
                            text = artist,
                            size = 15,
                            weight = FontWeight.Normal,
                            alpha = 0.78f,
                            font = font,
                            modifier = Modifier
                                .fillMaxWidth()
                                .playerNoIndicationClick(onArtist)
                                .padding(vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxWidth()
                        .playerNoIndicationClick {
                            if (!window.isEmpty) {
                                reading = true
                                controlsVisible = true
                            }
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    key(song?.id) {
                        TwilightLyrics(
                            lyrics = lyrics,
                            index = lyricIndex,
                            loading = loading,
                            font = font,
                            showTranslation = showTranslation,
                            wordLiftEnabled = wordLiftEnabled,
                            currentPosition = currentPosition,
                            active = active
                        )
                    }
                }
            }

            // Shared bottom transport slot: swaps cleanly between quiet draggable waveform and full controls.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (reading) 104.dp else 118.dp)
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = quiet,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    contentAlignment = Alignment.Center,
                    label = "twFooterMode"
                ) { isQuiet ->
                    if (isQuiet) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = toggleLabel },
                            contentAlignment = Alignment.Center
                        ) {
                            TwilightQuietWaveformBar(
                                song = song,
                                progress = progress,
                                playing = playing,
                                active = active,
                                energy = energy,
                                inkColor = palette.ink,
                                allowTapSeek = allowTapSeek,
                                onScrubActiveChange = {
                                    scrubbing = it
                                    if (!it) controlPulse++
                                },
                                onSeek = onSeek
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (reading) {
                                TwilightCompactWaveformRow(
                                    song = song,
                                    currentPositionMs = currentPosition,
                                    durationMs = duration,
                                    playing = playing,
                                    active = active,
                                    energy = energy,
                                    inkColor = palette.ink,
                                    allowTapSeek = allowTapSeek,
                                    onSeek = onSeek
                                )
                            } else {
                                CompositionLocalProvider(LocalPlayerContentColor provides Color.White) {
                                    GlowSeekBar(
                                        value = progress,
                                        onSeek = {
                                            controlPulse++
                                            onSeek(it)
                                        },
                                        allowTapSeek = allowTapSeek,
                                        modifier = Modifier.fillMaxWidth().height(34.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatTwilightClock(currentPosition),
                                        color = Color.White.copy(alpha = 0.74f),
                                        fontSize = 11.5.sp
                                    )
                                    Text(
                                        text = formatTwilightClock(duration),
                                        color = Color.White.copy(alpha = 0.74f),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            Spacer(Modifier.height(if (reading) 8.dp else 10.dp))
                            TwilightTransportRow(
                                playing = playing,
                                isFavorite = isFavorite,
                                frostedPlayButton = reading,
                                onToggleFavorite = {
                                    controlPulse++
                                    onToggleFavorite()
                                },
                                onPrevious = {
                                    controlPulse++
                                    onPrevious()
                                },
                                onPlayPause = {
                                    controlPulse++
                                    onPlayPause()
                                },
                                onNext = {
                                    controlPulse++
                                    onNext()
                                },
                                onToggleQueue = {
                                    controlPulse++
                                    onToggleQueue()
                                }
                            )
                        }
                    }
                }
            }
        }

        queueSheet()
    }
}

@Composable
internal fun HalfDiscTwilightPlayer(
    song: Song?,
    coverBitmap: Bitmap?,
    playing: Boolean,
    isFavorite: Boolean,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    loading: Boolean,
    font: FontFamily?,
    wordLiftEnabled: Boolean,
    showTranslation: Boolean = true,
    currentPosition: Long,
    duration: Long,
    allowTapSeek: Boolean,
    queueExpanded: Boolean,
    reserveStatus: Boolean,
    reserveNavigation: Boolean,
    swipeModifier: Modifier,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleTranslation: () -> Unit,
    onMenu: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekMs: (Long) -> Unit,
    artwork: @Composable () -> Unit,
    queueSheet: @Composable () -> Unit
) {
    val active = playing && LocalPlayerSurfaceActive.current
    val palette = rememberTwilightCoverPalette(song, coverBitmap)
    val window = remember(lyrics) { TwilightLyricWindow(lyrics) }
    val energy by rememberTwilightAudioEnergy(playing = playing, active = active)
    var controlsVisible by remember { mutableStateOf(true) }
    val quiet = !controlsVisible && playing && !queueExpanded
    val safeDuration = duration.coerceAtLeast(1L)
    val progress = (currentPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val playLabel = stringResource(R.string.desktop_lyric_play_pause)
    val moreLabel = stringResource(R.string.player_more_actions)

    LaunchedEffect(playing) {
        if (!playing) controlsVisible = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .playerNoIndicationClick {
                if (playing) controlsVisible = !controlsVisible
            }
    ) {
        val discDiameter = minOf(maxWidth * 0.62f, 250.dp)
        val peekingArcHeight = discDiameter * 0.42f

        HalfDiscAmbientMeshBackground(
            palette = palette,
            playing = playing,
            active = active,
            energy = energy
        )

        // Peeking spinning half-disc docked cleanly at top center; tap to play/pause, swipe to skip.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = -(discDiameter * 0.56f))
                .size(discDiameter)
                .graphicsLayer { alpha = 0.80f }
                .then(swipeModifier)
                .semantics { contentDescription = playLabel }
                .playerNoIndicationClick(onPlayPause, onMenu)
        ) {
            TwilightRecord(
                active = active,
                playing = playing,
                artwork = artwork,
                showTonearm = false,
                grooveProgress = progress
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (reserveStatus) Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility) else Modifier)
                .then(if (reserveNavigation) Modifier.windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility) else Modifier)
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar flanks the peeking disc without blocking taps on the disc center.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .graphicsLayer { alpha = if (quiet) 0.72f else 1f },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TwilightCircleIconButton(
                    contentDescription = stringResource(R.string.common_back),
                    onClick = onDismiss
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (window.hasTranslations) {
                        TwilightTranslationTogglePill(
                            enabled = showTranslation,
                            onClick = onToggleTranslation
                        )
                    }
                    TwilightCircleIconButton(
                        contentDescription = moreLabel,
                        onClick = onMenu
                    ) {
                        Icon(
                            imageVector = EllaIcons.More,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height((peekingArcHeight - 72.dp).coerceAtLeast(14.dp)))

            // Track title & artist seated cleanly beneath the peeking vinyl rim.
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .playerNoIndicationClick(onMenu)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TwilightText(
                    text = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_not_playing),
                    size = 16,
                    weight = FontWeight.SemiBold,
                    alpha = 0.96f,
                    font = font,
                    modifier = Modifier.fillMaxWidth(0.78f)
                )
                song?.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                    TwilightText(
                        text = artist,
                        size = 12,
                        weight = FontWeight.Normal,
                        alpha = 0.70f,
                        font = font,
                        modifier = Modifier.fillMaxWidth(0.74f).padding(top = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Full centered word-highlighted lyrics canvas.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (window.isEmpty) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (!loading) {
                            TwilightText(
                                text = stringResource(R.string.player_twilight_instrumental),
                                size = 15,
                                weight = FontWeight.Medium,
                                alpha = 0.68f,
                                font = font
                            )
                        }
                    }
                } else {
                    TwilightCenteredLyricsList(
                        window = window,
                        lyricIndex = lyricIndex,
                        currentPosition = currentPosition,
                        loading = loading,
                        font = font,
                        wordLiftEnabled = wordLiftEnabled,
                        showTranslation = showTranslation,
                        active = active,
                        palette = palette,
                        onSeekMs = onSeekMs,
                        onBlankTap = {
                            if (playing) controlsVisible = !controlsVisible
                        },
                        onParallaxChange = {}
                    )
                }
            }

            // Sleek compact dynamic waveform footer (collapses to quiet waveform when tapped).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 104.dp)
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = quiet,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    contentAlignment = Alignment.Center,
                    label = "halfDiscFooter"
                ) { isQuiet ->
                    if (isQuiet) {
                        TwilightQuietWaveformBar(
                            song = song,
                            progress = progress,
                            playing = playing,
                            active = active,
                            energy = energy,
                            inkColor = palette.ink,
                            allowTapSeek = allowTapSeek,
                            onScrubActiveChange = {},
                            onSeek = onSeek
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TwilightCompactWaveformRow(
                                song = song,
                                currentPositionMs = currentPosition,
                                durationMs = duration,
                                playing = playing,
                                active = active,
                                energy = energy,
                                inkColor = palette.ink,
                                allowTapSeek = allowTapSeek,
                                onSeek = onSeek
                            )
                            Spacer(Modifier.height(8.dp))
                            TwilightTransportRow(
                                playing = playing,
                                isFavorite = isFavorite,
                                frostedPlayButton = true,
                                onToggleFavorite = onToggleFavorite,
                                onPrevious = onPrevious,
                                onPlayPause = onPlayPause,
                                onNext = onNext,
                                onToggleQueue = onToggleQueue
                            )
                        }
                    }
                }
            }
        }

        queueSheet()
    }
}

@Composable
private fun TwilightHeaderBar(
    reading: Boolean,
    song: Song?,
    active: Boolean,
    hasTranslations: Boolean,
    showTranslation: Boolean,
    artwork: @Composable () -> Unit,
    onBackOrDismiss: () -> Unit,
    onReturnToDisc: () -> Unit,
    onToggleTranslation: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val miniRotation = remember { Animatable(0f) }
    LaunchedEffect(active, reading) {
        if (active && reading) {
            miniRotation.snapTo(miniRotation.value % 360f)
            miniRotation.animateTo(
                miniRotation.value + 360f,
                infiniteRepeatable(tween(20_000, easing = LinearEasing))
            )
        }
    }

    Row(
        modifier = modifier.height(46.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TwilightCircleIconButton(
            contentDescription = stringResource(
                if (reading) R.string.player_twilight_back_to_disc else R.string.common_back
            ),
            onClick = onBackOrDismiss
        ) {
            Icon(
                imageVector = if (reading) EllaIcons.ChevronBackward else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (reading) 24.dp else 28.dp)
            )
        }

        if (reading) {
            // Frameless spinning mini-vinyl disc + song title & artist; tapping returns cleanly to Vinyl view.
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onReturnToDisc)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF121118))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .graphicsLayer { rotationZ = miniRotation.value }
                ) {
                    artwork()
                }
                Column(modifier = Modifier.widthIn(max = 190.dp)) {
                    Text(
                        text = song?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_not_playing),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    song?.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                        Text(
                            text = artist,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (reading && hasTranslations) {
                TwilightTranslationTogglePill(
                    enabled = showTranslation,
                    onClick = onToggleTranslation
                )
            }
            TwilightCircleIconButton(
                contentDescription = stringResource(R.string.player_more_actions),
                onClick = onMenu
            ) {
                Icon(
                    imageVector = EllaIcons.More,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun TwilightTranslationTogglePill(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val label = stringResource(R.string.player_twilight_toggle_translation)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                width = 0.9.dp,
                color = Color.White.copy(alpha = if (enabled) 0.24f else 0.14f),
                shape = CircleShape
            )
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.player_twilight_translation_badge),
            color = Color.White.copy(alpha = if (enabled) 0.92f else 0.48f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun TwilightCircleIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp = 44.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .semantics { this.contentDescription = contentDescription }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun TwilightTransportRow(
    playing: Boolean,
    isFavorite: Boolean,
    frostedPlayButton: Boolean,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleQueue: () -> Unit
) {
    val playSize = if (frostedPlayButton) 50.dp else 58.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(60.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TwilightCircleIconButton(
            contentDescription = stringResource(R.string.common_favorite),
            onClick = onToggleFavorite
        ) {
            Icon(
                imageVector = if (isFavorite) EllaIcons.FavoriteFill else EllaIcons.FavoriteOutline,
                contentDescription = null,
                tint = if (isFavorite) TwilightFavoritePink else Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(23.dp)
            )
        }
        TwilightCircleIconButton(
            contentDescription = stringResource(R.string.common_previous),
            onClick = onPrevious
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_skip_previous),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(27.dp)
            )
        }
        val playPauseLabel = stringResource(R.string.desktop_lyric_play_pause)
        Box(
            modifier = Modifier
                .size(playSize)
                .clip(CircleShape)
                .background(
                    if (frostedPlayButton) Color.White.copy(alpha = 0.16f) else Color.White
                )
                .then(
                    if (frostedPlayButton) {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    } else {
                        Modifier
                    }
                )
                .semantics {
                    contentDescription = playPauseLabel
                }
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) EllaIcons.Pause else EllaIcons.Play,
                contentDescription = null,
                tint = if (frostedPlayButton) Color.White else Color(0xFF292437),
                modifier = Modifier.size(if (frostedPlayButton) 24.dp else 28.dp)
            )
        }
        TwilightCircleIconButton(
            contentDescription = stringResource(R.string.common_next),
            onClick = onNext
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_skip_next),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(27.dp)
            )
        }
        TwilightCircleIconButton(
            contentDescription = stringResource(R.string.player_queue_title),
            onClick = onToggleQueue
        ) {
            PlayerQueueListIcon(
                color = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun TwilightCenteredLyricsList(
    window: TwilightLyricWindow,
    lyricIndex: Int,
    currentPosition: Long,
    loading: Boolean,
    font: FontFamily?,
    wordLiftEnabled: Boolean,
    showTranslation: Boolean,
    active: Boolean,
    palette: TwilightCoverPalette,
    onSeekMs: (Long) -> Unit,
    onBlankTap: () -> Unit,
    onParallaxChange: (Float) -> Unit
) {
    if (window.isEmpty) {
        Box(
            modifier = Modifier.fillMaxSize().playerNoIndicationClick(onBlankTap),
            contentAlignment = Alignment.Center
        ) {
            if (!loading) {
                TwilightText(stringResource(R.string.player_no_lyrics), 15, FontWeight.Medium, 0.72f, font)
            }
        }
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val position = rememberLyricFramePosition(currentPosition, playing = active)
    val activeEntryIndex = remember(window, lyricIndex) { window.activeEntryIndex(lyricIndex) }
    val firstCueMs = remember(window) { window.firstTimeMs }
    val showIntroDots = activeEntryIndex < 0 && firstCueMs > 0L && currentPosition < firstCueMs

    val userDragging by listState.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    LaunchedEffect(userDragging, listState.isScrollInProgress) {
        if (userDragging) {
            browsing = true
        } else if (browsing && !listState.isScrollInProgress) {
            delay(TWILIGHT_BROWSE_HOLD_MS)
            browsing = false
        }
    }

    val centeredPreviewIndex by remember(window) {
        derivedStateOf {
            val info = listState.layoutInfo
            val items = info.visibleItemsInfo
            if (items.isEmpty()) return@derivedStateOf -1
            val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1)
            val anchorY = info.viewportStartOffset + (viewportHeight * 0.46f)
            items.minByOrNull { abs((it.offset + it.size / 2f) - anchorY) }?.index ?: -1
        }
    }

    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, window.size) {
        val ratio = (listState.firstVisibleItemIndex.toFloat() / window.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        onParallaxChange((0.5f - ratio) * 28f)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .playerNoIndicationClick(onBlankTap)
    ) {
        val viewportHeight = maxHeight
        val topPad = viewportHeight * 0.41f
        val bottomPad = viewportHeight * 0.45f
        var hasInitialSnap by remember(window) { mutableStateOf(false) }

        LaunchedEffect(activeEntryIndex, browsing, window) {
            if (browsing) return@LaunchedEffect
            val target = activeEntryIndex.coerceIn(0, (window.size - 1).coerceAtLeast(0))
            if (listState.layoutInfo.totalItemsCount > target) {
                if (!hasInitialSnap) {
                    listState.scrollToItem(index = target, scrollOffset = 0)
                    hasInitialSnap = true
                } else {
                    listState.animateScrollToItem(index = target, scrollOffset = 0)
                }
            }
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = topPad, bottom = bottomPad, start = 14.dp, end = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.14f to Color.Black,
                                0.85f to Color.Black,
                                1f to Color.Transparent
                            )
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(
                items = window.entries,
                key = { _, entry -> entry.sourceIndex }
            ) { idx, entry ->
                val isCurrent = idx == activeEntryIndex
                val isPreviewed = browsing && idx == centeredPreviewIndex
                val distance = if (activeEntryIndex < 0) (idx + 1).coerceAtMost(3) else abs(idx - activeEntryIndex).coerceAtMost(3)

                val targetAlpha = when {
                    isCurrent -> 1f
                    isPreviewed -> 0.96f
                    browsing -> 0.62f
                    distance == 1 -> 0.54f
                    distance == 2 -> 0.34f
                    else -> 0.21f
                }
                val targetScale = when {
                    isCurrent -> 1.055f
                    isPreviewed -> 1.015f
                    browsing -> 0.985f
                    distance == 1 -> 0.98f
                    distance == 2 -> 0.96f
                    else -> 0.945f
                }
                val rowAlpha by animateFloatAsState(targetAlpha, tween(340), label = "lrcRowAlpha")
                val rowScale by animateFloatAsState(targetScale, tween(340), label = "lrcRowScale")
                val rowBlurDp = when {
                    isCurrent || browsing || distance <= 1 -> 0.dp
                    distance == 2 -> 0.5.dp
                    else -> 1.0.dp
                }

                val translated = entry.translation?.takeIf { showTranslation && it.isNotBlank() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 11.dp)
                        .graphicsLayer {
                            alpha = rowAlpha
                            scaleX = rowScale
                            scaleY = rowScale
                        }
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && rowBlurDp > 0.dp) {
                                Modifier.blur(rowBlurDp)
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            browsing = false
                            onSeekMs(entry.timeMs)
                            scope.launch {
                                listState.animateScrollToItem(index = idx, scrollOffset = 0)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCurrent) {
                        // Soft cover-hue focus halo behind the active centered lyric line.
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                Brush.radialGradient(
                                    colors = listOf(palette.glowBand, Color.Transparent),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.width * 0.56f
                                )
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isCurrent && entry.words.isNotEmpty()) {
                            CompositionLocalProvider(LocalKaraokeWordGlow provides true) {
                                TimedLyricText(
                                    text = entry.primary,
                                    words = entry.words,
                                    positionMs = Long.MIN_VALUE,
                                    positionClock = position,
                                    active = true,
                                    style = TextStyle(
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        lineHeight = 31.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = font,
                                        textAlign = TextAlign.Center,
                                        shadow = Shadow(Color(0x80060410), Offset(0f, 3f), 14f)
                                    ),
                                    contentColor = Color.White,
                                    wordLiftEnabled = wordLiftEnabled,
                                    wordLiftScale = 0.78f,
                                    sustainGlowScale = 0.72f,
                                    unsungAlpha = 0.46f,
                                    singleLine = false,
                                    glowColor = palette.glowText,
                                    glowRadius = 18f,
                                    lineStartMs = entry.words.first().startMs,
                                    lineEndMs = entry.words.last().endMs,
                                    onWordClick = { _ ->
                                        browsing = false
                                        onSeekMs(entry.timeMs)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Text(
                                text = entry.primary.trim(),
                                color = Color.White,
                                fontSize = if (isCurrent) 20.sp else 18.sp,
                                lineHeight = if (isCurrent) 31.sp else 28.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = font,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (translated != null) {
                            Text(
                                text = translated,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = font,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Intro breathing dots before the first vocal line enters.
        if (showIntroDots && !browsing) {
            TwilightIntroDots(
                dotColor = palette.glowDot,
                active = active,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = viewportHeight * 0.44f)
            )
        }

        // Browsing center time-guide line: timestamp on left, faded hairline, jump-to-play button on right.
        val previewEntry = window.entryAt(centeredPreviewIndex)
        AnimatedVisibility(
            visible = browsing && previewEntry != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (viewportHeight * 0.46f) - 16.dp)
                .fillMaxWidth()
        ) {
            if (previewEntry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x880C0A18))
                            .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = formatTwilightClock(previewEntry.timeMs),
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.White.copy(alpha = 0.34f),
                                        0.18f to Color.Transparent,
                                        0.82f to Color.Transparent,
                                        1f to Color.White.copy(alpha = 0.34f)
                                    )
                                )
                            )
                    )
                    val jumpLabel = stringResource(R.string.player_twilight_seek_to_line)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .semantics { contentDescription = jumpLabel }
                            .clickable {
                                browsing = false
                                onSeekMs(previewEntry.timeMs)
                                scope.launch {
                                    listState.animateScrollToItem(
                                        index = centeredPreviewIndex.coerceAtLeast(0),
                                        scrollOffset = 0
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = EllaIcons.Play,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TwilightIntroDots(
    dotColor: Color,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "introDots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { idx ->
            val pulse = if (active) {
                transition.animateFloat(
                    initialValue = 0.28f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900, delayMillis = idx * 180, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dot$idx"
                ).value
            } else {
                0.45f
            }
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer {
                        alpha = pulse
                        val s = 0.84f + pulse * 0.30f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
private fun TwilightText(
    text: String,
    size: Int,
    weight: FontWeight,
    alpha: Float,
    font: FontFamily?,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = Color.White.copy(alpha = alpha),
            fontWeight = weight,
            fontFamily = font,
            textAlign = TextAlign.Center,
            shadow = Shadow(Color(0x44241530), Offset(0f, 2f), 8f)
        ),
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = size.sp, stepSize = 1.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

internal data class TwilightLyricEntry(
    val sourceIndex: Int,
    val timeMs: Long,
    val primary: String,
    val words: List<LyricWord>,
    val translation: String? = null
)

internal class TwilightLyricWindow(lyrics: List<LyricLine>) {
    val entries: List<TwilightLyricEntry> = lyrics.withPlayerFauxWordTiming().mapIndexedNotNull { index, line ->
        if (line.isOpeningMetadata) return@mapIndexedNotNull null
        val backingOnly = line.text.isMusicSymbolOnly()
        val primary = if (backingOnly) line.backgroundText.orEmpty() else line.text
        if (primary.isMusicSymbolOnly()) return@mapIndexedNotNull null
        val words = if (backingOnly) line.backgroundWords else line.words
        val translation = line.translation
            ?.trim()
            ?.takeUnless { it.isMusicSymbolOnly() || it == primary.trim() }
        TwilightLyricEntry(index, line.timeMs, primary, words, translation)
    }

    val isEmpty: Boolean get() = entries.isEmpty()
    val size: Int get() = entries.size
    val hasTranslations: Boolean get() = entries.any { !it.translation.isNullOrBlank() }
    val firstTimeMs: Long get() = entries.firstOrNull()?.timeMs ?: 0L

    fun centerAt(sourceIndex: Int): Int {
        val match = entries.binarySearchBy(sourceIndex) { it.sourceIndex }
        // During an interlude retain the last sung line. Before the first cue, preview line one.
        return if (match >= 0) match else (-match - 2).coerceAtLeast(0)
    }

    fun activeEntryIndex(sourceIndex: Int): Int {
        if (sourceIndex < 0 || entries.isEmpty()) return -1
        val match = entries.binarySearchBy(sourceIndex) { it.sourceIndex }
        return if (match >= 0) match else (-match - 2).coerceAtLeast(-1)
    }

    fun entryAt(position: Int): TwilightLyricEntry? = entries.getOrNull(position)

    fun textAt(position: Int): String = entries.getOrNull(position)?.primary.orEmpty()
}

@Composable
internal fun TwilightLyrics(
    lyrics: List<LyricLine>,
    index: Int,
    loading: Boolean,
    font: FontFamily?,
    showTranslation: Boolean,
    wordLiftEnabled: Boolean,
    currentPosition: Long,
    active: Boolean
) {
    val window = remember(lyrics) { TwilightLyricWindow(lyrics) }
    if (window.isEmpty) {
        if (!loading) TwilightText(stringResource(R.string.player_no_lyrics), 15, FontWeight.Medium, 0.76f, font)
        return
    }
    val position = rememberLyricFramePosition(currentPosition, playing = active)
    AnimatedContent(
        targetState = window.centerAt(index),
        transitionSpec = {
            val direction = if (targetState >= initialState) 1 else -1
            (slideInVertically(tween(170)) { direction * it / 6 } + fadeIn(tween(110, delayMillis = 60))) togetherWith
                (slideOutVertically(tween(90)) { -direction * it / 6 } + fadeOut(tween(60)))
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
                        if (current) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                TwilightCurrentLine(entry, position, font, wordLiftEnabled, translated != null)
                                if (translated != null) {
                                    TwilightText(translated, 15, FontWeight.SemiBold, 0.92f, font, Modifier.fillMaxWidth())
                                }
                            }
                        } else {
                            TwilightText(
                                text = entry.primary.trim(),
                                size = 15,
                                weight = FontWeight.Medium,
                                alpha = 0.56f,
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
private fun TwilightCurrentLine(
    entry: TwilightLyricEntry,
    position: State<Long>,
    font: FontFamily?,
    wordLiftEnabled: Boolean,
    bilingual: Boolean
) {
    val size = if (bilingual) 18 else 19
    if (entry.words.isEmpty()) {
        TwilightText(entry.primary.trim(), size, FontWeight.Bold, 1f, font)
    } else {
        CompactKaraokeLine(
            entry.primary, entry.words, position, Color.White, size, FontWeight.Bold,
            font = font, centered = true, wordLiftEnabled = wordLiftEnabled
        )
    }
}

@Composable
private fun TwilightRecord(
    active: Boolean,
    playing: Boolean,
    artwork: @Composable () -> Unit,
    showTonearm: Boolean = true,
    grooveProgress: Float = 0f
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            rotation.snapTo(rotation.value % 360f)
            rotation.animateTo(rotation.value + 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)))
        }
    }
    val targetArmAngle = if (playing) (grooveProgress.coerceIn(0f, 1f) * 9f) else -21f
    val armAngle = animateFloatAsState(
        targetArmAngle,
        tween(600, easing = FastOutSlowInEasing),
        label = "tonearm"
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val r = size.width / 2
            drawCircle(Color(0x280F0818), r * 1.07f)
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
        if (showTonearm) {
            // The arm extends beyond the platter. Keep the pivot fixed as the stylus lifts.
            Canvas(Modifier.fillMaxSize()) {
                scale(size.width / 1000f, pivot = Offset.Zero) {
                    val pivot = Offset(1058f, 84f)
                    drawCircle(Color(0x24130C19), 64f, pivot)
                    drawCircle(Color(0xFF494245), 49f, pivot)
                    rotate(armAngle.value, pivot) { drawTonearm() }
                    drawCircle(
                        Brush.linearGradient(
                            listOf(Color(0xFFB2ACAA), Color(0xFF403D40)),
                            pivot - Offset(34f, 34f), pivot + Offset(30f, 30f)
                        ),
                        37f, pivot
                    )
                    drawCircle(Color(0xFF141215), 29f, pivot)
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(
                                Color(0xFF171518), Color(0xFF474246),
                                Color(0xFF100E11), Color(0xFF393738), Color(0xFF171518)
                            ),
                            pivot
                        ),
                        25f, pivot
                    )
                }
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
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color(0xFF797678), Color(0xFFEBE8E4)),
                head - Offset(20f, 40f), head + Offset(20f, 32f)
            ),
            head - Offset(25f, 39f), Size(50f, 77f), CornerRadius(9f)
        )
        for (x in listOf(-18f, 4f)) {
            drawRoundRect(Color(0xFF201E22), head + Offset(x, 7f), Size(14f, 16f), CornerRadius(3f))
        }
    }
}
