@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import com.ella.music.data.model.albumIdentityId
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.home.*
import com.ella.music.ui.components.dragSelectList
import com.ella.music.ui.components.dragSelectGrid

import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.model.FIVE_STAR_PLAYLIST_ID
import com.ella.music.data.model.FAVORITES_PLAYLIST_ID
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.playbackSourcesForSongs
import com.ella.music.data.PlaylistExportFormat
import com.ella.music.data.PlaylistImportMode
import com.ella.music.ui.LibrarySortUiState
import com.ella.music.ui.components.AddToPlaylistSheet
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.CreatePlaylistAndAddSheet
import com.ella.music.ui.components.EllaCenteredLoadingIndicator
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.ui.components.FastIndexBar
import com.ella.music.ui.components.FloatingSelectionControls
import com.ella.music.ui.components.LazyListScrollIndicator
import com.ella.music.ui.components.rememberSearchListState
import com.ella.music.ui.components.rememberSettledActiveListState
import com.ella.music.ui.components.SideIndexListEndPadding
import com.ella.music.ui.components.ScrollIndicatorListEndPadding
import com.ella.music.ui.components.DirectionalSortModeField
import com.ella.music.ui.components.directionalSortModeDropdownItems
import com.ella.music.ui.components.createPlaylistOrShowDuplicateToast
import com.ella.music.ui.components.rememberLibrarySelectionState
import com.ella.music.ui.components.requestPinnedEllaShortcut
import com.ella.music.ui.components.shareLocalSongs
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.components.toFastIndexSection
import com.ella.music.ui.listmodel.musicSortKey
import com.ella.music.ui.navigation.Screen
import com.ella.music.ui.settings.findComponentActivity
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.components.rememberEllaReorderableLazyListState
import com.ella.music.ui.components.toast

