package com.ella.music.ui.home

import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.trackKeys
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.model.toPlaylistSong
import com.ella.music.data.repository.scanSummaryKey
import com.ella.music.data.model.Song
import org.junit.Assert.*
import org.junit.Test

class LibraryBrowseTest {
    private val remote = Song(12, "Overture", "Guest", "Suite", 40, 180000,
        "https://example.invalid/track", "01.flac", albumArtist = "Ensemble", trackNumber = 1)
    private val local = remote.copy(id = -4, path = "content://music/4", duration = 180030)

    @Test fun refreshingStreamUrlDoesNotReportDeletedRecordings() {
        val before = remote.copy(onlineSource = "navidrome", onlineId = "12",
            path = "https://example.invalid/rest/stream.view?id=12&request=first")
        val after = before.copy(path = "https://example.invalid/rest/stream.view?id=12&request=second")
        assertEquals(before.scanSummaryKey(), after.scanSummaryKey())
        assertNotEquals(before.scanSummaryKey(), after.copy(onlineId = "13").scanSummaryKey())
        assertNotEquals(before.scanSummaryKey(), after.copy(path = "https://other.invalid/rest/stream.view").scanSummaryKey())
        assertNotEquals(local.scanSummaryKey(), local.copy(path = "content://music/5").scanSummaryKey())
    }

    @Test fun matchingOfflineCopiesCountOnceWithoutChangingSourceLists() {
        val separate = local.copy(id = -5, title = "Encore")
        val catalog = MusicCatalog(listOf(remote), listOf(local, separate), setOf(12))
        assertEquals(listOf(remote, separate), catalog.tracks(MusicScope.All))
        assertEquals(listOf(remote, separate), catalog.tracks(MusicScope.Offline))
        assertEquals(listOf(remote), catalog.tracks(MusicScope.Downloads))
        assertEquals(listOf(remote), catalog.tracks(MusicScope.Server))
        assertEquals(listOf(remote, separate), catalog.tracks(MusicScope.Phone))
        assertTrue(catalog.local(remote))
        assertTrue(catalog.hasLocalMirror(remote))
    }

    @Test fun pairedTrackKeepsNavidromeIdentityWhileMirroringLocalFile() {
        val catalog = MusicCatalog(listOf(remote), listOf(local))
        assertEquals(listOf(remote), catalog.tracks(MusicScope.All))
        assertEquals(listOf(remote), catalog.tracks(MusicScope.Offline))
        assertEquals(local, catalog.localMirrorOf(remote))
        assertTrue(catalog.hasLocalMirror(remote))
        assertTrue(catalog.isOfflinePlayable(remote))
        assertTrue(catalog.tracks(MusicScope.Downloads).isEmpty())
    }

    @Test fun bothCopiesShareOneLikeAndPickerSelection() {
        val server = remote.copy(onlineSource = "navidrome", onlineId = "12")
        val pairs = MusicCatalog(listOf(server), listOf(local)).pairedKeys
        val liked = UserPlaylist("favorites", "Liked", listOf(server.toPlaylistSong()), 0, 0)
        assertTrue(local.playlistIdentityKey() in liked.trackKeys(pairs))
        assertTrue(server.playlistIdentityKey() in liked.copy(songs = listOf(local.toPlaylistSong())).trackKeys(pairs))
        val other = local.copy(id = -5, path = "content://music/5")
        val ambiguous = MusicCatalog(listOf(server), listOf(local, other))
        assertFalse(local.playlistIdentityKey() in liked.trackKeys(ambiguous.pairedKeys))
    }

    @Test fun keepDifferentTakesAndAmbiguousCopies() {
        val other = local.copy(id = -6, duration = 201000)
        assertEquals(2, MusicCatalog(listOf(remote), listOf(other)).tracks(MusicScope.All).size)
        assertEquals(3, MusicCatalog(listOf(remote), listOf(local, other)).tracks(MusicScope.All).size)
    }

    @Test fun albumArtistAndGuestBothFindRecording() {
        assertTrue(remote.byArtist("Guest"))
        assertTrue(remote.byArtist("Ensemble"))
        assertFalse(remote.byArtist("Ensem"))
        assertEquals(listOf("Guest"), remote.credits())
        assertEquals(1, remote.copy(artist = "Ensemble").members().size)
    }

    @Test fun splitNavidromeCreditsWithoutBreakingNamesWithMiddleDots() {
        val group = remote.copy(artist = "A • B • Zoe · Li", albumArtist = "A")
        assertEquals(listOf("A", "B", "Zoe · Li"), group.members())
        assertTrue(group.byArtist("B"))
        assertFalse(group.byArtist("Li"))
    }

    @Test fun filterKeepsAlbumDenominatorAndDiscOrder() {
        val second = remote.copy(id = 13, title = "Finale", discNumber = 2)
        val first = remote.copy(discNumber = 1, trackNumber = 3)
        val all = listOf(second, first)
        val release = releasesFor(listOf(second), all).single()
        assertEquals(2, release.total)
        assertEquals(listOf(second), release.tracks)
        assertEquals(listOf(first, second), releasesFor(all, all).single().tracks)
    }
}
