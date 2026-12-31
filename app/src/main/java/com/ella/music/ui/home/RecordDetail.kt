package com.ella.music.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.ella.music.R
import com.ella.music.data.*
import com.ella.music.data.model.*
import com.ella.music.ui.album.AlbumDetailSongSortMode
import com.ella.music.ui.album.sortedForAlbumDetail
import com.ella.music.ui.components.*
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.ella.music.ui.album.safeDiscNumber
import com.ella.music.ui.album.musicSortKey
import com.ella.music.ui.album.albumPublisherValues
import com.ella.music.ui.player.PlayerPalette
import com.ella.music.data.repository.RemoteAudioCache
import androidx.compose.ui.platform.LocalDensity

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecordDetail(
    albumId: Long? = null, artistName: String? = null, source: MusicScope,
    mainViewModel: MainViewModel, playerViewModel: PlayerViewModel, onBack: () -> Unit,
    openAlbum: (Long, MusicScope) -> Unit, openArtist: (String, MusicScope) -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val vm = mainViewModel
    val artist = artistName != null
    val key = if (artist) CategoryResumeKeys.artist(artistName) else CategoryResumeKeys.album(albumId!!)
    RememberPlaybackSourceScreen(key)
    var range by rememberSaveable { mutableStateOf(source) }
    val catalog by vm.librarySources.catalog.collectAsState()
    val library = catalog.tracks(range)
    val all = catalog.tracks(MusicScope.All)
    val current by playerViewModel.currentSong.collectAsState()
    val stats by vm.playbackStats.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val progress by vm.remoteAudioCacheProgress.collectAsState()
    val showPlayer by vm.settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val selection = rememberLibrarySelectionState<Long>()
    val requestDeleteSongs = rememberSongDeleteRequester(vm)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var directOnly by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var trackField by rememberSaveable { mutableIntStateOf(0) }
    var trackDesc by rememberSaveable { mutableStateOf(false) }
    var releaseField by rememberSaveable { mutableIntStateOf(0) }
    var releaseDesc by rememberSaveable { mutableStateOf(true) }
    var more by remember { mutableStateOf(false) }
    var coverPreviewVisible by remember { mutableStateOf(false) }
    var actionSong by remember { mutableStateOf<Song?>(null) }
    var playlistPickerSongs by remember { mutableStateOf<List<Song>?>(null) }
    var batchEditSongs by remember { mutableStateOf<List<Song>?>(null) }
    var createPlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var pendingDeleteSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var albumArtistChoices by remember { mutableStateOf<List<String>>(emptyList()) }
    val pins = remember { context.getSharedPreferences("library_pins", 0) }
    var pinned by remember(key) { mutableStateOf(pins.getBoolean(key, false)) }
    val onNavigateToAlbum: (Long) -> Unit = { openAlbum(it, range) }
    val onNavigateToArtist: (String) -> Unit = { openArtist(it, range) }
    fun artistLink(credit: String) {
        val names = browseNames(credit).filter { it.isNotBlank() }.distinct()
        if (names.size == 1) onNavigateToArtist(names.first()) else albumArtistChoices = names
    }
    val nameRules by NameSplitConfigStore.revision.collectAsState()
    val entries = remember(library, key, nameRules) {
        if (artist) library.filter { it.byArtist(artistName) }
        else library.filter { it.albumIdentityId() == albumId }.sortedForAlbumDetail(AlbumDetailSongSortMode.Track)
    }
    val releases = remember(entries, all) { releasesFor(entries, all).sortedByDescending { it.album.releaseDateSortKey } }
    val record = releases.firstOrNull()
    val title = artistName ?: record?.album?.name.orEmpty()
    val credit = record?.credit.orEmpty()
    val direct = remember(entries, nameRules) { entries.filter { artistName in it.credits() } }
    val cover = remember(entries, nameRules) {
        if (artist) releases.filter { artistName in browseNames(it.credit) }.maxByOrNull { it.tracks.size }
            ?.tracks?.firstOrNull() ?: entries.firstOrNull() else entries.firstOrNull()
    }
    val night = browsePaper.luminance() < .5f
    val art by produceState<Pair<Any?, Color>?>(null, cover, night) {
        val song = cover ?: return@produceState
        value = withContext(Dispatchers.IO) {
            val model = if (artist) vm.getArtistCoverModel(song) else null
            val original = model ?: vm.getOriginalCoverModel(song)
            val bitmap = runCatching { vm.getAlbumCoverArtBitmap(song) }.getOrNull()
            (original ?: bitmap) to (PlayerPalette.seedColor(bitmap) ?: Color(0xFF8096C7))
        }
    }
    val albumPreviewModel = art?.first
    val paper = browsePaper
    val info = tab == if (artist) 3 else 1
    val overview = artist && tab == 0
    val albumTab = artist && tab == 2
    val field = if (albumTab) releaseField else trackField
    val desc = if (albumTab) releaseDesc else trackDesc
    val fields = if (albumTab) listOf(R.string.browse_sort_year, R.string.playlist_sort_song_count,
        R.string.playlist_song_sort_duration, R.string.album_sort_name) else listOf(
        if (artist) R.string.playlist_song_sort_title else R.string.browse_track,
        if (artist) R.string.album_sort_name else R.string.playlist_song_sort_title,
        R.string.playlist_song_sort_file_name, R.string.playlist_song_sort_duration,
        R.string.playlist_song_sort_date_added, R.string.playlist_song_sort_date_modified
    ) + if (artist) listOf(R.string.browse_sort_year) else emptyList()
    val sortedReleases = remember(releases, releaseField, releaseDesc) {
        releases.sortedWith(compareBy { when (releaseField) {
            1 -> it.tracks.size; 2 -> it.duration; 3 -> it.album.name.musicSortKey(); else -> it.album.releaseDateSortKey
        } }).let { if (releaseDesc) it.reversed() else it }
    }
    val (issued, appeared) = remember(sortedReleases) {
        sortedReleases.partition { artistName in browseNames(it.credit) }
    }
    val counts = remember(stats) { stats.associate { it.songId to it.playCount } }
    val frequent = remember(counts, entries) { entries.count { (counts[it.id] ?: 0) > 0 } >= 3 }
    val tracks = remember(entries, trackField, trackDesc, query, directOnly, tab, counts) {
        val base = if (artist && tab == 1 && directOnly) direct else entries
        val result = base.filter { query.isBlank() || it.title.contains(query, true) ||
            it.artist.contains(query, true) || it.album.contains(query, true) || it.fileName.contains(query, true) }
        if (overview) result.sortedWith(compareByDescending<Song> { counts[it.id] ?: 0 }.thenByDescending { it.year })
        else if (artist && tab != 1) result
        else when (trackField) {
            0 -> if (artist) result.sortedBy { it.title.musicSortKey() } else result
            1 -> if (artist) result.sortedForAlbumDetail(AlbumDetailSongSortMode.Track).sortedBy { it.album.musicSortKey() }
                else result.sortedBy { it.title.musicSortKey() }
            2 -> result.sortedBy { it.fileName.musicSortKey() }
            3 -> result.sortedBy { it.duration }
            4 -> result.sortedBy { it.dateAdded }
            5 -> result.sortedBy { it.dateModified }
            else -> result.sortedBy { it.year }
        }.let { if (trackDesc) it.reversed() else it }
    }
    val others = remember(library, credit) {
        if (artist || credit.isBlank()) emptyList() else releasesFor(library.filter {
            it.albumIdentityId() != albumId && it.albumArtist == credit
        }, all).sortedByDescending { it.album.releaseDateSortKey }
    }
    val participants = remember(entries) {
        entries.flatMap { it.credits() }.distinct().filter { it != (artistName ?: credit) && it.isNotBlank() }
    }
    val offlineCount = entries.count { catalog.local(it) || it.id in catalog.downloaded }
    val ids = remember(tracks, overview) { (if (overview) tracks.take(4) else tracks).map { it.id } }
    val index = remember(ids) { ids.withIndex().associate { it.value to it.index } }
    val selected = tracks.filter { it.id in selection.selectedIds }
    fun changeTab(next: Int) {
        selection.finishSelectionMode()
        tab = next
        query = ""
        searching = false
        if (list.firstVisibleItemIndex > 0) scope.launch { list.scrollToItem(1) }
    }
    fun back() {
        when {
            selection.selectionMode -> selection.finishSelectionMode()
            searching -> { searching = false; query = "" }
            else -> onBack()
        }
    }
    BackHandler(selection.selectionMode || searching) { back() }
    fun play(queue: List<Song>, start: Int = 0, shuffle: Boolean = false) {
        if (queue.isEmpty()) return
        if (shuffle) playerViewModel.setShuffledPlaylist(queue, resumeCategoryKey = key)
        else playerViewModel.setPlaylist(queue, start, resumeCategoryKey = key)
        if (showPlayer) onNavigateToPlayer()
    }
    fun download(items: List<Song>) {
        val missing = items.filter { RemoteAudioCache.isCacheableRemoteSong(it) && it.id !in catalog.downloaded && !catalog.local(it) }
        if (missing.isNotEmpty()) downloadLibrarySongs(context, missing) { vm.cacheSongsToLocal(it) }
        else context.toast(R.string.browse_offline)
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 48.dp
    val solid by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 145 } }
    val view = androidx.compose.ui.platform.LocalView.current
    if (artist && !solid && !night) {
        DisposableEffect(view) {
            val window = (view.context as androidx.activity.ComponentActivity).window
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            onDispose { controller.isAppearanceLightStatusBars = true }
        }
    }
    val tint = if (artist && !solid) Color.White else browseInk
    val showRange = range != MusicScope.All
    val showDiscs = !artist && trackField == 0 && entries.any { it.safeDiscNumber() > 1 }
    val visible = if (overview) tracks.take(4) else tracks
    val heroHeight = top + 213.dp
    Box(Modifier.fillMaxSize().background(paper)) {
        if (artist) {
            Box(Modifier.fillMaxWidth().height(heroHeight).graphicsLayer {
                translationY = if (list.firstVisibleItemIndex > 0) -size.height else -list.firstVisibleItemScrollOffset.toFloat()
            }.background(Color(0xFF222735))) {
                SafeCoverImage(albumPreviewModel, title, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                    Color.Black.copy(.54f), Color.Black.copy(.10f), Color.Black.copy(.56f), Color.Black.copy(.84f)))))
            }
        } else {
            Box(Modifier.fillMaxWidth().height(top + 243.dp).graphicsLayer {
                translationY = if (list.firstVisibleItemIndex > 0) -size.height else -list.firstVisibleItemScrollOffset.toFloat()
            }.background(Brush.verticalGradient(listOf((art?.second ?: browseRed).copy(.22f), paper))))
        }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 130.dp),
            modifier = Modifier.fillMaxSize().padding(top = top).dragSelectList(list, selection, ids,
                remember(ids) { ids.associate { "track:$it" to listOf(it) } })) {
            item("hero") {
                Column(Modifier.fillMaxWidth().then(if (artist) Modifier.height(213.dp) else Modifier)
                    .padding(horizontal = 19.dp), verticalArrangement = Arrangement.Bottom) {
                    if (artist) {
                        Label(title, 32f, Color.White, true, Modifier.clickable { coverPreviewVisible = true }, 2)
                        Label(stringResource(R.string.browse_album_count, releases.size) + " · " +
                            stringResource(R.string.browse_tracks, entries.size) + " · " + lengthLabel(entries),
                            12.5f, Color.White.copy(.85f), modifier = Modifier.padding(top = 3.dp))
                    } else if (record != null) {
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            SafeCoverImage(albumPreviewModel, title, Modifier.fillMaxWidth(.41f).widthIn(max = 190.dp)
                                .aspectRatio(1f).shadow(9.dp, RoundedCornerShape(14.dp)).clickable { coverPreviewVisible = true })
                            Column(Modifier.weight(1f)) {
                                Label(title, 20.5f, browseInk, true, lines = 2)
                                Label(credit + " ›", 14f, browseRed, true,
                                    Modifier.clickable { artistLink(credit) }.padding(vertical = 7.dp))
                                Label(listOf(record.album.year, entries.first().genre).filter(String::isNotBlank).joinToString(" · "), 12f)
                                Label(stringResource(R.string.browse_tracks, entries.size) + " · " + lengthLabel(entries),
                                    12f, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                    }
                    PlayStrip(artist, offlineCount == entries.size, progress.active, { play(tracks) },
                        { play(tracks, shuffle = true) }, {
                            if (progress.active) vm.cancelRemoteDownloads() else download(entries)
                        })
                }
            }
            stickyHeader("tabs") {
                Column(Modifier.background(paper)) {
                    if (selection.selectionMode) {
                        SongSelectionActionRow(selected.size, ids.size, selection.isRangeSelectionAvailable(index),
                            selected.size == ids.size, { selection.applyRangeSelection(ids, index) },
                            { selection.toggleSelectAll(ids) }, { selection.invertSelection(ids) }, Modifier.padding(12.dp))
                    } else if (searching) {
                        BrowseSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = stringResource(R.string.library_search_placeholder),
                            onClose = { query = ""; searching = false },
                            autoFocus = true
                        )
                    } else BrowseTabs(if (artist) listOf(R.string.browse_overview, R.string.browse_songs,
                        R.string.browse_albums, R.string.browse_profile) else listOf(R.string.browse_songs, R.string.browse_info),
                        tab, ::changeTab) {
                        if (!info && !overview) DetailSort(fields, field, desc, artist) { f, d ->
                            if (albumTab) { releaseField = f; releaseDesc = d }
                            else { trackField = f; trackDesc = d }
                            if (list.firstVisibleItemIndex > 0) scope.launch { list.scrollToItem(1) }
                        }
                    }
                }
            }
            if (progress.active) item {
                Label(stringResource(R.string.downloads_downloading, progress.completed, progress.total), modifier = Modifier.padding(16.dp))
            }
            if (showRange) item {
                Section(stringResource(range.label), stringResource(R.string.browse_all_versions)) { range = MusicScope.All }
            }
            if (entries.isEmpty()) item { Label(stringResource(R.string.browse_empty), modifier = Modifier.padding(18.dp)) }
            else if (info) {
                item { Facts(entries, title, credit, artist, issued.size, appeared.size, direct.size, offlineCount, vm) { artistLink(credit) } }
            } else if (albumTab) {
                if (issued.isNotEmpty()) {
                    item { Section(stringResource(R.string.browse_released) + "  " + issued.size) }
                    releaseGrid(issued, vm, 2, onNavigateToAlbum) { play(it) }
                }
                if (appeared.isNotEmpty()) {
                    item { Section(stringResource(R.string.browse_appears) + "  " + appeared.size) }
                    releaseGrid(appeared, vm, 2, onNavigateToAlbum) { play(it) }
                }
            } else {
                if (overview) {
                    item { Section(stringResource(R.string.browse_albums), stringResource(R.string.browse_more, releases.size)) { changeTab(2) } }
                    item { Shelf(releases, vm, onNavigateToAlbum) { play(it) } }
                    item { Section(stringResource(if (frequent) R.string.browse_frequent else R.string.browse_songs),
                        stringResource(R.string.browse_all_songs, entries.size)) { changeTab(1) } }
                }
                if (artist && !overview && direct.isNotEmpty() && direct.size < entries.size && !selection.selectionMode) item {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(R.string.browse_works, R.string.browse_credits).forEachIndexed { i, label ->
                            val active = directOnly == (i == 1)
                            Label(stringResource(label) + "  " + if (i == 1) direct.size else entries.size, 12f,
                                if (active) paper else browseInk, true, Modifier.clip(CircleShape)
                                    .background(if (active) browseInk else browseInk.copy(.07f))
                                    .clickable { directOnly = i == 1 }.padding(horizontal = 13.dp, vertical = 7.dp))
                        }
                    }
                }
                if (visible.isEmpty()) item { Label(stringResource(R.string.browse_empty), modifier = Modifier.padding(18.dp)) }
                itemsIndexed(visible, key = { _, song -> "track:${song.id}" }) { i, song ->
                    if (showDiscs && visible.getOrNull(i - 1)?.safeDiscNumber() != song.safeDiscNumber()) {
                        Section(stringResource(R.string.browse_disc, song.safeDiscNumber()),
                            lengthLabel(visible.filter { it.safeDiscNumber() == song.safeDiscNumber() }))
                    }
                    val selectedMode = selection.selectionMode
                    BrowseTrack(song, vm, catalog, current?.id == song.id,
                        number = if (artist) null else (song.trackNumber.takeIf { it > 0 } ?: (entries.indexOf(song) + 1)).toString().padStart(2, '0'),
                        title = if (trackField == 2 && !overview) song.fileName else song.title,
                        checked = if (selectedMode) song.id in selection.selectedIds else null,
                        onCover = if (artist && !selectedMode) ({ onNavigateToAlbum(song.albumIdentityId()) }) else null,
                        onCredit = if (artist || selectedMode) null else ({ artistLink(song.artist) }),
                        onPlay = { if (selectedMode) selection.toggleSelection(song.id) else play(tracks, i) },
                        onLong = { selection.selectionMode = true; selection.toggleSelection(song.id) },
                        onMore = { actionSong = song })
                }
                if (!artist && others.isNotEmpty() && !searching) {
                    item { Section(stringResource(R.string.browse_other), credit) { artistLink(credit) } }
                    item { Shelf(others, vm, onNavigateToAlbum) { play(it) } }
                }
            }
            if ((info || !artist) && participants.isNotEmpty() && !searching) {
                item { Section(stringResource(if (artist) R.string.browse_related else R.string.browse_participants)) }
                items(participants) { name ->
                    Row(Modifier.fillMaxWidth().clickable { onNavigateToArtist(name) }.padding(horizontal = 18.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        BrowseCover(entries.first { name in it.credits() }, vm, Modifier.size(40.dp).clip(CircleShape), true)
                        Label(name, 14f, browseInk, true, Modifier.weight(1f).padding(horizontal = 12.dp))
                        Icon(EllaIcons.ChevronForward, null, Modifier.size(16.dp), tint = browseMuted)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(if (solid || selection.selectionMode) paper else Color.Transparent)
            .statusBarsPadding().height(48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundAction(if (selection.selectionMode || searching) EllaIcons.Close else EllaIcons.ChevronBackward,
                R.string.browse_back, if (selection.selectionMode) browseInk else tint, action = ::back)
            Label(if (solid && !selection.selectionMode) title else "", 16f, tint, true, Modifier.weight(1f))
            if (selection.selectionMode) {
                SelectionActionButtons(onDownload = { download(selected) },
                    onBatchEdit = { withSelectedSongs(context, selected) { batchEditSongs = it } },
                    onAddToPlaylist = { withSelectedSongs(context, selected) { playlistPickerSongs = it } },
                    onDelete = { withSelectedSongs(context, selected) { pendingDeleteSongs = it } })
            } else {
                RoundAction(EllaIcons.Search, R.string.common_search, tint) {
                    if (searching) back() else { changeTab(if (artist) 1 else 0); searching = true }
                }
                RoundAction(if (pinned) EllaIcons.FavoriteFill else EllaIcons.FavoriteOutline, R.string.browse_pin,
                    if (pinned) browseRed else tint) {
                    pinned = !pinned
                    pins.edit().putBoolean(key, pinned).apply()
                }
                Box {
                    RoundAction(Icons.Default.MoreHoriz, R.string.browse_details, tint) { more = true }
                    if (more) BrowsePopup({ more = false }) {
                        MenuLine(stringResource(R.string.player_add_to_playlist), EllaIcons.Playlist) {
                            more = false; if (tracks.isNotEmpty()) playlistPickerSongs = tracks
                        }
                        MenuLine(stringResource(R.string.browse_queue), EllaIcons.Add) {
                            more = false; playerViewModel.addToPlaylist(tracks)
                        }
                        MenuLine(stringResource(if (artist) R.string.browse_profile else R.string.browse_info), EllaIcons.Info) {
                            more = false; changeTab(if (artist) 3 else 1)
                        }
                    }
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

        if (albumArtistChoices.isNotEmpty()) {
            EllaMiuixBottomSheet(
                show = true,
                enableNestedScroll = false,
                title = stringResource(R.string.song_more_select_artist),
                onDismissRequest = { albumArtistChoices = emptyList() }
            ) {
                ArtistPickerContent(
                    artists = albumArtistChoices,
                    mainViewModel = mainViewModel,
                    onArtistSelected = { artist ->
                        albumArtistChoices = emptyList()
                        onNavigateToArtist(artist)
                    },
                    onDismiss = { albumArtistChoices = emptyList() }
                )
            }
        }

        com.ella.music.ui.category.SongBatchEditSheetHost(batchEditSongs, mainViewModel) { batchEditSongs = null }
        playlistPickerSongs?.let { songsToAdd ->
            EllaMiuixBottomSheet(
                show = true,
                enableNestedScroll = false,
                title = stringResource(R.string.player_add_to_playlist),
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
                        selectedPlaylists.forEach { playlist ->
                            mainViewModel.addSongsToPlaylist(playlist.id, songsToAdd, appendToEnd)
                        }
                        playlistPickerSongs = null
                        selection.finishSelectionMode()
                    }
                )
            }
        }

        createPlaylistSongs?.let { songsToAdd ->
            CreatePlaylistAndAddSheet(
                onDismiss = { createPlaylistSongs = null },
                onCreate = { playlistName ->
                    mainViewModel.createPlaylistOrShowDuplicateToast(context, playlistName) { playlist ->
                        mainViewModel.addSongsToPlaylist(playlist.id, songsToAdd)
                        createPlaylistSongs = null
                        selection.finishSelectionMode()
                    }
                }
            )
        }
        ConfirmDangerDialog(
            show = pendingDeleteSongs.isNotEmpty(),
            title = stringResource(R.string.song_more_delete_song_title),
            message = stringResource(R.string.library_delete_selected_message, pendingDeleteSongs.size),
            confirmText = stringResource(R.string.song_more_delete_permanently),
            onDismiss = { pendingDeleteSongs = emptyList() },
            onConfirm = {
                val songsToDelete = pendingDeleteSongs
                pendingDeleteSongs = emptyList()
                requestDeleteSongs(songsToDelete)
                selection.finishSelectionMode()
            }
        )
        if (coverPreviewVisible && albumPreviewModel != null) {
            CoverPreviewDialog(model = albumPreviewModel,
                imageKind = if (artist) ExportImageKind.Artist else ExportImageKind.Album,
                title = title, onDismiss = { coverPreviewVisible = false })
        }
    }
}

@Composable
internal fun lengthLabel(songs: List<Song>): String {
    val seconds = songs.sumOf { it.duration } / 1000
    return if (seconds >= 3600) stringResource(R.string.browse_hours, seconds / 3600, seconds % 3600 / 60)
    else stringResource(R.string.browse_minutes, seconds / 60, seconds % 60)
}

@Composable
internal fun PlayStrip(artist: Boolean, offline: Boolean, busy: Boolean, play: () -> Unit, shuffle: () -> Unit,
    save: () -> Unit, playing: Boolean? = null, showDownload: Boolean = true) {
    val fg = if (artist) Color.White else browseInk
    val bg = if (artist) Color.White.copy(.22f) else browseInk.copy(.065f)
    Row(Modifier.fillMaxWidth().padding(top = 19.dp, bottom = 17.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val primary = when (playing) {
            true -> R.string.common_pause
            false -> R.string.pl_resume
            null -> R.string.browse_play
        }
        listOf(primary, R.string.browse_shuffle).forEachIndexed { i, label ->
            val content = if (i == 0) if (fg.luminance() > .5f) Color(0xFF18191D) else Color.White else fg
            Row(Modifier.weight(1f).height(43.dp).clip(CircleShape).background(if (i == 0) fg else bg)
                .clickable(onClick = if (i == 0) play else shuffle), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically) {
                Icon(if (i != 0) Icons.Default.Shuffle else if (playing == true) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(20.dp), tint = content)
                Label(stringResource(label), 14f, content, true, Modifier.padding(start = 6.dp))
            }
        }
        if (showDownload) Box(Modifier.background(bg, CircleShape)) {
            RoundAction(if (busy) EllaIcons.Close else if (offline) EllaIcons.Ok else EllaIcons.Download,
                if (busy) R.string.common_cancel else R.string.browse_download, fg, 43, save)
        }
    }
}

@Composable
private fun DetailSort(fields: List<Int>, field: Int, descending: Boolean, compact: Boolean, choose: (Int, Boolean) -> Unit) {
    var popup by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.height(40.dp).clickable { popup = true }, verticalAlignment = Alignment.CenterVertically) {
            if (!compact) Label(stringResource(fields[field]), 12f, modifier = Modifier.padding(end = 5.dp))
            Icon(EllaIcons.Sort, stringResource(R.string.common_sort), Modifier.size(21.dp), tint = browseMuted)
        }
        if (popup) BrowsePopup({ popup = false }) {
            fields.forEachIndexed { i, label ->
                MenuLine(stringResource(label), if (field == i && descending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    field == i) {
                    choose(i, if (i == field) !descending else i >= 3)
                    popup = false
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, link: String = "", tap: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(title, 17f, browseInk, true, Modifier.weight(1f))
        if (link.isNotBlank()) Label(if (tap != null) "$link  ›" else link, 12f, bold = true,
            modifier = Modifier.widthIn(max = 170.dp).then(if (tap != null) Modifier.clickable(onClick = tap).padding(vertical = 10.dp) else Modifier))
    }
}

@Composable
private fun Shelf(releases: List<Release>, vm: MainViewModel, open: (Long) -> Unit, play: (List<Song>) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(releases, key = { it.album.id }) { release ->
            ReleaseTile(release, vm, Modifier.width(125.dp), true, { open(release.album.id) }, { play(release.tracks) })
        }
    }
}

@Composable
private fun Facts(songs: List<Song>, title: String, credit: String, artist: Boolean, issued: Int, participated: Int,
    direct: Int, offline: Int, vm: MainViewModel, open: () -> Unit) {
    val years = songs.map { it.year }.filter(String::isNotBlank).distinct().sorted()
    val formats by produceState("", songs) {
        if (!artist) value = withContext(Dispatchers.IO) {
            songs.mapNotNull { song -> runCatching {
                val audio = vm.getAudioInfo(song)
                audioQualitySummary(audio).detailLabel.ifBlank { audio.format }
            }.getOrNull() }.distinct().joinToString("\n")
        }
    }
    val labels = songs.flatMap { it.customTags.albumPublisherValues() }.distinct()
    Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 10.dp)) {
        if (artist) {
            Fact(R.string.browse_released, stringResource(R.string.browse_album_count, issued))
            Fact(R.string.browse_appears, stringResource(R.string.browse_album_count, participated))
            Fact(R.string.browse_credits, stringResource(R.string.browse_tracks, direct))
        } else {
            Fact(R.string.browse_album, title)
            Fact(R.string.browse_artist, "$credit  ›", open)
        }
        if (years.isNotEmpty()) Fact(R.string.browse_date, listOf(years.first(), years.last()).distinct().joinToString(" – "))
        Fact(R.string.browse_genre, songs.map { it.genre }.filter(String::isNotBlank).distinct().joinToString(" · "))
        Fact(R.string.browse_label, labels.joinToString(" · "))
        Fact(R.string.browse_duration, lengthLabel(songs))
        Fact(R.string.browse_offline, stringResource(R.string.browse_available, offline, songs.size))
        if (!artist) {
            Fact(R.string.browse_format, formats)
            if (songs.all { it.fileSize > 0 }) Fact(R.string.browse_size,
                android.text.format.Formatter.formatFileSize(LocalContext.current, songs.sumOf { it.fileSize }))
        }
    }
}

@Composable
private fun Fact(label: Int, value: String, click: (() -> Unit)? = null) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(vertical = 10.dp)) {
        Label(stringResource(label), 13f, modifier = Modifier.width(97.dp), lines = 2)
        Label(value, 14f, if (click == null) browseInk else browseRed, true, Modifier.weight(1f), 10)
    }
}
