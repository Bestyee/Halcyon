package com.ella.music.ui.home

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.model.Album
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.AudioQualityListBadge
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.ui.player.PlayerPalette
import com.ella.music.ui.player.loadPaletteCoverBitmap
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class HomeTrackTab {
    Recent,
    Frequent
}

internal data class EditorialAlbumItem(
    val album: Album,
    val representativeSong: Song,
    val latestAddedKey: Long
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

internal fun buildRecentlyAddedAlbums(
    albums: List<Album>,
    songs: List<Song>,
    limit: Int = 10
): List<EditorialAlbumItem> {
    if (albums.isEmpty() || songs.isEmpty()) return emptyList()
    val songsByAlbumId = songs.groupBy { it.albumId }
    val songsByAlbumName = songs.groupBy { it.album.trim().lowercase(Locale.ROOT) }
    return albums.mapNotNull { album ->
        val candidates = songsByAlbumId[album.id]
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
    limit: Int = 5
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
    limit: Int = 5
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
    downloadedCount: Int,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0x26EBA848) else Color(0xFFF7ECDD)
    val ink = if (isDark) Color(0xFFF2BE70) else Color(0xFF8C5519)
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
                text = stringResource(R.string.home_offline_banner, downloadedCount),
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
    var draggingRatio by remember(song.id) { mutableStateOf<Float?>(null) }
    val liveRatio = if (totalDurationMs > 0L) {
        (effectivePosMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val displayRatio = draggingRatio ?: liveRatio
    val displayPosMs = if (draggingRatio != null && totalDurationMs > 0L) {
        (totalDurationMs * displayRatio).toLong()
    } else {
        effectivePosMs
    }

    val qualityBadgeText = remember(audioInfo, isDownloaded, context) {
        val summary = audioInfo?.let { audioQualitySummary(it) }
        val parts = buildList {
            summary?.listTag?.takeIf { it.isNotBlank() }?.let { add(it) }
            summary?.compactLabel?.takeIf { it.isNotBlank() && it != summary.listTag }?.let { add(it) }
            if (isDownloaded) add(context.getString(R.string.home_downloaded_inline_tag))
        }
        parts.joinToString(" · ")
    }

    val currentLyricPreview = remember(lyrics, currentLyricIndex, isCurrentSongLoaded) {
        if (!isCurrentSongLoaded || lyrics.isEmpty()) return@remember null
        val line = lyrics.getOrNull(currentLyricIndex.coerceIn(0, lyrics.lastIndex))
            ?: lyrics.firstOrNull { !it.isOpeningMetadata && it.text.isNotBlank() }
            ?: return@remember null
        val primary = line.text.trim()
        val trans = line.translation?.trim()?.takeIf { it.isNotBlank() && it != primary }
        when {
            primary.isBlank() -> null
            trans != null -> "$primary · $trans"
            else -> primary
        }
    }

    val waveformHeights = remember(song.id, song.path) {
        buildSongWaveformHeights("${song.id}:${song.title}:${song.path}", barCount = 38)
    }
    val statusLabel = when {
        isCurrentSongLoaded && isPlaying -> stringResource(R.string.home_now_playing)
        isCurrentSongLoaded -> stringResource(R.string.home_continue_listening)
        else -> stringResource(R.string.home_ready_to_play)
    }

    val pulseTransition = rememberInfiniteTransition(label = "heroPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dotAlpha"
    )
    val headScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(780, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "headScale"
    )

    val heroShape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = heroShape, ambientColor = gradMid, spotColor = gradMid)
            .clip(heroShape)
            .background(Brush.linearGradient(listOf(gradStart, gradMid, gradEnd)))
            .clickable(onClick = onCardClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top status + audio quality row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCurrentSongLoaded && isPlaying) {
                                    Color(0xFFFF8E96).copy(alpha = dotAlpha)
                                } else {
                                    Color.White.copy(alpha = 0.58f)
                                }
                            )
                    )
                    Text(
                        text = statusLabel,
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (qualityBadgeText.isNotBlank()) {
                    Text(
                        text = qualityBadgeText,
                        color = Color.White.copy(alpha = 0.84f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.11f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Main cover + track info + circular Play/Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SafeCoverImage(
                    model = coverState.model,
                    contentDescription = song.title,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(13.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(song.artist, song.album)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    if (!currentLyricPreview.isNullOrBlank()) {
                        Text(
                            text = currentLyricPreview,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.95f))
                        .clickable(onClick = onPlayPauseClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCurrentSongLoaded && isPlaying) EllaIcons.Pause else EllaIcons.Play,
                        contentDescription = stringResource(
                            if (isCurrentSongLoaded && isPlaying) R.string.common_pause else R.string.common_play
                        ),
                        tint = Color(0xFF1A181D),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(Modifier.height(13.dp))

            // Interactive 38-bar audio waveform + timestamps
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = formatHomeDuration(displayPosMs),
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
                HomeWaveformSeekBar(
                    bars = waveformHeights,
                    progress = displayRatio,
                    isPlaying = isCurrentSongLoaded && isPlaying,
                    headScale = if (isCurrentSongLoaded && isPlaying) headScale else 1f,
                    onScrub = { ratio -> draggingRatio = ratio },
                    onCommit = { ratio ->
                        draggingRatio = null
                        onSeekProgress(ratio)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                )
                Text(
                    text = formatHomeDuration(totalDurationMs),
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun HomeWaveformSeekBar(
    bars: List<Float>,
    progress: Float,
    isPlaying: Boolean,
    headScale: Float,
    onScrub: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastRatio by remember { mutableFloatStateOf(progress) }
    Canvas(
        modifier = modifier
            .pointerInput(bars.size) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onCommit(ratio)
                    }
                }
            }
            .pointerInput(bars.size) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (size.width > 0) {
                            lastRatio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrub(lastRatio)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            lastRatio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrub(lastRatio)
                        }
                    },
                    onDragEnd = { onCommit(lastRatio) },
                    onDragCancel = { onCommit(lastRatio) }
                )
            }
    ) {
        if (bars.isEmpty() || size.width <= 0f || size.height <= 0f) return@Canvas
        val count = bars.size
        val gap = 2.6.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val playedCount = (progress * count).roundToInt().coerceIn(0, count)
        val headIndex = (playedCount - 1).coerceAtLeast(0)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        bars.forEachIndexed { index, amp ->
            val isPlayed = index < playedCount
            val isHead = isPlayed && index == headIndex && isPlaying
            val rawHeight = (size.height * amp * if (isHead) headScale else 1f)
                .coerceIn(4.dp.toPx(), size.height)
            val top = (size.height - rawHeight) / 2f
            val left = index * (barWidth + gap)
            val color = when {
                isHead -> Color.White
                isPlayed -> Color.White.copy(alpha = 0.92f)
                else -> Color.White.copy(alpha = 0.27f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, rawHeight),
                cornerRadius = radius
            )
        }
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
            .clip(RoundedCornerShape(16.dp))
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
        Text(
            text = listOf(item.album.artist, item.album.year)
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
    currentSongId: Long?,
    downloadedRevision: Long,
    mainViewModel: MainViewModel,
    isDark: Boolean,
    onSongClick: (Song) -> Unit,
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
                            onClick = { onSongClick(item.song) }
                        )
                    }
                } else if (fallbackRecentSongs.isNotEmpty()) {
                    fallbackRecentSongs.forEachIndexed { index, song ->
                        EditorialHomeTrackRow(
                            song = song,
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
                            onClick = { onSongClick(song) }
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
                            onClick = { onSongClick(item.song) }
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

@Composable
private fun EditorialHomeTrackRow(
    song: Song,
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
    onClick: () -> Unit
) {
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
                .clickable(onClick = onClick)
                .padding(vertical = 8.dp, horizontal = 2.dp),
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
                    if (!qualityTag.isNullOrBlank()) {
                        AudioQualityListBadge(qualityTag)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = song.artist.ifBlank { stringResource(R.string.player_unknown_artist) },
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
                Spacer(Modifier.width(8.dp))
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
