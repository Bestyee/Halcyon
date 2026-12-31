package com.ella.music.ui.playlist

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import com.ella.music.R
import com.ella.music.data.MusicScope
import com.ella.music.data.trackKeys
import com.ella.music.data.model.*
import com.ella.music.ui.components.*
import com.ella.music.ui.home.*
import com.ella.music.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.Icon

@Composable
private fun HeartArt(compact: Boolean) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFF857D), Color(0xFFE84453), Color(0xFFBD2844))))) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * (if (compact) .82f else .5f), size.height * (if (compact) .32f else .5f))
            repeat(5) { drawCircle(Color.White.copy(.16f), size.height * (.29f + it * .125f), center, style = Stroke(1.dp.toPx())) }
        }
        Icon(EllaIcons.FavoriteFill, null, Modifier.align(if (compact) Alignment.TopEnd else Alignment.Center)
            .fillMaxHeight(if (compact) .65f else .56f).aspectRatio(1f).rotate(-13f),
            tint = Color.White.copy(if (compact) .88f else 1f))
    }
}

@Composable
internal fun PlaylistArt(vm: MainViewModel, songs: List<Song>, favorite: Boolean, modifier: Modifier) {
    Box(modifier.background(browseInk.copy(.07f)), contentAlignment = Alignment.Center) {
        val covers = remember(songs) { songs.asSequence().distinctBy { it.albumIdentityId() }.take(4).toList() }
        when {
            favorite -> HeartArt(false)
            covers.isEmpty() -> Icon(EllaIcons.Playlist, null, Modifier.fillMaxSize(.45f), tint = browseMuted)
            covers.size < 4 -> BrowseCover(covers.first(), vm, Modifier.fillMaxSize())
            else -> Column(Modifier.fillMaxSize()) {
                repeat(2) { y ->
                    Row(Modifier.weight(1f)) {
                        repeat(2) { x -> BrowseCover(covers[y * 2 + x], vm, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistSpotlight(vm: MainViewModel, list: UserPlaylist, tracks: List<Song>, modifier: Modifier,
    open: () -> Unit, play: () -> Unit) {
    val fav = list.isFavorites
    Box(modifier.clip(RoundedCornerShape(19.dp)).background(Color(0xFF41485C)).clickable(onClick = open)) {
        if (fav) HeartArt(true) else {
            tracks.firstOrNull()?.let { BrowseCover(it, vm, Modifier.fillMaxSize()) }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.36f), Color.Black.copy(.74f)))))
        }
        Column(Modifier.fillMaxSize().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (fav) EllaIcons.FavoriteOutline else Icons.Default.Schedule, null, Modifier.size(15.dp), tint = Color.White)
                Label(stringResource(if (fav) R.string.browse_pin else R.string.pl_recent), 11.5f, Color.White, true, Modifier.padding(start = 4.dp))
            }
            Spacer(Modifier.weight(1f))
            Label(if (fav) stringResource(R.string.playlist_favorites_default_name) else list.name, 15.5f, Color.White, true,
                Modifier.padding(end = if (tracks.isEmpty()) 0.dp else 30.dp))
            Label(stringResource(R.string.browse_tracks, tracks.size), 12f, Color.White.copy(.92f), modifier = Modifier.padding(top = 3.dp))
        }
        if (tracks.isNotEmpty()) Box(Modifier.align(Alignment.BottomEnd).padding(9.dp).background(Color.White.copy(.22f), CircleShape)) {
            RoundAction(Icons.Default.PlayArrow, R.string.common_play, Color.White, 34, play)
        }
    }
}

@Composable
internal fun PlaylistEntry(
    vm: MainViewModel,
    list: UserPlaylist,
    tracks: List<Song>,
    open: () -> Unit,
    longPress: (() -> Unit)?,
    play: () -> Unit,
    more: (() -> Unit)?,
    checked: Boolean? = null,
    selectable: Boolean = true,
    draggedSelectionCount: Int? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = open, onLongClick = longPress)
            .height(75.dp)
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (checked != null) {
            Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                if (selectable) {
                    Icon(
                        imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (checked) browseRed else browseMuted
                    )
                }
            }
        }
        PlaylistArt(vm, tracks, false, Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Label(list.name, 15.5f, browseInk, true)
            val info = listOfNotNull(
                stringResource(R.string.browse_tracks, tracks.size),
                if (tracks.isNotEmpty()) lengthLabel(tracks) else null,
                if (list.isRemote && !list.remoteWritable) stringResource(R.string.pl_read) else null
            )
            Label(info.joinToString(" · "), 12f, modifier = Modifier.padding(top = 4.dp))
        }
        if (draggedSelectionCount != null && draggedSelectionCount > 1) {
            Label(
                text = stringResource(R.string.playlist_drag_selection_count, draggedSelectionCount),
                size = 11.5f,
                color = Color.White,
                bold = true,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(CircleShape)
                    .background(browseRed)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        if (checked == null) {
            if (tracks.isNotEmpty()) RoundAction(Icons.Default.PlayArrow, R.string.common_play, size = 36, action = play)
            if (more != null) RoundAction(Icons.Default.MoreVert, R.string.browse_details, size = 34, action = more)
        } else {
            trailing?.invoke()
        }
    }
}

