@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.home

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.MusicScope
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.SongMoreActionHost
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.components.rememberSongDeleteRequester
import com.ella.music.ui.components.toast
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
    onNavigateToSettings: () -> Unit = {},
    onControlsVisibilityChanged: (Boolean) -> Unit = {},
    playerOverlayVisible: Boolean = false
) {
    val songs by mainViewModel.songs.collectAsState()
    val albums by mainViewModel.albums.collectAsState()
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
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

    val allPlayableSongs = remember(catalog) { catalog.tracks(MusicScope.All) }
    val offlineCount = remember(catalog) { catalog.tracks(MusicScope.Offline).size }
    val downloadedCount = remember(catalog) { catalog.tracks(MusicScope.Downloads).size }
    val phoneCount = remember(catalog) { catalog.tracks(MusicScope.Phone).size }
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
    var actionSong by remember { mutableStateOf<Song?>(null) }
    var actionSongFromRecent by remember { mutableStateOf(false) }
    val requestDeleteSongs = rememberSongDeleteRequester(mainViewModel)

    val recentlyAddedSongs = remember(songs, allPlayableSongs) {
        songs.ifEmpty { allPlayableSongs }
            .sortedWith(compareByDescending<Song> { it.dateAdded }.thenByDescending { it.dateModified })
            .take(HOME_TRACK_LIMIT)
    }
    // Tradeoff A: Navidrome albums when a server library is present; structured local albums in pure local mode.
    val homeAlbumShelf = remember(catalog, albums, songs) {
        buildHomeAlbumShelfData(
            catalog = catalog,
            libraryAlbums = albums,
            librarySongs = songs,
            limit = 10
        )
    }
    val recentAlbums = homeAlbumShelf.items
    // Plan C: Recent/Most Played and Hero resolve against all playable sources (including device songs).
    val recentPlayedItems = remember(allPlayableSongs, playbackHistory) {
        buildRecentlyPlayedItems(songs = allPlayableSongs, history = playbackHistory)
    }
    val mostPlayedItems = remember(allPlayableSongs, playbackStats, favoriteSongKeys) {
        buildMostPlayedItems(
            songs = allPlayableSongs,
            stats = playbackStats,
            favoriteKeys = favoriteSongKeys
        )
    }

    val heroSong = currentSong ?: recentPlayedItems.firstOrNull()?.song ?: recentlyAddedSongs.firstOrNull()
    val isCurrentSongLoaded = currentSong != null

    val homeBackdrop = rememberLayerBackdrop()
    val dashboardScrollState = rememberScrollState()
    val collapseDistance = with(LocalDensity.current) { 84.dp.toPx() }
    var topBarBottom by remember { mutableFloatStateOf(0f) }
    var controlsVisible by remember { mutableStateOf(true) }
    val pageActive = com.ella.music.LocalMainPageActive.current && !playerOverlayVisible
    val recentQueue = remember(recentPlayedItems, recentlyAddedSongs) {
        recentPlayedItems.map { it.song }.ifEmpty { recentlyAddedSongs }
    }

    fun startHomeQueue(song: Song, mode: HomeTrackTab = HomeTrackTab.Recent) {
        val queue = if (mode == HomeTrackTab.Recent) recentQueue else mostPlayedItems.map { it.song }
        val index = queue.indexOf(song)
        if (index >= 0) playerViewModel.setPlaylist(queue, index, CategoryResumeKeys.DASHBOARD)
        else playerViewModel.playSongUncategorized(song)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = editorialBackground,
        topBar = {
            EllaSmallTopAppBar(
                modifier = Modifier.onGloballyPositioned {
                    topBarBottom = it.positionInRoot().y + it.size.height
                },
                collapseFraction = (dashboardScrollState.value / collapseDistance).coerceIn(0f, 1f),
                backdrop = homeBackdrop,
                title = stringResource(R.string.home_title),
                color = editorialBackground,
                // Keep the title readable when a dark cover moves under the light header.
                enableProgressiveBlur = false,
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
                                enabled = allPlayableSongs.isNotEmpty() && !startingDailyShuffle,
                                onClick = {
                                    startingDailyShuffle = true
                                    scope.launch {
                                        try {
                                            val queue = withContext(Dispatchers.Default) {
                                                dailyShufflePlaylist(allPlayableSongs, LocalDate.now().toEpochDay())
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

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .ellaLayerBackdrop(homeBackdrop)
        ) {
            val headerHeight = paddingValues.calculateTopPadding()
            // On tall screens the transport must be able to scroll past the pinned header.
            val feedMinHeight = if (heroSong != null && recentAlbums.isNotEmpty()) {
                (maxHeight - headerHeight + 6.dp).coerceAtLeast(0.dp)
            } else 0.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(dashboardScrollState)
                    .padding(top = headerHeight + 4.dp)
            ) {
                if (isOffline) {
                    OfflineDownloadsBanner(
                        offlineCount = offlineCount,
                        downloadedCount = downloadedCount,
                        phoneCount = phoneCount,
                        isDark = isDark,
                        onClick = onNavigateToDownloads,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    )
                }

                if (heroSong != null) {
                    HomeNowPlayingWaveformHero(
                        song = heroSong,
                        isCurrentSongLoaded = isCurrentSongLoaded,
                        isFavorite = heroSong.playlistIdentityKey() in favoriteSongKeys,
                        animate = pageActive && controlsVisible,
                        controlsModifier = Modifier.onGloballyPositioned {
                            val visible = it.positionInRoot().y + it.size.height / 2f > topBarBottom
                            controlsVisible = visible
                            onControlsVisibilityChanged(visible)
                        },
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
                                startHomeQueue(heroSong)
                            }
                            onNavigateToPlayer()
                        },
                        onPlayPauseClick = {
                            if (isCurrentSongLoaded) {
                                playerViewModel.togglePlayPause()
                            } else {
                                startHomeQueue(heroSong)
                            }
                        },
                        onSeekProgress = { playerViewModel.seekToProgress(it, heroSong.duration) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Column(Modifier.heightIn(min = feedMinHeight).padding(bottom = 160.dp)) {
                    if (recentAlbums.isNotEmpty()) {
                        Spacer(Modifier.height(22.dp))
                        HomeRecentAlbumsShelf(
                            albums = recentAlbums,
                            totalAlbumCount = homeAlbumShelf.totalAlbumCount,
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
                        catalog = catalog,
                        currentSongId = currentSong?.id,
                        downloadedRevision = downloadedRevision,
                        mainViewModel = mainViewModel,
                        isDark = isDark,
                        onSongClick = { song ->
                            startHomeQueue(song, trackTab)
                            if (openPlayerOnPlay) onNavigateToPlayer()
                        },
                        onSongMore = { song, fromRecent ->
                            actionSong = song
                            actionSongFromRecent = fromRecent
                        },
                        onSeeAllClick = {
                            if (trackTab == HomeTrackTab.Recent) {
                                navigator(Screen.RecentPlayback.createRoute("recent"))
                            } else {
                                navigator(Screen.RecentPlayback.createRoute("frequent"))
                            }
                        }
                    )
                }
            }

            SongMoreActionHost(
                actionSong = actionSong,
                mainViewModel = mainViewModel,
                playerViewModel = playerViewModel,
                onDismissAction = {
                    actionSong = null
                    actionSongFromRecent = false
                },
                onNavigateToAlbum = { albumId -> navigator(Screen.AlbumDetail.createRoute(albumId)) },
                onNavigateToArtist = { artistName -> navigator(Screen.ArtistDetail.createRoute(artistName)) },
                onDeleteSong = { song -> requestDeleteSongs(listOf(song)) },
                onDeleteSingleRecentPlayback = if (actionSongFromRecent && actionSong != null) {
                    {
                        val target = actionSong
                        actionSong = null
                        actionSongFromRecent = false
                        if (target != null) {
                            scope.launch {
                                val matching = playbackHistory.filter { entry ->
                                    entry.songId == target.id || (
                                        entry.title.equals(target.title, ignoreCase = true) &&
                                            entry.artist.equals(target.artist, ignoreCase = true) &&
                                            entry.album.equals(target.album, ignoreCase = true)
                                        )
                                }
                                if (matching.isNotEmpty()) {
                                    mainViewModel.removeRecentPlaybackHistoryEntries(matching)
                                    context.toast(R.string.activity_removed_from_history)
                                }
                            }
                        }
                    }
                } else null
            )
        }
    }
}

private data class HomeInitialSettings(
    val openPlayerOnPlay: Boolean,
    val homeTopBarActionOrder: String,
    val homeHiddenTopBarActions: String,
)
