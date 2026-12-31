package com.ella.music.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

internal val browsePaper: Color @Composable get() =
    if (MiuixTheme.colorScheme.background.luminance() < .5f) Color(0xFF0E0F13) else Color(0xFFFAF9F6)
internal val browseInk: Color @Composable get() = MiuixTheme.colorScheme.onSurface
internal val browseMuted: Color @Composable get() = if (browsePaper.luminance() > .5f) Color(0xFF767982) else Color(0xFFAAADB5)
internal val browseRed = Color(0xFFE45149)
internal val browseGreen = Color(0xFF18866B)
internal const val LibraryHeaderActionSize = 34

@Composable
internal fun BrowseSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    autoFocus: Boolean = false
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    if (autoFocus) {
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(browseInk.copy(.065f))
                .height(42.dp)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(EllaIcons.Search, null, Modifier.size(18.dp), tint = browseMuted)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 9.dp)
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = TextStyle(color = browseInk, fontSize = 14.sp),
                cursorBrush = SolidColor(browseRed),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                }),
                decorationBox = { input ->
                    if (query.isEmpty()) Label(placeholder, 14f)
                    input()
                }
            )
            if (query.isNotEmpty()) {
                RoundAction(EllaIcons.Close, R.string.common_clear, size = 30) { onQueryChange("") }
            }
        }
        if (onClose != null) {
            Label(
                text = stringResource(R.string.common_cancel),
                size = 14f,
                color = browseRed,
                bold = true,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        onClose()
                    }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
internal fun Label(
    text: String, size: Float = 13f, color: Color = browseMuted, bold: Boolean = false,
    modifier: Modifier = Modifier, lines: Int = 1
) {
    Text(text, modifier = modifier, color = color, fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun RoundAction(icon: ImageVector, label: Int, tint: Color = browseInk, size: Int = 40, action: () -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).clickable(onClick = action), contentAlignment = Alignment.Center) {
        Icon(icon, stringResource(label), Modifier.size(22.dp), tint = tint)
    }
}

@Composable
internal fun BrowseTabs(tabs: List<Int>, selected: Int, onTab: (Int) -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            tabs.forEachIndexed { i, res ->
                val active = selected == i
                Box(Modifier.height(46.dp).clickable { onTab(i) }, contentAlignment = Alignment.Center) {
                    Label(stringResource(res), if (active) 17f else 15f, if (active) browseInk else browseMuted, true)
                    if (active) Box(Modifier.align(Alignment.BottomCenter).size(17.dp, 3.dp).background(browseRed, CircleShape))
                }
            }
        }
        trailing()
    }
}

@Composable
internal fun BrowsePopup(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Popup(alignment = Alignment.TopEnd, offset = IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { 38.dp.roundToPx() }),
        onDismissRequest = close, properties = PopupProperties(focusable = true)) {
        Column(Modifier.width(228.dp).heightIn(max = 395.dp)
            .shadow(16.dp, RoundedCornerShape(21.dp)).background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = content)
    }
}

@Composable
internal fun MenuLine(title: String, icon: ImageVector, active: Boolean = false, hint: String = "", tap: () -> Unit) {
    val color = if (active) browseRed else browseInk
    Row(Modifier.fillMaxWidth().clickable(onClick = tap).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Label(title, 14f, color, true, Modifier.weight(1f))
        if (hint.isNotBlank()) Label(hint, 12f)
        if (active) Icon(EllaIcons.Ok, null, Modifier.size(17.dp), tint = color)
    }
}

@Composable
internal fun BrowseCover(song: Song, vm: MainViewModel, modifier: Modifier, artist: Boolean = false): Any? {
    val art = rememberSongArtworkState(song = song, albumArtUri = vm.getAlbumArtUri(song.albumId),
        loadCoverArt = vm::getCoverArtBitmap, usage = ArtworkUsage.ListThumbnail,
        showDefaultWhenMissing = true, loadOriginalCoverArt = vm::getOriginalCoverModel)
    val portrait by produceState<Any?>(null, song, artist) {
        if (artist) value = withContext(Dispatchers.IO) { vm.getArtistCoverModel(song) }
    }
    val model = portrait ?: art.model
    SafeCoverImage(model, null, modifier, contentScale = ContentScale.Crop)
    return model
}

