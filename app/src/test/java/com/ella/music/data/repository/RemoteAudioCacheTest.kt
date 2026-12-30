package com.ella.music.data.repository

import com.ella.music.data.model.Song
import com.ella.music.data.remote.RemoteMusicProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RemoteAudioCacheTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun navidromeSong(id: Long, onlineId: String, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        albumId = 1L,
        duration = 180_000L,
        path = "http://192.168.1.5:4533/rest/stream?id=$onlineId",
        fileName = "$title.flac",
        onlineSource = RemoteMusicProvider.Navidrome.id,
        onlineId = onlineId
    )

    @Test
    fun listsDownloadedSongsNewestFirstAndDeletesOnlyTargetLocalFile() {
        val dir = tempFolder.newFolder("downloads")
        RemoteAudioCache.initForTesting(dir)
        val first = navidromeSong(1L, "nd-1", "First")
        val second = navidromeSong(2L, "nd-2", "Second")
        val uncached = navidromeSong(3L, "nd-3", "Third")

        val file1 = RemoteAudioCache.cacheFileFor(first)!!
        file1.writeBytes(ByteArray(1024))
        file1.setLastModified(1_000L)

        val file2 = RemoteAudioCache.cacheFileFor(second)!!
        file2.writeBytes(ByteArray(2048))
        file2.setLastModified(5_000L)

        val library = listOf(first, second, uncached)
        val downloaded = RemoteAudioCache.downloadedSongsFrom(library)
        assertEquals(listOf(second, first), downloaded)
        assertEquals(3072L, RemoteAudioCache.totalDownloadedBytes(downloaded))
        assertTrue(RemoteAudioCache.isDownloaded(first))
        assertFalse(RemoteAudioCache.isDownloaded(uncached))

        val revisionBefore = RemoteAudioCache.revision.value
        assertTrue(RemoteAudioCache.deleteDownloadedSong(first))
        assertTrue(RemoteAudioCache.revision.value > revisionBefore)
        assertFalse(RemoteAudioCache.isDownloaded(first))
        assertTrue(RemoteAudioCache.isDownloaded(second))
        assertEquals(listOf(second), RemoteAudioCache.downloadedSongsFrom(library))
    }

    @Test
    fun batchDeleteAndClearAllRemoveLocalFilesAndBumpRevision() {
        val dir = tempFolder.newFolder("downloads-batch")
        RemoteAudioCache.initForTesting(dir)
        val songs = (1..3).map { i ->
            navidromeSong(i.toLong(), "nd-$i", "Track $i").also { song ->
                RemoteAudioCache.cacheFileFor(song)!!.writeBytes(ByteArray(512 * i))
            }
        }

        val removed = RemoteAudioCache.deleteDownloadedSongs(songs.take(2))
        assertEquals(2, removed)
        assertEquals(listOf(songs[2]), RemoteAudioCache.downloadedSongsFrom(songs))

        val revBeforeClear = RemoteAudioCache.revision.value
        RemoteAudioCache.clearAll()
        assertTrue(RemoteAudioCache.revision.value > revBeforeClear)
        assertTrue(RemoteAudioCache.downloadedSongsFrom(songs).isEmpty())
    }

    @Test
    fun completionEventsDoNotReplayAndDeleteResetsInactiveProgress() {
        val dir = tempFolder.newFolder("downloads-events")
        RemoteAudioCache.initForTesting(dir)
        val song = navidromeSong(10L, "nd-10", "Cached")
        RemoteAudioCache.cacheFileFor(song)!!.writeBytes(ByteArray(256))

        kotlinx.coroutines.runBlocking {
            val job = RemoteAudioCache.cacheSongs(listOf(song), this)
            job.join()
        }
        assertEquals(1, RemoteAudioCache.progress.value.completed)
        assertTrue(RemoteAudioCache.completionEvents.replayCache.isEmpty())

        assertTrue(RemoteAudioCache.deleteDownloadedSong(song))
        assertEquals(RemoteAudioCache.Progress(), RemoteAudioCache.progress.value)
    }
}
