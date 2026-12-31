package com.ella.music.data.metadata

import com.ella.music.data.repository.decodeLyricBytes
import com.ella.music.data.repository.embeddedLyricsContent
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EmbeddedTagReaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesFlacVorbisCommentsWithMultiArtistsFullDateReplayGainAndLyrics() {
        val lrc = "[00:01.00]一纸红笺\n[00:05.50]写入流年"
        val ttml = "<tt xmlns=\"http://www.w3.org/ns/ttml\"><body><div><p begin=\"00:01.00\" end=\"00:04.00\">一纸红笺</p></div></body></tt>"
        val flac = buildFlacBytes(
            listOf(
                "TITLE=红昭愿",
                "ARTIST=流芒菌",
                "ARTIST=音阙诗听",
                "ALBUM=红昭愿",
                "ALBUMARTIST=音阙诗听",
                "DATE=2017-01-12",
                "GENRE=国风",
                "TRACKNUMBER=1/4",
                "DISCNUMBER=1/1",
                "COMPOSER=殇小谨",
                "LYRICIST=荒唐客",
                "ARRANGER=Morri3on",
                "PRODUCER=音阙诗听",
                "ORGANIZATION=音阙诗听音乐",
                "REPLAYGAIN_TRACK_GAIN=-6.42 dB",
                "LYRICS=$lrc",
                "TTML=$ttml"
            )
        )

        val file = tempFolder.newFile("hongzhaoyuan.flac").apply { writeBytes(flac) }
        val info = EmbeddedTagReader.readFromFile(file)
        assertNotNull(info)
        info!!

        assertEquals("红昭愿", info.title)
        assertEquals("流芒菌 • 音阙诗听", info.artist)
        assertEquals("红昭愿", info.album)
        assertEquals("音阙诗听", info.albumArtist)
        assertEquals("2017-01-12", info.year)
        assertEquals("国风", info.genre)
        assertEquals(1, info.trackNumber)
        assertEquals(1, info.discNumber)
        assertEquals("殇小谨", info.composer)
        assertEquals("荒唐客", info.lyricist)
        assertEquals("Morri3on", info.arranger)
        assertEquals("音阙诗听", info.producer)
        assertEquals("-6.42 dB", info.replayGainTrackGain)
        assertEquals(listOf("音阙诗听音乐"), info.customTags["ORGANIZATION"])
        assertEquals(lrc, info.embeddedLyricsContent(preferTtml = false))
        assertEquals(ttml, info.embeddedLyricsContent(preferTtml = true))
    }

    @Test
    fun parsesId3v23Utf16UsltAndPrefersSyncedOverPlain() {
        val plainUslt = buildId3v23UsltFrame(
            encoding = 3,
            description = "plain",
            lyrics = "没有时间轴的纯文本歌词"
        )
        val syncedUslt = buildId3v23UsltFrame(
            encoding = 1,
            description = "",
            lyrics = "[00:12.34]第一句歌词\n[00:16.78]第二句歌词"
        )
        val id3 = buildId3v23Bytes(
            listOf(
                buildId3v23TextFrame("TIT2", 3, "赤伶"),
                buildId3v23TextFrame("TPE1", 3, "HITA"),
                buildId3v23TextFrame("TALB", 3, "赤伶"),
                buildId3v23TextFrame("TPE2", 3, "HITA"),
                buildId3v23TextFrame("TYER", 3, "2018"),
                buildId3v23TextFrame("TRCK", 3, "2/10"),
                buildId3v23TextFrame("TEXT", 3, "清彦"),
                buildId3v23TextFrame("TPUB", 3, "独立发行"),
                buildId3v23TxxxFrame("REPLAYGAIN_ALBUM_GAIN", "-5.10 dB"),
                plainUslt,
                syncedUslt
            )
        )

        val info = EmbeddedTagReader.readFromBytes(id3)
        assertNotNull(info)
        info!!

        assertEquals("赤伶", info.title)
        assertEquals("HITA", info.artist)
        assertEquals("2018", info.year)
        assertEquals(2, info.trackNumber)
        assertEquals("清彦", info.lyricist)
        assertEquals("-5.10 dB", info.replayGainAlbumGain)
        assertEquals("[00:12.34]第一句歌词\n[00:16.78]第二句歌词", info.lyrics)
        assertEquals(listOf("独立发行"), info.customTags["PUBLISHER"])
    }

    @Test
    fun parsesId3v24SyltSynchronisedLyrics() {
        val syltBody = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("chi".toByteArray(StandardCharsets.ISO_8859_1))
            write(2) // milliseconds
            write(1) // lyrics
            write(0) // empty description terminator
            write("戏一折水袖起落".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(be32(15_250))
            write("唱悲欢唱离合".toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(be32(21_000))
        }.toByteArray()
        val id3 = buildId3v23Bytes(
            listOf(
                buildId3v23TextFrame("TIT2", 3, "赤伶"),
                buildId3v23RawFrame("SYLT", syltBody)
            )
        )

        val info = EmbeddedTagReader.readFromBytes(id3)
        assertNotNull(info)
        assertTrue(info!!.lyrics.orEmpty().contains("[00:15.25]戏一折水袖起落"))
        assertTrue(info.lyrics.orEmpty().contains("[00:21.00]唱悲欢唱离合"))
    }

    @Test
    fun parsesMp4WithMoovAfterMdatIncludingLyricsAndFreeformAtoms() {
        val ilstBody = ByteArrayOutputStream().apply {
            write(mp4TextItem("\u00A9nam", "Anytime Anywhere"))
            write(mp4TextItem("\u00A9ART", "milet"))
            write(mp4TextItem("\u00A9alb", "Anytime Anywhere"))
            write(mp4TextItem("aART", "milet"))
            write(mp4TextItem("\u00A9day", "2023-09-29T00:00:00Z"))
            write(mp4TextItem("\u00A9lyr", "[00:03.00]And I see you"))
            write(mp4BinaryItem("trkn", byteArrayOf(0, 0, 0, 1, 0, 4, 0, 0)))
            write(mp4BinaryItem("disk", byteArrayOf(0, 0, 0, 2, 0, 2)))
            write(mp4FreeformItem("com.apple.iTunes", "REPLAYGAIN_TRACK_GAIN", "-7.25 dB"))
            write(mp4FreeformItem("com.apple.iTunes", "LABEL", "SME Records"))
        }.toByteArray()
        val ilst = mp4Box("ilst", ilstBody)
        val meta = mp4Box("meta", ByteArray(4) + ilst)
        val udta = mp4Box("udta", meta)
        val moov = mp4Box("moov", udta)
        val ftyp = mp4Box("ftyp", "M4A ".toByteArray(StandardCharsets.ISO_8859_1) + ByteArray(8))
        val mdat = mp4Box("mdat", ByteArray(256))
        val mp4Bytes = ftyp + mdat + moov

        val file = tempFolder.newFile("anytime.m4a").apply { writeBytes(mp4Bytes) }
        val fromFile = EmbeddedTagReader.readFromFile(file)
        val fromStream = EmbeddedTagReader.readFromBytes(mp4Bytes)

        listOf(fromFile, fromStream).forEach { info ->
            assertNotNull(info)
            info!!
            assertEquals("Anytime Anywhere", info.title)
            assertEquals("milet", info.artist)
            assertEquals("milet", info.albumArtist)
            assertEquals("2023-09-29", info.year)
            assertEquals(1, info.trackNumber)
            assertEquals(2, info.discNumber)
            assertEquals("[00:03.00]And I see you", info.lyrics)
            assertEquals("-7.25 dB", info.replayGainTrackGain)
            assertEquals(listOf("SME Records"), info.customTags["LABEL"])
        }
    }

    @Test
    fun parsesOggOpusTagsWithEmbeddedLyrics() {
        val idPacket = "OpusHead".toByteArray(StandardCharsets.ISO_8859_1) + ByteArray(11)
        val tagsPacket = "OpusTags".toByteArray(StandardCharsets.ISO_8859_1) + buildVorbisCommentPayload(
            listOf(
                "TITLE=Lumière",
                "ARTIST=Lorien Testard",
                "ALBUM=Clair Obscur: Expedition 33",
                "DATE=2025",
                "LYRICS=[00:08.00]Dim dim dam dada"
            )
        )
        val ogg = buildOggPage(0, idPacket) + buildOggPage(1, tagsPacket)

        val info = EmbeddedTagReader.readFromBytes(ogg)
        assertNotNull(info)
        info!!
        assertEquals("Lumière", info.title)
        assertEquals("Lorien Testard", info.artist)
        assertEquals("Clair Obscur: Expedition 33", info.album)
        assertEquals("2025", info.year)
        assertEquals("[00:08.00]Dim dim dam dada", info.lyrics)
    }

    @Test
    fun parsesWavWithId3ChunkLyricsAndMetadata() {
        val id3 = buildId3v23Bytes(
            listOf(
                buildId3v23TextFrame("TIT2", 3, "剑匣破"),
                buildId3v23TextFrame("TPE1", 3, "张申骋"),
                buildId3v23TextFrame("TALB", 3, "致予新世界"),
                buildId3v23TextFrame("TYER", 3, "2024"),
                buildId3v23UsltFrame(3, "", "[00:05.00]剑光出鞘")
            )
        )
        val body = ByteArrayOutputStream().apply {
            write("WAVE".toByteArray(StandardCharsets.ISO_8859_1))
            write("fmt ".toByteArray(StandardCharsets.ISO_8859_1))
            write(le32(16))
            write(ByteArray(16))
            write("id3 ".toByteArray(StandardCharsets.ISO_8859_1))
            write(le32(id3.size))
            write(id3)
            if (id3.size % 2 != 0) write(0)
        }.toByteArray()
        val wav = "RIFF".toByteArray(StandardCharsets.ISO_8859_1) + le32(body.size) + body

        val file = tempFolder.newFile("track.wav").apply { writeBytes(wav) }
        val info = EmbeddedTagReader.readFromFile(file)
        assertNotNull(info)
        info!!
        assertEquals("剑匣破", info.title)
        assertEquals("张申骋", info.artist)
        assertEquals("2024", info.year)
        assertEquals("[00:05.00]剑光出鞘", info.lyrics)
    }

    @Test
    fun decodeLyricBytesHandlesUtf8BomUtf16AndGb18030() {
        val sample = "[00:01.00]红昭愿 - 流芒菌"
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + sample.toByteArray(Charsets.UTF_8)
        val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + sample.toByteArray(Charsets.UTF_16LE)
        val gb18030 = sample.toByteArray(Charset.forName("GB18030"))

        assertEquals(sample, decodeLyricBytes(sample.toByteArray(Charsets.UTF_8)))
        assertEquals(sample, decodeLyricBytes(utf8Bom))
        assertEquals(sample, decodeLyricBytes(utf16LeBom))
        assertEquals(sample, decodeLyricBytes(gb18030))
    }

    // -------------------------------------------------------------------------
    // Test binary builders
    // -------------------------------------------------------------------------

    private fun buildFlacBytes(comments: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(StandardCharsets.ISO_8859_1))
        val payload = buildVorbisCommentPayload(comments)
        val blockTypeLast = 0x80 or 4 // last block + VORBIS_COMMENT
        out.write(blockTypeLast)
        out.write((payload.size ushr 16) and 0xFF)
        out.write((payload.size ushr 8) and 0xFF)
        out.write(payload.size and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }

    private fun buildVorbisCommentPayload(comments: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        val vendor = "HalcyonTest".toByteArray(StandardCharsets.UTF_8)
        out.write(le32(vendor.size))
        out.write(vendor)
        out.write(le32(comments.size))
        comments.forEach { entry ->
            val bytes = entry.toByteArray(StandardCharsets.UTF_8)
            out.write(le32(bytes.size))
            out.write(bytes)
        }
        return out.toByteArray()
    }

    private fun buildId3v23Bytes(frames: List<ByteArray>): ByteArray {
        val body = ByteArrayOutputStream().apply { frames.forEach { write(it) } }.toByteArray()
        val out = ByteArrayOutputStream()
        out.write("ID3".toByteArray(StandardCharsets.ISO_8859_1))
        out.write(3) // v2.3
        out.write(0)
        out.write(0) // flags
        out.write(synchsafe32(body.size))
        out.write(body)
        return out.toByteArray()
    }

    private fun buildId3v23RawFrame(id: String, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(be32(payload.size))
        out.write(0)
        out.write(0)
        out.write(payload)
        return out.toByteArray()
    }

    private fun buildId3v23TextFrame(id: String, encoding: Int, text: String): ByteArray {
        val payload = ByteArrayOutputStream().apply {
            write(encoding)
            write(text.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        return buildId3v23RawFrame(id, payload)
    }

    private fun buildId3v23TxxxFrame(description: String, value: String): ByteArray {
        val payload = ByteArrayOutputStream().apply {
            write(3)
            write(description.toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(value.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        return buildId3v23RawFrame("TXXX", payload)
    }

    private fun buildId3v23UsltFrame(encoding: Int, description: String, lyrics: String): ByteArray {
        val payload = ByteArrayOutputStream().apply {
            write(encoding)
            write("chi".toByteArray(StandardCharsets.ISO_8859_1))
            if (encoding == 1) {
                write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
                write(description.toByteArray(Charsets.UTF_16LE))
                write(byteArrayOf(0, 0))
                write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
                write(lyrics.toByteArray(Charsets.UTF_16LE))
            } else {
                write(description.toByteArray(StandardCharsets.UTF_8))
                write(0)
                write(lyrics.toByteArray(StandardCharsets.UTF_8))
            }
        }.toByteArray()
        return buildId3v23RawFrame("USLT", payload)
    }

    private fun mp4Box(type: String, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(be32(8 + body.size))
        out.write(type.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(body)
        return out.toByteArray()
    }

    private fun mp4TextItem(atomType: String, value: String): ByteArray {
        val dataBody = be32(1) + ByteArray(4) + value.toByteArray(StandardCharsets.UTF_8)
        return mp4Box(atomType, mp4Box("data", dataBody))
    }

    private fun mp4BinaryItem(atomType: String, payload: ByteArray): ByteArray {
        val dataBody = be32(0) + ByteArray(4) + payload
        return mp4Box(atomType, mp4Box("data", dataBody))
    }

    private fun mp4FreeformItem(mean: String, name: String, value: String): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write(mp4Box("mean", ByteArray(4) + mean.toByteArray(StandardCharsets.UTF_8)))
            write(mp4Box("name", ByteArray(4) + name.toByteArray(StandardCharsets.UTF_8)))
            write(mp4Box("data", be32(1) + ByteArray(4) + value.toByteArray(StandardCharsets.UTF_8)))
        }.toByteArray()
        return mp4Box("----", body)
    }

    private fun buildOggPage(pageSeq: Int, packet: ByteArray): ByteArray {
        val segments = mutableListOf<Int>()
        var remaining = packet.size
        while (remaining >= 255) {
            segments += 255
            remaining -= 255
        }
        segments += remaining
        val out = ByteArrayOutputStream()
        out.write("OggS".toByteArray(StandardCharsets.ISO_8859_1))
        out.write(0) // version
        out.write(if (pageSeq == 0) 2 else 0) // BOS on first page
        out.write(ByteArray(8)) // granule
        out.write(le32(1)) // serial
        out.write(le32(pageSeq))
        out.write(ByteArray(4)) // checksum
        out.write(segments.size)
        segments.forEach { out.write(it) }
        out.write(packet)
        return out.toByteArray()
    }

    private fun le32(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 24) and 0xFF).toByte()
    )

    private fun be32(value: Int): ByteArray = byteArrayOf(
        ((value ushr 24) and 0xFF).toByte(),
        ((value ushr 16) and 0xFF).toByte(),
        ((value ushr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte()
    )

    private fun synchsafe32(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )
}
