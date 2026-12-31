package com.ella.music.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.formatBitRate
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.normalizedAudioFormat
import com.ella.music.data.normalizedBitDepth
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SongMoreActionSheet(
    song: Song,
    coverModel: Any?,
    audioInfo: AudioInfo?,
    isFavorite: Boolean,
    isRemoteCacheable: Boolean,
    isDownloaded: Boolean,
    hasLocalMirror: Boolean = false,
    isLocalOnly: Boolean,
    effectiveFileSize: Long = song.fileSize,
    folderLabel: String,
    artistHint: String,
    albumHint: String,
    showAddToQueue: Boolean,
    extraTopContent: (@Composable ColumnScope.() -> Unit)?,
    onPreviewCover: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onArtist: (() -> Unit)?,
    onAlbum: (() -> Unit)?,
    onInfo: () -> Unit,
    onDeleteSingleRecentPlayback: (() -> Unit)?,
    onRemoveFromPlaylist: (() -> Unit)?,
    onDeleteLocal: (() -> Unit)?
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val ink = MiuixTheme.colorScheme.onSurface
    val muted = if (isDark) Color(0xFF9EA1AB) else Color(0xFF767982)
    val cardBg = if (isDark) Color(0xFF1A1C23) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF181C2C).copy(alpha = 0.07f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF181C2C).copy(alpha = 0.065f)
    val accentRed = Color(0xFFCF4843)
    val accentGreen = if (isDark) Color(0xFF4CC39B) else Color(0xFF1A7256)
    val doneTileBg = if (isDark) Color(0xFF183128) else Color(0xFFE8F5EF)

    val displayArtist = LibraryNormalizer.cleanedArtistText(song.artist)
        .ifBlank { stringResource(R.string.player_unknown_artist) }
        .replace(" • ", " · ")
    val displayPlace = albumHint.ifBlank { folderLabel }
    val subtitleText = listOf(displayArtist, displayPlace).filter(String::isNotBlank).joinToString(" · ")
    val qualityTag = audioInfo?.let { audioQualitySummary(it).listTag }
    val compactSpec = formatSongCompactSpec(audioInfo)
    val fileSizeText = formatSongSizeShort(effectiveFileSize)
    val specLine = listOf(compactSpec, fileSizeText).filter(String::isNotBlank).joinToString(" · ")

    val isOfflineReady = isDownloaded || hasLocalMirror
    val sourceLabel = when {
        isLocalOnly -> stringResource(R.string.browse_phone)
        isDownloaded -> stringResource(R.string.song_more_source_navidrome_offline)
        hasLocalMirror -> stringResource(R.string.song_more_source_navidrome_mirror)
        else -> stringResource(R.string.browse_server)
    }
    val sourceBg = when {
        isLocalOnly -> if (isDark) Color(0xFF1F2A40) else Color(0xFFEAF0FB)
        isOfflineReady -> if (isDark) Color(0xFF183128) else Color(0xFFE5F4EE)
        else -> if (isDark) Color(0xFF23252E) else Color(0xFFEEEDE9)
    }
    val sourceFg = when {
        isLocalOnly -> if (isDark) Color(0xFF8FB0F0) else Color(0xFF3D5FA8)
        isOfflineReady -> accentGreen
        else -> if (isDark) Color(0xFFB7BAC4) else Color(0xFF555865)
    }

    EllaMiuixSheetColumn(
        verticalPadding = 6.dp,
        spacing = 12.dp,
        showHandle = false
    ) {
        // Header: cover + title/subtitle/spec+source + circular favorite button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (coverModel != null) {
                            Modifier.combinedClickable(onClick = onPreviewCover, onLongClick = onPreviewCover)
                        } else Modifier
                    )
            ) {
                if (coverModel != null) {
                    SafeCoverImage(
                        model = coverModel,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        sizePx = 1200,
                        loadOriginal = true
                    )
                } else {
                    DefaultAlbumCover(modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title.ifBlank { song.fileName },
                    color = ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitleText.isNotBlank()) {
                    Text(
                        text = subtitleText,
                        color = muted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (!qualityTag.isNullOrBlank()) {
                        AudioQualityListBadge(qualityTag)
                    }
                    if (specLine.isNotBlank()) {
                        Text(
                            text = specLine,
                            color = muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(sourceBg)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = sourceLabel,
                            color = sourceFg,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isFavorite) {
                            if (isDark) Color(0xFF3E1E20) else Color(0xFFFAE7E5)
                        } else {
                            ink.copy(alpha = 0.065f)
                        }
                    )
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorite) EllaIcons.FavoriteFill else EllaIcons.FavoriteOutline,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.common_unfavorite else R.string.common_favorite
                    ),
                    tint = if (isFavorite) accentRed else muted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        extraTopContent?.invoke(this)

        // 4-column high-frequency quick actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SongQuickActionTile(
                icon = Icons.Default.SkipNext,
                label = stringResource(R.string.song_more_quick_next),
                bg = cardBg,
                border = cardBorder,
                tint = ink,
                modifier = Modifier.weight(1f),
                onClick = onPlayNext
            )
            if (showAddToQueue) {
                SongQuickActionTile(
                    icon = EllaIcons.Playlist,
                    label = stringResource(R.string.song_more_quick_queue),
                    bg = cardBg,
                    border = cardBorder,
                    tint = ink,
                    modifier = Modifier.weight(1f),
                    onClick = onAddToQueue
                )
            }
            SongQuickActionTile(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                label = stringResource(R.string.song_more_quick_playlist),
                bg = cardBg,
                border = cardBorder,
                tint = ink,
                modifier = Modifier.weight(1f),
                onClick = onAddToPlaylist
            )
            if (isRemoteCacheable) {
                SongQuickActionTile(
                    icon = if (isOfflineReady) Icons.Default.CheckCircleOutline else EllaIcons.Download,
                    label = stringResource(
                        when {
                            isDownloaded -> R.string.song_more_quick_offline_done
                            hasLocalMirror -> R.string.song_more_quick_local_mirror
                            else -> R.string.song_more_quick_download
                        }
                    ),
                    bg = if (isOfflineReady) doneTileBg else cardBg,
                    border = if (isOfflineReady) accentGreen.copy(alpha = 0.18f) else cardBorder,
                    tint = if (isOfflineReady) accentGreen else ink,
                    modifier = Modifier.weight(1f),
                    onClick = onDownload
                )
            } else {
                SongQuickActionTile(
                    icon = EllaIcons.Share,
                    label = stringResource(R.string.song_more_quick_share),
                    bg = cardBg,
                    border = cardBorder,
                    tint = ink,
                    modifier = Modifier.weight(1f),
                    onClick = onShare
                )
            }
        }

        // Explicit navigation rows
        val navItems = buildList<Triple<ImageVector, Pair<String, String>, () -> Unit>> {
            if (onArtist != null) {
                add(Triple(Icons.Default.Person, stringResource(R.string.song_more_go_artist) to artistHint, onArtist))
            }
            if (onAlbum != null) {
                add(Triple(Icons.Default.Album, stringResource(R.string.song_more_go_album) to albumHint, onAlbum))
            }
            val infoHint = listOf(song.durationText, fileSizeText).filter(String::isNotBlank).joinToString(" · ")
            add(Triple(EllaIcons.Info, stringResource(R.string.player_song_info) to infoHint, onInfo))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp))
        ) {
            navItems.forEachIndexed { idx, (iconVec, labels, action) ->
                if (idx > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 46.dp, end = 14.dp)
                            .height(0.6.dp)
                            .background(dividerColor)
                    )
                }
                SongSheetActionRow(
                    icon = iconVec,
                    title = labels.first,
                    hint = labels.second,
                    tint = ink,
                    iconTint = muted,
                    muted = muted,
                    showChevron = true,
                    onClick = action
                )
            }
        }

        // Contextual danger group
        val dangerItems = buildList<Pair<String, () -> Unit>> {
            if (onDeleteSingleRecentPlayback != null) {
                add(stringResource(R.string.recent_playback_remove_from_recent) to onDeleteSingleRecentPlayback)
            }
            if (onRemoveFromPlaylist != null) {
                add(stringResource(R.string.playlist_remove_song_title) to onRemoveFromPlaylist)
            }
            if (onDeleteLocal != null) {
                add(stringResource(R.string.song_more_delete_local_file_title) to onDeleteLocal)
            }
        }
        if (dangerItems.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp))
            ) {
                dangerItems.forEachIndexed { idx, (title, action) ->
                    if (idx > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 46.dp, end = 14.dp)
                                .height(0.6.dp)
                                .background(dividerColor)
                        )
                    }
                    SongSheetActionRow(
                        icon = EllaIcons.Delete,
                        title = title,
                        hint = "",
                        tint = accentRed,
                        iconTint = accentRed,
                        muted = muted,
                        showChevron = false,
                        onClick = action
                    )
                }
            }
        }
    }
}

