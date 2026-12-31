package com.ella.music.ui.home

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.LibraryAlbumAggregator
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.RawWaveformCache
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.player.PlaybackService
import com.ella.music.viewmodel.currentLyricIndexAt
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.model.Album
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.AudioQualityListBadge
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.ui.player.PlayerPalette
import com.ella.music.ui.player.CompactKaraokeLine
import com.ella.music.ui.player.rememberLyricFramePosition
import com.ella.music.ui.player.withPlayerFauxWordTiming
import com.ella.music.ui.player.loadPaletteCoverBitmap
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal const val HOME_TRACK_LIMIT = 5

internal enum class HomeTrackTab {
    Recent,
    Frequent
}

internal data class EditorialAlbumItem(
    val album: Album,
    val representativeSong: Song,
    val latestAddedKey: Long
)

internal data class HomeAlbumShelfData(
    val items: List<EditorialAlbumItem>,
    val totalAlbumCount: Int
)

internal data class EditorialRecentSongItem(
    val song: Song,
    val playedAtMs: Long
)

internal data class EditorialFrequentSongItem(
    val song: Song,
    val playCount: Int,
    val isFavorite: Boolean
)

internal data class RelativeTimeLabels(
    val justNow: String,
    val minutesAgo: (Int) -> String,
    val hoursAgo: (Int) -> String,
    val yesterday: String,
    val daysAgo: (Int) -> String
)

internal fun buildSongWaveformHeights(songKey: String, barCount: Int = 38): List<Float> {
    if (barCount <= 0) return emptyList()
    val seed = (songKey.hashCode().toLong() and 0x7FFFFFFFL) % 97L + 7L
    return List(barCount) { i ->
        val t = if (barCount == 1) 0.5f else i.toFloat() / (barCount - 1)
        val envelope = 0.44f + 0.56f * sin(PI * t).toFloat()
        val v1 = abs(sin((i + seed) * 0.72)).toFloat()
        val v2 = abs(cos(i * 1.35 + seed * 0.4)).toFloat()
        (0.22f + 0.78f * envelope * (0.40f + 0.60f * (v1 * 0.65f + v2 * 0.35f)))
            .coerceIn(0.20f, 1.0f)
    }
}

/**
 * Tradeoff A for Home's Recently Added Albums shelf:
 * - When a Navidrome server library exists, Home stays strictly on curated Navidrome albums.
 * - In pure local mode (no Navidrome server tracks), Home falls back to structured local albums
 *   while still filtering out loose untagged tracks.
 */
internal fun buildHomeAlbumShelfData(
    catalog: MusicCatalog,
    libraryAlbums: List<Album>,
    librarySongs: List<Song>,
    limit: Int = 10
): HomeAlbumShelfData {
    val (albumsSource, songsSource) = if (catalog.server.isNotEmpty()) {
        val structuredServer = catalog.structuredTracks(MusicScope.All, forArtists = false)
        val effectiveSongs = librarySongs.ifEmpty { structuredServer }
        val effectiveAlbums = libraryAlbums.ifEmpty { LibraryAlbumAggregator.toAlbums(structuredServer) }
        effectiveAlbums to effectiveSongs
    } else {
        val structuredLocal = catalog.structuredTracks(MusicScope.All, forArtists = false)
        LibraryAlbumAggregator.toAlbums(structuredLocal) to structuredLocal
    }
    val items = buildRecentlyAddedAlbums(albums = albumsSource, songs = songsSource, limit = limit)
    return HomeAlbumShelfData(items = items, totalAlbumCount = albumsSource.size)
}

internal fun buildRecentlyAddedAlbums(
    albums: List<Album>,
    songs: List<Song>,
    limit: Int = 10
): List<EditorialAlbumItem> {
    if (albums.isEmpty() || songs.isEmpty()) return emptyList()
    val songsByIdentityId = songs.groupBy { it.albumIdentityId() }
    val songsByAlbumId = songs.groupBy { it.albumId }
    val songsByAlbumName = songs.groupBy { it.album.trim().lowercase(Locale.ROOT) }
    return albums.mapNotNull { album ->
        val candidates = songsByIdentityId[album.id]
            ?: songsByAlbumId[album.id]
            ?: songsByAlbumName[album.name.trim().lowercase(Locale.ROOT)]
            ?: return@mapNotNull null
        val newest = candidates.maxWithOrNull(
            compareBy<Song> { it.dateAdded }.thenBy { it.dateModified }.thenBy { it.id }
        ) ?: return@mapNotNull null
        val sortKey = maxOf(newest.dateAdded, newest.dateModified)
        EditorialAlbumItem(
            album = album,
            representativeSong = newest,
            latestAddedKey = sortKey
        )
    }
        .sortedWith(
            compareByDescending<EditorialAlbumItem> { it.latestAddedKey }
                .thenByDescending { it.album.yearInt }
                .thenBy { it.album.name.lowercase(Locale.ROOT) }
        )
        .take(limit)
}

