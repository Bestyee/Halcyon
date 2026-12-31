package com.ella.music.data

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.ella.music.R
import com.ella.music.data.metadata.EmbeddedTagReader
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.data.repository.coverImageFileExtensions
import com.ella.music.data.repository.folderAlbumCoverNames
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject

internal enum class MusicScope(val label: Int) {
    All(R.string.browse_all), Offline(R.string.browse_offline), Server(R.string.browse_server),
    Downloads(R.string.browse_downloads), Phone(R.string.browse_phone)
}

internal const val PHONE_SYSTEM_MIN_DURATION_MS = 15_000L
internal const val PHONE_SYSTEM_MIN_SIZE_BYTES = 100L * 1024L

private val SYSTEM_EXCLUDED_PATH_SEGMENTS = listOf(
    "notifications/",
    "ringtones/",
    "alarms/",
    "recordings/",
    "sound_recorder/",
    "callrecord/",
    "miui/sound_recorder/",
    "android/data/",
    "android/obb/",
    "tencent/micromsg/",
    "android/media/com.tencent.mm/",
    "tencent/mobileqq/",
    "whatsapp/media/whatsapp voice notes/",
    "telegram/telegram audio/",
    "podcasts/",
    "audiobooks/"
)

internal fun isExcludedSystemAudioPath(rawPathOrRelative: String): Boolean {
    val normalized = rawPathOrRelative.trim().replace('\\', '/').lowercase()
    if (normalized.isBlank()) return false
    val withSlash = if (normalized.endsWith('/')) normalized else "$normalized/"
    return SYSTEM_EXCLUDED_PATH_SEGMENTS.any { segment ->
        withSlash.startsWith(segment) || withSlash.contains("/$segment")
    }
}

internal fun shouldIncludeSystemAudio(
    durationMs: Long,
    sizeBytes: Long,
    relativePath: String
): Boolean {
    if (durationMs < PHONE_SYSTEM_MIN_DURATION_MS) return false
    if (sizeBytes in 1 until PHONE_SYSTEM_MIN_SIZE_BYTES) return false
    if (isExcludedSystemAudioPath(relativePath)) return false
    return true
}

internal fun formatPhoneFolderLabel(rawPath: String): String {
    val cleaned = rawPath
        .trim()
        .replace('\\', '/')
        .substringAfter("primary:", rawPath.trim().replace('\\', '/'))
        .removePrefix("/storage/emulated/0/")
        .trim('/')
    if (cleaned.isBlank()) return ""
    return cleaned.split('/').filter { it.isNotBlank() }.takeLast(2).joinToString(" / ")
}

internal fun Song.hasStructuredAlbum(): Boolean = LibraryNormalizer.isUsableAlbumText(album)

internal fun Song.hasStructuredArtist(): Boolean =
    LibraryNormalizer.isUsableArtistText(artist) || LibraryNormalizer.isUsableArtistText(albumArtist)

private val RECORDING_ARTIST_SPLIT_REGEX = Regex("""\s*(?:•|·|/|、|;|；|,|，|&|＆)\s*""")

internal fun Song.normalizedRecordingKey(): Triple<String, List<String>, String> {
    val normalizedTitle = title.trim().lowercase()
    val normalizedArtists = artist
        .split(RECORDING_ARTIST_SPLIT_REGEX)
        .flatMap(::splitArtistNames)
        .map { it.trim().lowercase() }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    val normalizedAlbum = album.trim().lowercase()
    return Triple(normalizedTitle, normalizedArtists, normalizedAlbum)
}

/**
 * Transport-layer lookup mapping a curated Navidrome song's identity to a matched local phone file.
 * Keeps song identity, curated metadata, covers, lyrics, favorites, and scrobbling anchored to
 * Navidrome while letting playback and offline fallbacks read directly from local phone storage.
 */
object PhoneLocalMirror {
    @Volatile
    private var bySongId: Map<Long, Song> = emptyMap()

    @Volatile
    private var byOnlineKey: Map<String, Song> = emptyMap()

