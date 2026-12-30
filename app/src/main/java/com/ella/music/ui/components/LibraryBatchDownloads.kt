package com.ella.music.ui.components

import android.content.Context
import android.widget.Toast
import com.ella.music.R
import com.ella.music.data.model.Song
import com.ella.music.data.repository.RemoteAudioCache

/** Which downloader a song routes to, or null when nothing can fetch it. */
internal enum class SongDownloadRoute { RemoteStream }

internal fun songDownloadRoute(song: Song): SongDownloadRoute? = when {
    RemoteAudioCache.isCacheableRemoteSong(song) -> SongDownloadRoute.RemoteStream
    else -> null
}

/**
 * Selection-mode batch download for Navidrome/remote stream songs via [RemoteAudioCache].
 */
internal fun downloadLibrarySongs(
    context: Context,
    songs: List<Song>,
    cacheRemoteSongs: (List<Song>) -> Unit,
) {
    val cacheable = songs.filter { songDownloadRoute(it) == SongDownloadRoute.RemoteStream }
    if (cacheable.isEmpty()) {
        context.toast(R.string.library_cache_nothing)
        return
    }
    val pending = cacheable.filterNot(RemoteAudioCache::isDownloaded)
    if (pending.isEmpty()) {
        context.toast(R.string.downloads_all_downloaded)
        return
    }
    context.toast(context.getString(R.string.library_cache_started, pending.size))
    cacheRemoteSongs(pending)
}
