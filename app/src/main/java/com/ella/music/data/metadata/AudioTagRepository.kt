package com.ella.music.data.metadata

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import android.util.LruCache
import com.ella.music.data.isContentAudioSource
import com.ella.music.data.isHttpAudioSource
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

data class AudioTagInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val composer: String? = null,
    val arranger: String? = null,
    val lyricist: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val comment: String? = null,
    val lyrics: String? = null,
    val ttmlLyrics: String? = null,
    val songwriters: String? = null,
    val copyright: String? = null,
    val neteaseKey: String? = null,
    val rating: Int? = null,
    val replayGainTrackGain: String? = null,
    val replayGainTrackPeak: String? = null,
    val replayGainAlbumGain: String? = null,
    val replayGainAlbumPeak: String? = null,
    val replayGainReferenceLoudness: String? = null,
    val customTags: Map<String, List<String>> = emptyMap(),
    val language: String? = null,
    val producer: String? = null,
    /** Stream duration in milliseconds; 0 when the reader could not determine it. */
    val durationMs: Long = 0L
)

data class AudioCoverInfo(
    val bytes: ByteArray,
    val mimeType: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioCoverInfo) return false
        return bytes.contentEquals(other.bytes) && mimeType == other.mimeType
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + (mimeType?.hashCode() ?: 0)
}

data class AudioQualityInfo(
    val mimeType: String = "",
    val bitRate: Int = 0,
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 0
)

interface AudioTagReader {
    suspend fun readTags(path: String): AudioTagInfo?
    suspend fun readEmbeddedCover(path: String): AudioCoverInfo?
    suspend fun readEmbeddedLyrics(path: String): String?
}

interface AudioTagWriter {
    suspend fun writeTags(path: String, tags: AudioTagInfo): Result<Unit>
    suspend fun writeTags(pfd: ParcelFileDescriptor, tags: AudioTagInfo): Result<Unit> =
        Result.failure(UnsupportedOperationException("Writing tags through a file descriptor is not supported"))
    suspend fun writeEmbeddedCover(path: String, cover: AudioCoverInfo): Result<Unit>
    suspend fun writeEmbeddedCover(pfd: ParcelFileDescriptor, cover: AudioCoverInfo): Result<Unit> =
        Result.failure(UnsupportedOperationException("Writing cover through a file descriptor is not supported"))
    suspend fun removeEmbeddedCover(path: String): Result<Unit>
    suspend fun removeEmbeddedCover(pfd: ParcelFileDescriptor): Result<Unit> =
        Result.failure(UnsupportedOperationException("Removing cover through a file descriptor is not supported"))
}

