package com.ella.music.data.repository

import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import com.ella.music.data.PhoneLocalMirror
import com.ella.music.data.SettingsManager
import com.ella.music.data.isContentAudioSource
import com.ella.music.data.metadata.AudioTagRepository
import com.ella.music.data.metadata.WavMetadataReader
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Extracts and caches per-song audio quality info (format / bit rate / sample rate / bit depth /
 * channels) and ReplayGain values. Logic moved verbatim from [MusicRepository]; the repository
 * remains the public entry point and delegates here.
 *
 * [metadataPathResolver] must be the repository's `Song.effectiveLocalPathForMetadata()` so the
 * WebDAV header-cache resolution behavior stays identical.
 */
internal class MusicAudioInfoProvider(
    private val audioTagRepository: AudioTagRepository,
    private val metadataPathResolver: (Song) -> String,
    /** Live quality for streaming sources whose virtual path cannot be probed. Never cached. */
    private val onlineStreamInfo: (Song) -> AudioInfo? = { null },
    qualityCacheFile: java.io.File? = null,
    private val context: Context? = null
) {
    private val qualityCache = PersistentAudioQualityCache(qualityCacheFile)
    private val infoLocks = Array(32) { Any() }
    val qualityRevision: Long get() = revision.get()
    private val revision = java.util.concurrent.atomic.AtomicLong(epochs.incrementAndGet())
    companion object { private val epochs = java.util.concurrent.atomic.AtomicLong() }
    private val replayGainCache = ConcurrentHashMap<String, Float>()
    private val replayGainMissingCache = ConcurrentHashMap.newKeySet<String>()

    fun getCachedReplayGain(song: Song, mode: Int = SettingsManager.REPLAY_GAIN_AUTO): Float? {
        val safeMode = mode.coerceIn(SettingsManager.REPLAY_GAIN_OFF, SettingsManager.REPLAY_GAIN_AUTO)
        if (safeMode == SettingsManager.REPLAY_GAIN_OFF) return null
        return replayGainCache["${song.metadataCacheKey()}:rg=$safeMode"]
    }

    fun getReplayGain(song: Song, mode: Int = SettingsManager.REPLAY_GAIN_AUTO): Float? {
        val safeMode = mode.coerceIn(SettingsManager.REPLAY_GAIN_OFF, SettingsManager.REPLAY_GAIN_AUTO)
        if (safeMode == SettingsManager.REPLAY_GAIN_OFF) return null
        val cacheKey = "${song.metadataCacheKey()}:rg=$safeMode"
        replayGainCache[cacheKey]?.let { return it }
        if (replayGainMissingCache.contains(cacheKey)) return null
        val path = metadataPathResolver(song)
        val gain = runCatching {
            val readable = path.isContentAudioSource() || File(path).exists()
            if (!readable) null
            else runBlocking(Dispatchers.IO) {
                val tags = audioTagRepository.readTags(path)
                val raw = when (safeMode) {
                    SettingsManager.REPLAY_GAIN_TRACK -> tags?.replayGainTrackGain
                    SettingsManager.REPLAY_GAIN_ALBUM -> tags?.replayGainAlbumGain
                    else -> tags?.replayGainTrackGain ?: tags?.replayGainAlbumGain
                }
                raw?.let { Regex("""[+-]?\d+(?:\.\d+)?""").find(it)?.value?.toFloatOrNull() }
            }
        }.getOrNull()
        if (gain == null) {
            replayGainCache.remove(cacheKey)
            replayGainMissingCache.add(cacheKey)
        } else {
            replayGainCache[cacheKey] = gain
            replayGainMissingCache.remove(cacheKey)
        }
        return gain
    }

    fun getAudioInfo(song: Song): AudioInfo {
        onlineStreamInfo(song)?.let { return it }
        return getAudioQualityInfo(song).copy(replayGainDb = getReplayGain(song))
    }

    private fun qualityCacheKey(song: Song): String {
        val mirrorStamp = PhoneLocalMirror.localCopyOf(song)?.let { ":m=${it.id}:${it.dateModified}:${it.fileSize}" }.orEmpty()
        return song.metadataCacheKey() + ":quality:v2:${song.duration}:${song.mimeType}$mirrorStamp"
    }

    fun peekCachedAudioQualityInfo(song: Song): AudioInfo? {
        onlineStreamInfo(song)?.let { return it }
        return qualityCache.get(qualityCacheKey(song))
    }

    fun getAudioQualityInfo(song: Song): AudioInfo {
        onlineStreamInfo(song)?.let { return it }
        val key = qualityCacheKey(song)
        qualityCache.get(key)?.let { return it }
        // Foreground filters and background analysis may request the same cold file together.
        return synchronized(infoLocks[(key.hashCode() and Int.MAX_VALUE) % infoLocks.size]) {
            qualityCache.get(key) ?: readAudioQualityInfo(song, key)
        }
    }

    private fun readAudioQualityInfo(song: Song, cacheKey: String): AudioInfo {
        val replayGainDb: Float? = null
        val metadataPath = metadataPathResolver(song)
        val estimatedBitRate = song.estimatedBitRate()
        val appContext = context
        if (metadataPath.isContentAudioSource() && appContext != null) {
            val contentHeader = runCatching {
                appContext.contentResolver.openInputStream(Uri.parse(metadataPath))?.use { stream ->
                    readHeaderPrefix(stream, 64 * 1024)
                }?.let(::parseLosslessStreamHeader)
            }.getOrNull()
            if (contentHeader != null) {
                val bitRate = contentHeader.bitRate.takeIf { it > 0 } ?: estimatedBitRate
                val info = AudioInfo(
                    format = song.audioFormatLabel(
                        mime = contentHeader.mimeType,
                        bitRate = bitRate,
                        sampleRate = contentHeader.sampleRate,
                        bitDepth = contentHeader.bitDepth,
                        channels = contentHeader.channels,
                        estimatedBitRate = estimatedBitRate
                    ),
                    bitRate = bitRate,
                    sampleRate = contentHeader.sampleRate,
                    bitDepth = contentHeader.bitDepth,
                    channels = contentHeader.channels,
                    replayGainDb = replayGainDb
                )
                qualityCache.put(cacheKey, info)
                return info
            }
        }
        val wavMetadata = WavMetadataReader.read(metadataPath)
        audioTagRepository.readQualityInfoBlocking(metadataPath)?.let { quality ->
            val bitRate = quality.bitRate.takeIf { it > 0 }
                ?: wavMetadata?.bitRate?.takeIf { it > 0 }
                ?: estimatedBitRate
            val sampleRate = quality.sampleRate.takeIf { it > 0 } ?: wavMetadata?.sampleRate ?: 0
            val bitDepth = quality.bitDepth.takeIf { it > 0 } ?: wavMetadata?.bitDepth ?: 0
            val channels = quality.channels.takeIf { it > 0 } ?: wavMetadata?.channels ?: 0
            val info = AudioInfo(
                format = song.audioFormatLabel(
                    mime = quality.mimeType,
                    bitRate = bitRate,
                    sampleRate = sampleRate,
                    bitDepth = bitDepth,
                    channels = channels,
                    estimatedBitRate = estimatedBitRate
                ),
                bitRate = bitRate,
                sampleRate = sampleRate,
                bitDepth = bitDepth,
                channels = channels,
                replayGainDb = replayGainDb
            )
            qualityCache.put(cacheKey, info)
            return info
        }
        wavMetadata?.takeIf { it.hasQuality }?.let { quality ->
            val info = AudioInfo(
                format = song.audioFormatLabel(
                    mime = "audio/wav",
                    bitRate = quality.bitRate.takeIf { it > 0 } ?: estimatedBitRate,
                    sampleRate = quality.sampleRate,
                    bitDepth = quality.bitDepth,
                    channels = quality.channels,
                    estimatedBitRate = estimatedBitRate
                ),
                bitRate = quality.bitRate.takeIf { it > 0 } ?: estimatedBitRate,
                sampleRate = quality.sampleRate,
                bitDepth = quality.bitDepth,
                channels = quality.channels,
                replayGainDb = replayGainDb
            )
            qualityCache.put(cacheKey, info)
            return info
        }
        val info = runCatching {
            val extractor = MediaExtractor()
            try {
                if (metadataPath.isContentAudioSource() && appContext != null) {
                    extractor.setDataSource(appContext, Uri.parse(metadataPath), null)
                } else {
                    extractor.setDataSource(metadataPath)
                }
                var audioFormat: MediaFormat? = null
                for (index in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(index)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioFormat = format
                        break
                    }
                }

                val format = audioFormat
                val extractedBitRate = format?.getIntOrZero(MediaFormat.KEY_BIT_RATE) ?: 0
                val bitRate = extractedBitRate.takeIf { it > 0 } ?: estimatedBitRate
                val sampleRate = (format?.getIntOrZero(MediaFormat.KEY_SAMPLE_RATE) ?: 0)
                    .takeIf { it > 0 } ?: wavMetadata?.sampleRate ?: 0
                val pcmBitDepth = when (format?.getIntOrZero(MediaFormat.KEY_PCM_ENCODING) ?: 0) {
                    AudioFormat.ENCODING_PCM_8BIT -> 8
                    AudioFormat.ENCODING_PCM_16BIT -> 16
                    AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                    AudioFormat.ENCODING_PCM_32BIT, AudioFormat.ENCODING_PCM_FLOAT -> 32
                    else -> 0
                }
                val bitDepth = (format?.getIntOrZero("bits-per-sample") ?: 0)
                    .takeIf { it > 0 } ?: pcmBitDepth.takeIf { it > 0 } ?: wavMetadata?.bitDepth ?: 0
                val channels = (format?.getIntOrZero(MediaFormat.KEY_CHANNEL_COUNT) ?: 0)
                    .takeIf { it > 0 } ?: wavMetadata?.channels ?: 0
                AudioInfo(
                    format = song.audioFormatLabel(
                        mime = format?.getString(MediaFormat.KEY_MIME),
                        bitRate = bitRate,
                        sampleRate = sampleRate,
                        bitDepth = bitDepth,
                        channels = channels,
                        estimatedBitRate = estimatedBitRate
                    ),
                    bitRate = bitRate,
                    sampleRate = sampleRate,
                    bitDepth = bitDepth,
                    channels = channels,
                    replayGainDb = replayGainDb
                )
            } finally {
                extractor.release()
            }
        }.getOrElse {
            Log.w("MusicRepo", "Failed to read audio info for ${song.path}", it)
            AudioInfo(
                format = song.audioFormatLabel(
                    mime = null,
                    estimatedBitRate = estimatedBitRate
                ),
                replayGainDb = replayGainDb
            )
        }
        qualityCache.put(cacheKey, info)
        return info
    }

    fun clearCache() {
        revision.set(epochs.incrementAndGet()) // Keep stamped quality entries across a normal library refresh.
        replayGainCache.clear()
        replayGainMissingCache.clear()
    }

    fun clearMetadataCache(metadataPrefix: String) {
        qualityCache.invalidate(metadataPrefix)
        revision.set(epochs.incrementAndGet())
        replayGainCache.removeKeysMatching { it.startsWith(metadataPrefix) }
        replayGainMissingCache.removeIf { it.startsWith(metadataPrefix) }
    }

    private fun Song.estimatedBitRate(): Int {
        val effectiveSize = fileSize.takeIf { it > 0L } ?: PhoneLocalMirror.localCopyOf(this)?.fileSize ?: 0L
        if (effectiveSize <= 0L || duration <= 0L) return 0
        return ((effectiveSize * 8_000L) / duration).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}