internal fun buildRecentlyPlayedItems(
    songs: List<Song>,
    history: List<PlaybackHistoryEntry>,
    limit: Int = HOME_TRACK_LIMIT
): List<EditorialRecentSongItem> {
    if (songs.isEmpty() || history.isEmpty()) return emptyList()
    val songsById = songs.associateBy(Song::id)
    val seen = HashSet<Pair<Long, String>>()
    val out = ArrayList<EditorialRecentSongItem>(limit)
    history.sortedByDescending { it.playedAt }.forEach { entry ->
        if (out.size >= limit) return@forEach
        val song = songsById[entry.songId] ?: songs.firstOrNull { candidate ->
            candidate.title.equals(entry.title, ignoreCase = true) &&
                candidate.artist.equals(entry.artist, ignoreCase = true) &&
                candidate.album.equals(entry.album, ignoreCase = true)
        } ?: return@forEach
        if (seen.add(song.id to song.path)) {
            out.add(EditorialRecentSongItem(song = song, playedAtMs = entry.playedAt))
        }
    }
    return out
}

internal fun buildMostPlayedItems(
    songs: List<Song>,
    stats: List<SongPlaybackStats>,
    favoriteKeys: Set<String>,
    limit: Int = HOME_TRACK_LIMIT
): List<EditorialFrequentSongItem> {
    if (songs.isEmpty()) return emptyList()
    val songsById = songs.associateBy(Song::id)
    val seen = HashSet<Pair<Long, String>>()
    val out = ArrayList<EditorialFrequentSongItem>(limit)

    stats
        .asSequence()
        .filter { it.playCount > 0 }
        .sortedWith(
            compareByDescending<SongPlaybackStats> { it.playCount }
                .thenByDescending { it.lastPlayedAt }
        )
        .forEach { stat ->
            if (out.size >= limit) return@forEach
            val song = songsById[stat.songId] ?: songs.firstOrNull { candidate ->
                candidate.title.equals(stat.title, ignoreCase = true) &&
                    candidate.artist.equals(stat.artist, ignoreCase = true) &&
                    candidate.album.equals(stat.album, ignoreCase = true)
            } ?: return@forEach
            if (seen.add(song.id to song.path)) {
                out.add(
                    EditorialFrequentSongItem(
                        song = song,
                        playCount = stat.playCount,
                        isFavorite = song.playlistIdentityKey() in favoriteKeys
                    )
                )
            }
        }

    // Fallback to starred songs when play history is still sparse.
    if (out.size < limit && favoriteKeys.isNotEmpty()) {
        songs.forEach { song ->
            if (out.size >= limit) return@forEach
            if (song.playlistIdentityKey() in favoriteKeys && seen.add(song.id to song.path)) {
                out.add(EditorialFrequentSongItem(song = song, playCount = 0, isFavorite = true))
            }
        }
    }
    return out
}

