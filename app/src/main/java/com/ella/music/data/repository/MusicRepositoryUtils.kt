package com.ella.music.data.repository

import android.media.MediaFormat
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.SettingsManager
import com.ella.music.data.dolbyAtmosVariant
import com.ella.music.data.isContentAudioSource
import com.ella.music.data.isHttpAudioSource
import com.ella.music.data.model.Song
import com.ella.music.data.metadata.AudioTagInfo
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

internal fun String.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

internal fun Song.metadataCachePrefix(): String {
    val source = when {
        path.isNotBlank() -> "path:$path"
        onlineSource.isNotBlank() || onlineId.isNotBlank() -> "online:$onlineSource:$onlineId:$path"
        else -> "media:$id:$title:$artist:$album:$duration"
    }
    return source.sha256()
}

internal fun Song.metadataCacheKey(): String =
    "${metadataCachePrefix()}:$dateModified:$fileSize"

internal fun Song.coverCacheKey(): String {
    val source = when {
        path.isNotBlank() -> path
        onlineSource.isNotBlank() || onlineId.isNotBlank() -> "$onlineSource:$onlineId"
        else -> "$id:$title:$artist:$album"
    }
    return source.sha256()
}

internal fun Song.coverDataCacheKey(): String =
    "${coverCacheKey()}:$dateModified:$fileSize"

internal fun Song.searchSnapshotKey(): String =
    "${id}|${path.sha256()}"

internal fun Song.isWebDavRemoteSong(): Boolean = false

internal fun Song.isFileLibraryRemoteSong(): Boolean = false

internal fun Song.webDavCacheExtension(): String =
    fileName.substringAfterLast('.', path.substringBefore('?').substringBefore('#').substringAfterLast('.', "audio"))
        .ifBlank { "audio" }

internal fun Song.isLikelyFlacAudio(): Boolean =
    webDavCacheExtension().equals("flac", ignoreCase = true) ||
        mimeType.contains("flac", ignoreCase = true)

/**
 * Formats for which a head/tail WebDAV cache can be handed to TagLib. Formats whose metadata
 * needs a different layout (for example block-addressed files) are deliberately excluded: a
 * sparse file with a zero-filled middle can make their native parsers seek into fabricated data
 * and was a plausible source of the intermittent WebDAV crashes. FLAC has its own contiguous-
 * prefix validation path.
 */
internal fun Song.supportsSparseWebDavMetadataWindow(): Boolean =
    webDavCacheExtension().lowercase() in setOf(
        "mp3", "mp2", "aac", "ogg", "oga", "opus", "spx",
        "m4a", "m4b", "m4r", "m4p", "mp4", "wma", "asf"
    )

internal fun Song.webDavFullCacheFile(cacheDir: File): File =
    File(cacheDir, "${path.sha256()}.${webDavCacheExtension()}")

internal fun Song.webDavHeaderCacheFile(cacheDir: File): File =
    File(cacheDir, "${path.sha256()}.${webDavCacheExtension()}")

internal fun Song.effectiveLocalPathForMetadataBlocking(
    settingsManager: SettingsManager,
    httpClient: OkHttpClient,
    remoteAudioCacheDir: File,
    remoteMetadataHeaderCacheDir: File,
    allowFullDownload: Boolean = false
): String {
    if (path.isContentAudioSource()) return path
    RemoteAudioCache.localFileIfCached(this)?.let { return it.absolutePath }
    com.ella.music.data.PhoneLocalMirror.localPathFor(this)?.let { return it }
    if (!path.isHttpAudioSource()) return path
    val fullCache = webDavFullCacheFile(remoteAudioCacheDir)
    if (fullCache.exists() && fullCache.length() > 0L) return fullCache.absolutePath
    if (!allowFullDownload) return path
    return runCatching {
        downloadHttpToFile(path, httpClient, fullCache)?.absolutePath ?: path
    }.getOrElse {
        android.util.Log.w("MusicRepo", "Failed to cache remote metadata file for $path", it)
        path
    }
}

internal fun Song.hasUsableWebDavMetadataCache(
    remoteAudioCacheDir: File,
    remoteMetadataHeaderCacheDir: File
): Boolean = false

