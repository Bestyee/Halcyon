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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.ella.music.ui.album.musicSortKey
import com.ella.music.ui.listmodel.SortDirection

@Composable
internal fun LibraryScreen(
    tab: Int, onTab: (Int) -> Unit, source: MusicScope, onSource: (MusicScope) -> Unit,
    mainViewModel: MainViewModel, playerViewModel: PlayerViewModel,
    mainPageState: com.ella.music.MainPageState?, onNavigateToPlayer: () -> Unit,
    onNavigateToAbout: () -> Unit, onNavigateToSearch: () -> Unit,
    onNavigateToAlbum: (Long) -> Unit, onNavigateToArtist: (String) -> Unit,
    onNavigateToAiChat: () -> Unit, onNavigateToAnalytics: () -> Unit, onNavigateToSettings: () -> Unit
) {
    val sources = mainViewModel.librarySources
    val catalog by sources.catalog.collectAsState()
    val scan by sources.scan.collectAsState()
    var settings by rememberSaveable { mutableStateOf(false) }
    val tabs: @Composable () -> Unit = {
        BrowseTabs(listOf(R.string.browse_songs, R.string.browse_artists, R.string.browse_albums), tab, onTab) {
            Box {
                var visible by remember { mutableStateOf(false) }
                Row(Modifier.clip(CircleShape).background(browseInk.copy(.055f)).clickable { visible = true }
                    .padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(source.label), 12f, browseInk, true)
                    Icon(Icons.Default.ExpandMore, null, Modifier.size(16.dp), tint = browseInk)
                }
                if (visible) BrowsePopup({ visible = false }) {
                    val icons = listOf(Icons.Default.LibraryMusic, Icons.Default.CheckCircleOutline, EllaIcons.Cloud,
                        EllaIcons.Download, Icons.Default.Smartphone)
                    MusicScope.entries.forEach { choice ->
                        if (choice == MusicScope.Server) DividerLine()
                        MenuLine(stringResource(choice.label), icons[choice.ordinal], choice == source,
                            stringResource(R.string.browse_tracks, catalog.tracks(choice).size)) {
                            visible = false
                            if (choice == MusicScope.Phone && !scan.system && scan.folders.isEmpty()) settings = true
                            else onSource(choice)
                        }
                    }
                    DividerLine()
                    MenuLine(stringResource(R.string.browse_settings), EllaIcons.SettingsOutline) { visible = false; settings = true }
                }
            }
        }
    }
    val holder = rememberSaveableStateHolder()
    holder.SaveableStateProvider(tab) {
        if (tab == 0) LibrarySongs(catalog, source, tabs, mainViewModel, playerViewModel, mainPageState,
            onNavigateToPlayer, onNavigateToAbout, onNavigateToSearch, onNavigateToAlbum, onNavigateToArtist,
            onNavigateToAiChat, onNavigateToAnalytics, onNavigateToSettings)
        else CollectionList(tab == 1, catalog, source, mainViewModel, playerViewModel, tabs,
            onNavigateToAlbum, onNavigateToArtist, onNavigateToPlayer, { onTab(0) })
    }
    if (settings) PhoneSettings(sources, scan, catalog) {
        settings = false
        if (source == MusicScope.Phone && !sources.scan.value.system && sources.scan.value.folders.isEmpty()) onSource(MusicScope.All)
    }
}

@Composable
private fun DividerLine() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(1.dp).background(browseInk.copy(.07f)))
}

