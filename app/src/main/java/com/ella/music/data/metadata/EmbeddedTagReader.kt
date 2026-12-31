package com.ella.music.data.metadata

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.isContentAudioSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Pure Kotlin reader for embedded audio tags (lyrics, standard metadata, extended credits,
 * publisher/label, and ReplayGain) supporting both regular files and Android SAF / MediaStore
 * `content://` URIs.
 *
 * Covers FLAC (Vorbis Comment + optional prepended ID3v2), OGG Vorbis / Opus, MP3 / AIFF (ID3v2.2 /
 * v2.3 / v2.4 including USLT, SYLT, TXXX, COMM, TIPL), MP4 / M4A / ALAC (`ilst` + freeform `----`),
 * and WAV (`id3 ` chunk + `LIST/INFO`).
 */
object EmbeddedTagReader {
    private const val TAG = "EmbeddedTagReader"
    private const val MAX_TAG_BLOCK_BYTES = 16 * 1024 * 1024
    private const val MAX_OGG_SCAN_BYTES = 4 * 1024 * 1024
    private const val MAX_OGG_PAGES = 64
    private const val MAX_MP4_ILST_BYTES = 8 * 1024 * 1024
    private val SYNCED_LYRIC_HINT = Regex("""(?:\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]|<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>|\[\d+,\d+])""")
    private val ISO_TIMESTAMP_DATE = Regex("""^(\d{4}(?:[-./]\d{1,2}(?:[-./]\d{1,2})?)?)[T\s].*$""")
    private val ID3V1_NUMERIC_GENRE_PREFIX = Regex("""^\(\d+\)\s*(.+)$""")

    fun readTags(path: String, context: Context? = null): AudioTagInfo? {
        if (path.isBlank()) return null
        return runCatching {
            if (path.isContentAudioSource()) {
                val resolver = context?.contentResolver ?: return null
                resolver.openFileDescriptor(Uri.parse(path), "r")?.use { pfd ->
                    readFromPfd(pfd)
                } ?: resolver.openInputStream(Uri.parse(path))?.use { stream ->
                    readFromStream(stream)
                }
            } else {
                val file = File(path)
                if (!file.exists() || !file.isFile || file.length() < 12L) return null
                readFromFile(file)
            }
        }.onFailure { error ->
            if (error is OutOfMemoryError) throw error
            Log.d(TAG, "readTags failed for $path", error)
        }.getOrNull()
    }