private fun downloadHttpToFile(
    url: String,
    httpClient: OkHttpClient,
    target: File,
    maxBytes: Long? = null
): File? {
    return runCatching {
        val request = Request.Builder()
            .url(url)
            .get()
            .apply {
                maxBytes?.let { header("Range", "bytes=0-${it.coerceAtLeast(16 * 1024L) - 1}") }
            }
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (response.code !in 200..399) return@use null
            val body = response.body ?: return@use null
            target.parentFile?.mkdirs()
            target.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var remaining = maxBytes
                    while (true) {
                        val limit = remaining?.coerceAtMost(buffer.size.toLong())?.toInt() ?: buffer.size
                        if (limit <= 0) break
                        val read = input.read(buffer, 0, limit)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        remaining = remaining?.minus(read)
                    }
                }
            }
            if (target.length() > 0L) target else null
        }
    }.getOrElse {
        android.util.Log.w("MusicRepo", "Failed to cache HTTP metadata header for ${url.take(96)}", it)
        target.delete()
        null
    }
}

internal fun AudioTagInfo.embeddedLyricsContent(preferTtml: Boolean): String? {
    if (preferTtml) {
        ttmlLyrics?.takeIf { it.isNotBlank() && it.looksLikeTtmlLyrics() }?.let { return it }
        val names = listOf(
            "TTML LYRICS", "TTML LYRIC", "TTMLLYRICS", "TTMLLYRIC", "TTML",
            "SYNCEDLYRICS", "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS",
            "USLT", "SYLT", "LYRIC", "LYR",
            // iTunes / M4A extended lyric tags
            "----:com.apple.iTunes:Lyrics", "ITUNESLYRICS"
        )
        names.forEach { target ->
            customTags.firstMatchingTagValue(target)?.takeIf { it.looksLikeTtmlLyrics() }?.let { return it }
        }
        customTags.entries.forEach { (key, values) ->
            if (key.isLyricLikeTagKey()) {
                values.firstOrNull { it.isNotBlank() && it.looksLikeTtmlLyrics() }?.let { return it }
            }
        }
        return lyrics?.takeIf { it.isNotBlank() && it.looksLikeTtmlLyrics() }
    } else {
        lyrics?.takeIf { it.isNotBlank() && !it.looksLikeTtmlLyrics() }?.let { return it }
        val names = listOf(
            "SYNCEDLYRICS", "SYLT", "LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS",
            "USLT", "LYRIC", "LYR",
            // iTunes / M4A extended lyric tags
            "----:com.apple.iTunes:Lyrics", "ITUNESLYRICS"
        )
        names.forEach { target ->
            customTags.firstMatchingTagValue(target)?.takeIf { !it.looksLikeTtmlLyrics() }?.let { return it }
        }
        customTags.entries.forEach { (key, values) ->
            if (key.isLyricLikeTagKey()) {
                values.firstOrNull { it.isNotBlank() && !it.looksLikeTtmlLyrics() }?.let { return it }
            }
        }
        return null
    }
}

private fun String.isLyricLikeTagKey(): Boolean {
    val upper = trim().uppercase()
    return upper.startsWith("LYRICS:") ||
        upper.startsWith("UNSYNCEDLYRICS:") ||
        upper.startsWith("SYNCEDLYRICS:") ||
        upper.startsWith("USLT:")
}

internal fun Map<String, List<String>>.firstMatchingTagValue(target: String): String? {
    val normalizedTarget = target.normalizedTagName()
    return entries.firstOrNull { (key, values) ->
        key.normalizedTagName() == normalizedTarget && values.any { it.isNotBlank() }
    }?.value?.firstOrNull { it.isNotBlank() }
}

