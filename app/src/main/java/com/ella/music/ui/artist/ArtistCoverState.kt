package com.ella.music.ui.artist

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.ella.music.data.model.Song
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.viewmodel.MainViewModel

@Composable
internal fun rememberArtistCoverUri(
    artistName: String,
    folderLocation: String,
    mainViewModel: MainViewModel
): Uri? = null

@Composable
internal fun rememberArtistWordmarkModel(
    artistName: String,
    folderLocation: String,
    mainViewModel: MainViewModel
): Any? = null

@Composable
internal fun rememberArtistCoverModel(
    artistName: String,
    representativeSong: Song?,
    folderLocation: String,
    mainViewModel: MainViewModel,
    coversEnabled: Boolean = true,
    includeLibraryArtwork: Boolean = true
): Any? {
    return rememberArtistCoverResolution(
        artistName = artistName,
        representativeSong = representativeSong,
        folderLocation = folderLocation,
        mainViewModel = mainViewModel,
        coversEnabled = coversEnabled,
        includeLibraryArtwork = includeLibraryArtwork
    ).model
}

internal data class ArtistCoverResolution(
    val model: Any?,
    val downloadSource: String? = null
)

@Composable
internal fun rememberArtistCoverResolution(
    artistName: String,
    representativeSong: Song?,
    folderLocation: String,
    mainViewModel: MainViewModel,
    coversEnabled: Boolean = true,
    includeLibraryArtwork: Boolean = true
): ArtistCoverResolution {
    if (!coversEnabled) return ArtistCoverResolution(null)
    val albumArtUri = remember(coversEnabled, representativeSong?.albumId) {
        representativeSong
            ?.albumId
            ?.takeIf { coversEnabled && it > 0L }
            ?.let(mainViewModel::getAlbumArtUri)
    }
    val artworkState = rememberSongArtworkState(
        song = representativeSong,
        albumArtUri = albumArtUri,
        loadCoverArt = mainViewModel::getArtistCoverArtBitmap,
        usage = ArtworkUsage.ArtistImage,
        showDefaultWhenMissing = false
    )
    return ArtistCoverResolution(
        model = if (includeLibraryArtwork) artworkState.model else null,
        downloadSource = null
    )
}
