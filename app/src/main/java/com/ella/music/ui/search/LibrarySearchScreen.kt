@file:OptIn(
    kotlinx.coroutines.ExperimentalCoroutinesApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.ella.music.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ella.music.LocalMainPageActive
import com.ella.music.R
import com.ella.music.data.BottomBarStyle
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.NameSplitConfigStore
import com.ella.music.data.SettingsManager
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.ui.components.AudioQualityListBadge
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.SongMoreActionHost
import com.ella.music.ui.components.rememberBackgroundBrowseCalculation
import com.ella.music.ui.components.toast
import com.ella.music.ui.home.BrowseCover
import com.ella.music.ui.home.BrowsePopup
import com.ella.music.ui.home.Label
import com.ella.music.ui.home.MenuLine
import com.ella.music.ui.home.PhoneSettings
import com.ella.music.ui.home.Release
import com.ella.music.ui.home.ReleaseTile
import com.ella.music.ui.home.RoundAction
import com.ella.music.ui.home.browseGreen
import com.ella.music.ui.home.browseInk
import com.ella.music.ui.home.browseMuted
import com.ella.music.ui.home.browsePaper
import com.ella.music.ui.home.browseRed
import com.ella.music.ui.home.releaseGrid
import com.ella.music.ui.playlist.PlaylistArt
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Collections
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun LibrarySearchScreen(
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    source: MusicScope = MusicScope.All,
    onSource: (MusicScope) -> Unit = {},
    localOnly: Boolean = false,
    initialFilterType: String? = null,
    initialQuery: String? = null,
    autoFocusSearch: Boolean = false,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onNavigateToAllArtists: () -> Unit = {},
    onNavigateToAlbum: (Long) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToMetadataCategory: (String, String) -> Unit = { _, _ -> },
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutine = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val searchActive = (LocalMainPageActive.current || com.ella.music.LocalMainPageEntryTarget.current) &&
        lifecycleState == Lifecycle.State.RESUMED

    val settingsManager = mainViewModel.settingsManager
    val sources = mainViewModel.librarySources
    val catalog by sources.catalog.collectAsState()
    val scan by sources.scan.collectAsState()
    val playlists by mainViewModel.playlists.collectAsState()
    val playbackStats by mainViewModel.playbackStats.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val nameRules by NameSplitConfigStore.revision.collectAsState()
    val showPlayer by settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val lyricSourceMode by settingsManager.lyricSourceMode.collectAsState(initial = SettingsManager.LYRIC_SOURCE_AUTO)
    val excludeSearchResultsFromPlaylist by settingsManager.excludeSearchResultsFromPlaylist.collectAsState(initial = false)
    val searchClickPlaybackMode by settingsManager.searchClickPlaybackMode.collectAsState(
        initial = SettingsManager.DEFAULT_SEARCH_CLICK_PLAYBACK_MODE
    )
    val autoShowSearchKeyboard by settingsManager.autoShowSearchKeyboard.collectAsState(initial = false)
    val bottomBarStyle by settingsManager.bottomBarStyle.collectAsState(initial = BottomBarStyle.Floating)
    val mergeSearch by settingsManager.bottomDockMergeSearch.collectAsState(initial = true)
    val searchDock = LocalLibrarySearchDockState.current
    val useDockSearchBar = searchDock != null && bottomBarStyle != BottomBarStyle.Normal && !mergeSearch &&
        com.ella.music.LocalNavigationRailState.current == null

    val activeScope = source
    fun updateScope(next: MusicScope) {
        onSource(next)
    }

    var localQuery by rememberSaveable(initialQuery) { mutableStateOf(initialQuery.orEmpty()) }
    val query = if (searchDock != null && useDockSearchBar) searchDock.query else localQuery
    fun updateQuery(value: String) {
        localQuery = value
        if (searchDock != null) searchDock.query = value
    }

    var activeTab by rememberSaveable(initialFilterType) {
        mutableStateOf(SearchCategoryTab.fromRouteType(initialFilterType))
    }
    var activeBucketKey by rememberSaveable { mutableStateOf<String?>(null) }
    var searchHistory by remember { mutableStateOf(loadSearchHistory(context)) }
    var scopePopupVisible by remember { mutableStateOf(false) }
    var phoneSettingsVisible by remember { mutableStateOf(false) }
    var actionSong by remember { mutableStateOf<Song?>(null) }

    val listState = rememberLazyListState()
    val isDark = browsePaper.luminance() < 0.5f
    val highlightBg = if (isDark) Color(0xFF5A2524) else Color(0xFFF7DCD8)
    val highlightFg = if (isDark) Color(0xFFFFB2AE) else Color(0xFF9F2822)

    val trimmedQuery = query.trim()

    fun commitHistory(raw: String = trimmedQuery) {
        val clean = raw.trim()
        if (clean.isNotBlank()) {
            searchHistory = saveSearchHistory(context, clean)
        }
    }

    fun dismissKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val dockOwner = remember { Any() }
    DisposableEffect(searchDock, useDockSearchBar, searchActive, autoFocusSearch, autoShowSearchKeyboard) {
        if (searchDock != null && useDockSearchBar && searchActive) {
            searchDock.bind(dockOwner, autoFocus = autoFocusSearch || autoShowSearchKeyboard) {
                commitHistory()
                dismissKeyboard()
            }
        } else {
            searchDock?.unbind(dockOwner)
        }
        onDispose { searchDock?.unbind(dockOwner) }
    }

    LaunchedEffect(searchActive, autoFocusSearch, autoShowSearchKeyboard, useDockSearchBar) {
        if (searchActive && !useDockSearchBar && (autoFocusSearch || autoShowSearchKeyboard) && trimmedQuery.isEmpty()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = activeBucketKey != null || trimmedQuery.isNotEmpty()) {
        if (activeBucketKey != null) {
            activeBucketKey = null
        } else if (trimmedQuery.isNotEmpty()) {
            updateQuery("")
            activeTab = SearchCategoryTab.All
        }
    }

    val allSongs = remember(catalog) { catalog.tracks(MusicScope.All) }
    val scopedSongs = remember(catalog, activeScope) { catalog.tracks(activeScope) }
    val playlistSongsById by rememberBackgroundBrowseCalculation(
        emptyMap<String, List<Song>>(), playlists, allSongs
    ) { mainViewModel.playlistSongsById(playlists) }

    val initialHiResIds: Set<Long> = remember(allSongs) {
        allSongs.asSequence()
            .filter { isHiResAudioInfo(mainViewModel.peekCachedAudioQualityInfo(it)) }
            .mapTo(HashSet()) { it.id }
    }
    val hiResSongIds by produceState<Set<Long>>(initialValue = initialHiResIds, allSongs) {
        value = initialHiResIds
        val pending = allSongs.filter { song ->
            song.id !in initialHiResIds &&
                mainViewModel.peekCachedAudioQualityInfo(song) == null &&
                isPlausiblyHiResCandidate(song)
        }
        if (pending.isEmpty()) return@produceState
        val found = Collections.synchronizedSet(HashSet(initialHiResIds))
        withContext(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            coroutineScope {
                for (song in pending) {
                    launch {
                        semaphore.withPermit {
                            ensureActive()
                            val info = runCatching { mainViewModel.getAudioQualityInfo(song) }.getOrNull()
                            if (isHiResAudioInfo(info) && found.add(song.id)) {
                                val snapshot = synchronized(found) { found.toSet() }
                                withContext(Dispatchers.Main.immediate) { value = snapshot }
                            }
                        }
                    }
                }
            }
        }
    }

    val structuredArtistPool = remember(catalog, activeScope) {
        catalog.structuredTracks(activeScope, forArtists = true)
    }
    val structuredAlbumPool = remember(catalog, activeScope) {
        catalog.structuredTracks(activeScope, forArtists = false)
    }
    val structuredAllAlbumPool = remember(catalog) {
        catalog.structuredTracks(MusicScope.All, forArtists = false)
    }
    val browseBuckets = remember(scopedSongs, catalog, hiResSongIds, playbackStats) {
        buildSearchBrowseBuckets(scopedSongs, catalog, hiResSongIds, playbackStats)
    }
    val topArtists = remember(structuredArtistPool, nameRules) { topSearchArtists(structuredArtistPool, limit = 7) }
    val favoritesName = stringResource(R.string.playlist_favorites_default_name)

    val baseResults by rememberBackgroundBrowseCalculation(
        EditorialSearchResults(),
        scopedSongs,
        allSongs,
        structuredArtistPool,
        structuredAlbumPool,
        structuredAllAlbumPool,
        playlists,
        playlistSongsById,
        trimmedQuery,
        favoritesName,
        nameRules
    ) {
        collectEditorialSearchResults(
            pool = scopedSongs,
            allPool = allSongs,
            playlists = playlists,
            playlistSongsById = playlistSongsById,
            query = trimmedQuery,
            favoritesDisplayName = favoritesName,
            structuredArtistPool = structuredArtistPool,
            structuredAlbumPool = structuredAlbumPool,
            structuredAllAlbumPool = structuredAllAlbumPool
        )
    }

    val allScopeSongCount by rememberBackgroundBrowseCalculation(
        0,
        allSongs,
        activeScope,
        trimmedQuery,
        nameRules
    ) {
        if (activeScope == MusicScope.All || trimmedQuery.isBlank()) 0
        else collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = trimmedQuery
        ).songs.size
    }

    var lyricsSearching by remember { mutableStateOf(false) }
    val lyricHits by produceState(
        initialValue = emptyList<SearchLyricHit>(),
        scopedSongs,
        trimmedQuery,
        lyricSourceMode
    ) {
        if (trimmedQuery.isBlank()) {
            lyricsSearching = false
            value = emptyList()
            return@produceState
        }
        lyricsSearching = true
        value = emptyList()
        try {
            delay(180L)
            val candidates = selectLyricSearchCandidates(scopedSongs, catalog)
            if (candidates.isEmpty()) return@produceState
            val foundLock = Any()
            val found = ArrayList<SearchLyricHit>()
            withContext(Dispatchers.IO) {
                val semaphore = Semaphore(4)
                coroutineScope {
                    for (song in candidates) {
                        launch {
                            semaphore.withPermit {
                                ensureActive()
                                val lyrics = runCatching {
                                    mainViewModel.repository.getLyrics(song, lyricSourceMode)
                                }.getOrDefault(emptyList())
                                if (lyrics.isEmpty()) return@withPermit
                                val songMatches = findMatchingLyricHits(song, lyrics, trimmedQuery, maxPerSong = 2)
                                if (songMatches.isNotEmpty()) {
                                    val snapshot = synchronized(foundLock) {
                                        found.addAll(songMatches)
                                        found.toList()
                                    }
                                    withContext(Dispatchers.Main.immediate) { value = snapshot }
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            lyricsSearching = false
        }
    }

    val results = remember(baseResults, lyricHits, scopedSongs, allSongs, playlists, playlistSongsById, trimmedQuery, favoritesName) {
        if (lyricHits.isEmpty() || trimmedQuery.isBlank()) baseResults
        else collectEditorialSearchResults(
            pool = scopedSongs,
            allPool = allSongs,
            playlists = playlists,
            playlistSongsById = playlistSongsById,
            query = trimmedQuery,
            favoritesDisplayName = favoritesName,
            lyricHits = lyricHits
        )
    }

    LaunchedEffect(trimmedQuery, results.totalCount, activeTab, lyricsSearching) {
        if (trimmedQuery.isNotBlank() && activeTab != SearchCategoryTab.All &&
            !(activeTab == SearchCategoryTab.Lyrics && lyricsSearching) &&
            results.countFor(activeTab) == 0 && results.totalCount > 0
        ) {
            activeTab = SearchCategoryTab.All
        }
    }

    fun playResultSong(pool: List<Song>, index: Int, startPositionMs: Long? = null) {
        if (pool.isEmpty()) return
        commitHistory()
        dismissKeyboard()
        val target = pool[index.coerceIn(pool.indices)]
        if (startPositionMs == null && currentSong?.id == target.id && currentSong?.path == target.path) {
            playerViewModel.togglePlayPause()
            return
        }
        val selection = searchPlaybackSelection(
            resultSongs = pool,
            selectedIndex = index,
            excludeResultsFromPlaylist = excludeSearchResultsFromPlaylist,
            playbackMode = searchClickPlaybackMode,
            currentQueue = playerViewModel.playlist.value,
            currentSong = currentSong
        )
        playerViewModel.setPlaylist(
            songs = selection.songs,
            startIndex = selection.startIndex,
            startPositionMs = startPositionMs
        )
        if (startPositionMs != null) {
            context.toast(context.getString(R.string.sr_jumped_to_lyric, formatLyricTimestamp(startPositionMs)))
        }
        if (showPlayer) onNavigateToPlayer()
    }

    fun playCollection(songs: List<Song>, shuffled: Boolean = false) {
        if (songs.isEmpty()) return
        commitHistory()
        dismissKeyboard()
        if (shuffled) playerViewModel.setShuffledPlaylist(songs) else playerViewModel.setPlaylist(songs)
        if (showPlayer) onNavigateToPlayer()
    }

    val activeBucket = remember(activeBucketKey, browseBuckets) {
        activeBucketKey?.let { key -> browseBuckets.firstOrNull { it.key == key } }
    }

    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12 }
    }

    Column(Modifier.fillMaxSize().background(browsePaper)) {
        // Sticky editorial header
        Column(
            Modifier
                .fillMaxWidth()
                .background(browsePaper)
                .statusBarsPadding()
                .padding(top = 6.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    RoundAction(EllaIcons.ChevronBackward, R.string.browse_back, size = 38, action = onBack)
                    Spacer(Modifier.width(4.dp))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { coroutine.launch { listState.animateScrollToItem(0) } }
                ) {
                    Label(stringResource(R.string.sr_title), 22f, browseInk, true)
                    val subtitle = when {
                        trimmedQuery.isNotEmpty() -> {
                            if (results.totalCount > 0) {
                                buildList {
                                    add(stringResource(activeScope.label))
                                    add(stringResource(R.string.sr_found_songs, results.songs.size))
                                    if (results.albums.isNotEmpty()) add(stringResource(R.string.browse_album_count, results.albums.size))
                                    if (results.lyrics.isNotEmpty()) add(stringResource(R.string.sr_found_lyrics, results.lyrics.size))
                                }.joinToString(" · ")
                            } else if (lyricsSearching) {
                                "${stringResource(activeScope.label)} · ${stringResource(R.string.sr_searching_lyrics)}"
                            } else {
                                "${stringResource(activeScope.label)} · ${stringResource(R.string.sr_no_matches_short)}"
                            }
                        }
                        activeBucket != null -> {
                            val title = activeBucket.customTitle.ifBlank { stringResource(activeBucket.titleRes) }
                            "${stringResource(activeScope.label)} · $title · ${stringResource(R.string.browse_tracks, activeBucket.songs.size)}"
                        }
                        else -> {
                            val albumCount = structuredAlbumPool.distinctBy { it.albumIdentityId() }.size
                            "${stringResource(activeScope.label)} · ${stringResource(R.string.sr_song_count, scopedSongs.size)} · ${stringResource(R.string.browse_album_count, albumCount)}"
                        }
                    }
                    Label(subtitle, 11.5f, modifier = Modifier.padding(top = 2.dp))
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    val filteredScope = activeScope != MusicScope.All
                    val pillBg = when {
                        filteredScope && isDark -> Color(0xFF422222)
                        filteredScope -> Color(0xFFF9E6E4)
                        else -> browseInk.copy(alpha = 0.06f)
                    }
                    val pillFg = if (filteredScope) browseRed else browseInk
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable { scopePopupVisible = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Label(stringResource(activeScope.label), 12f, pillFg, true)
                        Icon(Icons.Default.ExpandMore, null, Modifier.size(16.dp), tint = pillFg)
                    }
                    if (scopePopupVisible) {
                        BrowsePopup({ scopePopupVisible = false }) {
                            val icons = listOf(
                                Icons.Default.LibraryMusic,
                                Icons.Default.CheckCircleOutline,
                                EllaIcons.Cloud,
                                EllaIcons.Download,
                                Icons.Default.Smartphone
                            )
                            MusicScope.entries.forEach { choice ->
                                if (choice == MusicScope.Server) {
                                    Box(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                            .height(1.dp).background(browseInk.copy(alpha = 0.07f))
                                    )
                                }
                                MenuLine(
                                    title = stringResource(choice.label),
                                    icon = icons[choice.ordinal],
                                    active = choice == activeScope,
                                    hint = stringResource(R.string.browse_tracks, catalog.tracks(choice).size)
                                ) {
                                    scopePopupVisible = false
                                    if (choice == MusicScope.Phone && !scan.system && scan.folders.isEmpty()) {
                                        phoneSettingsVisible = true
                                    } else {
                                        updateScope(choice)
                                    }
                                }
                            }
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                    .height(1.dp).background(browseInk.copy(alpha = 0.07f))
                            )
                            MenuLine(stringResource(R.string.browse_settings), EllaIcons.SettingsOutline) {
                                scopePopupVisible = false
                                phoneSettingsVisible = true
                            }
                        }
                    }
                }
            }

            if (!useDockSearchBar) {
                Spacer(Modifier.height(11.dp))
                EditorialSearchBar(
                    query = query,
                    placeholder = stringResource(R.string.sr_input_placeholder),
                    showClear = query.isNotEmpty() || activeBucket != null,
                    focusRequester = focusRequester,
                    onQueryChange = { next ->
                        updateQuery(next)
                        activeBucketKey = null
                    },
                    onClear = {
                        updateQuery("")
                        activeBucketKey = null
                        activeTab = SearchCategoryTab.All
                    },
                    onSubmit = {
                        commitHistory()
                        dismissKeyboard()
                    },
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }

            if (trimmedQuery.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchCategoryTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val count = results.countFor(tab)
                        val isLyricsLoading = tab == SearchCategoryTab.Lyrics && lyricsSearching
                        val dimmed = tab != SearchCategoryTab.All && count == 0 && !isLyricsLoading
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    activeTab = tab
                                    coroutine.launch { listState.scrollToItem(0) }
                                }
                                .padding(top = 6.dp, bottom = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    color = when {
                                        selected -> browseInk
                                        dimmed -> browseMuted.copy(alpha = 0.45f)
                                        else -> browseMuted
                                    },
                                    fontSize = if (selected) 16.sp else 14.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                )
                                if (tab != SearchCategoryTab.All) {
                                    Text(
                                        text = if (isLyricsLoading && count == 0) "…" else count.toString(),
                                        color = if (selected) browseMuted else browseMuted.copy(alpha = if (dimmed) 0.4f else 0.75f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(start = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(
                                Modifier
                                    .width(17.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) browseRed else Color.Transparent)
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }

            if (scrolled) {
                Box(Modifier.fillMaxWidth().height(0.8.dp).background(browseInk.copy(alpha = 0.06f)))
            }
        }

        // Scrollable content body
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 168.dp)
        ) {
            when {
                trimmedQuery.isEmpty() && activeBucket == null -> {
                    zeroQueryContent(
                        history = searchHistory,
                        topArtists = topArtists,
                        buckets = browseBuckets,
                        isDark = isDark,
                        mainViewModel = mainViewModel,
                        onSelectHistory = { term ->
                            updateQuery(term)
                            activeTab = SearchCategoryTab.All
                            commitHistory(term)
                            dismissKeyboard()
                        },
                        onClearHistory = {
                            searchHistory = emptyList()
                            saveSearchHistory(context, emptyList())
                            context.toast(R.string.sr_history_cleared)
                        },
                        onArtistClick = { name ->
                            dismissKeyboard()
                            onNavigateToArtist(name)
                        },
                        onAllArtistsClick = {
                            dismissKeyboard()
                            onNavigateToAllArtists()
                        },
                        onBucketClick = { bucket ->
                            activeBucketKey = bucket.key
                            coroutine.launch { listState.scrollToItem(0) }
                        }
                    )
                }

                trimmedQuery.isEmpty() && activeBucket != null -> {
                    browseBucketContent(
                        bucket = activeBucket,
                        activeScope = activeScope,
                        catalog = catalog,
                        currentSongId = currentSong?.id,
                        isDark = isDark,
                        mainViewModel = mainViewModel,
                        onExitBucket = { activeBucketKey = null },
                        onResetScope = { updateScope(MusicScope.All) },
                        onPlayAll = { playCollection(activeBucket.songs, shuffled = false) },
                        onShuffleAll = { playCollection(activeBucket.songs, shuffled = true) },
                        onPlayTrack = { idx -> playResultSong(activeBucket.songs, idx) },
                        onOpenAlbum = { albumId ->
                            dismissKeyboard()
                            onNavigateToAlbum(albumId)
                        },
                        onSongMore = { song -> actionSong = song }
                    )
                }

                else -> {
                    searchResultsContent(
                        query = trimmedQuery,
                        activeTab = activeTab,
                        activeScope = activeScope,
                        allScopeSongCount = allScopeSongCount,
                        results = results,
                        lyricsSearching = lyricsSearching,
                        catalog = catalog,
                        currentSongId = currentSong?.id,
                        isPlaying = isPlaying,
                        isDark = isDark,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onResetScope = { updateScope(MusicScope.All) },
                        onSwitchTab = { tab ->
                            activeTab = tab
                            coroutine.launch { listState.scrollToItem(0) }
                        },
                        onPlaySong = { idx ->
                            val songPool = results.songs.map { it.song }
                            playResultSong(songPool, idx)
                        },
                        onPlayAllSongs = { playCollection(results.songs.map { it.song }, shuffled = false) },
                        onShuffleSongs = { playCollection(results.songs.map { it.song }, shuffled = true) },
                        onPlayLyric = { hit ->
                            val songPool = results.songs.map { it.song }.ifEmpty { listOf(hit.song) }
                            val index = songPool.indexOfFirst { it.id == hit.song.id }.takeIf { it >= 0 } ?: 0
                            val targetPool = if (songPool.any { it.id == hit.song.id }) songPool else listOf(hit.song)
                            playResultSong(targetPool, index, startPositionMs = hit.timeMs)
                        },
                        onOpenAlbum = { albumId ->
                            commitHistory()
                            dismissKeyboard()
                            onNavigateToAlbum(albumId)
                        },
                        onPlayAlbum = { release -> playCollection(release.tracks, shuffled = false) },
                        onOpenArtist = { name ->
                            commitHistory()
                            dismissKeyboard()
                            onNavigateToArtist(name)
                        },
                        onPlayArtist = { hit -> playCollection(hit.songs, shuffled = false) },
                        onOpenPlaylist = { playlistId ->
                            commitHistory()
                            dismissKeyboard()
                            onNavigateToPlaylist(playlistId)
                        },
                        onPlayPlaylist = { hit -> playCollection(hit.tracks, shuffled = false) },
                        onSongMore = { song -> actionSong = song }
                    )
                }
            }
        }
    }

    if (phoneSettingsVisible) {
        PhoneSettings(sources, scan, catalog) {
            phoneSettingsVisible = false
            if (activeScope == MusicScope.Phone && !sources.scan.value.system && sources.scan.value.folders.isEmpty()) {
                updateScope(MusicScope.All)
            }
        }
    }

    SongMoreActionHost(
        actionSong = actionSong,
        mainViewModel = mainViewModel,
        playerViewModel = playerViewModel,
        onDismissAction = { actionSong = null },
        onNavigateToAlbum = onNavigateToAlbum,
        onNavigateToArtist = onNavigateToArtist
    )
}

@Composable
private fun EditorialSearchBar(
    query: String,
    placeholder: String,
    showClear: Boolean,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barBg = browseInk.copy(alpha = 0.062f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(barBg)
            .padding(start = 13.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(EllaIcons.Search, null, Modifier.size(18.dp), tint = browseMuted)
        Spacer(Modifier.width(9.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = browseMuted.copy(alpha = 0.85f),
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = browseInk, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(browseRed),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        }
        if (showClear) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(browseInk.copy(alpha = 0.09f))
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Icon(EllaIcons.Close, stringResource(R.string.common_cancel), Modifier.size(14.dp), tint = browseMuted)
            }
        }
    }
}

private fun LazyListScope.zeroQueryContent(
    history: List<String>,
    topArtists: List<SearchArtistHit>,
    buckets: List<SearchBrowseBucket>,
    isDark: Boolean,
    mainViewModel: MainViewModel,
    onSelectHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAllArtistsClick: () -> Unit,
    onBucketClick: (SearchBrowseBucket) -> Unit
) {
    if (history.isNotEmpty()) {
        item(key = "history_header") {
            SearchSectionHeader(
                title = stringResource(R.string.sr_recent_searches),
                actionLabel = stringResource(R.string.common_clear),
                showArrow = false,
                onAction = onClearHistory
            )
        }
        item(key = "history_chips") {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                history.take(10).forEach { term ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(browseInk.copy(alpha = 0.06f))
                            .clickable { onSelectHistory(term) }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = term,
                            color = browseInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (topArtists.isNotEmpty()) {
        item(key = "artists_header") {
            SearchSectionHeader(
                title = stringResource(R.string.sr_top_artists),
                actionLabel = stringResource(R.string.sr_all_artists),
                showArrow = true,
                onAction = onAllArtistsClick
            )
        }
        item(key = "artists_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                items(topArtists, key = { it.name }) { artist ->
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .clickable { onArtistClick(artist.name) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrowseCover(
                            song = artist.coverSong,
                            vm = mainViewModel,
                            modifier = Modifier.size(56.dp).clip(CircleShape),
                            artist = true
                        )
                        Label(
                            text = artist.name,
                            size = 12.5f,
                            color = browseInk,
                            bold = true,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Label(
                            text = stringResource(R.string.browse_tracks, artist.songs.size),
                            size = 11f
                        )
                    }
                }
            }
        }
    }

    item(key = "browse_header") {
        SearchSectionHeader(title = stringResource(R.string.sr_browse_by_quality_genre))
    }
    item(key = "browse_grid") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            buckets.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { bucket ->
                        SearchBrowseCard(
                            bucket = bucket,
                            isDark = isDark,
                            onClick = { onBucketClick(bucket) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun LazyListScope.browseBucketContent(
    bucket: SearchBrowseBucket,
    activeScope: MusicScope,
    catalog: MusicCatalog,
    currentSongId: Long?,
    isDark: Boolean,
    mainViewModel: MainViewModel,
    onExitBucket: () -> Unit,
    onResetScope: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onSongMore: (Song) -> Unit
) {
    item(key = "bucket_bar") {
        val cardSurface = if (isDark) Color(0xFF191B22) else Color.White
        val title = bucket.customTitle.ifBlank { stringResource(bucket.titleRes) }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(cardSurface)
                .border(1.dp, browseInk.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(title, 16f, browseInk, true)
                    Label(
                        "${stringResource(bucket.subtitleRes)} · ${stringResource(R.string.browse_album_count, bucket.albumCount)}",
                        12f,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(browseInk.copy(alpha = 0.06f))
                        .clickable(onClick = onExitBucket)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Label(stringResource(R.string.sr_back_to_explore), 12f, browseInk, true)
                }
            }
            if (bucket.songs.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SearchActionPills(
                    playLabel = stringResource(R.string.browse_play),
                    onPlay = onPlayAll,
                    onShuffle = onShuffleAll
                )
            }
        }
    }

    if (bucket.songs.isEmpty()) {
        item(key = "bucket_empty") {
            val title = bucket.customTitle.ifBlank { stringResource(bucket.titleRes) }
            SearchEmptyBlock(
                title = stringResource(R.string.sr_bucket_empty, title),
                subtitle = "",
                actionLabel = if (activeScope != MusicScope.All) stringResource(R.string.sr_switch_all_music) else null,
                onAction = onResetScope
            )
        }
    } else {
        items(bucket.songs.size, key = { idx -> "bucket:${bucket.songs[idx].searchIdentityKey()}:$idx" }) { idx ->
            val song = bucket.songs[idx]
            SearchSongRow(
                hit = SearchSongHit(song),
                tokens = emptyList(),
                catalog = catalog,
                current = song.id == currentSongId,
                highlightBg = Color.Transparent,
                highlightFg = browseInk,
                isDark = isDark,
                mainViewModel = mainViewModel,
                onPlay = { onPlayTrack(idx) },
                onCoverClick = { onOpenAlbum(song.albumIdentityId()) },
                onMore = { onSongMore(song) }
            )
        }
    }
}

private fun LazyListScope.searchResultsContent(
    query: String,
    activeTab: SearchCategoryTab,
    activeScope: MusicScope,
    allScopeSongCount: Int,
    results: EditorialSearchResults,
    lyricsSearching: Boolean,
    catalog: MusicCatalog,
    currentSongId: Long?,
    isPlaying: Boolean,
    isDark: Boolean,
    highlightBg: Color,
    highlightFg: Color,
    mainViewModel: MainViewModel,
    onResetScope: () -> Unit,
    onSwitchTab: (SearchCategoryTab) -> Unit,
    onPlaySong: (Int) -> Unit,
    onPlayAllSongs: () -> Unit,
    onShuffleSongs: () -> Unit,
    onPlayLyric: (SearchLyricHit) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onPlayAlbum: (Release) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayArtist: (SearchArtistHit) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (SearchPlaylistHit) -> Unit,
    onSongMore: (Song) -> Unit
) {
    if (activeScope != MusicScope.All && allScopeSongCount > results.songs.size) {
        item(key = "scope_banner") {
            val bannerBg = if (isDark) Color(0xFF1E222E) else Color(0xFFEDEEF2)
            val accent = if (isDark) Color(0xFF8AA8F2) else Color(0xFF35549B)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bannerBg)
                    .clickable(onClick = onResetScope)
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.sr_scope_fallback_banner,
                        stringResource(activeScope.label),
                        results.songs.size,
                        allScopeSongCount
                    ),
                    color = if (isDark) Color(0xFFB7C3DE) else Color(0xFF475981),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.sr_view_all),
                        color = accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Icon(EllaIcons.ChevronForward, null, Modifier.size(14.dp), tint = accent)
                }
            }
        }
    }

    if (results.totalCount == 0) {
        item(key = "empty_search") {
            if (lyricsSearching) {
                SearchEmptyBlock(
                    title = stringResource(R.string.sr_searching_lyrics),
                    subtitle = stringResource(R.string.sr_searching_lyrics_hint),
                    actionLabel = null,
                    onAction = {}
                )
            } else {
                SearchEmptyBlock(
                    title = stringResource(R.string.sr_empty_title, query),
                    subtitle = stringResource(R.string.sr_empty_hint),
                    actionLabel = if (activeScope != MusicScope.All && allScopeSongCount > 0) {
                        stringResource(R.string.sr_view_all_with_count, allScopeSongCount)
                    } else null,
                    onAction = onResetScope
                )
            }
        }
        return
    }

    when (activeTab) {
        SearchCategoryTab.All -> {
            results.topHit?.let { top ->
                item(key = "top_hit") {
                    SearchTopHitCard(
                        topHit = top,
                        tokens = results.tokens,
                        catalog = catalog,
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        isDark = isDark,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onOpenArtist = onOpenArtist,
                        onPlayArtist = onPlayArtist,
                        onOpenAlbum = onOpenAlbum,
                        onPlayAlbum = onPlayAlbum,
                        onOpenPlaylist = onOpenPlaylist,
                        onPlayPlaylist = onPlayPlaylist,
                        onPlaySong = { song ->
                            val idx = results.songs.indexOfFirst { it.song.id == song.id }.coerceAtLeast(0)
                            onPlaySong(idx)
                        }
                    )
                }
            }

            if (results.songs.isNotEmpty()) {
                item(key = "sec_songs") {
                    SearchSectionHeader(
                        title = stringResource(R.string.browse_songs),
                        actionLabel = if (results.songs.size > 4) {
                            stringResource(R.string.sr_all_songs_count, results.songs.size)
                        } else {
                            stringResource(R.string.browse_play)
                        },
                        showArrow = true,
                        onAction = {
                            if (results.songs.size > 4) onSwitchTab(SearchCategoryTab.Songs) else onPlayAllSongs()
                        }
                    )
                }
                val previewSongs = results.songs.take(4)
                items(previewSongs.size, key = { i -> "all_song:${previewSongs[i].song.searchIdentityKey()}:$i" }) { i ->
                    val hit = previewSongs[i]
                    SearchSongRow(
                        hit = hit,
                        tokens = results.tokens,
                        catalog = catalog,
                        current = hit.song.id == currentSongId,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        isDark = isDark,
                        mainViewModel = mainViewModel,
                        onPlay = { onPlaySong(i) },
                        onCoverClick = { onOpenAlbum(hit.song.albumIdentityId()) },
                        onMore = { onSongMore(hit.song) }
                    )
                }
            }

            if (results.lyrics.isNotEmpty()) {
                item(key = "sec_lyrics") {
                    SearchSectionHeader(
                        title = stringResource(R.string.sr_lyric_matches),
                        actionLabel = if (results.lyrics.size > 3) {
                            stringResource(R.string.sr_all_lyrics_count, results.lyrics.size)
                        } else null,
                        showArrow = results.lyrics.size > 3,
                        onAction = { onSwitchTab(SearchCategoryTab.Lyrics) }
                    )
                }
                val previewLyrics = results.lyrics.take(3)
                items(previewLyrics.size, key = { i -> "all_lyric:${previewLyrics[i].song.id}:${previewLyrics[i].timeMs}:$i" }) { i ->
                    SearchLyricCard(
                        hit = previewLyrics[i],
                        tokens = results.tokens,
                        isDark = isDark,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onClick = { onPlayLyric(previewLyrics[i]) }
                    )
                }
            }

            if (results.artists.isNotEmpty()) {
                item(key = "sec_artists") {
                    SearchSectionHeader(
                        title = stringResource(R.string.browse_artists),
                        actionLabel = if (results.artists.size > 3) {
                            stringResource(R.string.sr_all_artists_count, results.artists.size)
                        } else null,
                        showArrow = results.artists.size > 3,
                        onAction = { onSwitchTab(SearchCategoryTab.Artists) }
                    )
                }
                val previewArtists = results.artists.take(3)
                items(previewArtists, key = { "all_artist:${it.name}" }) { hit ->
                    SearchArtistRow(
                        hit = hit,
                        tokens = results.tokens,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onOpen = { onOpenArtist(hit.name) },
                        onPlay = { onPlayArtist(hit) }
                    )
                }
            }

            if (results.albums.isNotEmpty()) {
                item(key = "sec_albums") {
                    SearchSectionHeader(
                        title = stringResource(R.string.browse_albums),
                        actionLabel = if (results.albums.size > 4) {
                            stringResource(R.string.sr_all_albums_count, results.albums.size)
                        } else null,
                        showArrow = results.albums.size > 4,
                        onAction = { onSwitchTab(SearchCategoryTab.Albums) }
                    )
                }
                item(key = "all_albums_shelf") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(results.albums.take(6), key = { it.album.id }) { release ->
                            ReleaseTile(
                                release = release,
                                vm = mainViewModel,
                                modifier = Modifier.width(126.dp),
                                compact = true,
                                open = { onOpenAlbum(release.album.id) },
                                play = { onPlayAlbum(release) }
                            )
                        }
                    }
                }
            }

            if (results.playlists.isNotEmpty()) {
                item(key = "sec_playlists") {
                    SearchSectionHeader(
                        title = stringResource(R.string.sr_tab_playlists),
                        actionLabel = if (results.playlists.size > 3) {
                            stringResource(R.string.sr_all_playlists_count, results.playlists.size)
                        } else null,
                        showArrow = results.playlists.size > 3,
                        onAction = { onSwitchTab(SearchCategoryTab.Playlists) }
                    )
                }
                val previewPlaylists = results.playlists.take(3)
                items(previewPlaylists, key = { "all_pl:${it.playlist.id}" }) { hit ->
                    SearchPlaylistRow(
                        hit = hit,
                        tokens = results.tokens,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onOpen = { onOpenPlaylist(hit.playlist.id) },
                        onPlay = { onPlayPlaylist(hit) }
                    )
                }
            }
        }

        SearchCategoryTab.Songs -> {
            if (results.songs.size > 1) {
                item(key = "songs_actions") {
                    Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                        SearchActionPills(
                            playLabel = "${stringResource(R.string.browse_play)} (${results.songs.size})",
                            onPlay = onPlayAllSongs,
                            onShuffle = onShuffleSongs
                        )
                    }
                }
            }
            items(results.songs.size, key = { i -> "tab_song:${results.songs[i].song.searchIdentityKey()}:$i" }) { i ->
                val hit = results.songs[i]
                SearchSongRow(
                    hit = hit,
                    tokens = results.tokens,
                    catalog = catalog,
                    current = hit.song.id == currentSongId,
                    highlightBg = highlightBg,
                    highlightFg = highlightFg,
                    isDark = isDark,
                    mainViewModel = mainViewModel,
                    onPlay = { onPlaySong(i) },
                    onCoverClick = { onOpenAlbum(hit.song.albumIdentityId()) },
                    onMore = { onSongMore(hit.song) }
                )
            }
        }

        SearchCategoryTab.Artists -> {
            items(results.artists, key = { "tab_artist:${it.name}" }) { hit ->
                SearchArtistRow(
                    hit = hit,
                    tokens = results.tokens,
                    highlightBg = highlightBg,
                    highlightFg = highlightFg,
                    mainViewModel = mainViewModel,
                    onOpen = { onOpenArtist(hit.name) },
                    onPlay = { onPlayArtist(hit) }
                )
            }
        }

        SearchCategoryTab.Albums -> {
            item(key = "albums_top_spacer") { Spacer(Modifier.height(8.dp)) }
            releaseGrid(results.albums, mainViewModel, columns = 2, open = onOpenAlbum) { tracks ->
                val release = results.albums.firstOrNull { it.tracks === tracks }
                if (release != null) onPlayAlbum(release)
            }
        }

        SearchCategoryTab.Playlists -> {
            items(results.playlists, key = { "tab_pl:${it.playlist.id}" }) { hit ->
                SearchPlaylistRow(
                    hit = hit,
                    tokens = results.tokens,
                    highlightBg = highlightBg,
                    highlightFg = highlightFg,
                    mainViewModel = mainViewModel,
                    onOpen = { onOpenPlaylist(hit.playlist.id) },
                    onPlay = { onPlayPlaylist(hit) }
                )
            }
        }

        SearchCategoryTab.Lyrics -> {
            if (results.lyrics.isEmpty() && lyricsSearching) {
                item(key = "lyrics_searching_empty") {
                    SearchEmptyBlock(
                        title = stringResource(R.string.sr_searching_lyrics),
                        subtitle = stringResource(R.string.sr_searching_lyrics_hint),
                        actionLabel = null,
                        onAction = {}
                    )
                }
            } else {
                item(key = "lyrics_top_spacer") { Spacer(Modifier.height(6.dp)) }
                items(results.lyrics.size, key = { i -> "tab_lyric:${results.lyrics[i].song.id}:${results.lyrics[i].timeMs}:$i" }) { i ->
                    SearchLyricCard(
                        hit = results.lyrics[i],
                        tokens = results.tokens,
                        isDark = isDark,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                        mainViewModel = mainViewModel,
                        onClick = { onPlayLyric(results.lyrics[i]) }
                    )
                }
                if (lyricsSearching) {
                    item(key = "lyrics_searching_footer") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Label(stringResource(R.string.sr_searching_lyrics), 12f, browseMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    actionLabel: String? = null,
    showArrow: Boolean = false,
    onAction: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(title, 16.5f, browseInk, true, Modifier.weight(1f))
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Label(actionLabel, 12f, browseMuted, false)
                if (showArrow) {
                    Icon(EllaIcons.ChevronForward, null, Modifier.size(14.dp), tint = browseMuted)
                }
            }
        }
    }
}

@Composable
private fun SearchActionPills(
    playLabel: String,
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(browseInk)
                .clickable(onClick = onPlay)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Default.PlayArrow, null, Modifier.size(17.dp), tint = browsePaper)
            Label(playLabel, 13f, browsePaper, true)
        }
        Row(
            Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(browseInk.copy(alpha = 0.065f))
                .clickable(onClick = onShuffle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Default.Shuffle, null, Modifier.size(16.dp), tint = browseInk)
            Label(stringResource(R.string.browse_shuffle), 13f, browseInk, true)
        }
    }
}

@Composable
private fun SearchBrowseCard(
    bucket: SearchBrowseBucket,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bgColors, titleColor, subColor, glyph: ImageVector) = when (bucket.tone) {
        SearchBrowseTone.Gold -> Quad(
            if (isDark) listOf(Color(0xFF332917), Color(0xFF281F11)) else listOf(Color(0xFFFBF3E2), Color(0xFFF6E8CB)),
            if (isDark) Color(0xFFF5D79D) else Color(0xFF5C3D0E),
            if (isDark) Color(0xFFCBB17E) else Color(0xFF7D5A24),
            Icons.Default.AutoAwesome
        )
        SearchBrowseTone.Green -> Quad(
            if (isDark) listOf(Color(0xFF153027), Color(0xFF10241D)) else listOf(Color(0xFFE6F4EE), Color(0xFFD7ECE3)),
            if (isDark) Color(0xFF9EE4C8) else Color(0xFF154B3A),
            if (isDark) Color(0xFF78B79E) else Color(0xFF2E6A57),
            Icons.Default.CheckCircleOutline
        )
        SearchBrowseTone.Indigo -> Quad(
            if (isDark) listOf(Color(0xFF1A2237), Color(0xFF141B2D)) else listOf(Color(0xFFEAEEF9), Color(0xFFDFE6F7)),
            if (isDark) Color(0xFFB5C7F7) else Color(0xFF223564),
            if (isDark) Color(0xFF8B9EC9) else Color(0xFF485B88),
            EllaIcons.Album
        )
        SearchBrowseTone.Rose -> Quad(
            if (isDark) listOf(Color(0xFF331B1C), Color(0xFF281415)) else listOf(Color(0xFFFAECEA), Color(0xFFF5DEDB)),
            if (isDark) Color(0xFFF5B6B2) else Color(0xFF632421),
            if (isDark) Color(0xFFC78E8B) else Color(0xFF864440),
            EllaIcons.Music
        )
    }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(shape)
            .background(Brush.linearGradient(bgColors))
            .border(1.dp, browseInk.copy(alpha = if (isDark) 0.08f else 0.05f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.62f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(glyph, null, Modifier.size(16.dp), tint = titleColor)
        }
        Column(Modifier.padding(end = 30.dp)) {
            Label(bucket.customTitle.ifBlank { stringResource(bucket.titleRes) }, 14.5f, titleColor, true)
            Label(stringResource(bucket.subtitleRes), 11.5f, subColor, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(stringResource(R.string.sr_song_count, bucket.songs.size), 11f, titleColor.copy(alpha = 0.88f), true)
                Icon(EllaIcons.ChevronForward, null, Modifier.size(13.dp), tint = titleColor.copy(alpha = 0.85f))
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun SearchTopHitCard(
    topHit: SearchTopHit,
    tokens: List<String>,
    catalog: MusicCatalog,
    currentSongId: Long?,
    isPlaying: Boolean,
    isDark: Boolean,
    highlightBg: Color,
    highlightFg: Color,
    mainViewModel: MainViewModel,
    onOpenArtist: (String) -> Unit,
    onPlayArtist: (SearchArtistHit) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onPlayAlbum: (Release) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayPlaylist: (SearchPlaylistHit) -> Unit,
    onPlaySong: (Song) -> Unit
) {
    val cardBg = if (isDark) Color(0xFF191B22) else Color.White
    val shape = RoundedCornerShape(18.dp)
    val badgeBg = browseInk.copy(alpha = 0.065f)
    val kindLabel: String
    val titleText: AnnotatedString
    val subtitleText: String
    val onOpen: () -> Unit
    val onPlay: () -> Unit
    val showPause: Boolean

    when (topHit) {
        is SearchTopHit.Artist -> {
            kindLabel = stringResource(R.string.sr_top_artist)
            titleText = buildHighlightedText(topHit.hit.name, tokens, highlightBg, highlightFg)
            subtitleText = "${stringResource(R.string.browse_album_count, topHit.hit.albumCount)} · ${stringResource(R.string.browse_tracks, topHit.hit.songs.size)}"
            onOpen = { onOpenArtist(topHit.hit.name) }
            onPlay = { onPlayArtist(topHit.hit) }
            showPause = false
        }
        is SearchTopHit.Album -> {
            kindLabel = stringResource(R.string.sr_top_album)
            titleText = buildHighlightedText(topHit.release.album.name, tokens, highlightBg, highlightFg)
            subtitleText = listOfNotNull(
                topHit.release.credit.takeIf { it.isNotBlank() },
                topHit.release.album.year.takeIf { it.isNotBlank() },
                stringResource(R.string.browse_tracks, topHit.release.tracks.size)
            ).joinToString(" · ")
            onOpen = { onOpenAlbum(topHit.release.album.id) }
            onPlay = { onPlayAlbum(topHit.release) }
            showPause = false
        }
        is SearchTopHit.Playlist -> {
            kindLabel = stringResource(R.string.sr_top_playlist)
            val name = if (topHit.hit.playlist.isFavorites) stringResource(R.string.playlist_favorites_default_name)
            else topHit.hit.playlist.name
            titleText = buildHighlightedText(name, tokens, highlightBg, highlightFg)
            val sourceLabel = when {
                topHit.hit.playlist.isFavorites -> stringResource(R.string.pl_saved)
                topHit.hit.playlist.isRemote -> stringResource(R.string.browse_server)
                else -> stringResource(R.string.pl_local)
            }
            subtitleText = "$sourceLabel · ${stringResource(R.string.browse_tracks, topHit.hit.tracks.size)}"
            onOpen = { onOpenPlaylist(topHit.hit.playlist.id) }
            onPlay = { onPlayPlaylist(topHit.hit) }
            showPause = false
        }
        is SearchTopHit.Track -> {
            kindLabel = stringResource(R.string.sr_top_song)
            titleText = buildHighlightedText(topHit.hit.song.title, tokens, highlightBg, highlightFg)
            subtitleText = listOf(
                topHit.hit.song.artist.replace(" • ", " · "),
                topHit.hit.song.album
            ).filter { it.isNotBlank() }.joinToString(" · ")
            onOpen = { onPlaySong(topHit.hit.song) }
            onPlay = { onPlaySong(topHit.hit.song) }
            showPause = topHit.hit.song.id == currentSongId && isPlaying
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .shadow(if (isDark) 0.dp else 4.dp, shape, ambientColor = Color.Black.copy(alpha = 0.08f))
            .clip(shape)
            .background(cardBg)
            .border(1.dp, browseInk.copy(alpha = 0.06f), shape)
            .clickable(onClick = onOpen)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (topHit) {
            is SearchTopHit.Artist -> BrowseCover(
                topHit.hit.coverSong,
                mainViewModel,
                Modifier.size(58.dp).clip(CircleShape),
                artist = true
            )
            is SearchTopHit.Album -> BrowseCover(
                topHit.release.tracks.first(),
                mainViewModel,
                Modifier.size(58.dp).clip(RoundedCornerShape(13.dp))
            )
            is SearchTopHit.Playlist -> PlaylistArt(
                mainViewModel,
                topHit.hit.tracks,
                topHit.hit.playlist.isFavorites,
                Modifier.size(58.dp).clip(RoundedCornerShape(13.dp))
            )
            is SearchTopHit.Track -> BrowseCover(
                topHit.hit.song,
                mainViewModel,
                Modifier.size(58.dp).clip(RoundedCornerShape(13.dp))
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(kindLabel, color = browseMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = titleText,
                color = if (topHit is SearchTopHit.Track && topHit.hit.song.id == currentSongId) browseRed else browseInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (topHit is SearchTopHit.Track) {
                    if (topHit.hit.song.id in catalog.downloaded) {
                        Icon(EllaIcons.Download, null, Modifier.size(12.dp), tint = browseGreen)
                    }
                    if (catalog.local(topHit.hit.song)) {
                        Icon(Icons.Default.Smartphone, null, Modifier.size(12.dp), tint = Color(0xFF597BD1))
                    }
                }
                Text(
                    text = subtitleText,
                    color = browseMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(browseInk)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (showPause) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = stringResource(if (showPause) R.string.common_pause else R.string.common_play),
                tint = browsePaper,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SearchSongRow(
    hit: SearchSongHit,
    tokens: List<String>,
    catalog: MusicCatalog,
    current: Boolean,
    highlightBg: Color,
    highlightFg: Color,
    isDark: Boolean,
    mainViewModel: MainViewModel,
    onPlay: () -> Unit,
    onCoverClick: () -> Unit,
    onMore: () -> Unit
) {
    val song = hit.song
    val badge by produceState<String?>(null, song) {
        value = withContext(Dispatchers.IO) {
            runCatching { audioQualitySummary(mainViewModel.getAudioQualityInfo(song)).listTag }.getOrNull()
        }
    }
    val unknownArtist = stringResource(R.string.player_unknown_artist)
    val subLine = remember(song.artist, song.album, catalog, unknownArtist) {
        val artistPart = LibraryNormalizer.cleanedArtistText(song.artist)
            .ifBlank { unknownArtist }
            .replace(" • ", " · ")
        val placePart = LibraryNormalizer.cleanedAlbumText(song.album)
            .ifBlank { catalog.folderOf(song) }
        listOf(artistPart, placePart)
            .filter(String::isNotBlank)
            .joinToString(" · ")
    }
    val noteBg = if (isDark) Color(0xFF232B3D) else Color(0xFFEDF1F9)
    val noteFg = if (isDark) Color(0xFF9EB7EB) else Color(0xFF516286)

    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onPlay, onLongClick = onMore)
            .padding(start = 18.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrowseCover(
            song = song,
            vm = mainViewModel,
            modifier = Modifier
                .size(47.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(
                text = buildHighlightedText(song.title, tokens, highlightBg, highlightFg),
                color = if (current) browseRed else browseInk,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (song.id in catalog.downloaded) {
                    Icon(EllaIcons.Download, stringResource(R.string.browse_downloads), Modifier.size(13.dp), tint = browseGreen)
                }
                if (catalog.local(song)) {
                    Icon(Icons.Default.Smartphone, stringResource(R.string.browse_phone), Modifier.size(13.dp), tint = Color(0xFF597BD1))
                }
                badge?.takeIf(String::isNotBlank)?.let { AudioQualityListBadge(it) }
                Text(
                    text = buildHighlightedText(subLine, tokens, highlightBg, highlightFg),
                    color = browseMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (hit.reason != null && hit.reasonValue.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(noteBg)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = buildHighlightedText(
                            "${stringResource(hit.reason.labelRes)} · ${hit.reasonValue}",
                            tokens,
                            highlightBg,
                            highlightFg
                        ),
                        color = noteFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Label(song.durationText, 12f)
        RoundAction(Icons.Default.MoreVert, R.string.browse_details, size = 34, action = onMore)
    }
}

@Composable
private fun SearchLyricCard(
    hit: SearchLyricHit,
    tokens: List<String>,
    isDark: Boolean,
    highlightBg: Color,
    highlightFg: Color,
    mainViewModel: MainViewModel,
    onClick: () -> Unit
) {
    val cardBg = if (isDark) Color(0xFF191B22) else Color.White
    val timeBg = if (isDark) Color(0xFF232B3D) else Color(0xFFEDF1F8)
    val timeFg = if (isDark) Color(0xFF9CB7F0) else Color(0xFF475B88)
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .clip(shape)
            .background(cardBg)
            .border(1.dp, browseInk.copy(alpha = 0.055f), shape)
            .clickable(onClick = onClick)
            .padding(11.dp),
        verticalAlignment = Alignment.Top
    ) {
        BrowseCover(
            song = hit.song,
            vm = mainViewModel,
            modifier = Modifier.padding(top = 2.dp).size(42.dp).clip(RoundedCornerShape(9.dp))
        )
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(
                text = buildHighlightedText("“${hit.lineText}”", tokens, highlightBg, highlightFg),
                color = browseInk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Label(
                text = "${hit.song.title} · ${hit.song.artist.replace(" • ", " · ")}",
                size = 12f,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Box(
            Modifier
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(timeBg)
                .padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            Text(
                text = formatLyricTimestamp(hit.timeMs),
                color = timeFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SearchArtistRow(
    hit: SearchArtistHit,
    tokens: List<String>,
    highlightBg: Color,
    highlightFg: Color,
    mainViewModel: MainViewModel,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 18.dp, end = 12.dp)
            .height(66.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrowseCover(hit.coverSong, mainViewModel, Modifier.size(48.dp).clip(CircleShape), artist = true)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = buildHighlightedText(hit.name, tokens, highlightBg, highlightFg),
                color = browseInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Label(
                text = "${stringResource(R.string.browse_album_count, hit.albumCount)} · ${stringResource(R.string.browse_tracks, hit.songs.size)}",
                size = 12f,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        RoundAction(Icons.Default.PlayArrow, R.string.common_play, size = 36, action = onPlay)
    }
}

@Composable
private fun SearchPlaylistRow(
    hit: SearchPlaylistHit,
    tokens: List<String>,
    highlightBg: Color,
    highlightFg: Color,
    mainViewModel: MainViewModel,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    val playlist = hit.playlist
    val name = if (playlist.isFavorites) stringResource(R.string.playlist_favorites_default_name) else playlist.name
    val sourceLabel = when {
        playlist.isFavorites -> stringResource(R.string.pl_saved)
        playlist.isRemote -> stringResource(R.string.browse_server)
        else -> stringResource(R.string.pl_local)
    }
    val subParts = listOfNotNull(
        sourceLabel,
        stringResource(R.string.browse_tracks, hit.tracks.size),
        if (!hit.nameMatched && hit.matchedTrackCount > 0) stringResource(R.string.sr_playlist_matched_tracks, hit.matchedTrackCount)
        else if (playlist.isRemote && !playlist.remoteWritable) stringResource(R.string.pl_read)
        else null
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 18.dp, end = 12.dp)
            .height(70.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistArt(mainViewModel, hit.tracks, playlist.isFavorites, Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = buildHighlightedText(name, tokens, highlightBg, highlightFg),
                color = browseInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Label(subParts.joinToString(" · "), 12f, modifier = Modifier.padding(top = 3.dp))
        }
        if (hit.tracks.isNotEmpty()) {
            RoundAction(Icons.Default.PlayArrow, R.string.common_play, size = 36, action = onPlay)
        }
    }
}

@Composable
private fun SearchEmptyBlock(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(EllaIcons.Search, null, Modifier.size(40.dp), tint = browseMuted.copy(alpha = 0.55f))
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = browseInk,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = browseMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
        }
        if (!actionLabel.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(browseInk)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Label(actionLabel, 13.5f, browsePaper, true)
            }
        }
    }
}
