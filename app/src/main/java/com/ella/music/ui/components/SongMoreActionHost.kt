@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.ella.music.ui.components

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.artistNamesForSong
import com.ella.music.data.exception.WritePermissionRequiredException
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.data.hasStructuredArtist
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.data.tagIdentityKey
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SongMoreActionHost(
    actionSong: Song?,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onDismissAction: () -> Unit,
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onSongRemovedFromPlaylist: ((Song) -> Unit)? = null,
    deleteFromLibrary: Boolean = true,
    showDelete: Boolean = true,
    showLocalFileActions: Boolean = true,
    showAddToQueue: Boolean = true,
    resolveSongForAction: (suspend (Song) -> Song)? = null,
    onDeleteSong: ((Song) -> Unit)? = null,
    showSongTitleInSheetHeader: Boolean = false,
    extraTopContent: (@Composable ColumnScope.() -> Unit)? = null,
    onDeleteSingleRecentPlayback: (() -> Unit)? = null,
    onClearRecentPlayback: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val addToPlaylistFailed = stringResource(R.string.song_more_add_to_playlist_failed)
    val addToQueueFailed = stringResource(R.string.song_more_add_to_queue_failed)
    val playNextFailed = stringResource(R.string.song_more_play_next_failed)
    val shareFailed = stringResource(R.string.song_more_share_failed)
    val addedToPlayNext = stringResource(R.string.song_more_added_to_play_next)
    val addedToQueue = stringResource(R.string.song_more_added_to_queue)
    val selectArtistTitle = stringResource(R.string.song_more_select_artist)
    val addToPlaylistTitle = stringResource(R.string.song_more_add_to_playlist_title)
    val aiInterpretTitle = stringResource(R.string.song_more_ai_title)
    val playlists by mainViewModel.playlists.collectAsState(initial = emptyList())
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
    val favoriteSongKeys by playerViewModel.favoriteSongKeys.collectAsState()
    val downloadedRevision by mainViewModel.downloadedRevision.collectAsState()
    val scope = rememberCoroutineScope()

    var playlistSong by remember { mutableStateOf<Song?>(null) }
    var createPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var ratingSong by remember { mutableStateOf<Song?>(null) }
    var infoSong by remember { mutableStateOf<Song?>(null) }
    var aiSong by remember { mutableStateOf<Song?>(null) }
    var coverPreviewSong by remember { mutableStateOf<Song?>(null) }
    var artistChoices by remember { mutableStateOf<List<String>>(emptyList()) }
    var dangerConfirmTitle by remember { mutableStateOf("") }
    var dangerConfirmMessage by remember { mutableStateOf("") }
    var dangerConfirmText by remember { mutableStateOf("") }
    var dangerConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingWriteRetry by remember { mutableStateOf<(suspend () -> Unit)?>(null) }
    val writePermissionNeeded = stringResource(R.string.song_more_metadata_write_permission_needed)

    val actionArtworkState = rememberSongArtworkState(
        song = actionSong,
        albumArtUri = actionSong?.albumId?.takeIf { it > 0L }?.let(mainViewModel::getAlbumArtUri),
        loadCoverArt = mainViewModel::getMiniPlayerCoverArtBitmap,
        usage = ArtworkUsage.MiniPlayer,
        showDefaultWhenMissing = false
    )
    val actionCoverModel by produceState<Any?>(
        initialValue = null,
        actionSong?.let { listOf(it.playlistIdentityKey(), it.dateModified, it.fileSize).joinToString("|") }
    ) {
        value = null
        val requestedSong = actionSong
        value = requestedSong?.let { song ->
            withContext(Dispatchers.IO) {
                mainViewModel.getOriginalCoverModel(song)
                    ?: mainViewModel.getMiniPlayerCoverArtBitmap(song)
            }
        }
    }
    val actionAudioInfo by produceState<AudioInfo?>(
        initialValue = null,
        actionSong?.let { "${it.id}|${it.path}|${it.fileSize}" }
    ) {
        value = actionSong?.let { song ->
            withContext(Dispatchers.IO) { runCatching { mainViewModel.getAudioQualityInfo(song) }.getOrNull() }
        }
    }

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingWriteRetry?.let { retry ->
                scope.launch { retry() }
                pendingWriteRetry = null
            }
        } else {
            pendingWriteRetry = null
            context.toast(writePermissionNeeded)
        }
    }

    fun closeAction() = onDismissAction()

    fun requestDangerConfirm(
        title: String,
        message: String,
        confirmText: String,
        action: () -> Unit
    ) {
        dangerConfirmTitle = title
        dangerConfirmMessage = message
        dangerConfirmText = confirmText
        dangerConfirmAction = action
    }

    fun runResolvedSongAction(
        sourceSong: Song,
        failureMessage: String,
        action: (Song) -> Unit
    ) {
        scope.launch {
            runCatching {
                resolveSongForAction?.invoke(sourceSong) ?: sourceSong
            }.onSuccess { resolvedSong ->
                action(resolvedSong)
            }.onFailure { error ->
                context.toast(error.localizedMessage ?: failureMessage)
            }
        }
    }

    actionSong?.let { song ->
        val isFavorite = song.playlistIdentityKey() in favoriteSongKeys
        val isRemoteCacheable = RemoteAudioCache.isCacheableRemoteSong(song)
        val isDownloaded = remember(song.id, catalog.downloaded, downloadedRevision) {
            song.id in catalog.downloaded || RemoteAudioCache.isDownloaded(song)
        }
        val localMirror = remember(song.id, catalog) { catalog.localMirrorOf(song) }
        val hasLocalMirror = isRemoteCacheable && localMirror != null
        val effectiveFileSize = song.fileSize.takeIf { it > 0L } ?: localMirror?.fileSize ?: 0L
        val isLocalOnly = !isRemoteCacheable && catalog.local(song)
        val folderLabel = catalog.folderOf(song)
        val structuredArtists = remember(song) {
            if (!song.hasStructuredArtist()) emptyList()
            else artistNamesForSong(song)
                .filter(LibraryNormalizer::isUsableArtistText)
                .distinctBy { it.tagIdentityKey() }
        }
        val structuredAlbumTitle = remember(song) {
            if (song.hasStructuredAlbum() && song.albumIdentityId() > 0L) {
                LibraryNormalizer.cleanedAlbumText(song.album)
            } else {
                ""
            }
        }

        EllaMiuixBottomSheet(
            show = true,
            enableNestedScroll = false,
            title = null,
            onDismissRequest = ::closeAction
        ) {
            SongMoreActionSheet(
                song = song,
                coverModel = actionCoverModel ?: actionArtworkState.model,
                audioInfo = actionAudioInfo,
                isFavorite = isFavorite,
                isRemoteCacheable = isRemoteCacheable,
                isDownloaded = isDownloaded,
                hasLocalMirror = hasLocalMirror,
                isLocalOnly = isLocalOnly,
                effectiveFileSize = effectiveFileSize,
                folderLabel = folderLabel,
                artistHint = structuredArtists.joinToString(" · "),
                albumHint = structuredAlbumTitle,
                showAddToQueue = showAddToQueue,
                extraTopContent = extraTopContent,
                onPreviewCover = {
                    if (actionCoverModel != null) coverPreviewSong = song
                },
                onToggleFavorite = {
                    val wasFavorite = isFavorite
                    playerViewModel.toggleFavorite(song)
                    context.toast(
                        if (wasFavorite) R.string.song_more_removed_from_favorites
                        else R.string.song_more_added_to_favorites
                    )
                },
                onPlayNext = {
                    runResolvedSongAction(song, playNextFailed) { resolvedSong ->
                        playerViewModel.playNext(resolvedSong)
                        context.toast(addedToPlayNext)
                        closeAction()
                    }
                },
                onAddToQueue = {
                    runResolvedSongAction(song, addToQueueFailed) { resolvedSong ->
                        playerViewModel.addToPlaylist(resolvedSong)
                        context.toast(addedToQueue)
                        closeAction()
                    }
                },
                onAddToPlaylist = {
                    runResolvedSongAction(song, addToPlaylistFailed) { resolvedSong ->
                        playlistSong = resolvedSong
                        closeAction()
                    }
                },
                onDownload = {
                    when {
                        isDownloaded -> context.toast(R.string.browse_offline)
                        hasLocalMirror -> context.toast(
                            context.getString(
                                R.string.song_more_local_mirror_ready,
                                folderLabel.ifBlank { context.getString(R.string.browse_phone) }
                            )
                        )
                        else -> {
                            downloadLibrarySongs(context, listOf(song)) { mainViewModel.cacheSongsToLocal(it) }
                            closeAction()
                        }
                    }
                },
                onShare = {
                    runResolvedSongAction(song, shareFailed) { resolvedSong ->
                        shareLocalSong(context, resolvedSong)
                        closeAction()
                    }
                },
                onArtist = if (structuredArtists.isNotEmpty()) {
                    {
                        when (structuredArtists.size) {
                            1 -> onNavigateToArtist(structuredArtists.first())
                            else -> artistChoices = structuredArtists
                        }
                        closeAction()
                    }
                } else null,
                onAlbum = if (structuredAlbumTitle.isNotBlank()) {
                    {
                        onNavigateToAlbum(song.albumIdentityId())
                        closeAction()
                    }
                } else null,
                onInfo = {
                    infoSong = song
                    closeAction()
                },
                onDeleteSingleRecentPlayback = onDeleteSingleRecentPlayback?.let { removeRecent ->
                    {
                        closeAction()
                        removeRecent()
                    }
                },
                onRemoveFromPlaylist = onSongRemovedFromPlaylist?.let { removeFromPl ->
                    {
                        closeAction()
                        removeFromPl(song)
                    }
                },
                onDeleteLocal = if (showDelete && isLocalOnly) {
                    {
                        closeAction()
                        requestDangerConfirm(
                            title = if (deleteFromLibrary) {
                                context.getString(R.string.song_more_delete_local_file_title)
                            } else {
                                context.getString(R.string.song_more_remove_from_library_title)
                            },
                            message = if (deleteFromLibrary) {
                                context.getString(
                                    R.string.song_more_delete_song_message,
                                    song.title.ifBlank { song.fileName.ifBlank { context.getString(R.string.common_this_song) } }
                                )
                            } else {
                                context.getString(
                                    R.string.song_more_remove_from_library_message,
                                    song.title.ifBlank { song.fileName.ifBlank { context.getString(R.string.common_this_song) } }
                                )
                            },
                            confirmText = if (deleteFromLibrary) {
                                context.getString(R.string.song_more_delete_permanently)
                            } else {
                                context.getString(R.string.common_remove)
                            }
                        ) {
                            if (onDeleteSong != null) {
                                onDeleteSong(song)
                            } else if (deleteFromLibrary) {
                                scope.launch {
                                    val result = mainViewModel.deleteSongsResult(listOf(song))
                                    if (result.isSuccess) {
                                        context.toast(context.getString(R.string.library_deleted_songs, 1))
                                    } else {
                                        val error = result.exceptionOrNull()
                                        if (error is WritePermissionRequiredException) {
                                            pendingWriteRetry = {
                                                mainViewModel.removeSongsFromLibrary(listOf(song))
                                                context.toast(context.getString(R.string.library_deleted_songs, 1))
                                            }
                                            writePermissionLauncher.launch(
                                                IntentSenderRequest.Builder(error.intentSender).build()
                                            )
                                        } else {
                                            context.toast(error?.localizedMessage ?: context.getString(R.string.song_more_metadata_save_failed))
                                        }
                                    }
                                }
                            } else {
                                mainViewModel.removeSongsFromLibrary(listOf(song))
                            }
                        }
                    }
                } else null
            )
        }
    }

    ConfirmDangerDialog(
        show = dangerConfirmAction != null,
        title = dangerConfirmTitle,
        message = dangerConfirmMessage,
        confirmText = dangerConfirmText,
        onDismiss = { dangerConfirmAction = null },
        onConfirm = {
            val action = dangerConfirmAction
            dangerConfirmAction = null
            action?.invoke()
        }
    )

    if (artistChoices.isNotEmpty()) {
        EllaMiuixBottomSheet(
            show = true,
            enableNestedScroll = false,
            title = selectArtistTitle,
            onDismissRequest = { artistChoices = emptyList() }
        ) {
            ArtistPickerContent(
                artists = artistChoices,
                mainViewModel = mainViewModel,
                onArtistSelected = { artist ->
                    artistChoices = emptyList()
                    onNavigateToArtist(artist)
                },
                onDismiss = { artistChoices = emptyList() }
            )
        }
    }

    SongMorePlaylistActionSheets(
        context = context,
        mainViewModel = mainViewModel,
        playlists = playlists,
        playlistSong = playlistSong,
        onPlaylistSongChange = { playlistSong = it },
        createPlaylistSong = createPlaylistSong,
        onCreatePlaylistSongChange = { createPlaylistSong = it },
        addToPlaylistTitle = addToPlaylistTitle
    )

    SongMoreInfoActionSheets(
        context = context,
        scope = scope,
        mainViewModel = mainViewModel,
        ratingSong = ratingSong,
        onRatingSongChange = { ratingSong = it },
        infoSong = infoSong,
        onInfoSongChange = { infoSong = it },
        aiSong = aiSong,
        onAiSongChange = { aiSong = it },
        aiInterpretTitle = aiInterpretTitle,
        onWritePermissionRequired = { error, retry ->
            pendingWriteRetry = retry
            writePermissionLauncher.launch(
                IntentSenderRequest.Builder(error.intentSender).build()
            )
        }
    )

    coverPreviewSong?.let { song ->
        val model = if (song == actionSong) actionCoverModel else null
        if (model != null) {
            CoverPreviewDialog(
                model = model,
                title = listOf(song.title.ifBlank { song.fileName }, song.artist.takeIf(String::isNotBlank))
                    .filterNotNull()
                    .joinToString(" - "),
                saveName = listOf(song.artist.takeIf(String::isNotBlank), song.title.ifBlank { song.fileName })
                    .filterNotNull()
                    .joinToString(" - "),
                onDismiss = { coverPreviewSong = null }
            )
        } else {
            coverPreviewSong = null
        }
    }
}
