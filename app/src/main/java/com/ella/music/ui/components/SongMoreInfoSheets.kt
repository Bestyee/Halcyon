package com.ella.music.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.PlaybackStatsStore
import com.ella.music.data.exception.WritePermissionRequiredException
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.data.hasStructuredArtist
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.model.SongTagInfo
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.model.formatPlaybackDuration
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.ui.navigation.LocalAppNavigator
import com.ella.music.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SongInfoSheet(
    song: Song,
    audioInfoLoader: (Song) -> AudioInfo,
    tagInfoLoader: (Song) -> SongTagInfo,
    mainViewModel: MainViewModel,
    onPickerTitleChange: ((String?) -> Unit)? = null,
    onOpenMediaInfo: () -> Unit = {},
    onDismiss: () -> Unit,
    onUpdateModifiedTime: (suspend (Long) -> Boolean)? = null,
    onWritePermissionRequired: ((WritePermissionRequiredException, suspend () -> Unit) -> Unit)? = null,
    leadingContent: @Composable ColumnScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val navigateTo = LocalAppNavigator.current
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
    var namePicker by remember(song.id) { mutableStateOf<SongInfoNamePicker?>(null) }
    LaunchedEffect(namePicker?.title) { onPickerTitleChange?.invoke(namePicker?.title) }

    val audioInfo by produceState<AudioInfo?>(initialValue = null, song.id, song.dateModified, song.fileSize) {
        value = withContext(Dispatchers.IO) { runCatching { audioInfoLoader(song) }.getOrNull() }
    }
    val tagInfo by produceState<SongTagInfo?>(initialValue = null, song.id, song.dateModified, song.fileSize) {
        value = withContext(Dispatchers.IO) { runCatching { tagInfoLoader(song) }.getOrNull() }
    }

    val jumpTo: (String?) -> Unit = { route ->
        if (!route.isNullOrBlank()) {
            onDismiss()
            navigateTo(route)
        }
    }
    val jumpField: (SongInfoJump, String, String) -> Unit = { jump, label, value ->
        val choices = songInfoJumpChoices(jump, value)
        when {
            choices.size > 1 -> namePicker = SongInfoNamePicker(
                title = when (jump) {
                    SongInfoJump.Artist, SongInfoJump.AlbumArtist -> context.getString(R.string.song_more_select_artist)
                    else -> label
                },
                names = choices,
                jump = jump
            )
            else -> jumpTo(songInfoJumpRoute(jump, song, audioInfo, choices.firstOrNull().orEmpty()))
        }
    }

    namePicker?.let { picker ->
        SongSheetColumn {
            if (onPickerTitleChange == null) {
                Text(
                    text = picker.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
            ArtistPickerRows(
                artists = picker.names,
                mainViewModel = mainViewModel,
                onArtistSelected = { name -> jumpTo(songInfoJumpRoute(picker.jump, song, audioInfo, name)) }
            )
            SongMenuItem(stringResource(R.string.common_cancel), onClick = { namePicker = null })
        }
        return
    }

    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val ink = MiuixTheme.colorScheme.onSurface
    val muted = if (isDark) Color(0xFF9EA1AB) else Color(0xFF767982)
    val cardBg = if (isDark) Color(0xFF1A1C23) else Color.White
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF181C2C).copy(alpha = 0.07f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF181C2C).copy(alpha = 0.065f)
    val sourceBg = if (isDark) Color(0xFF22242D) else Color(0xFFEFEEEA)
    val linkColor = if (isDark) Color(0xFF8AAAF2) else Color(0xFF35549B)

    val isRemote = RemoteAudioCache.isCacheableRemoteSong(song)
    val isDownloaded = song.id in catalog.downloaded || RemoteAudioCache.isDownloaded(song)
    val localMirror = catalog.localMirrorOf(song)
    val hasLocalMirror = isRemote && localMirror != null

    // Navidrome is the authoritative metadata source; local mirror file tags must not override it.
    fun pickMeta(songVal: String, tagVal: String?): String =
        if (isRemote) songVal.ifBlank { tagVal.orEmpty() } else tagVal?.ifBlank { songVal } ?: songVal

    val titleValue = pickMeta(song.title, tagInfo?.title)
    val rawArtist = pickMeta(song.artist, tagInfo?.artist)
    val artistDisplay = LibraryNormalizer.cleanedArtistText(rawArtist)
        .ifBlank { stringResource(R.string.player_unknown_artist) }
        .replace(" • ", " · ")
    val albumDisplay = LibraryNormalizer.cleanedAlbumText(pickMeta(song.album, tagInfo?.album))
    val folderDisplay = catalog.folderOf(song).ifBlank { stringResource(R.string.song_more_local_single_folder) }
    val yearValue = pickMeta(song.year, tagInfo?.year).trim()
    val genreValue = pickMeta(song.genre, tagInfo?.genre).trim()
    val fileNameValue = song.fileName.ifBlank { song.path.substringAfterLast('/') }

    val statsStore = remember(context) { PlaybackStatsStore.getInstance(context) }
    val playbackStats = remember(song.id) {
        statsStore.stats.value.firstOrNull { it.songId == song.id }
    }
    val hasRecent = remember(song.id) {
        statsStore.recentHistory.value.any { it.songId == song.id }
    }
    val playStatValue = when {
        playbackStats != null && playbackStats.playCount > 0 -> {
            val listened = playbackStats.listenedMs.takeIf { it > 0L }?.formatPlaybackDuration().orEmpty()
            if (listened.isNotBlank()) {
                stringResource(R.string.song_info_play_stat_with_duration, playbackStats.playCount, listened)
            } else {
                stringResource(R.string.song_info_play_stat_count, playbackStats.playCount)
            }
        }
        hasRecent -> stringResource(R.string.song_info_play_stat_recent)
        else -> stringResource(R.string.song_info_play_stat_none)
    }

    val sourceIcon = when {
        !isRemote -> Icons.Default.Smartphone
        isDownloaded || hasLocalMirror -> Icons.Default.CheckCircleOutline
        else -> EllaIcons.Cloud
    }
    val sourceSummary = when {
        !isRemote -> stringResource(R.string.song_info_source_local_detail, folderDisplay)
        isDownloaded -> stringResource(R.string.song_info_source_navidrome_offline_detail)
        hasLocalMirror -> stringResource(R.string.song_info_source_navidrome_mirror_detail, folderDisplay)
        else -> stringResource(R.string.song_info_source_navidrome_online_detail)
    }

    val specSummary = formatSongCompactSpec(audioInfo).ifBlank { "—" }
    val effectiveFileSize = song.fileSize.takeIf { it > 0L } ?: localMirror?.fileSize ?: 0L
    val sizeSummary = formatSongSizeShort(effectiveFileSize).ifBlank { "—" }
    val durationSummary = song.durationText.ifBlank { "—" }

    EllaMiuixSheetColumn(
        verticalPadding = 6.dp,
        spacing = 10.dp,
        showHandle = false
    ) {
        leadingContent()

        // 3-column spec summary cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InfoSpecStatCard(
                label = stringResource(R.string.song_info_spec_label),
                value = specSummary,
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                muted = muted,
                modifier = Modifier.weight(1.35f)
            )
            InfoSpecStatCard(
                label = stringResource(R.string.song_more_detail_size),
                value = sizeSummary,
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                muted = muted,
                modifier = Modifier.weight(0.95f)
            )
            InfoSpecStatCard(
                label = stringResource(R.string.song_more_detail_duration),
                value = durationSummary,
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                muted = muted,
                modifier = Modifier.weight(0.8f)
            )
        }

        // Source banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(sourceBg)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = sourceIcon,
                contentDescription = null,
                tint = linkColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = sourceSummary,
                color = ink.copy(alpha = 0.82f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Streamlined metadata card (6-7 core fields)
        val artistLabel = stringResource(R.string.player_detail_artist)
        val rows = buildList<Triple<String, String, (() -> Unit)?>> {
            add(Triple(stringResource(R.string.player_detail_song), titleValue, null))
            add(
                Triple(
                    artistLabel,
                    artistDisplay,
                    if (song.hasStructuredArtist()) ({ jumpField(SongInfoJump.Artist, artistLabel, rawArtist) }) else null
                )
            )
            if (song.hasStructuredAlbum() && albumDisplay.isNotBlank() && song.albumIdentityId() > 0L) {
                add(
                    Triple(
                        stringResource(R.string.player_detail_album),
                        albumDisplay
                    ) { jumpTo(songInfoJumpRoute(SongInfoJump.Album, song)) }
                )
            } else {
                add(Triple(stringResource(R.string.song_more_detail_directory), folderDisplay, null))
            }
            if (yearValue.isNotBlank()) {
                add(Triple(stringResource(R.string.song_more_detail_year), yearValue, null))
            }
            if (genreValue.isNotBlank()) {
                add(Triple(stringResource(R.string.song_more_detail_genre), genreValue, null))
            }
            add(Triple(stringResource(R.string.song_info_play_history_label), playStatValue, null))
            if (fileNameValue.isNotBlank()) {
                add(Triple(stringResource(R.string.song_more_detail_file_name), fileNameValue, null))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 2.dp)
        ) {
            rows.forEachIndexed { idx, (label, value, click) ->
                if (idx > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(dividerColor)
                    )
                }
                StreamlinedInfoRow(
                    label = label,
                    value = value,
                    ink = if (click != null) linkColor else ink,
                    muted = muted,
                    showChevron = click != null,
                    onClick = click
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun InfoSpecStatCard(
    label: String,
    value: String,
    bg: Color,
    border: Color,
    ink: Color,
    muted: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = ink,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StreamlinedInfoRow(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
    showChevron: Boolean,
    onClick: (() -> Unit)?
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClick = { copySongInfoValue(context, label, value) }
            )
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            color = muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                color = ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showChevron) {
                Icon(
                    imageVector = EllaIcons.ChevronForward,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.7f),
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(14.dp)
                )
            }
        }
    }
}

internal fun parseSongDateTime(text: String): Long? {
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).parse(text.trim())?.time
    }.getOrNull()
}

@Composable
internal fun SongAiInterpretationSheet(
    song: Song,
    mainViewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    LaunchedEffect(song.id) { onDismiss() }
}

private data class SongInfoNamePicker(
    val title: String,
    val names: List<String>,
    val jump: SongInfoJump
)

internal fun copySongInfoValue(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    context.toast(context.getString(R.string.song_more_copied, label))
}
