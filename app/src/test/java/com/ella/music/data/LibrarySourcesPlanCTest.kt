package com.ella.music.data

import com.ella.music.data.model.Song
import com.ella.music.ui.home.releasesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySourcesPlanCTest {
    private fun song(
        id: Long,
        title: String,
        artist: String = "",
        album: String = "",
        albumArtist: String = "",
        duration: Long = 200_000L,
        path: String = "content://media/external/audio/media/$id",
        onlineSource: String = "",
        onlineId: String = ""
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        duration = duration,
        path = path,
        fileName = "$title.flac",
        albumArtist = albumArtist,
        onlineSource = onlineSource,
        onlineId = onlineId
    )

    @Test
    fun multiArtistDelimiterDifferencesPairCleanlyWithoutMergingUntaggedTracks() {
        val navidromeTrack = song(
            id = 1L,
            title = "剑匣破",
            artist = "张申骋 • Ice Paper",
            album = "致予新世界 · 现场精选",
            duration = 221_000L,
            path = "http://192.168.1.5:4533/rest/stream?id=nv1",
            onlineSource = "navidrome",
            onlineId = "nv1"
        )
        val phoneDifferentOrderAndSlash = song(
            id = -10L,
            title = "剑匣破",
            artist = "Ice Paper / 张申骋",
            album = "致予新世界 · 现场精选",
            duration = 221_500L
        )
        val looseUntaggedPhone = song(
            id = -11L,
            title = "夜曲_钢琴翻弹",
            artist = "",
            album = "",
            duration = 198_000L
        )

        val catalog = MusicCatalog(
            server = listOf(navidromeTrack),
            phone = listOf(phoneDifferentOrderAndSlash, looseUntaggedPhone),
            downloaded = setOf(1L),
            phoneFolders = mapOf(-10L to "Music / 现场", -11L to "Download / 音乐")
        )

        assertEquals(phoneDifferentOrderAndSlash, catalog.localCopies[1L])
        // All scope deduplicates paired track (keeps downloaded server track + unmatched loose phone track).
        assertEquals(listOf(1L, -11L), catalog.tracks(MusicScope.All).map { it.id })
        // Offline scope deduplicates downloaded + paired local copy, keeping loose phone track.
        assertEquals(listOf(1L, -11L), catalog.tracks(MusicScope.Offline).map { it.id })
        assertEquals("Music / 现场", catalog.folderOf(navidromeTrack))
        assertEquals("Download / 音乐", catalog.folderOf(looseUntaggedPhone))
    }

    @Test
    fun systemAudioFilterRejectsShortClipsSmallFilesAndNoisePaths() {
        assertFalse(shouldIncludeSystemAudio(durationMs = 3_000L, sizeBytes = 500_000L, relativePath = "Music/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 14_999L, sizeBytes = 500_000L, relativePath = "Music/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 60_000L, sizeBytes = 50_000L, relativePath = "Music/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 60_000L, sizeBytes = 500_000L, relativePath = "MIUI/sound_recorder/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 60_000L, sizeBytes = 500_000L, relativePath = "Android/media/com.tencent.mm/MicroMsg/voice2/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 60_000L, sizeBytes = 500_000L, relativePath = "Notifications/"))
        assertFalse(shouldIncludeSystemAudio(durationMs = 60_000L, sizeBytes = 500_000L, relativePath = "Android/data/com.game/cache/"))

        assertTrue(shouldIncludeSystemAudio(durationMs = 15_000L, sizeBytes = 100L * 1024L, relativePath = "Music/"))
        assertTrue(shouldIncludeSystemAudio(durationMs = 210_000L, sizeBytes = 4_800_000L, relativePath = "Download/音乐/"))
        assertTrue(shouldIncludeSystemAudio(durationMs = 180_000L, sizeBytes = 0L, relativePath = "Music/"))
    }

    @Test
    fun structuredChecksAndReleasesExcludeLooseUntaggedPhoneTracks() {
        val structured = song(id = 1L, title = "Anytime Anywhere", artist = "milet", album = "Anytime Anywhere")
        val looseWithArtistOnly = song(id = -2L, title = "晴天 (翻唱)", artist = "林小宇", album = "")
        val looseNoTags = song(id = -3L, title = "夜曲_live", artist = "<unknown>", album = "<unknown>")

        assertTrue(structured.hasStructuredAlbum())
        assertTrue(structured.hasStructuredArtist())
        assertFalse(looseWithArtistOnly.hasStructuredAlbum())
        assertTrue(looseWithArtistOnly.hasStructuredArtist())
        assertFalse(looseNoTags.hasStructuredAlbum())
        assertFalse(looseNoTags.hasStructuredArtist())

        val releases = releasesFor(
            tracks = listOf(structured, looseWithArtistOnly, looseNoTags),
            all = listOf(structured, looseWithArtistOnly, looseNoTags)
        )
        assertEquals(listOf("Anytime Anywhere"), releases.map { it.album.name })
    }

    @Test
    fun formatPhoneFolderLabelProducesCompactReadableName() {
        assertEquals("Download / 音乐", formatPhoneFolderLabel("primary:Download/音乐/"))
        assertEquals("Music / 无损", formatPhoneFolderLabel("/storage/emulated/0/Music/无损"))
        assertEquals("原声 / 现场", formatPhoneFolderLabel("primary:Audio/原声/现场"))
    }

    @Test
    fun pairedBarePhoneCopyPreservesNavidromeMetadataAndRoutesTransportViaMirror() {
        val curatedNavidrome = Song(
            id = 9223372036174783986L,
            title = "红昭愿",
            artist = "流芒菌",
            album = "红昭愿",
            albumId = 0L,
            duration = 173_000L,
            path = "http://192.168.1.5:4533/rest/stream.view?id=nv_hz",
            fileName = "红昭愿.flac",
            albumArtist = "流芒菌",
            genre = "国风",
            year = "2017",
            trackNumber = 1,
            discNumber = 1,
            coverUrl = "http://192.168.1.5:4533/rest/getCoverArt.view?id=mf-hz",
            onlineSource = "navidrome",
            onlineId = "nv_hz"
        )
        val barePhoneCopy = Song(
            id = -8675238020840670658L,
            title = "红昭愿",
            artist = "流芒菌",
            album = "红昭愿",
            albumId = -8675238020840670658L,
            duration = 173_217L,
            path = "content://media/external/audio/media/1000009851",
            fileName = "流芒菌 - 红昭愿.flac",
            fileSize = 20_331_598L,
            coverUrl = "",
            genre = "",
            year = ""
        )

        val catalog = MusicCatalog(
            server = listOf(curatedNavidrome),
            phone = listOf(barePhoneCopy),
            downloaded = emptySet(),
            phoneFolders = mapOf(barePhoneCopy.id to "kgmusic / download")
        )
        PhoneLocalMirror.update(catalog.server, catalog.localCopies)
        try {
            // Identity & curated metadata stay Navidrome across All, Offline, and Phone scopes.
            val allTrack = catalog.tracks(MusicScope.All).single()
            assertEquals(curatedNavidrome.id, allTrack.id)
            assertEquals("http://192.168.1.5:4533/rest/getCoverArt.view?id=mf-hz", allTrack.coverUrl)
            assertEquals("2017", allTrack.year)
            assertEquals("国风", allTrack.genre)
            assertEquals("navidrome", allTrack.onlineSource)
            assertEquals("nv_hz", allTrack.onlineId)

            assertEquals(listOf(curatedNavidrome), catalog.tracks(MusicScope.Offline))
            assertEquals(listOf(curatedNavidrome), catalog.tracks(MusicScope.Phone))
            assertTrue(catalog.hasLocalMirror(allTrack))
            assertFalse(catalog.isDeviceOnly(allTrack))
            assertTrue(catalog.isOfflinePlayable(allTrack))
            assertEquals("kgmusic / download", catalog.folderOf(allTrack))

            // Transport layer resolves local content:// mirror both by ID and by onlineSource:onlineId.
            assertEquals("content://media/external/audio/media/1000009851", PhoneLocalMirror.localPathFor(allTrack))
            val refreshedStreamCopy = curatedNavidrome.copy(id = 42L, path = "http://192.168.1.5:4533/rest/stream?v=2")
            assertEquals("content://media/external/audio/media/1000009851", PhoneLocalMirror.localPathFor(refreshedStreamCopy))
        } finally {
            PhoneLocalMirror.update(emptyList(), emptyMap())
        }
    }

    @Test
    fun tradeoffAKeepsCuratedAlbumsAndArtistsStrictToNavidromeInPrimaryScopes() {
        val navidromeSong = song(
            id = 1L,
            title = "赤伶",
            artist = "HITA",
            album = "赤伶",
            path = "http://192.168.1.5:4533/rest/stream?id=nv1",
            onlineSource = "navidrome",
            onlineId = "nv1"
        )
        val deviceTaggedButUncurated = song(
            id = -2L,
            title = "愿戴荣光坠入天渊",
            artist = "jixwang",
            album = "真伪之塔"
        )
        val deviceLooseUntagged = song(
            id = -3L,
            title = "单依纯-想你时风起",
            artist = "",
            album = ""
        )

        val catalog = MusicCatalog(
            server = listOf(navidromeSong),
            phone = listOf(deviceTaggedButUncurated, deviceLooseUntagged),
            downloaded = emptySet()
        )

        // All songs scope includes everything so device-only tracks remain playable & searchable.
        assertEquals(listOf(1L, -2L, -3L), catalog.tracks(MusicScope.All).map { it.id })
        // Tradeoff A: All & Offline structured Artists/Albums strictly reflect curated Navidrome only.
        assertEquals(listOf(1L), catalog.structuredTracks(MusicScope.All, forArtists = false).map { it.id })
        assertEquals(listOf(1L), catalog.structuredTracks(MusicScope.All, forArtists = true).map { it.id })
        assertEquals(2, catalog.excludedFromStructuredCount(MusicScope.All, forArtists = false))
        assertTrue(catalog.structuredTracks(MusicScope.Offline, forArtists = false).isEmpty())
        // Explicit Phone scope still surfaces structured phone albums while filtering untagged loose tracks.
        assertEquals(listOf(-2L), catalog.structuredTracks(MusicScope.Phone, forArtists = false).map { it.id })

        // Pure local setup (no Navidrome server) falls back gracefully to structured phone tracks.
        val phoneOnlyCatalog = MusicCatalog(
            server = emptyList(),
            phone = listOf(deviceTaggedButUncurated, deviceLooseUntagged)
        )
        assertEquals(listOf(-2L), phoneOnlyCatalog.structuredTracks(MusicScope.All, forArtists = false).map { it.id })
    }

    @Test
    fun safDirectorySidecarsMatchExactLyricsAndCoverPriority() {
        val lyrics = listOf(
            "01 - 红昭愿.elrc" to "content://tree/doc/elrc",
            "01 - 红昭愿.lrc" to "content://tree/doc/lrc",
            "01 - 红昭愿.ttml" to "content://tree/doc/ttml",
            "other.lrc" to "content://tree/doc/other"
        )
        val images = listOf(
            "front.png" to "content://tree/doc/front",
            "cover.jpg" to "content://tree/doc/cover",
            "01 - 红昭愿.png" to "content://tree/doc/songcover"
        )

        val sidecars = matchDirectorySidecars(
            audioFileName = "01 - 红昭愿.flac",
            lyricFiles = lyrics,
            imageFiles = images
        )

        assertEquals("content://tree/doc/ttml", sidecars.ttmlUri)
        assertEquals("content://tree/doc/lrc", sidecars.lrcUri)
        assertEquals("content://tree/doc/songcover", sidecars.songCoverUri)
        assertEquals("content://tree/doc/cover", sidecars.folderCoverUri)

        val beforeRev = PhoneLocalSidecars.revision
        PhoneLocalSidecars.update(mapOf("content://tree/doc/song.flac" to sidecars))
        try {
            assertTrue(PhoneLocalSidecars.revision > beforeRev)
            assertEquals("content://tree/doc/ttml", PhoneLocalSidecars.lyricUri("content://tree/doc/song.flac", preferTtml = true))
            assertEquals("content://tree/doc/lrc", PhoneLocalSidecars.lyricUri("content://tree/doc/song.flac", preferTtml = false))
            assertEquals("content://tree/doc/songcover", PhoneLocalSidecars.songCoverUri("content://tree/doc/song.flac"))
            assertEquals("content://tree/doc/cover", PhoneLocalSidecars.folderCoverUri("content://tree/doc/song.flac"))
        } finally {
            PhoneLocalSidecars.update(emptyMap())
        }
    }
}