@Composable
private fun SongQuickActionTile(
    icon: ImageVector,
    label: String,
    bg: Color,
    border: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SongSheetActionRow(
    icon: ImageVector,
    title: String,
    hint: String,
    tint: Color,
    iconTint: Color,
    muted: Color,
    showChevron: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        Text(
            text = title,
            color = tint,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (hint.isNotBlank()) {
            Text(
                text = hint,
                color = muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 175.dp)
            )
        }
        if (showChevron) {
            Icon(
                imageVector = EllaIcons.ChevronForward,
                contentDescription = null,
                tint = muted.copy(alpha = 0.72f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

internal fun formatSongCompactSpec(audioInfo: AudioInfo?): String {
    if (audioInfo == null) return ""
    val format = normalizedAudioFormat(audioInfo.format)
    val bitDepth = normalizedBitDepth(audioInfo)
    val isLossless = format in setOf("FLAC", "ALAC", "WAV", "APE", "AIFF", "DSD")
    return when {
        isLossless && audioInfo.sampleRate > 0 && bitDepth > 0 -> {
            val khz = formatSampleRateKhz(audioInfo.sampleRate)
            "$format · ${bitDepth}bit/$khz"
        }
        isLossless && audioInfo.sampleRate > 0 -> "$format · ${formatSampleRateKhz(audioInfo.sampleRate)}"
        audioInfo.bitRate > 0 -> "$format · ${formatBitRate(audioInfo.bitRate)}"
        else -> format.takeIf { it != "AUDIO" }.orEmpty()
    }
}

private fun formatSampleRateKhz(sampleRate: Int): String {
    val khz = sampleRate / 1000.0
    return if (sampleRate % 1000 == 0) "${sampleRate / 1000}kHz"
    else String.format(Locale.US, "%.1fkHz", khz)
}

internal fun formatSongSizeShort(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.ROOT, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.ROOT, "%.1f MB", mb)
        else -> String.format(Locale.ROOT, "%.0f KB", kb)
    }
}