@Composable
internal fun EditorialSelectionBar(
    title: String,
    onClose: () -> Unit,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(browsePaper)
            .statusBarsPadding()
            .height(54.dp)
            .padding(start = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundAction(EllaIcons.Close, R.string.common_exit_selection, size = 38, action = onClose)
        Label(
            text = title,
            size = 16f,
            color = browseInk,
            bold = true,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier)
        )
        actions()
    }
}

@Composable
internal fun <T> PlaylistOrdering(fields: List<DirectionalSortModeField<T>>, selected: T, choose: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val active = fields.firstOrNull { selected == it.ascendingMode || selected == it.descendingMode }
    Box {
        Row(Modifier.height(44.dp).clickable { expanded = true }, verticalAlignment = Alignment.CenterVertically) {
            Label(active?.text ?: stringResource(R.string.common_sort_random), 12f, modifier = Modifier.padding(end = 4.dp))
            Icon(EllaIcons.Sort, stringResource(R.string.common_sort), Modifier.size(20.dp), tint = browseMuted)
        }
        if (expanded) BrowsePopup({ expanded = false }) {
            fields.forEach { field ->
                val desc = selected == field.descendingMode
                val next = if (desc) field.ascendingMode else field.descendingMode
                MenuLine(field.text, if (desc) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, field == active) {
                    val target = if (field == active) next else field.ascendingMode ?: field.descendingMode
                    if (target != null) choose(target)
                    expanded = false
                }
            }
        }
    }
}

@Composable
internal fun PlaylistBlank(message: Int, create: (() -> Unit)? = null, onImport: (() -> Unit)? = null, add: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(top = 45.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(if (message == R.string.pl_love) EllaIcons.FavoriteOutline else EllaIcons.Playlist, null,
            Modifier.size(44.dp), tint = browseMuted.copy(.55f))
        Label(stringResource(message), 14f, modifier = Modifier.padding(vertical = 15.dp), lines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (create != null) Label(stringResource(if (add) R.string.pl_add else R.string.playlist_create_title),
                14f, browsePaper, true, Modifier.clip(CircleShape).background(browseInk).clickable(onClick = create)
                    .padding(horizontal = 19.dp, vertical = 11.dp))
            if (onImport != null) Label(stringResource(R.string.playlist_import_title), 14f, browseInk, true,
                Modifier.clip(CircleShape).background(browseInk.copy(.065f)).clickable(onClick = onImport)
                    .padding(horizontal = 19.dp, vertical = 11.dp))
        }
    }
}

@Composable
internal fun PlaylistSearch(
    query: String,
    placeholder: Int,
    onClose: (() -> Unit)? = null,
    autoFocus: Boolean = false,
    change: (String) -> Unit
) {
    BrowseSearchBar(
        query = query,
        onQueryChange = change,
        placeholder = stringResource(placeholder),
        onClose = onClose,
        autoFocus = autoFocus
    )
}

