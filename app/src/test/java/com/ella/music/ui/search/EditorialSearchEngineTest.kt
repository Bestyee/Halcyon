package com.ella.music.ui.search

import androidx.compose.ui.graphics.Color
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.FAVORITES_PLAYLIST_ID
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.UserPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialSearchEngineTest {
    private val liveTrack = Song(
        id = 1L,
        title = "剑匣破",
        artist = "张申骋 · Ice Paper",
        album = "致予新世界 · 现场精选",
        albumId = 100L,
        duration = 221_000L,
        path = "/navidrome/1.flac",
        fileName = "01 - 剑匣破.flac",
        albumArtist = "鸣潮",
        genre = "Live",
        year = "2026"
    )

    private val ostTrack = Song(
        id = 2L,
        title = "Catch Me If You Can",
        artist = "鸣潮",
        album = "Catch Me If You Can",
        albumId = 101L,
        duration = 187_000L,
        path = "/navidrome/2.flac",
        fileName = "01 - Catch Me If You Can.flac",
        albumArtist = "鸣潮",
        genre = "Game Soundtrack",
        year = "2026",
        composer = "TERRY ZHONG 钟天利",
        customTags = mapOf("LABEL" to listOf("KURO GAMES"))
    )

    private val popTrack = Song(
        id = 3L,
        title = "Anytime Anywhere",
        artist = "milet",
        album = "Anytime Anywhere",
        albumId = 102L,
        duration = 230_000L,
        path = "/phone/3.flac",
        fileName = "01 - Anytime Anywhere.flac",
        albumArtist = "milet",
        genre = "J-Pop",
        year = "2023"
    )

    private val allSongs = listOf(liveTrack, ostTrack, popTrack)

    @Test
    fun albumArtistSearchIncludesLiveGuestTracksAndMarksReason() {
        val playlists = listOf(
            UserPlaylist(id = "pl1", name = "鸣潮 · 现场与原声", songs = emptyList(), createdAt = 1L, updatedAt = 1L),
            UserPlaylist(id = "pl2", name = "游戏原声精选", songs = emptyList(), createdAt = 2L, updatedAt = 2L)
        )
        val byId = mapOf("pl1" to listOf(liveTrack, ostTrack), "pl2" to listOf(ostTrack, popTrack))

        val res = collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = playlists,
            playlistSongsById = byId,
            query = "鸣潮"
        )

        assertEquals(listOf(2L, 1L), res.songs.map { it.song.id })
        assertNull(res.songs.first().reason)
        assertEquals(SearchMatchReason.AlbumArtist, res.songs[1].reason)
        assertTrue(res.topHit is SearchTopHit.Artist)
        assertEquals("鸣潮", (res.topHit as SearchTopHit.Artist).hit.name)
        assertEquals(listOf("pl1", "pl2"), res.playlists.map { it.playlist.id })
        assertTrue(res.playlists.first().nameMatched)
        assertEquals(1, res.playlists[1].matchedTrackCount)
    }

    @Test
    fun composerAndLabelMatchImplicitlyWithoutExtraFilterTabs() {
        val composerRes = collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = "钟天利"
        )
        assertEquals(listOf(2L), composerRes.songs.map { it.song.id })
        assertEquals(SearchMatchReason.Composer, composerRes.songs.single().reason)

        val labelRes = collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = "KURO"
        )
        assertEquals(listOf(2L), labelRes.songs.map { it.song.id })
        assertEquals(SearchMatchReason.Label, labelRes.songs.single().reason)
        assertEquals(listOf("Catch Me If You Can"), labelRes.albums.map { it.album.name })
    }

    @Test
    fun lyricMatchingPreservesTimestampsSkipsOpeningMetadataAndSupportsTranslations() {
        val lyrics = listOf(
            LyricLine(timeMs = 0L, text = "作词：霜辰", isOpeningMetadata = true),
            LyricLine(timeMs = 13_190L, text = "月 弯成夜色孤刃"),
            LyricLine(timeMs = 26_460L, text = "风 卷来九天霜辰", translation = "Wind sweeps the frosty stars"),
            LyricLine(timeMs = 99_000L, text = "...")
        )

        val zhHits = findMatchingLyricHits(liveTrack, lyrics, "九天霜辰")
        assertEquals(1, zhHits.size)
        assertEquals(26_460L, zhHits.single().timeMs)
        assertEquals("00:26", formatLyricTimestamp(zhHits.single().timeMs))

        val enHits = findMatchingLyricHits(liveTrack, lyrics, "frosty stars")
        assertEquals(1, enHits.size)
        assertEquals("Wind sweeps the frosty stars", enHits.single().lineText)

        val merged = collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = "九天霜辰",
            lyricHits = zhHits
        )
        assertEquals(listOf(1L), merged.songs.map { it.song.id })
        assertEquals(SearchMatchReason.Lyric, merged.songs.single().reason)
        assertTrue(merged.topHit is SearchTopHit.Track)
    }

    @Test
    fun browseBucketsReflectHiResOfflineAndGenresWithFallbacks() {
        val catalog = MusicCatalog(
            server = listOf(liveTrack, ostTrack),
            phone = listOf(popTrack),
            downloaded = setOf(1L)
        )
        val buckets = buildSearchBrowseBuckets(
            pool = allSongs,
            catalog = catalog,
            hiResSongIds = setOf(1L, 2L),
            playbackStats = listOf(
                SongPlaybackStats(
                    songId = 2L,
                    title = ostTrack.title,
                    artist = ostTrack.artist,
                    album = ostTrack.album,
                    playCount = 12,
                    listenedMs = 2_000_000L,
                    lastPlayedAt = 1L
                )
            )
        )
        assertEquals(listOf("hires", "offline", "ost", "pop"), buckets.map { it.key })
        assertEquals(2, buckets[0].songs.size)
        assertEquals(2, buckets[1].songs.size)
        assertEquals(1, buckets[2].songs.size)
        assertEquals(2, buckets[3].songs.size)

        val noGenrePool = listOf(popTrack.copy(genre = ""))
        val fallbackBuckets = buildSearchBrowseBuckets(
            pool = noGenrePool,
            catalog = MusicCatalog(server = noGenrePool),
            hiResSongIds = emptySet(),
            playbackStats = emptyList()
        )
        assertEquals(listOf("hires", "offline", "recent", "frequent"), fallbackBuckets.map { it.key })
    }

    @Test
    fun highlightSearchTextMarksAllMatchingTokensSafely() {
        val highlighted = buildHighlightedText(
            text = "Catch Me If You Can (Live)",
            tokens = listOf("catch", "(live)"),
            highlightBg = Color.Yellow,
            highlightFg = Color.Red
        )
        assertEquals("Catch Me If You Can (Live)", highlighted.text)
        assertEquals(2, highlighted.spanStyles.size)
        assertEquals(0, highlighted.spanStyles[0].start)
        assertEquals(5, highlighted.spanStyles[0].end)
        assertEquals(20, highlighted.spanStyles[1].start)
        assertEquals(26, highlighted.spanStyles[1].end)
    }

    @Test
    fun favoritesPlaylistMatchesLocalizedDisplayName() {
        val fav = UserPlaylist(id = FAVORITES_PLAYLIST_ID, name = "Favorites", songs = emptyList(), createdAt = 1L, updatedAt = 1L)
        val res = collectEditorialSearchResults(
            pool = allSongs,
            allPool = allSongs,
            playlists = listOf(fav),
            playlistSongsById = mapOf(FAVORITES_PLAYLIST_ID to listOf(liveTrack)),
            query = "喜欢",
            favoritesDisplayName = "我喜欢的音乐"
        )
        assertEquals(listOf(FAVORITES_PLAYLIST_ID), res.playlists.map { it.playlist.id })
        assertTrue(res.playlists.single().nameMatched)
    }

    @Test
    fun titleMatchesRankAheadOfLyricOnlyMatchesForSongsAndTopHit() {
        val lyricOnly = liveTrack.copy(id = 10L, title = "Throw Away Your Mask")
        val titleMatch = liveTrack.copy(id = 11L, title = "I believe")
        val lyricHits = listOf(SearchLyricHit(lyricOnly, 75_000L, "Believe in me"))

        val res = collectEditorialSearchResults(
            pool = listOf(lyricOnly, titleMatch),
            allPool = listOf(lyricOnly, titleMatch),
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = "believe",
            lyricHits = lyricHits
        )

        assertEquals(listOf(11L, 10L), res.songs.map { it.song.id })
        assertEquals(11L, (res.topHit as SearchTopHit.Track).hit.song.id)
    }

    @Test
    fun hiResCandidateFilterSkipsKnownLossyFormatsAndKeepsLosslessOrUnknown() {
        val mp3ByExt = liveTrack.copy(id = 20L, fileName = "track.mp3", mimeType = "")
        val mp3ByMime = liveTrack.copy(id = 21L, fileName = "stream", path = "http://host/rest/stream?id=1", mimeType = "audio/mpeg")
        val flacTrack = liveTrack.copy(id = 22L, fileName = "track.flac", mimeType = "audio/flac")
        val m4aTrack = liveTrack.copy(id = 23L, fileName = "track.m4a", mimeType = "audio/mp4")
        val unknownStream = liveTrack.copy(id = 24L, fileName = "", path = "http://host/rest/stream?id=2", mimeType = "")

        assertFalse(isPlausiblyHiResCandidate(mp3ByExt))
        assertFalse(isPlausiblyHiResCandidate(mp3ByMime))
        assertTrue(isPlausiblyHiResCandidate(flacTrack))
        assertTrue(isPlausiblyHiResCandidate(m4aTrack))
        assertTrue(isPlausiblyHiResCandidate(unknownStream))

        assertTrue(isHiResAudioInfo(AudioInfo(format = "FLAC", bitRate = 2800, sampleRate = 96_000, bitDepth = 24, channels = 2)))
        assertFalse(isHiResAudioInfo(AudioInfo(format = "FLAC", bitRate = 900, sampleRate = 44_100, bitDepth = 16, channels = 2)))
        assertFalse(isHiResAudioInfo(null))
    }

    @Test
    fun lyricSearchCandidatesPrioritizeOfflineAndInlineAndCapUncachedRemote() {
        val downloaded = liveTrack.copy(id = 1L)
        val phone = popTrack.copy(id = 2L)
        val inlineRemote = ostTrack.copy(id = 3L, onlineLyrics = "[00:01.00]hello")
        val remotes = (10L..19L).map { id ->
            ostTrack.copy(id = id, title = "Remote $id", onlineLyrics = "")
        }
        val catalog = MusicCatalog(
            server = listOf(downloaded, inlineRemote) + remotes,
            phone = listOf(phone),
            downloaded = setOf(1L)
        )
        val pool = listOf(downloaded, phone, inlineRemote) + remotes

        val candidates = selectLyricSearchCandidates(pool, catalog, maxUncachedRemote = 3)
        assertEquals(6, candidates.size)
        assertEquals(setOf(1L, 2L, 3L), candidates.take(3).map { it.id }.toSet())
        assertEquals(listOf(10L, 11L, 12L), candidates.drop(3).map { it.id })
    }

    @Test
    fun tradeoffAKeepsDeviceOnlyTracksInSongSearchWithoutPollutingArtistsOrAlbums() {
        val navidrome = ostTrack.copy(id = 1L, title = "定玄", artist = "鸣潮先约电台", album = "定玄", onlineSource = "navidrome", onlineId = "nv1")
        val deviceOnly = popTrack.copy(id = -2L, title = "愿戴荣光坠入天渊", artist = "jixwang", album = "真伪之塔", path = "content://media/external/audio/media/2", onlineSource = "", onlineId = "")
        val catalog = MusicCatalog(server = listOf(navidrome), phone = listOf(deviceOnly))
        val pool = catalog.tracks(MusicScope.All)

        val res = collectEditorialSearchResults(
            pool = pool,
            allPool = pool,
            playlists = emptyList(),
            playlistSongsById = emptyMap(),
            query = "jixwang",
            structuredArtistPool = catalog.structuredTracks(MusicScope.All, forArtists = true),
            structuredAlbumPool = catalog.structuredTracks(MusicScope.All, forArtists = false),
            structuredAllAlbumPool = catalog.structuredTracks(MusicScope.All, forArtists = false)
        )

        assertEquals(listOf(-2L), res.songs.map { it.song.id })
        assertTrue(res.artists.isEmpty())
        assertTrue(res.albums.isEmpty())
    }
}