internal fun String.normalizedTagName(): String {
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

internal fun String.looksLikeTtmlLyrics(): Boolean =
    contains("<tt", ignoreCase = true) && contains("</tt", ignoreCase = true)

internal fun findExternalLyricContentByFormat(songPath: String, preferTtml: Boolean): String? {
    val extensions = if (preferTtml) listOf("ttml") else listOf("lrc", "elrc")
    val baseName = songPath.substringBeforeLast('.')
    extensions.forEach { ext ->
        readTextIfExists("$baseName.$ext")?.let { return it }
    }
    val parentDir = File(songPath).parentFile ?: return null
    val songName = File(songPath).nameWithoutExtension
    return runCatching {
        parentDir.listFiles()
            ?.filter { file -> extensions.any { file.extension.equals(it, ignoreCase = true) } }
            ?.sortedWith(compareBy<File> { extensions.indexOf(it.extension.lowercase()) }.thenBy { it.name })
            ?.firstOrNull { it.nameWithoutExtension.contains(songName, ignoreCase = true) }
            ?.let { readTextIfExists(it.absolutePath) }
    }.getOrNull()
}

internal fun decodeLyricBytes(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    // UTF-8 BOM
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    // UTF-16LE BOM
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    // UTF-16BE BOM
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }
    val strictUtf8 = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes))
            .toString()
    }.getOrNull()
    if (strictUtf8 != null) return strictUtf8
    return runCatching {
        String(bytes, java.nio.charset.Charset.forName("GB18030"))
    }.getOrElse {
        String(bytes, Charsets.UTF_8)
    }
}

internal fun readTextIfExists(path: String): String? =
    runCatching {
        val file = File(path)
        if (!file.exists()) return null
        decodeLyricBytes(file.readBytes())
    }.getOrNull()

internal fun String?.usableTagText(): String =
    LibraryNormalizer.cleanedTagText(this)

internal fun String?.usableArtistText(): String =
    LibraryNormalizer.cleanedArtistText(this)

internal fun String?.usableAlbumText(): String =
    LibraryNormalizer.cleanedAlbumText(this)

internal fun String?.isUsableTagText(): Boolean =
    usableTagText().isNotBlank()

internal fun String?.isUsableArtistText(): Boolean =
    usableArtistText().isNotBlank()

internal fun String?.isUsableAlbumText(): Boolean =
    usableAlbumText().isNotBlank()

internal fun String.looksLikeLastFolderName(path: String): Boolean =
    LibraryNormalizer.looksLikeLastFolderName(this, path)

internal fun AudioTagInfo.toSongTagInfo(): com.ella.music.data.model.SongTagInfo =
    com.ella.music.data.model.SongTagInfo(
        title = title.orEmpty(),
        artist = artist.orEmpty(),
        album = album.orEmpty(),
        albumArtist = albumArtist.orEmpty(),
        genre = genre.orEmpty(),
        year = year.orEmpty(),
        composer = composer.orEmpty(),
        arranger = arranger.orEmpty(),
        lyricist = lyricist.orEmpty(),
        producer = producer.orEmpty(),
        language = language.orEmpty(),
        track = trackNumber?.toString().orEmpty(),
        comment = comment.orEmpty(),
        copyright = copyright.orEmpty(),
        neteaseKey = neteaseKey.orEmpty(),
        lyrics = lyrics.orEmpty(),
        ttmlLyrics = ttmlLyrics.orEmpty().ifBlank { customTags.firstMatchingTagValue("TTMLLYRIC") ?: "" },
        songwriters = songwriters.orEmpty().ifBlank { customTags.firstMatchingTagValue("SONGWRITERS") ?: customTags.firstMatchingTagValue("SONGWRITER").orEmpty() },
        rating = rating.normalizeTagRatingToStars(),
        customTagText = customTags.flattenForSearch(),
        customTags = customTags,
        durationMs = durationMs
    )

internal fun Map<String, List<String>>.flattenForSearch(): String =
    entries.asSequence()
        .filterNot { (key, _) -> key.isIgnoredSearchTagKey() }
        .flatMap { (key, values) ->
            sequence {
                yield(key)
                values.forEach { value ->
                    val text = value.trim()
                    if (text.isNotBlank()) yield(text)
                }
            }
        }
        .distinct()
        .take(80)
        .joinToString(" ")

internal fun Int?.normalizeTagRatingToStars(): Int {
    val raw = this ?: return 0
    return when {
        raw <= 0 -> 0
        raw <= 5 -> raw
        raw <= 100 -> kotlin.math.round(raw / 20f).toInt()
        raw <= 255 -> kotlin.math.round(raw / 255f * 5f).toInt()
        else -> 0
    }.coerceIn(0, 5)
}

internal fun String.isIgnoredSearchTagKey(): Boolean {
    val normalized = trim().lowercase()
    return normalized in setOf(
        "apic", "covr", "picture", "metadata_block_picture",
        "unsyncedlyrics", "uslt", "lyrics", "lyric", "syncedlyrics",
        "replaygain_track_gain", "replaygain_track_peak",
        "replaygain_album_gain", "replaygain_album_peak",
        "replaygain_reference_loudness"
    )
}

