package com.ella.music.data.remote

import android.content.Context
import com.ella.music.R
import com.ella.music.data.AppNetworkLoggingInterceptor
import com.ella.music.data.allowUserConfiguredCleartext
import com.ella.music.data.requireRemoteServerUrl
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.LyricWord
import com.ella.music.data.model.Song
import com.ella.music.data.model.shiftedBy
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

data class SubsonicPlaylistSnapshot(
    val id: String,
    val name: String,
    val songs: List<Song>,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class SubsonicLibraryCollections(
    val favoriteSongs: List<Song>,
    val playlists: List<SubsonicPlaylistSnapshot>
)

class NavidromeService(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(24, TimeUnit.SECONDS)
        .addInterceptor(AppNetworkLoggingInterceptor("NavidromeNetwork"))
        .allowUserConfiguredCleartext()
        .build()

    suspend fun test(config: RemoteMusicSourceConfig) = withContext(Dispatchers.IO) {
        request(config, "ping")
    }

    suspend fun search(keyword: String, config: RemoteMusicSourceConfig): List<RemoteOnlineSong> = withContext(Dispatchers.IO) {
        val root = request(config, "search3", mapOf("query" to keyword.trim(), "songCount" to "50"))
        val songs = root.optJSONObject("subsonic-response")
            ?.optJSONObject("searchResult3")
            ?.optJSONArray("song")
            ?: return@withContext emptyList()
        List(songs.length()) { index -> songFromJson(songs.getJSONObject(index), config) }
            .filter { it.remoteId.isNotBlank() }
    }

    suspend fun listSongs(
        config: RemoteMusicSourceConfig,
        limit: Int = Int.MAX_VALUE,
        onPage: ((List<RemoteOnlineSong>) -> Unit)? = null
    ): List<RemoteOnlineSong> = withContext(Dispatchers.IO) {
        val targetCount = normalizeRemoteFetchLimit(limit)
        val songs = mutableListOf<RemoteOnlineSong>()
        val seenSongIds = LinkedHashSet<String>()
        var songOffset = 0
        var searchMayBeTruncated = false

        // Enumerate the whole library by paging songs directly via search3 with an empty query
        // (Navidrome/Subsonic normally returns all songs, 500 per page).
        while (songs.size < targetCount) {
            val pageSize = if (targetCount == Int.MAX_VALUE) {
                REMOTE_LIBRARY_PAGE_SIZE
            } else {
                minOf(REMOTE_LIBRARY_PAGE_SIZE, targetCount - songs.size).coerceAtLeast(1)
            }
            val page = fetchAllSongsPageResult(config, songOffset, pageSize)
            if (page.rawCount == 0) {
                searchMayBeTruncated = songOffset > 0 && songs.size >= REMOTE_LIBRARY_PAGE_SIZE
                break
            }

            val beforeCount = songs.size
            for (song in page.songs) {
                if (song.remoteId.isBlank()) continue
                if (!seenSongIds.add(song.remoteId)) continue
                songs += song
                if (songs.size >= targetCount) return@withContext songs
            }

            // Cooperative cancel so leaving the Navidrome settings screen / killing the
            // scan job does not keep downloading a multi-TB catalogue in the background.
            ensureActive()
            onPage?.invoke(songs.toList())

            if (page.rawCount < pageSize) break
            songOffset += page.rawCount
            if (songs.size == beforeCount) {
                // Some Subsonic-compatible servers ignore songOffset for an empty search3 query.
                searchMayBeTruncated = songs.size >= REMOTE_LIBRARY_PAGE_SIZE
                break
            }
        }

        if (songs.size < targetCount && searchMayBeTruncated) {
            fetchSongsByAlbums(config, targetCount, seenSongIds).forEach { song ->
                songs += song
                if (songs.size >= targetCount) return@withContext songs
            }
        }
        songs
    }

    /** Fetch a single page of the library starting at [offset]. Used for incremental "load more". */
    suspend fun listSongsPage(
        config: RemoteMusicSourceConfig,
        offset: Int,
        count: Int
    ): List<RemoteOnlineSong> = withContext(Dispatchers.IO) {
        fetchAllSongsPage(config, offset.coerceAtLeast(0), count.coerceAtLeast(1))
    }

    /** Reads the server-owned playlists and starred songs through the Subsonic REST API. */
    suspend fun loadCollections(config: RemoteMusicSourceConfig): SubsonicLibraryCollections =
        withContext(Dispatchers.IO) {
            val favoriteSongs = runCatching { fetchStarredSongs(config) }.getOrDefault(emptyList())
            val playlists = runCatching { fetchPlaylists(config) }.getOrDefault(emptyList())
            SubsonicLibraryCollections(favoriteSongs = favoriteSongs, playlists = playlists)
        }

    suspend fun setFavorite(config: RemoteMusicSourceConfig, songId: String, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            require(songId.isNotBlank()) { "Missing remote song id" }
            request(config, if (favorite) "star" else "unstar", mapOf("id" to songId))
        }

    suspend fun scrobble(config: RemoteMusicSourceConfig, songId: String, submission: Boolean = true) =
        withContext(Dispatchers.IO) {
            if (songId.isNotBlank()) {
                request(
                    config,
                    "scrobble",
                    mapOf("id" to songId, "submission" to submission.toString(), "time" to System.currentTimeMillis().toString())
                )
            }
        }

    suspend fun getServerStructuredLyrics(config: RemoteMusicSourceConfig, song: Song): List<LyricLine>? =
        withContext(Dispatchers.IO) {
            if (song.onlineId.isBlank()) return@withContext null
            val enhancedRoot = runCatching {
                request(config, "getLyricsBySongId", mapOf("id" to song.onlineId, "enhanced" to "true"))
            }.getOrNull() ?: runCatching {
                request(config, "getLyricsBySongId", mapOf("id" to song.onlineId))
            }.getOrNull()
            enhancedRoot?.let(::parseSubsonicStructuredLyrics)?.takeIf { it.isNotEmpty() }
        }

    suspend fun getServerLyrics(config: RemoteMusicSourceConfig, song: Song): String? =
        withContext(Dispatchers.IO) {
            if (song.onlineId.isBlank()) return@withContext null
            runCatching { fetchStructuredLyrics(config, song.onlineId) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    request(
                        config,
                        "getLyrics",
                        mapOf("artist" to song.artist, "title" to song.title)
                    ).optJSONObject("subsonic-response")
                        ?.optJSONObject("lyrics")
                        ?.optString("value")
                }.getOrNull()?.takeIf { it.isNotBlank() }
        }

    suspend fun getTopSongs(config: RemoteMusicSourceConfig, artist: String, count: Int = 50): List<RemoteOnlineSong> =
        withContext(Dispatchers.IO) {
            val songs = request(config, "getTopSongs", mapOf("artist" to artist, "count" to count.coerceIn(1, 500).toString()))
                .optJSONObject("subsonic-response")
                ?.optJSONObject("topSongs")
                ?.optJSONArray("song") ?: return@withContext emptyList()
            List(songs.length()) { songFromJson(songs.getJSONObject(it), config) }
        }

    suspend fun createPlaylist(config: RemoteMusicSourceConfig, name: String, songIds: List<String>) =
        withContext(Dispatchers.IO) {
            require(config.remoteWriteEnabled) { context.getString(R.string.remote_playlist_write_locked) }
            requestPairs(
                config,
                "createPlaylist",
                listOf("name" to name) + songIds.filter(String::isNotBlank).map { "songId" to it }
            )
        }

    suspend fun updatePlaylist(
        config: RemoteMusicSourceConfig,
        playlistId: String,
        name: String? = null,
        addSongIds: List<String> = emptyList(),
        removeIndices: List<Int> = emptyList()
    ) = withContext(Dispatchers.IO) {
        require(config.remoteWriteEnabled) { context.getString(R.string.remote_playlist_write_locked) }
        requestPairs(
            config,
            "updatePlaylist",
            buildList {
                add("playlistId" to playlistId)
                name?.takeIf(String::isNotBlank)?.let { add("name" to it) }
                addSongIds.filter(String::isNotBlank).forEach { add("songIdToAdd" to it) }
                removeIndices.sortedDescending().forEach { add("songIndexToRemove" to it.toString()) }
            }
        )
    }

    suspend fun deletePlaylist(config: RemoteMusicSourceConfig, playlistId: String) =
        withContext(Dispatchers.IO) {
            require(config.remoteWriteEnabled) { context.getString(R.string.remote_playlist_write_locked) }
            request(config, "deletePlaylist", mapOf("id" to playlistId))
        }

    private fun fetchStarredSongs(config: RemoteMusicSourceConfig): List<Song> {
        // OpenSubsonic servers may expose either the newer getStarred2 payload or the legacy
        // getStarred endpoint, so use the latter only as a compatibility fallback.
        val root = runCatching { request(config, "getStarred2") }
            .getOrElse { request(config, "getStarred") }
        val response = root.optJSONObject("subsonic-response")
        val starred = response?.optJSONObject("starred2") ?: response?.optJSONObject("starred")
        val entries = starred?.optJSONArray("song") ?: return emptyList()
        return List(entries.length()) { index ->
            songFromJson(entries.getJSONObject(index), config).song
        }
    }

    internal fun fetchPlaylists(config: RemoteMusicSourceConfig): List<SubsonicPlaylistSnapshot> {
        val root = request(config, "getPlaylists")
        val headers = root.optJSONObject("subsonic-response")
            ?.optJSONObject("playlists")
            ?.optJSONArray("playlist")
            ?: return emptyList()
        return List(headers.length()) { index ->
            headers.getJSONObject(index)
        }.mapNotNull { header ->
            val playlistId = header.optString("id").trim()
            if (playlistId.isBlank()) return@mapNotNull null
            val detail = request(config, "getPlaylist", mapOf("id" to playlistId))
                .optJSONObject("subsonic-response")
                ?.optJSONObject("playlist")
                ?: return@mapNotNull null
            val entries = detail.optJSONArray("entry") ?: detail.optJSONArray("song")
            val songs = if (entries == null) {
                emptyList()
            } else {
                List(entries.length()) { entryIndex ->
                    songFromJson(entries.getJSONObject(entryIndex), config).song
                }
            }
            SubsonicPlaylistSnapshot(
                id = playlistId,
                name = detail.optString("name").ifBlank { header.optString("name") }.ifBlank { playlistId },
                songs = songs,
                createdAt = runCatching { java.time.Instant.parse(detail.optString("created")).toEpochMilli() }.getOrDefault(0L),
                updatedAt = runCatching { java.time.Instant.parse(detail.optString("changed")).toEpochMilli() }.getOrDefault(0L)
            )
        }
    }

    private fun fetchAllSongsPage(
        config: RemoteMusicSourceConfig,
        offset: Int,
        pageSize: Int
    ): List<RemoteOnlineSong> = fetchAllSongsPageResult(config, offset, pageSize).songs

    private fun fetchAllSongsPageResult(
        config: RemoteMusicSourceConfig,
        offset: Int,
        pageSize: Int
    ): NavidromeSongPage {
        val root = request(
            config,
            "search3",
            mapOf(
                "query" to "",
                "artistCount" to "0",
                "albumCount" to "0",
                "songCount" to pageSize.toString(),
                "songOffset" to offset.toString()
            )
        )
        val songs = root.optJSONObject("subsonic-response")
            ?.optJSONObject("searchResult3")
            ?.optJSONArray("song")
            ?: return NavidromeSongPage(emptyList(), rawCount = 0)
        return NavidromeSongPage(
            songs = List(songs.length()) { index -> songFromJson(songs.getJSONObject(index), config) }
                .filter { it.remoteId.isNotBlank() },
            rawCount = songs.length()
        )
    }

    private fun fetchSongsByAlbums(
        config: RemoteMusicSourceConfig,
        targetCount: Int,
        seenSongIds: MutableSet<String>
    ): List<RemoteOnlineSong> {
        val songs = mutableListOf<RemoteOnlineSong>()
        var albumOffset = 0
        while (seenSongIds.size < targetCount) {
            val albumIds = fetchAlbumIdsPage(config, albumOffset, REMOTE_LIBRARY_PAGE_SIZE)
            if (albumIds.isEmpty()) break
            for (albumId in albumIds) {
                val albumSongs = fetchAlbumSongs(config, albumId)
                for (song in albumSongs) {
                    if (song.remoteId.isBlank()) continue
                    if (!seenSongIds.add(song.remoteId)) continue
                    songs += song
                    if (seenSongIds.size >= targetCount) return songs
                }
            }
            if (albumIds.size < REMOTE_LIBRARY_PAGE_SIZE) break
            albumOffset += albumIds.size
        }
        return songs
    }

    private fun fetchAlbumIdsPage(
        config: RemoteMusicSourceConfig,
        offset: Int,
        pageSize: Int
    ): List<String> {
        val root = request(
            config,
            "getAlbumList2",
            mapOf(
                "type" to "alphabeticalByName",
                "size" to pageSize.toString(),
                "offset" to offset.toString()
            )
        )
        val albums = root.optJSONObject("subsonic-response")
            ?.optJSONObject("albumList2")
            ?.optJSONArray("album")
            ?: return emptyList()
        return List(albums.length()) { index -> albums.getJSONObject(index).optString("id") }
            .filter { it.isNotBlank() }
    }

    private fun fetchAlbumSongs(
        config: RemoteMusicSourceConfig,
        albumId: String
    ): List<RemoteOnlineSong> {
        val root = request(config, "getAlbum", mapOf("id" to albumId))
        val songs = root.optJSONObject("subsonic-response")
            ?.optJSONObject("album")
            ?.optJSONArray("song")
            ?: return emptyList()
        return List(songs.length()) { index -> songFromJson(songs.getJSONObject(index), config) }
            .filter { it.remoteId.isNotBlank() }
    }

    fun resolvePlayableSong(item: RemoteOnlineSong): Song =
        item.song.copy(path = item.streamUrl, coverUrl = item.coverUrl, onlineSource = item.provider.id)

    fun resolveDownloadableSong(item: RemoteOnlineSong, config: RemoteMusicSourceConfig): Song =
        item.song.copy(
            path = streamUrl(config, item.remoteId, config.downloadMaxBitRate),
            coverUrl = item.coverUrl,
            onlineSource = item.provider.id
        )

    fun streamUrl(config: RemoteMusicSourceConfig, songId: String, maxBitRate: Int = config.streamMaxBitRate): String =
        endpoint(
            config,
            "stream",
            buildMap {
                put("id", songId)
                if (maxBitRate > 0) put("maxBitRate", maxBitRate.toString())
            }
        )

    private fun songFromJson(item: JSONObject, config: RemoteMusicSourceConfig): RemoteOnlineSong {
        val id = item.optString("id")
        val title = item.optString("title").ifBlank { context.getString(R.string.common_unknown) }
        val artist = item.optString("artist").ifBlank { context.getString(R.string.player_unknown_artist) }
        val album = item.optString("album").ifBlank {
            if (config.provider == RemoteMusicProvider.OpenSubsonic) "OpenSubsonic" else "Navidrome"
        }
        val durationMs = item.optLong("duration", 0L).coerceAtLeast(0L) * 1000L
        val suffix = item.optString("suffix").ifBlank { "mp3" }
        val streamParams = buildMap {
            put("id", id)
            if (config.streamMaxBitRate > 0) put("maxBitRate", config.streamMaxBitRate.toString())
        }
        val stream = endpoint(config, "stream", streamParams)
        val cover = item.optString("coverArt").takeIf { it.isNotBlank() }
            ?.let {
                endpoint(
                    config,
                    "getCoverArt",
                    mapOf("id" to it, "size" to config.coverArtSize.coerceIn(64, 2048).toString())
                )
            }
            .orEmpty()
        // Populate album/artist/genre/year/track metadata so remote songs can feed the same
        // artist / album / genre / year library views as local songs.
        val year = item.optInt("year", 0).takeIf { it > 0 }?.toString().orEmpty()
        val genre = item.optString("genre").ifBlank {
            item.optJSONArray("genres")?.optJSONObject(0)?.optString("name").orEmpty()
        }
        return RemoteOnlineSong(
            song = Song(
                id = stableId("${config.provider.id}:$id"),
                title = title,
                artist = artist,
                album = album,
                albumId = 0L,
                duration = durationMs,
                path = stream,
                fileName = "$title.$suffix",
                mimeType = item.optString("contentType"),
                trackNumber = item.optInt("track", 0),
                discNumber = item.optInt("discNumber", 0),
                albumArtist = item.optString("albumArtist")
                    .ifBlank { item.optString("displayAlbumArtist") }
                    .ifBlank { item.optJSONArray("albumArtists")?.optJSONObject(0)?.optString("name").orEmpty() },
                genre = genre,
                year = year,
                coverUrl = cover,
                onlineSource = config.provider.id,
                onlineId = id
            ),
            provider = config.provider,
            remoteId = id,
            streamUrl = stream,
            coverUrl = cover
        )
    }

    private fun request(
        config: RemoteMusicSourceConfig,
        endpoint: String,
        params: Map<String, String> = emptyMap()
    ): JSONObject {
        return requestPairs(config, endpoint, params.entries.map { it.key to it.value })
    }

    private fun requestPairs(
        config: RemoteMusicSourceConfig,
        endpoint: String,
        params: List<Pair<String, String>>
    ): JSONObject {
        var lastError: Throwable? = null
        for (baseUrl in baseCandidates(config)) {
            val result = runCatching { requestFromBase(config, baseUrl, endpoint, params) }
            result.onSuccess {
                activeBaseUrls[config.cacheKey()] = baseUrl
                return it
            }.onFailure { lastError = it }
        }
        throw lastError ?: IllegalStateException(context.getString(R.string.remote_source_request_failed))
    }

    private fun requestFromBase(
        config: RemoteMusicSourceConfig,
        baseUrl: String,
        endpoint: String,
        params: List<Pair<String, String>>
    ): JSONObject {
        val url = endpoint(config, endpoint, params, baseUrl)
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error(context.getString(R.string.remote_source_http_error, response.code))
            val root = JSONObject(response.body?.string().orEmpty())
            val subsonic = root.optJSONObject("subsonic-response") ?: error(context.getString(R.string.remote_source_invalid_response))
            if (subsonic.optString("status") == "failed") {
                val message = subsonic.optJSONObject("error")?.optString("message").orEmpty()
                error(message.ifBlank { context.getString(R.string.remote_source_request_failed) })
            }
            return root
        }
    }

    private fun endpoint(config: RemoteMusicSourceConfig, endpoint: String, params: Map<String, String>): String {
        return endpoint(config, endpoint, params.entries.map { it.key to it.value })
    }

    private fun endpoint(
        config: RemoteMusicSourceConfig,
        endpoint: String,
        params: List<Pair<String, String>>,
        baseUrl: String = activeBaseUrls[config.cacheKey()] ?: config.baseUrl
    ): String {
        val base = baseUrl.trimEnd('/')
        val builder = "$base/rest/$endpoint.view".toHttpUrlOrNull()
            ?.requireRemoteServerUrl("Remote music provider")
            ?.newBuilder()
            ?: error(context.getString(R.string.remote_source_url_invalid))
        val salt = UUID.randomUUID().toString().replace("-", "").take(12)
        val passwordOrToken = config.token.ifBlank { config.password }
        builder
            .addQueryParameter("u", config.username)
            .addQueryParameter("s", salt)
            .addQueryParameter("t", md5(passwordOrToken + salt))
            .addQueryParameter("v", "1.16.1")
            .addQueryParameter("c", "Halcyon")
            .addQueryParameter("f", "json")
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build().toString()
    }

    private fun baseCandidates(config: RemoteMusicSourceConfig): List<String> {
        val active = activeBaseUrls[config.cacheKey()]
        return listOfNotNull(active, config.baseUrl, config.secondaryBaseUrl)
            .map { it.trim().trimEnd('/') }
            .filter(String::isNotBlank)
            .distinct()
    }

    private fun RemoteMusicSourceConfig.cacheKey(): String = "${provider.id}|${username}|${baseUrl.trimEnd('/')}"

    private fun fetchStructuredLyrics(config: RemoteMusicSourceConfig, songId: String): String? {
        val root = request(config, "getLyricsBySongId", mapOf("id" to songId))
        val list = root.optJSONObject("subsonic-response")
            ?.optJSONObject("lyricsList")
            ?.optJSONArray("structuredLyrics") ?: return null
        for (index in 0 until list.length()) {
            val lyrics = list.optJSONObject(index) ?: continue
            val lines = lyrics.optJSONArray("line") ?: continue
            val content = buildString {
                for (lineIndex in 0 until lines.length()) {
                    val line = lines.optJSONObject(lineIndex) ?: continue
                    val value = line.optString("value").trim()
                    if (value.isBlank()) continue
                    val startMs = line.optLong("start", 0L).coerceAtLeast(0L)
                    val minutes = startMs / 60_000L
                    val seconds = (startMs % 60_000L) / 1000.0
                    append("[%02d:%05.2f]%s\n".format(minutes, seconds, value))
                }
            }
            if (content.isNotBlank()) return content
        }
        return null
    }

    private fun md5(value: String): String =
        MessageDigest.getInstance("MD5")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun stableId(key: String): Long =
        (key.hashCode().toLong() and Long.MAX_VALUE).takeIf { it != 0L } ?: key.hashCode().toLong().absoluteValue

    internal companion object {
        const val USER_AGENT = "Halcyon/1.0 Navidrome"
        val activeBaseUrls = ConcurrentHashMap<String, String>()
    }
}