class AudioTagRepository(
    private val primary: AudioTagReader,
    private val writer: AudioTagWriter? = primary as? AudioTagWriter
) {
    private val coverDataCache = object : LruCache<String, AudioCoverInfo>(8 * 1024) {
        override fun sizeOf(key: String, value: AudioCoverInfo): Int = value.bytes.size / 1024
    }
    private val coverBitmapCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val lyricsCache = LruCache<String, String>(64)
    private val tagsCache = LruCache<String, AudioTagInfo>(64)
    private val qualityCache = LruCache<String, AudioQualityInfo>(64)

    suspend fun readTags(path: String): AudioTagInfo? = withContext(Dispatchers.IO) {
        val key = cacheKey(path) ?: return@withContext null
        tagsCache.get(key)?.let { return@withContext it }
        var tags = readWithFallback("tags", path) { it.readTags(path) }?.takeIf { it.hasUsefulTagData() }
        if (!path.isContentAudioSource()) {
            // For WAV files, always try to supplement missing fields from WavMetadataReader
            // because tag readers may miss legacy LIST/INFO fields.
            if (isWavFile(path)) {
                val wavTags = WavMetadataReader.read(path)?.toAudioTagInfo()
                if (wavTags != null) {
                    tags = if (tags != null) {
                        tags.mergeMissingFieldsFrom(wavTags)
                    } else {
                        wavTags.takeIf { it.hasUsefulTagData() }
                    }
                }
            }
            if (tags == null) {
                tags = WavMetadataReader.read(path)?.toAudioTagInfo()?.takeIf { it.hasUsefulTagData() }
            }
        }
        tags?.also { tagsCache.put(key, it) }
    }

    suspend fun readEmbeddedCover(path: String): AudioCoverInfo? = withContext(Dispatchers.IO) {
        val key = cacheKey(path) ?: return@withContext null
        coverDataCache.get(key)?.let { return@withContext it }
        val cover = readWithFallback("cover", path) { it.readEmbeddedCover(path) }?.takeIf { it.bytes.isNotEmpty() }
            ?: EmbeddedArtworkReader.extractCoverArt(path)?.takeIf { it.isNotEmpty() }?.let {
                AudioCoverInfo(bytes = it, mimeType = "")
            }
        cover?.also { coverDataCache.put(key, it) }
    }

    suspend fun readEmbeddedLyrics(path: String): String? = withContext(Dispatchers.IO) {
        val key = cacheKey(path) ?: return@withContext null
        lyricsCache.get(key)?.let { return@withContext it }
        val lyrics = readWithFallback("lyrics", path) { it.readEmbeddedLyrics(path) }?.takeIf { it.isNotBlank() }
        lyrics?.also { lyricsCache.put(key, it) }
    }

    suspend fun writeTags(path: String, tags: AudioTagInfo): Result<Unit> =
        writer?.writeTags(path, tags)?.onSuccess { clear(path) } ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    suspend fun writeTags(pfd: ParcelFileDescriptor, tags: AudioTagInfo): Result<Unit> =
        writer?.writeTags(pfd, tags) ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    suspend fun writeEmbeddedCover(path: String, cover: AudioCoverInfo): Result<Unit> =
        writer?.writeEmbeddedCover(path, cover)?.onSuccess { clear(path) } ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    suspend fun writeEmbeddedCover(pfd: ParcelFileDescriptor, pathForCache: String, cover: AudioCoverInfo): Result<Unit> =
        writer?.writeEmbeddedCover(pfd, cover)?.onSuccess { clear(pathForCache) } ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    suspend fun removeEmbeddedCover(path: String): Result<Unit> =
        writer?.removeEmbeddedCover(path)?.onSuccess { clear(path) } ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    suspend fun removeEmbeddedCover(pfd: ParcelFileDescriptor, pathForCache: String): Result<Unit> =
        writer?.removeEmbeddedCover(pfd)?.onSuccess { clear(pathForCache) } ?: Result.failure(UnsupportedOperationException("No audio tag writer"))

    fun readTagsBlocking(path: String): AudioTagInfo? = runBlocking(Dispatchers.IO) { readTags(path) }

    fun readEmbeddedCoverDataBlocking(path: String): ByteArray? =
        runBlocking(Dispatchers.IO) { readEmbeddedCover(path)?.bytes }

    fun readQualityInfoBlocking(path: String): AudioQualityInfo? {
        val key = cacheKey(path) ?: return null
        if (path.isContentAudioSource()) return null
        qualityCache.get(key)?.let { return it }
        val wavMetadata = WavMetadataReader.read(path)
        val quality = runCatching {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(path)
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
                    ?: return@runCatching wavMetadata?.takeIf { it.hasQuality }?.toAudioQualityInfo()
                AudioQualityInfo(
                    mimeType = format.getString(MediaFormat.KEY_MIME).orEmpty().ifBlank {
                        wavMetadata?.takeIf { it.hasQuality }?.let { "audio/wav" }.orEmpty()
                    },
                    bitRate = format.getIntOrZero(MediaFormat.KEY_BIT_RATE).takeIf { it > 0 }
                        ?: wavMetadata?.bitRate ?: 0,
                    sampleRate = format.getIntOrZero(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 }
                        ?: wavMetadata?.sampleRate ?: 0,
                    bitDepth = format.getIntOrZero("bits-per-sample").takeIf { it > 0 }
                        ?: wavMetadata?.bitDepth ?: 0,
                    channels = format.getIntOrZero(MediaFormat.KEY_CHANNEL_COUNT).takeIf { it > 0 }
                        ?: wavMetadata?.channels ?: 0
                )
            } finally {
                extractor.release()
            }
        }.getOrElse {
            Log.w(TAG, "Failed to read quality info for $path", it)
            wavMetadata?.takeIf { metadata -> metadata.hasQuality }?.toAudioQualityInfo()
        }
        return quality?.also { qualityCache.put(key, it) }
    }

    fun clear(path: String) {
        val key = cacheKey(path) ?: return
        coverDataCache.remove(key)
        lyricsCache.remove(key)
        tagsCache.remove(key)
        qualityCache.remove(key)
        for (bitmapKey in coverBitmapCache.snapshot().keys) {
            if (bitmapKey.startsWith("$key:")) coverBitmapCache.remove(bitmapKey)
        }
    }

    fun clearCache() {
        coverDataCache.evictAll()
        coverBitmapCache.evictAll()
        lyricsCache.evictAll()
        tagsCache.evictAll()
        qualityCache.evictAll()
    }

    private suspend fun <T> readWithFallback(
        label: String,
        path: String,
        block: suspend (AudioTagReader) -> T?
    ): T? {
        return runCatching { block(primary) }
            .getOrElse { error ->
                // A memory-pressure failure is recoverable.  Do not turn it into a normal
                // "no metadata" result, otherwise artwork callers cache a false missing cover.
                if (error is OutOfMemoryError) throw error
                Log.d(TAG, "lyrico-audiotag $label failed for $path", error)
                null
            }
    }

    private fun cacheKey(path: String): String? {
        if (path.isBlank() || path.isHttpAudioSource()) return null
        if (path.isContentAudioSource()) return "content:$path"
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return "${file.absolutePath}:${file.lastModified()}:${file.length()}"
    }

    private fun AudioTagInfo.hasUsefulTagData(): Boolean =
        listOf(title, artist, album, albumArtist, composer, arranger, lyricist, producer, genre, year, comment, lyrics, ttmlLyrics, songwriters, copyright, language, neteaseKey)
            .any { !it.isNullOrBlank() } ||
            trackNumber != null ||
            discNumber != null ||
            rating != null ||
            durationMs > 0L ||
            customTags.isNotEmpty()

    private fun AudioTagInfo.mergeMissingFieldsFrom(other: AudioTagInfo): AudioTagInfo =
        copy(
            title = title.takeIf { !it.isNullOrBlank() } ?: other.title,
            artist = artist.takeIf { !it.isNullOrBlank() } ?: other.artist,
            album = album.takeIf { !it.isNullOrBlank() } ?: other.album,
            albumArtist = albumArtist.takeIf { !it.isNullOrBlank() } ?: other.albumArtist,
            composer = composer.takeIf { !it.isNullOrBlank() } ?: other.composer,
            arranger = arranger.takeIf { !it.isNullOrBlank() } ?: other.arranger,
            lyricist = lyricist.takeIf { !it.isNullOrBlank() } ?: other.lyricist,
            producer = producer.takeIf { !it.isNullOrBlank() } ?: other.producer,
            language = language.takeIf { !it.isNullOrBlank() } ?: other.language,
            copyright = copyright.takeIf { !it.isNullOrBlank() } ?: other.copyright,
            genre = genre.takeIf { !it.isNullOrBlank() } ?: other.genre,
            year = year.takeIf { !it.isNullOrBlank() } ?: other.year,
            trackNumber = trackNumber ?: other.trackNumber,
            discNumber = discNumber ?: other.discNumber,
            lyrics = lyrics.takeIf { !it.isNullOrBlank() } ?: other.lyrics,
            ttmlLyrics = ttmlLyrics.takeIf { !it.isNullOrBlank() } ?: other.ttmlLyrics,
            songwriters = songwriters.takeIf { !it.isNullOrBlank() } ?: other.songwriters,
            durationMs = durationMs.takeIf { it > 0L } ?: other.durationMs
        )

    private fun isWavFile(path: String): Boolean =
        path.lowercase().let { it.endsWith(".wav") || it.endsWith(".wave") }

    private fun WavMetadata.toAudioTagInfo(): AudioTagInfo =
        AudioTagInfo(
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            composer = composer,
            arranger = arranger,
            lyricist = lyricist,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            discNumber = discNumber,
            durationMs = durationMs
        )

    private fun WavMetadata.toAudioQualityInfo(): AudioQualityInfo =
        AudioQualityInfo(
            mimeType = "audio/wav",
            bitRate = bitRate,
            sampleRate = sampleRate,
            bitDepth = bitDepth,
            channels = channels
        )

    private fun MediaFormat?.getIntOrZero(key: String): Int =
        runCatching { if (this != null && containsKey(key)) getInteger(key) else 0 }.getOrDefault(0)

    companion object {
        private const val TAG = "AudioTagRepository"
    }
}

