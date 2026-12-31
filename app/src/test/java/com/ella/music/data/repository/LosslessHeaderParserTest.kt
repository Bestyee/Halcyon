package com.ella.music.data.repository

import com.ella.music.data.model.AudioInfo
import com.ella.music.ui.components.formatSongCompactSpec
import com.ella.music.ui.components.formatSongSizeShort
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LosslessHeaderParserTest {
    private fun buildFlacStreamInfoBytes(
        sampleRate: Int,
        channels: Int,
        bitDepth: Int,
        id3PrefixPayloadSize: Int = 0
    ): ByteArray {
        val flac = ByteArray(42)
        flac[0] = 'f'.code.toByte()
        flac[1] = 'L'.code.toByte()
        flac[2] = 'a'.code.toByte()
        flac[3] = 'C'.code.toByte()
        // Metadata block header: last-block=0, type=0 (STREAMINFO), length=34
        flac[4] = 0x00
        flac[5] = 0x00
        flac[6] = 0x00
        flac[7] = 34
        // Bytes 10..13 of STREAMINFO (offset 18..21 in flac)
        val chMinus1 = channels - 1
        val bpsMinus1 = bitDepth - 1
        flac[18] = ((sampleRate ushr 12) and 0xFF).toByte()
        flac[19] = ((sampleRate ushr 4) and 0xFF).toByte()
        flac[20] = (((sampleRate and 0x0F) shl 4) or ((chMinus1 and 0x07) shl 1) or ((bpsMinus1 ushr 4) and 0x01)).toByte()
        flac[21] = ((bpsMinus1 and 0x0F) shl 4).toByte()

        if (id3PrefixPayloadSize <= 0) return flac
        val id3 = ByteArray(10 + id3PrefixPayloadSize)
        id3[0] = 'I'.code.toByte()
        id3[1] = 'D'.code.toByte()
        id3[2] = '3'.code.toByte()
        id3[3] = 3
        id3[6] = ((id3PrefixPayloadSize ushr 21) and 0x7F).toByte()
        id3[7] = ((id3PrefixPayloadSize ushr 14) and 0x7F).toByte()
        id3[8] = ((id3PrefixPayloadSize ushr 7) and 0x7F).toByte()
        id3[9] = (id3PrefixPayloadSize and 0x7F).toByte()
        return id3 + flac
    }

    private fun buildWavHeaderBytes(
        sampleRate: Int,
        channels: Int,
        bitDepth: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitDepth / 8)
        val blockAlign = channels * (bitDepth / 8)
        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1) // PCM
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign.toShort())
        buf.putShort(bitDepth.toShort())
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(0)
        return buf.array()
    }

    @Test
    fun parsesHiResFlacStreamInfoHeader() {
        val bytes = buildFlacStreamInfoBytes(sampleRate = 96_000, channels = 2, bitDepth = 24)
        val parsed = parseLosslessStreamHeader(bytes)
        assertNotNull(parsed)
        assertEquals("audio/flac", parsed!!.mimeType)
        assertEquals(96_000, parsed.sampleRate)
        assertEquals(24, parsed.bitDepth)
        assertEquals(2, parsed.channels)
    }

    @Test
    fun parsesId3PrefixedFlacStreamInfoHeader() {
        val bytes = buildFlacStreamInfoBytes(
            sampleRate = 44_100,
            channels = 2,
            bitDepth = 16,
            id3PrefixPayloadSize = 128
        )
        val parsed = parseLosslessStreamHeader(bytes)
        assertNotNull(parsed)
        assertEquals("audio/flac", parsed!!.mimeType)
        assertEquals(44_100, parsed.sampleRate)
        assertEquals(16, parsed.bitDepth)
        assertEquals(2, parsed.channels)
    }

    @Test
    fun parsesRiffWavFmtHeader() {
        val bytes = buildWavHeaderBytes(sampleRate = 96_000, channels = 2, bitDepth = 24)
        val parsed = parseLosslessStreamHeader(bytes)
        assertNotNull(parsed)
        assertEquals("audio/wav", parsed!!.mimeType)
        assertEquals(96_000, parsed.sampleRate)
        assertEquals(24, parsed.bitDepth)
        assertEquals(2, parsed.channels)
        assertEquals(4_608_000, parsed.bitRate)
    }

    @Test
    fun returnsNullForMp3OrTruncatedData() {
        val mp3Frame = ByteArray(64).apply {
            this[0] = 0xFF.toByte()
            this[1] = 0xFB.toByte()
        }
        assertNull(parseLosslessStreamHeader(mp3Frame))
        assertNull(parseLosslessStreamHeader(byteArrayOf(0x66, 0x4C, 0x61, 0x43)))
    }

    @Test
    fun formatsCompactAudioSpecAndFileSize() {
        val hiRes = AudioInfo(format = "FLAC", sampleRate = 96_000, bitDepth = 24, bitRate = 2_880_000)
        assertEquals("FLAC · 24bit/96kHz", formatSongCompactSpec(hiRes))

        val cdQuality = AudioInfo(format = "FLAC", sampleRate = 44_100, bitDepth = 16, bitRate = 920_000)
        assertEquals("FLAC · 16bit/44.1kHz", formatSongCompactSpec(cdQuality))

        val mp3 = AudioInfo(format = "MP3", sampleRate = 44_100, bitDepth = 0, bitRate = 320_000)
        assertEquals("MP3 · 320kbps", formatSongCompactSpec(mp3))

        assertEquals("42.5 MB", formatSongSizeShort((42.5 * 1024 * 1024).toLong()))
        assertEquals("512 KB", formatSongSizeShort(512 * 1024L))
        assertEquals("", formatSongSizeShort(0L))
    }
}