internal fun formatHomeRelativeTime(
    playedAtMs: Long,
    nowMs: Long,
    labels: RelativeTimeLabels
): String {
    if (playedAtMs <= 0L) return ""
    val diffMs = (nowMs - playedAtMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    if (minutes < 2L) return labels.justNow
    if (minutes < 60L) return labels.minutesAgo(minutes.toInt())
    val hours = minutes / 60L
    if (hours < 24L) return labels.hoursAgo(hours.toInt())
    val days = hours / 24L
    if (days == 1L) return labels.yesterday
    return labels.daysAgo(days.toInt())
}

internal fun formatHomeDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

internal fun deriveHeroGradientColors(seedColor: Color?): List<Color> {
    if (seedColor == null) {
        return listOf(Color(0xFF27151C), Color(0xFF5D2129), Color(0xFF201722))
    }
    val (hue, rawSat) = rgbToHueSat(seedColor.red, seedColor.green, seedColor.blue)
    val sat = rawSat.coerceIn(0.24f, 0.62f)
    val darkStart = hslToColor(hue, (sat * 0.72f).coerceIn(0.18f, 0.50f), 0.13f)
    val richMid = hslToColor(hue, sat, 0.27f)
    val deepEnd = hslToColor((hue + 14f) % 360f, (sat * 0.65f).coerceIn(0.16f, 0.45f), 0.12f)
    return listOf(darkStart, richMid, deepEnd)
}

private fun rgbToHueSat(r: Float, g: Float, b: Float): Pair<Float, Float> {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f
    val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 352f // warm burgundy fallback for achromatic covers
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return ((h + 360f) % 360f) to s
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f)
    )
}