class LyricoAudioTagReaderWriter(private val context: Context? = null) : AudioTagReader, AudioTagWriter {
    override suspend fun readTags(path: String): AudioTagInfo? =
        EmbeddedTagReader.readTags(path, context)

    override suspend fun readEmbeddedCover(path: String): AudioCoverInfo? =
        EmbeddedArtworkReader.extractCoverArt(path, context)
            ?.takeIf { it.isNotEmpty() }
            ?.let { AudioCoverInfo(bytes = it, mimeType = "") }

    override suspend fun readEmbeddedLyrics(path: String): String? =
        EmbeddedTagReader.readTags(path, context)?.let { tags ->
            tags.ttmlLyrics?.takeIf { it.isNotBlank() } ?: tags.lyrics?.takeIf { it.isNotBlank() }
        }

    override suspend fun writeTags(path: String, tags: AudioTagInfo): Result<Unit> =
        Result.failure(UnsupportedOperationException("Local tag writing is disabled"))
    override suspend fun writeEmbeddedCover(path: String, cover: AudioCoverInfo): Result<Unit> =
        Result.failure(UnsupportedOperationException("Local tag writing is disabled"))
    override suspend fun removeEmbeddedCover(path: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Local tag writing is disabled"))
}

internal fun Map<String, List<String>>.producerTagValue(): String? = firstTagValue(
    "PRODUCER",
    "PRODUCED BY",
    "PRODUCEDBY",
    "TIPL",
    "IPLS",
    "©prd",
    "\u00a9prd"
)

/** Tags already shown as their own song-info rows, plus frames that are not a custom field. */
internal fun Map<String, List<String>>.songInfoCustomRows(): List<Pair<String, String>> =
    entries
        .mapNotNull { (key, values) ->
            val value = values.joinToString("; ") { it.trim() }.trim().trim(';').trim()
            if (value.isBlank() || key.isSongInfoDedicatedTag()) null else key to value
        }
        .sortedBy { it.first.uppercase() }

private fun String.isSongInfoDedicatedTag(): Boolean {
    val normalized = uppercase().filter { it.isLetterOrDigit() }
    if (normalized in SONG_INFO_DEDICATED_TAGS) return true
    return contains("TTML", ignoreCase = true) ||
        startsWith("REPLAYGAIN", ignoreCase = true) ||
        normalized.contains("NETEASE") ||
        normalized.contains("163KEY") ||
        normalized == "APIC" ||
        normalized == "COVERART"
}

private val SONG_INFO_DEDICATED_TAGS = setOf(
    "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "COMPOSER", "LYRICIST",
    "GENRE", "DATE", "YEAR", "TRACK", "TRACKNUMBER", "DISC", "DISCNUMBER",
    "COMMENT", "LYRICS", "RATING",
    "ARRANGER", "ARRANGEDBY", "ARRANGEMENT", "ARRANGE",
    "PRODUCER", "PRODUCEDBY", "TIPL", "IPLS",
    "LANGUAGE", "TLAN",
    "COPYRIGHT", "TCOP", "CPRO"
)

private fun Map<String, List<String>>.firstTagValue(vararg keys: String): String? {
    keys.forEach { requested ->
        val reqNorm = requested.normalizedTagName()
        val entry = entries.firstOrNull { (key, values) ->
            (key.equals(requested, ignoreCase = true) || key.normalizedTagName() == reqNorm) &&
                values.any { it.isNotBlank() }
        }
        val value = entry?.value
            ?.firstOrNull { it.isNotBlank() }
            .cleanTagValue()
        if (!value.isNullOrBlank()) return value
    }
    return null
}

private fun String.normalizedTagName(): String {
    var s = uppercase()
    if (s.startsWith("TXXX/") || s.startsWith("TXXX:") || s.startsWith("TXXX.") || s.startsWith("TXXX ")) {
        s = s.substring(4).trimStart('/', ':', '.', ' ')
    } else if (s.startsWith("TXXX") && s.length > 4) {
        s = s.substring(4)
    } else if (s.startsWith("----:COM.APPLE.ITUNES:")) {
        s = s.removePrefix("----:COM.APPLE.ITUNES:")
    }
    return s.filter { it.isLetterOrDigit() }
}

private fun String.looksLikeTtmlLyrics(): Boolean =
    contains("<tt", ignoreCase = true) && contains("</tt", ignoreCase = true)

private fun String?.cleanTagValue(): String? =
    this?.trim('\uFEFF', '\u0000', ' ', '\t', '\r', '\n')?.takeIf { it.isNotBlank() }

private fun String.extractNeteaseKeyCandidate(): String? {
    val text = cleanTagValue() ?: return null
    val patterns = listOf(
        Regex(
            """(?i)(163\s*key|163key|netease\s*key|neteasecloudmusic|cloudmusic\s*key|music163key|网易云(?:音乐)?)[\s:=：]+(.+)"""
        ),
        Regex("""(?i)(music\.163\.com[^\s]+)""")
    )
    for (pattern in patterns) {
        val value = pattern.find(text)
            ?.groupValues
            ?.lastOrNull()
            ?.cleanTagValue()
        if (!value.isNullOrBlank()) return value
    }
    return null
}
