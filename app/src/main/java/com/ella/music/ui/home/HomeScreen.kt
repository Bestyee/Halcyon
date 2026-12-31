@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.ui.LibrarySortUiState
import com.ella.music.ui.components.DirectionalSortField
import com.ella.music.ui.components.EllaCenteredLoadingIndicator
import com.ella.music.ui.components.FastIndexBar
import com.ella.music.ui.components.LazyListScrollIndicator
import com.ella.music.ui.components.RememberPlaybackSourceScreen
import com.ella.music.ui.components.ScrollIndicatorListEndPadding
import com.ella.music.ui.components.SideIndexListEndPadding
import com.ella.music.ui.components.SongMoreActionHost
import com.ella.music.ui.components.SortDropdownMenu
import com.ella.music.ui.components.directionalSortDropdownItems
import com.ella.music.ui.components.randomSortDropdownItem
import com.ella.music.ui.components.rememberSongDeleteRequester
import com.ella.music.ui.components.shouldHonorLocateCurrentSongRequest
import com.ella.music.ui.components.sortLabel
import com.ella.music.ui.listmodel.SortDirection
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun LibrarySongs(
    catalog: MusicCatalog,
    source: MusicScope,
    tabs: @Composable () -> Unit,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    mainPageState: com.ella.music.MainPageState? = null,
    onNavigateToPlayer: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToAiChat: () -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    val songs = catalog.tracks(source)
    val currentSong by playerViewModel.currentSong.collectAsState()
    val locateCurrentSongRequest by playerViewModel.locateCurrentSongRequest.collectAsState()
    RememberPlaybackSourceScreen(CategoryResumeKeys.HOME)
    val libraryCacheLoaded by mainViewModel.libraryCacheLoaded.collectAsState()
    val isScanning by mainViewModel.isScanning.collectAsState()
    val scanProgress by mainViewModel.scanProgress.collectAsState()
    var libraryRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()
    LaunchedEffect(libraryRefreshing, isScanning) {
        if (!libraryRefreshing) return@LaunchedEffect
        val started = withTimeoutOrNull(1_500) {
            snapshotFlow { isScanning }.first { it }
        }
        if (started == true) {
            snapshotFlow { isScanning }.first { !it }
        }
        libraryRefreshing = false
    }

    val context = LocalContext.current
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val openPlayerOnPlay by settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val sortIndex by settingsManager.librarySongSortIndex.collectAsState(initial = LibrarySortUiState.librarySongSortIndex)
    val sortMode = HomeSortMode.entries.getOrElse(sortIndex) { HomeSortMode.Title }
    LaunchedEffect(sortIndex) {
        LibrarySortUiState.librarySongSortIndex = sortIndex
    }

    var actionSong by remember { mutableStateOf<Song?>(null) }
    var scrollToTopRequest by remember { mutableIntStateOf(0) }
    var libraryTopBarHeightPx by remember { mutableIntStateOf(0) }
    val libraryTopBarHeight = with(LocalDensity.current) { libraryTopBarHeightPx.toDp() }
    val scope = rememberCoroutineScope()
    val requestDeleteSongs = rememberSongDeleteRequester(mainViewModel)

    fun applyHomeSortMode(mode: HomeSortMode) {
        LibrarySortUiState.librarySongSortIndex = mode.ordinal
        scope.launch { settingsManager.setLibrarySongSortIndex(mode.ordinal) }
        scrollToTopRequest++
    }

    val sortedResult by produceState<HomeSortedSongs?>(
        initialValue = null,
        songs,
        sortMode,
        LibrarySortUiState.randomSortVersion
    ) {
        value = withContext(Dispatchers.Default) { songs.cachedSortedForHomeMode(sortMode) }
    }
    val sortedSongs = sortedResult?.songs.orEmpty()
    val sortKeysBySongId = sortedResult?.sortKeysBySongId.orEmpty()

    fun shuffleLibraryAndStart() {
        val queueSongs = LibrarySortUiState.songsInRandomPlayOrder(songs)
        if (queueSongs.isNotEmpty()) {
            playerViewModel.setShuffledPlaylist(
                queueSongs,
                0,
                resumeCategoryKey = CategoryResumeKeys.HOME,
                preserveOrder = true
            )
            if (openPlayerOnPlay) onNavigateToPlayer()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(browsePaper)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = isScanning && scanProgress > 0,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Text(
                    text = stringResource(R.string.library_scanning_count, scanProgress),
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = libraryTopBarHeight + 8.dp,
                        bottom = 8.dp
                    )
                )
            }

            if (songs.isEmpty() && !libraryCacheLoaded && !isScanning) {
                EllaCenteredLoadingIndicator()
            } else if (songs.isEmpty() && !isScanning) {
                PullToRefresh(
                    isRefreshing = libraryRefreshing,
                    onRefresh = {
                        libraryRefreshing = true
                        mainViewModel.librarySources.refresh()
                        mainViewModel.scanMusic()
                    },
                    pullToRefreshState = pullToRefreshState,
                    contentPadding = PaddingValues(top = libraryTopBarHeight),
                    color = MiuixTheme.colorScheme.onSurface,
                    refreshTexts = listOf(
                        stringResource(R.string.library_pull_to_refresh),
                        stringResource(R.string.library_release_to_refresh),
                        stringResource(R.string.library_refreshing),
                        stringResource(R.string.library_refresh_complete)
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(
                                        if (source == MusicScope.All) R.string.library_empty_hint else R.string.browse_empty
                                    ),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                )
                            }
                        }
                    }
                }
            } else if (sortedResult == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.library_organizing),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            } else {
                val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
                var fastScrollJob by remember { mutableStateOf<Job?>(null) }
                var handledLocateRequest by remember { mutableStateOf(locateCurrentSongRequest) }
                val currentSongKey = remember(currentSong, sortedSongs) {
                    val playing = currentSong
                    val row = if (playing?.onlineId.isNullOrBlank()) null else sortedSongs.firstOrNull {
                        it.onlineId == playing.onlineId && it.onlineSource == playing.onlineSource
                    }
                    (row ?: playing)?.playlistIdentityKey()
                }
                val currentSongIndex = remember(sortedSongs, currentSongKey) {
                    currentSongKey ?: return@remember -1
                    sortedSongs.indexOfFirst { it.playlistIdentityKey() == currentSongKey }
                }
                val showLocateCurrentSongButton by remember(currentSongIndex) {
                    derivedStateOf {
                        if (currentSongIndex < 0) return@derivedStateOf false
                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                        val firstVisible = visibleItems.firstOrNull()?.index ?: return@derivedStateOf false
                        val lastVisible = visibleItems.lastOrNull()?.index ?: firstVisible
                        currentSongIndex !in (firstVisible - 2)..(lastVisible + 2)
                    }
                }

                LaunchedEffect(locateCurrentSongRequest, currentSongIndex) {
                    if (!shouldHonorLocateCurrentSongRequest(locateCurrentSongRequest, handledLocateRequest, currentSongIndex)) {
                        return@LaunchedEffect
                    }
                    handledLocateRequest = locateCurrentSongRequest
                    listState.animateScrollToItem(currentSongIndex)
                }
                LaunchedEffect(scrollToTopRequest) {
                    if (scrollToTopRequest > 0) listState.animateScrollToItem(0)
                }

                val showFastIndexBar = sortMode.sortField() in setOf(HomeSortField.Title, HomeSortField.FileName) && sortedSongs.size > 30
                val fastIndexData = remember(showFastIndexBar, sortedSongs, sortKeysBySongId, sortMode) {
                    if (!showFastIndexBar) {
                        FastIndexData.Empty
                    } else {
                        val targets = LinkedHashMap<String, Int>()
                        sortedSongs.forEachIndexed { index, song ->
                            val indexKey = if (sortMode.sortField() == HomeSortField.FileName) {
                                song.fileName.ifBlank { song.path.substringAfterLast('/') }
                            } else {
                                sortKeysBySongId[song.id]
                            }
                            targets.putIfAbsent(song.indexLetter(indexKey), index)
                        }
                        FastIndexData(letters = targets.keys.toList(), targets = targets)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val showScrollIndicator = sortedSongs.size > 30 && !showFastIndexBar
                    val listEndInset = when {
                        showFastIndexBar -> SideIndexListEndPadding
                        showScrollIndicator -> ScrollIndicatorListEndPadding
                        else -> 0.dp
                    }
                    PullToRefresh(
                        isRefreshing = libraryRefreshing,
                        onRefresh = {
                            libraryRefreshing = true
                            mainViewModel.librarySources.refresh()
                            mainViewModel.scanMusic()
                        },
                        pullToRefreshState = pullToRefreshState,
                        contentPadding = PaddingValues(top = libraryTopBarHeight),
                        color = MiuixTheme.colorScheme.onSurface,
                        refreshTexts = listOf(
                            stringResource(R.string.library_pull_to_refresh),
                            stringResource(R.string.library_release_to_refresh),
                            stringResource(R.string.library_refreshing),
                            stringResource(R.string.library_refresh_complete)
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            overscrollEffect = null,
                            contentPadding = PaddingValues(
                                top = libraryTopBarHeight,
                                end = listEndInset,
                                bottom = 160.dp
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = sortedSongs,
                                key = { _, song -> song.playlistIdentityKey() }
                            ) { index, song ->
                                BrowseTrack(
                                    song = song,
                                    vm = mainViewModel,
                                    catalog = catalog,
                                    current = song.playlistIdentityKey() == currentSongKey,
                                    title = sortMode.songDisplaySpec().displayTitleFor(song),
                                    onPlay = {
                                        if (sortMode == HomeSortMode.Random) {
                                            playerViewModel.setShuffledPlaylist(
                                                sortedSongs,
                                                index,
                                                resumeCategoryKey = CategoryResumeKeys.HOME,
                                                preserveOrder = true
                                            )
                                        } else {
                                            playerViewModel.setPlaylist(
                                                sortedSongs,
                                                index,
                                                resumeCategoryKey = CategoryResumeKeys.HOME
                                            )
                                        }
                                        if (openPlayerOnPlay) onNavigateToPlayer()
                                    },
                                    onLong = { actionSong = song },
                                    onMore = { actionSong = song }
                                )
                            }
                        }
                    }

                    if (showFastIndexBar) {
                        FastIndexBar(
                            letters = fastIndexData.letters,
                            reverse = sortMode == HomeSortMode.TitleDesc || sortMode == HomeSortMode.FileNameDesc,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = libraryTopBarHeight),
                            onLetterClick = { letter ->
                                val index = fastIndexData.targets[letter]
                                if (index != null) {
                                    fastScrollJob?.cancel()
                                    fastScrollJob = scope.launch { listState.scrollToItem(index) }
                                }
                            }
                        )
                    } else if (showScrollIndicator) {
                        LazyListScrollIndicator(
                            state = listState,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = libraryTopBarHeight)
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showLocateCurrentSongButton,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 22.dp, bottom = 176.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { playerViewModel.requestLocateCurrentSong() },
                            minWidth = 46.dp,
                            minHeight = 46.dp,
                            containerColor = MiuixTheme.colorScheme.primary
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_my_location),
                                contentDescription = stringResource(R.string.player_locate_current_song),
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { libraryTopBarHeightPx = it.height }
        ) {
            val summary = stringResource(R.string.browse_count, sortedSongs.size) + " · " +
                sortLabel(sortMode.sortField().labelRes, sortMode.isDescending())
            LibraryHeader(summary, tabs) {
                RoundAction(Icons.Default.Shuffle, R.string.browse_shuffle, size = LibraryHeaderActionSize, action = ::shuffleLibraryAndStart)
                SortDropdownMenu(
                    items = directionalSortDropdownItems(
                        fields = HomeSortField.entries.filter { it != HomeSortField.Random }.map { field ->
                            DirectionalSortField(
                                field = field,
                                text = stringResource(field.labelRes),
                                defaultDirection = when (field) {
                                    HomeSortField.DateAdded,
                                    HomeSortField.DateModified,
                                    HomeSortField.Duration,
                                    HomeSortField.FileSize -> SortDirection.Descending
                                    else -> SortDirection.Ascending
                                }
                            )
                        },
                        selectedField = sortMode.sortField(),
                        selectedDirection = if (sortMode.isDescending()) SortDirection.Descending else SortDirection.Ascending,
                        ascendingSummary = stringResource(R.string.common_sort_ascending),
                        descendingSummary = stringResource(R.string.common_sort_descending)
                    ) { field, direction ->
                        applyHomeSortMode(field.toMode(direction == SortDirection.Descending))
                    } + listOf(
                        randomSortDropdownItem(
                            selected = sortMode == HomeSortMode.Random,
                            onSelect = { applyHomeSortMode(HomeSortMode.Random) }
                        )
                    )
                )
            }
        }

        SongMoreActionHost(
            actionSong = actionSong,
            mainViewModel = mainViewModel,
            playerViewModel = playerViewModel,
            onDismissAction = { actionSong = null },
            onNavigateToAlbum = onNavigateToAlbum,
            onNavigateToArtist = onNavigateToArtist,
            onDeleteSong = { song -> requestDeleteSongs(listOf(song)) }
        )
    }
}

private data class FastIndexData(
    val letters: List<String>,
    val targets: Map<String, Int>
) {
    companion object {
        val Empty = FastIndexData(emptyList(), emptyMap())
    }
}

internal fun libraryLayoutColumnCount(
    multiRow: Boolean,
    grid: Boolean,
    landscape: Boolean,
    gridColumns: Int = 2
): Int = when {
    multiRow && landscape -> 3
    multiRow -> 2
    grid -> gridColumns.coerceIn(1, 8)
    else -> 1
}

internal fun libraryLayoutAnchorSongIndex(firstVisibleItemIndex: Int, columns: Int): Int =
    if (columns > 1) firstVisibleItemIndex.coerceAtLeast(0) * columns
    else firstVisibleItemIndex.coerceAtLeast(0)

internal fun libraryLayoutItemIndexForSong(songIndex: Int, columns: Int): Int =
    if (columns > 1) songIndex.coerceAtLeast(0) / columns
    else songIndex.coerceAtLeast(0)
