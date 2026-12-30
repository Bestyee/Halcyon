@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.model.albumIdentityId
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.home.*
import androidx.compose.ui.graphics.Brush
import com.ella.music.ui.components.ArtistPickerContent
import com.ella.music.ui.components.dragSelectList
import com.ella.music.ui.components.dragSelectGrid

import com.ella.music.ui.components.EllaMiuixBottomSheet

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ella.music.R
import com.ella.music.data.model.FIVE_STAR_PLAYLIST_ID
import com.ella.music.data.model.FAVORITES_PLAYLIST_ID
import com.ella.music.data.model.Song
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.PlaylistExportFormat
import com.ella.music.ui.components.AddToPlaylistSheet
import com.ella.music.ui.components.downloadLibrarySongs
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.CreatePlaylistAndAddSheet
import com.ella.music.ui.components.EllaCenteredLoadingIndicator
import com.ella.music.ui.components.FastIndexBar
import com.ella.music.ui.components.FloatingSelectionControls
import com.ella.music.ui.components.LibraryFloatingControlsBottomPadding
import com.ella.music.ui.components.LibraryFloatingControlsEndPadding
import com.ella.music.ui.components.LazyListScrollIndicator
import com.ella.music.ui.components.ScrollIndicatorListEndPadding
import com.ella.music.ui.components.rememberSearchListState
import com.ella.music.ui.components.rememberSettledActiveListState
import com.ella.music.ui.components.LocateCurrentSongFloatingButton
import com.ella.music.ui.components.SongItem
import com.ella.music.ui.components.SongMoreActionHost
import com.ella.music.ui.components.DirectionalSortModeField
import com.ella.music.ui.components.directionalSortModeDropdownItems
import com.ella.music.ui.components.createPlaylistOrShowDuplicateToast
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.components.rememberLibrarySelectionState
import com.ella.music.ui.components.toFastIndexSection
import com.ella.music.ui.home.HomeRatingFilterUiState
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.components.rememberEllaReorderableLazyListState
import com.ella.music.ui.components.toast

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val playlists by mainViewModel.playlists.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val favoriteSongKeys by playerViewModel.favoriteSongKeys.collectAsState()
    val locateCurrentSongRequest by playerViewModel.locateCurrentSongRequest.collectAsState()
    com.ella.music.ui.components.RememberPlaybackSourceScreen(
        com.ella.music.data.CategoryResumeKeys.playlist(playlistId)
    )
    val librarySongs by mainViewModel.songs.collectAsState()
    val ratingRevision by mainViewModel.ratingRevision.collectAsState()
    val playbackStats by mainViewModel.playbackStats.collectAsState()
    val openPlayerOnPlay by mainViewModel.settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val showPlayNextInLists by mainViewModel.settingsManager.showPlayNextInLists.collectAsState(initial = false)
    val showRemoveFromPlaylistButton by mainViewModel.settingsManager.showRemoveFromPlaylistButton.collectAsState(initial = true)
    val showRatingFilter by mainViewModel.settingsManager.playlistShowRatingFilter.collectAsState(initial = false)
    val showFavoriteFilter by mainViewModel.settingsManager.playlistShowFavoriteFilter.collectAsState(initial = false)
    val isFiveStarPlaylist = playlistId == FIVE_STAR_PLAYLIST_ID
    val storedPlaylist = playlists.firstOrNull { it.id == playlistId } ?: playlists.firstOrNull { it.name == playlistId }
    val fiveStarSongs by produceState(initialValue = emptyList(), isFiveStarPlaylist, librarySongs, ratingRevision) {
        value = if (isFiveStarPlaylist) mainViewModel.getFiveStarSongs() else emptyList()
    }
    val playlist = if (isFiveStarPlaylist) {
        UserPlaylist(
            id = FIVE_STAR_PLAYLIST_ID,
            name = stringResource(R.string.playlist_five_star_name),
            createdAt = 0L,
            updatedAt = 0L
        )
    } else {
        storedPlaylist
    }
    val isRemotePlaylist = playlist?.isRemote == true
    val isRemoteReadOnly = isRemotePlaylist && !playlist.remoteWritable
    val songs = remember(playlist, librarySongs, fiveStarSongs, isFiveStarPlaylist) {
        if (isFiveStarPlaylist) fiveStarSongs else playlist?.let(mainViewModel::playlistSongs).orEmpty()
    }
    val remoteCacheProgress by mainViewModel.remoteAudioCacheProgress.collectAsState()
    val downloadedRevision by mainViewModel.downloadedRevision.collectAsState()
    val playlistDownloadableSongs = remember(songs) {
        songs.filter(com.ella.music.data.repository.RemoteAudioCache::isCacheableRemoteSong)
    }
    val isPlaylistDownloaded by produceState(
        initialValue = false,
        playlistDownloadableSongs,
        downloadedRevision
    ) {
        value = playlistDownloadableSongs.isNotEmpty() && withContext(Dispatchers.IO) {
            playlistDownloadableSongs.all(com.ella.music.data.repository.RemoteAudioCache::isDownloaded)
        }
    }
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
    val source by playerViewModel.playbackSourceKey.collectAsState()
    val playing by playerViewModel.isPlaying.collectAsState()
    val sourceKey = CategoryResumeKeys.playlist(playlistId)
    var offline by rememberSaveable(playlistId) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var artistChoices by remember { mutableStateOf(emptyList<String>()) }
    val listState = com.ella.music.ui.components.rememberDetailListState(playlistId)
    val scope = rememberCoroutineScope()
    var actionSong by remember { mutableStateOf<com.ella.music.data.model.Song?>(null) }
    val sortIndex by mainViewModel.settingsManager.playlistDetailSongSortIndex.collectAsState(initial = 0)
    val sortMode = PlaylistSongSortMode.entries.getOrElse(sortIndex) { PlaylistSongSortMode.Custom }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var ratingFilter by remember { mutableStateOf(HomeRatingFilterUiState.selection) }

    // #777: expanded search gets its own scroll container — a "search page" inside
    // the screen — so result scrolling can never overwrite the page position.
    val searchListState = rememberSearchListState(searchExpanded, searchQuery)
    var removeFromPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var removeSelectedPlaylistSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var playlistPickerSongs by remember { mutableStateOf<List<Song>?>(null) }
    var batchEditSongs by remember { mutableStateOf<List<Song>?>(null) }
    var createPlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var manualOrder by remember(playlist?.id) { mutableStateOf(songs) }
    val selection = rememberLibrarySelectionState<String>()
    var draggedSongKey by remember { mutableStateOf<String?>(null) }
    var pressedDragHandleSongKey by remember { mutableStateOf<String?>(null) }
    val activeFavoriteSongKeys = if (ratingFilter.requiresFavoriteKeys()) favoriteSongKeys else emptySet()
    val activeRatingRevision = if (ratingFilter.hasRatingConstraint()) ratingRevision else 0
    val ratingFilteredSongs by produceState(
        initialValue = songs,
        songs,
        ratingFilter,
        activeFavoriteSongKeys,
        activeRatingRevision
    ) {
        value = if (ratingFilter.isUnfiltered()) songs else withContext(Dispatchers.IO) {
            songs.filter { song ->
                ratingFilter.matches(
                    rating = mainViewModel.getSongRating(song),
                    isFavorite = song.playlistIdentityKey() in activeFavoriteSongKeys
                )
            }
        }
    }
    val playCountBySongId = remember(playbackStats) {
        playbackStats.associate { it.songId to it.playCount }
    }
    val offlineSongs = remember(ratingFilteredSongs, catalog) {
        ratingFilteredSongs.filter { it.id in catalog.downloaded || catalog.local(it) }
    }
    val visibleTracks = if (offline) offlineSongs else ratingFilteredSongs
    val sortedSongs = remember(visibleTracks, sortMode, playCountBySongId, com.ella.music.ui.LibrarySortUiState.randomSortVersion, playlist) {
        if (sortMode == PlaylistSongSortMode.AddedAt || sortMode == PlaylistSongSortMode.AddedAtDesc) {
            val dates = playlist?.songs.orEmpty().associate { it.key to it.addedAt }
            val byDate = compareBy<Song> { dates[it.playlistIdentityKey()] ?: 0L }
            visibleTracks.sortedWith(if (sortMode == PlaylistSongSortMode.AddedAtDesc) byDate.reversed() else byDate)
        } else visibleTracks.sortedForPlaylistDetail(sortMode, playCountBySongId)
    }
    LaunchedEffect(playlist?.id, songs) {
        manualOrder = songs
    }
    LaunchedEffect(playlist?.id) {
        selection.selectionMode = false
        selection.selectedIds = emptySet()
        draggedSongKey = null
        pressedDragHandleSongKey = null
    }
    val reorderEnabled = !isRemoteReadOnly && !offline && ratingFilter.isUnfiltered() &&
        playlist?.isFiveStarRating != true &&
        sortMode == PlaylistSongSortMode.Custom &&
        searchQuery.isBlank()
    val reorderHandlesVisible = selection.selectionMode && reorderEnabled
    val baseSongs = if (reorderEnabled) manualOrder else sortedSongs
    val displayedSongs by produceState(initialValue = baseSongs, baseSongs, searchQuery, ratingRevision) {
        val query = searchQuery.trim()
        value = if (query.isBlank()) {
            baseSongs
        } else {
            mainViewModel.filterSongsBySearchSnapshot(baseSongs, query)
        }
    }
    val activeListState = rememberSettledActiveListState(searchExpanded, searchListState, listState, displayedSongs.size)
    val draggedSelectionKeys = remember(draggedSongKey, selection.selectedIds, displayedSongs) {
        val draggedKey = draggedSongKey
        if (draggedKey == null || draggedKey !in selection.selectedIds) {
            emptySet()
        } else {
            displayedSongs
                .map { it.playlistIdentityKey() }
                .filterTo(mutableSetOf()) { it in selection.selectedIds }
        }
    }
    // A multi-selection has one physical drag target; its hidden siblings move with it.
    val reorderableSongs = remember(displayedSongs, draggedSongKey, draggedSelectionKeys) {
        if (draggedSelectionKeys.size <= 1) {
            displayedSongs
        } else {
            displayedSongs.filter { song ->
                val key = song.playlistIdentityKey()
                key == draggedSongKey || key !in draggedSelectionKeys
            }
        }
    }
    // The overview and sticky tabs precede every track, including in selection mode.
    val songListHeaderCount = 2
    val showSongSideIndex = !selection.selectionMode &&
        searchQuery.isBlank() &&
        sortMode in setOf(
            PlaylistSongSortMode.Title,
            PlaylistSongSortMode.TitleDesc,
            PlaylistSongSortMode.FileName,
            PlaylistSongSortMode.FileNameDesc
        ) &&
        displayedSongs.size > 30
    val songFastIndexData = remember(showSongSideIndex, displayedSongs) {
        if (!showSongSideIndex) {
            emptyList()
        } else {
            displayedSongs
                .mapIndexed { index, song ->
                    sortMode.songDisplaySpec().displayTitleFor(song).toFastIndexSection() to (index + songListHeaderCount)
                }
                .distinctBy { it.first }
        }
    }
    val showScrollIndicator = displayedSongs.size > 30 && !showSongSideIndex
    val reorderableLazyListState = rememberEllaReorderableLazyListState(
        lazyListState = activeListState,
        onMove = { from, to ->
            if (!reorderHandlesVisible) return@rememberEllaReorderableLazyListState
            val fromSong = reorderableSongs.getOrNull(from.index - songListHeaderCount)
                ?: return@rememberEllaReorderableLazyListState
            val toSong = reorderableSongs.getOrNull(to.index - songListHeaderCount)
                ?: return@rememberEllaReorderableLazyListState
            val fromSongIndex = manualOrder.indexOfFirst {
                it.playlistIdentityKey() == fromSong.playlistIdentityKey()
            }
            val toSongIndex = manualOrder.indexOfFirst {
                it.playlistIdentityKey() == toSong.playlistIdentityKey()
            }
            if (fromSongIndex !in manualOrder.indices || toSongIndex !in manualOrder.indices) return@rememberEllaReorderableLazyListState
            manualOrder = manualOrder.moveSelectedItemsAsBlock(
                from = fromSongIndex,
                to = toSongIndex,
                selectedKeys = selection.selectedIds,
                keyOf = { it.playlistIdentityKey() }
            )
        }
    )
    fun finishSelectionMode() {
        selection.finishSelectionMode()
        draggedSongKey = null
    }
    fun selectedDisplayedSongs(): List<Song> =
        displayedSongs.filter { it.playlistIdentityKey() in selection.selectedIds }
    val selectedSongsForDrag = remember(displayedSongs, selection.selectedIds) {
        displayedSongs.filter { it.playlistIdentityKey() in selection.selectedIds }
    }
    BackHandler(enabled = selection.selectionMode || searchExpanded) {
        when {
            selection.selectionMode -> finishSelectionMode()
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
        }
    }
    val displayedSongIndexByKey = remember(displayedSongs) {
        buildMap {
            displayedSongs.forEachIndexed { index, song -> put(song.playlistIdentityKey(), index) }
        }
    }
    val selectedVisibleSongCount = remember(displayedSongs, selection.selectedIds) {
        displayedSongs.count { it.playlistIdentityKey() in selection.selectedIds }
    }
    val rangeSelectionAvailable = remember(
        displayedSongIndexByKey,
        selection.selectedIds,
        selection.rangeAnchorId,
        selection.rangeTargetId
    ) {
        selection.isRangeSelectionAvailable(displayedSongIndexByKey)
    }
    val activeKey = currentSong?.playlistIdentityKey()
    val pairedKey = catalog.pairedKeys[activeKey]
    val currentSongItemIndex = remember(displayedSongIndexByKey, activeKey, pairedKey) {
        (displayedSongIndexByKey[activeKey] ?: displayedSongIndexByKey[pairedKey] ?: -1)
            .takeIf { it >= 0 }
            ?.plus(songListHeaderCount)
            ?: -1
    }
    LaunchedEffect(selection.selectionMode, displayedSongs) {
        if (!selection.selectionMode) return@LaunchedEffect
        val displayedKeys = displayedSongs.mapTo(mutableSetOf()) { it.playlistIdentityKey() }
        selection.selectedIds = selection.selectedIds.filterTo(mutableSetOf()) { it in displayedKeys }
        if (selection.rangeAnchorId !in displayedKeys) selection.rangeAnchorId = null
        if (selection.rangeTargetId !in displayedKeys) selection.rangeTargetId = null
    }
    var showExportFormatSheet by remember { mutableStateOf(false) }
    var pendingM3uExportFormat by remember { mutableStateOf<PlaylistExportFormat?>(null) }
    val txtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val targetPlaylist = playlist
        if (uri == null || targetPlaylist == null) return@rememberLauncherForActivityResult
        mainViewModel.exportLocalPlaylist(targetPlaylist, uri, PlaylistExportFormat.PlainText) { result ->
            result
                .onSuccess { exportResult ->
                    val skippedText = if (exportResult.skippedCount > 0) context.getString(R.string.playlist_export_skipped, exportResult.skippedCount) else ""
                    context.toast(context.getString(R.string.playlist_export_done, exportResult.exportedCount, skippedText))
                }
                .onFailure {
                    context.toast(context.getString(R.string.playlist_export_failed, it.message.orEmpty()))
                }
        }
    }
    val m3uExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val targetPlaylist = playlist
        val targetFormat = pendingM3uExportFormat ?: PlaylistExportFormat.M3u8
        pendingM3uExportFormat = null
        if (uri == null || targetPlaylist == null) return@rememberLauncherForActivityResult
        mainViewModel.exportLocalPlaylist(targetPlaylist, uri, targetFormat) { result ->
            result
                .onSuccess { exportResult ->
                    val skippedText = if (exportResult.skippedCount > 0) context.getString(R.string.playlist_export_skipped, exportResult.skippedCount) else ""
                    context.toast(context.getString(R.string.playlist_export_done, exportResult.exportedCount, skippedText))
                }
                .onFailure {
                    context.toast(context.getString(R.string.playlist_export_failed, it.message.orEmpty()))
                }
        }
    }

    val playlistBackdrop = rememberLayerBackdrop()
    val titlePinned by remember(activeListState) { derivedStateOf { activeListState.firstVisibleItemIndex > 0 } }
    val tint = if (playlist?.isFavorites == true) browseRed else androidx.compose.ui.graphics.Color(0xFF879CC1)
    val topColor = androidx.compose.ui.graphics.lerp(browsePaper, tint, .13f)
    val fields = listOf(
        DirectionalSortModeField(stringResource(R.string.pl_order), PlaylistSongSortMode.Custom, PlaylistSongSortMode.CustomDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_added_at), PlaylistSongSortMode.AddedAt, PlaylistSongSortMode.AddedAtDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_title), PlaylistSongSortMode.Title, PlaylistSongSortMode.TitleDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_file_name), PlaylistSongSortMode.FileName, PlaylistSongSortMode.FileNameDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_duration), PlaylistSongSortMode.DurationAsc, PlaylistSongSortMode.Duration),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_year), PlaylistSongSortMode.YearAsc, PlaylistSongSortMode.YearDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_date_added), PlaylistSongSortMode.DateAddedAsc, PlaylistSongSortMode.DateAdded),
        DirectionalSortModeField(stringResource(R.string.playlist_song_sort_date_modified), PlaylistSongSortMode.DateModifiedAsc, PlaylistSongSortMode.DateModified),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_play_count), PlaylistSongSortMode.PlayCountAsc, PlaylistSongSortMode.PlayCount)
    )
    fun rowKey(index: Int, song: Song): String =
        if (isRemoteReadOnly) "$index|${song.playlistIdentityKey()}" else song.playlistIdentityKey()

    fun play(index: Int = 0, shuffle: Boolean = false) {
        if (displayedSongs.isEmpty()) return
        if (playlist?.isFavorites == false && !isFiveStarPlaylist) {
            context.getSharedPreferences("playlist_history", 0).edit().putString("recent", playlist.id).apply()
        }
        val queue = if (offline) displayedSongs.map { track ->
            if (track.id in catalog.downloaded) track else catalog.localCopies[track.id] ?: track
        } else displayedSongs
        if (shuffle || sortMode == PlaylistSongSortMode.Random) {
            playerViewModel.setShuffledPlaylist(queue, index, resumeCategoryKey = sourceKey, preserveOrder = !shuffle)
        } else playerViewModel.setPlaylist(queue, index, resumeCategoryKey = sourceKey)
        if (openPlayerOnPlay) onNavigateToPlayer()
    }

    Column(Modifier.fillMaxSize().background(browsePaper)) {
        if (playlist == null) {
            RoundAction(EllaIcons.ChevronBackward, R.string.common_back, action = onBack)
            PlaylistDetailNotFoundState()
            return@Column
        }
        val writable = !isFiveStarPlaylist && !isRemoteReadOnly
        val editable = writable && !playlist.isFavorites
        val title = if (playlist.isFavorites) stringResource(R.string.playlist_favorites_default_name) else playlist.name
        if (selection.selectionMode) {
            PlaylistDetailTopBar(
                backdrop = playlistBackdrop,
                title = stringResource(R.string.library_selected_fraction, selection.selectedIds.size, displayedSongs.size),
                selectionMode = selection.selectionMode,
                showRemoveSelected = !isFiveStarPlaylist && !isRemoteReadOnly,
                showExport = !isFiveStarPlaylist,
                showRatingFilter = showRatingFilter,
                showFavoriteFilter = showFavoriteFilter,
                hasUnratedSongs = remember(songs, ratingRevision) {
                    songs.any { mainViewModel.getSongRating(it) <= 0 }
                },
                ratingFilter = ratingFilter,
                onRatingFilterChange = {
                    ratingFilter = it
                    HomeRatingFilterUiState.selection = it
                },
                onNavigationClick = {
                    if (selection.selectionMode) finishSelectionMode() else onBack()
                },
                onDownloadSelectedClick = {
                    downloadLibrarySongs(context, selectedDisplayedSongs()) {
                        mainViewModel.cacheSongsToLocal(it)
                    }
                },
                onBatchEditSelectedClick = {
                    val selected = selectedDisplayedSongs()
                    if (selected.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        batchEditSongs = selected
                    }
                },
                onPlayNextSelectedClick = {
                    val selected = selectedDisplayedSongs()
                    if (selected.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playerViewModel.playNext(selected)
                        context.toast(R.string.song_more_added_to_play_next)
                        finishSelectionMode()
                    }
                },
                onAddSelectedClick = {
                    val selected = selectedDisplayedSongs()
                    if (selected.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playlistPickerSongs = selected
                    }
                },
                onRemoveSelectedClick = {
                    val selected = selectedDisplayedSongs()
                    if (selected.isNotEmpty()) removeSelectedPlaylistSongs = selected
                },
                onSearchClick = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) searchQuery = ""
                },
                onExportClick = { showExportFormatSheet = true },
                onSelectionModeClick = {
                    selection.selectionMode = true
                    if (selection.selectedIds.isEmpty()) {
                        selection.rangeAnchorId = null
                        selection.rangeTargetId = null
                    }
                },

                onDoubleTapTitle = { scope.launch { activeListState.animateScrollToItem(0) } },
            )
        } else {
            Column(Modifier.background(if (titlePinned) browsePaper else topColor).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(49.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundAction(EllaIcons.ChevronBackward, R.string.common_back, action = onBack)
                    Label(if (titlePinned) title else "", 16f, browseInk, true,
                        Modifier.weight(1f).clickable { scope.launch { activeListState.animateScrollToItem(0) } })
                    if (showRatingFilter || showFavoriteFilter) RatingFilterMenu(ratingFilter, {
                        ratingFilter = it
                        HomeRatingFilterUiState.selection = it
                    }, showFavoriteFilter, showRatingFilter)
                    RoundAction(if (searchExpanded) EllaIcons.Close else EllaIcons.Search, R.string.common_search) {
                        searchExpanded = !searchExpanded
                        searchQuery = ""
                    }
                    if (writable) RoundAction(EllaIcons.Add, R.string.pl_add) { adding = true }
                    Box {
                        RoundAction(Icons.Default.MoreHoriz, R.string.browse_details) { menu = true }
                        if (menu) BrowsePopup({ menu = false }) {
                            if (displayedSongs.isNotEmpty()) {
                                MenuLine(stringResource(R.string.pl_select_sort), Icons.Default.CheckCircle) {
                                    selection.selectionMode = true
                                    menu = false
                                }
                                MenuLine(stringResource(R.string.song_more_play_next), Icons.Default.SkipNext) {
                                    playerViewModel.playNext(displayedSongs)
                                    context.toast(R.string.song_more_added_to_play_next)
                                    menu = false
                                }
                                MenuLine(stringResource(R.string.browse_queue), EllaIcons.Add) {
                                    playerViewModel.addToPlaylist(displayedSongs)
                                    context.toast(R.string.song_more_added_to_queue)
                                    menu = false
                                }
                                MenuLine(stringResource(R.string.song_more_add_to_playlist), EllaIcons.Playlist) {
                                    playlistPickerSongs = displayedSongs
                                    menu = false
                                }
                            }
                            if (isRemoteReadOnly) MenuLine(stringResource(R.string.pl_copy), Icons.Default.Smartphone) {
                                createPlaylistSongs = songs
                                menu = false
                            }
                            if (editable) MenuLine(stringResource(R.string.common_rename), Icons.Default.Edit) {
                                renaming = true
                                menu = false
                            }
                            if (!isFiveStarPlaylist) MenuLine(stringResource(R.string.playlist_export_title), Icons.Default.Share) {
                                showExportFormatSheet = true
                                menu = false
                            }
                            if (editable) MenuLine(stringResource(R.string.playlist_delete_title), Icons.Default.Delete) {
                                deleting = true
                                menu = false
                            }
                        }
                    }
                }
                if (searchExpanded) PlaylistSearch(searchQuery, R.string.playlist_search_songs_placeholder) { searchQuery = it }
            }
        }
        if (adding && writable) PlaylistAddTracks(mainViewModel, playlist) { adding = false }
        if (renaming && editable) CreatePlaylistDialog(onDismiss = { renaming = false },
            initialName = playlist.name, title = stringResource(R.string.common_rename), onCreate = { name ->
                mainViewModel.renamePlaylist(playlist.id, name) {
                    if (it) renaming = false else context.toast(R.string.playlist_name_exists)
                }
            })
        if (deleting && editable) ConfirmDangerDialog(show = true, title = stringResource(R.string.playlist_delete_title),
            message = stringResource(R.string.playlist_delete_message, playlist.name),
            confirmText = stringResource(R.string.common_delete), onDismiss = { deleting = false }, onConfirm = {
                deleting = false
                mainViewModel.deletePlaylist(playlist.id)
                onBack()
            })
        if (artistChoices.isNotEmpty()) EllaMiuixBottomSheet(show = true, enableNestedScroll = false,
            title = stringResource(R.string.song_more_select_artist), onDismissRequest = { artistChoices = emptyList() }) {
            ArtistPickerContent(artists = artistChoices, mainViewModel = mainViewModel, onArtistSelected = {
                artistChoices = emptyList()
                onNavigateToArtist(it)
            }, onDismiss = { artistChoices = emptyList() })
        }
        val activeQueue by playerViewModel.playlist.collectAsState()
        val matchesQueue = remember(source, activeQueue, displayedSongs, catalog, offline) {
            source == sourceKey && activeQueue.size == displayedSongs.size &&
                activeQueue.mapTo(hashSetOf()) { it.playlistIdentityKey() } == displayedSongs.mapTo(hashSetOf()) {
                    (if (offline && it.id !in catalog.downloaded) catalog.localCopies[it.id] ?: it else it).playlistIdentityKey()
                }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = activeListState,
                modifier = Modifier.fillMaxSize().ellaLayerBackdrop(playlistBackdrop).dragSelectList(activeListState, selection, remember(reorderableSongs) { reorderableSongs.map { it.playlistIdentityKey() } }, excludedEndWidth = 112.dp),
                contentPadding = PaddingValues(bottom = 150.dp)
            ) {
                item {
                    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(topColor, browsePaper)))
                        .padding(horizontal = 18.dp)) {
                        val plays = remember(songs, playCountBySongId) { songs.sumOf { playCountBySongId[it.id] ?: 0 } }
                        PlaylistOverview(mainViewModel, playlist, songs, plays)
                        if (displayedSongs.isNotEmpty()) PlayStrip(false, isPlaylistDownloaded, remoteCacheProgress.active,
                            play = { if (matchesQueue) playerViewModel.togglePlayPause() else play() },
                            shuffle = { play(shuffle = true) },
                            save = {
                                if (remoteCacheProgress.active) mainViewModel.cancelRemoteDownloads()
                                else if (!isPlaylistDownloaded) downloadLibrarySongs(context, playlistDownloadableSongs.filterNot {
                                    it.id in catalog.downloaded
                                }) { mainViewModel.cacheSongsToLocal(it) }
                            },
                            playing = playing.takeIf { matchesQueue },
                            showDownload = !offline && playlistDownloadableSongs.isNotEmpty())
                        else Spacer(Modifier.height(17.dp))
                    }
                }
                stickyHeader {
                    PlaylistTabs(ratingFilteredSongs.size, offlineSongs.size, offline, {
                        if (it != offline) {
                            finishSelectionMode()
                            offline = it
                            scope.launch { activeListState.scrollToItem(0) }
                        }
                    }) {
                        PlaylistOrdering(fields, sortMode) { mode ->
                            scope.launch {
                                mainViewModel.settingsManager.setPlaylistDetailSongSortIndex(mode.ordinal)
                                activeListState.scrollToItem(0)
                            }
                        }
                    }
                }
                if (displayedSongs.isEmpty()) item {
                    val message = when {
                        searchQuery.isNotBlank() || !ratingFilter.isUnfiltered() -> R.string.playlist_empty_song_search
                        offline -> R.string.pl_offline_empty
                        playlist.isFavorites -> R.string.pl_love
                        playlist.isFiveStarRating -> R.string.playlist_five_star_hint
                        else -> R.string.playlist_empty_songs
                    }
                    PlaylistBlank(message, if (writable && !offline && searchQuery.isBlank()) ({ adding = true }) else null, add = true)
                } else {
                    itemsIndexed(reorderableSongs, key = { index, song -> rowKey(index, song) }) { index, song ->
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = rowKey(index, song)
                        ) { isDragging ->
                            fun settleManualOrder() {
                                mainViewModel.reorderPlaylistSongs(
                                    playlist.id,
                                    manualOrder.map { it.playlistIdentityKey() }
                                )
                            }
                            val songKey = song.playlistIdentityKey()
                            val dragHandleModifier = Modifier
                                .draggableHandle(
                                    dragGestureDetector = ImmediateOrLongPressDragGestureDetector,
                                    onDragStarted = {
                                        pressedDragHandleSongKey = songKey
                                        draggedSongKey = songKey
                                    },
                                    onDragStopped = {
                                        draggedSongKey = null
                                        pressedDragHandleSongKey = null
                                        settleManualOrder()
                                    }
                                )
                            if (!selection.selectionMode) {
                                Box(Modifier.padding(end = if (showSongSideIndex) 13.dp else 0.dp)) {
                                    BrowseTrack(song, mainViewModel, catalog, activeKey == songKey || pairedKey == songKey,
                                        title = sortMode.songDisplaySpec().displayTitleFor(song),
                                        onCover = { onNavigateToAlbum(song.albumIdentityId()) },
                                        onCredit = {
                                            val artists = browseNames(song.artist).filter(String::isNotBlank)
                                            if (artists.size == 1) onNavigateToArtist(artists.first()) else artistChoices = artists
                                        },
                                        beforeMore = if (playlist.isFavorites) ({
                                            RoundAction(EllaIcons.FavoriteFill, R.string.common_unfavorite, browseRed, 35) {
                                                mainViewModel.removeSongFromPlaylist(playlist.id, songKey)
                                            }
                                        }) else null,
                                        onPlay = { play(index) },
                                        onLong = {
                                            selection.selectionMode = true
                                            selection.toggleSelection(songKey)
                                        },
                                        onMore = { actionSong = song })
                                }
                            } else {
                                val albumArtUri = remember(song.albumId) {
                                    song.albumId
                                        .takeIf { it > 0L }
                                        ?.let(mainViewModel::getAlbumArtUri)
                                }
                                SongItem(
                                    song = song,
                                    titleOverride = sortMode.songDisplaySpec().displayTitleFor(song),
                                    isCurrent = currentSong?.playlistIdentityKey() == song.playlistIdentityKey(),
                                    albumArtUri = albumArtUri,
                                    loadCoverArt = mainViewModel::getCoverArtBitmap,
                                    loadAudioInfo = mainViewModel::getAudioInfo,
                                    loadSongTagInfo = mainViewModel::getSongTagInfo,
                                    selectionMode = selection.selectionMode,
                                    selected = song.playlistIdentityKey() in selection.selectedIds,
                                    dragSelectedSongs = selectedSongsForDrag,
                                    isFavorite = song.playlistIdentityKey() in favoriteSongKeys,
                                    loadSongRating = mainViewModel::getSongRating,
                                    ratingRevision = ratingRevision,
                                    showPlayNextInLists = showPlayNextInLists,
                                    onClick = { selection.toggleSelection(songKey) },
                                    onLongClick = {
                                        if (pressedDragHandleSongKey == songKey) return@SongItem
                                        selection.selectionMode = true
                                        selection.selectedIds = selection.selectedIds + songKey
                                        selection.updateRangeAnchorsForManualSelection(songKey, selectedNow = true)
                                    },
                                    onPlayNext = { playerViewModel.playNext(song) },
                                    onRemove = if (
                                        playlist.isFiveStarRating ||
                                        isRemoteReadOnly ||
                                        !showRemoveFromPlaylistButton
                                    ) null else {
                                        {
                                            removeFromPlaylistSong = song
                                        }
                                    },
                                    onMore = { actionSong = song },
                                    leadingLabel = (manualOrder.indexOfFirst {
                                        it.playlistIdentityKey() == song.playlistIdentityKey()
                                    } + 1).toString(),
                                    leadingLabelBeforeCover = true,
                                    trailingContent = if (reorderHandlesVisible) {
                                        {
                                            PlaylistDetailReorderHandle(
                                                isDragging = isDragging,
                                                draggedSelectionCount = draggedSelectionKeys
                                                    .size
                                                    .takeIf { isDragging && song.playlistIdentityKey() == draggedSongKey && it > 1 },
                                                modifier = Modifier
                                                    .then(dragHandleModifier)
                                            )
                                        }
                                    } else null,
                                    showTrailingContentInSelectionMode = reorderHandlesVisible,
                                    modifier = Modifier.padding(end = 0.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (showSongSideIndex && songFastIndexData.isNotEmpty()) {
                FastIndexBar(
                    letters = songFastIndexData.map { it.first },
                    reverse = sortMode == PlaylistSongSortMode.TitleDesc ||
                        sortMode == PlaylistSongSortMode.FileNameDesc,
                    onLetterClick = { letter ->
                        songFastIndexData.firstOrNull { it.first == letter }?.second?.let { itemIndex ->
                            scope.launch { activeListState.scrollToItem(itemIndex) }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = 53.dp)
                )
            } else if (showScrollIndicator) {
                LazyListScrollIndicator(
                    state = activeListState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(top = 53.dp)
                )
            }

            LocateCurrentSongFloatingButton(
                listState = activeListState,
                currentItemIndex = if (selection.selectionMode) -1 else currentSongItemIndex,
                locateRequest = locateCurrentSongRequest,
                additionalTopClearance = 53.dp,
                topClearanceReady = true,
                modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = LibraryFloatingControlsEndPadding, bottom = LibraryFloatingControlsBottomPadding)
            )

            FloatingSelectionControls(
                visible = selection.selectionMode && displayedSongs.isNotEmpty(),
                rangeEnabled = rangeSelectionAvailable,
                allSelected = displayedSongs.isNotEmpty() && selectedVisibleSongCount == displayedSongs.size,
                onRangeSelect = { selection.applyRangeSelection(displayedSongs.map { it.playlistIdentityKey() }, displayedSongIndexByKey) },
                onSelectAll = { selection.toggleSelectAll(displayedSongs.map { it.playlistIdentityKey() }) },
                onInvertSelection = { selection.invertSelection(displayedSongs.map { it.playlistIdentityKey() }) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = LibraryFloatingControlsEndPadding, bottom = LibraryFloatingControlsBottomPadding)
            )

            SongMoreActionHost(
                actionSong = actionSong,
                mainViewModel = mainViewModel,
                playerViewModel = playerViewModel,
                onDismissAction = { actionSong = null },
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onSongRemovedFromPlaylist = if (
                    playlist.isFiveStarRating ||
                    isRemoteReadOnly
                ) null else {
                    { song -> removeFromPlaylistSong = song }
                }
            )

            removeFromPlaylistSong?.let { song ->
                ConfirmDangerDialog(
                    show = true,
                    title = stringResource(R.string.playlist_remove_song_title),
                    message = stringResource(R.string.playlist_remove_song_message, playlist.name, song.title.ifBlank { song.fileName.ifBlank { stringResource(R.string.common_this_song) } }),
                    confirmText = stringResource(R.string.common_remove),
                    onDismiss = { removeFromPlaylistSong = null },
                    onConfirm = {
                        mainViewModel.removeSongFromPlaylist(playlist.id, song.playlistIdentityKey())
                        removeFromPlaylistSong = null
                    }
                )
            }

            if (removeSelectedPlaylistSongs.isNotEmpty()) {
                ConfirmDangerDialog(
                    show = true,
                    title = stringResource(R.string.playlist_remove_selected_title),
                    message = stringResource(R.string.playlist_remove_selected_message, removeSelectedPlaylistSongs.size),
                    confirmText = stringResource(R.string.common_remove),
                    onDismiss = { removeSelectedPlaylistSongs = emptyList() },
                    onConfirm = {
                        mainViewModel.removeSongsFromPlaylist(
                            playlist.id,
                            removeSelectedPlaylistSongs.mapTo(mutableSetOf()) { it.playlistIdentityKey() }
                        )
                        removeSelectedPlaylistSongs = emptyList()
                        finishSelectionMode()
                    }
                )
            }

            com.ella.music.ui.category.SongBatchEditSheetHost(batchEditSongs, mainViewModel) { batchEditSongs = null }
            playlistPickerSongs?.let { songsToAdd ->
                EllaMiuixBottomSheet(
                    show = true,
                    enableNestedScroll = false,
                    title = stringResource(R.string.song_more_add_to_playlist_title),
                    onDismissRequest = { playlistPickerSongs = null }
                ) {
                    AddToPlaylistSheet(
                        playlists = playlists
                            .sortedWith(compareByDescending<UserPlaylist> { it.id == FAVORITES_PLAYLIST_ID }.thenByDescending { it.createdAt }),
                        songsToAdd = songsToAdd,
                        songCount = songsToAdd.size,
                        onDismiss = { playlistPickerSongs = null },
                        onCreatePlaylist = {
                            createPlaylistSongs = songsToAdd
                            playlistPickerSongs = null
                        },
                        onPlaylistsConfirm = { selectedPlaylists, appendToEnd ->
                            selectedPlaylists.forEach { targetPlaylist ->
                                mainViewModel.addSongsToPlaylist(targetPlaylist.id, songsToAdd, appendToEnd)
                            }
                            context.toast(context.getString(R.string.player_added_to_playlists, selectedPlaylists.size))
                            playlistPickerSongs = null
                            finishSelectionMode()
                        }
                    )
                }
            }

            createPlaylistSongs?.let { songsToAdd ->
                CreatePlaylistAndAddSheet(
                    onDismiss = { createPlaylistSongs = null },
                    onCreate = { name ->
                        mainViewModel.createPlaylistOrShowDuplicateToast(context, name) { targetPlaylist ->
                            mainViewModel.addSongsToPlaylist(targetPlaylist.id, songsToAdd)
                            context.toast(context.getString(R.string.player_added_to_playlist_named, targetPlaylist.name))
                            createPlaylistSongs = null
                            finishSelectionMode()
                        }
                    }
                )
            }
        }
    }

    if (showExportFormatSheet && playlist != null) {
        ExportPlaylistFormatSheet(
            onDismiss = { showExportFormatSheet = false },
            onFormatSelected = { format ->
                val extension = when (format) {
                    PlaylistExportFormat.PlainText -> "txt"
                    PlaylistExportFormat.M3u8 -> "m3u8"
                    PlaylistExportFormat.M3u -> "m3u"
                }
                showExportFormatSheet = false
                val fileName = "${playlist.name.safePlaylistFileName()}.$extension"
                when (format) {
                    PlaylistExportFormat.PlainText -> txtExportLauncher.launch(fileName)
                    PlaylistExportFormat.M3u8,
                    PlaylistExportFormat.M3u -> {
                        pendingM3uExportFormat = format
                        m3uExportLauncher.launch(fileName)
                    }
                }
            }
        )
    }
}