    internal fun update(serverTracks: List<Song>, localCopies: Map<Long, Song>) {
        if (localCopies.isEmpty()) {
            bySongId = emptyMap()
            byOnlineKey = emptyMap()
            return
        }
        val idMap = HashMap<Long, Song>(localCopies.size)
        val onlineMap = HashMap<String, Song>(localCopies.size)
        for (track in serverTracks) {
            val copy = localCopies[track.id] ?: continue
            idMap[track.id] = copy
            onlineMirrorKey(track)?.let { onlineMap[it] = copy }
        }
        bySongId = idMap
        byOnlineKey = onlineMap
    }

    fun localCopyOf(song: Song): Song? {
        if (song.path.isContentAudioSource() || song.onlineId.isBlank()) return null
        return bySongId[song.id] ?: onlineMirrorKey(song)?.let(byOnlineKey::get)
    }

    fun localPathFor(song: Song): String? = localCopyOf(song)?.path?.takeIf { it.isNotBlank() }

    private fun onlineMirrorKey(song: Song): String? {
        if (song.onlineSource.isBlank() || song.onlineId.isBlank()) return null
        return "${song.onlineSource}:${song.onlineId}"
    }
}

/**
 * Discovered sibling sidecar URIs for a scanned local audio file (especially Android SAF
 * `content://` trees where `java.io.File` cannot resolve adjacent `.ttml` / `.lrc` or `cover.jpg`).
 */
data class PhoneSidecarUris(
    val ttmlUri: String? = null,
    val lrcUri: String? = null,
    val songCoverUri: String? = null,
    val folderCoverUri: String? = null
) {
    val isEmpty: Boolean
        get() = ttmlUri.isNullOrBlank() &&
            lrcUri.isNullOrBlank() &&
            songCoverUri.isNullOrBlank() &&
            folderCoverUri.isNullOrBlank()
}

object PhoneLocalSidecars {
    @Volatile
    private var byAudioPath: Map<String, PhoneSidecarUris> = emptyMap()

    private val _revisionFlow = MutableStateFlow(0L)
    val revisionFlow: StateFlow<Long> = _revisionFlow.asStateFlow()
    val revision: Long get() = _revisionFlow.value

    internal fun update(entries: Map<String, PhoneSidecarUris>) {
        byAudioPath = if (entries.isEmpty()) emptyMap() else HashMap(entries)
        _revisionFlow.value = _revisionFlow.value + 1L
    }

    fun get(audioPath: String): PhoneSidecarUris? = byAudioPath[audioPath]

    fun lyricUri(audioPath: String, preferTtml: Boolean): String? {
        val sidecars = byAudioPath[audioPath] ?: return null
        return if (preferTtml) sidecars.ttmlUri else sidecars.lrcUri
    }

    fun songCoverUri(audioPath: String): String? = byAudioPath[audioPath]?.songCoverUri

    fun folderCoverUri(audioPath: String): String? = byAudioPath[audioPath]?.folderCoverUri
}

internal fun findFolderAlbumCoverUri(imageFiles: List<Pair<String, String>>): String? {
    if (imageFiles.isEmpty()) return null
    val byStemAndExt = LinkedHashMap<Pair<String, String>, String>()
    imageFiles.forEach { (name, uri) ->
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext !in coverImageFileExtensions) return@forEach
        val stem = name.substringBeforeLast('.', "").lowercase(Locale.ROOT)
        byStemAndExt.putIfAbsent(stem to ext, uri)
    }
    for (candidateName in folderAlbumCoverNames) {
        for (ext in coverImageFileExtensions) {
            byStemAndExt[candidateName to ext]?.let { return it }
        }
    }
    return null
}

