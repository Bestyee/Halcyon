package com.ella.music.ui.downloads

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ella.music.R
import com.ella.music.data.model.Song
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.GlassChevronBackwardIcon
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.ShuffleAllSummaryButton
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.components.rememberLibrarySelectionState
import com.ella.music.ui.components.toast
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val librarySongs by mainViewModel.songs.collectAsState()
    val downloadedRevision by mainViewModel.downloadedRevision.collectAsState()
    val downloadProgress by mainViewModel.remoteAudioCacheProgress.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val openPlayerOnPlay by mainViewModel.settingsManager.openPlayerOnPlay.collectAsState(initial = false)

    val downloadedEntries by produceState<List<Pair<Song, Long>>>(
        initialValue = emptyList(),
        librarySongs,
        downloadedRevision
    ) {
        value = withContext(Dispatchers.IO) {
            RemoteAudioCache.downloadedSongsFrom(librarySongs).map { song ->
                song to RemoteAudioCache.downloadedBytesFor(song)
            }
        }
    }
    val downloadedSongs = remember(downloadedEntries) { downloadedEntries.map { it.first } }
    val totalBytes = remember(downloadedEntries) { downloadedEntries.sumOf { it.second } }
    val formattedTotalSize = remember(totalBytes, context) {
        Formatter.formatShortFileSize(context, totalBytes)
    }

    val selection = rememberLibrarySelectionState<Long>()
    var pendingDeleteSong by remember { mutableStateOf<Song?>(null) }
    var pendingDeleteBatch by remember { mutableStateOf<List<Song>>(emptyList()) }
    var confirmClearAll by remember { mutableStateOf(false) }

    LaunchedEffect(downloadedSongs) {
        if (!selection.selectionMode) return@LaunchedEffect
        val validIds = downloadedSongs.mapTo(mutableSetOf()) { it.id }
        selection.selectedIds = selection.selectedIds.filterTo(mutableSetOf()) { it in validIds }
        if (downloadedSongs.isEmpty()) selection.finishSelectionMode()
    }

    BackHandler(enabled = selection.selectionMode) {
        selection.finishSelectionMode()
    }

    val pageBackground = ellaPageBackground()
    val backdrop = rememberLayerBackdrop()
    val topBarPadding = 56.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        EllaSmallTopAppBar(
            modifier = Modifier.zIndex(1f),
            backdrop = backdrop,
            enableProgressiveBlur = true,
            title = if (selection.selectionMode) {
                stringResource(R.string.library_selected_fraction, selection.selectedIds.size, downloadedSongs.size)
            } else {
                stringResource(R.string.downloads_title)
            },
            color = pageBackground,
            navigationIcon = {
                IconButton(onClick = {
                    if (selection.selectionMode) selection.finishSelectionMode() else onBack()
                }) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface
                    )
                }
            },
            actions = {
                if (selection.selectionMode) {
                    IconButton(
                        onClick = {
                            val selected = downloadedSongs.filter { it.id in selection.selectedIds }
                            if (selected.isNotEmpty()) pendingDeleteBatch = selected
                        }
                    ) {
                        Icon(
                            imageVector = EllaIcons.Delete,
                            contentDescription = stringResource(R.string.downloads_remove_local),
                            tint = MiuixTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else if (downloadedSongs.isNotEmpty()) {
                    IconButton(onClick = {
                        selection.selectionMode = true
                        selection.selectedIds = emptySet()
                    }) {
                        Icon(
                            imageVector = EllaIcons.SelectAll,
                            contentDescription = stringResource(R.string.common_multi_select),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = { confirmClearAll = true }) {
                        Icon(
                            imageVector = EllaIcons.Delete,
                            contentDescription = stringResource(R.string.downloads_clear_all),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .ellaLayerBackdrop(backdrop),
            contentPadding = PaddingValues(
                top = topBarPadding + 8.dp,
                bottom = 140.dp
            )
        ) {
            if (downloadProgress.active && downloadProgress.total > 0) {
                item(key = "download-progress-banner") {
                    DownloadProgressBanner(
                        completed = downloadProgress.completed,
                        total = downloadProgress.total,
                        onCancel = mainViewModel::cancelRemoteDownloads
                    )
                }
            }

            if (downloadedSongs.isEmpty()) {
                item(key = "downloads-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 96.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = EllaIcons.Download,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.downloads_empty_title),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.downloads_empty_summary),
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
            } else {
                item(key = "downloads-summary-bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MiuixTheme.colorScheme.primary)
                                .clickable {
                                    playerViewModel.setPlaylist(downloadedSongs, 0)
                                    if (openPlayerOnPlay) onNavigateToPlayer()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = EllaIcons.Play,
                                contentDescription = stringResource(R.string.playlist_play_all),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        ShuffleAllSummaryButton(
                            visible = true,
                            onClick = {
                                playerViewModel.setShuffledPlaylist(downloadedSongs, 0)
                                if (openPlayerOnPlay) onNavigateToPlayer()
                            }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.downloads_summary, downloadedSongs.size, formattedTotalSize),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                itemsIndexed(
                    items = downloadedEntries,
                    key = { _, (song, _) -> song.id }
                ) { index, (song, fileBytes) ->
                    val isPlayingSong = currentSong?.id == song.id
                    val isSelected = song.id in selection.selectedIds
                    val coverModel = remember(song.id, song.coverUrl, song.path) {
                        song.coverUrl.takeIf { it.isNotBlank() } ?: mainViewModel.getOriginalCoverModel(song)
                    }
                    val sizeLabel = remember(fileBytes, context) {
                        Formatter.formatShortFileSize(context, fileBytes)
                    }
                    val rowBg = when {
                        isSelected -> MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                        isPlayingSong -> MiuixTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .combinedClickable(
                                onClick = {
                                    if (selection.selectionMode) {
                                        selection.toggleSelection(song.id)
                                    } else {
                                        playerViewModel.setPlaylist(downloadedSongs, index)
                                        if (openPlayerOnPlay) onNavigateToPlayer()
                                    }
                                },
                                onLongClick = {
                                    selection.selectionMode = true
                                    selection.selectedIds = selection.selectedIds + song.id
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverModel != null) {
                                SafeCoverImage(
                                    model = coverModel,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    sizePx = 128
                                )
                            } else {
                                DefaultAlbumCover(modifier = Modifier.fillMaxSize())
                            }
                            if (selection.selectionMode && isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = EllaIcons.Ok,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title.ifBlank { song.fileName },
                                fontSize = 15.sp,
                                fontWeight = if (isPlayingSong) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPlayingSong) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = listOf(song.artist, song.album, sizeLabel)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!selection.selectionMode) {
                            IconButton(onClick = { pendingDeleteSong = song }) {
                                Icon(
                                    imageVector = EllaIcons.Delete,
                                    contentDescription = stringResource(R.string.downloads_remove_local),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteSong?.let { song ->
        ConfirmDangerDialog(
            show = true,
            title = stringResource(R.string.downloads_remove_local),
            message = stringResource(
                R.string.downloads_remove_local_message,
                song.title.ifBlank { song.fileName }
            ),
            confirmText = stringResource(R.string.downloads_remove_local),
            onDismiss = { pendingDeleteSong = null },
            onConfirm = {
                pendingDeleteSong = null
                val removed = mainViewModel.removeDownloadedSongs(listOf(song))
                if (removed > 0) {
                    context.toast(context.getString(R.string.downloads_removed_toast, removed))
                }
            }
        )
    }

    if (pendingDeleteBatch.isNotEmpty()) {
        val batch = pendingDeleteBatch
        ConfirmDangerDialog(
            show = true,
            title = stringResource(R.string.downloads_remove_local),
            message = stringResource(R.string.downloads_remove_selected_message, batch.size),
            confirmText = stringResource(R.string.downloads_remove_local),
            onDismiss = { pendingDeleteBatch = emptyList() },
            onConfirm = {
                pendingDeleteBatch = emptyList()
                val removed = mainViewModel.removeDownloadedSongs(batch)
                selection.finishSelectionMode()
                if (removed > 0) {
                    context.toast(context.getString(R.string.downloads_removed_toast, removed))
                }
            }
        )
    }

    ConfirmDangerDialog(
        show = confirmClearAll,
        title = stringResource(R.string.downloads_clear_all),
        message = stringResource(R.string.downloads_clear_all_message, downloadedSongs.size, formattedTotalSize),
        confirmText = stringResource(R.string.downloads_clear_all),
        onDismiss = { confirmClearAll = false },
        onConfirm = {
            confirmClearAll = false
            mainViewModel.clearRemoteAudioCache()
            context.toast(R.string.settings_clear_remote_audio_cache_done)
        }
    )
}

@Composable
private fun DownloadProgressBanner(
    completed: Int,
    total: Int,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = EllaIcons.Download,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(R.string.downloads_downloading, completed, total),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.downloads_cancel),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onCancel)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