@Composable
internal fun PhoneSettings(sources: LibrarySources, scan: PhoneScan, catalog: MusicCatalog, close: () -> Unit) {
    val context = LocalContext.current
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        if (it != null && !sources.add(it)) context.toast(R.string.browse_denied)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) sources.refresh(system = true) else context.toast(R.string.browse_denied)
    }
    EllaMiuixBottomSheet(show = true, title = stringResource(R.string.browse_settings), onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 14.dp)) {
            MenuLine(
                title = stringResource(R.string.browse_folder),
                icon = EllaIcons.FolderOutline,
                active = !scan.system && scan.folders.isNotEmpty(),
                hint = stringResource(R.string.browse_recommended)
            ) {
                if (scan.system && scan.folders.isNotEmpty()) sources.refresh(system = false) else folder.launch(null)
            }
            Label(stringResource(R.string.browse_folder_hint), 12f, modifier = Modifier.padding(start = 43.dp, end = 16.dp))
            if (!scan.system) scan.folders.forEach { uri ->
                Row(Modifier.padding(start = 42.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(formatPhoneFolderLabel(android.net.Uri.parse(uri).lastPathSegment.orEmpty()).ifBlank {
                        android.net.Uri.parse(uri).lastPathSegment.orEmpty()
                    }, modifier = Modifier.weight(1f))
                    RoundAction(EllaIcons.Close, R.string.common_remove) { sources.remove(uri) }
                }
            }
            MenuLine(stringResource(R.string.browse_system), Icons.Default.Smartphone, scan.system) { permission.launch(sources.permission) }
            Label(stringResource(R.string.browse_system_hint), 12f, modifier = Modifier.padding(start = 43.dp, end = 16.dp), lines = 2)
            MenuLine(stringResource(R.string.browse_disable), EllaIcons.Close, !scan.system && scan.folders.isEmpty()) {
                sources.refresh(emptySet(), false)
            }
            Label(stringResource(R.string.browse_keep), 12f, modifier = Modifier.padding(start = 43.dp, end = 16.dp))
            DividerLine()
            val loosePhoneCount = remember(scan.songs) { scan.songs.count { !it.hasStructuredAlbum() } }
            Label(
                text = if (scan.active) {
                    stringResource(R.string.browse_scanning)
                } else {
                    buildString {
                        append(stringResource(R.string.browse_phone))
                        append(' ')
                        append(stringResource(R.string.browse_tracks, scan.songs.size))
                        if (loosePhoneCount > 0) {
                            append(" (")
                            append(stringResource(R.string.browse_loose_summary, loosePhoneCount))
                            append(')')
                        }
                        append(" · ")
                        append(stringResource(R.string.browse_offline))
                        append(' ')
                        append(stringResource(R.string.browse_tracks, catalog.tracks(MusicScope.Offline).size))
                    }
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                lines = 2
            )
            if (scan.system && scan.filtered > 0) {
                Label(
                    text = stringResource(R.string.browse_filtered_noise, scan.filtered),
                    size = 12f,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                    lines = 2
                )
            }
            if (scan.skipped > 0) Label(stringResource(R.string.browse_skipped, scan.skipped), color = browseRed, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp))
            MenuLine(stringResource(R.string.browse_scan), EllaIcons.Refresh) { sources.refresh() }
        }
    }
}

@Composable
internal fun LibraryHeader(summary: String, tabs: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(browsePaper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(stringResource(R.string.tab_library), 22f, browseInk, true)
                Label(summary, 11.5f)
            }
            actions()
        }
        tabs()
    }
}

private data class CreditGroup(val name: String, val songs: List<Song>) {
    private val structuredAlbumSongs = songs.filter(Song::hasStructuredAlbum)
    val count = structuredAlbumSongs.distinctBy { it.albumIdentityId() }.size
    val releases = structuredAlbumSongs.filter { name in browseNames(it.albumArtist) }.distinctBy { it.albumIdentityId() }.size
    val participated = structuredAlbumSongs.filter { name in it.credits() }.distinctBy { it.albumIdentityId() }.size
    val duration = songs.sumOf(Song::duration)
    val cover = songs.firstOrNull { name in browseNames(it.albumArtist) } ?: songs.first()
}