internal data class LosslessHeaderInfo(
    val mimeType: String,
    val sampleRate: Int,
    val bitDepth: Int,
    val channels: Int,
    val bitRate: Int = 0
)

private fun readHeaderPrefix(stream: InputStream, maxBytes: Int): ByteArray {
    val buffer = ByteArray(maxBytes)
    var total = 0
    while (total < maxBytes) {
        val read = stream.read(buffer, total, maxBytes - total)
        if (read <= 0) break
        total += read
    }
    return if (total == maxBytes) buffer else buffer.copyOf(total)
}

/** Parses FLAC STREAMINFO or RIFF/RF64 WAVE fmt header directly from a stream prefix. */
internal fun parseLosslessStreamHeader(bytes: ByteArray): LosslessHeaderInfo? {
    if (bytes.size < 12) return null
    parseWavHeaderPrefix(bytes)?.let { return it }
    return parseFlacHeaderPrefix(bytes)
}

private fun parseFlacHeaderPrefix(bytes: ByteArray): LosslessHeaderInfo? {
    var offset = 0
    // Skip optional ID3v2 prefix before fLaC marker.
    if (bytes.size >= 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)
        offset = 10 + tagSize
    }
    if (offset + 42 > bytes.size) return null
    if (bytes[offset] != 'f'.code.toByte() ||
        bytes[offset + 1] != 'L'.code.toByte() ||
        bytes[offset + 2] != 'a'.code.toByte() ||
        bytes[offset + 3] != 'C'.code.toByte()
    ) return null
    val blockType = bytes[offset + 4].toInt() and 0x7F
    if (blockType != 0) return null // First metadata block must be STREAMINFO
    val blockLen = ((bytes[offset + 5].toInt() and 0xFF) shl 16) or
        ((bytes[offset + 6].toInt() and 0xFF) shl 8) or
        (bytes[offset + 7].toInt() and 0xFF)
    if (blockLen < 34 || offset + 8 + 18 > bytes.size) return null
    val infoStart = offset + 8
    // Bytes 10..13 of STREAMINFO pack: sampleRate(20b) | channels-1(3b) | bps-1(5b) | totalSamplesHigh(4b)
    val b10 = bytes[infoStart + 10].toInt() and 0xFF
    val b11 = bytes[infoStart + 11].toInt() and 0xFF
    val b12 = bytes[infoStart + 12].toInt() and 0xFF
    val b13 = bytes[infoStart + 13].toInt() and 0xFF
    val sampleRate = (b10 shl 12) or (b11 shl 4) or (b12 ushr 4)
    val channels = ((b12 ushr 1) and 0x07) + 1
    val bitDepth = (((b12 and 0x01) shl 4) or (b13 ushr 4)) + 1
    if (sampleRate <= 0 || bitDepth <= 0) return null
    return LosslessHeaderInfo(
        mimeType = "audio/flac",
        sampleRate = sampleRate,
        bitDepth = bitDepth,
        channels = channels
    )
}