@Composable
fun PlaylistScreen(
    mainViewModel: MainViewModel,
    playerViewModel: com.ella.music.viewmodel.PlayerViewModel,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onPlaylistClick: (String) -> Unit
) {
    val context = LocalContext.current
    val playlists by mainViewModel.playlists.collectAsState()
    var addTarget by remember { mutableStateOf<UserPlaylist?>(null) }
    val history = remember { context.getSharedPreferences("playlist_history", 0) }
    val playbackSource by playerViewModel.playbackSourceKey.collectAsState()
    val activePlaylist = playbackSource?.takeIf { it.startsWith("playlist:") }?.removePrefix("playlist:")
    val recentId = activePlaylist?.takeUnless { it == FAVORITES_PLAYLIST_ID || it == FIVE_STAR_PLAYLIST_ID }
        ?: history.getString("recent", null)
    val neteaseLibrary = false
    val librarySongs by mainViewModel.songs.collectAsState()
    val playbackStats by mainViewModel.playbackStats.collectAsState()
    val libraryCacheLoaded by mainViewModel.libraryCacheLoaded.collectAsState()
    val ratingRevision by mainViewModel.ratingRevision.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val persistedPlaylistSortIndex by mainViewModel.settingsManager.playlistListSortIndex.collectAsState(initial = LibrarySortUiState.playlistListSortIndex)
    val playlistCustomOrderIds by mainViewModel.settingsManager.playlistCustomOrder.collectAsState(
        initial = LibrarySortUiState.playlistCustomOrderIds
    )
    val specialPlaylistEntriesVisible by mainViewModel.settingsManager.playlistSpecialEntriesVisible.collectAsState(initial = false)
    val playlistSortIndex = LibrarySortUiState.pendingPlaylistListSortIndex ?: persistedPlaylistSortIndex
    val playlistSortMode = PlaylistSortMode.entries.getOrElse(playlistSortIndex) { PlaylistSortMode.UpdatedAt }
    LaunchedEffect(playlistSortIndex) {
        LibrarySortUiState.playlistListSortIndex = playlistSortIndex
    }
    LaunchedEffect(persistedPlaylistSortIndex) {
        if (LibrarySortUiState.pendingPlaylistListSortIndex == persistedPlaylistSortIndex) {
            LibrarySortUiState.pendingPlaylistListSortIndex = null
        }
    }
    LaunchedEffect(playlistCustomOrderIds) {
        LibrarySortUiState.playlistCustomOrderIds = playlistCustomOrderIds
    }
    var pendingImportUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showImportModeSheet by remember { mutableStateOf(false) }
    var playlistPendingDelete by remember { mutableStateOf<UserPlaylist?>(null) }
    var playlistsPendingDelete by remember { mutableStateOf<List<UserPlaylist>>(emptyList()) }
    val selection = rememberLibrarySelectionState<String>()
    var draggedPlaylistId by remember { mutableStateOf<String?>(null) }
    var pressedDragHandlePlaylistId by remember { mutableStateOf<String?>(null) }
    var showExportAllFormatSheet by remember { mutableStateOf(false) }
    var pendingExportAllFormat by remember { mutableStateOf<PlaylistExportFormat?>(null) }
    var playlistMenuTarget by remember { mutableStateOf<UserPlaylist?>(null) }
    var playlistToRename by remember { mutableStateOf<UserPlaylist?>(null) }
    var playlistPickerSongs by remember { mutableStateOf<List<com.ella.music.data.model.Song>?>(null) }
    var createPlaylistSongs by remember { mutableStateOf<List<com.ella.music.data.model.Song>?>(null) }
    var playlistsToExport by remember { mutableStateOf<List<UserPlaylist>>(emptyList()) }
    var showExportFormatSheet by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<PlaylistExportFormat?>(null) }
    val listState = rememberLazyListState()
    // #777: expanded search gets its own scroll container — a "search page" inside
    // the screen — so result scrolling can never overwrite the page position.
    val searchListState = rememberSearchListState(searchExpanded, searchQuery)
    val scope = rememberCoroutineScope()
    val saveScope = context.findComponentActivity()?.lifecycleScope ?: scope
    val favorites = playlists.firstOrNull { it.id == FAVORITES_PLAYLIST_ID }
    val playCountBySongId = remember(playbackStats) {
        playbackStats.associate { it.songId to it.playCount }
    }
    val storedCustomPlaylists = remember(playlists) {
        playlists.filterNot { it.id == FAVORITES_PLAYLIST_ID || it.id == FIVE_STAR_PLAYLIST_ID }
    }
    val orderedCustomPlaylists = remember(storedCustomPlaylists, playlistCustomOrderIds) {
        storedCustomPlaylists.applyPlaylistCustomOrder(playlistCustomOrderIds)
    }
    // Keep the drag result locally until its exact order is observed from persistence. Recreating
    // this state for every store/DataStore emission can otherwise restore an earlier drag while a
    // second drag of the same playlist is in progress.
    var manualCustomPlaylists by remember { mutableStateOf(orderedCustomPlaylists) }
    var manualCustomOrderDirty by remember { mutableStateOf(false) }
    LaunchedEffect(orderedCustomPlaylists) {
        val persistedIds = orderedCustomPlaylists.map(UserPlaylist::id)
        if (
            shouldApplyPersistedPlaylistOrder(
                localOrderDirty = manualCustomOrderDirty,
                persistedIds = persistedIds,
                localIds = manualCustomPlaylists.map(UserPlaylist::id)
            )
        ) {
            manualCustomPlaylists = orderedCustomPlaylists
            manualCustomOrderDirty = false
        }
    }
    val customPlaylists = remember(
        storedCustomPlaylists,
        orderedCustomPlaylists,
        playlistSortMode,
        playCountBySongId
    ) {
        when (playlistSortMode) {
            PlaylistSortMode.Custom -> orderedCustomPlaylists
            PlaylistSortMode.CustomDesc -> orderedCustomPlaylists.asReversed()
            else -> storedCustomPlaylists.sortedForPlaylistList(playlistSortMode, playCountBySongId)
        }
    }
    val reorderEnabled = selection.selectionMode &&
        playlistSortMode == PlaylistSortMode.Custom &&
        searchQuery.isBlank()
    val customPlaylistsSource = when {
        reorderEnabled || (manualCustomOrderDirty && playlistSortMode == PlaylistSortMode.Custom) -> manualCustomPlaylists
        manualCustomOrderDirty && playlistSortMode == PlaylistSortMode.CustomDesc -> manualCustomPlaylists.asReversed()
        else -> customPlaylists
    }
    val displayedCustomPlaylists = remember(customPlaylistsSource, searchQuery) {
        val query = searchQuery.trim()
        (if (query.isBlank()) customPlaylistsSource else customPlaylistsSource.filter { it.matchesPlaylistSearch(query) }).sortedBy { it.isRemote }
    }
    val activeListState = rememberSettledActiveListState(searchExpanded, searchListState, listState, displayedCustomPlaylists.size)
    val draggedSelectionIds = remember(draggedPlaylistId, selection.selectedIds, displayedCustomPlaylists) {
        val draggedId = draggedPlaylistId
        if (draggedId == null || draggedId !in selection.selectedIds) {
            emptySet()
        } else {
            displayedCustomPlaylists
                .filter { it.id in selection.selectedIds && !it.isRemote }
                .mapTo(mutableSetOf()) { it.id }
        }
    }
    // During a multi-selection drag, keep only the actively dragged playlist in the lazy list.
    // This gives the selection one physical drag target while the full list remains the source of
    // truth for the block-move policy below.
    val reorderablePlaylists = remember(displayedCustomPlaylists, draggedPlaylistId, draggedSelectionIds) {
        if (draggedSelectionIds.size <= 1) {
            displayedCustomPlaylists
        } else {
            displayedCustomPlaylists.filter { playlist ->
                playlist.id == draggedPlaylistId || playlist.id !in draggedSelectionIds
            }
        }
    }
    // Resolving each playlist rebuilt the full library index on every drag move. Resolve once
    // for the stored data, off the UI thread; changing only the visible order reuses that result.
    val playlistSongsById by com.ella.music.ui.components.rememberBackgroundBrowseCalculation(
        emptyMap<String, List<com.ella.music.data.model.Song>>(), playlists, librarySongs
    ) { mainViewModel.playlistSongsById(playlists) }
    val randomPlaylistSongs = remember(storedCustomPlaylists, searchQuery, playlistSongsById) {
        storedCustomPlaylists
            .filter { searchQuery.isBlank() || it.matchesPlaylistSearch(searchQuery.trim()) }
            .flatMap { playlistSongsById[it.id].orEmpty() }
            .distinctBy { it.id }
    }
    val recent = displayedCustomPlaylists.firstOrNull { it.id == recentId && it.songs.isNotEmpty() }
    val personalCount = displayedCustomPlaylists.count { !it.isRemote }
    fun playList(list: UserPlaylist) {
        val tracks = playlistSongsById[list.id].orEmpty()
        if (tracks.isEmpty()) return
        if (!list.isFavorites) history.edit().putString("recent", list.id).apply()
        playerViewModel.setPlaylist(tracks, 0, resumeCategoryKey = CategoryResumeKeys.playlist(list.id))
    }
    val playlistIndexLettersById by com.ella.music.ui.components.rememberBackgroundBrowseCalculation(
        emptyMap<String, String>(), playlists
    ) { playlists.associate { it.id to it.name.musicSortKey().toFastIndexSection() } }
    val showFavorites = remember(favorites, searchQuery, specialPlaylistEntriesVisible) {
            favorites != null &&
            (searchQuery.isBlank() || favorites.matchesPlaylistSearch(searchQuery.trim()))
    }
    val fiveStarName = stringResource(R.string.playlist_five_star_name)
    val showFiveStar = remember(searchQuery, fiveStarName, specialPlaylistEntriesVisible, neteaseLibrary) {
        !neteaseLibrary && specialPlaylistEntriesVisible &&
            (searchQuery.isBlank() || fiveStarName.contains(searchQuery.trim(), ignoreCase = true))
    }
    val fiveStarSongs by produceState(initialValue = emptyList(), librarySongs, ratingRevision) {
        value = mainViewModel.getFiveStarSongs()
    }
    val fiveStarCoverModel = remember(fiveStarSongs) {
        fiveStarSongs.firstOrNull().playlistCoverModel()
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        pendingImportUris = uris
        showImportModeSheet = true
    }
    val exportAllFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val format = pendingExportAllFormat
        pendingExportAllFormat = null
        if (uri == null || format == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        mainViewModel.exportLocalPlaylists(storedCustomPlaylists, uri, format) { result ->
            result
                .onSuccess { exportResult ->
                    context.toast(context.getString(
                            R.string.playlist_export_all_done,
                            exportResult.exportedPlaylists,
                            exportResult.exportedSongs
                        ))
                }
                .onFailure {
                    context.toast(context.getString(R.string.playlist_export_failed, it.message.orEmpty()))
                }
        }
    }
    val exportPlaylistFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val format = pendingExportFormat
        val exportTargets = playlistsToExport
        pendingExportFormat = null
        playlistsToExport = emptyList()
        if (uri == null || format == null || exportTargets.isEmpty()) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        mainViewModel.exportLocalPlaylists(exportTargets, uri, format) { result ->
            result
                .onSuccess { exportResult ->
                    context.toast(context.getString(
                            R.string.playlist_export_all_done,
                            exportResult.exportedPlaylists,
                            exportResult.exportedSongs
                        ))
                }
                .onFailure {
                    context.toast(context.getString(R.string.playlist_export_failed, it.message.orEmpty()))
                }
        }
    }
    fun importPendingPlaylists(mode: PlaylistImportMode) {
        val uris = pendingImportUris
        if (uris.isEmpty()) return
        showImportModeSheet = false
        pendingImportUris = emptyList()
        mainViewModel.importLocalPlaylists(uris, mode) { result ->
            result
                .onSuccess { importResult ->
                    val message = if (importResult.importedCount == 0) {
                        context.getString(R.string.playlist_import_none)
                    } else {
                        val missingText = if (importResult.missingCount > 0) {
                            context.getString(
                                R.string.playlist_import_missing_paths,
                                importResult.missingCount
                            )
                        } else ""
                        val duplicateText = if (importResult.duplicateCount > 0) {
                            context.getString(
                                R.string.playlist_import_duplicates,
                                importResult.duplicateCount
                            )
                        } else ""
                        val playlistText = if (importResult.importedPlaylists > 1) {
                            context.getString(
                                R.string.playlist_import_playlist_prefix,
                                importResult.importedPlaylists
                            )
                        } else ""
                        context.getString(
                            R.string.playlist_import_result,
                            playlistText,
                            importResult.importedCount,
                            importResult.matchedCount,
                            missingText,
                            duplicateText
                        )
                    }
                    context.toast(message)
                }
                .onFailure {
                    context.toast(context.getString(
                            R.string.playlist_import_failed,
                            it.message.orEmpty()
                        ))
                }
        }
    }
    fun finishSelectionMode() {
        selection.finishSelectionMode()
        draggedPlaylistId = null
    }
    fun togglePlaylistSelection(playlist: UserPlaylist) {
        if (playlist.isRemote) return
        selection.toggleSelection(playlist.id)
    }
    fun selectedPlaylists(): List<UserPlaylist> =
        displayedCustomPlaylists.filter { !it.isRemote && it.id in selection.selectedIds }
    fun selectedPlaylistSongs(): List<com.ella.music.data.model.Song> =
        selectedPlaylists()
            .flatMap { mainViewModel.playlistSongs(it) }
            .distinctBy { it.id }
    fun selectedPlaylistSongSources(): Map<String, String> =
        playbackSourcesForSongs(
            selectedPlaylists().map { playlist ->
                CategoryResumeKeys.playlist(playlist.id) to mainViewModel.playlistSongs(playlist)
            }
        )
    fun visiblePlaylistSongSources(): Map<String, String> =
        playbackSourcesForSongs(
            displayedCustomPlaylists.map { playlist ->
                CategoryResumeKeys.playlist(playlist.id) to mainViewModel.playlistSongs(playlist)
            }
        )
    val playlistIndexById = remember(displayedCustomPlaylists) {
        buildMap {
            displayedCustomPlaylists.forEachIndexed { index, playlist -> put(playlist.id, index) }
        }
    }
    val selectedVisiblePlaylistCount = remember(selection.selectedIds, displayedCustomPlaylists) {
        displayedCustomPlaylists.count { it.id in selection.selectedIds }
    }
    val playlistRangeSelectionAvailable = remember(
        playlistIndexById,
        selection.selectedIds,
        selection.rangeAnchorId,
        selection.rangeTargetId
    ) {
        selection.isRangeSelectionAvailable(playlistIndexById)
    }
    fun applyPlaylistRangeSelection() {
        val anchor = selection.rangeAnchorId ?: return
        val target = selection.rangeTargetId ?: return
        val anchorIndex = playlistIndexById[anchor] ?: return
        val targetIndex = playlistIndexById[target] ?: return
        if (anchorIndex == targetIndex) return
        val bounds = if (anchorIndex < targetIndex) anchorIndex..targetIndex else targetIndex..anchorIndex
        val rangeIds = bounds
            .map { displayedCustomPlaylists[it] }
            .filterNot { it.isRemote }
            .map { it.id }
        // Preserve manual selection order, but make the selected range follow the visible list
        // order so pinning B..E after tapping B and E is deterministic.
        selection.selectedIds = (selection.selectedIds - rangeIds.toSet()) + rangeIds
        // A range action completes the current anchor/target gesture. The next two taps must
        // start a fresh range instead of extending the previous one (#246).
        selection.rangeAnchorId = null
        selection.rangeTargetId = null
    }
    fun persistManualPlaylistOrder() {
        mainViewModel.reorderPlaylists(manualCustomPlaylists.map(UserPlaylist::id))
    }
    fun applyManualPlaylistOrder(ids: List<String>) {
        manualCustomPlaylists = storedCustomPlaylists.applyPlaylistCustomOrder(ids)
        manualCustomOrderDirty = true
        mainViewModel.reorderPlaylists(ids)
    }
    val playlistListHeaderCount = (if (showFavorites) 1 else 0) + (if (showFiveStar) 1 else 0) + 1
    val reorderableLazyListState = rememberEllaReorderableLazyListState(
        lazyListState = activeListState,
        onMove = { from, to ->
            if (!reorderEnabled) return@rememberEllaReorderableLazyListState
            val fromIndex = from.index - playlistListHeaderCount
            val toIndex = to.index - playlistListHeaderCount
            val fromPlaylist = reorderablePlaylists.getOrNull(fromIndex) ?: return@rememberEllaReorderableLazyListState
            val toPlaylist = reorderablePlaylists.getOrNull(toIndex) ?: return@rememberEllaReorderableLazyListState
            if (toPlaylist.isRemote || fromPlaylist.isRemote) return@rememberEllaReorderableLazyListState
            val sourceIndex = manualCustomPlaylists.indexOfFirst { it.id == fromPlaylist.id }
            val targetIndex = manualCustomPlaylists.indexOfFirst { it.id == toPlaylist.id }
            if (sourceIndex !in manualCustomPlaylists.indices || targetIndex !in manualCustomPlaylists.indices) {
                return@rememberEllaReorderableLazyListState
            }
            manualCustomPlaylists = manualCustomPlaylists.moveSelectedItemsAsBlock(
                from = sourceIndex,
                to = targetIndex,
                selectedKeys = selection.selectedIds,
                keyOf = UserPlaylist::id
            )
            manualCustomOrderDirty = true
        }
    )

    BackHandler(enabled = selection.selectionMode || menuExpanded || searchExpanded) {
        when {
            selection.selectionMode -> finishSelectionMode()
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            menuExpanded -> menuExpanded = false
        }
    }
    LaunchedEffect(selection.selectionMode, displayedCustomPlaylists) {
        if (!selection.selectionMode) return@LaunchedEffect
        val visibleIds = displayedCustomPlaylists.mapTo(mutableSetOf()) { it.id }
        selection.selectedIds = selection.selectedIds.filterTo(mutableSetOf()) { it in visibleIds }
        if (selection.rangeAnchorId !in visibleIds) selection.rangeAnchorId = null
        if (selection.rangeTargetId !in visibleIds) selection.rangeTargetId = null
    }

    val playlistBackdrop = rememberLayerBackdrop()

    fun importFiles() {
        importLauncher.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl",
            "text/plain", "application/octet-stream", "*/*"))
    }
    val orderFields = listOf(
        DirectionalSortModeField(stringResource(R.string.playlist_sort_custom), PlaylistSortMode.Custom, PlaylistSortMode.CustomDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_updated_at), PlaylistSortMode.UpdatedAtAsc, PlaylistSortMode.UpdatedAt),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_created_at), PlaylistSortMode.CreatedAtAsc, PlaylistSortMode.CreatedAt),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_name), PlaylistSortMode.Name, PlaylistSortMode.NameDesc),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_song_count), PlaylistSortMode.SongCountAsc, PlaylistSortMode.SongCount),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_duration), PlaylistSortMode.DurationAsc, PlaylistSortMode.Duration),
        DirectionalSortModeField(stringResource(R.string.playlist_sort_play_count), PlaylistSortMode.PlayCountAsc, PlaylistSortMode.PlayCount)
    )
    fun orderBy(mode: PlaylistSortMode) {
        LibrarySortUiState.pendingPlaylistListSortIndex = mode.ordinal
        LibrarySortUiState.playlistListSortIndex = mode.ordinal
        saveScope.launch { mainViewModel.settingsManager.setPlaylistListSortIndex(mode.ordinal) }
        scope.launch { activeListState.scrollToItem(0) }
    }
    Column(Modifier.fillMaxSize().background(browsePaper)) {
        if (!selection.selectionMode) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 9.dp).height(68.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (showBackButton) RoundAction(EllaIcons.ChevronBackward, R.string.common_back, action = onBack)
                Column(Modifier.weight(1f).clickable { scope.launch { activeListState.animateScrollToItem(0) } }) {
                    Label(stringResource(R.string.playlist_title), 22f, browseInk, true)
                    Label(stringResource(R.string.pl_count, displayedCustomPlaylists.size), 12f)
                }
                RoundAction(if (searchExpanded) EllaIcons.Close else EllaIcons.Search, R.string.common_search) {
                    searchExpanded = !searchExpanded
                    searchQuery = ""
                }
                RoundAction(EllaIcons.Add, R.string.playlist_create_title) { showCreateDialog = true }
                Box {
                    RoundAction(Icons.Default.MoreHoriz, R.string.browse_details) { menuExpanded = true }
                    if (menuExpanded) BrowsePopup({ menuExpanded = false }) {
                        if (personalCount > 0) MenuLine(stringResource(R.string.pl_select_sort), Icons.Default.CheckCircle) {
                            menuExpanded = false
                            selection.selectionMode = true
                        }
                        if (randomPlaylistSongs.isNotEmpty()) MenuLine(stringResource(R.string.pl_shuffle), Icons.Default.Shuffle) {
                            menuExpanded = false
                            playerViewModel.setShuffledPlaylist(randomPlaylistSongs, 0, songSources = visiblePlaylistSongSources())
                        }
                        MenuLine(stringResource(R.string.playlist_import_title), EllaIcons.Download) {
                            menuExpanded = false
                            importFiles()
                        }
                        MenuLine(stringResource(R.string.playlist_export_all_title), Icons.Default.Share) {
                            menuExpanded = false
                            showExportAllFormatSheet = true
                        }
                    }
                }
            }
            if (searchExpanded) PlaylistSearch(searchQuery, R.string.playlist_search_placeholder) { searchQuery = it }
        }
        if (selection.selectionMode) {
            PlaylistScreenTopBar(
                backdrop = playlistBackdrop,
                onlineReadOnly = neteaseLibrary,
                selectionMode = selection.selectionMode,
                selectedCount = selection.selectedIds.size,
                totalCount = displayedCustomPlaylists.size,
                showBackButton = showBackButton,
                sortItems = directionalSortModeDropdownItems(orderFields, playlistSortMode, ::orderBy),
                onBackClick = { if (selection.selectionMode) finishSelectionMode() else onBack() },
                onPinSelectedClick = {
                    val keys = selection.selectedIdsInSelectionOrder()
                    if (keys.isNotEmpty()) {
                        val orderedIds = keys + storedCustomPlaylists
                            .map(UserPlaylist::id)
                            .filterNot { it in keys }
                        applyManualPlaylistOrder(orderedIds)
                        finishSelectionMode()
                    }
                },
                onExportSelectedClick = {
                    val targets = selectedPlaylists()
                    if (targets.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playlistsToExport = targets
                        showExportFormatSheet = true
                    }
                },
                onPlayNextSelectedClick = {
                    val selectedSongs = selectedPlaylistSongs()
                    if (selectedSongs.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playerViewModel.playNext(selectedSongs, selectedPlaylistSongSources())
                        context.toast(R.string.song_more_added_to_play_next)
                        finishSelectionMode()
                    }
                },
                onAddSelectedToQueueClick = {
                    val selectedSongs = selectedPlaylistSongs()
                    if (selectedSongs.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playerViewModel.addToPlaylist(selectedSongs, selectedPlaylistSongSources())
                        context.toast(R.string.song_more_added_to_queue)
                        finishSelectionMode()
                    }
                },
                onAddSelectedToPlaylistClick = {
                    val selectedSongs = selectedPlaylistSongs()
                    if (selectedSongs.isEmpty()) {
                        context.toast(R.string.library_select_songs_first)
                    } else {
                        playlistPickerSongs = selectedSongs
                    }
                },
                onDeleteSelectedClick = {
                    val targets = storedCustomPlaylists.filter { it.id in selection.selectedIds }
                    if (targets.isNotEmpty()) playlistsPendingDelete = targets
                },
                onSearchClick = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) searchQuery = ""
                },
                onImportClick = ::importFiles,
                onExportAllClick = { showExportAllFormatSheet = true },
                onDoubleTapTitle = { scope.launch { activeListState.animateScrollToItem(0) } },
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            val playlistFastIndexLetters = remember(reorderablePlaylists, playlistIndexLettersById) {
                reorderablePlaylists.map { playlistIndexLettersById[it.id] ?: "#" }
            }
            val playlistFastIndexTargets = remember(playlistFastIndexLetters, playlistListHeaderCount) {
                buildMap {
                    playlistFastIndexLetters.forEachIndexed { index, letter ->
                        putIfAbsent(letter, index + playlistListHeaderCount)
                    }
                }
            }
            val showPlaylistSideIndex = reorderablePlaylists.size > 30
            LazyColumn(
                state = activeListState,
                modifier = Modifier.fillMaxSize().ellaLayerBackdrop(playlistBackdrop).dragSelectList(activeListState, selection, remember(reorderablePlaylists) { reorderablePlaylists.filterNot { it.isRemote }.map { it.id } }, excludedEndWidth = 112.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = when {
                        !showPlaylistSideIndex -> 12.dp
                        playlistSortMode == PlaylistSortMode.Name -> SideIndexListEndPadding
                        else -> ScrollIndicatorListEndPadding
                    },
                    top = 8.dp,
                    bottom = 8.dp
                )
            ) {
                if (favorites != null && showFavorites) item(key = favorites.id) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOfNotNull(favorites, recent).forEach { list ->
                            PlaylistSpotlight(mainViewModel, list, playlistSongsById[list.id].orEmpty(),
                                Modifier.weight(1f).height(126.dp), { onPlaylistClick(list.id) }, { playList(list) })
                        }
                    }
                }
                if (showFiveStar) item(key = FIVE_STAR_PLAYLIST_ID) {
                    PlaylistRow(
                        playlist = UserPlaylist(
                            id = FIVE_STAR_PLAYLIST_ID,
                            name = stringResource(R.string.playlist_five_star_name),
                            createdAt = 0L,
                            updatedAt = 0L
                        ),
                        coverModel = fiveStarCoverModel,
                        countOverride = fiveStarSongs.size,
                        durationOverride = fiveStarSongs.sumOf { it.duration },
                        accent = true,
                        onClick = { onPlaylistClick(FIVE_STAR_PLAYLIST_ID) }
                    )
                }

                item {
                    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 9.dp).height(52.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Label(stringResource(R.string.pl_mine), 18f, browseInk, true)
                        Label(personalCount.toString(), 13f, modifier = Modifier.padding(start = 6.dp))
                        Spacer(Modifier.weight(1f))
                        PlaylistOrdering(orderFields, playlistSortMode, ::orderBy)
                    }
                }
                if (reorderablePlaylists.isEmpty() && librarySongs.isEmpty() && !libraryCacheLoaded) {
                    item { EllaCenteredLoadingIndicator(Modifier.fillParentMaxSize()) }
                } else if (reorderablePlaylists.isEmpty()) {
                    item {
                        if (searchQuery.isNotBlank()) PlaylistBlank(R.string.playlist_empty_search)
                        else PlaylistBlank(R.string.pl_empty, { showCreateDialog = true }, ::importFiles)
                    }
                } else {
                    itemsIndexed(reorderablePlaylists, key = { _, playlist -> playlist.id }) { index, playlist ->
                        if (playlist.isRemote && index == personalCount) {
                            Row(Modifier.padding(start = 6.dp, top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Label(stringResource(R.string.browse_server), 18f, browseInk, true)
                                Label((reorderablePlaylists.size - personalCount).toString(), modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                        if (!selection.selectionMode) {
                            PlaylistEntry(mainViewModel, playlist, playlistSongsById[playlist.id].orEmpty(),
                                open = { onPlaylistClick(playlist.id) },
                                longPress = if (playlist.isRemote) null else ({
                                    selection.selectionMode = true
                                    togglePlaylistSelection(playlist)
                                }),
                                play = { playList(playlist) },
                                more = { if (playlist.isRemote) createPlaylistSongs = mainViewModel.playlistSongs(playlist)
                                    else playlistMenuTarget = playlist })
                        } else {
                            ReorderableItem(
                                state = reorderableLazyListState,
                                key = playlist.id
                            ) { isDragging ->
                                // The reorder handle must not turn an unselected row into a selection.
                                val dragHandleModifier = Modifier
                                    .draggableHandle(
                                        dragGestureDetector = ImmediateOrLongPressDragGestureDetector,
                                        onDragStarted = {
                                            pressedDragHandlePlaylistId = playlist.id
                                            draggedPlaylistId = playlist.id
                                        },
                                        onDragStopped = {
                                            draggedPlaylistId = null
                                            pressedDragHandlePlaylistId = null
                                            persistManualPlaylistOrder()
                                        }
                                    )
                                PlaylistRow(
                                    playlist = playlist,
                                    coverModel = playlistSongsById[playlist.id]?.firstOrNull().playlistCoverModel(),
                                    selectionMode = selection.selectionMode,
                                    selected = playlist.id in selection.selectedIds,
                                    draggedSelectionCount = draggedSelectionIds
                                        .size
                                        .takeIf { isDragging && playlist.id == draggedPlaylistId && it > 1 },
                                    onClick = {
                                        if (selection.selectionMode) {
                                            togglePlaylistSelection(playlist)
                                        } else {
                                            onPlaylistClick(playlist.id)
                                        }
                                    },
                                    onLongClick = if (playlist.isRemote) {
                                        null
                                    } else {
                                        {
                                            if (pressedDragHandlePlaylistId == playlist.id) return@PlaylistRow
                                            if (selection.selectionMode) {
                                                if (shouldSelectPlaylistOnLongPress(true, playlist.id in selection.selectedIds)) {
                                                    togglePlaylistSelection(playlist)
                                                }
                                            } else {
                                                selection.selectionMode = true
                                                selection.selectedIds = selection.selectedIds + playlist.id
                                                selection.updateRangeAnchorsForManualSelection(playlist.id, selectedNow = true)
                                            }
                                        }
                                    },
                                    onMore = if (selection.selectionMode || playlist.isRemote) null else { { playlistMenuTarget = playlist } },
                                    trailingContent = if (reorderEnabled && !playlist.isRemote) {
                                        {
                                            PlaylistDragHandle(
                                                isDragging = isDragging,
                                                modifier = Modifier
                                                    .then(dragHandleModifier)
                                            )
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(150.dp)) }
            }
            if (playlistSortMode == PlaylistSortMode.Name && showPlaylistSideIndex) {
                FastIndexBar(
                    letters = playlistFastIndexLetters,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(),
                    onLetterClick = { letter ->
                        val index = playlistFastIndexTargets[letter]
                        if (index != null) scope.launch { activeListState.scrollToItem(index) }
                    }
                )
            } else if (showPlaylistSideIndex) {
                LazyListScrollIndicator(
                    state = activeListState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
            FloatingSelectionControls(
                visible = selection.selectionMode && displayedCustomPlaylists.isNotEmpty(),
                rangeEnabled = playlistRangeSelectionAvailable,
                allSelected = displayedCustomPlaylists.any { !it.isRemote } &&
                    selectedVisiblePlaylistCount == displayedCustomPlaylists.count { !it.isRemote },
                onRangeSelect = ::applyPlaylistRangeSelection,
                onSelectAll = { selection.toggleSelectAll(displayedCustomPlaylists.filterNot { it.isRemote }.map { it.id }) },
                onInvertSelection = { selection.invertSelection(displayedCustomPlaylists.filterNot { it.isRemote }.map { it.id }) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 176.dp)
            )
        }
    }

    addTarget?.let { PlaylistAddTracks(mainViewModel, it) { addTarget = null } }
    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                if (name.isBlank()) return@CreatePlaylistDialog
                mainViewModel.createPlaylist(name) { playlist ->
                    if (playlist == null) {
                        context.toast(R.string.playlist_name_exists)
                    } else {
                        showCreateDialog = false
                        addTarget = playlist
                    }
                }
            }
        )
    }
    if (showImportModeSheet) {
        ImportPlaylistModeSheet(
            count = pendingImportUris.size,
            onDismiss = {
                showImportModeSheet = false
                pendingImportUris = emptyList()
            },
            onModeSelected = ::importPendingPlaylists
        )
    }
    playlistPendingDelete?.let { playlist ->
        ConfirmDangerDialog(
            show = true,
            title = stringResource(R.string.playlist_delete_title),
            message = stringResource(R.string.playlist_delete_message, playlist.name),
            confirmText = stringResource(R.string.common_delete),
            onDismiss = { playlistPendingDelete = null },
            onConfirm = {
                mainViewModel.deletePlaylist(playlist.id)
                playlistPendingDelete = null
            }
        )
    }
    if (playlistsPendingDelete.isNotEmpty()) {
        ConfirmDangerDialog(
            show = true,
            title = stringResource(R.string.playlist_delete_title),
            message = stringResource(R.string.playlist_delete_multiple_message, playlistsPendingDelete.size),
            confirmText = stringResource(R.string.common_delete),
            onDismiss = { playlistsPendingDelete = emptyList() },
            onConfirm = {
                mainViewModel.deletePlaylists(playlistsPendingDelete.mapTo(mutableSetOf()) { it.id })
                playlistsPendingDelete = emptyList()
                finishSelectionMode()
            }
        )
    }
    if (showExportAllFormatSheet) {
        ExportPlaylistFormatSheet(
            onDismiss = { showExportAllFormatSheet = false },
            onFormatSelected = { format ->
                showExportAllFormatSheet = false
                pendingExportAllFormat = format
                exportAllFolderLauncher.launch(null)
            }
        )
    }

    playlistMenuTarget?.let { playlist ->
        com.ella.music.ui.components.LibraryEntityActionSheet(
            show = true,
            title = stringResource(R.string.player_more_actions),
            onDismissRequest = { playlistMenuTarget = null },
            actions = listOf(
                com.ella.music.ui.components.LibraryEntityActions.pinToTop {
                    val orderedIds = (listOf(playlist.id) + storedCustomPlaylists.map { it.id }).distinct()
                    applyManualPlaylistOrder(orderedIds)
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.export {
                    playlistsToExport = listOf(playlist)
                    showExportFormatSheet = true
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.share {
                    shareLocalSongs(context, mainViewModel.playlistSongs(playlist))
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.addToPlaylist {
                    playlistPickerSongs = mainViewModel.playlistSongs(playlist)
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.addToQueue {
                    playerViewModel.addToPlaylist(mainViewModel.playlistSongs(playlist))
                    context.toast(R.string.song_more_added_to_queue)
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.playNext {
                    playerViewModel.playNext(mainViewModel.playlistSongs(playlist))
                    context.toast(R.string.song_more_added_to_play_next)
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.rename {
                    playlistToRename = playlist
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.desktopShortcut {
                    val ok = requestPinnedEllaShortcut(
                        context = context,
                        id = "playlist_${playlist.id}",
                        label = playlist.name,
                        route = Screen.PlaylistDetail.createRoute(playlist.id)
                    )
                    context.toast(if (ok) context.getString(R.string.playlist_shortcut_requested, playlist.name) else context.getString(R.string.playlist_shortcut_unsupported))
                    playlistMenuTarget = null
                },
                com.ella.music.ui.components.LibraryEntityActions.delete {
                    playlistPendingDelete = playlist
                    playlistMenuTarget = null
                }
            )
        )
    }

    playlistToRename?.let { playlist ->
        CreatePlaylistDialog(
            onDismiss = { playlistToRename = null },
            onCreate = { newName ->
                if (newName.isBlank()) return@CreatePlaylistDialog
                mainViewModel.renamePlaylist(playlist.id, newName) { renamed ->
                    if (renamed) {
                        playlistToRename = null
                    } else {
                        context.toast(R.string.playlist_name_exists)
                    }
                }
            },
            initialName = playlist.name,
            title = stringResource(R.string.common_rename),
            confirmText = stringResource(R.string.common_confirm)
        )
    }

    playlistPickerSongs?.let { songsToAdd ->
        EllaMiuixBottomSheet(
            show = true,
            enableNestedScroll = false,
            title = stringResource(R.string.song_more_add_to_playlist),
            onDismissRequest = { playlistPickerSongs = null }
        ) {
            AddToPlaylistSheet(
                playlists = playlists.sortedWith(
                    compareByDescending<UserPlaylist> { it.id == FAVORITES_PLAYLIST_ID }
                        .thenByDescending { it.createdAt }
                ),
                songsToAdd = songsToAdd,
                songCount = songsToAdd.size,
                onDismiss = { playlistPickerSongs = null },
                onCreatePlaylist = {
                    createPlaylistSongs = songsToAdd
                    playlistPickerSongs = null
                },
                onPlaylistsConfirm = { selectedPlaylists, appendToEnd ->
                    selectedPlaylists.forEach { target ->
                        mainViewModel.addSongsToPlaylist(target.id, songsToAdd, appendToEnd)
                    }
                    context.toast(context.getString(R.string.player_added_to_playlists, selectedPlaylists.size))
                    playlistPickerSongs = null
                }
            )
        }
    }

    createPlaylistSongs?.let { songsToAdd ->
        CreatePlaylistAndAddSheet(
            onDismiss = { createPlaylistSongs = null },
            onCreate = { playlistName ->
                mainViewModel.createPlaylistOrShowDuplicateToast(context, playlistName) { created ->
                    mainViewModel.addSongsToPlaylist(created.id, songsToAdd)
                    createPlaylistSongs = null
                }
            }
        )
    }

    if (showExportFormatSheet) {
        ExportPlaylistFormatSheet(
            onDismiss = {
                showExportFormatSheet = false
                playlistsToExport = emptyList()
            },
            onFormatSelected = { format ->
                showExportFormatSheet = false
                pendingExportFormat = format
                exportPlaylistFolderLauncher.launch(null)
            }
        )
    }
}