@Composable
private fun CollectionList(artists: Boolean, catalog: MusicCatalog, source: MusicScope, vm: MainViewModel,
    player: PlayerViewModel, tabs: @Composable () -> Unit, album: (Long) -> Unit, artist: (String) -> Unit,
    openPlayer: () -> Unit, onSwitchToSongs: () -> Unit) {
    var field by rememberSaveable { mutableIntStateOf(0) }
    var desc by rememberSaveable { mutableStateOf(false) }
    val isGrid = !artists
    // Tradeoff A: In All/Offline/Server/Downloads, Albums & Artists stay strictly on curated
    // Navidrome tracks so device-only files never pollute curated galleries.
    val songs = remember(catalog, source, artists) {
        catalog.structuredTracks(source, forArtists = artists)
    }
    val excludedLooseCount = remember(catalog, source, artists) {
        catalog.excludedFromStructuredCount(source, forArtists = artists)
    }
    val isCuratedPrimaryScope = catalog.server.isNotEmpty() && source != MusicScope.Phone
    val showPlayer by vm.settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val fields = if (artists) listOf(R.string.artist_list_sort_name, R.string.artist_list_sort_song_count,
        R.string.artist_list_sort_album_count, R.string.artist_list_sort_participated_album_count,
        R.string.artist_list_sort_release_album_count, R.string.artist_list_sort_duration)
        else listOf(R.string.album_sort_name, R.string.album_sort_artist, R.string.playlist_sort_song_count,
            R.string.playlist_song_sort_duration, R.string.browse_sort_year)
    val nameRules by NameSplitConfigStore.revision.collectAsState()
    val groups by produceState(emptyList<CreditGroup>(), songs, artists, nameRules) {
        if (artists) value = withContext(Dispatchers.Default) {
            val byName = linkedMapOf<String, MutableList<Song>>()
            songs.forEach { song ->
                song.members().filter(LibraryNormalizer::isUsableArtistText).forEach {
                    byName.getOrPut(it) { mutableListOf() }.add(song)
                }
            }
            byName.map { CreditGroup(it.key, it.value) }
        }
    }
    val records by produceState(emptyList<Release>(), catalog, source, artists, nameRules, songs) {
        if (!artists) value = withContext(Dispatchers.Default) {
            releasesFor(songs, catalog.structuredTracks(MusicScope.All, forArtists = false))
        }
    }
    val profiles = remember(groups, field, desc) {
        groups.sortedWith(compareBy { when (field) {
            1 -> it.songs.size; 2 -> it.count; 3 -> it.participated; 4 -> it.releases; 5 -> it.duration
            else -> it.name.musicSortKey()
        } }).let { if (desc) it.reversed() else it }
    }
    val releases = remember(records, field, desc) {
        records.sortedWith(compareBy {
            when (field) {
                1 -> it.credit.musicSortKey(); 2 -> it.tracks.size; 3 -> it.duration; 4 -> it.album.releaseDateSortKey
                else -> it.album.name.musicSortKey()
            }
        }).let { if (desc) it.reversed() else it }
    }
    val count = if (artists) profiles.size else releases.size
    val columns = if (isGrid) 2 else 1
    val state = rememberLazyListState()
    val coroutine = rememberCoroutineScope()
    val targets = remember(profiles, releases, field, columns) {
        val names = if (artists) profiles.map { it.name } else releases.map { if (field == 1) it.credit else it.album.name }
        buildMap { names.forEachIndexed { i, name -> putIfAbsent(name.musicSortKey().toFastIndexSection(), i / columns) } }
    }
    fun play(items: List<Song>, random: Boolean = false) {
        if (items.isEmpty()) return
        if (random) player.setShuffledPlaylist(items) else player.setPlaylist(items)
        if (showPlayer) openPlayer()
    }
    Column(Modifier.fillMaxSize().background(browsePaper)) {
        val countLabel = stringResource(if (artists) R.string.browse_artist_count else R.string.browse_album_count, count)
        LibraryHeader(countLabel + " · " + com.ella.music.ui.components.sortLabel(fields[field], desc), tabs) {
            RoundAction(Icons.Default.Shuffle, R.string.browse_shuffle, size = LibraryHeaderActionSize) {
                play(if (artists) profiles.flatMap { it.songs }.distinctBy { it.id } else releases.flatMap { it.tracks }, true)
            }
            SortDropdownMenu(directionalSortDropdownItems(fields.mapIndexed { i, label ->
                DirectionalSortField(i, stringResource(label), if (i == 0 || !artists && i == 1) SortDirection.Ascending else SortDirection.Descending)
            }, field, if (desc) SortDirection.Descending else SortDirection.Ascending,
                stringResource(R.string.common_sort_ascending), stringResource(R.string.common_sort_descending)) { i, direction ->
                field = i; desc = direction == SortDirection.Descending
                coroutine.launch { state.scrollToItem(0) }
            })
        }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 9.dp, bottom = 158.dp)) {
                if (count == 0) item { Label(stringResource(R.string.browse_empty), modifier = Modifier.padding(20.dp)) }
                if (isGrid) releaseGrid(releases, vm, columns, album) { play(it) }
                else items(count) { i ->
                    val group = profiles.getOrNull(i) ?: return@items
                    val tracks = group.songs
                    Row(Modifier.fillMaxWidth().clickable { artist(group.name) }
                        .padding(start = 18.dp, end = 22.dp).height(70.dp), verticalAlignment = Alignment.CenterVertically) {
                        BrowseCover(group.cover, vm, Modifier.size(52.dp).clip(CircleShape), true)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Label(group.name, 15f, browseInk, true)
                            Label(stringResource(R.string.browse_album_count, group.count) +
                                " · " + stringResource(R.string.browse_tracks, tracks.size), 12f)
                        }
                        RoundAction(Icons.Default.PlayArrow, R.string.browse_play) { play(tracks) }
                    }
                }
                if (excludedLooseCount > 0) {
                    item(key = "plan_c_loose_hint") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(browseInk.copy(alpha = 0.055f))
                                .clickable(onClick = onSwitchToSongs)
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Label(
                                text = stringResource(
                                    when {
                                        isCuratedPrimaryScope && artists -> R.string.browse_device_only_hidden_artists
                                        isCuratedPrimaryScope -> R.string.browse_device_only_hidden_albums
                                        artists -> R.string.browse_loose_hidden_artists
                                        else -> R.string.browse_loose_hidden_albums
                                    },
                                    excludedLooseCount
                                ),
                                size = 12f,
                                color = browseMuted,
                                modifier = Modifier.weight(1f),
                                lines = 2
                            )
                            Label(
                                text = stringResource(R.string.browse_go_songs),
                                size = 12f,
                                color = browseRed,
                                bold = true
                            )
                        }
                    }
                }
            }
            if ((field == 0 || !artists && field == 1) && targets.size > 1) FastIndexBar(targets.keys.toList(), { letter ->
                targets[letter]?.let { coroutine.launch { state.scrollToItem(it) } }
            }, Modifier.align(Alignment.CenterEnd).padding(bottom = 130.dp), reverse = desc)
        }
    }
}