@Composable
internal fun BrowseTrack(
    song: Song, vm: MainViewModel, catalog: MusicCatalog, current: Boolean, number: String? = null,
    title: String = song.title, checked: Boolean? = null,
    beforeMore: (@Composable () -> Unit)? = null,
    onPlay: () -> Unit, onLong: () -> Unit, onMore: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val badge by produceState<String?>(null, song) {
        value = withContext(Dispatchers.IO) { runCatching { audioQualitySummary(vm.getAudioInfo(song)).listTag }.getOrNull() }
    }
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onPlay, onLongClick = onLong)
        .padding(start = 18.dp, end = if (number == null) 14.dp else 7.dp).height(63.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (checked != null) {
            Icon(if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null,
                Modifier.size(24.dp), tint = if (checked) browseRed else browseMuted)
            if (number == null) {
                Spacer(Modifier.width(10.dp))
                BrowseCover(song, vm, Modifier.size(47.dp).clip(RoundedCornerShape(10.dp)))
            }
        } else if (number != null) {
            Box(Modifier.width(25.dp), contentAlignment = Alignment.CenterStart) {
                if (current) Icon(Icons.Default.Equalizer, null, Modifier.size(19.dp), tint = browseRed)
                else Label(number, 13f)
            }
        } else {
            BrowseCover(song, vm, Modifier.size(47.dp).clip(RoundedCornerShape(10.dp)))
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Label(title, 14.5f, if (current) browseRed else browseInk, true)
            val displayArtist = LibraryNormalizer.cleanedArtistText(song.artist)
                .ifBlank { stringResource(R.string.player_unknown_artist) }
                .replace(" • ", " · ")
            val displayPlace = LibraryNormalizer.cleanedAlbumText(song.album)
                .ifBlank { catalog.folderOf(song) }
            Row(Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (song.id in catalog.downloaded) Icon(EllaIcons.Download, stringResource(R.string.browse_downloads), Modifier.size(13.dp), tint = browseGreen)
                if (catalog.local(song)) Icon(Icons.Default.Smartphone, stringResource(R.string.browse_phone), Modifier.size(13.dp), tint = Color(0xFF597BD1))
                badge?.takeIf(String::isNotBlank)?.let { AudioQualityListBadge(it) }
                Label(if (number == null) listOf(displayArtist, displayPlace).filter(String::isNotBlank).joinToString(" · ") else displayArtist, 12f)
            }
        }
        Label(song.durationText, 12f)
        if (checked == null) {
            beforeMore?.invoke()
            RoundAction(Icons.Default.MoreVert, R.string.browse_details, size = 34, action = onMore)
        } else {
            trailing?.invoke()
        }
    }
}

internal data class Release(val album: Album, val tracks: List<Song>, val total: Int) {
    val credit = album.artist.ifBlank { tracks.first().artist }
    val duration = tracks.sumOf(Song::duration)
}

internal fun releasesFor(tracks: List<Song>, all: List<Song>): List<Release> {
    val structuredTracks = tracks.filter(Song::hasStructuredAlbum)
    if (structuredTracks.isEmpty()) return emptyList()
    val structuredAll = if (tracks === all) structuredTracks else all.filter(Song::hasStructuredAlbum)
    val byId = structuredTracks.groupBy { it.albumIdentityId() }
    val counts = if (structuredTracks === structuredAll) emptyMap() else structuredAll.groupingBy { it.albumIdentityId() }.eachCount()
    return LibraryAlbumAggregator.toAlbums(structuredTracks).map { album ->
        Release(album, byId.getValue(album.id).sortedForAlbumDetail(AlbumDetailSongSortMode.Track), counts[album.id] ?: album.songCount)
    }
}

internal fun browseNames(text: String) = text.split(" • ").flatMap(::splitArtistNames).distinct()
internal fun Song.credits() = browseNames(artist)
internal fun Song.members() = (credits() + browseNames(albumArtist)).distinct()
internal fun Song.byArtist(name: String) = members().any { it.equals(name, true) }

@Composable
internal fun ReleaseTile(release: Release, vm: MainViewModel, modifier: Modifier, compact: Boolean,
    open: () -> Unit, play: () -> Unit) {
    val album = release.album
    Column(modifier.clickable(onClick = open)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(15.dp))) {
            BrowseCover(release.tracks.first(), vm, Modifier.fillMaxSize())
            if (!compact) Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(.52f), CircleShape)) {
                RoundAction(Icons.Default.PlayArrow, R.string.browse_play, Color.White, 35, play)
            }
        }
        Label(album.name, 14f, browseInk, true, Modifier.padding(top = 6.dp))
        if (!compact && release.credit.isNotBlank()) Label(release.credit, 12f)
        val count = if (release.total == album.songCount) stringResource(R.string.browse_tracks, album.songCount)
            else stringResource(R.string.browse_available, album.songCount, release.total)
        Label(listOf(album.year, count).filter(String::isNotBlank).joinToString(" · "), 11.5f)
    }
}

internal fun LazyListScope.releaseGrid(releases: List<Release>, vm: MainViewModel, columns: Int,
    open: (Long) -> Unit, play: (List<Song>) -> Unit) {
    items(releases.chunked(columns)) { row ->
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 20.dp, bottom = 17.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            row.forEach { release ->
                ReleaseTile(release, vm, Modifier.weight(1f), false, { open(release.album.id) }, { play(release.tracks) })
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
