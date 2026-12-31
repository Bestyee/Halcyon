package com.ella.music.ui.home

import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.model.Song
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningActivityTest {
    private fun song(
        id: Long,
        title: String,
        artist: String = "Artist",
        album: String = "Album",
        path: String = "http://192.168.1.5:4533/rest/stream?id=s$id",
        onlineSource: String = "navidrome",
        onlineId: String = "s$id"
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        duration = 210_000L,
        path = path,
        fileName = "$title.flac",
        onlineSource = onlineSource,
        onlineId = onlineId
    )

    private fun anchorNoonMs(): Long = Calendar.getInstance().apply {
        set(2026, Calendar.MAY, 15, 14, 30, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun dedupesRecentHistoryKeepingLatestPositionAndRetainingAllMatchingEntries() {
        val now = anchorNoonMs()
        val hour = 3_600_000L
        val day = 86_400_000L

        val remote = song(id = 1L, title = "晴天", artist = "周杰伦", album = "叶惠美")
        val local = song(
            id = -10L,
            title = "夜曲_钢琴翻弹",
            artist = "",
            album = "",
            path = "content://media/external/audio/media/10",
            onlineSource = "",
            onlineId = ""
        )
        val earlierSong = song(id = 2L, title = "七里香", artist = "周杰伦", album = "七里香")

        val history = listOf(
            PlaybackHistoryEntry(
                entryId = "e1",
                songId = 1L,
                title = remote.title,
                artist = remote.artist,
                album = remote.album,
                playedAt = now - 3 * day
            ),
            PlaybackHistoryEntry(
                entryId = "e2",
                songId = -10L,
                title = local.title,
                artist = local.artist,
                album = local.album,
                playedAt = now - day
            ),
            PlaybackHistoryEntry(
                entryId = "e3",
                songId = 1L,
                title = remote.title,
                artist = remote.artist,
                album = remote.album,
                playedAt = now - hour
            ),
            PlaybackHistoryEntry(
                entryId = "e4",
                songId = 2L,
                title = earlierSong.title,
                artist = earlierSong.artist,
                album = earlierSong.album,
                playedAt = now - 14 * day
            )
        )

        val rows = buildDedupedListeningHistory(
            songs = listOf(remote, local, earlierSong),
            history = history,
            nowMs = now
        )

        assertEquals(listOf(1L, -10L, 2L), rows.map { it.song.id })
        assertEquals(ListeningActivityGroup.Today, rows[0].group)
        assertEquals(now - hour, rows[0].playedAtMs)
        assertEquals(setOf("e1", "e3"), rows[0].matchingEntries.map { it.entryId }.toSet())
        assertEquals(ListeningActivityGroup.Yesterday, rows[1].group)
        assertEquals(ListeningActivityGroup.Earlier, rows[2].group)
    }

    @Test
    fun classifiesTodayYesterdayThisWeekAndEarlierBoundaries() {
        val now = anchorNoonMs()
        val day = 86_400_000L
        assertEquals(ListeningActivityGroup.Today, classifyListeningGroup(now - 10_000L, now))
        assertEquals(ListeningActivityGroup.Yesterday, classifyListeningGroup(now - day, now))
        assertEquals(ListeningActivityGroup.ThisWeek, classifyListeningGroup(now - 4 * day, now))
        assertEquals(ListeningActivityGroup.Earlier, classifyListeningGroup(now - 10 * day, now))
    }

    @Test
    fun buildsRankingsByRangeMetricAndMergesAllTimeStatsWithoutDoubleCounting() {
        val now = anchorNoonMs()
        val day = 86_400_000L
        val shortFrequent = song(id = 1L, title = "短曲高频")
        val longRare = song(id = 2L, title = "长曲低频")
        val legacyFavorite = song(id = 3L, title = "历史最爱")

        val history = listOf(
            PlaybackHistoryEntry(
                entryId = "h1",
                songId = 1L,
                title = shortFrequent.title,
                artist = shortFrequent.artist,
                album = shortFrequent.album,
                playedAt = now - 2 * day,
                listenedMs = 90_000L,
                playCounted = true
            ),
            PlaybackHistoryEntry(
                entryId = "h2",
                songId = 1L,
                title = shortFrequent.title,
                artist = shortFrequent.artist,
                album = shortFrequent.album,
                playedAt = now - day,
                listenedMs = 90_000L,
                playCounted = true
            ),
            PlaybackHistoryEntry(
                entryId = "h3",
                songId = 2L,
                title = longRare.title,
                artist = longRare.artist,
                album = longRare.album,
                playedAt = now - 2 * day,
                listenedMs = 600_000L,
                playCounted = true
            ),
            PlaybackHistoryEntry(
                entryId = "h4",
                songId = 3L,
                title = legacyFavorite.title,
                artist = legacyFavorite.artist,
                album = legacyFavorite.album,
                playedAt = now - 20 * day,
                listenedMs = 300_000L,
                playCounted = true
            )
        )
        val allTimeStats = listOf(
            SongPlaybackStats(
                songId = 1L,
                title = shortFrequent.title,
                artist = shortFrequent.artist,
                album = shortFrequent.album,
                playCount = 2,
                listenedMs = 180_000L,
                lastPlayedAt = now - day
            ),
            SongPlaybackStats(
                songId = 3L,
                title = legacyFavorite.title,
                artist = legacyFavorite.artist,
                album = legacyFavorite.album,
                playCount = 12,
                listenedMs = 2_400_000L,
                lastPlayedAt = now - 20 * day
            )
        )
        val songs = listOf(shortFrequent, longRare, legacyFavorite)

        val days7ByCount = buildListeningRankingRows(
            songs = songs,
            history = history,
            allTimeStats = allTimeStats,
            range = ListeningRankRange.Days7,
            metric = ListeningRankMetric.Count,
            nowMs = now
        )
        assertEquals(listOf(1L, 2L), days7ByCount.map { it.song.id })
        assertEquals(2, days7ByCount.first().playCount)

        val days7ByDuration = buildListeningRankingRows(
            songs = songs,
            history = history,
            allTimeStats = allTimeStats,
            range = ListeningRankRange.Days7,
            metric = ListeningRankMetric.Duration,
            nowMs = now
        )
        assertEquals(listOf(2L, 1L), days7ByDuration.map { it.song.id })

        val days30ByCount = buildListeningRankingRows(
            songs = songs,
            history = history,
            allTimeStats = allTimeStats,
            range = ListeningRankRange.Days30,
            metric = ListeningRankMetric.Count,
            nowMs = now
        )
        assertTrue(days30ByCount.any { it.song.id == 3L && it.playCount == 1 })

        val allTimeByCount = buildListeningRankingRows(
            songs = songs,
            history = history,
            allTimeStats = allTimeStats,
            range = ListeningRankRange.AllTime,
            metric = ListeningRankMetric.Count,
            nowMs = now
        )
        assertEquals(listOf(3L, 1L, 2L), allTimeByCount.map { it.song.id })
        assertEquals(12, allTimeByCount[0].playCount)
        // Must take max(history, stats) instead of summing them into 4.
        assertEquals(2, allTimeByCount[1].playCount)
    }

    @Test
    fun formatsListeningDurationCompactly() {
        val h = { hours: Int, mins: Int -> "${hours}h ${mins}m" }
        val m = { mins: Int -> "${mins}m" }

        assertEquals("1m", formatListeningDurationCompact(15_000L, h, m))
        assertEquals("42m", formatListeningDurationCompact(42 * 60_000L, h, m))
        assertEquals("2h 15m", formatListeningDurationCompact(135 * 60_000L, h, m))
    }
}