internal fun matchDirectorySidecars(
    audioFileName: String,
    lyricFiles: List<Pair<String, String>>,
    imageFiles: List<Pair<String, String>>,
    folderCoverUri: String? = findFolderAlbumCoverUri(imageFiles)
): PhoneSidecarUris {
    val stem = audioFileName.substringBeforeLast('.').ifBlank { audioFileName }

    fun pickLyric(extensions: List<String>): String? {
        val matching = lyricFiles.filter { (name, _) ->
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            ext in extensions
        }.sortedWith(
            compareBy<Pair<String, String>> { (name, _) ->
                extensions.indexOf(name.substringAfterLast('.', "").lowercase(Locale.ROOT))
            }.thenBy { it.first.lowercase(Locale.ROOT) }
        )
        if (matching.isEmpty()) return null
        matching.firstOrNull { (name, _) ->
            name.substringBeforeLast('.').equals(stem, ignoreCase = true)
        }?.let { return it.second }
        return matching.firstOrNull { (name, _) ->
            name.substringBeforeLast('.').contains(stem, ignoreCase = true)
        }?.second
    }

    val songCover = if (imageFiles.isEmpty()) null else {
        val targetKeys = listOf(stem, audioFileName).filter(String::isNotBlank).distinct()
        val sortedImages = imageFiles.filter { (name, _) ->
            name.substringAfterLast('.', "").lowercase(Locale.ROOT) in coverImageFileExtensions
        }.sortedBy { (name, _) ->
            coverImageFileExtensions.indexOf(name.substringAfterLast('.', "").lowercase(Locale.ROOT))
        }
        targetKeys.firstNotNullOfOrNull { key ->
            sortedImages.firstOrNull { (name, _) ->
                name.substringBeforeLast('.').equals(key, ignoreCase = true)
            }?.second
        }
    }

    return PhoneSidecarUris(
        ttmlUri = pickLyric(listOf("ttml")),
        lrcUri = pickLyric(listOf("lrc", "elrc")),
        songCoverUri = songCover,
        folderCoverUri = folderCoverUri
    )
}

internal class MusicCatalog(
    val server: List<Song>,
    val phone: List<Song> = emptyList(),
    val downloaded: Set<Long> = emptySet(),
    val phoneFolders: Map<Long, String> = emptyMap()
) {
    // Only pair unambiguous matches. Different takes and duplicate server entries stay separate.
    val localCopies: Map<Long, Song> = if (phone.isEmpty()) emptyMap() else {
        val local = phone.groupBy { it.normalizedRecordingKey() }
        server.groupBy { it.normalizedRecordingKey() }.mapNotNull { (key, items) ->
            val song = items.singleOrNull() ?: return@mapNotNull null
            val copy = local[key]?.singleOrNull() ?: return@mapNotNull null
            if (key.first.isBlank() || key.second.isEmpty() || key.third.isBlank() ||
                song.duration <= 0 || copy.duration <= 0 ||
                kotlin.math.abs(song.duration - copy.duration) > 1500L
            ) null else song.id to copy
        }.toMap()
    }
    private val serverByLocalId: Map<Long, Song> = if (localCopies.isEmpty()) emptyMap() else buildMap {
        for (track in server) {
            val copy = localCopies[track.id] ?: continue
            put(copy.id, track)
        }
    }
    val pairedKeys: Map<String, String> = if (localCopies.isEmpty()) emptyMap() else buildMap {
        for (track in server) {
            val copy = localCopies[track.id] ?: continue
            val remoteKey = track.playlistIdentityKey()
            val localKey = copy.playlistIdentityKey()
            put(remoteKey, localKey)
            put(localKey, remoteKey)
        }
    }

    private val matchedLocalIds = localCopies.values.mapTo(HashSet()) { it.id }
    val deviceOnly: List<Song> = phone.filterNot { it.id in matchedLocalIds }
    private val deviceOnlyIds = deviceOnly.mapTo(HashSet()) { it.id }
    private val serverIds = server.mapTo(HashSet()) { it.id }
    private val phoneIds = phone.mapTo(HashSet()) { it.id }

    private val saved = server.filter { it.id in downloaded }
    // Navidrome Primary Identity + Strategy 2: paired tracks always retain their curated Navidrome
    // Song identity & metadata; PhoneLocalMirror routes playback to local storage with zero traffic.
    private val all = server + deviceOnly
    private val offlineServer = server.filter { it.id in downloaded || it.id in localCopies }
    private val offline = offlineServer + deviceOnly
    private val phoneTracks = phone.map { serverByLocalId[it.id] ?: it }

    fun local(song: Song): Boolean = song.id in phoneIds || song.id in localCopies
    fun hasLocalMirror(song: Song): Boolean = song.id in localCopies
    fun localMirrorOf(song: Song): Song? = localCopies[song.id]
    fun isDeviceOnly(song: Song): Boolean = song.id in deviceOnlyIds
    fun isServerTrack(song: Song): Boolean = song.id in serverIds || song.onlineId.isNotBlank()
    fun isOfflinePlayable(song: Song): Boolean =
        song.id in downloaded || song.id in localCopies || song.id in deviceOnlyIds || !song.path.isHttpAudioSource()

    fun folderOf(song: Song): String =
        phoneFolders[song.id] ?: localCopies[song.id]?.id?.let(phoneFolders::get).orEmpty()

    fun tracks(scope: MusicScope): List<Song> = when (scope) {
        MusicScope.All -> all
        MusicScope.Offline -> offline
        MusicScope.Downloads -> saved
        MusicScope.Server -> server
        MusicScope.Phone -> phoneTracks
    }

    /**
     * Tradeoff A: Curated structured tracks for Albums & Artists views.
     * When a Navidrome server library exists, All/Offline/Server/Downloads restrict Albums & Artists
     * strictly to Navidrome so heterogeneous device-only files never pollute curated galleries.
     * Only an explicit [MusicScope.Phone] filter (or a phone-only setup with no server tracks)
     * includes structured phone-only tracks.
     */
    fun structuredTracks(scope: MusicScope, forArtists: Boolean): List<Song> {
        val base = when {
            server.isEmpty() -> tracks(scope)
            scope == MusicScope.All -> server
            scope == MusicScope.Offline -> offlineServer
            scope == MusicScope.Downloads -> saved
            scope == MusicScope.Server -> server
            scope == MusicScope.Phone -> phoneTracks
            else -> server
        }
        return if (forArtists) base.filter(Song::hasStructuredArtist) else base.filter(Song::hasStructuredAlbum)
    }

    fun excludedFromStructuredCount(scope: MusicScope, forArtists: Boolean): Int =
        (tracks(scope).size - structuredTracks(scope, forArtists).size).coerceAtLeast(0)
}