@Composable
internal fun rememberIsDeviceOffline(): Boolean {
    val context = LocalContext.current
    var isOffline by remember { mutableStateOf(!isCurrentlyOnline(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            onDispose {}
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isOffline = false
                }

                override fun onLost(network: Network) {
                    isOffline = !isCurrentlyOnline(context)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    isOffline = !hasInternet
                }
            }
            val registered = runCatching { cm.registerDefaultNetworkCallback(callback); true }.getOrDefault(false)
            onDispose {
                if (registered) {
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
    }
    return isOffline
}

private fun isCurrentlyOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

@Composable
internal fun OfflineDownloadsBanner(
    offlineCount: Int,
    downloadedCount: Int = offlineCount,
    phoneCount: Int = 0,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0x26EBA848) else Color(0xFFF7ECDD)
    val ink = if (isDark) Color(0xFFF2BE70) else Color(0xFF8C5519)
    val bannerText = when {
        phoneCount > 0 && downloadedCount > 0 ->
            stringResource(R.string.home_offline_banner_mixed, offlineCount, downloadedCount, phoneCount)
        phoneCount > 0 ->
            stringResource(R.string.home_offline_banner_phone, phoneCount)
        else ->
            stringResource(R.string.home_offline_banner, downloadedCount)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = EllaIcons.Download,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = bannerText,
                color = ink,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = EllaIcons.ChevronForward,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
internal fun HomeNowPlayingWaveformHero(
    song: Song?,
    isCurrentSongLoaded: Boolean,
    isFavorite: Boolean,
    animate: Boolean,
    controlsModifier: Modifier,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    lyrics: List<LyricLine>,
    currentLyricIndex: Int,
    downloadedRevision: Long,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onCardClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSeekProgress: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (song == null) return
    val context = LocalContext.current
    val coverState = rememberSongArtworkState(
        song = song,
        albumArtUri = mainViewModel.getAlbumArtUri(song.albumId),
        loadCoverArt = mainViewModel::getCoverArtBitmap,
        usage = ArtworkUsage.ListThumbnail,
        showDefaultWhenMissing = true,
        loadOriginalCoverArt = mainViewModel::getOriginalCoverModel
    )
    val coverSeed by produceState<Color?>(initialValue = null, song.id, song.path) {
        value = withContext(Dispatchers.IO) {
            val bitmap = playerViewModel.getCoverArtBitmap(song)
                ?: loadPaletteCoverBitmap(context, song)
            PlayerPalette.seedColor(bitmap)
        }
    }
    val audioInfo by produceState<AudioInfo?>(initialValue = null, song.id) {
        value = withContext(Dispatchers.IO) { runCatching { mainViewModel.getAudioInfo(song) }.getOrNull() }
    }
    val isDownloaded by produceState(initialValue = false, song.id, downloadedRevision) {
        value = withContext(Dispatchers.IO) { RemoteAudioCache.isDownloaded(song) }
    }

    val targetColors = remember(coverSeed) { deriveHeroGradientColors(coverSeed) }
    val gradStart by animateColorAsState(targetColors[0], tween(420), label = "heroStart")
    val gradMid by animateColorAsState(targetColors[1], tween(420), label = "heroMid")
    val gradEnd by animateColorAsState(targetColors[2], tween(420), label = "heroEnd")

    val totalDurationMs = when {
        isCurrentSongLoaded && durationMs > 0L -> durationMs
        song.duration > 0L -> song.duration
        else -> 0L
    }
    val effectivePosMs = if (isCurrentSongLoaded) currentPositionMs.coerceAtLeast(0L) else 0L
    var draggingRatio by remember(song.id, song.path) { mutableStateOf<Float?>(null) }
    val liveRatio = if (totalDurationMs > 0L) {
        (effectivePosMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val displayRatio = draggingRatio ?: liveRatio
    val displayPosMs = if (draggingRatio != null && totalDurationMs > 0L) {
        (totalDurationMs * displayRatio).toLong()
    } else {
        effectivePosMs
    }

    val quality = remember(audioInfo) { audioInfo?.let(::audioQualitySummary) }
    val qualityBadgeText = remember(audioInfo, isDownloaded, context) {
        buildList {
            val info = audioInfo
            if (info != null && info.sampleRate > 0) {
                if (info.bitDepth > 0) add("${info.bitDepth} bit")
                val rate = if (info.sampleRate % 1000 == 0) (info.sampleRate / 1000).toString()
                    else (info.sampleRate / 1000f).toString()
                add("$rate kHz")
            } else {
                quality?.compactLabel?.takeUnless { it == quality.listTag }?.let(::add)
            }
            if (isDownloaded) add(context.getString(R.string.home_downloaded_inline_tag))
        }.joinToString(" · ")
    }
    val previewIndex = if (draggingRatio != null) {
        currentLyricIndexAt(displayPosMs, lyrics, suppressLeadingZero = false).index
    } else currentLyricIndex
    val timedLyrics = remember(lyrics) { lyrics.withPlayerFauxWordTiming() }
    val lyric = timedLyrics.getOrNull(previewIndex)?.takeIf { isCurrentSongLoaded && !it.isOpeningMetadata }
    val preview = lyric?.text?.trim()?.takeIf { it.isNotEmpty() } ?: song.album
    val playing = isPlaying && isCurrentSongLoaded
    val playWhenReady by playerViewModel.playWhenReady.collectAsState()
    val waiting = isCurrentSongLoaded && playWhenReady && !playing
    val statusLabel = when {
        waiting -> stringResource(R.string.home_buffering)
        playing -> stringResource(R.string.home_now_playing)
        isCurrentSongLoaded && effectivePosMs > 0 -> stringResource(R.string.home_paused)
        isCurrentSongLoaded -> stringResource(R.string.home_continue_listening)
        else -> stringResource(R.string.home_ready_to_play)
    }
    val motion = remember(song.id, song.path) { HomeWaveformMotion() }
    LaunchedEffect(motion, playing, animate, draggingRatio != null) {
        if (!playing || !animate || draggingRatio != null) return@LaunchedEffect
        var lastFrame = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - lastFrame >= 30_000_000L) {
                    motion.advance(PlaybackService.playbackLevel(), now - lastFrame)
                    lastFrame = now
                }
            }
        }
    }

    val heroShape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = heroShape, ambientColor = gradMid, spotColor = gradMid)
            .clip(heroShape)
            .background(Brush.linearGradient(listOf(gradStart, gradMid, gradEnd)))
            .clickable(onClick = onCardClick)
    ) {
        SafeCoverImage(
            model = coverState.model,
            contentDescription = null,
            modifier = Modifier.matchParentSize().alpha(0.18f),
            contentScale = ContentScale.Crop,
            sizePx = 640,
            showDefaultPlaceholder = false
        )
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, gradEnd.copy(alpha = 0.83f))))
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(17.dp, 16.dp)) {
                    val step = size.width / 4
                    repeat(4) { i ->
                        val h = size.height * motion.meter(i)
                        drawRoundRect(
                            Color(0xFFBBD5FF), Offset(i * step, (size.height - h) / 2),
                            Size(step * 0.59f, h), CornerRadius(step / 2)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(statusLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                quality?.listTag?.let {
                    Text(
                        text = it, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = qualityBadgeText, color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SafeCoverImage(
                    model = coverState.model,
                    contentDescription = song.title,
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(13.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = song.title, color = Color.White, fontSize = 22.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist, color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        if (isCurrentSongLoaded) {
                            IconButton(onClick = playerViewModel::toggleCurrentSongFavorite) {
                                Icon(
                                    imageVector = if (isFavorite) EllaIcons.FavoriteFill else EllaIcons.FavoriteOutline,
                                    contentDescription = stringResource(
                                        if (isFavorite) R.string.common_unfavorite else R.string.common_favorite
                                    ),
                                    tint = if (isFavorite) Color(0xFFFFA5AE) else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    if (lyric != null && lyric.words.isNotEmpty() && lyric.text.isNotBlank()) {
                        key(song.id, song.path) {
                            val clock = rememberLyricFramePosition(
                                displayPosMs, playing = playing && draggingRatio == null, active = animate
                            )
                            CompactKaraokeLine(
                                lyric.text, lyric.words, clock, Color.White, 13, FontWeight.Medium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    } else {
                        Text(
                            text = preview, color = Color.White.copy(alpha = 0.94f),
                            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            key(song.id, song.path) {
                HomeWaveformSeekBar(
                    song = song,
                    progress = displayRatio,
                    motion = motion,
                    enabled = isCurrentSongLoaded && totalDurationMs > 0L,
                    onScrub = { draggingRatio = it },
                    onCommit = {
                        draggingRatio = null
                        onSeekProgress(it)
                    }
                )
            }
            Box(modifier = controlsModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = formatHomeDuration(displayPosMs), color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterStart)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = playerViewModel::skipToPrevious, enabled = isCurrentSongLoaded) {
                        Icon(
                            painterResource(R.drawable.ic_skip_previous), stringResource(R.string.common_previous),
                            tint = Color.White.copy(alpha = if (isCurrentSongLoaded) 1f else 0.4f),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onPlayPauseClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(42.dp).background(Color.White, CircleShape))
                        Icon(
                            imageVector = if (playing || waiting) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(if (playing || waiting) R.string.common_pause else R.string.common_play),
                            tint = gradEnd, modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = playerViewModel::skipToNext, enabled = isCurrentSongLoaded) {
                        Icon(
                            painterResource(R.drawable.ic_skip_next), stringResource(R.string.common_next),
                            tint = Color.White.copy(alpha = if (isCurrentSongLoaded) 1f else 0.4f),
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
                Text(
                    text = formatHomeDuration(totalDurationMs), color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

internal class HomeWaveformMotion {
    private var phase by mutableFloatStateOf(0f)
    private var level = 0f

    fun advance(peak: Float, elapsedNanos: Long) {
        level += (peak.coerceIn(0f, 1f) - level) * if (peak > level) 0.55f else 0.18f
        phase += elapsedNanos.coerceAtMost(80_000_000L) / 1_000_000_000f
    }

    fun meter(index: Int): Float =
        0.25f + 0.75f * abs(sin(phase * 6f + index * 1.1f)) * (0.6f + level * 0.4f)

    fun height(index: Int, base: Float, distance: Float): Float {
        val flow = (sin(index * 0.53f - phase * 4.4f) + cos(index * 0.26f + phase * 3.2f) + 2) * 0.25f
        val shape = 0.56f + 0.32f * sin(index * 0.62f) + 0.12f * cos(index * 2.41f)
        val energy = 0.42f + 0.58f * level
        val emphasis = (1f - distance * 7f).coerceAtLeast(0f)
        return (0.17f * base + (0.08f + 0.54f * flow + 0.52f * shape + 0.13f * emphasis) * energy)
            .coerceIn(0f, 1f)
    }
}

@Composable
private fun HomeWaveformSeekBar(
    song: Song,
    progress: Float,
    motion: HomeWaveformMotion,
    enabled: Boolean,
    onScrub: (Float?) -> Unit,
    onCommit: (Float) -> Unit
) {
    val context = LocalContext.current
    val count = 76
    val fallback = remember(song.id, song.path) {
        buildSongWaveformHeights("${song.id}:${song.title}:${song.path}", count).toFloatArray()
    }
    val bars by produceState(fallback, song.id, song.path) {
        // Reuse an existing scan without starting a second stream for the home screen.
        val cached = withContext(Dispatchers.IO) { RawWaveformCache.tryReadCached(context, song, count) }
        if (cached != null) {
            value = cached
        } else {
            RawWaveformCache.revision.collect {
                RawWaveformCache.peekAvailable(song, count)?.let { value = it }
            }
        }
    }
    val commit by rememberUpdatedState(onCommit)
    val scrub by rememberUpdatedState(onScrub)
    val label = stringResource(R.string.home_playback_position)
    val gestures = if (enabled) {
        Modifier.semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            setProgress { commit(it.coerceIn(0f, 1f)); true }
        }.pointerInput(Unit) {
            detectTapGestures { commit((it.x / size.width).coerceIn(0f, 1f)) }
        }.pointerInput(Unit) {
            var ratio = 0f
            detectHorizontalDragGestures(
                onDragStart = { ratio = (it.x / size.width).coerceIn(0f, 1f); scrub(ratio) },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                    scrub(ratio)
                },
                onDragEnd = { commit(ratio) },
                onDragCancel = { scrub(null) }
            )
        }
    } else Modifier
    Canvas(Modifier.fillMaxWidth().height(52.dp).then(gestures)) {
        val step = size.width / bars.size
        val width = step * 0.61f
        val cursor = progress * size.width
        bars.forEachIndexed { index, base ->
            val center = (index + 0.5f) * step
            val amplitude = motion.height(index, base, abs(center - cursor) / size.width)
            val height = 4.dp.toPx() + amplitude * 39.dp.toPx()
            drawRoundRect(
                color = if (center <= cursor) Color.White else Color.White.copy(alpha = 0.39f),
                topLeft = Offset(center - width / 2, (size.height - height) / 2),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2)
            )
        }
        val marker = 3.dp.toPx()
        drawRoundRect(
            color = Color.White,
            topLeft = Offset((cursor - marker / 2).coerceIn(0f, (size.width - marker).coerceAtLeast(0f)), 4.dp.toPx()),
            size = Size(marker, size.height - 8.dp.toPx()),
            cornerRadius = CornerRadius(marker / 2)
        )
    }
}

@Composable
internal fun HomeRecentAlbumsShelf(
    albums: List<EditorialAlbumItem>,
    totalAlbumCount: Int,
    mainViewModel: MainViewModel,
    isDark: Boolean,
    onAlbumClick: (Long) -> Unit,
    onSeeAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (albums.isEmpty()) return
    val titleColor = if (isDark) Color(0xFFF4F3F6) else Color(0xFF161519)
    val mutedColor = if (isDark) Color(0xFF98969F) else Color(0xFF76737B)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.home_recent_albums_title),
                color = titleColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAllClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_see_all_albums, totalAlbumCount),
                    color = mutedColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = EllaIcons.ChevronForward,
                    contentDescription = null,
                    tint = mutedColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums, key = { it.album.id }) { item ->
                EditorialAlbumShelfCard(
                    item = item,
                    mainViewModel = mainViewModel,
                    titleColor = titleColor,
                    mutedColor = mutedColor,
                    onClick = { onAlbumClick(item.album.id) }
                )
            }
        }
    }
}

@Composable
private fun EditorialAlbumShelfCard(
    item: EditorialAlbumItem,
    mainViewModel: MainViewModel,
    titleColor: Color,
    mutedColor: Color,
    onClick: () -> Unit
) {
    val coverState = rememberSongArtworkState(
        song = item.representativeSong,
        albumArtUri = mainViewModel.getAlbumArtUri(item.representativeSong.albumId),
        loadCoverArt = mainViewModel::getCoverArtBitmap,
        usage = ArtworkUsage.ListThumbnail,
        showDefaultWhenMissing = true,
        loadOriginalCoverArt = mainViewModel::getOriginalCoverModel
    )
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick)
    ) {
        SafeCoverImage(
            model = coverState.model,
            contentDescription = item.album.name,
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(15.dp)),
            contentScale = ContentScale.Crop
        )
        Text(
            text = item.album.name,
            color = titleColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp)
        )
        val displayArtist = item.album.artist.ifBlank {
            LibraryNormalizer.cleanedArtistText(item.representativeSong.artist)
        }.replace(" • ", " · ")
        Text(
            text = listOf(displayArtist, item.album.year)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            color = mutedColor,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp)
        )
    }
}

@Composable
internal fun HomeSongsTabbedSection(
    mode: HomeTrackTab,
    onModeChange: (HomeTrackTab) -> Unit,
    recentItems: List<EditorialRecentSongItem>,
    fallbackRecentSongs: List<Song>,
    frequentItems: List<EditorialFrequentSongItem>,
    catalog: MusicCatalog = MusicCatalog(emptyList()),
    currentSongId: Long?,
    downloadedRevision: Long,
    mainViewModel: MainViewModel,
    isDark: Boolean,
    onSongClick: (Song) -> Unit,
    onSongMore: (Song, Boolean) -> Unit = { _, _ -> },
    onSeeAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val titleColor = if (isDark) Color(0xFFF4F3F6) else Color(0xFF161519)
    val mutedColor = if (isDark) Color(0xFF98969F) else Color(0xFF76737B)
    val faintColor = if (isDark) Color(0xFF686670) else Color(0xFF9B98A0)
    val accentColor = if (isDark) Color(0xFFE0645E) else Color(0xFFC84B47)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF161519).copy(alpha = 0.065f)
    val context = LocalContext.current
    val relativeLabels = remember(context) {
        RelativeTimeLabels(
            justNow = context.getString(R.string.home_time_just_now),
            minutesAgo = { context.getString(R.string.home_time_minutes_ago, it) },
            hoursAgo = { context.getString(R.string.home_time_hours_ago, it) },
            yesterday = context.getString(R.string.home_time_yesterday),
            daysAgo = { context.getString(R.string.home_time_days_ago, it) }
        )
    }
    val nowMs = remember(recentItems) { System.currentTimeMillis() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // Editorial inline typography toggle header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InlineSectionTab(
                    label = stringResource(R.string.home_tab_recent_played),
                    selected = mode == HomeTrackTab.Recent,
                    activeColor = titleColor,
                    inactiveColor = faintColor,
                    indicatorColor = accentColor,
                    onClick = { onModeChange(HomeTrackTab.Recent) }
                )
                InlineSectionTab(
                    label = stringResource(R.string.home_tab_most_played),
                    selected = mode == HomeTrackTab.Frequent,
                    activeColor = titleColor,
                    inactiveColor = faintColor,
                    indicatorColor = accentColor,
                    onClick = { onModeChange(HomeTrackTab.Frequent) }
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAllClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (mode == HomeTrackTab.Recent) R.string.home_all_history
                        else R.string.home_listening_chart
                    ),
                    color = mutedColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = EllaIcons.ChevronForward,
                    contentDescription = null,
                    tint = mutedColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (mode) {
            HomeTrackTab.Recent -> {
                if (recentItems.isNotEmpty()) {
                    recentItems.forEachIndexed { index, item ->
                        EditorialHomeTrackRow(
                            song = item.song,
                            catalog = catalog,
                            isCurrent = item.song.id == currentSongId,
                            trailingText = formatHomeRelativeTime(item.playedAtMs, nowMs, relativeLabels),
                            showFavoriteHeart = false,
                            downloadedRevision = downloadedRevision,
                            mainViewModel = mainViewModel,
                            titleColor = titleColor,
                            activeTitleColor = accentColor,
                            mutedColor = mutedColor,
                            faintColor = faintColor,
                            showDivider = index < recentItems.lastIndex,
                            dividerColor = dividerColor,
                            onClick = { onSongClick(item.song) },
                            onMore = { onSongMore(item.song, true) }
                        )
                    }
                } else if (fallbackRecentSongs.isNotEmpty()) {
                    fallbackRecentSongs.forEachIndexed { index, song ->
                        EditorialHomeTrackRow(
                            song = song,
                            catalog = catalog,
                            isCurrent = song.id == currentSongId,
                            trailingText = formatHomeDuration(song.duration),
                            showFavoriteHeart = false,
                            downloadedRevision = downloadedRevision,
                            mainViewModel = mainViewModel,
                            titleColor = titleColor,
                            activeTitleColor = accentColor,
                            mutedColor = mutedColor,
                            faintColor = faintColor,
                            showDivider = index < fallbackRecentSongs.lastIndex,
                            dividerColor = dividerColor,
                            onClick = { onSongClick(song) },
                            onMore = { onSongMore(song, false) }
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.home_no_history),
                        color = mutedColor,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
            }

            HomeTrackTab.Frequent -> {
                if (frequentItems.isNotEmpty()) {
                    frequentItems.forEachIndexed { index, item ->
                        val trailing = if (item.playCount > 0) {
                            stringResource(R.string.home_play_count_times, item.playCount)
                        } else {
                            ""
                        }
                        EditorialHomeTrackRow(
                            song = item.song,
                            catalog = catalog,
                            isCurrent = item.song.id == currentSongId,
                            trailingText = trailing,
                            showFavoriteHeart = item.isFavorite,
                            downloadedRevision = downloadedRevision,
                            mainViewModel = mainViewModel,
                            titleColor = titleColor,
                            activeTitleColor = accentColor,
                            mutedColor = mutedColor,
                            faintColor = faintColor,
                            showDivider = index < frequentItems.lastIndex,
                            dividerColor = dividerColor,
                            onClick = { onSongClick(item.song) },
                            onMore = { onSongMore(item.song, false) }
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.home_no_frequent_songs),
                        color = mutedColor,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineSectionTab(
    label: String,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    indicatorColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = if (selected) activeColor else inactiveColor,
            fontSize = if (selected) 18.sp else 15.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) indicatorColor else Color.Transparent)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorialHomeTrackRow(
    song: Song,
    catalog: MusicCatalog,
    isCurrent: Boolean,
    trailingText: String,
    showFavoriteHeart: Boolean,
    downloadedRevision: Long,
    mainViewModel: MainViewModel,
    titleColor: Color,
    activeTitleColor: Color,
    mutedColor: Color,
    faintColor: Color,
    showDivider: Boolean,
    dividerColor: Color,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val isLocalPhone = catalog.local(song)
    val folderLabel = catalog.folderOf(song)
    val coverState = rememberSongArtworkState(
        song = song,
        albumArtUri = mainViewModel.getAlbumArtUri(song.albumId),
        loadCoverArt = mainViewModel::getCoverArtBitmap,
        usage = ArtworkUsage.ListThumbnail,
        showDefaultWhenMissing = true,
        loadOriginalCoverArt = mainViewModel::getOriginalCoverModel
    )
    val audioInfo by produceState<AudioInfo?>(initialValue = null, song.id) {
        value = withContext(Dispatchers.IO) { runCatching { mainViewModel.getAudioInfo(song) }.getOrNull() }
    }
    val qualityTag = audioInfo?.let { audioQualitySummary(it).listTag }
    val isDownloaded by produceState(initialValue = false, song.id, downloadedRevision) {
        value = withContext(Dispatchers.IO) { RemoteAudioCache.isDownloaded(song) }
    }
    val dlAccent = if (MiuixTheme.colorScheme.background.luminance() < 0.5f) {
        Color(0xFF72A2FF)
    } else {
        Color(0xFF2E6CF6)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onClick, onLongClick = onMore)
                .padding(start = 2.dp, top = 8.dp, bottom = 8.dp, end = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SafeCoverImage(
                model = coverState.model,
                contentDescription = song.title,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (isCurrent) activeTitleColor else titleColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (isLocalPhone) {
                        Icon(
                            imageVector = Icons.Default.Smartphone,
                            contentDescription = stringResource(R.string.browse_phone),
                            tint = Color(0xFF597BD1),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (!qualityTag.isNullOrBlank()) {
                        AudioQualityListBadge(qualityTag)
                        Spacer(Modifier.width(5.dp))
                    }
                    val artistLabel = LibraryNormalizer.cleanedArtistText(song.artist)
                        .ifBlank { stringResource(R.string.player_unknown_artist) }
                        .replace(" • ", " · ")
                    val secondaryText = if (!song.hasStructuredAlbum() && folderLabel.isNotBlank()) {
                        "$artistLabel · $folderLabel"
                    } else {
                        artistLabel
                    }
                    Text(
                        text = secondaryText,
                        color = mutedColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isDownloaded) {
                        Text(
                            text = " · ${stringResource(R.string.home_downloaded_inline_tag)}",
                            color = dlAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
            if (showFavoriteHeart || trailingText.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showFavoriteHeart) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_notification_favorite_filled),
                            contentDescription = null,
                            tint = Color(0xFFD9535E),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (trailingText.isNotBlank()) {
                        Text(
                            text = trailingText,
                            color = faintColor,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
            RoundAction(Icons.Default.MoreVert, R.string.browse_details, tint = faintColor, size = 32, action = onMore)
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 60.dp)
                    .height(0.6.dp)
                    .background(dividerColor)
            )
        }
    }
}
