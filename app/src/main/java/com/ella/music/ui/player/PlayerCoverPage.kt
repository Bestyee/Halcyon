@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.ella.music.ui.player

import androidx.compose.foundation.gestures.detectTapGestures

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.jvm.JvmSerializableLambda
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.CoverPreviewDialog
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.PlayerQueueListIcon
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.data.ActionMenuIds
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.SettingsManager
import com.ella.music.data.repository.MusicRepository
import com.ella.music.data.remote.RemoteMusicProvider
import com.ella.music.data.remote.RemoteMusicSourceConfig
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.AbRepeatState
import com.ella.music.viewmodel.PlayerViewModel
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

/**
 * Keeps player controls visually clear of the bottom edge even when an OEM reports no gesture
 * inset while its gesture handle is still visible. The system inset is retained when available;
 * the fixed 8dp clearance is the stable fallback for hidden/zero-inset navigation bars.
 */
internal val PlayerBottomClearanceFallback = 8.dp

@Composable
private fun PlayerBottomClearance(
    reserveNavigation: Boolean = true
) {
    if (reserveNavigation) {
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
    Spacer(modifier = Modifier.height(PlayerBottomClearanceFallback))
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CoverPlayerPage(
    context: Context,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    song: Song?,
    embeddedCover: Bitmap?,
    paletteBitmap: Bitmap?,
    annotation: String,
    dynamicCoverFailedPath: String?,
    dynamicCoverEnabled: Boolean,
    dynamicCoverCustomFolders: List<String>,
    musicVideoCustomFolders: List<String>,
    musicVideoSyncEnabled: Boolean,
    musicVideoVisible: Boolean,
    videoPlaybackActive: Boolean,
    immersiveAlbumCover: Boolean,
    coverContentColor: Boolean,
    playerBackgroundEnabled: Boolean,
    playerBackgroundUri: String,
    playerBackgroundOpacity: Float,
    playerBackgroundDim: Float,
    beautifulLyricsBackground: Boolean,
    hiResLogoEnabled: Boolean,
    hiResLogoUri: String,
    isPlaying: Boolean,
    currentPosition: Long,
    duration: Long,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    abRepeatState: AbRepeatState,
    audioInfo: AudioInfo?,
    palette: PlayerPalette,
    flowEffectMode: Int,
    dynamicFlowEnabled: Boolean,
    lyrics: List<LyricLine>,
    lyricsLoading: Boolean,
    currentLyricIndex: Int,
    miniLyricLine: LyricLine?,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    lyricPageKeepScreenOn: Boolean,
    appleMusicWordLiftEnabled: Boolean,
    lyricFormatAvailability: MusicRepository.LyricFormatAvailability,
    preferTtmlLyrics: Boolean?,
    lyricSourceMode: Int,
    lyricLayoutProfile: PlayerLyricLayoutProfile,
    fontFamily: FontFamily?,
    translationFontFamily: FontFamily? = fontFamily,
    fontPath: String,
    fontWeight: FontWeight,
    fontScale: Float,
    secondaryFontScale: Float,
    primaryTextSizeSp: Float,
    secondaryTextSizeSp: Float,
    lyricPerspectiveEffect: Boolean,
    lyricPerspectiveYAngle: Int,
    lyricTextAlign: Int,
    playerTapSeekEnabled: Boolean,
    playerShowTotalDuration: Boolean,
    coverSwipeEnabled: Boolean,
    playerTitlePosition: Int,
    playerPageStyle: Int,
    defaultAppleMusicShowLyrics: Boolean = false,
    showPlayerKeepScreenOnAction: Boolean,
    playerKeepScreenOn: Boolean,
    menuExpanded: Boolean,
    queueExpanded: Boolean,
    playlist: List<Song>,
    librarySongs: List<Song> = emptyList(),
    currentQueueIndexHint: Int = -1,
    favoriteSongKeys: Set<String> = emptySet(),
    loadSongRating: (Song) -> Int = { 0 },
    ratingRevision: Int = 0,
    sleepTimerEndRealtimeMs: Long?,
    stopAfterCurrentEnabled: Boolean,
    sleepTimerCustomMinutes: Int,
    sleepTimerStopAfterCurrent: Boolean,
    playbackSpeed: Float,
    playbackPitch: Float,
    isFavorite: Boolean,
    audioSessionId: Int,
    visualizerEnabled: Boolean,
    visualizerOpacity: Float,
    visualizerOpacityPercent: Int,
    lyricOffsetMs: Long,
    metadataEditorId: String,
    lyricTimingEditorId: String,
    onVisualizerEnabled: (Boolean) -> Unit,
    onVisualizerOpacityChange: (Int) -> Unit,
    onPlayerKeepScreenOnChange: (Boolean) -> Unit,
    onDynamicCoverFailed: (String) -> Unit,
    onToggleMusicVideo: () -> Unit,
    onOpenMusicVideoLandscape: () -> Unit,
    onMatchDynamicCover: () -> Unit,
    onToggleMenu: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismissMenu: () -> Unit,
    onToggleQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    onDismissPlayer: () -> Unit = {},
    onShowLyrics: () -> Unit,
    onLyricLineClick: (LyricLine) -> Unit,
    onLyricLineLongClick: (LyricLine) -> Unit,
    /** #727: opening blank-lyric scrubs preview through the seek bar and commit on release. */
    onOpeningLyricPreview: ((Long?) -> Unit)? = null,
    onOpeningLyricCommit: ((Long) -> Unit)? = null,
    onTogglePronunciation: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleLyricKeepScreenOn: () -> Unit,
    onToggleLyricPerspectiveEffect: () -> Unit,
    onLyricPerspectiveYAngle: (Int) -> Unit,
    onLyricSourceMode: (Int) -> Unit,
    onLyricFormatPreference: (Boolean) -> Unit,
    onLyricFontScale: (Float) -> Unit,
    onLyricSecondaryFontScale: (Float) -> Unit,
    onLyricPrimaryTextSize: (Float) -> Unit,
    onLyricSecondaryTextSize: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onAbRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onSwipePrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onQueueSongClick: (Int) -> Unit,
    onRemoveQueueSong: (Int) -> Unit,
    onMoveQueueSong: (Int, Int) -> Unit,
    onAddQueueToPlaylist: () -> Unit,
    onClearQueue: () -> Unit,
    onAlbum: () -> Unit,
    onArtist: () -> Unit,
    onNavigateToAlbumId: (Long) -> Unit,
    onNavigateToArtistName: (String) -> Unit,
    onDownload: () -> Unit,
    onLandscape: () -> Unit,
    onLyricTheater: () -> Unit,
    onSongInfo: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShareSong: () -> Unit,
    onLyricShare: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onSetRating: () -> Unit,
    onSongAudio: () -> Unit,
    onAiInterpret: () -> Unit,
    onSpectrum: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onDeleteSong: () -> Unit,
    onEditMetadata: () -> Unit,
    onLyricTiming: () -> Unit,
    onMatchOnlineLyrics: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenMetadataEditor: () -> Unit,
    onStopAfterCurrent: (Boolean) -> Unit,
    onTimer: (Int) -> Unit,
    onCustomTimerMinutes: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onSpeed: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onLyricOffset: (Long) -> Unit,
    actionMenuInitialPage: PlayerActionSheetPage,
    drawBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val playWhenReady by playerViewModel.playWhenReady.collectAsState()
    val previousSong by playerViewModel.previousSong.collectAsState()
    val nextSong by playerViewModel.nextSong.collectAsState()
    val sleepTimerSongKeys by playerViewModel.sleepTimerStopAfterSongKeys.collectAsState()
    val isActuallyPaused = !isPlaying && !playWhenReady
    // The transport glyph must reflect the player's actual transport state. playWhenReady only
    // describes the request/intent to play and remains true while buffering or after a stale
    // controller snapshot, which can make the icon disagree with the sound.
    val visualIsPlaying = isPlaying
    // While the new track's model is still resolving, keep serving the previous track's
    // resolved model so cover surfaces never drop to the default placeholder mid-switch.
    var lastResolvedCoverModel by remember { mutableStateOf<Any?>(null) }
    val staticCoverPreviewModel by produceState<Any?>(
        initialValue = resolveCoverPreviewModel(song, null) ?: lastResolvedCoverModel,
        song?.let {
            listOf(it.playlistIdentityKey(), it.dateModified, it.fileSize, it.coverUrl).joinToString("|")
        }
    ) {
        value = withContext(Dispatchers.IO) {
            preferredCoverPreviewModel(
                originalModel = song?.let(playerViewModel::getOriginalCoverModel),
                decodedFallback = resolveCoverPreviewModel(song, null)
            )
        }
    }
    LaunchedEffect(staticCoverPreviewModel) {
        if (staticCoverPreviewModel != null) lastResolvedCoverModel = staticCoverPreviewModel
    }
    // A decoded player bitmap is only a display fallback. Preview and the cover surface must
    // keep the original file/embedded bytes, otherwise Coil's ORIGINAL request still shows the
    // downsampled thumbnail (#609).
    val resolvedStaticCoverPreviewModel = preferredCoverPreviewModel(
        originalModel = staticCoverPreviewModel,
        decodedFallback = embeddedCover
    )
    // Keep one painter alive above the Apple Music cover/lyrics switch. The two layouts use the
    // same artwork at different bounds; recreating AsyncImage inside AnimatedContent briefly
    // cleared the painter and produced a visible flash on tablets.
    val stableArtworkRequest = remember(context, resolvedStaticCoverPreviewModel) {
        ImageRequest.Builder(context)
            .data(resolvedStaticCoverPreviewModel)
            .size(2048)
            .build()
    }
    val rawArtworkPainter = rememberAsyncImagePainter(model = stableArtworkRequest)
    // Sticky painter: keeps drawing the previous track's decoded artwork while the next
    // request is in flight, so switching songs never flashes the empty/default frame.
    val stableArtworkPainter = remember { RetainedArtworkPainter() }
    val artworkPainterState by rawArtworkPainter.state.collectAsState()
    if (artworkPainterState is AsyncImagePainter.State.Success) {
        stableArtworkPainter.inner = artworkPainterState.painter
    } else if (stableArtworkRequest.data == null) {
        stableArtworkPainter.inner = null
    }
    // Keep an opened preview as a snapshot.  Changing tracks must update the player behind the
    // dialog, not dismiss or replace the artwork the user is currently inspecting.
    var previewCover by remember { mutableStateOf<PlayerCoverPreview?>(null) }
    val coverLongPressPreviewEnabled by playerViewModel.settingsManager.playerCoverLongPressPreviewEnabled
        .collectAsState(initial = true)
    val musicVideoFullscreenButtonEnabled by playerViewModel.settingsManager.musicVideoFullscreenButtonEnabled
        .collectAsState(initial = SettingsManager.DEFAULT_MUSIC_VIDEO_FULLSCREEN_BUTTON_ENABLED)
    val musicVideoLongPressInfoEnabled by playerViewModel.settingsManager.musicVideoLongPressInfoEnabled
        .collectAsState(initial = SettingsManager.DEFAULT_MUSIC_VIDEO_LONG_PRESS_INFO_ENABLED)
    val musicVideoLongPressImmersiveLyricsEnabled by playerViewModel.settingsManager.musicVideoLongPressImmersiveLyricsEnabled
        .collectAsState(initial = SettingsManager.DEFAULT_MUSIC_VIDEO_LONG_PRESS_IMMERSIVE_LYRICS_ENABLED)
    val playerAlbumCoverCornerRadius by playerViewModel.settingsManager.playerAlbumCoverCornerRadius
        .collectAsState(initial = SettingsManager.DEFAULT_PLAYER_ALBUM_COVER_CORNER_RADIUS_DP)
    // #781 当前行歌词位置: every cover-page lyric surface anchors the current row at the
    // shared user position (ten-thousandths of its viewport height).
    val lyricFocusPosition by playerViewModel.settingsManager.playerLyricFocusPosition
        .collectAsState(
            initial = LocalAppleMusicLyricsViewPreferences.current?.focusPosition
                ?: SettingsManager.DEFAULT_PLAYER_LYRIC_FOCUS_POSITION
        )
    val lyricFocusRatio = lyricFocusPosition / 10_000f
    val playerMusicVideoCornerRadius by playerViewModel.settingsManager.playerMusicVideoCornerRadius
        .collectAsState(initial = SettingsManager.DEFAULT_PLAYER_MUSIC_VIDEO_CORNER_RADIUS_DP)
    var showMusicVideoInfo by remember { mutableStateOf(false) }
    val immersiveLyricSwipeEnabled by playerViewModel.settingsManager.playerImmersiveLyricSwipe
        .collectAsState(initial = false)
    val appleMusicImmersiveSquareCover by playerViewModel.settingsManager.appleMusicPlayerImmersiveCover
        .collectAsState(initial = false)
    val centerTitle by playerViewModel.settingsManager.playerCenterTitle.collectAsState(initial = false)
    val appleMusicUseAppleFavorite by playerViewModel.settingsManager.appleMusicUseAppleFavorite
        .collectAsState(initial = true)
    val systemBarsReserveSpace by playerViewModel.settingsManager.systemBarsReserveSpace
        .collectAsState(initial = SettingsManager.DEFAULT_SYSTEM_BARS_RESERVE_SPACE)
    val playerSystemBarsMode by playerViewModel.settingsManager.playerSystemBarsMode
        .collectAsState(initial = SettingsManager.DEFAULT_PLAYER_SYSTEM_BARS_MODE)
    val globalSystemBarsMode by playerViewModel.settingsManager.systemBarsMode
        .collectAsState(initial = SettingsManager.SYSTEM_BARS_MODE_SHOW_BOTH)
    val effectivePlayerSystemBarsMode = SettingsManager.playerSystemBarsEffectiveMode(
        playerMode = playerSystemBarsMode,
        globalMode = globalSystemBarsMode
    )
    val shouldReserveStatusBar = systemBarsReserveSpace || effectivePlayerSystemBarsMode !in setOf(
        SettingsManager.SYSTEM_BARS_MODE_HIDE_STATUS,
        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
    )
    val shouldReserveNavigationBar = systemBarsReserveSpace || effectivePlayerSystemBarsMode !in setOf(
        SettingsManager.SYSTEM_BARS_MODE_HIDE_NAVIGATION,
        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
    )
    val bluetoothDeviceName = rememberBluetoothOutputName()
    val queueLocked by playerViewModel.queueLocked.collectAsState()
    val navidromeConfig by playerViewModel.settingsManager.navidromeConfig.collectAsState(
        initial = RemoteMusicSourceConfig(RemoteMusicProvider.Navidrome, "")
    )
    val openSubsonicConfig by playerViewModel.settingsManager.openSubsonicConfig.collectAsState(
        initial = RemoteMusicSourceConfig(RemoteMusicProvider.OpenSubsonic, "")
    )
    val remoteStreamMaxBitRate = when (song?.onlineSource) {
        RemoteMusicProvider.Navidrome.id -> navidromeConfig.streamMaxBitRate
        RemoteMusicProvider.OpenSubsonic.id -> openSubsonicConfig.streamMaxBitRate
        else -> null
    }
    val rawNonImmersiveShortcuts by playerViewModel.settingsManager.nonImmersivePlayerShortcutItems
        .collectAsState(initial = SettingsManager.DEFAULT_NON_IMMERSIVE_PLAYER_SHORTCUT_ITEMS)
    val nonImmersiveShortcutIds = remember(rawNonImmersiveShortcuts) {
        if (rawNonImmersiveShortcuts.isBlank()) {
            emptyList()
        } else {
            rawNonImmersiveShortcuts.split(',')
                .filter { it.isNotBlank() && (it in ActionMenuIds.playerShortcutCatalog || it == ActionMenuIds.REMOTE_QUALITY) }
                .distinct()
                .take(SettingsManager.MAX_NON_IMMERSIVE_PLAYER_SHORTCUT_ITEMS)
        }
    }
    val visibleNonImmersiveShortcutIds = remember(nonImmersiveShortcutIds, song) {
        nonImmersiveShortcutIds.filter { id ->
            ActionMenuIds.isAvailableFor(id, song) && id != ActionMenuIds.VIEW_MV
        }
    }
    val posterNavigator = com.ella.music.ui.navigation.LocalAppNavigator.current
    var localActionMenuPage by remember { mutableStateOf<PlayerActionSheetPage?>(null) }
    val executePlayerAction: (String) -> Unit = { actionId ->
        when (actionId) {
            ActionMenuIds.SPEED -> localActionMenuPage = PlayerActionSheetPage.Speed
            ActionMenuIds.EQUALIZER -> onOpenEqualizer()
            ActionMenuIds.TIMER -> localActionMenuPage = PlayerActionSheetPage.Timer
            ActionMenuIds.ADD_TO_PLAYLIST -> onAddToPlaylist()
            ActionMenuIds.PLAY_NEXT -> onPlayNext()
            ActionMenuIds.ADD_TO_QUEUE -> onAddToQueue()
            ActionMenuIds.SHARE -> onShareSong()
            ActionMenuIds.LYRIC_SHARE -> onLyricShare()
            ActionMenuIds.AI -> onAiInterpret()
            ActionMenuIds.INFO -> onSongInfo()
            ActionMenuIds.AUDIO_OUTPUT -> localActionMenuPage = PlayerActionSheetPage.AudioOutput
            ActionMenuIds.CASTING -> openSystemOutputSwitcher(context)
            ActionMenuIds.AB_REPEAT -> onAbRepeat()
            ActionMenuIds.LANDSCAPE -> onLandscape()
            ActionMenuIds.LYRIC_THEATER -> onLyricTheater()
            ActionMenuIds.POSTER_WALL -> posterNavigator(com.ella.music.ui.navigation.Screen.PosterWall.route)
            ActionMenuIds.LYRICS_DISPLAY -> localActionMenuPage = PlayerActionSheetPage.LyricDisplay
            ActionMenuIds.MINI_LYRICS_STYLE -> localActionMenuPage = PlayerActionSheetPage.MiniLyricStyle
            ActionMenuIds.SPECTRUM -> onSpectrum()
            ActionMenuIds.RATING -> onSetRating()
            ActionMenuIds.SONG_AUDIO -> onSongAudio()
            ActionMenuIds.DYNAMIC_COVER -> onMatchDynamicCover()
            ActionMenuIds.VISUALIZER -> localActionMenuPage = PlayerActionSheetPage.Visualizer
            ActionMenuIds.EDIT_TAGS -> onOpenMetadataEditor()
            ActionMenuIds.LYRIC_TIMING -> onLyricTiming()
            ActionMenuIds.ONLINE_LYRICS -> onMatchOnlineLyrics()
            ActionMenuIds.LYRIC_OFFSET -> localActionMenuPage = PlayerActionSheetPage.LyricOffset
            ActionMenuIds.KEEP_SCREEN_ON -> if (showPlayerKeepScreenOnAction) onPlayerKeepScreenOnChange(!playerKeepScreenOn)
            ActionMenuIds.DOWNLOAD -> onDownload()
            ActionMenuIds.VIEW_MV -> Unit
            ActionMenuIds.DELETE -> onDeleteSong()
        }
    }
    val syncMusicVideoPlayPause = onPlayPause
    val onMusicVideoInfoLongPress: (() -> Unit)? = null
    val portraitDynamicCover = false
    val skipCoverSwipeModifier = rememberCoverSwipeModifier(
        swipeEnabled = coverSwipeEnabled,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onNext,
        hintColor = palette.onBackground,
        previousSongTitle = previousSong?.title,
        nextSongTitle = nextSong?.title
    )
    val coverSwipeModifier = skipCoverSwipeModifier
    // The immersive-lyrics page has no other skip gesture on its artwork, so it always swipes,
    // independent of the "cover swipe to skip" toggle.
    val immersivePageArtworkSwipeModifier = rememberCoverSwipeModifier(
        swipeEnabled = true,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onNext,
        hintColor = palette.onBackground,
        previousSongTitle = previousSong?.title,
        nextSongTitle = nextSong?.title
    )
    val immersiveLyricSwipeModifier = rememberCoverSwipeModifier(
        swipeEnabled = immersiveLyricSwipeEnabled,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onNext,
        hintColor = palette.onBackground,
        previousSongTitle = previousSong?.title,
        nextSongTitle = nextSong?.title,
        dismissEnabled = false
    )

    val playerConfiguration = LocalConfiguration.current
    val playerScreenAspectRatio = if (playerConfiguration.screenHeightDp > 0) {
        playerConfiguration.screenWidthDp.toFloat() / playerConfiguration.screenHeightDp.toFloat()
    } else {
        null
    }
    val canvasFill = false
    val canvasChrome = rememberSpotifyCanvasChrome(
        active = false,
        paused = menuExpanded || localActionMenuPage != null || queueExpanded
    )
    // Keep this large captured closure out of invokedynamic lowering: its debug
    // DEX fails Android 16 verification when the cover page is first opened.
    CompositionLocalProvider(
        LocalSpotifyCanvasChrome provides canvasChrome,
        com.ella.music.ui.components.LocalRetainCoverArtwork provides true
    ) {
    BoxWithConstraints(modifier = modifier, content = @JvmSerializableLambda {
        val rootPlayerWidth = maxWidth
        val rootPlayerHeight = maxHeight
        val useWidePlayer = maxWidth > maxHeight && maxWidth >= 700.dp
        // A phone in landscape can also exceed the wide-player dp threshold. Keep its previous
        // landscape composition independent from the tablet-specific centered column below.
        val isLargeScreenDevice = LocalConfiguration.current.smallestScreenWidthDp >= 600
        val isSmallWindow = maxWidth < 300.dp || (maxWidth < 420.dp && maxHeight < 560.dp)
        // Tall-but-narrow or short floating windows: the lyric preview overflows and the bottom
        // transport controls get clipped. Compact the lyrics (smaller, single line) and drop the
        // visualizer to reclaim vertical space, keeping the 1:1 cover untouched.
        val compactWindow = !useWidePlayer && (maxHeight < 720.dp || maxWidth < 340.dp)
        val effectiveMiniLyricLine = miniLyricLine.takeUnless { isSmallWindow }
        val showHiResLogo = hiResLogoEnabled && audioInfo?.isHiResLogoTrack() == true
        val titleAboveCover = !immersiveAlbumCover &&
            playerTitlePosition == com.ella.music.data.SettingsManager.PLAYER_TITLE_POSITION_ABOVE_COVER
        val constrainedPortraitContent = !immersiveAlbumCover && maxHeight < 620.dp
        // Full-width artwork like the 1.2.2 layout. The height cap is only a guard for short
        // or wide windows, so the fixed transport area near the gesture bar is never squeezed;
        // on regular portrait phones the width term wins and the cover fills the page.
        val nonImmersiveCoverSize = minOf(
            (maxWidth - 56.dp).coerceAtLeast(0.dp),
            maxHeight * if (constrainedPortraitContent) 0.42f else 0.46f
        )
        // Credits reserve artwork space, but must not turn the lyric preview into an unusable
        // single strip. Only genuinely compact windows use the compact lyric presentation.
        val compactNonImmersiveLyrics = compactWindow
        // The shared player background may be a bright wallpaper or cover.  Its extracted
        // foreground color is not a reliable contrast signal, so use the root safety color
        // consistently for every page component that receives a palette directly.
        val pagePalette = palette.copy(onBackground = LocalPlayerContentColor.current)
        val selectedPlayerPageStyle =
            com.ella.music.data.SettingsManager.normalizePlayerPageStyle(playerPageStyle)
        val usesAlternatePortraitPage =
            selectedPlayerPageStyle != com.ella.music.data.SettingsManager.PLAYER_PAGE_STYLE_HALCYON
        val showCustomPlayerBackground =
            playerBackgroundEnabled && playerBackgroundUri.isNotBlank() &&
                (useWidePlayer || !immersiveAlbumCover || usesAlternatePortraitPage)
        if (drawBackground && !useWidePlayer) {
            SharedPlayerPageBackground(
                song = song,
                embeddedCover = embeddedCover,
                paletteBitmap = paletteBitmap,
                palette = pagePalette,
                currentPositionMs = currentPosition,
                isPlaying = isPlaying,
                playerBackgroundEnabled = playerBackgroundEnabled,
                playerBackgroundUri = playerBackgroundUri,
                playerBackgroundOpacity = playerBackgroundOpacity,
                playerBackgroundDim = playerBackgroundDim,
                beautifulLyricsBackground = beautifulLyricsBackground,
                dynamicFlowEnabled = dynamicFlowEnabled,
                useBlurBackground = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        @Composable
        fun StyledPlayerArtwork(
            cornerRadius: androidx.compose.ui.unit.Dp,
            modifier: Modifier = Modifier,
            contentScale: ContentScale = ContentScale.Fit,
            showOverlayBadges: Boolean = true,
            swipeModifier: Modifier = coverSwipeModifier
        ) {
            val coverShape = RoundedCornerShape(cornerRadius)
            Box(
                modifier = Modifier
                    .playerMorphArtwork()
                    .then(modifier)
                    .graphicsLayer {
                        shape = coverShape
                        clip = true
                    }
                    .clip(coverShape)
                    .then(
                        if (coverLongPressPreviewEnabled && resolvedStaticCoverPreviewModel != null) {
                            Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    previewCover = PlayerCoverPreview(
                                        model = resolvedStaticCoverPreviewModel,
                                        title = song?.coverPreviewDisplayTitle().orEmpty(),
                                        saveName = song?.coverPreviewSaveName().orEmpty()
                                    )
                                }
                            )
                        } else Modifier
                    )
                    .then(swipeModifier),
                contentAlignment = Alignment.Center
            ) {
                AlbumArtView(
                    song = song,
                    embeddedCover = embeddedCover,
                    coverModel = resolvedStaticCoverPreviewModel,
                    artworkPainter = stableArtworkPainter,
                    cornerRadius = cornerRadius,
                    contentScale = contentScale,
                    showHiResLogo = false,
                    modifier = Modifier.fillMaxSize()
                )
                // RawS cover-overlay visualizer, clipped by this artwork's shape.
                PlayerCoverVisualizerSlot()
                if (showOverlayBadges && showHiResLogo) {
                    HiResLogoBadge(
                        logoUri = hiResLogoUri,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    )
                }
            }
        }


        @Composable
        fun MusicVideoArtworkOverlay(
            modifier: Modifier = Modifier,
            cornerRadiusDp: Float = 0f,
            fullscreenPadding: PaddingValues = PaddingValues(top = 10.dp, end = 60.dp),
            togglePadding: PaddingValues = PaddingValues(10.dp)
        ) = Unit

        @Composable
        fun TwilightQueueSheet() {
            PlayerQueueSheet(
                show = queueExpanded,
                playlist = playlist,
                currentSongKey = song?.playlistIdentityKey(),
                currentQueueIndexHint = currentQueueIndexHint,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                queueLocked = queueLocked,
                favoriteSongKeys = favoriteSongKeys,
                loadSongRating = loadSongRating,
                ratingRevision = ratingRevision,
                onCyclePlaybackMode = onCyclePlaybackMode,
                onToggleQueueLock = playerViewModel::toggleQueueLock,
                onDismiss = onDismissQueue,
                onSongClick = onQueueSongClick,
                onRemoveSong = onRemoveQueueSong,
                onMoveSong = onMoveQueueSong,
                onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                onAddQueueToPlaylist = onAddQueueToPlaylist,
                onClearQueue = onClearQueue
            )
        }

        @Composable
        fun TwilightVinylPage() {
            TwilightVinylPlayer(
                song = song,
                coverBitmap = paletteBitmap ?: embeddedCover,
                playing = visualIsPlaying,
                isFavorite = isFavorite,
                lyrics = lyrics,
                lyricIndex = currentLyricIndex,
                loading = lyricsLoading,
                font = fontFamily,
                wordLiftEnabled = appleMusicWordLiftEnabled,
                showTranslation = showTranslation,
                currentPosition = currentPosition,
                duration = duration,
                allowTapSeek = playerTapSeekEnabled,
                queueExpanded = queueExpanded,
                reserveStatus = shouldReserveStatusBar,
                reserveNavigation = shouldReserveNavigationBar,
                swipeModifier = coverSwipeModifier,
                onDismiss = onDismissPlayer,
                onPlayPause = syncMusicVideoPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onToggleFavorite = onToggleFavorite,
                onToggleQueue = onToggleQueue,
                onToggleTranslation = onToggleTranslation,
                onMenu = onToggleMenu,
                onArtist = onArtist,
                onSeek = onSeek,
                onSeekMs = { playerViewModel.seekTo(it) },
                artwork = {
                    AlbumArtView(
                        song = song,
                        embeddedCover = embeddedCover,
                        coverModel = resolvedStaticCoverPreviewModel,
                        artworkPainter = stableArtworkPainter,
                        cornerRadius = 0.dp,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                queueSheet = { TwilightQueueSheet() }
            )
        }

        @Composable
        fun HalfDiscTwilightPage() {
            HalfDiscTwilightPlayer(
                song = song,
                coverBitmap = paletteBitmap ?: embeddedCover,
                playing = visualIsPlaying,
                isFavorite = isFavorite,
                lyrics = lyrics,
                lyricIndex = currentLyricIndex,
                loading = lyricsLoading,
                font = fontFamily,
                wordLiftEnabled = appleMusicWordLiftEnabled,
                showTranslation = showTranslation,
                currentPosition = currentPosition,
                duration = duration,
                allowTapSeek = playerTapSeekEnabled,
                queueExpanded = queueExpanded,
                reserveStatus = shouldReserveStatusBar,
                reserveNavigation = shouldReserveNavigationBar,
                swipeModifier = coverSwipeModifier,
                onDismiss = onDismissPlayer,
                onPlayPause = syncMusicVideoPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onToggleFavorite = onToggleFavorite,
                onToggleQueue = onToggleQueue,
                onToggleTranslation = onToggleTranslation,
                onMenu = onToggleMenu,
                onSeek = onSeek,
                onSeekMs = { playerViewModel.seekTo(it) },
                artwork = {
                    AlbumArtView(
                        song = song,
                        embeddedCover = embeddedCover,
                        coverModel = resolvedStaticCoverPreviewModel,
                        artworkPainter = stableArtworkPainter,
                        cornerRadius = 0.dp,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                queueSheet = { TwilightQueueSheet() }
            )
        }


        @Composable
        fun SignalPlayerPage() {
            val signalInk = Color(0xFFB7F3FF)
            val signalCyan = Color(0xFF3DE3FF)
            val signalPalette = remember(pagePalette) {
                pagePalette.copy(
                    top = Color(0xFF04090E),
                    middle = Color(0xFF04090E),
                    bottom = Color(0xFF04090E),
                    accent = signalCyan,
                    onBackground = signalInk
                )
            }
            // Synthetic oscilloscope phase; freezes exactly where playback pauses.
            val wavePhase = remember { Animatable(0f) }
            LaunchedEffect(visualIsPlaying) {
                if (visualIsPlaying) {
                    while (true) {
                        wavePhase.animateTo(
                            targetValue = wavePhase.value + (2f * PI).toFloat(),
                            animationSpec = tween(durationMillis = 2400, easing = LinearEasing)
                        )
                    }
                }
            }
            val queueIndex = currentQueueIndexHint.takeIf { it in playlist.indices }
                ?: playlist.indexOfFirst { candidate ->
                    song?.let { candidate.id == it.id && candidate.path == it.path } == true
                }
            val discAreaHeight = minOf(
                maxHeight * if (compactWindow) 0.34f else 0.40f,
                maxWidth * 0.92f
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF04090E))
                    .then(
                        if (shouldReserveStatusBar) {
                            Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                        } else {
                            Modifier
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CH-%02d".format((queueIndex + 1).coerceAtLeast(1)),
                        color = signalCyan.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.4.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "%s / %s".format(
                            formatTime(currentPosition),
                            formatTime(duration)
                        ),
                        color = signalInk.copy(alpha = 0.55f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(discAreaHeight)
                ) {
                    val discSize = minOf(maxWidth * 0.62f, maxHeight * 0.86f)
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(discSize)
                    ) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        var ringRadius = radius
                        while (ringRadius > radius * 0.32f) {
                            drawCircle(
                                color = Color(0xFF16303C),
                                radius = ringRadius,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )
                            ringRadius -= radius * 0.09f
                        }
                        val tickCount = 48
                        for (i in 0 until tickCount) {
                            val angle = i * 2f * PI / tickCount
                            val inner = radius * 0.97f
                            val outer = radius * if (i % 4 == 0) 1.0f else 0.985f
                            drawLine(
                                color = signalInk.copy(alpha = 0.30f),
                                start = Offset(
                                    center.x + inner * kotlin.math.cos(angle).toFloat(),
                                    center.y + inner * kotlin.math.sin(angle).toFloat()
                                ),
                                end = Offset(
                                    center.x + outer * kotlin.math.cos(angle).toFloat(),
                                    center.y + outer * kotlin.math.sin(angle).toFloat()
                                ),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        val progress = if (duration > 0) {
                            (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        drawArc(
                            color = signalCyan,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    StyledPlayerArtwork(
                        cornerRadius = 1000.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(discSize * 0.56f),
                        contentScale = ContentScale.Crop,
                        showOverlayBadges = false
                    )
                    MusicVideoArtworkOverlay(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(discSize * 0.56f),
                        cornerRadiusDp = 1000f,
                        fullscreenPadding = PaddingValues(top = 14.dp, end = 62.dp),
                        togglePadding = PaddingValues(top = 14.dp, end = 14.dp)
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(54.dp)
                ) {
                    val barCount = 44
                    val slot = size.width / barCount
                    val barWidth = slot * 0.48f
                    val centerY = size.height / 2f
                    for (i in 0 until barCount) {
                        val wave = abs(
                            sin(i * 0.55 + wavePhase.value) * 0.62 +
                                sin(i * 1.37 + wavePhase.value * 1.6) * 0.38
                        ).toFloat()
                        val barHeight = size.height * (0.16f + 0.74f * wave)
                        drawRoundRect(
                            color = signalCyan.copy(alpha = 0.30f + 0.62f * wave),
                            topLeft = Offset(i * slot + (slot - barWidth) / 2f, centerY - barHeight / 2f),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f)
                        )
                    }
                    drawLine(
                        color = signalInk.copy(alpha = 0.28f),
                        start = Offset(0f, centerY),
                        end = Offset(size.width, centerY),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val currentLyricText = lyrics.getOrNull(currentLyricIndex)
                        ?.text
                        ?.takeIf { it.isNotBlank() }
                    val nextLyricText = lyrics.getOrNull(currentLyricIndex + 1)
                        ?.text
                        ?.takeIf { it.isNotBlank() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (currentLyricText != null) {
                            Text(
                                text = "▸ $currentLyricText",
                                color = signalInk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.6.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = signalCyan.copy(alpha = 0.55f),
                                        offset = Offset(0f, 0f),
                                        blurRadius = 18f
                                    )
                                )
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 20.dp)
                            .padding(horizontal = 44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (nextLyricText != null) {
                            Text(
                                text = nextLyricText,
                                color = signalInk.copy(alpha = 0.42f),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    PlayerProgressBlock(
                        currentPosition = currentPosition,
                        duration = duration,
                        song = song,
                        audioInfo = audioInfo,
                        bluetoothDeviceName = bluetoothDeviceName,
                        playbackModeLabel = if (musicVideoVisible) "MV" else null,
                        palette = signalPalette,
                        allowTapSeek = playerTapSeekEnabled,
                        showTotalDuration = playerShowTotalDuration,
                        onSeek = onSeek,
                        fontFamily = fontFamily,
                        onInfoLongPress = onMusicVideoInfoLongPress
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                PlayerTransportControls(
                    isPlaying = visualIsPlaying,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    palette = signalPalette,
                    queueExpanded = queueExpanded,
                    playlist = playlist,
                    currentQueueIndexHint = currentQueueIndexHint,
                    favoriteSongKeys = favoriteSongKeys,
                    loadSongRating = loadSongRating,
                    ratingRevision = ratingRevision,
                    currentSongKey = song?.playlistIdentityKey(),
                    queueLocked = queueLocked,
                    onCyclePlaybackMode = onCyclePlaybackMode,
                    onToggleQueueLock = playerViewModel::toggleQueueLock,
                    onPrevious = onPrevious,
                    onPlayPause = syncMusicVideoPlayPause,
                    onNext = onNext,
                    onToggleQueue = onToggleQueue,
                    onDismissQueue = onDismissQueue,
                    onQueueSongClick = onQueueSongClick,
                    onRemoveQueueSong = onRemoveQueueSong,
                    onMoveQueueSong = onMoveQueueSong,
                    onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                    onAddQueueToPlaylist = onAddQueueToPlaylist,
                    onClearQueue = onClearQueue,
                    modifier = Modifier.requiredHeight(76.dp)
                )
                PlayerBottomClearance(reserveNavigation = shouldReserveNavigationBar)
            }
        }


        if (useWidePlayer) {
            LandscapeCoverPlayerPage(
                song = song,
                embeddedCover = embeddedCover,
                paletteBitmap = paletteBitmap,
                annotation = annotation,
                isPlaying = visualIsPlaying,
                currentPosition = currentPosition,
                duration = duration,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                audioInfo = audioInfo,
                hiResLogoEnabled = hiResLogoEnabled,
                hiResLogoUri = hiResLogoUri,
                palette = pagePalette,
                flowEffectMode = flowEffectMode,
                dynamicFlowEnabled = dynamicFlowEnabled,
                customBackgroundUri = playerBackgroundUri.takeIf { showCustomPlayerBackground }.orEmpty(),
                customBackgroundOpacity = playerBackgroundOpacity,
                customBackgroundDim = playerBackgroundDim,
                beautifulLyricsBackground = beautifulLyricsBackground,
                lyrics = lyrics,
                lyricsLoading = lyricsLoading,
                currentLyricIndex = currentLyricIndex,
                showTranslation = showTranslation,
                showPronunciation = showPronunciation,
                appleMusicWordLiftEnabled = appleMusicWordLiftEnabled,
                fontFamily = fontFamily,
                translationFontFamily = translationFontFamily,
                fontPath = fontPath,
                fontWeight = fontWeight,
                fontScale = fontScale,
                secondaryFontScale = secondaryFontScale,
                primaryTextSizeSp = primaryTextSizeSp,
                secondaryTextSizeSp = secondaryTextSizeSp,
                lyricPerspectiveEffect = lyricPerspectiveEffect,
                lyricPerspectiveYAngle = lyricPerspectiveYAngle,
                lyricTextAlign = lyricTextAlign,
                showTotalDuration = playerShowTotalDuration,
                playerTapSeekEnabled = playerTapSeekEnabled,
                playerTitlePosition = playerTitlePosition,
                coverSwipeEnabled = coverSwipeEnabled,
                previousSongTitle = previousSong?.title,
                nextSongTitle = nextSong?.title,
                coverLongPressPreviewEnabled = coverLongPressPreviewEnabled &&
                    resolvedStaticCoverPreviewModel != null,
                queueExpanded = queueExpanded,
                playlist = playlist,
                currentQueueIndexHint = currentQueueIndexHint,
                queueLocked = queueLocked,
                favoriteSongKeys = favoriteSongKeys,
                loadSongRating = loadSongRating,
                ratingRevision = ratingRevision,
                audioSessionId = audioSessionId,
                visualizerEnabled = visualizerEnabled,
                visualizerOpacity = visualizerOpacity,
                onDynamicCoverFailed = onDynamicCoverFailed,
                isFavorite = isFavorite,
                onToggleMenu = onToggleMenu,
                onToggleFavorite = onToggleFavorite,
                onToggleQueue = onToggleQueue,
                onDismissQueue = onDismissQueue,
                onToggleQueueLock = playerViewModel::toggleQueueLock,
                onShowLyrics = onShowLyrics,
                onLyricLineClick = onLyricLineClick,
                onLyricLineLongClick = onLyricLineLongClick,
                onOpeningLyricPreview = onOpeningLyricPreview,
                onOpeningLyricCommit = onOpeningLyricCommit,
                onSeek = onSeek,
                onCyclePlaybackMode = onCyclePlaybackMode,
                onPrevious = onPrevious,
                onSwipePrevious = onSwipePrevious,
                onPreviewCover = {
                    resolvedStaticCoverPreviewModel?.let { model ->
                        previewCover = PlayerCoverPreview(
                            model = model,
                            title = song?.coverPreviewDisplayTitle().orEmpty(),
                            saveName = song?.coverPreviewSaveName().orEmpty()
                        )
                    }
                },
                onPlayPause = syncMusicVideoPlayPause,
                onNext = onNext,
                onQueueSongClick = onQueueSongClick,
                onRemoveQueueSong = onRemoveQueueSong,
                onMoveQueueSong = onMoveQueueSong,
                onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                onAddQueueToPlaylist = onAddQueueToPlaylist,
                onClearQueue = onClearQueue,
                 onLineClick = onShowLyrics,
                 onArtist = onArtist,
                 onSongInfo = onSongInfo,
                 drawBackground = drawBackground,
                modifier = Modifier.fillMaxSize().spotifyCanvasChromeFade()
            )
        } else {
            when (selectedPlayerPageStyle) {
                SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL -> TwilightVinylPage()
                SettingsManager.PLAYER_PAGE_STYLE_HALF_DISC -> HalfDiscTwilightPage()
                SettingsManager.PLAYER_PAGE_STYLE_SIGNAL -> {
                    Box(modifier = Modifier.fillMaxSize().spotifyCanvasChromeFade()) {
                        SignalPlayerPage()
                    }
                }
                else -> {
            // A static immersive cover is always a screen-width square. Metadata annotations
            // belong to the section below and must never squeeze the artwork into a shorter Fit
            // container, which exposes the black backing at both sides of a square cover.
            val immersiveCoverHeight = maxWidth
            // When the status bar is hidden but its space is still reserved, the foreground
            // pager is pushed down. Lift the immersive cover back over the reserved band so
            // the artwork reaches the window edge while the controls below keep the inset.
            val immersiveStatusBarLift = with(LocalDensity.current) {
                if (systemBarsReserveSpace && effectivePlayerSystemBarsMode in setOf(
                        SettingsManager.SYSTEM_BARS_MODE_HIDE_STATUS,
                        SettingsManager.SYSTEM_BARS_MODE_HIDE_BOTH
                    )
                ) WindowInsets.statusBarsIgnoringVisibility.getTop(this).toDp() else 0.dp
            }
            Column(
                modifier = Modifier.fillMaxSize().spotifyCanvasChromeFade(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (immersiveAlbumCover) {
                    val immersiveCoverCornerRadius = 0.dp
                    val immersiveCoverShape = RoundedCornerShape(immersiveCoverCornerRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = -immersiveStatusBarLift)
                            .height(immersiveCoverHeight + immersiveStatusBarLift)
                            .playerMorphArtwork()
                            .graphicsLayer {
                                shape = immersiveCoverShape
                                clip = true
                                // The artwork fades into the one full-screen flow canvas behind
                                // both the cover and lyric pages. Offscreen compositing is required
                                // for the destination-in mask to affect only this artwork layer.
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .clip(immersiveCoverShape)
                            .then(
                                // Soft bottom fade into the shared flow canvas 閳?same for static and
                                // dynamic covers so immersive mode does not hard-cut video artwork.
                                Modifier.drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.00f to Color.White,
                                                0.70f to Color.White,
                                                0.88f to Color.White.copy(alpha = 0.62f),
                                                1.00f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                }
                            )
                            .then(
                                if (coverLongPressPreviewEnabled && resolvedStaticCoverPreviewModel != null) {
                                    Modifier.combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            previewCover = PlayerCoverPreview(
                                                model = resolvedStaticCoverPreviewModel,
                                                title = song?.coverPreviewDisplayTitle().orEmpty(),
                                                saveName = song?.coverPreviewSaveName().orEmpty()
                                            )
                                        }
                                    )
                                } else Modifier
                            )
                            .then(coverSwipeModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        FullBleedCover(
                            song = song,
                            embeddedCover = embeddedCover,
                            coverModel = resolvedStaticCoverPreviewModel,
                            cornerRadius = immersiveCoverCornerRadius,
                            modifier = Modifier.fillMaxSize()
                        )
                        PlayerCoverVisualizerSlot()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            // The root PlayerScreen owns one full-screen flow renderer. Keeping
                            // this surface transparent makes the mini-lyric area the exact lower
                            // crop of the canvas that remains visible on the immersive lyric page.
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val useFlexibleMiniLyricsViewport = !compactWindow
                        val hasMiniLyricsViewport = effectiveMiniLyricLine != null ||
                            (lyrics.isEmpty() && !lyricsLoading)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (centerTitle) Spacer(Modifier.width(62.dp))
                            PlayerSongMetaText(
                                textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start,
                                song = song,
                                annotation = annotation,
                                titleFontSize = 22.sp,
                                artistFontSize = 14.sp,
                                artistAlpha = 0.54f,
                                showArtistWithAnnotation = true,
                                contentColor = pagePalette.onBackground,
                                fontFamily = fontFamily,
                                 onArtistClick = onArtist,
                                 onTitleLongClick = onSongInfo,
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        // 收藏隐藏时文字右端要与封面右端对齐，不再受标题宽度上限 (#759)
                                        if (centerTitle || !LocalPlayerQuickGestures.current.showFavorite) {
                                            Modifier
                                        } else {
                                            Modifier.widthIn(max = 230.dp)
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(20.dp))
                            if (!centerTitle) PlayerHeaderAction(
                                kind = PlayerHeaderActionKind.Favorite,
                                selected = isFavorite,
                                onClick = onToggleFavorite
                            )
                            PlayerHeaderAction(kind = PlayerHeaderActionKind.More, onClick = onToggleMenu)
                        }

                        if (effectiveMiniLyricLine != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            MiniLyricsPreview(
                                lyrics = lyrics,
                                currentIndex = currentLyricIndex,
                                showTranslation = showTranslation,
                                showPronunciation = showPronunciation,
                                currentPositionMs = currentPosition,
                                isPlaying = isPlaying,
                                isPaused = isActuallyPaused,
                                fontFamily = fontFamily,
                                translationFontFamily = translationFontFamily,
                                fontWeight = fontWeight,
                                compact = compactWindow,
                                legacyWindow = true,
                                contentColor = pagePalette.onBackground,
                                wordLiftEnabled = appleMusicWordLiftEnabled,
                                onLineClick = { onShowLyrics() },
                                onLineDoubleClick = syncMusicVideoPlayPause,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(immersiveLyricSwipeModifier)
                                    .then(
                                        if (useFlexibleMiniLyricsViewport) {
                                            // Consume the former spacer above the progress block.
                                            // The fixed progress/transport/footer area below is
                                            // therefore unchanged with or without visualization.
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.height(
                                                if (compactWindow) {
                                                    miniLyricsCompactHeight(
                                                        effectiveMiniLyricLine,
                                                        showTranslation,
                                                        showPronunciation
                                                    )
                                                } else {
                                                    miniLyricsPreviewHeight(
                                                        effectiveMiniLyricLine,
                                                        showTranslation,
                                                        showPronunciation
                                                    )
                                                }
                                            )
                                        }
                                    )
                            )
                        } else if (lyrics.isEmpty() && !lyricsLoading) {
                            Spacer(modifier = Modifier.height(6.dp))
                            MiniNoLyricsPreview(
                                contentColor = pagePalette.onBackground,
                                fontWeight = fontWeight,
                                onClick = onShowLyrics,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(immersiveLyricSwipeModifier)
                                    .then(
                                        if (useFlexibleMiniLyricsViewport) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.height(if (compactWindow) 40.dp else 150.dp)
                                        }
                                    )
                            )
                        }

                        if (!hasMiniLyricsViewport || !useFlexibleMiniLyricsViewport) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        PlayerProgressBlock(
                            currentPosition = currentPosition,
                            duration = duration,
                            song = song,
                            audioInfo = audioInfo,
                            bluetoothDeviceName = bluetoothDeviceName,
                            playbackModeLabel = if (musicVideoVisible) "MV" else null,
                            palette = pagePalette,
                            allowTapSeek = playerTapSeekEnabled,
                            showTotalDuration = playerShowTotalDuration,
                            onSeek = onSeek,
                            fontFamily = fontFamily,
                            onInfoLongPress = onMusicVideoInfoLongPress
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PlayerTransportControls(
                            isPlaying = visualIsPlaying,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            palette = pagePalette,
                            queueExpanded = queueExpanded,
                            playlist = playlist,
                            currentQueueIndexHint = currentQueueIndexHint,
                            favoriteSongKeys = favoriteSongKeys,
                            loadSongRating = loadSongRating,
                            ratingRevision = ratingRevision,
                            currentSongKey = song?.playlistIdentityKey(),
                            queueLocked = queueLocked,
                            onCyclePlaybackMode = onCyclePlaybackMode,
                            onToggleQueueLock = playerViewModel::toggleQueueLock,
                            onPrevious = onPrevious,
                            onPlayPause = syncMusicVideoPlayPause,
                            onNext = onNext,
                            onToggleQueue = onToggleQueue,
                            onDismissQueue = onDismissQueue,
                            onQueueSongClick = onQueueSongClick,
                            onRemoveQueueSong = onRemoveQueueSong,
                            onMoveQueueSong = onMoveQueueSong,
                            onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                            onAddQueueToPlaylist = onAddQueueToPlaylist,
                            onClearQueue = onClearQueue,
                            modifier = Modifier.requiredHeight(76.dp)
                        )
                        PlayerBottomClearance(reserveNavigation = shouldReserveNavigationBar)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (shouldReserveStatusBar) {
                                    Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                        if (titleAboveCover) {
                            PlayerCoverTitleRow(
                                centerTitle = centerTitle,
                                song = song,
                                annotation = annotation,
                                palette = pagePalette,
                                fontFamily = fontFamily,
                                isFavorite = isFavorite,
                                onArtist = onArtist,
                                onToggleFavorite = onToggleFavorite,
                                onSongInfo = onSongInfo,
                                modifier = Modifier
                                    .width(nonImmersiveCoverSize)
                                    .align(Alignment.CenterHorizontally)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                        // The configurable radii apply only to the default Halcyon, non-
                        // immersive cover page. Alternate layouts keep their authored shapes.
                        val albumCoverCornerRadius = playerAlbumCoverCornerRadius.dp
                        val coverShape = RoundedCornerShape(albumCoverCornerRadius)
                        Box(
                            modifier = Modifier
                                .size(nonImmersiveCoverSize)
                                .playerMorphArtwork()
                                .graphicsLayer {
                                    shape = coverShape
                                    clip = true
                                }
                                .clip(coverShape)
                                .then(
                                    if (coverLongPressPreviewEnabled && resolvedStaticCoverPreviewModel != null) {
                                        Modifier.combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                previewCover = PlayerCoverPreview(
                                                    model = resolvedStaticCoverPreviewModel,
                                                    title = song?.coverPreviewDisplayTitle().orEmpty(),
                                                    saveName = song?.coverPreviewSaveName().orEmpty()
                                                )
                                            }
                                        )
                                    } else Modifier
                                )
                                .then(coverSwipeModifier),
                            contentAlignment = Alignment.Center
                        ) {
                            AlbumArtView(
                                song = song,
                                embeddedCover = embeddedCover,
                                coverModel = resolvedStaticCoverPreviewModel,
                                cornerRadius = albumCoverCornerRadius,
                                showHiResLogo = showHiResLogo,
                                hiResLogoUri = hiResLogoUri,
                                modifier = Modifier.fillMaxSize()
                            )
                            PlayerCoverVisualizerSlot()
                        }
                        val hasMiniLyricBlock = effectiveMiniLyricLine != null ||
                            (lyrics.isEmpty() && !lyricsLoading)
                        // Extra room stays above the title/preview pair so the 8.dp lyric
                        // margins stay equal. The footer below this column is measured first,
                        // so the play button keeps the same nav-inset + 8.dp clearance as
                        // immersive instead of floating up or getting clipped.
                        if (hasMiniLyricBlock) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (!titleAboveCover) {
                            Spacer(modifier = Modifier.height(8.dp))
                            PlayerCoverTitleRow(
                                centerTitle = centerTitle,
                                song = song,
                                annotation = annotation,
                                palette = pagePalette,
                                fontFamily = fontFamily,
                                isFavorite = isFavorite,
                                onArtist = onArtist,
                                onToggleFavorite = onToggleFavorite,
                                onSongInfo = onSongInfo,
                                modifier = Modifier
                                    .width(nonImmersiveCoverSize)
                                    .align(Alignment.CenterHorizontally)
                            )
                        }

                        if (effectiveMiniLyricLine != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            MiniLyricsPreview(
                                lyrics = lyrics,
                                currentIndex = currentLyricIndex,
                                showTranslation = showTranslation,
                                showPronunciation = showPronunciation,
                                currentPositionMs = currentPosition,
                                isPlaying = isPlaying,
                                isPaused = isActuallyPaused,
                                fontFamily = fontFamily,
                                translationFontFamily = translationFontFamily,
                                fontWeight = fontWeight,
                                compact = compactNonImmersiveLyrics,
                                // Keep non-immersive previews on the same retained LazyColumn
                                // window as immersive mode. The bounded neighbor list changes its
                                // keys on every line and therefore loses the elastic scroll.
                                legacyWindow = true,
                                contentColor = pagePalette.onBackground,
                                wordLiftEnabled = appleMusicWordLiftEnabled,
                                onLineClick = { onShowLyrics() },
                                onLineDoubleClick = syncMusicVideoPlayPause,
                                modifier = Modifier
                                    .width(nonImmersiveCoverSize)
                                    .align(Alignment.CenterHorizontally)
                                    .height(
                                        if (compactNonImmersiveLyrics) {
                                            miniLyricsCompactHeight(
                                                effectiveMiniLyricLine,
                                                showTranslation,
                                                showPronunciation
                                            )
                                        } else {
                                            miniLyricsPreviewHeight(
                                                effectiveMiniLyricLine,
                                                showTranslation,
                                                showPronunciation,
                                                // Keep the non-immersive preview height from 1.2.7.
                                                compact = true
                                            )
                                        }
                                    )
                            )
                            // Keep the mini-lyric viewport's outer margins symmetrical. The
                            // lyric renderer owns its internal line spacing; this spacer is only
                            // the gap from the last lyric line to the action bar.
                            Spacer(modifier = Modifier.height(8.dp))
                        } else if (lyrics.isEmpty() && !lyricsLoading) {
                            Spacer(modifier = Modifier.height(8.dp))
                            MiniNoLyricsPreview(
                                contentColor = pagePalette.onBackground,
                                fontWeight = fontWeight,
                                onClick = onShowLyrics,
                                modifier = Modifier
                                    .width(nonImmersiveCoverSize)
                                    .align(Alignment.CenterHorizontally)
                                    .height(if (compactNonImmersiveLyrics) 40.dp else 150.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        } else {
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        if (!hasMiniLyricBlock) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        }
                        PlayerQuickActionRow(
                            shortcutIds = visibleNonImmersiveShortcutIds,
                            onAction = executePlayerAction,
                            onMore = onToggleMenu,
                            sleepTimerEndRealtimeMs = sleepTimerEndRealtimeMs,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        PlayerProgressBlock(
                            currentPosition = currentPosition,
                            duration = duration,
                            song = song,
                            audioInfo = audioInfo,
                            bluetoothDeviceName = bluetoothDeviceName,
                            playbackModeLabel = if (musicVideoVisible) "MV" else null,
                            palette = pagePalette,
                            allowTapSeek = playerTapSeekEnabled,
                            showTotalDuration = playerShowTotalDuration,
                            onSeek = onSeek,
                            fontFamily = fontFamily,
                            onInfoLongPress = onMusicVideoInfoLongPress
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        PlayerTransportControls(
                            isPlaying = visualIsPlaying,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            palette = pagePalette,
                            queueExpanded = queueExpanded,
                            playlist = playlist,
                            currentQueueIndexHint = currentQueueIndexHint,
                            favoriteSongKeys = favoriteSongKeys,
                            loadSongRating = loadSongRating,
                            ratingRevision = ratingRevision,
                            currentSongKey = song?.playlistIdentityKey(),
                            queueLocked = queueLocked,
                            onCyclePlaybackMode = onCyclePlaybackMode,
                            onToggleQueueLock = playerViewModel::toggleQueueLock,
                            onPrevious = onPrevious,
                            onPlayPause = syncMusicVideoPlayPause,
                            onNext = onNext,
                            onToggleQueue = onToggleQueue,
                            onDismissQueue = onDismissQueue,
                            onQueueSongClick = onQueueSongClick,
                            onRemoveQueueSong = onRemoveQueueSong,
                            onMoveQueueSong = onMoveQueueSong,
                            onRandomizeQueue = playerViewModel::randomizePlaylistOrder,
                            onAddQueueToPlaylist = onAddQueueToPlaylist,
                            onClearQueue = onClearQueue,
                            modifier = Modifier.requiredHeight(92.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PlayerBottomClearance(reserveNavigation = shouldReserveNavigationBar)
                    }
                }
            }
                }
            }
        }

        PlayerCoverActionSheet(
            showHeaderFavorite = centerTitle ||
                selectedPlayerPageStyle == SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL ||
                selectedPlayerPageStyle == SettingsManager.PLAYER_PAGE_STYLE_HALF_DISC,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            useAppleIcons = false,
            show = menuExpanded || localActionMenuPage != null,
            song = song,
            embeddedCover = embeddedCover,
            showLyricsDisplayEntry = true,
            playbackSpeed = playbackSpeed,
            playbackPitch = playbackPitch,
            visualizerEnabled = visualizerEnabled,
            visualizerAvailable = true,
            visualizerOpacity = visualizerOpacityPercent,
            lyricOffsetMs = lyricOffsetMs,
            showPronunciation = showPronunciation,
            showTranslation = showTranslation,
            lyricPageKeepScreenOn = lyricPageKeepScreenOn,
            lyricFormatAvailability = lyricFormatAvailability,
            preferTtmlLyrics = preferTtmlLyrics,
            lyricSourceMode = lyricSourceMode,
            lyricLayoutProfile = lyricLayoutProfile,
            lyricFontScale = fontScale,
            lyricSecondaryFontScale = secondaryFontScale,
            lyricPrimaryTextSizeSp = primaryTextSizeSp,
            lyricSecondaryTextSizeSp = secondaryTextSizeSp,
            lyricPerspectiveEffect = lyricPerspectiveEffect,
            lyricPerspectiveYAngle = lyricPerspectiveYAngle,
            metadataEditorId = metadataEditorId,
            lyricTimingEditorId = lyricTimingEditorId,
            showPlayerKeepScreenOnAction = showPlayerKeepScreenOnAction,
            playerKeepScreenOn = playerKeepScreenOn,
            sleepTimerEndRealtimeMs = sleepTimerEndRealtimeMs,
            stopAfterCurrentEnabled = stopAfterCurrentEnabled,
            sleepTimerCustomMinutes = sleepTimerCustomMinutes,
            sleepTimerStopAfterCurrent = sleepTimerStopAfterCurrent,
            sleepTimerSongKeys = sleepTimerSongKeys,
            queueSongs = playlist,
            currentQueueIndex = currentQueueIndexHint,
            remoteStreamMaxBitRate = remoteStreamMaxBitRate,
            onCyclePlaybackMode = onCyclePlaybackMode,
            abRepeatState = abRepeatState,
            onAbRepeat = onAbRepeat,
            onDismiss = {
                localActionMenuPage = null
                onDismissMenu()
            },
            onAlbum = onAlbum,
            onArtist = onArtist,
            onDownload = onDownload,
            onLandscape = onLandscape,
            onLyricTheater = onLyricTheater,
            onSongInfo = onSongInfo,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onShareSong = onShareSong,
            onLyricShare = onLyricShare,
            onSetRating = onSetRating,
            onSongAudio = onSongAudio,
            onAiInterpret = onAiInterpret,
            onSpectrum = onSpectrum,
            onOpenEqualizer = onOpenEqualizer,
            onDeleteSong = onDeleteSong,
            onEditMetadata = onEditMetadata,
            onLyricTiming = onLyricTiming,
            onMatchOnlineLyrics = onMatchOnlineLyrics,
            onMatchDynamicCover = onMatchDynamicCover,
            onStopAfterCurrent = onStopAfterCurrent,
            onTimer = onTimer,
            onCustomTimerMinutes = onCustomTimerMinutes,
            onCancelTimer = onCancelTimer,
            onToggleSleepSong = { key -> playerViewModel.toggleSleepTimerStopAfterSong(key) },
            onSpeed = onSpeed,
            onPitch = onPitch,
            onLyricOffset = onLyricOffset,
            onTogglePronunciation = onTogglePronunciation,
            onToggleTranslation = onToggleTranslation,
            onToggleLyricKeepScreenOn = onToggleLyricKeepScreenOn,
            onToggleLyricPerspectiveEffect = onToggleLyricPerspectiveEffect,
            onLyricPerspectiveYAngle = onLyricPerspectiveYAngle,
            onLyricSourceMode = onLyricSourceMode,
            onLyricFormatPreference = onLyricFormatPreference,
            onLyricFontScale = onLyricFontScale,
            onLyricSecondaryFontScale = onLyricSecondaryFontScale,
            onLyricPrimaryTextSize = onLyricPrimaryTextSize,
            onLyricSecondaryTextSize = onLyricSecondaryTextSize,
            onVisualizerEnabled = onVisualizerEnabled,
            onVisualizerOpacityChange = onVisualizerOpacityChange,
            onPlayerKeepScreenOnChange = onPlayerKeepScreenOnChange,
            onCycleRemoteStreamQuality = playerViewModel::cycleRemoteStreamQuality,
            onPreviewCover = {
                (resolvedStaticCoverPreviewModel ?: resolveCoverPreviewModel(song, embeddedCover))?.let { model ->
                    previewCover = PlayerCoverPreview(
                        model = model,
                        title = song?.coverPreviewDisplayTitle().orEmpty(),
                        saveName = song?.coverPreviewSaveName().orEmpty()
                    )
                }
            },
            initialPage = localActionMenuPage ?: actionMenuInitialPage
        )
        previewCover?.let { cover ->
            CoverPreviewDialog(
                model = cover.model,
                title = cover.title,
                saveName = cover.saveName,
                onDismiss = { previewCover = null }
            )
        }
        SpotifyCanvasChromeOverlay()
    })
    }
}

//region Cover preview helpers

private data class PlayerCoverPreview(
    val model: Any,
    val title: String,
    val saveName: String
)

private fun Song.coverPreviewDisplayTitle(): String =
    listOf(title.ifBlank { fileName }, artist.takeIf(String::isNotBlank))
        .filterNotNull()
        .joinToString(" - ")

private fun Song.coverPreviewSaveName(): String =
    listOf(artist.takeIf(String::isNotBlank), title.ifBlank { fileName })
        .filterNotNull()
        .joinToString(" - ")

@Composable
internal fun PlayerCoverTitleRow(
    centerTitle: Boolean = false,
    song: Song?,
    annotation: String,
    palette: PlayerPalette,
    fontFamily: FontFamily?,
    isFavorite: Boolean,
    onArtist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMenu: (() -> Unit)? = null,
    onSongInfo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // Trailing actions may all be absent (favorite hidden, no menu slot): the text then
    // reaches the row's right edge so it stays aligned with the cover edge (#759).
    val gestures = LocalPlayerQuickGestures.current
    val hasTrailingActions = onToggleMenu != null || (!centerTitle && gestures.showFavorite)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (centerTitle && hasTrailingActions) Spacer(Modifier.width(if (onToggleMenu != null) 60.dp else 18.dp))
        PlayerSongMetaText(
            textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start,
            song = song,
            annotation = annotation,
            titleFontSize = 23.sp,
            artistFontSize = 14.sp,
            artistAlpha = 0.62f,
            showArtistWithAnnotation = true,
            contentColor = palette.onBackground,
            fontFamily = fontFamily,
            onArtistClick = onArtist,
            onTitleLongClick = onSongInfo,
            modifier = Modifier.weight(1f)
        )
        if (hasTrailingActions) Spacer(modifier = Modifier.width(18.dp))
        if (!centerTitle) PlayerHeaderAction(
            kind = PlayerHeaderActionKind.Favorite,
            selected = isFavorite,
            onClick = onToggleFavorite
        )
        onToggleMenu?.let { onClick ->
            PlayerHeaderAction(
                kind = PlayerHeaderActionKind.More,
                onClick = onClick
            )
        }
    }
}

@Composable
private fun rememberCoverSwipeModifier(
    swipeEnabled: Boolean,
    onSwipePrevious: () -> Unit,
    onSwipeNext: () -> Unit,
    hintColor: Color,
    previousSongTitle: String? = null,
    nextSongTitle: String? = null,
    dismissEnabled: Boolean = true
): Modifier {
    val dismissHandle = LocalPlayerCoverDismiss.current.takeIf { dismissEnabled }
    return Modifier.playerCoverGestures(
        swipeEnabled = swipeEnabled,
        onSwipePrevious = onSwipePrevious,
        onSwipeNext = onSwipeNext,
        dismissHandle = dismissHandle,
        hintColor = hintColor,
        previousSongTitle = previousSongTitle,
        nextSongTitle = nextSongTitle
    )
}

//endregion

//region Spotify Canvas chrome

internal class SpotifyCanvasChrome(
    val active: Boolean,
    val autoHide: Boolean,
    val hidden: Boolean,
    val showToggle: Boolean,
    val reveal: () -> Unit,
    val toggleAutoHide: () -> Unit
)

internal val LocalSpotifyCanvasChrome = staticCompositionLocalOf<SpotifyCanvasChrome?> { null }

@Composable
internal fun rememberSpotifyCanvasChrome(active: Boolean, paused: Boolean): SpotifyCanvasChrome {
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings = remember(context) { SettingsManager.getInstance(context) }
    val autoHide by settings.spotifyCanvasAutoHideControls.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(true) }
    var generation by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        visible = true
        generation++
    }
    LaunchedEffect(active, autoHide, visible, generation, paused) {
        if (!active || !autoHide || !visible || paused) return@LaunchedEffect
        delay(3_000)
        visible = false
    }
    val hidden = active && autoHide && !visible && !paused
    return SpotifyCanvasChrome(
        active = active,
        autoHide = autoHide,
        hidden = hidden,
        showToggle = active && !hidden && !paused,
        reveal = {
            visible = true
            generation++
        },
        toggleAutoHide = {
            scope.launch { settings.setSpotifyCanvasAutoHideControls(!autoHide) }
        }
    )
}

internal fun Modifier.spotifyCanvasChromeFade(): Modifier = composed {
    if (LocalSpotifyCanvasChrome.current?.hidden == true) graphicsLayer { alpha = 0f } else this
}

@Composable
internal fun SpotifyCanvasChromeOverlay() {
    val chrome = LocalSpotifyCanvasChrome.current ?: return
    if (chrome.hidden) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { chrome.reveal() }
                }
        )
    } else if (chrome.showToggle) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.player_canvas_auto_hide),
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 8.dp, end = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = if (chrome.autoHide) 0.72f else 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = chrome.toggleAutoHide
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * Forwards to the most recently successful [AsyncImagePainter] frame. Track switches build a
 * fresh request painter that starts empty; drawing this wrapper instead keeps the previous
 * track's artwork visible until the replacement decodes.
 */
@Stable
private class RetainedArtworkPainter : Painter() {
    var inner by mutableStateOf<Painter?>(null)

    override val intrinsicSize: androidx.compose.ui.geometry.Size
        get() = inner?.intrinsicSize ?: androidx.compose.ui.geometry.Size.Unspecified

    override fun DrawScope.onDraw() {
        inner?.let { painter -> with(painter) { draw(size) } }
    }
}