@Composable
internal fun PlaylistAddTracks(vm: MainViewModel, target: UserPlaylist, dismiss: () -> Unit) {
    val catalog by vm.librarySources.catalog.collectAsState()
    val lists by vm.playlists.collectAsState()
    val existing = lists.firstOrNull { it.id == target.id } ?: target
    val added = remember(existing, catalog) { existing.trackKeys(catalog.pairedKeys) }
    var selected by remember(target.id) { mutableStateOf(emptySet<String>()) }
    var query by remember { mutableStateOf("") }
    val songs = remember(catalog) { catalog.tracks(MusicScope.All).distinctBy { it.playlistIdentityKey() } }
    val matches = remember(songs, query) {
        val q = query.trim()
        if (q.isBlank()) songs else songs.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }
    }
    val keys = remember(matches, added) { matches.map { it.playlistIdentityKey() }.toSet() - added }
    val all = keys.isNotEmpty() && selected.containsAll(keys)
    EllaMiuixBottomSheet(show = true, enableNestedScroll = false, title = stringResource(R.string.pl_add), onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.78f).imePadding()) {
            PlaylistSearch(query, R.string.pl_pick_query) { query = it }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(existing.name, 14f, browseInk, true, Modifier.weight(1f))
                Label(stringResource(if (all) R.string.common_deselect_all else R.string.common_select_all), 13f, browseRed, true,
                    Modifier.clickable { selected = if (all) selected - keys else selected + keys }.padding(8.dp))
            }
            LazyColumn(Modifier.weight(1f)) {
                if (matches.isEmpty()) item { PlaylistBlank(R.string.browse_empty) }
                items(matches, key = { it.playlistIdentityKey() }) { song ->
                    val key = song.playlistIdentityKey()
                    val disabled = key in added
                    Row(Modifier.fillMaxWidth().clickable(enabled = !disabled) {
                        selected = if (key in selected) selected - key else selected + key
                    }.padding(horizontal = 18.dp).height(61.dp), verticalAlignment = Alignment.CenterVertically) {
                        BrowseCover(song, vm, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Label(song.title, 14f, if (disabled) browseMuted else browseInk, true)
                            Label(song.artist, 12f)
                        }
                        if (disabled) Label(stringResource(R.string.pl_added), 12f)
                        else Icon(if (key in selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null,
                            Modifier.size(22.dp), tint = if (key in selected) browseRed else browseMuted)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(14.dp).height(45.dp).clip(CircleShape)
                .background(if (selected.isEmpty()) browseMuted else browseInk)
                .clickable(enabled = selected.isNotEmpty()) {
                    vm.addSongsToPlaylist(target.id, songs.filter { it.playlistIdentityKey() in selected })
                    dismiss()
                }, contentAlignment = Alignment.Center) {
                Label(stringResource(R.string.pl_confirm, selected.size), 15f, browsePaper, true)
            }
        }
    }
}

@Composable
internal fun PlaylistOverview(vm: MainViewModel, list: UserPlaylist, tracks: List<Song>, plays: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        PlaylistArt(vm, tracks, list.isFavorites, Modifier.fillMaxWidth(.39f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)))
        Column(Modifier.padding(start = 16.dp)) {
            val label = when {
                list.isFavorites -> R.string.pl_saved
                list.isRemote -> R.string.browse_server
                list.isFiveStarRating -> R.string.playlist_five_star_name
                else -> R.string.pl_local
            }
            Label(if (list.isFavorites) stringResource(R.string.playlist_favorites_default_name) else list.name,
                21f, browseInk, true, lines = 2)
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(when {
                    list.isFavorites -> EllaIcons.FavoriteFill
                    list.isRemote -> Icons.Default.Cloud
                    list.isFiveStarRating -> Icons.Default.Star
                    else -> Icons.Default.Smartphone
                }, null, Modifier.size(14.dp), tint = if (list.isFavorites) browseRed else browseMuted)
                Label(stringResource(label) + if (list.isRemote && !list.remoteWritable) " · " + stringResource(R.string.pl_read) else "",
                    12f, modifier = Modifier.padding(start = 4.dp))
            }
            Label(stringResource(R.string.playlist_detail_summary_basic, tracks.size, lengthLabel(tracks)), 12f)
            val date = remember(list.updatedAt) {
                java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(list.updatedAt))
            }
            val stats = listOfNotNull(if (list.updatedAt > 0 && tracks.isNotEmpty()) stringResource(R.string.pl_updated, date) else null,
                if (plays > 0) stringResource(R.string.pl_plays, plays) else null)
            if (stats.isNotEmpty()) Label(stats.joinToString(" · "), 11.5f, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
internal fun PlaylistTabs(count: Int, available: Int, offline: Boolean, select: (Boolean) -> Unit,
    order: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().background(browsePaper).height(53.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        listOf(R.string.browse_songs, R.string.browse_offline).forEachIndexed { i, res ->
            val active = (i == 1) == offline
            Column(Modifier.clickable { select(i == 1) }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(res), 16f, if (active) browseInk else browseMuted, true)
                    Label((if (i == 0) count else available).toString(), 12f, modifier = Modifier.padding(start = 4.dp))
                }
                Spacer(Modifier.padding(top = 6.dp).width(19.dp).height(3.dp).background(if (active) browseRed else Color.Transparent, CircleShape))
            }
            if (i == 0) Spacer(Modifier.width(18.dp))
        }
        Spacer(Modifier.weight(1f))
        order()
    }
}