private data class NavidromeSongPage(
    val songs: List<RemoteOnlineSong>,
    val rawCount: Int
)

private data class ParsedSubsonicLine(
    val index: Int,
    val timeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val endMs: Long? = null,
    val agent: String? = null,
    val agentName: String? = null,
    val isBackground: Boolean = false
)

/**
 * Parses OpenSubsonic `getLyricsBySongId` (both v1 `line` and v2 `enhanced=true` `cueLine`
 * + multi-kind `translation` / `transliteration` layers) directly into [LyricLine] models.
 */
internal fun parseSubsonicStructuredLyrics(root: JSONObject): List<LyricLine>? {
    val list = root.optJSONObject("subsonic-response")
        ?.optJSONObject("lyricsList")
        ?.optJSONArray("structuredLyrics") ?: return null
    if (list.length() == 0) return null

    val entries = List(list.length()) { list.optJSONObject(it) }.filterNotNull()
    val mainCandidates = entries.filter { entry ->
        val kind = entry.optString("kind").trim().lowercase()
        kind.isEmpty() || kind == "main"
    }.ifEmpty { entries }
    val primary = mainCandidates.maxByOrNull { entry ->
        var score = 0
        if (entry.optBoolean("synced", false)) score += 10
        if ((entry.optJSONArray("cueLine")?.length() ?: 0) > 0) score += 20
        if ((entry.optJSONArray("line")?.length() ?: 0) > 0) score += 5
        score
    } ?: return null

    val mainLines = parsePrimaryStructuredLyric(primary)
    if (mainLines.isEmpty()) return null

    val translations = entries.firstOrNull { entry ->
        entry.optString("kind").trim().lowercase() == "translation"
    }?.let(::parseCompanionLines).orEmpty()

    val transliterations = entries.firstOrNull { entry ->
        val kind = entry.optString("kind").trim().lowercase()
        kind == "transliteration" || kind == "romanization" || kind == "pronunciation"
    }?.let(::parseCompanionLines).orEmpty()

    var merged = mainLines
    if (translations.isNotEmpty()) {
        merged = mergeCompanionLayer(merged, translations) { line, companion ->
            line.copy(translation = companion.text)
        }
    }
    if (transliterations.isNotEmpty()) {
        merged = mergeCompanionLayer(merged, transliterations) { line, companion ->
            line.copy(pronunciation = companion.text)
        }
    }
    val offset = if (primary.has("offset") && !primary.isNull("offset")) primary.optLong("offset", 0L) else 0L
    return merged.sortedBy { it.timeMs }.let { if (offset != 0L) it.shiftedBy(-offset) else it }
}