internal fun String.normalizedLocalFolderPath(): String? {
    val normalized = trim().replace('\\', '/').trimEnd('/').lowercase()
    return normalized.takeIf { it.isNotBlank() }
}

internal fun String.isAllowedByLocalFolderFilters(
    includeFolders: List<String>,
    excludeFolders: List<String>
): Boolean {
    val normalizedPath = replace('\\', '/').lowercase()
    val included = includeFolders.isEmpty() || includeFolders.any { folder ->
        normalizedPath == folder || normalizedPath.startsWith("$folder/")
    }
    if (!included) return false
    return excludeFolders.none { folder ->
        normalizedPath == folder || normalizedPath.startsWith("$folder/")
    }
}

internal fun Song.audioFormatLabel(
    mime: String?,
    bitRate: Int = 0,
    sampleRate: Int = 0,
    bitDepth: Int = 0,
    channels: Int = 0,
    estimatedBitRate: Int = 0
): String {
    val declaredSource = listOf(mime, mimeType)
        .mapNotNull { it?.takeIf(String::isNotBlank) }
        .joinToString(" ")
        .lowercase()
    val fallbackName = path.substringBefore('?').substringBefore('#').substringAfterLast('/')
    val fileNameSource = fileName.ifBlank { fallbackName }.lowercase()
    val extensionSource = fileName.takeIf { it.substringAfterLast('.', "").isNotBlank() } ?: fallbackName
    val extension = extensionSource.substringAfterLast('.', "").lowercase()
    val hintSource = listOf(declaredSource, fileNameSource)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val effectiveBitRate = bitRate.takeIf { it > 0 } ?: estimatedBitRate
    val isM4aContainer = extension == "m4a" || extension == "mp4" ||
        "audio/mp4" in declaredSource ||
        "audio/x-m4a" in declaredSource ||
        "mp4a" in declaredSource
    val losslessM4a = isM4aContainer && (
        bitDepth >= 16 ||
            (sampleRate >= 44_100 && effectiveBitRate >= 450_000 && (channels == 0 || channels <= 2)) ||
            (sampleRate >= 44_100 && effectiveBitRate >= 850_000)
        )
    return when {
        "flac" in hintSource || extension == "flac" -> "FLAC"
        "wav" in hintSource || extension == "wav" -> "WAV"
        "eac3" in hintSource || "e-ac-3" in hintSource || "ec-3" in hintSource || extension == "ec3" || extension == "eac3" -> "EC3"
        "ac4" in hintSource || "ac-4" in hintSource || extension == "ac4" -> when (dolbyAtmosVariant(hintSource)) {
            "A-JOC" -> "AC4 A-JOC"
            "Immersive Stereo" -> "AC4 Immersive Stereo"
            else -> "AC4"
        }
        "ac3" in hintSource || "ac-3" in hintSource || extension == "ac3" -> "AC3"
        "alac" in hintSource || "apple lossless" in hintSource || losslessM4a -> "ALAC"
        "mpeg" in declaredSource || "mp3" in declaredSource || extension == "mp3" -> "MP3"
        "aac" in hintSource || extension == "aac" -> "AAC"
        extension == "m4a" -> "AAC"
        "mp4" in hintSource || extension == "mp4" -> "M4A"
        "ogg" in hintSource || extension == "ogg" -> "OGG"
        "opus" in hintSource || extension == "opus" -> "OPUS"
        extension.isNotBlank() -> extension.uppercase()
        else -> "Audio"
    }
}

internal fun MediaFormat.getIntOrZero(key: String): Int {
    return if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0
}

internal fun String.webDavSafeLogUrl(): String =
    runCatching {
        val uri = java.net.URI(this)
        if (uri.userInfo == null) this
        else java.net.URI(uri.scheme, "***", uri.host, uri.port, uri.path, uri.query, uri.fragment).toString()
    }.getOrDefault(this)

internal fun <K, V> java.util.concurrent.ConcurrentHashMap<K, V>.removeKeysMatching(predicate: (K) -> Boolean) {
    keys.toList().forEach { key ->
        if (predicate(key)) remove(key)
    }
}
