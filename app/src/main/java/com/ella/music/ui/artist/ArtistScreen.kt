@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.artist

import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.dragSelectList
import com.ella.music.ui.components.dragSelectGrid

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.LibraryAlbumAggregator
import com.ella.music.data.playbackSourcesForSongs
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.ui.LibrarySortUiState
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.CoverPreviewDialog
import com.ella.music.ui.components.ArtistPickerContent
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.ui.components.EllaCenteredLoadingIndicator
import com.ella.music.ui.components.FastIndexBar
import com.ella.music.ui.components.LazyListScrollIndicator
import com.ella.music.ui.components.ScrollIndicatorListEndPadding
import com.ella.music.ui.components.rememberSearchListState
import com.ella.music.ui.components.rememberSettledActiveListState
import com.ella.music.ui.components.LibraryFloatingControlsBottomPadding
import com.ella.music.ui.components.LibraryFloatingControlsEndPadding
import com.ella.music.ui.components.LocateCurrentSongFloatingButton
import com.ella.music.ui.components.ShuffleAllSummaryButton
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.components.SongItem
import com.ella.music.ui.components.EllaSearchBar
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.DirectionalSortModeField
import com.ella.music.ui.components.SortDropdownMenu
import com.ella.music.ui.components.directionalSortModeDropdownItems
import com.ella.music.ui.components.FloatingSelectionControls
import com.ella.music.ui.components.rememberLibrarySelectionState
import com.ella.music.ui.components.rememberSongDeleteRequester
import com.ella.music.ui.components.toFastIndexSection
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import top.yukonga.miuix.kmp.basic.Icon
import com.ella.music.ui.components.ellaLayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import com.ella.music.ui.components.GlassChevronBackwardIcon
import com.ella.music.ui.components.toast
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArtistScreen(
    artistName: String,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (Long) -> Unit,
    onArtistClick: (String) -> Unit = {},
    onMetadataCategoryClick: (String, String) -> Unit = { _, _ -> },
    onOpenLastFmSettings: () -> Unit = {},
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val songs by mainViewModel.songs.collectAsState()
    val albums by mainViewModel.albums.collectAsState()
    val playlists by mainViewModel.playlists.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val playbackStats by mainViewModel.playbackStats.collectAsState()
    val favoriteSongKeys by playerViewModel.favoriteSongKeys.collectAsState()
    val locateCurrentSongRequest by playerViewModel.locateCurrentSongRequest.collectAsState()
    com.ella.music.ui.components.RememberPlaybackSourceScreen(
        com.ella.music.data.CategoryResumeKeys.artist(artistName)
    )
    val openPlayerOnPlay by mainViewModel.settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val showPlayNextInLists by mainViewModel.settingsManager.showPlayNextInLists.collectAsState(initial = false)
    val showAlbumArtists by mainViewModel.settingsManager.showAlbumArtists.collectAsState(initial = true)
    val showArtistIntroduction by mainViewModel.settingsManager.showArtistIntroduction.collectAsState(initial = true)
    val artistCoverFolderUri by mainViewModel.settingsManager.artistCoverFolderUri.collectAsState(initial = "")
    val artistWordmarkFolderUri by mainViewModel.settingsManager.artistWordmarkFolderUri.collectAsState(initial = "")
    val artistWordmarkUri = rememberArtistWordmarkModel(artistName, artistWordmarkFolderUri, mainViewModel)
    val dynamicCoverEnabled by mainViewModel.settingsManager.dynamicCoverEnabled.collectAsState(initial = false)
    val dynamicCoverCustomFolders by mainViewModel.settingsManager.dynamicCoverCustomFolders.collectAsState(initial = emptyList())
    val musicVideoCustomFolders by mainViewModel.settingsManager.musicVideoCustomFolders.collectAsState(initial = emptyList())
    val libraryCacheLoaded by mainViewModel.libraryCacheLoaded.collectAsState()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val sortIndex by mainViewModel.settingsManager.artistDetailSongSortIndex.collectAsState(initial = LibrarySortUiState.artistDetailSongSortIndex)
    val sortMode = ArtistDetailSongSortMode.entries.getOrElse(sortIndex) { ArtistDetailSongSortMode.Title }
    val albumSortIndex by mainViewModel.settingsManager.artistDetailAlbumSortIndex.collectAsState(initial = LibrarySortUiState.artistDetailAlbumSortIndex)
    val albumSortMode = ArtistDetailAlbumSortMode.entries.getOrElse(albumSortIndex) { ArtistDetailAlbumSortMode.YearAsc }
    val scope = rememberCoroutineScope()
    var selectedTabTarget by rememberSaveable(artistName) { mutableStateOf(ArtistTab.Songs) }
    var scrollToTopRequest by remember { mutableStateOf(0) }
    var actionSong by remember { mutableStateOf<Song?>(null) }
    val selection = rememberLibrarySelectionState<Long>()
    var pendingDeleteSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    var createPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var playlistPickerSongs by remember { mutableStateOf<List<Song>?>(null) }
    var batchEditSongs by remember { mutableStateOf<List<Song>?>(null) }
    var createPlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var tagEditorSong by remember { mutableStateOf<Song?>(null) }
    var songInfoSheetSong by remember { mutableStateOf<Song?>(null) }
    var aiInterpretationSong by remember { mutableStateOf<Song?>(null) }
    var showIntroduction by rememberSaveable(artistName) { mutableStateOf(false) }
    var artistCoverPreviewVisible by remember(artistName) { mutableStateOf(false) }
    val requestDeleteSongs = rememberSongDeleteRequester(mainViewModel)

    val artistSongsState by produceState<List<Song>?>(null, songs, artistName) {
        value = withContext(Dispatchers.Default) {
            mainViewModel.getSongsForArtist(artistName)
        }
    }
    val artistSongs = artistSongsState.orEmpty()
    val artistQuery = searchQuery.trim()
    val filteredArtistSongs = remember(artistSongs, artistQuery) {
        if (artistQuery.isBlank()) {
            artistSongs
        } else {
            artistSongs.filter { song ->
                song.title.contains(artistQuery, ignoreCase = true) ||
                    song.artist.contains(artistQuery, ignoreCase = true) ||
                    song.album.contains(artistQuery, ignoreCase = true) ||
                    song.fileName.contains(artistQuery, ignoreCase = true)
            }
        }
    }
    val sortedArtistSongs = remember(filteredArtistSongs, sortMode, com.ella.music.ui.LibrarySortUiState.randomSortVersion) {
        filteredArtistSongs.sortedForArtistDetail(sortMode)
    }
    fun shuffleArtistSongsAndStart() {
        // #815: 随机播放只生成播放顺序，既不切换列表的排序模式，也不改动随机排序种子，
        // 否则正在显示的列表会被重排。
        val queueSongs = LibrarySortUiState.songsInRandomPlayOrder(filteredArtistSongs)
        if (queueSongs.isNotEmpty()) {
            playerViewModel.setShuffledPlaylist(
                queueSongs,
                0,
                resumeCategoryKey = CategoryResumeKeys.artist(artistName),
                preserveOrder = true
            )
            if (openPlayerOnPlay) onNavigateToPlayer()
        }
    }
    val participatedAlbums = remember(albums, songs, artistName) {
        mainViewModel.getParticipatedAlbumsForArtist(artistName)
    }
    val releaseAlbums = remember(albums, songs, artistName) {
        mainViewModel.getReleaseAlbumsForArtist(artistName)
    }
    val showReleaseAlbums = remember(albums, songs, artistName, showAlbumArtists, artistSongs) {
        mainViewModel.hasAlbumArtistTags() &&
            releaseAlbums.isNotEmpty() &&
            (showAlbumArtists || artistSongs.isEmpty())
    }
    val albumDurations = remember(songs) {
        LibraryAlbumAggregator.durationsByAlbumIdentity(songs)
    }
    val representativeSongsByAlbumId = remember(songs) {
        LibraryAlbumAggregator.representativeSongsByAlbumIdentity(songs)
    }
    val filteredParticipatedAlbums = remember(participatedAlbums, artistQuery) {
        if (artistQuery.isBlank()) {
            participatedAlbums
        } else {
            participatedAlbums.filter { album ->
                album.name.contains(artistQuery, ignoreCase = true) ||
                    album.artist.contains(artistQuery, ignoreCase = true) ||
                    album.albumArtist.contains(artistQuery, ignoreCase = true) ||
                    album.year.contains(artistQuery, ignoreCase = true)
            }
        }
    }
    val sortedParticipatedAlbums = remember(filteredParticipatedAlbums, albumSortMode, albumDurations) {
        filteredParticipatedAlbums.sortedForArtistAlbumDetail(albumSortMode, albumDurations)
    }
    val filteredReleaseAlbums = remember(releaseAlbums, artistQuery) {
        if (artistQuery.isBlank()) {
            releaseAlbums
        } else {
            releaseAlbums.filter { album ->
                album.name.contains(artistQuery, ignoreCase = true) ||
                    album.artist.contains(artistQuery, ignoreCase = true) ||
                    album.albumArtist.contains(artistQuery, ignoreCase = true) ||
                    album.year.contains(artistQuery, ignoreCase = true)
            }
        }
    }
    val sortedReleaseAlbums = remember(filteredReleaseAlbums, albumSortMode, albumDurations) {
        filteredReleaseAlbums.sortedForArtistAlbumDetail(albumSortMode, albumDurations)
    }
    val hasComposerCategory = remember(songs, artistName) {
        mainViewModel.hasMetadataCategory("composer", artistName)
    }
    val hasArrangerCategory = remember(songs, artistName) {
        mainViewModel.hasMetadataCategory("arranger", artistName)
    }
    val hasLyricistCategory = remember(songs, artistName) {
        mainViewModel.hasMetadataCategory("lyricist", artistName)
    }
    val hasProducerCategory = remember(songs, artistName) {
        mainViewModel.hasMetadataCategory("producer", artistName)
    }
    val neteaseArtistUrl by produceState<String?>(initialValue = null, artistName, songs) {
        value = mainViewModel.getNeteaseArtistUrlForArtist(artistName)
    }
    val artistBioDownload by mainViewModel.settingsManager.artistBioDownload.collectAsState(
        initial = com.ella.music.data.SettingsManager.DEFAULT_ARTIST_BIO_DOWNLOAD
    )
    val artistLibrarySource by mainViewModel.settingsManager.librarySource.collectAsState(initial = "")
    val showBiographyTab = artistBioDownload != com.ella.music.data.SettingsManager.ARTIST_BIO_DOWNLOAD_NEVER ||
        artistLibrarySource == com.ella.music.data.SettingsManager.LIBRARY_SOURCE_NETEASE
    val tabs = remember(showReleaseAlbums, showBiographyTab) {
        buildList {
            add(ArtistTab.Songs)
            add(ArtistTab.ParticipatedAlbums)
            if (showReleaseAlbums) add(ArtistTab.ReleaseAlbums)
            if (showBiographyTab) add(ArtistTab.Biography)
        }
    }
    val selectedArtistTab = selectedTabTarget.takeIf { it in tabs } ?: ArtistTab.Songs
    val listState = com.ella.music.ui.components.rememberDetailListState(artistName)
    // #777: expanded search gets its own scroll container — a "search page" inside
    // the screen — so result scrolling can never overwrite the page position.
    val searchListState = rememberSearchListState(searchExpanded, searchQuery)
    val activeListState = rememberSettledActiveListState(searchExpanded, searchListState, listState, sortedArtistSongs.size)
    val hasArtistJumpActions = hasComposerCategory || hasArrangerCategory || hasLyricistCategory || hasProducerCategory || !neteaseArtistUrl.isNullOrBlank()
    val artistDetailListBodyStartIndex = 2 + if (hasArtistJumpActions) 1 else 0
    val activeArtistListSize = when (selectedArtistTab) {
        ArtistTab.Songs -> sortedArtistSongs.size
        ArtistTab.ParticipatedAlbums -> sortedParticipatedAlbums.size
        ArtistTab.ReleaseAlbums -> sortedReleaseAlbums.size
        ArtistTab.Biography -> 0
    }
    val showSongSideIndex = !selection.selectionMode &&
        selectedArtistTab == ArtistTab.Songs &&
        sortMode in setOf(
            ArtistDetailSongSortMode.Title,
            ArtistDetailSongSortMode.TitleDesc,
            ArtistDetailSongSortMode.FileName,
            ArtistDetailSongSortMode.FileNameDesc
        ) &&
        sortedArtistSongs.size > 30
    val songFastIndexData = remember(showSongSideIndex, sortedArtistSongs, artistDetailListBodyStartIndex) {
        if (!showSongSideIndex) {
            emptyList()
        } else {
            sortedArtistSongs
                .mapIndexed { index, song ->
                    val indexText = if (
                        sortMode == ArtistDetailSongSortMode.FileName ||
                            sortMode == ArtistDetailSongSortMode.FileNameDesc
                    ) {
                        song.fileName.ifBlank { song.path.substringAfterLast('/') }
                    } else {
                        song.title
                    }
                    indexText.toFastIndexSection() to (index + artistDetailListBodyStartIndex)
                }
                .distinctBy { it.first }
        }
    }
    val showScrollIndicator = activeArtistListSize > 30 && !showSongSideIndex
    val sortedArtistSongIndexById = remember(sortedArtistSongs) {
        buildMap {
            sortedArtistSongs.forEachIndexed { index, song -> put(song.id, index) }
        }
    }
    val currentSongItemIndex = remember(sortedArtistSongIndexById, currentSong?.id, selectedArtistTab, artistDetailListBodyStartIndex) {
        if (selectedArtistTab != ArtistTab.Songs || selection.selectionMode) {
            -1
        } else {
            (currentSong?.id?.let { sortedArtistSongIndexById[it] } ?: -1)
                .takeIf { it >= 0 }
                ?.plus(artistDetailListBodyStartIndex)
                ?: -1
        }
    }

    val representativeCoverSong = remember(songs, artistName) {
        selectArtistCoverSong(songs, artistName)
    }
    // The representative song is still chosen by the #266 policy above. Use the unscaled
    // artwork source so the header and long-press preview are not capped at the 512px
    // artist-image decode (#609).
    val artistOriginalCoverModel by produceState<Any?>(
        initialValue = null,
        representativeCoverSong?.let { listOf(it.playlistIdentityKey(), it.dateModified, it.fileSize).joinToString("|") }
    ) {
        value = withContext(Dispatchers.IO) {
            representativeCoverSong?.let(mainViewModel::getArtistCoverModel)
        }
    }
    val artistHeaderCoverModel = artistOriginalCoverModel
    val artistCoverPreviewModels = remember(artistHeaderCoverModel) {
        listOfNotNull(artistHeaderCoverModel)
    }
    var artistPreviewModel by remember(artistHeaderCoverModel) {
        mutableStateOf<Any?>(artistHeaderCoverModel)
    }
    val artistPreviewTitle = artistName
    val librarySongsByAlbumId = remember(songs) {
        songs.groupBy { it.albumIdentityId() }
    }
    val randomParticipatedAlbumSongs = remember(sortedParticipatedAlbums, librarySongsByAlbumId) {
        sortedParticipatedAlbums
            .flatMap { album -> librarySongsByAlbumId[album.id].orEmpty() }
            .distinctBy { it.id }
    }
    val randomReleaseAlbumSongs = remember(sortedReleaseAlbums, librarySongsByAlbumId) {
        sortedReleaseAlbums
            .flatMap { album -> librarySongsByAlbumId[album.id].orEmpty() }
            .distinctBy { it.id }
    }
    val playableArtistTabSongs = remember(
        selectedArtistTab,
        sortedArtistSongs,
        randomParticipatedAlbumSongs,
        randomReleaseAlbumSongs
    ) {
        when (selectedArtistTab) {
            ArtistTab.Songs -> sortedArtistSongs
            ArtistTab.ParticipatedAlbums -> randomParticipatedAlbumSongs
            ArtistTab.ReleaseAlbums -> randomReleaseAlbumSongs
            ArtistTab.Biography -> emptyList()
        }
    }
    val currentSelectionIds = remember(
        selectedArtistTab,
        sortedArtistSongs,
        sortedParticipatedAlbums,
        sortedReleaseAlbums
    ) {
        when (selectedArtistTab) {
            ArtistTab.Songs -> sortedArtistSongs.map { it.id }
            ArtistTab.ParticipatedAlbums -> sortedParticipatedAlbums.map { it.id }
            ArtistTab.ReleaseAlbums -> sortedReleaseAlbums.map { it.id }
            ArtistTab.Biography -> emptyList()
        }
    }
    val currentSelectionIndexById = remember(currentSelectionIds) {
        buildMap {
            currentSelectionIds.forEachIndexed { index, id -> put(id, index) }
        }
    }
    fun selectedActionSongs(): List<Song> {
        val selectedAlbums = when (selectedArtistTab) {
            ArtistTab.ParticipatedAlbums -> sortedParticipatedAlbums.filter { it.id in selection.selectedIds }
            ArtistTab.ReleaseAlbums -> sortedReleaseAlbums.filter { it.id in selection.selectedIds }
            ArtistTab.Songs,
            ArtistTab.Biography -> emptyList()
        }
        return when (selectedArtistTab) {
            ArtistTab.Songs -> sortedArtistSongs.filter { it.id in selection.selectedIds }
            ArtistTab.ParticipatedAlbums,
            ArtistTab.ReleaseAlbums -> selectedAlbums
                .flatMap { librarySongsByAlbumId[it.id].orEmpty() }
                .distinctBy { it.playlistIdentityKey() }
            ArtistTab.Biography -> emptyList()
        }
    }
    fun selectedActionSongSources(): Map<String, String>? = when (selectedArtistTab) {
        ArtistTab.ParticipatedAlbums,
        ArtistTab.ReleaseAlbums -> playbackSourcesForSongs(
            (if (selectedArtistTab == ArtistTab.ReleaseAlbums) sortedReleaseAlbums else sortedParticipatedAlbums)
                .filter { it.id in selection.selectedIds }
                .map { album ->
                    CategoryResumeKeys.album(album.id) to librarySongsByAlbumId[album.id].orEmpty()
                }
        )
        else -> null
    }
    fun artistTabSongSources(): Map<String, String>? = when (selectedArtistTab) {
        ArtistTab.ParticipatedAlbums -> playbackSourcesForSongs(
            sortedParticipatedAlbums.map { album ->
                CategoryResumeKeys.album(album.id) to librarySongsByAlbumId[album.id].orEmpty()
            }
        )
        ArtistTab.ReleaseAlbums -> playbackSourcesForSongs(
            sortedReleaseAlbums.map { album ->
                CategoryResumeKeys.album(album.id) to librarySongsByAlbumId[album.id].orEmpty()
            }
        )
        else -> null
    }
    val selectedSongsForDrag = remember(selectedArtistTab, sortedArtistSongs, selection.selectedIds) {
        if (selectedArtistTab == ArtistTab.Songs) {
            sortedArtistSongs.filter { it.id in selection.selectedIds }
        } else {
            emptyList()
        }
    }

    val selectedVisibleCount = remember(selection.selectedIds, currentSelectionIds) {
        currentSelectionIds.count { it in selection.selectedIds }
    }
    val rangeSelectionAvailable = remember(selection.selectedIds, selection.rangeAnchorId, selection.rangeTargetId, currentSelectionIndexById) {
        selection.isRangeSelectionAvailable(currentSelectionIndexById)
    }

    if (showIntroduction) {
        ArtistIntroductionScreen(
            artistName = artistName,
            songs = artistSongs,
            onOpenLastFmSettings = onOpenLastFmSettings,
            coverModel = artistHeaderCoverModel,
            onBack = { showIntroduction = false }
        )
        return
    }

    // Let the navigation host preview a normal pop; transient modes keep Back priority.
    BackHandler(enabled = selection.selectionMode || searchExpanded) {
        when {
            selection.selectionMode -> selection.finishSelectionMode()
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            else -> onBack()
        }
    }

    LaunchedEffect(selectedArtistTab) {
        if (selection.selectionMode) selection.finishSelectionMode()
        if (selectedArtistTab == ArtistTab.Biography) {
            searchExpanded = false
            searchQuery = ""
        }
    }
    LaunchedEffect(selection.selectionMode, currentSelectionIds) {
        if (!selection.selectionMode) return@LaunchedEffect
        val visibleIds = currentSelectionIds.toMutableSet()
        selection.selectedIds = selection.selectedIds.filterTo(mutableSetOf()) { it in visibleIds }
        if (selection.rangeAnchorId !in visibleIds) selection.rangeAnchorId = null
        if (selection.rangeTargetId !in visibleIds) selection.rangeTargetId = null
    }

    LaunchedEffect(scrollToTopRequest) {
        if (scrollToTopRequest > 0) activeListState.animateScrollToItem(0)
    }

    val artistPageBackground = ellaPageBackground()
    val artistBackdrop = rememberLayerBackdrop()
    val artistTopBarBlurOff = com.ella.music.ui.components.LocalTopBarBlurStyle.current ==
        com.ella.music.data.SettingsManager.TOP_BAR_BLUR_OFF
    val artistTopBarHeight = com.ella.music.ui.components.ellaSmallTopBarHeight()
    val artistDensity = androidx.compose.ui.platform.LocalDensity.current
    val artistTopBarHeightPx = with(artistDensity) { artistTopBarHeight.toPx() }
    var artistHeaderBottomPx by remember { mutableFloatStateOf(Float.NaN) }
    var artistTitleBottomPx by remember { mutableFloatStateOf(Float.NaN) }
    var artistControlsTopPx by remember { mutableFloatStateOf(Float.NaN) }
    var artistPinnedControlsHeightPx by remember { mutableIntStateOf(0) }
    val artistTitleFadeRangePx = with(artistDensity) { 120.dp.toPx() }
    val artistTitleFadeStartPx = artistTopBarHeightPx + artistTitleFadeRangePx
    val artistTitleFadeProgress = if (artistTitleBottomPx.isNaN()) {
        0f
    } else {
        ((artistTitleFadeStartPx - artistTitleBottomPx) / artistTitleFadeRangePx).coerceIn(0f, 1f)
    }
    val artistHeroTitleAlpha = if (!artistTopBarBlurOff) {
        1f
    } else {
        1f - (artistTitleFadeProgress * 2f).coerceAtMost(1f)
    }
    val artistTopBarTitleAlpha = if (!artistTopBarBlurOff) {
        0f
    } else {
        ((artistTitleFadeProgress - 0.5f) * 2f).coerceIn(0f, 1f)
    }
    val artistSurfaceFadeRangePx = with(artistDensity) { 72.dp.toPx() }
    val artistControlsPinned = artistTopBarBlurOff && selectedArtistTab == ArtistTab.Songs &&
        !artistControlsTopPx.isNaN() && artistControlsTopPx <= artistTopBarHeightPx
    // Apple-Music-style hero: at rest the top bar is fully transparent over the artist art;
    // the progressive blur/tint band fades in only as the header scrolls up under the bar.
    // Previously the blur branch pinned alpha to 1f, so the band covered the hero even before
    // any scrolling. `surfaceAlpha` scales the whole progressive layer in EllaSmallTopAppBar,
    // so the same scroll ramp serves both the blur-on and blur-off chrome.
    val artistChromeSurfaceAlpha = if (artistControlsPinned) {
        1f
    } else if (artistHeaderBottomPx.isNaN()) {
        0f
    } else {
        ((artistTopBarHeightPx - artistHeaderBottomPx) / artistSurfaceFadeRangePx).coerceIn(0f, 1f)
    }
    val artistPinnedControlsHeight = with(artistDensity) { artistPinnedControlsHeightPx.toDp() }
    val artistSideIndexTopPadding = artistTopBarHeight +
        if (artistControlsPinned) artistPinnedControlsHeight else 0.dp

    val artistSortSummaryContent: @Composable () -> Unit = {
        com.ella.music.ui.components.SortSummaryHeader(
            text = stringResource(
                R.string.artist_song_count_sorted,
                sortedArtistSongs.size,
                com.ella.music.ui.components.sortLabel(sortMode.labelRes, sortMode.isDescending())
            ),
            leadingContent = {
                ShuffleAllSummaryButton(
                    visible = !selection.selectionMode && sortedArtistSongs.isNotEmpty(),
                    onClick = ::shuffleArtistSongsAndStart
                )
            }
        )
    }
    val artistContinuePlaybackContent: @Composable () -> Unit = {
        com.ella.music.ui.components.ContinuePlaybackRow(
            songs = sortedArtistSongs,
            categoryKey = com.ella.music.data.CategoryResumeKeys.artist(artistName),
            playbackStats = playbackStats,
            currentSong = currentSong,
            onContinue = { index ->
                playerViewModel.setPlaylist(
                    sortedArtistSongs,
                    index,
                    resumeCategoryKey = com.ella.music.data.CategoryResumeKeys.artist(artistName)
                )
                if (openPlayerOnPlay) onNavigateToPlayer()
            }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(artistPageBackground)
    ) {
        // While the library is still loading (remote source / cold start) the songs list can be
        // momentarily empty; show a spinner instead of flashing the empty/"not found" content.
        val showLibraryLoading = com.ella.music.ui.components.showLibraryLoadingPlaceholder(
            libraryCacheLoaded = libraryCacheLoaded,
            contentResolved = artistSongsState != null,
            isEmpty = artistSongs.isEmpty()
        )
        if (showLibraryLoading) {
            EllaCenteredLoadingIndicator()
        } else {
        LazyColumn(
            state = activeListState,
            modifier = Modifier.fillMaxSize().ellaLayerBackdrop(artistBackdrop).dragSelectList(activeListState, selection, currentSelectionIds, itemIdsByKey = remember(currentSelectionIds) { currentSelectionIds.associate { (it as Any) to listOf(it) } }),
            contentPadding = PaddingValues(bottom = 120.dp, end = if (showScrollIndicator) ScrollIndicatorListEndPadding else 0.dp)
        ) {
            item {
                ArtistHeader(
                    artistName = artistName,
                    wordmarkModel = artistWordmarkUri,
                    fallbackCoverModel = artistHeaderCoverModel,
                    songCount = sortedArtistSongs.size,
                    albumCount = if (showAlbumArtists) {
                        (participatedAlbums + releaseAlbums).distinctBy { it.id }.size
                    } else {
                        participatedAlbums.distinctBy { it.id }.size
                    },
                    onIntroductionClick = { showIntroduction = true },
                    showIntroductionEntry = showArtistIntroduction,
                    onPreviewCover = { model ->
                        artistPreviewModel = model ?: artistHeaderCoverModel
                        if (artistPreviewModel != null) artistCoverPreviewVisible = true
                    },
                    headerBoundsChanged = { _, bottom ->
                        artistHeaderBottomPx = bottom
                    },
                    titleBottomChanged = { bottom ->
                        artistTitleBottomPx = bottom
                    },
                    titleAlpha = artistHeroTitleAlpha,
                    onPlayAll = {
                        if (playableArtistTabSongs.isNotEmpty()) {
                            val albumSources = artistTabSongSources()
                            playerViewModel.setPlaylist(
                                playableArtistTabSongs,
                                0,
                                resumeCategoryKey = if (albumSources == null) {
                                    CategoryResumeKeys.artist(artistName)
                                } else {
                                    null
                                },
                                songSources = albumSources
                            )
                            if (openPlayerOnPlay) onNavigateToPlayer()
                        }
                    }
                )
            }

            if (hasArtistJumpActions) {
                item {
                    ArtistJumpActions(
                        hasComposerCategory = hasComposerCategory,
                        hasArrangerCategory = hasArrangerCategory,
                        hasLyricistCategory = hasLyricistCategory,
                        hasProducerCategory = hasProducerCategory,
                        hasNeteaseArtist = false,
                        onComposerClick = { onMetadataCategoryClick("composer", artistName) },
                        onArrangerClick = { onMetadataCategoryClick("arranger", artistName) },
                        onLyricistClick = { onMetadataCategoryClick("lyricist", artistName) },
                        onProducerClick = { onMetadataCategoryClick("producer", artistName) },
                        onNeteaseClick = {},
                        onNeteaseWikiClick = null
                    )
                }
            }

            item {
                ArtistTabRow(
                    tabs = tabs,
                    selectedTab = selectedArtistTab,
                    onTabSelected = { tab -> selectedTabTarget = tab }
                )
            }

            when (selectedArtistTab) {
                ArtistTab.Songs -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coordinates ->
                                    artistControlsTopPx = coordinates.boundsInRoot().top
                                }
                                .onSizeChanged { artistPinnedControlsHeightPx = it.height }
                        ) {
                            artistSortSummaryContent()
                            artistContinuePlaybackContent()
                        }
                    }

                    itemsIndexed(sortedArtistSongs, key = { _, song -> song.id }) { index, song ->
                        val selected = song.id in selection.selectedIds
                        val albumArtUri = remember(song.albumId) {
                            song.albumId
                                .takeIf { it > 0L }
                                ?.let(mainViewModel::getAlbumArtUri)
                        }
                        SongItem(
                            song = song,
                            titleOverride = if (
                                sortMode == ArtistDetailSongSortMode.FileName ||
                                    sortMode == ArtistDetailSongSortMode.FileNameDesc
                            ) {
                                song.fileName.ifBlank { song.path.substringAfterLast('/') }
                            } else {
                                null
                            },
                            isCurrent = currentSong?.id == song.id,
                            albumArtUri = albumArtUri,
                            loadCoverArt = mainViewModel::getCoverArtBitmap,
                            loadAudioInfo = mainViewModel::getAudioInfo,
                            loadSongTagInfo = mainViewModel::getSongTagInfo,
                            isFavorite = song.playlistIdentityKey() in favoriteSongKeys,
                            loadSongRating = mainViewModel::getSongRating,
                            showPlayNextInLists = showPlayNextInLists,
                            selectionMode = selection.selectionMode,
                            selected = selected,
                            dragSelectedSongs = selectedSongsForDrag,
                            onClick = {
                                if (selection.selectionMode) {
                                    selection.toggleSelection(song.id)
                                } else {
                                    playerViewModel.setPlaylist(
                                        sortedArtistSongs,
                                        index,
                                        resumeCategoryKey = com.ella.music.data.CategoryResumeKeys.artist(artistName)
                                    )
                                    if (openPlayerOnPlay) onNavigateToPlayer()
                                }
                            },
                            onLongClick = {
                                selection.selectionMode = true
                                selection.selectedIds = selection.selectedIds + song.id
                                selection.updateRangeAnchorsForManualSelection(song.id, selectedNow = true)
                            },
                            onPlayNext = { playerViewModel.playNext(song) },
                            onMore = { actionSong = song }
                        )
                    }
                }

                ArtistTab.ParticipatedAlbums -> {
                    item {
                        com.ella.music.ui.components.SortSummaryHeader(
                            text = stringResource(
                                R.string.artist_participated_album_count_sorted,
                                sortedParticipatedAlbums.size,
                                com.ella.music.ui.components.sortLabel(albumSortMode.labelRes, albumSortMode.isDescending())
                            ),
                            leadingContent = {
                                ShuffleAllSummaryButton(
                                    visible = !selection.selectionMode && randomParticipatedAlbumSongs.isNotEmpty(),
                                    onClick = {
                                        playerViewModel.setShuffledPlaylist(
                                            randomParticipatedAlbumSongs,
                                            0,
                                            songSources = artistTabSongSources()
                                        )
                                        if (openPlayerOnPlay) onNavigateToPlayer()
                                    }
                                )
                            }
                        )
                    }
                    items(
                        items = sortedParticipatedAlbums,
                        key = { it.id }
                    ) { album ->
                        val albumArtUri = remember(album.artAlbumId) {
                            album.artAlbumId
                                .takeIf { it > 0L }
                                ?.let(mainViewModel::getAlbumArtUri)
                        }
                        ArtistAlbumRow(
                            album = album,
                            duration = albumDurations[album.id] ?: 0L,
                            albumArtUri = albumArtUri,
                            representativeSong = representativeSongsByAlbumId[album.id],
                            loadCoverArt = mainViewModel::getLargeCoverArtBitmap,
                            contextArtistName = artistName,
                            selectionMode = selection.selectionMode,
                            selected = album.id in selection.selectedIds,
                            onClick = {
                                if (selection.selectionMode) {
                                    selection.toggleSelection(album.id)
                                } else {
                                    onAlbumClick(album.id)
                                }
                            },
                            onLongClick = {
                                selection.selectionMode = true
                                selection.selectedIds = selection.selectedIds + album.id
                                selection.updateRangeAnchorsForManualSelection(album.id, selectedNow = true)
                            }
                        )
                    }
                }

                ArtistTab.ReleaseAlbums -> {
                    item {
                        com.ella.music.ui.components.SortSummaryHeader(
                            text = stringResource(
                                R.string.artist_release_album_count_sorted,
                                sortedReleaseAlbums.size,
                                com.ella.music.ui.components.sortLabel(albumSortMode.labelRes, albumSortMode.isDescending())
                            ),
                            leadingContent = {
                                ShuffleAllSummaryButton(
                                    visible = !selection.selectionMode && randomReleaseAlbumSongs.isNotEmpty(),
                                    onClick = {
                                        playerViewModel.setShuffledPlaylist(
                                            randomReleaseAlbumSongs,
                                            0,
                                            songSources = artistTabSongSources()
                                        )
                                        if (openPlayerOnPlay) onNavigateToPlayer()
                                    }
                                )
                            }
                        )
                    }
                    items(
                        items = sortedReleaseAlbums,
                        key = { it.id }
                    ) { album ->
                        val albumArtUri = remember(album.artAlbumId) {
                            album.artAlbumId
                                .takeIf { it > 0L }
                                ?.let(mainViewModel::getAlbumArtUri)
                        }
                        ArtistAlbumRow(
                            album = album,
                            duration = albumDurations[album.id] ?: 0L,
                            albumArtUri = albumArtUri,
                            representativeSong = representativeSongsByAlbumId[album.id],
                            loadCoverArt = mainViewModel::getLargeCoverArtBitmap,
                            contextArtistName = artistName,
                            selectionMode = selection.selectionMode,
                            selected = album.id in selection.selectedIds,
                            onClick = {
                                if (selection.selectionMode) {
                                    selection.toggleSelection(album.id)
                                } else {
                                    onAlbumClick(album.id)
                                }
                            },
                            onLongClick = {
                                selection.selectionMode = true
                                selection.selectedIds = selection.selectedIds + album.id
                                selection.updateRangeAnchorsForManualSelection(album.id, selectedNow = true)
                            }
                        )
                    }
                }

                ArtistTab.Biography -> {
                    item {
                        ArtistBiographyPanel(
                            artistName = artistName,
                            songs = artistSongs,
                            downloadMode = artistBioDownload,
                            onOpenLastFmSettings = onOpenLastFmSettings
                        )
                    }
                }
            }

            if (selectedArtistTab != ArtistTab.Songs && (selectedArtistTab == ArtistTab.ParticipatedAlbums && participatedAlbums.isEmpty() || selectedArtistTab == ArtistTab.ReleaseAlbums && releaseAlbums.isEmpty())) {
                item {
                    Text(
                        text = stringResource(R.string.artist_no_albums),
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        }

        if (artistControlsPinned) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = artistTopBarHeight)
                    .fillMaxWidth()
                    .onSizeChanged { artistPinnedControlsHeightPx = it.height }
                    .background(artistPageBackground)
            ) {
                artistSortSummaryContent()
                artistContinuePlaybackContent()
            }
        }

        if (showSongSideIndex && songFastIndexData.isNotEmpty()) {
            FastIndexBar(
                letters = songFastIndexData.map { it.first },
                reverse = sortMode == ArtistDetailSongSortMode.TitleDesc ||
                    sortMode == ArtistDetailSongSortMode.FileNameDesc,
                onLetterClick = { letter ->
                    songFastIndexData.firstOrNull { it.first == letter }?.second?.let { itemIndex ->
                        scope.launch { activeListState.scrollToItem(itemIndex) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = artistSideIndexTopPadding)
            )
        } else if (showScrollIndicator) {
            LazyListScrollIndicator(
                state = activeListState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = artistSideIndexTopPadding)
            )
        }

        EllaSmallTopAppBar(
            title = when {
                selection.selectionMode -> stringResource(
                    R.string.library_selected_fraction,
                    selection.selectedIds.size,
                    currentSelectionIds.size
                )
                !artistTopBarBlurOff -> ""
                else -> artistName
            },
            color = artistPageBackground,
            surfaceAlpha = artistChromeSurfaceAlpha,
            backdrop = artistBackdrop,
            enableProgressiveBlur = true,
            titleColor = MiuixTheme.colorScheme.onSurface.copy(
                alpha = if (selection.selectionMode) 1f else artistTopBarTitleAlpha
            ),
            titleEndPadding = if (selection.selectionMode) 192.dp else 128.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            onDoubleTapTitle = { scrollToTopRequest++ },
            navigationIcon = {
                IconButton(onClick = { if (selection.selectionMode) selection.finishSelectionMode() else onBack() }) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            actions = {
                if (selection.selectionMode) {
                    IconButton(
                        onClick = {
                            val selected = selectedActionSongs()
                            if (selected.isNotEmpty()) playlistPickerSongs = selected
                        }
                    ) {
                        com.ella.music.ui.components.AddToPlaylistActionIcon(
                            contentDescription = stringResource(R.string.player_add_to_playlist),
                            tint = MiuixTheme.colorScheme.onSurface
                        )
                    }
                    com.ella.music.ui.components.SelectionActionButtons(
                        tint = MiuixTheme.colorScheme.onSurface,
                        onBatchEdit = {
                            val selected = selectedActionSongs()
                            if (selected.isNotEmpty()) batchEditSongs = selected
                        },
                        onPlayNext = {
                            val selected = selectedActionSongs()
                            if (selected.isNotEmpty()) {
                                playerViewModel.playNext(selected, selectedActionSongSources())
                                selection.finishSelectionMode()
                            }
                        },
                        onDelete = {
                            val selected = selectedActionSongs()
                            if (selected.isNotEmpty()) pendingDeleteSongs = selected
                        },
                    )
                } else if (selectedArtistTab != ArtistTab.Biography) {
                    IconButton(onClick = {
                        selection.selectionMode = true
                        selection.selectedIds = emptySet()
                        selection.rangeAnchorId = null
                        selection.rangeTargetId = null
                    }) {
                        Icon(
                            imageVector = EllaIcons.SelectAll,
                            contentDescription = stringResource(R.string.common_multi_select),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = EllaIcons.Search,
                            contentDescription = stringResource(R.string.common_search),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    val sortItems = when (selectedArtistTab) {
                    ArtistTab.Songs -> {
                    directionalSortModeDropdownItems(
                        fields = listOf(
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_title),
                                ascendingMode = ArtistDetailSongSortMode.Title,
                                descendingMode = ArtistDetailSongSortMode.TitleDesc
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_album_track),
                                ascendingMode = ArtistDetailSongSortMode.AlbumTrack,
                                descendingMode = ArtistDetailSongSortMode.AlbumTrackDesc
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_file_name),
                                ascendingMode = ArtistDetailSongSortMode.FileName,
                                descendingMode = ArtistDetailSongSortMode.FileNameDesc
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_duration),
                                ascendingMode = ArtistDetailSongSortMode.DurationAsc,
                                descendingMode = ArtistDetailSongSortMode.Duration
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.playlist_song_sort_date_added),
                                ascendingMode = ArtistDetailSongSortMode.DateAddedAsc,
                                descendingMode = ArtistDetailSongSortMode.DateAdded
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.playlist_song_sort_date_modified),
                                ascendingMode = ArtistDetailSongSortMode.DateModifiedAsc,
                                descendingMode = ArtistDetailSongSortMode.DateModified
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.playlist_song_sort_year),
                                ascendingMode = ArtistDetailSongSortMode.YearAsc,
                                descendingMode = ArtistDetailSongSortMode.YearDesc
                            )
                        ),
                        selectedMode = sortMode,
                        onSelect = { mode ->
                            LibrarySortUiState.artistDetailSongSortIndex = mode.ordinal
                            scope.launch { mainViewModel.settingsManager.setArtistDetailSongSortIndex(mode.ordinal) }
                            scrollToTopRequest++
                        }
                    ) + listOf(
                        com.ella.music.ui.components.randomSortDropdownItem(
                            selected = sortMode == ArtistDetailSongSortMode.Random,
                            onSelect = {
                                LibrarySortUiState.artistDetailSongSortIndex = ArtistDetailSongSortMode.Random.ordinal
                                scope.launch { mainViewModel.settingsManager.setArtistDetailSongSortIndex(ArtistDetailSongSortMode.Random.ordinal) }
                                scrollToTopRequest++
                            }
                        )
                    )
                    }
                    ArtistTab.Biography -> emptyList()
                    ArtistTab.ParticipatedAlbums,
                    ArtistTab.ReleaseAlbums -> {
                    directionalSortModeDropdownItems(
                        fields = listOf(
                            DirectionalSortModeField(
                                text = stringResource(R.string.playlist_song_sort_year),
                                ascendingMode = ArtistDetailAlbumSortMode.YearAsc,
                                descendingMode = ArtistDetailAlbumSortMode.YearDesc
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_song_count),
                                ascendingMode = ArtistDetailAlbumSortMode.SongCountAsc,
                                descendingMode = ArtistDetailAlbumSortMode.SongCount
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_duration),
                                ascendingMode = ArtistDetailAlbumSortMode.DurationAsc,
                                descendingMode = ArtistDetailAlbumSortMode.Duration
                            ),
                            DirectionalSortModeField(
                                text = stringResource(R.string.artist_sort_album_name),
                                ascendingMode = ArtistDetailAlbumSortMode.Name,
                                descendingMode = ArtistDetailAlbumSortMode.NameDesc
                            )
                        ),
                        selectedMode = albumSortMode,
                        onSelect = { mode ->
                            LibrarySortUiState.artistDetailAlbumSortIndex = mode.ordinal
                            scope.launch { mainViewModel.settingsManager.setArtistDetailAlbumSortIndex(mode.ordinal) }
                            scrollToTopRequest++
                        }
                    )
                    }
                }
                    SortDropdownMenu(items = sortItems, tint = MiuixTheme.colorScheme.onSurface)
                }
            }
        )

        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 60.dp)
        ) {
            EllaSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSearch = { searchExpanded = false },
                placeholder = stringResource(R.string.library_search_placeholder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }

        LocateCurrentSongFloatingButton(
            listState = activeListState,
            currentItemIndex = currentSongItemIndex,
            locateRequest = locateCurrentSongRequest,
            additionalTopClearance = artistTopBarHeight + if (artistTopBarBlurOff) artistPinnedControlsHeight else 0.dp,
            topClearanceReady = !artistTopBarBlurOff || artistPinnedControlsHeightPx > 0,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = LibraryFloatingControlsEndPadding, bottom = LibraryFloatingControlsBottomPadding)
        )
        FloatingSelectionControls(
            visible = selection.selectionMode && currentSelectionIds.isNotEmpty(),
            rangeEnabled = rangeSelectionAvailable,
            allSelected = currentSelectionIds.isNotEmpty() && selectedVisibleCount == currentSelectionIds.size,
            onRangeSelect = { selection.applyRangeSelection(currentSelectionIds, currentSelectionIndexById) },
            onSelectAll = { selection.toggleSelectAll(currentSelectionIds) },
            onInvertSelection = { selection.invertSelection(currentSelectionIds) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = LibraryFloatingControlsEndPadding, bottom = LibraryFloatingControlsBottomPadding)
        )

        com.ella.music.ui.category.SongBatchEditSheetHost(batchEditSongs, mainViewModel) { batchEditSongs = null }
        ArtistScreenSurfaces(
            context = context,
            mainViewModel = mainViewModel,
            playlists = playlists,
            actionSong = actionSong,
            onActionSongChange = { actionSong = it },
            playerViewModel = playerViewModel,
            onNavigateToAlbum = onAlbumClick,
            onNavigateToArtist = onArtistClick,
            playlistPickerSong = playlistPickerSong,
            onPlaylistPickerSongChange = { playlistPickerSong = it },
            createPlaylistSong = createPlaylistSong,
            onCreatePlaylistSongChange = { createPlaylistSong = it },
            playlistPickerSongs = playlistPickerSongs,
            onPlaylistPickerSongsChange = { playlistPickerSongs = it },
            createPlaylistSongs = createPlaylistSongs,
            onCreatePlaylistSongsChange = { createPlaylistSongs = it },
            pendingDeleteSongs = pendingDeleteSongs,
            onPendingDeleteSongsChange = { pendingDeleteSongs = it },
            onRequestDeleteSongs = requestDeleteSongs,
            onFinishSelectionMode = selection::finishSelectionMode,
            tagEditorSong = tagEditorSong,
            onTagEditorSongChange = { tagEditorSong = it },
            songInfoSheetSong = songInfoSheetSong,
            onSongInfoSheetSongChange = { songInfoSheetSong = it },
            aiInterpretationSong = aiInterpretationSong,
            onAiInterpretationSongChange = { aiInterpretationSong = it }
        )

        if (artistCoverPreviewVisible) {
            artistPreviewModel?.let { model ->
                val initialIdx = artistCoverPreviewModels.indexOf(model).takeIf { it >= 0 } ?: 0
                CoverPreviewDialog(
                    model = model,
                    models = artistCoverPreviewModels.ifEmpty { listOf(model) },
                    initialIndex = initialIdx,
                    title = artistPreviewTitle,
                    saveName = artistName,
                    imageKind = com.ella.music.data.ExportImageKind.Artist,
                    onDismiss = { artistCoverPreviewVisible = false }
                )
            }
        }
    }
}