private fun parsePrimaryStructuredLyric(entry: JSONObject): List<LyricLine> {
    val synced = entry.optBoolean("synced", false)
    val agentsJson = entry.optJSONArray("agents")
    val agentRoles = mutableMapOf<String, String>()
    val agentNames = mutableMapOf<String, String>()
    val vocalAgentSlot = mutableMapOf<String, String>()
    var nextVocalIndex = 1
    if (agentsJson != null) {
        for (i in 0 until agentsJson.length()) {
            val obj = agentsJson.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val role = obj.optString("role").trim().lowercase()
            val name = obj.optString("name").trim()
            agentRoles[id] = role
            if (name.isNotEmpty()) agentNames[id] = name
            if (role != "background" && id !in vocalAgentSlot) {
                vocalAgentSlot[id] = "v$nextVocalIndex"
                nextVocalIndex++
            }
        }
    }

    val cueLinesJson = entry.optJSONArray("cueLine")
    val rawLinesJson = entry.optJSONArray("line")
    val parsedCueLines = mutableListOf<ParsedSubsonicLine>()
    if (cueLinesJson != null && cueLinesJson.length() > 0) {
        for (i in 0 until cueLinesJson.length()) {
            val obj = cueLinesJson.optJSONObject(i) ?: continue
            val lineIndex = obj.optInt("index", i)
            val agentId = obj.optString("agentId").trim()
            val isBg = agentRoles[agentId] == "background" || agentId.equals("bg", ignoreCase = true)
            val lineEnd = if (obj.has("end") && !obj.isNull("end")) obj.optLong("end") else null
            val cuesJson = obj.optJSONArray("cue")
            val words = mutableListOf<LyricWord>()
            if (cuesJson != null && cuesJson.length() > 0) {
                val cueObjs = List(cuesJson.length()) { cuesJson.optJSONObject(it) }.filterNotNull()
                cueObjs.forEachIndexed { cueIdx, cueObj ->
                    val wordText = cueObj.optString("value")
                    if (wordText.isEmpty()) return@forEachIndexed
                    val startMs = cueObj.optLong("start", 0L).coerceAtLeast(0L)
                    val explicitEnd = if (cueObj.has("end") && !cueObj.isNull("end")) cueObj.optLong("end") else null
                    val nextStart = cueObjs.getOrNull(cueIdx + 1)?.optLong("start")
                    val endMs = (explicitEnd ?: nextStart ?: lineEnd ?: (startMs + 300L)).coerceAtLeast(startMs + 1L)
                    words += LyricWord(text = wordText, startMs = startMs, endMs = endMs)
                }
            }
            val text = obj.optString("value").ifBlank { words.joinToString("") { it.text } }.trim()
            if (text.isEmpty() && words.isEmpty()) continue
            val lineStart = if (obj.has("start") && !obj.isNull("start")) {
                obj.optLong("start").coerceAtLeast(0L)
            } else {
                words.firstOrNull()?.startMs ?: 0L
            }
            val resolvedEnd = lineEnd ?: words.lastOrNull()?.endMs
            val normalizedAgent = when {
                isBg -> null
                agentId.isEmpty() -> null
                vocalAgentSlot.size > 1 -> vocalAgentSlot[agentId] ?: agentId
                else -> null
            }
            parsedCueLines += ParsedSubsonicLine(
                index = lineIndex,
                timeMs = lineStart,
                text = text,
                words = words,
                endMs = resolvedEnd,
                agent = normalizedAgent,
                agentName = agentNames[agentId],
                isBackground = isBg
            )
        }
    }

    if (parsedCueLines.isNotEmpty()) {
        val result = mutableListOf<LyricLine>()
        val coveredIndices = mutableSetOf<Int>()
        parsedCueLines.groupBy { it.index }.toSortedMap().forEach { (idx, group) ->
            coveredIndices += idx
            val primaries = group.filterNot { it.isBackground }
            val backgrounds = group.filter { it.isBackground }
            if (primaries.isEmpty()) {
                backgrounds.forEach { bg ->
                    result += LyricLine(
                        timeMs = bg.timeMs,
                        text = "",
                        backgroundText = bg.text,
                        backgroundWords = bg.words,
                        backgroundStartMs = bg.timeMs,
                        backgroundEndMs = bg.endMs,
                        endMs = bg.endMs,
                        hasExplicitWordTiming = bg.words.size > 1
                    )
                }
            } else {
                primaries.forEachIndexed { pos, primaryLine ->
                    val attachedBg = if (pos == 0) backgrounds.firstOrNull() else null
                    result += LyricLine(
                        timeMs = primaryLine.timeMs,
                        text = primaryLine.text,
                        words = primaryLine.words,
                        agent = primaryLine.agent,
                        agentName = primaryLine.agentName,
                        backgroundText = attachedBg?.text,
                        backgroundWords = attachedBg?.words.orEmpty(),
                        backgroundStartMs = attachedBg?.timeMs,
                        backgroundEndMs = attachedBg?.endMs,
                        endMs = primaryLine.endMs,
                        hasExplicitWordTiming = primaryLine.words.size > 1
                    )
                }
                backgrounds.drop(1).forEach { bg ->
                    result += LyricLine(
                        timeMs = bg.timeMs,
                        text = "",
                        backgroundText = bg.text,
                        backgroundWords = bg.words,
                        backgroundStartMs = bg.timeMs,
                        backgroundEndMs = bg.endMs,
                        endMs = bg.endMs,
                        hasExplicitWordTiming = bg.words.size > 1
                    )
                }
            }
        }
        // Include any line-level entries whose index had no cueLine (e.g., mixed songs).
        if (rawLinesJson != null) {
            for (i in 0 until rawLinesJson.length()) {
                if (i in coveredIndices) continue
                val lineObj = rawLinesJson.optJSONObject(i) ?: continue
                val value = lineObj.optString("value").trim()
                if (value.isEmpty()) continue
                val startMs = if (synced || lineObj.has("start")) lineObj.optLong("start", 0L).coerceAtLeast(0L) else i * 3_000L
                result += LyricLine(timeMs = startMs, text = value, words = emptyList(), hasExplicitWordTiming = false)
            }
        }
        return result.sortedBy { it.timeMs }
    }

    if (rawLinesJson == null || rawLinesJson.length() == 0) return emptyList()
    val plainLines = mutableListOf<LyricLine>()
    for (i in 0 until rawLinesJson.length()) {
        val lineObj = rawLinesJson.optJSONObject(i) ?: continue
        val value = lineObj.optString("value").trim()
        if (value.isEmpty()) continue
        val startMs = if (synced || (lineObj.has("start") && !lineObj.isNull("start"))) {
            lineObj.optLong("start", 0L).coerceAtLeast(0L)
        } else {
            plainLines.size * 3_000L
        }
        plainLines += LyricLine(
            timeMs = startMs,
            text = value,
            words = emptyList(),
            hasExplicitWordTiming = false
        )
    }
    return plainLines
}