private fun parseWavHeaderPrefix(bytes: ByteArray): LosslessHeaderInfo? {
    if (bytes.size < 36) return null
    val riff = String(bytes, 0, 4, Charsets.US_ASCII)
    val wave = String(bytes, 8, 4, Charsets.US_ASCII)
    if ((riff != "RIFF" && riff != "RF64") || wave != "WAVE") return null
    var offset = 12
    while (offset + 8 <= bytes.size) {
        val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
        val chunkSize = readLeUInt(bytes, offset + 4)
        val chunkStart = offset + 8
        if (chunkId == "fmt " && chunkStart + 16 <= bytes.size) {
            val channels = readLeUShort(bytes, chunkStart + 2)
            val sampleRate = readLeUInt(bytes, chunkStart + 4).toInt()
            val byteRate = readLeUInt(bytes, chunkStart + 8).toInt()
            val bitsPerSample = readLeUShort(bytes, chunkStart + 14)
            if (sampleRate > 0) {
                return LosslessHeaderInfo(
                    mimeType = "audio/wav",
                    sampleRate = sampleRate,
                    bitDepth = bitsPerSample,
                    channels = channels,
                    bitRate = if (byteRate > 0) (byteRate.toLong() * 8L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else 0
                )
            }
        }
        val padded = chunkSize + (chunkSize and 1L)
        if (padded <= 0L || chunkStart + padded > bytes.size.toLong()) break
        offset = (chunkStart + padded).toInt()
    }
    return null
}

private fun readLeUShort(bytes: ByteArray, offset: Int): Int =
    (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

private fun readLeUInt(bytes: ByteArray, offset: Int): Long =
    (bytes[offset].toLong() and 0xFFL) or
        ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
        ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
        ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