internal data class PhoneScan(
    val folders: Set<String>,
    val system: Boolean,
    val active: Boolean = false,
    val songs: List<Song> = emptyList(),
    val folderLabels: Map<Long, String> = emptyMap(),
    val skipped: Int = 0,
    val filtered: Int = 0
)

private const val PHONE_SCAN_CACHE_VERSION = 2
private val ISO_DATE_PREFIX = Regex("""^(\d{4}(?:[-./]\d{1,2}(?:[-./]\d{1,2})?)?)[T\s].*$""")

private data class CachedPhoneTrack(
    val song: Song,
    val folderLabel: String,
    val sidecars: PhoneSidecarUris = PhoneSidecarUris()
)

internal class LibrarySources(
    private val app: Application, private val scope: CoroutineScope, remote: StateFlow<List<Song>>
) {
    private val prefs = app.getSharedPreferences("library_phone", 0)
    private val cacheFile = File(app.filesDir, "phone_scan_cache.json")
    val permission = if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
    private val state = MutableStateFlow(PhoneScan(
        prefs.getStringSet("folders", emptySet()).orEmpty(), prefs.getBoolean("system", false)
    ))
    val scan = state.asStateFlow()
    val catalog = combine(
        remote,
        state.map { it.songs to it.folderLabels }.distinctUntilChanged(),
        RemoteAudioCache.revision
    ) { songs, (phone, folderLabels), _ ->
        MusicCatalog(
            server = songs,
            phone = phone,
            downloaded = songs.filter(RemoteAudioCache::isDownloaded).map(Song::id).toSet(),
            phoneFolders = folderLabels
        ).also { built ->
            PhoneLocalMirror.update(built.server, built.localCopies)
        }
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, MusicCatalog(remote.value))

    private var job: Job? = null
    init { refresh() }

    fun add(uri: Uri): Boolean = useFolders(state.value.folders + uri.toString(), setOf(uri.toString()))

    fun useFolders(folders: Set<String>, requested: Set<String> = folders): Boolean = runCatching {
        val granted = app.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri.toString() }
        for (folder in requested - granted.toSet()) {
            app.contentResolver.takePersistableUriPermission(Uri.parse(folder), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        refresh(folders, false)
    }.isSuccess

    fun remove(folder: String) {
        refresh(state.value.folders - folder, state.value.system)
    }

    fun refresh(folders: Set<String> = state.value.folders, system: Boolean = state.value.system) {
        job?.cancel()
        prefs.edit().putStringSet("folders", folders).putBoolean("system", system).apply()
        state.value = PhoneScan(
            folders = folders,
            system = system,
            active = true,
            songs = state.value.songs,
            folderLabels = state.value.folderLabels
        )
        job = scope.launch(Dispatchers.IO) {
            var skipped = 0
            var filtered = 0
            val songs = linkedMapOf<String, Song>()
            val folderLabels = linkedMapOf<Long, String>()
            val sidecarsByPath = linkedMapOf<String, PhoneSidecarUris>()
            val cachedByPath = if (system || folders.isNotEmpty()) loadPhoneCache() else emptyMap()
            if (cachedByPath.isNotEmpty()) {
                val cachedSidecars = buildMap {
                    cachedByPath.forEach { (path, entry) ->
                        if (!entry.sidecars.isEmpty) put(path, entry.sidecars)
                    }
                }
                if (cachedSidecars.isNotEmpty()) PhoneLocalSidecars.update(cachedSidecars)
            }
            val nextCache = linkedMapOf<String, CachedPhoneTrack>()

            fun read(
                uri: Uri,
                name: String,
                size: Long,
                modified: Long,
                folderLabel: String,
                enforceSystemFilter: Boolean,
                rawFilterPath: String = "",
                liveSidecars: PhoneSidecarUris? = null
            ) {
                ensureActive()
                val path = uri.toString()
                if (path in songs) return
                val cached = cachedByPath[path]
                if (cached != null && size > 0L && cached.song.fileSize == size && cached.song.dateModified == modified) {
                    if (enforceSystemFilter && !shouldIncludeSystemAudio(cached.song.duration, size, rawFilterPath)) {
                        filtered++
                        return
                    }
                    val resolvedFolder = folderLabel.ifBlank { cached.folderLabel }
                    val resolvedSidecars = liveSidecars ?: cached.sidecars
                    songs[path] = cached.song
                    if (resolvedFolder.isNotBlank()) folderLabels[cached.song.id] = resolvedFolder
                    if (!resolvedSidecars.isEmpty) sidecarsByPath[path] = resolvedSidecars
                    nextCache[path] = CachedPhoneTrack(cached.song, resolvedFolder, resolvedSidecars)
                    return
                }
                try {
                    val embeddedTags = EmbeddedTagReader.readTags(path, app)
                    val reader = MediaMetadataRetriever()
                    try {
                        reader.setDataSource(app, uri)
                        fun tag(key: Int) = reader.extractMetadata(key).orEmpty().trim()
                        fun number(key: Int) = tag(key).substringBefore('/').toIntOrNull() ?: 0
                        val mmrDuration = tag(MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull() ?: 0L
                        val duration = mmrDuration.takeIf { it > 0L } ?: embeddedTags?.durationMs ?: 0L
                        if (duration <= 0L || tag(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes") return
                        if (enforceSystemFilter && !shouldIncludeSystemAudio(duration, size, rawFilterPath)) {
                            filtered++
                            return
                        }
                        val mmrYear = LibraryNormalizer.cleanedTagText(tag(MediaMetadataRetriever.METADATA_KEY_YEAR))
                            .ifBlank { LibraryNormalizer.cleanedTagText(tag(MediaMetadataRetriever.METADATA_KEY_DATE)) }
                            .let { raw -> ISO_DATE_PREFIX.matchEntire(raw)?.groupValues?.get(1) ?: raw }
                        val resolvedTitle = LibraryNormalizer.cleanedTagText(embeddedTags?.title)
                            .ifBlank { LibraryNormalizer.cleanedTagText(tag(MediaMetadataRetriever.METADATA_KEY_TITLE)) }
                            .ifBlank { name.substringBeforeLast('.') }
                        val resolvedArtist = LibraryNormalizer.cleanedArtistText(embeddedTags?.artist)
                            .ifBlank { LibraryNormalizer.cleanedArtistText(tag(MediaMetadataRetriever.METADATA_KEY_ARTIST)) }
                        val resolvedAlbum = LibraryNormalizer.cleanedAlbumText(embeddedTags?.album)
                            .ifBlank { LibraryNormalizer.cleanedAlbumText(tag(MediaMetadataRetriever.METADATA_KEY_ALBUM)) }
                        val resolvedAlbumArtist = LibraryNormalizer.cleanedArtistText(embeddedTags?.albumArtist)
                            .ifBlank { LibraryNormalizer.cleanedArtistText(tag(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)) }
                        val resolvedGenre = LibraryNormalizer.cleanedTagText(embeddedTags?.genre)
                            .ifBlank { LibraryNormalizer.cleanedTagText(tag(MediaMetadataRetriever.METADATA_KEY_GENRE)) }
                        val resolvedYear = LibraryNormalizer.cleanedTagText(embeddedTags?.year)
                            .ifBlank { mmrYear }
                        val resolvedComposer = LibraryNormalizer.cleanedTagText(embeddedTags?.composer)
                            .ifBlank { LibraryNormalizer.cleanedTagText(tag(MediaMetadataRetriever.METADATA_KEY_COMPOSER)) }
                        val resolvedArranger = LibraryNormalizer.cleanedTagText(embeddedTags?.arranger)
                        val resolvedLyricist = LibraryNormalizer.cleanedTagText(embeddedTags?.lyricist)
                        val resolvedProducer = LibraryNormalizer.cleanedTagText(embeddedTags?.producer)
                        val resolvedCustomTags = embeddedTags?.customTags?.libraryCustomTags().orEmpty()
                        val id = UUID.nameUUIDFromBytes(path.toByteArray()).mostSignificantBits or Long.MIN_VALUE
                        val song = Song(
                            id = id,
                            title = resolvedTitle,
                            artist = resolvedArtist,
                            album = resolvedAlbum,
                            albumId = id,
                            duration = duration,
                            path = path,
                            fileName = name,
                            fileSize = size,
                            mimeType = tag(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                            dateAdded = modified,
                            dateModified = modified,
                            trackNumber = embeddedTags?.trackNumber?.takeIf { it > 0 }
                                ?: number(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER),
                            discNumber = embeddedTags?.discNumber?.takeIf { it > 0 }
                                ?: number(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER),
                            albumArtist = resolvedAlbumArtist,
                            genre = resolvedGenre,
                            year = resolvedYear,
                            composer = resolvedComposer,
                            arranger = resolvedArranger,
                            lyricist = resolvedLyricist,
                            producer = resolvedProducer,
                            customTags = resolvedCustomTags,
                            customTagsLoaded = embeddedTags != null
                        )
                        val resolvedSidecars = liveSidecars ?: PhoneSidecarUris()
                        songs[path] = song
                        if (folderLabel.isNotBlank()) folderLabels[id] = folderLabel
                        if (!resolvedSidecars.isEmpty) sidecarsByPath[path] = resolvedSidecars
                        nextCache[path] = CachedPhoneTrack(song, folderLabel, resolvedSidecars)
                    } finally { reader.release() }
                } catch (_: Exception) { skipped++ }
            }
            try {
                if (system) {
                    if (app.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                        skipped++
                    } else {
                        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Audio.Media.RELATIVE_PATH
                        } else {
                            MediaStore.Audio.Media.DATA
                        }
                        val projection = arrayOf(
                            MediaStore.Audio.Media._ID,
                            MediaStore.Audio.Media.DISPLAY_NAME,
                            MediaStore.Audio.Media.SIZE,
                            MediaStore.Audio.Media.DATE_MODIFIED,
                            MediaStore.Audio.Media.DURATION,
                            pathCol
                        )
                        app.contentResolver.query(uri, projection, "is_music != 0", null, null)?.use { rows ->
                            while (rows.moveToNext()) {
                                val rowId = rows.getLong(0)
                                val displayName = rows.getString(1).orEmpty()
                                val size = rows.getLong(2)
                                val modified = rows.getLong(3)
                                val reportedDuration = rows.getLong(4)
                                val rawPath = rows.getString(5).orEmpty()
                                val filterPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    rawPath
                                } else {
                                    rawPath.substringBeforeLast('/', "")
                                }
                                if (isExcludedSystemAudioPath(filterPath) ||
                                    (reportedDuration > 0L && reportedDuration < PHONE_SYSTEM_MIN_DURATION_MS) ||
                                    (size in 1 until PHONE_SYSTEM_MIN_SIZE_BYTES)
                                ) {
                                    filtered++
                                    continue
                                }
                                read(
                                    uri = android.content.ContentUris.withAppendedId(uri, rowId),
                                    name = displayName,
                                    size = size,
                                    modified = modified,
                                    folderLabel = formatPhoneFolderLabel(filterPath),
                                    enforceSystemFilter = true,
                                    rawFilterPath = filterPath
                                )
                            }
                        }
                    }
                } else {
                    val pending = ArrayDeque<Pair<DocumentFile, String>>()
                    folders.forEach { folder ->
                        val parsed = Uri.parse(folder)
                        val rootLabel = formatPhoneFolderLabel(parsed.lastPathSegment.orEmpty())
                        DocumentFile.fromTreeUri(app, parsed)?.let { dir ->
                            pending.add(dir to (rootLabel.ifBlank { dir.name.orEmpty() }))
                        }
                    }
                    val visited = hashSetOf<Uri>()
                    while (pending.isNotEmpty()) {
                        ensureActive()
                        val (dir, dirLabel) = pending.removeFirst()
                        if (!visited.add(dir.uri)) continue
                        if (!dir.canRead()) { skipped++; continue }
                        val children = dir.listFiles()
                        val audioEntries = mutableListOf<Pair<DocumentFile, String>>()
                        val lyricFiles = mutableListOf<Pair<String, String>>()
                        val imageFiles = mutableListOf<Pair<String, String>>()
                        children.forEach { file ->
                            ensureActive()
                            val name = file.name.orEmpty()
                            if (file.isDirectory) {
                                val childLabel = formatPhoneFolderLabel(
                                    if (dirLabel.isBlank()) name else "$dirLabel/$name"
                                )
                                pending.add(file to childLabel)
                            } else {
                                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                                when {
                                    file.type?.startsWith("audio/") == true || ext in audioExtensions -> {
                                        audioEntries.add(file to name)
                                    }
                                    ext in lyricExtensions -> {
                                        lyricFiles.add(name to file.uri.toString())
                                    }
                                    ext in coverImageFileExtensions -> {
                                        imageFiles.add(name to file.uri.toString())
                                    }
                                }
                            }
                        }
                        val folderCoverUri = findFolderAlbumCoverUri(imageFiles)
                        audioEntries.forEach { (file, name) ->
                            ensureActive()
                            val sidecars = matchDirectorySidecars(
                                audioFileName = name,
                                lyricFiles = lyricFiles,
                                imageFiles = imageFiles,
                                folderCoverUri = folderCoverUri
                            )
                            read(
                                uri = file.uri,
                                name = name,
                                size = file.length(),
                                modified = file.lastModified() / 1000L,
                                folderLabel = dirLabel,
                                enforceSystemFilter = false,
                                liveSidecars = sidecars
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { skipped++ }
            PhoneLocalSidecars.update(sidecarsByPath)
            savePhoneCache(nextCache)
            withContext(Dispatchers.Main.immediate) {
                state.value = PhoneScan(
                    folders = folders,
                    system = system,
                    songs = songs.values.toList(),
                    folderLabels = folderLabels,
                    skipped = skipped,
                    filtered = filtered
                )
            }
        }
    }

    private fun loadPhoneCache(): Map<String, CachedPhoneTrack> {
        if (!cacheFile.exists()) return emptyMap()
        return runCatching {
            val array = JSONArray(cacheFile.readText())
            buildMap(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    if (obj.optInt("v", 1) != PHONE_SCAN_CACHE_VERSION) continue
                    val path = obj.optString("path")
                    if (path.isBlank()) continue
                    val id = obj.optLong("id")
                    val customTags = obj.optJSONObject("customTags")?.let { customObj ->
                        buildMap {
                            val keys = customObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val arr = customObj.optJSONArray(k) ?: continue
                                val vals = List(arr.length()) { idx -> arr.optString(idx) }.filter(String::isNotBlank)
                                if (vals.isNotEmpty()) put(k, vals)
                            }
                        }
                    }.orEmpty()
                    val song = Song(
                        id = id,
                        title = obj.optString("title"),
                        artist = obj.optString("artist"),
                        album = obj.optString("album"),
                        albumId = id,
                        duration = obj.optLong("duration"),
                        path = path,
                        fileName = obj.optString("fileName"),
                        fileSize = obj.optLong("fileSize"),
                        mimeType = obj.optString("mimeType"),
                        dateAdded = obj.optLong("dateModified"),
                        dateModified = obj.optLong("dateModified"),
                        trackNumber = obj.optInt("trackNumber"),
                        discNumber = obj.optInt("discNumber"),
                        albumArtist = obj.optString("albumArtist"),
                        genre = obj.optString("genre"),
                        year = obj.optString("year"),
                        composer = obj.optString("composer"),
                        arranger = obj.optString("arranger"),
                        lyricist = obj.optString("lyricist"),
                        producer = obj.optString("producer"),
                        customTags = customTags,
                        customTagsLoaded = obj.optBoolean("customTagsLoaded", false)
                    )
                    val sidecars = PhoneSidecarUris(
                        ttmlUri = obj.optString("ttmlUri").takeIf(String::isNotBlank),
                        lrcUri = obj.optString("lrcUri").takeIf(String::isNotBlank),
                        songCoverUri = obj.optString("songCoverUri").takeIf(String::isNotBlank),
                        folderCoverUri = obj.optString("folderCoverUri").takeIf(String::isNotBlank)
                    )
                    put(path, CachedPhoneTrack(song, obj.optString("folderLabel"), sidecars))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun savePhoneCache(entries: Map<String, CachedPhoneTrack>) {
        try {
            if (entries.isEmpty()) {
                if (cacheFile.exists()) cacheFile.delete()
                return
            }
            val array = JSONArray()
            entries.values.forEach { (s, folderLabel, sidecars) ->
                val obj = JSONObject()
                    .put("v", PHONE_SCAN_CACHE_VERSION)
                    .put("path", s.path)
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("artist", s.artist)
                    .put("album", s.album)
                    .put("duration", s.duration)
                    .put("fileName", s.fileName)
                    .put("fileSize", s.fileSize)
                    .put("mimeType", s.mimeType)
                    .put("dateModified", s.dateModified)
                    .put("trackNumber", s.trackNumber)
                    .put("discNumber", s.discNumber)
                    .put("albumArtist", s.albumArtist)
                    .put("genre", s.genre)
                    .put("year", s.year)
                    .put("composer", s.composer)
                    .put("arranger", s.arranger)
                    .put("lyricist", s.lyricist)
                    .put("producer", s.producer)
                    .put("customTagsLoaded", s.customTagsLoaded)
                    .put("folderLabel", folderLabel)
                if (s.customTags.isNotEmpty()) {
                    val customObj = JSONObject()
                    s.customTags.forEach { (k, values) ->
                        customObj.put(k, JSONArray(values))
                    }
                    obj.put("customTags", customObj)
                }
                sidecars.ttmlUri?.let { obj.put("ttmlUri", it) }
                sidecars.lrcUri?.let { obj.put("lrcUri", it) }
                sidecars.songCoverUri?.let { obj.put("songCoverUri", it) }
                sidecars.folderCoverUri?.let { obj.put("folderCoverUri", it) }
                array.put(obj)
            }
            cacheFile.writeText(array.toString())
        } catch (_: Exception) {
            // Cache write is best-effort; next scan can rebuild it.
        }
    }
}

private val audioExtensions = setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "alac", "ape", "wma", "aiff")
private val lyricExtensions = setOf("ttml", "lrc", "elrc")
