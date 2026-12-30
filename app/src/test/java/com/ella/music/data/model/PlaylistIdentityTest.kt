package com.ella.music.data.model

import org.junit.Assert.*
import org.junit.Test

class PlaylistIdentityTest {
    private val song = Song(1, "Track", "Artist", "Album", 0, 3000, "https://one/rest/stream?id=1&t=old",
        "track.flac", onlineSource = "navidrome", onlineId = "1")

    @Test fun refreshKeepsTheSameFavorite() {
        val entries = listOf(song.toPlaylistSong(30).copy(key = "old-key"),
            song.copy(path = "https://one/rest/stream?id=1&t=other").toPlaylistSong(20)).normalizePlaylistKeys()
        val fresh = song.copy(title = "New title", path = "https://one/rest/stream?t=new&id=1")
        assertEquals(30L, entries.single().addedAt)
        assertEquals(fresh.playlistIdentityKey(), entries.single().key)
        assertFalse(entries.single().key.contains("t=old"))
    }

    @Test fun differentServersOrRecordingsStaySeparate() {
        val songs = listOf(song, song.copy(path = "https://two/rest/stream?id=1"), song.copy(onlineId = "2"))
        assertEquals(3, songs.map { it.toPlaylistSong() }.normalizePlaylistKeys().size)
        assertEquals(3, songs.map { it.playlistIdentityKey() }.distinct().size)
    }
}