private fun parseCompanionLines(entry: JSONObject): List<LyricLine> {
    val linesJson = entry.optJSONArray("line") ?: return emptyList()
    val synced = entry.optBoolean("synced", false)
    return buildList {
        for (i in 0 until linesJson.length()) {
            val obj = linesJson.optJSONObject(i) ?: continue
            val value = obj.optString("value").trim()
            if (value.isEmpty()) continue
            val startMs = if (synced || (obj.has("start") && !obj.isNull("start"))) {
                obj.optLong("start", 0L).coerceAtLeast(0L)
            } else {
                i * 3_000L
            }
            add(LyricLine(timeMs = startMs, text = value))
        }
    }
}

private fun mergeCompanionLayer(
    mainLines: List<LyricLine>,
    companions: List<LyricLine>,
    attach: (LyricLine, LyricLine) -> LyricLine
): List<LyricLine> {
    val usedCompanionIndices = mutableSetOf<Int>()
    return mainLines.mapIndexed { idx, line ->
        var bestIdx = -1
        var bestDiff = 151L
        companions.forEachIndexed { cIdx, comp ->
            if (cIdx in usedCompanionIndices) return@forEachIndexed
            val diff = abs(comp.timeMs - line.timeMs)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = cIdx
            }
        }
        if (bestIdx >= 0) {
            usedCompanionIndices += bestIdx
            attach(line, companions[bestIdx])
        } else if (mainLines.size == companions.size && idx !in usedCompanionIndices) {
            usedCompanionIndices += idx
            attach(line, companions[idx])
        } else {
            line
        }
    }
}
