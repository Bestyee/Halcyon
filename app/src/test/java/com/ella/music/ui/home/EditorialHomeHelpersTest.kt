package com.ella.music.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.model.Album
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialHomeHelpersTest {

    private fun song(
        id: Long,
        title: String,
        albumId: Long = id,
        album: String = "Album $albumId",
        dateAdded: Long = id * 1000L
    ) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = album,
        albumId = albumId,
        duration = 200_000L,
        path = "http://127.0.0.1:4533/rest/stream?id=$id",
        fileName = "$title.flac",
        dateAdded = dateAdded,
        year = "2024"
    )

    @Test
    fun waveformHeightsAreDeterministicBoundedAndDistinctPerSong() {
        val a1 = buildSongWaveformHeights("song-1", barCount = 38)
        val a2 = buildSongWaveformHeights("song-1", barCount = 38)
        val b = buildSongWaveformHeights("song-2", barCount = 38)

        assertEquals(38, a1.size)
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
        assertTrue(a1.all { it in 0.20f..1.0f })
    }

    @Test
    fun recentlyAddedAlbumsSortNewestFirstWithRepresentativeSongs() {
        val oldSong = song(1L, "Old", albumId = 10L, album = "Old Album", dateAdded = 100L)
        val newSong = song(2L, "New", albumId = 20L, album = "New Album", dateAdded = 500L)
        val albums = listOf(
            Album(id = 10L, name = "Old Album", artist = "Artist", songCount = 1, year = "2020"),
            Album(id = 20L, name = "New Album", artist = "Artist", songCount = 1, year = "2025")
        )

        val items = buildRecentlyAddedAlbums(albums, listOf(oldSong, newSong), limit = 5)
        assertEquals(listOf(20L, 10L), items.map { it.album.id })
        assertEquals(2L, items.first().representativeSong.id)
    }

    @Test
    fun recentlyPlayedDeduplicatesSongsAndOrdersNewestFirst() {
        val s1 = song(1L, "First")
        val s2 = song(2L, "Second")
        val history = listOf(
            PlaybackHistoryEntry(songId = 1L, title = "First", artist = "Artist", album = "Album 1", playedAt = 10_000L),
            PlaybackHistoryEntry(songId = 2L, title = "Second", artist = "Artist", album = "Album 2", playedAt = 30_000L),
            PlaybackHistoryEntry(songId = 1L, title = "First", artist = "Artist", album = "Album 1", playedAt = 50_000L)
        )

        val items = buildRecentlyPlayedItems(listOf(s1, s2), history, limit = 4)
        assertEquals(listOf(1L, 2L), items.map { it.song.id })
        assertEquals(50_000L, items.first().playedAtMs)
    }

    @Test
    fun mostPlayedOrdersByPlayCountAndFallsBackToFavorites() {
        val s1 = song(1L, "One")
        val s2 = song(2L, "Two")
        val s3 = song(3L, "Three")
        val stats = listOf(
            SongPlaybackStats(1L, "One", "Artist", "Album 1", playCount = 5, listenedMs = 1000L, lastPlayedAt = 10L),
            SongPlaybackStats(2L, "Two", "Artist", "Album 2", playCount = 12, listenedMs = 2000L, lastPlayedAt = 20L)
        )
        val favorites = setOf(s3.playlistIdentityKey(), s2.playlistIdentityKey())

        val items = buildMostPlayedItems(listOf(s1, s2, s3), stats, favorites, limit = 4)
        assertEquals(listOf(2L, 1L, 3L), items.map { it.song.id })
        assertTrue(items[0].isFavorite)
        assertEquals(12, items[0].playCount)
        assertTrue(items[2].isFavorite)
        assertEquals(0, items[2].playCount)
    }

    @Test
    fun heroGradientStaysDarkAndReadableEvenForWhiteCoverSeed() {
        val gradient = deriveHeroGradientColors(Color.White)
        assertEquals(3, gradient.size)
        assertTrue(gradient.all { it.luminance() < 0.35f })
    }

    @Test
    fun relativeTimeFormatsBucketsCorrectly() {
        val labels = RelativeTimeLabels(
            justNow = "Just now",
            minutesAgo = { "${it}m ago" },
            hoursAgo = { "${it}h ago" },
            yesterday = "Yesterday",
            daysAgo = { "${it}d ago" }
        )
        val now = 10_000_000_000L
        assertEquals("Just now", formatHomeRelativeTime(now - 30_000L, now, labels))
        assertEquals("12m ago", formatHomeRelativeTime(now - 12 * 60_000L, now, labels))
        assertEquals("3h ago", formatHomeRelativeTime(now - 3 * 3_600_000L, now, labels))
        assertEquals("Yesterday", formatHomeRelativeTime(now - 26 * 3_600_000L, now, labels))
        assertEquals("4d ago", formatHomeRelativeTime(now - 4 * 86_400_000L, now, labels))
    }
}
