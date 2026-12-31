package com.ella.music.ui.settings

import com.ella.music.data.SettingsManager
import com.ella.music.data.remote.RemoteMusicProvider
import com.ella.music.data.remote.RemoteMusicSourceConfig
import com.ella.music.data.remote.SavedRemoteServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class EditorialSettingsHelpersTest {

    @Test
    fun lyricSizePresetRoundTripsAllThreeTiersAndBoundaries() {
        assertEquals(LyricSizePreset.Small, lyricSizePresetFor(LyricSizePreset.Small.primarySp))
        assertEquals(LyricSizePreset.Standard, lyricSizePresetFor(LyricSizePreset.Standard.primarySp))
        assertEquals(LyricSizePreset.Large, lyricSizePresetFor(LyricSizePreset.Large.primarySp))

        assertEquals(LyricSizePreset.Small, lyricSizePresetFor(20))
        assertEquals(LyricSizePreset.Small, lyricSizePresetFor(28))
        assertEquals(LyricSizePreset.Standard, lyricSizePresetFor(29))
        assertEquals(LyricSizePreset.Standard, lyricSizePresetFor(34))
        assertEquals(LyricSizePreset.Large, lyricSizePresetFor(35))
        assertEquals(LyricSizePreset.Large, lyricSizePresetFor(42))
    }

    @Test
    fun formatStorageSizeFormatsAllUnitsCleanly() {
        assertEquals("0 B", formatStorageSize(-50L))
        assertEquals("0 B", formatStorageSize(0L))
        assertEquals("512 B", formatStorageSize(512L))
        assertEquals("1 KB", formatStorageSize(1024L))
        assertEquals("250 KB", formatStorageSize(250L * 1024L))
        assertEquals("1.5 MB", formatStorageSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.25 GB", formatStorageSize((2.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun computeStorageBreakdownSeparatesOfflineAudioFromCoverCacheAndIgnoresLogs() {
        val tempRoot = createTempDirectory("halcyon_storage_test").toFile()
        try {
            val streamDir = File(tempRoot, "remote_stream_audio").apply { mkdirs() }
            val legacyAudioDir = File(tempRoot, "webdav_audio").apply { mkdirs() }
            val coilDir = File(tempRoot, "coil3_disk_cache/nested").apply { mkdirs() }
            val metaDir = File(tempRoot, "webdav_metadata_headers").apply { mkdirs() }
            val logsDir = File(tempRoot, "shared_logs").apply { mkdirs() }

            File(streamDir, "track1.flac").writeBytes(ByteArray(3000))
            File(legacyAudioDir, "track2.mp3").writeBytes(ByteArray(1000))
            File(coilDir, "cover.jpg").writeBytes(ByteArray(1500))
            File(metaDir, "hdr.bin").writeBytes(ByteArray(500))
            File(logsDir, "app.log").writeBytes(ByteArray(9999))

            val breakdown = computeStorageBreakdown(tempRoot)
            assertEquals(4000L, breakdown.offlineAudioBytes)
            assertEquals(2000L, breakdown.cacheBytes)
            assertEquals(6000L, breakdown.totalBytes)
            assertEquals(4000f / 6000f, breakdown.offlineFraction, 0.0001f)
            assertEquals(2000f / 6000f, breakdown.cacheFraction, 0.0001f)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun resolveActiveNavidromeDisplayNameHandlesNameHostFallbackAndUnconfigured() {
        val unconfigured = SavedRemoteServer(
            id = "empty",
            name = "Draft",
            config = RemoteMusicSourceConfig(provider = RemoteMusicProvider.Navidrome, baseUrl = "")
        )
        assertNull(resolveActiveNavidromeDisplayName(listOf(unconfigured), "empty"))

        val named = SavedRemoteServer(
            id = "home",
            name = "家里 NAS",
            config = RemoteMusicSourceConfig(
                provider = RemoteMusicProvider.Navidrome,
                baseUrl = "https://music.example.com:4533",
                username = "alice",
                password = "secret"
            )
        )
        val urlOnly = SavedRemoteServer(
            id = "office",
            name = "",
            config = RemoteMusicSourceConfig(
                provider = RemoteMusicProvider.Navidrome,
                baseUrl = "http://192.168.1.9:4533/rest",
                username = "bob",
                password = "pw"
            )
        )
        assertEquals("家里 NAS", resolveActiveNavidromeDisplayName(listOf(named, urlOnly), "home"))
        assertEquals("192.168.1.9:4533", resolveActiveNavidromeDisplayName(listOf(named, urlOnly), "office"))
        assertEquals("家里 NAS", resolveActiveNavidromeDisplayName(listOf(named, urlOnly), "unknown-id"))
    }

    @Test
    fun playerStyleCatalogCoversAllNineRealStyles() {
        val expectedIds = setOf(
            SettingsManager.PLAYER_PAGE_STYLE_HALCYON,
            SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC,
            SettingsManager.PLAYER_PAGE_STYLE_IMMERSIVE_LYRICS,
            SettingsManager.PLAYER_PAGE_STYLE_VINYL_TURNTABLE,
            SettingsManager.PLAYER_PAGE_STYLE_FAN_CARDS,
            SettingsManager.PLAYER_PAGE_STYLE_CINEMASCOPE,
            SettingsManager.PLAYER_PAGE_STYLE_SIGNAL,
            SettingsManager.PLAYER_PAGE_STYLE_EDITORIAL,
            SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL
        )
        val actualIds = editorialPlayerStyleOptions.map { it.styleId }
        assertEquals(9, actualIds.size)
        assertEquals(expectedIds, actualIds.toSet())
        expectedIds.forEach { styleId ->
            assertTrue(playerStyleLabelRes(styleId) != 0)
        }
    }

    @Test
    fun formatRemoteBitRateLabelHandlesOriginalAndExplicitRates() {
        assertEquals("原画质", formatRemoteBitRateLabel(0, "原画质"))
        assertEquals("Original", formatRemoteBitRateLabel(-128, "Original"))
        assertEquals("320 kbps", formatRemoteBitRateLabel(320, "原画质"))
        assertEquals("192 kbps", formatRemoteBitRateLabel(192, "Original"))
    }
}