    fun readFromFile(file: File): AudioTagInfo? {
        if (!file.exists() || !file.isFile || file.length() < 12L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                readFromChannel(raf.channel, raf.length())
            }
        }.getOrNull() ?: runCatching {
            FileInputStream(file).use { stream ->
                readFromStream(stream)
            }
        }.getOrNull()
    }

    fun readFromPfd(pfd: ParcelFileDescriptor): AudioTagInfo? {
        return runCatching {
            FileInputStream(pfd.fileDescriptor).use { fis ->
                val channel = fis.channel
                val size = runCatching { channel.size() }.getOrDefault(-1L)
                if (size >= 12L && isChannelSeekable(channel)) {
                    readFromChannel(channel, size)
                } else {
                    readFromStream(fis)
                }
            }
        }.getOrNull()
    }

    fun readFromBytes(bytes: ByteArray): AudioTagInfo? {
        if (bytes.size < 12) return null
        return readFromStream(ByteArrayInputStream(bytes))
    }

    private fun isChannelSeekable(channel: FileChannel): Boolean =
        runCatching {
            val pos = channel.position()
            channel.position(pos)
            true
        }.getOrDefault(false)

    private fun readFromChannel(channel: FileChannel, totalSize: Long): AudioTagInfo? {
        if (totalSize < 12L) return null
        val header = ByteArray(12)
        if (channel.readAt(0L, header) < 12) return null

        // ID3v2 at start of file (MP3, AIFF, or prepended before fLaC)
        if (header.startsWithAscii("ID3")) {
            val id3Size = 10L + header.synchsafeIntAt(6).toLong()
            val id3Info = readId3v2FromChannel(channel, 0L, totalSize)
            if (id3Size in 10L..(totalSize - 4L)) {
                val nextMagic = ByteArray(4)
                if (channel.readAt(id3Size, nextMagic) == 4 && nextMagic.startsWithAscii("fLaC")) {
                    val flacInfo = readFlacFromChannel(channel, id3Size, totalSize)
                    return mergeTagInfos(primary = flacInfo, fallback = id3Info)
                }
            }
            return id3Info
        }

        // FLAC
        if (header.startsWithAscii("fLaC")) {
            return readFlacFromChannel(channel, 0L, totalSize)
        }

        // OGG (Vorbis / Opus)
        if (header.startsWithAscii("OggS")) {
            channel.position(0L)
            return readOggFromStream(ChannelInputStream(channel))
        }

        // MP4 / M4A / ALAC
        val fourCc = String(header, 4, 4, StandardCharsets.ISO_8859_1)
        if (fourCc == "ftyp" || fourCc == "moov" || fourCc == "free" || fourCc == "mdat") {
            return readMp4FromChannel(channel, totalSize)
        }

        // WAV (RIFF / RF64)
        if ((header.startsWithAscii("RIFF") || header.startsWithAscii("RF64")) &&
            String(header, 8, 4, StandardCharsets.ISO_8859_1) == "WAVE"
        ) {
            return readWavFromChannel(channel, totalSize)
        }

        // AIFF / AIFC (FORM ... ID3 chunk)
        if (header.startsWithAscii("FORM") &&
            (String(header, 8, 4, StandardCharsets.ISO_8859_1) == "AIFF" ||
                String(header, 8, 4, StandardCharsets.ISO_8859_1) == "AIFC")
        ) {
            return readAiffFromChannel(channel, totalSize)
        }

        return null
    }

    private fun readFromStream(input: InputStream): AudioTagInfo? {
        val header = ByteArray(12)
        val read = input.readFullyOrLess(header)
        if (read < 12) return null

        if (header.startsWithAscii("ID3")) {
            val major = header[3].toInt() and 0xFF
            val flags = header[5].toInt() and 0xFF
            val tagSize = header.synchsafeIntAt(6)
            if (tagSize <= 0 || tagSize > MAX_TAG_BLOCK_BYTES) return null
            val payload = ByteArray(tagSize)
            val already = (read - 10).coerceAtMost(tagSize)
            if (already > 0) System.arraycopy(header, 10, payload, 0, already)
            val more = if (already < tagSize) input.readFullyOrLess(payload, already, tagSize - already) else 0
            val id3Info = parseId3v2Payload(payload, already + more, major, flags)
            // Check for prepended ID3v2 before FLAC stream
            val nextMagic = ByteArray(4)
            if (input.readFullyOrLess(nextMagic) == 4 && nextMagic.startsWithAscii("fLaC")) {
                val flacInfo = readFlacFromStream(input)
                return mergeTagInfos(primary = flacInfo, fallback = id3Info)
            }
            return id3Info
        }

        if (header.startsWithAscii("fLaC")) {
            val combined = SequenceInputStream(ByteArrayInputStream(header, 4, read - 4), input)
            return readFlacFromStream(combined)
        }

        if (header.startsWithAscii("OggS")) {
            val combined = SequenceInputStream(ByteArrayInputStream(header, 0, read), input)
            return readOggFromStream(combined)
        }

        val fourCc = String(header, 4, 4, StandardCharsets.ISO_8859_1)
        if (fourCc == "ftyp" || fourCc == "moov" || fourCc == "free" || fourCc == "mdat") {
            val combined = SequenceInputStream(ByteArrayInputStream(header, 0, read), input)
            return readMp4FromStream(combined)
        }

        if ((header.startsWithAscii("RIFF") || header.startsWithAscii("RF64")) &&
            String(header, 8, 4, StandardCharsets.ISO_8859_1) == "WAVE"
        ) {
            return readWavFromStream(input)
        }

        return null
    }

    // -------------------------------------------------------------------------
    // FLAC
    // -------------------------------------------------------------------------

    private fun readFlacFromChannel(channel: FileChannel, startOffset: Long, totalSize: Long): AudioTagInfo? {
        var cursor = startOffset + 4L
        var durationMs = 0L
        var vorbisComments: Map<String, List<String>>? = null
        val blockHeader = ByteArray(4)
        var isLast = false
        while (!isLast && cursor + 4L <= totalSize) {
            if (channel.readAt(cursor, blockHeader) < 4) break
            cursor += 4L
            val first = blockHeader[0].toInt() and 0xFF
            isLast = (first and 0x80) != 0
            val blockType = first and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (length < 0 || cursor + length > totalSize) break

            when (blockType) {
                0 -> if (length >= 18) {
                    val infoBytes = ByteArray(18)
                    if (channel.readAt(cursor, infoBytes) == 18) {
                        durationMs = parseFlacStreamInfoDurationMs(infoBytes)
                    }
                }
                4 -> if (length in 8..MAX_TAG_BLOCK_BYTES) {
                    val blockData = ByteArray(length)
                    if (channel.readAt(cursor, blockData) == length) {
                        vorbisComments = parseVorbisCommentBlock(blockData, 0, length)
                    }
                }
            }
            cursor += length.toLong()
            if (vorbisComments != null && durationMs > 0L) break
        }
        return vorbisComments?.let { buildAudioTagInfoFromVorbis(it, durationMs) }
    }

    private fun readFlacFromStream(input: InputStream): AudioTagInfo? {
        var durationMs = 0L
        var vorbisComments: Map<String, List<String>>? = null
        val blockHeader = ByteArray(4)
        var isLast = false
        while (!isLast) {
            if (input.readFullyOrLess(blockHeader) < 4) break
            val first = blockHeader[0].toInt() and 0xFF
            isLast = (first and 0x80) != 0
            val blockType = first and 0x7F
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)
            if (length <= 0) continue

            when (blockType) {
                0 -> if (length >= 18 && length <= MAX_TAG_BLOCK_BYTES) {
                    val blockData = ByteArray(length)
                    if (input.readFullyOrLess(blockData) == length) {
                        durationMs = parseFlacStreamInfoDurationMs(blockData)
                    }
                } else {
                    input.skipBytesFully(length.toLong())
                }
                4 -> if (length in 8..MAX_TAG_BLOCK_BYTES) {
                    val blockData = ByteArray(length)
                    val read = input.readFullyOrLess(blockData)
                    if (read >= 8) {
                        vorbisComments = parseVorbisCommentBlock(blockData, 0, read)
                    }
                } else {
                    input.skipBytesFully(length.toLong())
                }
                else -> input.skipBytesFully(length.toLong())
            }
            if (vorbisComments != null && durationMs > 0L) break
        }
        return vorbisComments?.let { buildAudioTagInfoFromVorbis(it, durationMs) }
    }

    private fun parseFlacStreamInfoDurationMs(bytes: ByteArray): Long {
        if (bytes.size < 18) return 0L
        val b10 = bytes[10].toInt() and 0xFF
        val b11 = bytes[11].toInt() and 0xFF
        val b12 = bytes[12].toInt() and 0xFF
        val b13 = bytes[13].toInt() and 0xFF
        val sampleRate = (b10 shl 12) or (b11 shl 4) or (b12 ushr 4)
        val totalSamples = ((b13.toLong() and 0x0FL) shl 32) or
            ((bytes[14].toLong() and 0xFFL) shl 24) or
            ((bytes[15].toLong() and 0xFFL) shl 16) or
            ((bytes[16].toLong() and 0xFFL) shl 8) or
            (bytes[17].toLong() and 0xFFL)
        if (sampleRate <= 0 || totalSamples <= 0L) return 0L
        return (totalSamples * 1000L) / sampleRate.toLong()
    }

    // -------------------------------------------------------------------------
    // OGG Vorbis / Opus
    // -------------------------------------------------------------------------

    private fun readOggFromStream(input: InputStream): AudioTagInfo? {
        val packetBuffer = ByteArrayOutputStream()
        var totalScanned = 0
        var pagesRead = 0
        var packetsCompleted = 0
        val pageHeader = ByteArray(27)

        while (pagesRead < MAX_OGG_PAGES && totalScanned < MAX_OGG_SCAN_BYTES) {
            if (input.readFullyOrLess(pageHeader) < 27) break
            totalScanned += 27
            pagesRead++
            if (!pageHeader.startsWithAscii("OggS")) break
            val segmentCount = pageHeader[26].toInt() and 0xFF
            val segmentTable = ByteArray(segmentCount)
            if (input.readFullyOrLess(segmentTable) < segmentCount) break
            totalScanned += segmentCount

            for (i in 0 until segmentCount) {
                val segLen = segmentTable[i].toInt() and 0xFF
                if (segLen > 0) {
                    val seg = ByteArray(segLen)
                    val got = input.readFullyOrLess(seg)
                    totalScanned += got
                    if (packetBuffer.size() + got <= MAX_OGG_SCAN_BYTES) {
                        packetBuffer.write(seg, 0, got)
                    }
                    if (got < segLen) return null
                }
                if (segLen < 255) {
                    val packet = packetBuffer.toByteArray()
                    packetBuffer.reset()
                    packetsCompleted++
                    if (packet.size >= 15 &&
                        packet[0] == 3.toByte() &&
                        String(packet, 1, 6, StandardCharsets.ISO_8859_1) == "vorbis"
                    ) {
                        val comments = parseVorbisCommentBlock(packet, 7, packet.size)
                        return buildAudioTagInfoFromVorbis(comments, 0L)
                    }
                    if (packet.size >= 16 &&
                        String(packet, 0, 8, StandardCharsets.ISO_8859_1) == "OpusTags"
                    ) {
                        val comments = parseVorbisCommentBlock(packet, 8, packet.size)
                        return buildAudioTagInfoFromVorbis(comments, 0L)
                    }
                    if (packetsCompleted >= 3) return null
                }
            }
        }
        return null
    }

    internal fun parseVorbisCommentBlock(bytes: ByteArray, start: Int, end: Int): Map<String, List<String>> {
        val result = LinkedHashMap<String, MutableList<String>>()
        var offset = start
        if (offset + 4 > end) return emptyMap()
        val vendorLen = bytes.leInt32At(offset)
        offset += 4
        if (vendorLen < 0 || offset + vendorLen > end) return emptyMap()
        offset += vendorLen
        if (offset + 4 > end) return emptyMap()
        val commentCount = bytes.leInt32At(offset)
        offset += 4
        if (commentCount <= 0 || commentCount > 10_000) return emptyMap()

        for (i in 0 until commentCount) {
            if (offset + 4 > end) break
            val commentLen = bytes.leInt32At(offset)
            offset += 4
            if (commentLen < 0 || offset + commentLen > end) break
            if (commentLen > 0) {
                val entry = String(bytes, offset, commentLen, StandardCharsets.UTF_8)
                val eq = entry.indexOf('=')
                if (eq > 0) {
                    val key = entry.substring(0, eq).trim().uppercase(Locale.ROOT)
                    val value = entry.substring(eq + 1).trim('\uFEFF', '\u0000').trim()
                    if (key.isNotEmpty() && value.isNotEmpty() && key != "METADATA_BLOCK_PICTURE") {
                        result.getOrPut(key) { mutableListOf() }.add(value)
                    }
                }
            }
            offset += commentLen
        }
        return result
    }

    private fun buildAudioTagInfoFromVorbis(
        tags: Map<String, List<String>>,
        durationMs: Long
    ): AudioTagInfo? {
        if (tags.isEmpty() && durationMs <= 0L) return null
        val builder = TagAccumulator(durationMs = durationMs)
        tags.forEach { (key, values) ->
            builder.addTagValues(key, values)
        }
        return builder.build()
    }

    // -------------------------------------------------------------------------
    // ID3v2 (MP3 / AIFF / WAV `id3 ` / prepended FLAC)
    // -------------------------------------------------------------------------

    private fun readId3v2FromChannel(channel: FileChannel, offset: Long, totalSize: Long): AudioTagInfo? {
        if (offset + 10L > totalSize) return null
        val header = ByteArray(10)
        if (channel.readAt(offset, header) < 10 || !header.startsWithAscii("ID3")) return null
        val major = header[3].toInt() and 0xFF
        val flags = header[5].toInt() and 0xFF
        val tagSize = header.synchsafeIntAt(6)
        if (tagSize <= 0 || tagSize > MAX_TAG_BLOCK_BYTES) return null
        val available = minOf(tagSize.toLong(), totalSize - offset - 10L).toInt()
        if (available < 6) return null
        val payload = ByteArray(available)
        val read = channel.readAt(offset + 10L, payload)
        if (read < 6) return null
        return parseId3v2Payload(payload, read, major, flags)
    }

    internal fun parseId3v2Payload(
        rawBytes: ByteArray,
        rawLength: Int,
        major: Int,
        flags: Int
    ): AudioTagInfo? {
        if (major !in 2..4 || rawLength < 6) return null
        val bytes = if (major < 4 && (flags and 0x80) != 0) {
            unsynchronizeDecode(rawBytes, 0, rawLength)
        } else {
            rawBytes
        }
        val end = if (bytes === rawBytes) rawLength else bytes.size
        var offset = 0

        // Skip extended header
        if ((flags and 0x40) != 0 && offset + 4 <= end) {
            val extSize = if (major >= 4) bytes.synchsafeIntAt(offset) else bytes.beInt32At(offset)
            val skip = if (major >= 4) extSize else extSize + 4
            if (skip > 0 && offset + skip <= end) offset += skip
        }

        val acc = TagAccumulator()
        val headerSize = if (major == 2) 6 else 10
        while (offset + headerSize <= end) {
            val frameId: String
            val frameSize: Int
            val frameFlags: Int
            if (major == 2) {
                frameId = String(bytes, offset, 3, StandardCharsets.ISO_8859_1)
                frameSize = ((bytes[offset + 3].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 4].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 5].toInt() and 0xFF)
                frameFlags = 0
            } else {
                frameId = String(bytes, offset, 4, StandardCharsets.ISO_8859_1)
                frameSize = if (major >= 4) {
                    val sync = bytes.synchsafeIntAt(offset + 4)
                    val be = bytes.beInt32At(offset + 4)
                    when {
                        sync in 1..(end - offset - 10) -> sync
                        be in 1..(end - offset - 10) -> be
                        else -> sync
                    }
                } else {
                    bytes.beInt32At(offset + 4)
                }
                frameFlags = ((bytes[offset + 8].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 9].toInt() and 0xFF)
            }

            if (frameId.isBlank() || frameId[0] == '\u0000' || !frameId.all { it in 'A'..'Z' || it in '0'..'9' }) {
                break
            }
            val dataStart = offset + headerSize
            val dataEnd = (dataStart + frameSize).coerceAtMost(end)
            if (frameSize <= 0 || dataEnd <= dataStart) break
            offset = dataEnd

            // Skip huge artwork / binary frames without copying
            if (frameId == "APIC" || frameId == "PIC" || frameId == "GEOB" || frameId == "PRIV" || frameId == "MCDI") {
                continue
            }

            // Handle compression/encryption/unsync flags
            val isCompressed = if (major == 3) (frameFlags and 0x0080) != 0 else if (major == 4) (frameFlags and 0x0008) != 0 else false
            val isEncrypted = if (major == 3) (frameFlags and 0x0040) != 0 else if (major == 4) (frameFlags and 0x0004) != 0 else false
            if (isCompressed || isEncrypted) continue

            var frameBytes = bytes
            var fStart = dataStart
            var fEnd = dataEnd
            if (major == 4) {
                if ((frameFlags and 0x0002) != 0) {
                    frameBytes = unsynchronizeDecode(bytes, fStart, fEnd)
                    fStart = 0
                    fEnd = frameBytes.size
                }
                if ((frameFlags and 0x0001) != 0) {
                    fStart += 4
                }
            }
            if (fStart >= fEnd) continue

            parseId3Frame(frameId, frameBytes, fStart, fEnd, acc)
        }
        return acc.build()
    }

    private fun parseId3Frame(
        frameId: String,
        bytes: ByteArray,
        start: Int,
        end: Int,
        acc: TagAccumulator
    ) {
        when (frameId) {
            "TIT2", "TT2" -> acc.addTagValues("TITLE", decodeId3TextList(bytes, start, end))
            "TPE1", "TP1" -> acc.addTagValues("ARTIST", decodeId3TextList(bytes, start, end))
            "TALB", "TAL" -> acc.addTagValues("ALBUM", decodeId3TextList(bytes, start, end))
            "TPE2", "TP2" -> acc.addTagValues("ALBUMARTIST", decodeId3TextList(bytes, start, end))
            "TCOM", "TCM" -> acc.addTagValues("COMPOSER", decodeId3TextList(bytes, start, end))
            "TEXT", "TXT" -> acc.addTagValues("LYRICIST", decodeId3TextList(bytes, start, end))
            "TPE4", "TP4" -> acc.addTagValues("ARRANGER", decodeId3TextList(bytes, start, end))
            "TPUB", "TPB" -> acc.addTagValues("PUBLISHER", decodeId3TextList(bytes, start, end))
            "TCON", "TCO" -> {
                val genres = decodeId3TextList(bytes, start, end).map(::cleanId3Genre)
                acc.addTagValues("GENRE", genres)
            }
            "TDRC", "TYER", "TYE" -> acc.addTagValues("DATE", decodeId3TextList(bytes, start, end))
            "TRCK", "TRK" -> acc.addTagValues("TRACKNUMBER", decodeId3TextList(bytes, start, end))
            "TPOS", "TPA" -> acc.addTagValues("DISCNUMBER", decodeId3TextList(bytes, start, end))
            "TLAN", "TLA" -> acc.addTagValues("LANGUAGE", decodeId3TextList(bytes, start, end))
            "TCOP", "TCR" -> acc.addTagValues("COPYRIGHT", decodeId3TextList(bytes, start, end))
            "TIPL", "IPLS" -> {
                val pairs = decodeId3TextList(bytes, start, end)
                var i = 0
                while (i + 1 < pairs.size) {
                    val role = pairs[i].trim().lowercase(Locale.ROOT)
                    val person = pairs[i + 1].trim()
                    if (person.isNotEmpty()) {
                        when {
                            "producer" in role -> acc.addTagValues("PRODUCER", listOf(person))
                            "arrang" in role -> acc.addTagValues("ARRANGER", listOf(person))
                            "lyric" in role || "writer" in role -> acc.addTagValues("LYRICIST", listOf(person))
                        }
                    }
                    i += 2
                }
            }
            "TXXX", "TXX" -> {
                val encoding = bytes[start].toInt() and 0xFF
                val split = splitId3TwoStrings(bytes, start + 1, end, encoding) ?: return
                val desc = split.first.trim()
                val value = split.second.trim()
                if (desc.isNotEmpty() && value.isNotEmpty()) {
                    acc.addTagValues(desc.uppercase(Locale.ROOT), listOf(value))
                }
            }
            "COMM", "COM" -> {
                if (end - start < 5) return
                val encoding = bytes[start].toInt() and 0xFF
                val split = splitId3TwoStrings(bytes, start + 4, end, encoding) ?: return
                val text = split.second.trim()
                if (text.isNotEmpty()) {
                    acc.addTagValues("COMMENT", listOf(text))
                }
            }
            "USLT", "ULT" -> {
                if (end - start < 5) return
                val encoding = bytes[start].toInt() and 0xFF
                val split = splitId3TwoStrings(bytes, start + 4, end, encoding) ?: return
                val desc = split.first.trim()
                val lyricText = split.second.trim()
                if (lyricText.isNotEmpty()) {
                    val key = if (desc.isNotEmpty()) "USLT:$desc" else "USLT"
                    acc.addTagValues(key.uppercase(Locale.ROOT), listOf(lyricText))
                    acc.considerLyric(lyricText)
                }
            }
            "SYLT" -> {
                parseSyltFrame(bytes, start, end)?.let { lrc ->
                    acc.addTagValues("SYLT", listOf(lrc))
                    acc.considerLyric(lrc)
                }
            }
        }
    }

    private fun parseSyltFrame(bytes: ByteArray, start: Int, end: Int): String? {
        if (end - start < 7) return null
        val encoding = bytes[start].toInt() and 0xFF
        val timeFormat = bytes[start + 4].toInt() and 0xFF
        if (timeFormat != 2) return null // 2 = milliseconds; 1 = MPEG frames (cannot convert reliably)
        val descEnd = findId3Terminator(bytes, start + 6, end, encoding)
        var cursor = descEnd.second
        val sb = StringBuilder()
        while (cursor < end) {
            val (textEnd, nextAfterNull) = findId3Terminator(bytes, cursor, end, encoding)
            if (nextAfterNull + 4 > end) break
            val text = decodeId3String(bytes, cursor, textEnd, encoding).replace('\r', ' ').replace('\n', ' ').trim()
            val timeMs = bytes.beInt32At(nextAfterNull).toLong() and 0xFFFFFFFFL
            cursor = nextAfterNull + 4
            if (text.isNotEmpty()) {
                val minutes = timeMs / 60_000L
                val seconds = (timeMs % 60_000L) / 1000L
                val hundredths = (timeMs % 1000L) / 10L
                sb.append(String.format(Locale.US, "[%02d:%02d.%02d]%s\n", minutes, seconds, hundredths, text))
            }
        }
        return sb.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun decodeId3TextList(bytes: ByteArray, start: Int, end: Int): List<String> {
        if (start + 1 >= end) return emptyList()
        val encoding = bytes[start].toInt() and 0xFF
        val parts = mutableListOf<String>()
        var cursor = start + 1
        while (cursor < end) {
            val (textEnd, next) = findId3Terminator(bytes, cursor, end, encoding)
            val text = decodeId3String(bytes, cursor, textEnd, encoding).trim()
            if (text.isNotEmpty()) parts.add(text)
            if (next <= cursor) break
            cursor = next
        }
        return parts
    }

    private fun splitId3TwoStrings(
        bytes: ByteArray,
        start: Int,
        end: Int,
        encoding: Int
    ): Pair<String, String>? {
        if (start >= end) return null
        val (firstEnd, secondStart) = findId3Terminator(bytes, start, end, encoding)
        val first = decodeId3String(bytes, start, firstEnd, encoding)
        val second = if (secondStart < end) {
            decodeId3String(bytes, secondStart, end, encoding).trimEnd('\u0000')
        } else {
            ""
        }
        return first to second
    }

    private fun findId3Terminator(bytes: ByteArray, start: Int, end: Int, encoding: Int): Pair<Int, Int> {
        val isUtf16 = encoding == 1 || encoding == 2
        if (isUtf16) {
            var i = start
            while (i + 1 < end) {
                if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) {
                    return i to (i + 2)
                }
                i += 2
            }
            return end to end
        } else {
            var i = start
            while (i < end) {
                if (bytes[i] == 0.toByte()) return i to (i + 1)
                i++
            }
            return end to end
        }
    }

    private fun decodeId3String(bytes: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (start >= end) return ""
        return when (encoding) {
            0 -> String(bytes, start, end - start, StandardCharsets.ISO_8859_1)
            1 -> {
                if (end - start >= 2) {
                    val b0 = bytes[start].toInt() and 0xFF
                    val b1 = bytes[start + 1].toInt() and 0xFF
                    when {
                        b0 == 0xFF && b1 == 0xFE -> String(bytes, start + 2, end - start - 2, StandardCharsets.UTF_16LE)
                        b0 == 0xFE && b1 == 0xFF -> String(bytes, start + 2, end - start - 2, StandardCharsets.UTF_16BE)
                        else -> String(bytes, start, end - start, StandardCharsets.UTF_16)
                    }
                } else {
                    ""
                }
            }
            2 -> String(bytes, start, end - start, StandardCharsets.UTF_16BE)
            3 -> String(bytes, start, end - start, StandardCharsets.UTF_8)
            else -> String(bytes, start, end - start, StandardCharsets.UTF_8)
        }.trim('\uFEFF', '\u0000')
    }

    private fun unsynchronizeDecode(bytes: ByteArray, start: Int, end: Int): ByteArray {
        val out = ByteArrayOutputStream(end - start)
        var i = start
        while (i < end) {
            val b = bytes[i]
            out.write(b.toInt() and 0xFF)
            if (b == 0xFF.toByte() && i + 1 < end && bytes[i + 1] == 0x00.toByte()) {
                i += 2
            } else {
                i++
            }
        }
        return out.toByteArray()
    }

    private fun cleanId3Genre(raw: String): String {
        val trimmed = raw.trim()
        ID3V1_NUMERIC_GENRE_PREFIX.matchEntire(trimmed)?.let { return it.groupValues[1].trim() }
        return trimmed
    }

    // -------------------------------------------------------------------------
    // MP4 / M4A / ALAC
    // -------------------------------------------------------------------------

    private fun readMp4FromChannel(channel: FileChannel, totalSize: Long): AudioTagInfo? {
        val acc = TagAccumulator()
        val found = scanMp4ContainerChannel(channel, 0L, totalSize, acc)
        return if (found) acc.build() else null
    }

    private fun scanMp4ContainerChannel(
        channel: FileChannel,
        boxStart: Long,
        boxEnd: Long,
        acc: TagAccumulator
    ): Boolean {
        var cursor = boxStart
        val header = ByteArray(16)
        var foundIlst = false
        while (cursor + 8L <= boxEnd) {
            val headerRead = channel.readAt(cursor, header, 0, minOf(16L, boxEnd - cursor).toInt())
            if (headerRead < 8) break
            val rawSize = header.beUInt32At(0)
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
            val (actualSize, contentOffset) = when (rawSize) {
                0L -> (boxEnd - cursor) to 8L
                1L -> {
                    if (headerRead < 16) break
                    header.beInt64At(8) to 16L
                }
                else -> rawSize to 8L
            }
            if (actualSize < contentOffset || cursor + actualSize > boxEnd) break
            val contentStart = cursor + contentOffset
            val contentEnd = cursor + actualSize

            when (type) {
                "moov", "udta" -> {
                    if (scanMp4ContainerChannel(channel, contentStart, contentEnd, acc)) {
                        foundIlst = true
                        return true
                    }
                }
                "meta" -> {
                    // FullBox has 4 bytes version/flags before child boxes; tolerate Apple variants without them.
                    val innerStart = if (contentStart + 4L <= contentEnd && !looksLikeMp4BoxAt(channel, contentStart, contentEnd)) {
                        contentStart + 4L
                    } else {
                        contentStart
                    }
                    if (scanMp4ContainerChannel(channel, innerStart, contentEnd, acc)) {
                        foundIlst = true
                        return true
                    }
                }
                "ilst" -> {
                    val ilstLen = (contentEnd - contentStart).toInt()
                    if (ilstLen in 8..MAX_MP4_ILST_BYTES) {
                        val ilstBytes = ByteArray(ilstLen)
                        if (channel.readAt(contentStart, ilstBytes) == ilstLen) {
                            parseMp4Ilst(ilstBytes, 0, ilstLen, acc)
                            return true
                        }
                    }
                }
            }
            cursor = contentEnd
        }
        return foundIlst
    }

    private fun looksLikeMp4BoxAt(channel: FileChannel, offset: Long, limit: Long): Boolean {
        if (offset + 8L > limit) return false
        val probe = ByteArray(8)
        if (channel.readAt(offset, probe) < 8) return false
        val size = probe.beUInt32At(0)
        if (size < 8L || offset + size > limit) return false
        val type = String(probe, 4, 4, StandardCharsets.ISO_8859_1)
        return type == "hdlr" || type == "ilst"
    }

    private fun readMp4FromStream(input: InputStream): AudioTagInfo? {
        val acc = TagAccumulator()
        val found = scanMp4ContainerStream(input, Long.MAX_VALUE, acc)
        return if (found) acc.build() else null
    }

    private fun scanMp4ContainerStream(
        input: InputStream,
        remainingLimit: Long,
        acc: TagAccumulator
    ): Boolean {
        var remaining = remainingLimit
        val header = ByteArray(8)
        while (remaining >= 8L) {
            val read = input.readFullyOrLess(header)
            if (read < 8) break
            val rawSize = header.beUInt32At(0)
            val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
            val (actualSize, headerLen) = when (rawSize) {
                0L -> remaining to 8L
                1L -> {
                    val ext = ByteArray(8)
                    if (input.readFullyOrLess(ext) < 8) break
                    ext.beInt64At(0) to 16L
                }
                else -> rawSize to 8L
            }
            if (actualSize < headerLen || actualSize > remaining) break
            val bodyLen = actualSize - headerLen
            remaining -= actualSize

            when (type) {
                "moov", "udta" -> {
                    if (scanMp4ContainerStream(input, bodyLen, acc)) return true
                }
                "meta" -> {
                    if (bodyLen <= 4L) {
                        input.skipBytesFully(bodyLen)
                    } else {
                        input.skipBytesFully(4L)
                        if (scanMp4ContainerStream(input, bodyLen - 4L, acc)) return true
                    }
                }
                "ilst" -> {
                    if (bodyLen in 8L..MAX_MP4_ILST_BYTES.toLong()) {
                        val ilstBytes = ByteArray(bodyLen.toInt())
                        val got = input.readFullyOrLess(ilstBytes)
                        if (got >= 8) {
                            parseMp4Ilst(ilstBytes, 0, got, acc)
                            return true
                        }
                    } else {
                        input.skipBytesFully(bodyLen)
                    }
                }
                else -> input.skipBytesFully(bodyLen)
            }
        }
        return false
    }

    private fun parseMp4Ilst(bytes: ByteArray, start: Int, end: Int, acc: TagAccumulator) {
        var cursor = start
        while (cursor + 8 <= end) {
            val size = bytes.beInt32At(cursor)
            if (size < 8 || cursor + size > end) break
            val atomType = String(bytes, cursor + 4, 4, StandardCharsets.ISO_8859_1)
            val bodyStart = cursor + 8
            val bodyEnd = cursor + size
            cursor = bodyEnd

            if (atomType == "covr") continue
            if (atomType == "----") {
                parseMp4FreeformAtom(bytes, bodyStart, bodyEnd, acc)
                continue
            }

            val dataPayloads = readMp4DataPayloads(bytes, bodyStart, bodyEnd)
            if (dataPayloads.isEmpty()) continue
            when (atomType) {
                "\u00A9nam" -> acc.addTagValues("TITLE", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9ART" -> acc.addTagValues("ARTIST", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9alb" -> acc.addTagValues("ALBUM", dataPayloads.mapNotNull(::decodeMp4Text))
                "aART" -> acc.addTagValues("ALBUMARTIST", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9day" -> acc.addTagValues("DATE", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9gen" -> acc.addTagValues("GENRE", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9wrt" -> acc.addTagValues("COMPOSER", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9cmt" -> acc.addTagValues("COMMENT", dataPayloads.mapNotNull(::decodeMp4Text))
                "\u00A9lyr" -> {
                    val values = dataPayloads.mapNotNull(::decodeMp4Text)
                    acc.addTagValues("LYRICS", values)
                    values.forEach(acc::considerLyric)
                }
                "\u00A9prd" -> acc.addTagValues("PRODUCER", dataPayloads.mapNotNull(::decodeMp4Text))
                "cprt" -> acc.addTagValues("COPYRIGHT", dataPayloads.mapNotNull(::decodeMp4Text))
                "trkn" -> {
                    val payload = dataPayloads.first().second
                    if (payload.size >= 4) {
                        val track = ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
                        if (track > 0) acc.addTagValues("TRACKNUMBER", listOf(track.toString()))
                    }
                }
                "disk" -> {
                    val payload = dataPayloads.first().second
                    if (payload.size >= 4) {
                        val disc = ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
                        if (disc > 0) acc.addTagValues("DISCNUMBER", listOf(disc.toString()))
                    }
                }
            }
        }
    }

    private fun parseMp4FreeformAtom(bytes: ByteArray, start: Int, end: Int, acc: TagAccumulator) {
        var mean = ""
        var name = ""
        val values = mutableListOf<String>()
        var cursor = start
        while (cursor + 8 <= end) {
            val size = bytes.beInt32At(cursor)
            if (size < 8 || cursor + size > end) break
            val type = String(bytes, cursor + 4, 4, StandardCharsets.ISO_8859_1)
            val cStart = cursor + 8
            val cEnd = cursor + size
            cursor = cEnd
            when (type) {
                "mean" -> if (cStart + 4 < cEnd) {
                    mean = String(bytes, cStart + 4, cEnd - cStart - 4, StandardCharsets.UTF_8).trim()
                }
                "name" -> if (cStart + 4 < cEnd) {
                    name = String(bytes, cStart + 4, cEnd - cStart - 4, StandardCharsets.UTF_8).trim()
                }
                "data" -> if (cStart + 8 < cEnd) {
                    val dataType = bytes.beInt32At(cStart) and 0xFFFFFF
                    val payload = bytes.copyOfRange(cStart + 8, cEnd)
                    decodeMp4Text(dataType to payload)?.let(values::add)
                }
            }
        }
        if (name.isNotEmpty() && values.isNotEmpty()) {
            val fullKey = if (mean.isNotEmpty()) "----:$mean:$name" else name
            acc.addTagValues(fullKey.uppercase(Locale.ROOT), values)
            acc.addTagValues(name.uppercase(Locale.ROOT), values)
        }
    }

    private fun readMp4DataPayloads(bytes: ByteArray, start: Int, end: Int): List<Pair<Int, ByteArray>> {
        val out = mutableListOf<Pair<Int, ByteArray>>()
        var cursor = start
        while (cursor + 8 <= end) {
            val size = bytes.beInt32At(cursor)
            if (size < 8 || cursor + size > end) break
            val type = String(bytes, cursor + 4, 4, StandardCharsets.ISO_8859_1)
            if (type == "data" && size > 16) {
                val dataType = bytes.beInt32At(cursor + 8) and 0xFFFFFF
                val payload = bytes.copyOfRange(cursor + 16, cursor + size)
                out.add(dataType to payload)
            }
            cursor += size
        }
        return out
    }

    private fun decodeMp4Text(entry: Pair<Int, ByteArray>): String? {
        val (dataType, payload) = entry
        val charset: Charset = when (dataType) {
            2 -> StandardCharsets.UTF_16BE
            else -> StandardCharsets.UTF_8
        }
        return String(payload, charset).trim('\uFEFF', '\u0000').trim().takeIf { it.isNotEmpty() }
    }

    // -------------------------------------------------------------------------
    // WAV (RIFF / RF64 `id3 ` chunk + `LIST/INFO`)
    // -------------------------------------------------------------------------

    private fun readWavFromChannel(channel: FileChannel, totalSize: Long): AudioTagInfo? {
        var cursor = 12L
        var id3Info: AudioTagInfo? = null
        val listAcc = TagAccumulator()
        val chunkHeader = ByteArray(8)
        while (cursor + 8L <= totalSize) {
            if (channel.readAt(cursor, chunkHeader) < 8) break
            val chunkId = String(chunkHeader, 0, 4, StandardCharsets.ISO_8859_1)
            val chunkSize = chunkHeader.leUInt32At(4)
            val chunkDataStart = cursor + 8L
            if (chunkSize <= 0L || chunkDataStart + chunkSize > totalSize) break

            if (chunkId.equals("id3 ", ignoreCase = true) && chunkSize in 16L..MAX_TAG_BLOCK_BYTES.toLong()) {
                val chunkBytes = ByteArray(chunkSize.toInt())
                if (channel.readAt(chunkDataStart, chunkBytes) == chunkBytes.size && chunkBytes.startsWithAscii("ID3")) {
                    val major = chunkBytes[3].toInt() and 0xFF
                    val flags = chunkBytes[5].toInt() and 0xFF
                    id3Info = parseId3v2Payload(chunkBytes.copyOfRange(10, chunkBytes.size), chunkBytes.size - 10, major, flags)
                }
            } else if (chunkId == "LIST" && chunkSize in 12L..2L * 1024 * 1024) {
                val chunkBytes = ByteArray(chunkSize.toInt())
                if (channel.readAt(chunkDataStart, chunkBytes) == chunkBytes.size &&
                    String(chunkBytes, 0, 4, StandardCharsets.ISO_8859_1) == "INFO"
                ) {
                    parseRiffInfoChunk(chunkBytes, 4, chunkBytes.size, listAcc)
                }
            }
            cursor = chunkDataStart + chunkSize + (chunkSize and 1L)
        }
        return mergeTagInfos(primary = id3Info, fallback = listAcc.build())
    }

    private fun readWavFromStream(input: InputStream): AudioTagInfo? {
        var id3Info: AudioTagInfo? = null
        val listAcc = TagAccumulator()
        val chunkHeader = ByteArray(8)
        while (input.readFullyOrLess(chunkHeader) == 8) {
            val chunkId = String(chunkHeader, 0, 4, StandardCharsets.ISO_8859_1)
            val chunkSize = chunkHeader.leUInt32At(4)
            if (chunkSize <= 0L) break
            val pad = chunkSize and 1L
            if (chunkId.equals("id3 ", ignoreCase = true) && chunkSize in 16L..MAX_TAG_BLOCK_BYTES.toLong()) {
                val chunkBytes = ByteArray(chunkSize.toInt())
                val read = input.readFullyOrLess(chunkBytes)
                if (read >= 16 && chunkBytes.startsWithAscii("ID3")) {
                    val major = chunkBytes[3].toInt() and 0xFF
                    val flags = chunkBytes[5].toInt() and 0xFF
                    id3Info = parseId3v2Payload(chunkBytes.copyOfRange(10, read), read - 10, major, flags)
                }
                if (pad > 0L) input.skipBytesFully(pad)
            } else if (chunkId == "LIST" && chunkSize in 12L..2L * 1024 * 1024) {
                val chunkBytes = ByteArray(chunkSize.toInt())
                val read = input.readFullyOrLess(chunkBytes)
                if (read >= 12 && String(chunkBytes, 0, 4, StandardCharsets.ISO_8859_1) == "INFO") {
                    parseRiffInfoChunk(chunkBytes, 4, read, listAcc)
                }
                if (pad > 0L) input.skipBytesFully(pad)
            } else {
                input.skipBytesFully(chunkSize + pad)
            }
        }
        return mergeTagInfos(primary = id3Info, fallback = listAcc.build())
    }

    private fun parseRiffInfoChunk(bytes: ByteArray, start: Int, end: Int, acc: TagAccumulator) {
        var cursor = start
        while (cursor + 8 <= end) {
            val id = String(bytes, cursor, 4, StandardCharsets.ISO_8859_1)
            val size = bytes.leInt32At(cursor + 4)
            val dataStart = cursor + 8
            if (size <= 0 || dataStart + size > end) break
            val text = String(bytes, dataStart, size, StandardCharsets.UTF_8).trim('\uFEFF', '\u0000').trim()
            if (text.isNotEmpty()) {
                when (id) {
                    "INAM" -> acc.addTagValues("TITLE", listOf(text))
                    "IART" -> acc.addTagValues("ARTIST", listOf(text))
                    "IPRD" -> acc.addTagValues("ALBUM", listOf(text))
                    "ICRD" -> acc.addTagValues("DATE", listOf(text))
                    "IGNR" -> acc.addTagValues("GENRE", listOf(text))
                    "ITRK", "TRCK" -> acc.addTagValues("TRACKNUMBER", listOf(text))
                    "ICMT" -> acc.addTagValues("COMMENT", listOf(text))
                    "ICOP" -> acc.addTagValues("COPYRIGHT", listOf(text))
                }
            }
            cursor = dataStart + size + (size and 1)
        }
    }

    private fun readAiffFromChannel(channel: FileChannel, totalSize: Long): AudioTagInfo? {
        var cursor = 12L
        val chunkHeader = ByteArray(8)
        while (cursor + 8L <= totalSize) {
            if (channel.readAt(cursor, chunkHeader) < 8) break
            val chunkId = String(chunkHeader, 0, 4, StandardCharsets.ISO_8859_1)
            val chunkSize = chunkHeader.beUInt32At(4)
            val dataStart = cursor + 8L
            if (chunkSize <= 0L || dataStart + chunkSize > totalSize) break
            if (chunkId.equals("ID3 ", ignoreCase = true) && chunkSize in 16L..MAX_TAG_BLOCK_BYTES.toLong()) {
                return readId3v2FromChannel(channel, dataStart, dataStart + chunkSize)
            }
            cursor = dataStart + chunkSize + (chunkSize and 1L)
        }
        return null
    }

    // -------------------------------------------------------------------------
    // Tag accumulation & normalization
    // -------------------------------------------------------------------------

    private class TagAccumulator(private val durationMs: Long = 0L) {
        private val customTags = LinkedHashMap<String, MutableList<String>>()
        private var title: String? = null
        private val artists = LinkedHashSet<String>()
        private var album: String? = null
        private val albumArtists = LinkedHashSet<String>()
        private val composers = LinkedHashSet<String>()
        private val arrangers = LinkedHashSet<String>()
        private val lyricists = LinkedHashSet<String>()
        private val producers = LinkedHashSet<String>()
        private val genres = LinkedHashSet<String>()
        private var year: String? = null
        private var trackNumber: Int? = null
        private var discNumber: Int? = null
        private var comment: String? = null
        private var language: String? = null
        private var copyright: String? = null
        private var songwriters: String? = null
        private var replayGainTrackGain: String? = null
        private var replayGainTrackPeak: String? = null
        private var replayGainAlbumGain: String? = null
        private var replayGainAlbumPeak: String? = null
        private var replayGainReferenceLoudness: String? = null
        private var ttmlLyrics: String? = null
        private var syncedLyrics: String? = null
        private var plainLyrics: String? = null

        fun addTagValues(rawKey: String, rawValues: List<String>) {
            val cleaned = rawValues.map { it.trim('\uFEFF', '\u0000').trim() }.filter { it.isNotEmpty() }
            if (cleaned.isEmpty()) return
            val key = rawKey.trim().uppercase(Locale.ROOT)
            val list = customTags.getOrPut(key) { mutableListOf() }
            cleaned.forEach { if (it !in list) list.add(it) }

            val norm = normalizeKey(key)
            when (norm) {
                "TITLE" -> if (title == null) title = cleaned.first()
                "ARTIST" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(artists::add) }
                "ALBUM" -> if (album == null) album = LibraryNormalizer.cleanedAlbumText(cleaned.first()).takeIf(String::isNotBlank)
                "ALBUMARTIST" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(albumArtists::add) }
                "COMPOSER" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(composers::add) }
                "ARRANGER", "ARRANGEDBY", "ARRANGEMENT" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(arrangers::add) }
                "LYRICIST" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(lyricists::add) }
                "PRODUCER", "PRODUCEDBY" -> cleaned.forEach { LibraryNormalizer.cleanedArtistText(it).takeIf(String::isNotBlank)?.let(producers::add) }
                "SONGWRITER", "SONGWRITERS" -> if (songwriters == null) songwriters = cleaned.joinToString(" • ")
                "GENRE" -> cleaned.forEach { LibraryNormalizer.cleanedTagText(it).takeIf(String::isNotBlank)?.let(genres::add) }
                "DATE", "YEAR", "ORIGINALDATE", "ORIGINALYEAR" -> {
                    val candidate = normalizeReleaseDate(cleaned.first())
                    if (candidate.isNotEmpty() && (year == null || (year!!.length < candidate.length && norm in setOf("DATE", "YEAR")))) {
                        year = candidate
                    }
                }
                "TRACK", "TRACKNUMBER" -> if (trackNumber == null) trackNumber = parseLeadingInt(cleaned.first())
                "DISC", "DISCNUMBER" -> if (discNumber == null) discNumber = parseLeadingInt(cleaned.first())
                "COMMENT", "DESCRIPTION" -> if (comment == null) comment = cleaned.first()
                "LANGUAGE", "TLAN" -> if (language == null) language = cleaned.first()
                "COPYRIGHT", "TCOP" -> if (copyright == null) copyright = cleaned.first()
                "REPLAYGAINTRACKGAIN" -> if (replayGainTrackGain == null) replayGainTrackGain = cleaned.first()
                "REPLAYGAINTRACKPEAK" -> if (replayGainTrackPeak == null) replayGainTrackPeak = cleaned.first()
                "REPLAYGAINALBUMGAIN" -> if (replayGainAlbumGain == null) replayGainAlbumGain = cleaned.first()
                "REPLAYGAINALBUMPEAK" -> if (replayGainAlbumPeak == null) replayGainAlbumPeak = cleaned.first()
                "REPLAYGAINREFERENCELOUDNESS" -> if (replayGainReferenceLoudness == null) replayGainReferenceLoudness = cleaned.first()
                "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS", "LYRIC", "LYR", "TTML", "TTMLLYRICS", "TTMLLYRIC", "ITUNESLYRICS" -> {
                    cleaned.forEach(::considerLyric)
                }
                else -> {
                    if (key.startsWith("LYRICS:") || key.startsWith("UNSYNCEDLYRICS:") || key.startsWith("SYNCEDLYRICS:")) {
                        cleaned.forEach(::considerLyric)
                    }
                }
            }
        }

        fun considerLyric(text: String) {
            val trimmed = text.trim('\uFEFF', '\u0000').trim()
            if (trimmed.isEmpty()) return
            when {
                trimmed.contains("<tt", ignoreCase = true) && trimmed.contains("</tt", ignoreCase = true) -> {
                    if (ttmlLyrics == null) ttmlLyrics = trimmed
                }
                SYNCED_LYRIC_HINT.containsMatchIn(trimmed) -> {
                    if (syncedLyrics == null) syncedLyrics = trimmed
                }
                else -> {
                    if (plainLyrics == null) plainLyrics = trimmed
                }
            }
        }

        fun build(): AudioTagInfo? {
            val resolvedLyrics = syncedLyrics ?: plainLyrics
            val info = AudioTagInfo(
                title = title,
                artist = artists.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                album = album,
                albumArtist = albumArtists.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                composer = composers.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                arranger = arrangers.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                lyricist = lyricists.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                producer = producers.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                genre = genres.takeIf { it.isNotEmpty() }?.joinToString("; "),
                year = year,
                trackNumber = trackNumber,
                discNumber = discNumber,
                comment = comment,
                lyrics = resolvedLyrics,
                ttmlLyrics = ttmlLyrics,
                songwriters = songwriters,
                copyright = copyright,
                language = language,
                replayGainTrackGain = replayGainTrackGain,
                replayGainTrackPeak = replayGainTrackPeak,
                replayGainAlbumGain = replayGainAlbumGain,
                replayGainAlbumPeak = replayGainAlbumPeak,
                replayGainReferenceLoudness = replayGainReferenceLoudness,
                customTags = customTags.mapValues { it.value.toList() },
                durationMs = durationMs
            )
            val hasData = listOf(
                info.title, info.artist, info.album, info.albumArtist, info.composer, info.arranger,
                info.lyricist, info.producer, info.genre, info.year, info.comment, info.lyrics,
                info.ttmlLyrics, info.replayGainTrackGain, info.replayGainAlbumGain
            ).any { !it.isNullOrBlank() } ||
                info.trackNumber != null ||
                info.discNumber != null ||
                info.durationMs > 0L ||
                info.customTags.isNotEmpty()
            return if (hasData) info else null
        }

        private fun normalizeKey(key: String): String {
            var s = key.uppercase(Locale.ROOT)
            if (s.startsWith("----:COM.APPLE.ITUNES:")) {
                s = s.removePrefix("----:COM.APPLE.ITUNES:")
            } else if (s.startsWith("TXXX:")) {
                s = s.removePrefix("TXXX:")
            }
            return s.filter(Char::isLetterOrDigit)
        }

        private fun parseLeadingInt(value: String): Int? =
            value.trim().substringBefore('/').trim().toIntOrNull()?.takeIf { it > 0 }

        private fun normalizeReleaseDate(raw: String): String {
            val cleaned = LibraryNormalizer.cleanedTagText(raw)
            if (cleaned.isEmpty()) return ""
            ISO_TIMESTAMP_DATE.matchEntire(cleaned)?.let { return it.groupValues[1] }
            return cleaned
        }
    }

    private fun mergeTagInfos(primary: AudioTagInfo?, fallback: AudioTagInfo?): AudioTagInfo? {
        if (primary == null) return fallback
        if (fallback == null) return primary
        val mergedCustom = LinkedHashMap<String, List<String>>(fallback.customTags)
        primary.customTags.forEach { (k, v) -> mergedCustom[k] = v }
        return primary.copy(
            title = primary.title ?: fallback.title,
            artist = primary.artist ?: fallback.artist,
            album = primary.album ?: fallback.album,
            albumArtist = primary.albumArtist ?: fallback.albumArtist,
            composer = primary.composer ?: fallback.composer,
            arranger = primary.arranger ?: fallback.arranger,
            lyricist = primary.lyricist ?: fallback.lyricist,
            producer = primary.producer ?: fallback.producer,
            genre = primary.genre ?: fallback.genre,
            year = primary.year ?: fallback.year,
            trackNumber = primary.trackNumber ?: fallback.trackNumber,
            discNumber = primary.discNumber ?: fallback.discNumber,
            comment = primary.comment ?: fallback.comment,
            lyrics = primary.lyrics ?: fallback.lyrics,
            ttmlLyrics = primary.ttmlLyrics ?: fallback.ttmlLyrics,
            songwriters = primary.songwriters ?: fallback.songwriters,
            copyright = primary.copyright ?: fallback.copyright,
            language = primary.language ?: fallback.language,
            replayGainTrackGain = primary.replayGainTrackGain ?: fallback.replayGainTrackGain,
            replayGainTrackPeak = primary.replayGainTrackPeak ?: fallback.replayGainTrackPeak,
            replayGainAlbumGain = primary.replayGainAlbumGain ?: fallback.replayGainAlbumGain,
            replayGainAlbumPeak = primary.replayGainAlbumPeak ?: fallback.replayGainAlbumPeak,
            replayGainReferenceLoudness = primary.replayGainReferenceLoudness ?: fallback.replayGainReferenceLoudness,
            customTags = mergedCustom,
            durationMs = primary.durationMs.takeIf { it > 0L } ?: fallback.durationMs
        )
    }

    // -------------------------------------------------------------------------
    // Binary & I/O helpers
    // -------------------------------------------------------------------------

    private class ChannelInputStream(private val channel: FileChannel) : InputStream() {
        private val single = ByteBuffer.allocate(1)
        override fun read(): Int {
            single.clear()
            return if (channel.read(single) <= 0) -1 else single.get(0).toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val buf = ByteBuffer.wrap(b, off, len)
            return channel.read(buf)
        }
    }

    private class SequenceInputStream(
        private val first: InputStream,
        private val second: InputStream
    ) : InputStream() {
        private var inFirst = true
        override fun read(): Int {
            if (inFirst) {
                val b = first.read()
                if (b >= 0) return b
                inFirst = false
            }
            return second.read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (inFirst) {
                val n = first.read(b, off, len)
                if (n > 0) return n
                inFirst = false
            }
            return second.read(b, off, len)
        }
    }

    private fun FileChannel.readAt(offset: Long, dest: ByteArray, destOff: Int = 0, length: Int = dest.size - destOff): Int {
        var total = 0
        while (total < length) {
            val buf = ByteBuffer.wrap(dest, destOff + total, length - total)
            val n = read(buf, offset + total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun InputStream.readFullyOrLess(buffer: ByteArray, offset: Int = 0, length: Int = buffer.size - offset): Int {
        var total = 0
        while (total < length) {
            val n = read(buffer, offset + total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun InputStream.skipBytesFully(count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = skip(remaining)
            if (skipped <= 0L) {
                if (read() == -1) break
                remaining -= 1L
            } else {
                remaining -= skipped
            }
        }
    }

    private fun ByteArray.startsWithAscii(ascii: String): Boolean {
        if (size < ascii.length) return false
        for (i in ascii.indices) {
            if (this[i] != ascii[i].code.toByte()) return false
        }
        return true
    }

    private fun ByteArray.synchsafeIntAt(offset: Int): Int {
        if (offset + 3 >= size) return 0
        return ((this[offset].toInt() and 0x7F) shl 21) or
            ((this[offset + 1].toInt() and 0x7F) shl 14) or
            ((this[offset + 2].toInt() and 0x7F) shl 7) or
            (this[offset + 3].toInt() and 0x7F)
    }

    private fun ByteArray.beInt32At(offset: Int): Int {
        if (offset + 3 >= size) return 0
        return ((this[offset].toInt() and 0xFF) shl 24) or
            ((this[offset + 1].toInt() and 0xFF) shl 16) or
            ((this[offset + 2].toInt() and 0xFF) shl 8) or
            (this[offset + 3].toInt() and 0xFF)
    }

    private fun ByteArray.beUInt32At(offset: Int): Long = beInt32At(offset).toLong() and 0xFFFFFFFFL

    private fun ByteArray.beInt64At(offset: Int): Long {
        if (offset + 7 >= size) return 0L
        var value = 0L
        for (i in 0..7) {
            value = (value shl 8) or (this[offset + i].toLong() and 0xFFL)
        }
        return value
    }

    private fun ByteArray.leInt32At(offset: Int): Int {
        if (offset + 3 >= size) return 0
        return (this[offset].toInt() and 0xFF) or
            ((this[offset + 1].toInt() and 0xFF) shl 8) or
            ((this[offset + 2].toInt() and 0xFF) shl 16) or
            ((this[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun ByteArray.leUInt32At(offset: Int): Long = leInt32At(offset).toLong() and 0xFFFFFFFFL
}
