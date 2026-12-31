package com.ella.music.viewmodel

import com.ella.music.data.model.FAVORITES_PLAYLIST_ID
import com.ella.music.data.model.Song
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.model.toPlaylistSong
import com.ella.music.data.reorderPlaylistSongEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistServerScopeTest {
    private fun navidromeSong(
        id: Long,
        onlineId: String,
        origin: String,
        title: String,
        artist: String = "Artist",
        token: String = "tok1"
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        albumId = id,
        duration = 200_000L,
        path = "$origin/rest/stream?id=$onlineId&t=$token",
        fileName = "$title.flac",
        onlineSource = "navidrome",
        onlineId = onlineId
    )

    private fun phoneSong(id: Long, title: String) = Song(
        id = id,
        title = title,
        artist = "Local Artist",
        album = "Local Album",
        albumId = id,
        duration = 180_000L,
        path = "content://media/external/audio/media/$id",
        fileName = "$title.flac"
    )

    @Test
    fun subsonicServerOriginExtractsHostAndSubPathBeforeRest() {
        assertEquals(
            "http://192.168.1.5:4533",
            subsonicServerOrigin("http://192.168.1.5:4533/rest/stream?id=1&u=besty")
        )
        assertEquals(
            "http://navidrome.local",
            subsonicServerOrigin("http://navidrome.local/rest/stream.view?id=9")
        )
        assertEquals(
            "https://home.example.com/music",
            subsonicServerOrigin("https://home.example.com/music/rest/stream?id=2")
        )
        assertNull(subsonicServerOrigin("/storage/emulated/0/Music/song.flac"))
    }

    @Test
    fun switchingServersHidesInactiveServerTracksNonDestructivelyAndKeepsLocalTracks() {
        val pcSong = navidromeSong(1L, "pc-1", "http://navidrome.local", "PC Track")
        val macSongSaved = navidromeSong(2L, "mac-1", "http://192.168.1.5:4533", "Mac Track", token = "old")
        val macSongFresh = navidromeSong(2L, "mac-1", "http://192.168.1.5:4533", "Mac Track", token = "fresh")
        val localTrack = phoneSong(3L, "Phone Track")

        val favorites = UserPlaylist(
            id = FAVORITES_PLAYLIST_ID,
            name = "Favorites",
            songs = listOf(pcSong.toPlaylistSong(), macSongSaved.toPlaylistSong(), localTrack.toPlaylistSong()),
            createdAt = 1L,
            updatedAt = 1L
        )

        // When Mac server is active, PC track is hidden, Mac track resolves fresh token, phone track remains.
        val resolvedOnMac = resolvePlaylistSongs(favorites, activeSongs = listOf(macSongFresh, localTrack))
        assertEquals(listOf("Mac Track", "Phone Track"), resolvedOnMac.map { it.title })
        assertEquals(macSongFresh.path, resolvedOnMac.first().path)

        // Switching back to PC server restores the PC track from the untouched stored playlist.
        val resolvedOnPc = resolvePlaylistSongs(favorites, activeSongs = listOf(pcSong, localTrack))
        assertEquals(listOf("PC Track", "Phone Track"), resolvedOnPc.map { it.title })
    }

    @Test
    fun primaryToBackupUrlSwitchMatchesSameSongWithoutCollidingAcrossDifferentServers() {
        val primaryTrack = navidromeSong(10L, "1", "http://192.168.1.5:4533", "Same Song", "Same Artist")
        val backupTrack = navidromeSong(10L, "1", "https://backup.example.com", "Same Song", "Same Artist")
        val otherServerCollision = navidromeSong(99L, "1", "http://other.local", "Different Song", "Other Artist")

        val playlist = UserPlaylist(
            id = "pl1",
            name = "Test",
            songs = listOf(primaryTrack.toPlaylistSong()),
            createdAt = 1L,
            updatedAt = 1L
        )

        val viaBackup = resolvePlaylistSongs(playlist, activeSongs = listOf(backupTrack))
        assertEquals(listOf(backupTrack.path), viaBackup.map { it.path })

        val onOtherServer = resolvePlaylistSongs(playlist, activeSongs = listOf(otherServerCollision))
        assertEquals(emptyList<Song>(), onOtherServer)
    }

    @Test
    fun coldBootWithEmptyActiveSubsonicLibraryPreservesStoredSongs() {
        val pcSong = navidromeSong(1L, "pc-1", "http://navidrome.local", "PC Track")
        val playlist = UserPlaylist(
            id = FAVORITES_PLAYLIST_ID,
            name = "Favorites",
            songs = listOf(pcSong.toPlaylistSong()),
            createdAt = 1L,
            updatedAt = 1L
        )

        val resolved = resolvePlaylistSongs(playlist, activeSongs = emptyList())
        assertEquals(listOf("PC Track"), resolved.map { it.title })
    }

    @Test
    fun reorderingVisibleTracksPreservesHiddenInactiveServerTracks() {
        val pcSong = navidromeSong(1L, "pc-1", "http://navidrome.local", "PC Track").toPlaylistSong()
        val macA = navidromeSong(2L, "mac-a", "http://192.168.1.5:4533", "Mac A").toPlaylistSong()
        val macB = navidromeSong(3L, "mac-b", "http://192.168.1.5:4533", "Mac B").toPlaylistSong()

        val reordered = reorderPlaylistSongEntries(
            existing = listOf(pcSong, macA, macB),
            orderedKeys = listOf(macB.key, macA.key)
        )
        assertNotNull(reordered)
        assertEquals(listOf("Mac B", "Mac A", "PC Track"), reordered!!.map { it.title })
    }
}
