@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.navigation.LocalAppNavigator
import com.ella.music.ui.navigation.Screen
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDate

private object HomeScrollMemory {
    var offset: Int = 0
}

@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onNavigateToLibrary: () -> Unit,
    onNavigateToArtist: () -> Unit,
    onNavigateToAlbum: () -> Unit,
    onNavigateToFolder: () -> Unit,
    onNavigateToFolderPlaylists: () -> Unit,
    onNavigateToPlaylists: () -> Unit,
    onNavigateToMusicFreeOnline: () -> Unit,
    onNavigateToLxOnline: () -> Unit,
    onNavigateToWebDav: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToRecentPlayback: () -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onNavigateToPosterWall: () -> Unit = {},
    onNavigateToAiChat: () -> Unit = {},
    onNavigateToMetadataCategory: (String) -> Unit,
    onNavigateToPlayer: () -> Unit,
    onNavigateToSettings: () -> Unit = {}
) {
    val songs by mainViewModel.songs.collectAsState()
    val albums by mainViewModel.albums.collectAsState()
    val playbackHistory by mainViewModel.recentPlaybackHistory.collectAsState()
    val playbackStats by mainViewModel.playbackStats.collectAsState()
    val downloadedRevision by mainViewModel.downloadedRevision.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val currentPosition by playerViewModel.currentPosition.collectAsState()
    val duration by playerViewModel.duration.collectAsState()
    val lyrics by playerViewModel.lyrics.collectAsState()
    val currentLyricIndex by playerViewModel.currentLyricIndex.collectAsState()
    val favoriteSongKeys by playerViewModel.favoriteSongKeys.collectAsState()

    val downloadedCount by produceState(initialValue = 0, songs, downloadedRevision) {
        value = withContext(Dispatchers.IO) {
            RemoteAudioCache.downloadedSongsFrom(songs).size
        }
    }
    com.ella.music.ui.components.RememberPlaybackSourceScreen(CategoryResumeKeys.DASHBOARD)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navigator = LocalAppNavigator.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val initialSettings = remember(settingsManager) {
        runBlocking(Dispatchers.IO) {
            HomeInitialSettings(
                openPlayerOnPlay = settingsManager.openPlayerOnPlay.first(),
                homeTopBarActionOrder = settingsManager.homeTopBarActionOrder.first(),
                homeHiddenTopBarActions = settingsManager.homeHiddenTopBarActions.first(),
            )
        }
    }
    val openPlayerOnPlay by settingsManager.openPlayerOnPlay.collectAsState(initial = initialSettings.openPlayerOnPlay)
    val homeTopBarActionOrder by settingsManager.homeTopBarActionOrder.collectAsState(
        initial = initialSettings.homeTopBarActionOrder
    )
    val homeHiddenTopBarActions by settingsManager.homeHiddenTopBarActions.collectAsState(
        initial = initialSettings.homeHiddenTopBarActions
    )

    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val editorialBackground = if (isDark) Color(0xFF0E0F13) else Color(0xFFFAF9F6)
    val isOffline = rememberIsDeviceOffline()
    var startingDailyShuffle by remember { mutableStateOf(false) }
    var trackTab by rememberSaveable { mutableStateOf(HomeTrackTab.Recent) }

    val recentlyAddedSongs = remember(songs) {
        songs
            .sortedWith(compareByDescending<Song> { it.dateAdded }.thenByDescending { it.dateModified })
            .take(4)
    }
    val recentAlbums = remember(albums, songs) {
        buildRecentlyAddedAlbums(albums = albums, songs = songs, limit = 10)
    }
    val recentPlayedItems = remember(songs, playbackHistory) {
        buildRecentlyPlayedItems(songs = songs, history = playbackHistory, limit = 4)
    }
    val mostPlayedItems = remember(songs, playbackStats, favoriteSongKeys) {
        buildMostPlayedItems(
            songs = songs,
            stats = playbackStats,
            favoriteKeys = favoriteSongKeys,
            limit = 4
        )
    }

    val heroSong = currentSong ?: recentPlayedItems.firstOrNull()?.song ?: recentlyAddedSongs.firstOrNull()
    val isCurrentSongLoaded = currentSong != null

    val homeBackdrop = rememberLayerBackdrop()
    val dashboardScrollState = rememberScrollState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = editorialBackground,
        topBar = {
            EllaSmallTopAppBar(
                backdrop = homeBackdrop,
                title = stringResource(R.string.home_title),
                color = editorialBackground,
                enableProgressiveBlur = true,
                titleStartPadding = 20.dp,
                titleEndPadding = 128.dp,
                onDoubleTapTitle = { scope.launch { dashboardScrollState.animateScrollTo(0) } },
                actions = {
                    val hiddenActions = remember(homeHiddenTopBarActions) {
                        homeHiddenTopBarActions.csvIdSet()
                    }
                    val actionOrder = remember(homeTopBarActionOrder) {
                        homeTopBarActionOrder.csvIds(SettingsManager.DEFAULT_HOME_TOP_BAR_ACTION_ORDER)
                    }
                    actionOrder.filterNot(hiddenActions::contains).forEach { actionId ->
                        when (actionId) {
                            "shuffle" -> IconButton(
                                enabled = songs.isNotEmpty() && !startingDailyShuffle,
                                onClick = {
                                    startingDailyShuffle = true
                                    scope.launch {
                                        try {
                                            val queue = withContext(Dispatchers.Default) {
                                                dailyShufflePlaylist(songs, LocalDate.now().toEpochDay())
                                            }
                                            if (queue.isNotEmpty()) {
                                                playerViewModel.setPlaylist(
                                                    queue,
                                                    startIndex = 0,
                                                    resumeCategoryKey = CategoryResumeKeys.DASHBOARD
                                                )
                                                if (openPlayerOnPlay) onNavigateToPlayer()
                                            }
                                        } finally {
                                            startingDailyShuffle = false
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = HomeDailyShuffleIcon,
                                    contentDescription = stringResource(R.string.home_play_daily_shuffle),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            "analytics" -> IconButton(onClick = onNavigateToAnalytics) {
                                Icon(
                                    imageVector = com.ella.music.ui.components.AnalyticsTrendIcon,
                                    contentDescription = stringResource(R.string.analytics_title),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }

                            "settings" -> IconButton(onClick = onNavigateToSettings) {
                                Icon(
                                    imageVector = EllaIcons.SettingsOutline,
                                    contentDescription = stringResource(R.string.tab_settings),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        val restoreTarget = remember { HomeScrollMemory.offset }
        LaunchedEffect(Unit) {
            val target = restoreTarget
            if (target > 0) {
                val deadline = android.os.SystemClock.elapsedRealtime() + 4_000
                var lastWrite = -1
                while (dashboardScrollState.value < target) {
                    if (dashboardScrollState.isScrollInProgress) break
                    val movedExternally = lastWrite >= 0 &&
                        dashboardScrollState.value != 0 &&
                        dashboardScrollState.value != lastWrite
                    if (movedExternally) break
                    val remaining = deadline - android.os.SystemClock.elapsedRealtime()
                    if (remaining <= 0) break
                    dashboardScrollState.scrollTo(target)
                    lastWrite = dashboardScrollState.value
                    val reached = withTimeoutOrNull(remaining) {
                        snapshotFlow { dashboardScrollState.maxValue }.first { it >= target }
                    } != null
                    if (!reached) break
                }
            }
        }
        LaunchedEffect(dashboardScrollState) {
            snapshotFlow { dashboardScrollState.value }.collect { HomeScrollMemory.offset = it }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .ellaLayerBackdrop(homeBackdrop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(dashboardScrollState)
                    .padding(top = paddingValues.calculateTopPadding() + 4.dp)
            ) {
                if (isOffline) {
                    OfflineDownloadsBanner(
                        downloadedCount = downloadedCount,
                        isDark = isDark,
                        onClick = onNavigateToDownloads,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    )
                }

                if (heroSong != null) {
                    HomeNowPlayingWaveformHero(
                        song = heroSong,
                        isCurrentSongLoaded = isCurrentSongLoaded,
                        isPlaying = isPlaying,
                        currentPositionMs = currentPosition,
                        durationMs = duration,
                        lyrics = lyrics,
                        currentLyricIndex = currentLyricIndex,
                        downloadedRevision = downloadedRevision,
                        mainViewModel = mainViewModel,
                        playerViewModel = playerViewModel,
                        onCardClick = {
                            if (!isCurrentSongLoaded) {
                                playerViewModel.playSongUncategorized(heroSong)
                            }
                            onNavigateToPlayer()
                        },
                        onPlayPauseClick = {
                            if (isCurrentSongLoaded) {
                                playerViewModel.togglePlayPause()
                            } else {
                                playerViewModel.playSongUncategorized(heroSong)
                            }
                        },
                        onSeekProgress = { ratio ->
                            if (isCurrentSongLoaded) {
                                playerViewModel.seekToProgress(ratio, heroSong.duration)
                            } else {
                                playerViewModel.playSongUncategorized(heroSong)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                if (recentAlbums.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    HomeRecentAlbumsShelf(
                        albums = recentAlbums,
                        totalAlbumCount = albums.size,
                        mainViewModel = mainViewModel,
                        isDark = isDark,
                        onAlbumClick = { albumId ->
                            navigator(Screen.AlbumDetail.createRoute(albumId))
                        },
                        onSeeAllClick = onNavigateToAlbum
                    )
                }

                Spacer(Modifier.height(20.dp))

                HomeSongsTabbedSection(
                    mode = trackTab,
                    onModeChange = { trackTab = it },
                    recentItems = recentPlayedItems,
                    fallbackRecentSongs = recentlyAddedSongs,
                    frequentItems = mostPlayedItems,
                    currentSongId = currentSong?.id,
                    downloadedRevision = downloadedRevision,
                    mainViewModel = mainViewModel,
                    isDark = isDark,
                    onSongClick = { song ->
                        playerViewModel.playSongUncategorized(song)
                        if (openPlayerOnPlay) onNavigateToPlayer()
                    },
                    onSeeAllClick = {
                        if (trackTab == HomeTrackTab.Recent) onNavigateToRecentPlayback()
                        else onNavigateToAnalytics()
                    }
                )

                Spacer(Modifier.height(160.dp))
            }
        }
    }
}

private data class HomeInitialSettings(
    val openPlayerOnPlay: Boolean,
    val homeTopBarActionOrder: String,
    val homeHiddenTopBarActions: String,
)
