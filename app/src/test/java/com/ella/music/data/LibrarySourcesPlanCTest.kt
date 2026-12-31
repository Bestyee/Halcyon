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
}
