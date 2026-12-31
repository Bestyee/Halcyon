package com.ella.music.ui.search

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.ella.music.R
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.MusicCatalog
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.LyricLine
import com.ella.music.data.model.Song
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.model.albumIdentityId
import com.ella.music.ui.album.albumPublisherValues
import com.ella.music.ui.home.Release
import com.ella.music.ui.home.browseNames
import com.ella.music.ui.home.members
import com.ella.music.ui.home.releasesFor
import java.util.Locale

internal enum class SearchCategoryTab(val labelRes: Int) {
    All(R.string.sr_tab_all),
    Songs(R.string.browse_songs),
    Artists(R.string.browse_artists),
    Albums(R.string.browse_albums),
    Playlists(R.string.sr_tab_playlists),
    Lyrics(R.string.library_search_lyrics);

    companion object {
        fun fromRouteType(type: String?): SearchCategoryTab = when (type?.trim()?.lowercase(Locale.ROOT)) {
            "song", "songs" -> Songs
            "artist", "artists" -> Artists
            "album", "albums" -> Albums
            "playlist", "playlists" -> Playlists
            "lyric", "lyrics" -> Lyrics
            else -> All
        }
    }
}

internal enum class SearchMatchReason(val labelRes: Int) {
    AlbumArtist(R.string.sr_match_album_artist),
    Composer(R.string.sr_match_composer),
    Label(R.string.sr_match_label),
    Genre(R.string.sr_match_genre),
    Year(R.string.sr_match_year),
    FileName(R.string.sr_match_file),
    Lyric(R.string.library_search_lyrics)
}

internal data class SearchSongHit(
    val song: Song,
    val reason: SearchMatchReason? = null,
    val reasonValue: String = ""
)

internal data class SearchArtistHit(
    val name: String,
    val songs: List<Song>,
    val albumCount: Int,
    val coverSong: Song
)

internal data class SearchPlaylistHit(
    val playlist: UserPlaylist,
    val tracks: List<Song>,
    val matchedTrackCount: Int,
    val nameMatched: Boolean
)

internal data class SearchLyricHit(
    val song: Song,
    val timeMs: Long,
    val lineText: String
)

internal sealed interface SearchTopHit {
    data class Artist(val hit: SearchArtistHit) : SearchTopHit
    data class Album(val release: Release) : SearchTopHit
    data class Playlist(val hit: SearchPlaylistHit) : SearchTopHit
    data class Track(val hit: SearchSongHit) : SearchTopHit
}

internal enum class SearchBrowseTone {
    Gold,
    Green,
    Indigo,
    Rose
}

internal data class SearchBrowseBucket(
    val key: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val customTitle: String = "",
    val tone: SearchBrowseTone,
    val songs: List<Song>,
    val albumCount: Int
)

internal data class EditorialSearchResults(
    val tokens: List<String> = emptyList(),
    val songs: List<SearchSongHit> = emptyList(),
    val artists: List<SearchArtistHit> = emptyList(),
    val albums: List<Release> = emptyList(),
    val playlists: List<SearchPlaylistHit> = emptyList(),
    val lyrics: List<SearchLyricHit> = emptyList(),
    val topHit: SearchTopHit? = null
) {
    val totalCount: Int
        get() = songs.size + artists.size + albums.size + playlists.size + lyrics.size

    fun countFor(tab: SearchCategoryTab): Int = when (tab) {
        SearchCategoryTab.All -> totalCount
        SearchCategoryTab.Songs -> songs.size
        SearchCategoryTab.Artists -> artists.size
        SearchCategoryTab.Albums -> albums.size
        SearchCategoryTab.Playlists -> playlists.size
        SearchCategoryTab.Lyrics -> lyrics.size
    }
}

internal fun searchTokens(query: String): List<String> =
    query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotBlank() }

internal fun formatLyricTimestamp(timeMs: Long): String {
    val totalSeconds = (timeMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

internal fun collectEditorialSearchResults(
    pool: List<Song>,
    allPool: List<Song>,
    playlists: List<UserPlaylist>,
    playlistSongsById: Map<String, List<Song>>,
    query: String,
    favoritesDisplayName: String = "",
    lyricHits: List<SearchLyricHit> = emptyList(),
    structuredArtistPool: List<Song> = pool,
    structuredAlbumPool: List<Song> = pool,
    structuredAllAlbumPool: List<Song> = allPool
): EditorialSearchResults {
    val tokens = searchTokens(query)
    if (tokens.isEmpty()) return EditorialSearchResults()

    fun matchesAll(haystack: String): Boolean {
        val lower = haystack.lowercase(Locale.ROOT)
        return tokens.all { it in lower }
    }

    val lyricBySongId = lyricHits.groupBy { it.song.id }
    val songHits = ArrayList<SearchSongHit>()
    val matchedSongIds = HashSet<Long>()

    for (song in pool) {
        val directHay = "${song.title} ${song.artist} ${song.album}"
        val labels = song.customTags.albumPublisherValues().joinToString(" · ")
        val metaFields = listOf(
            SearchMatchReason.AlbumArtist to song.albumArtist.takeIf { !it.equals(song.artist, ignoreCase = true) }.orEmpty(),
            SearchMatchReason.Composer to song.composer,
            SearchMatchReason.Label to labels,
            SearchMatchReason.Genre to song.genre,
            SearchMatchReason.Year to song.year,
            SearchMatchReason.FileName to song.fileName
        )
        val fullHay = buildString {
            append(directHay)
            metaFields.forEach { (_, value) ->
                if (value.isNotBlank()) {
                    append(' ')
                    append(value)
                }
            }
        }
        val songLyricHit = lyricBySongId[song.id]?.firstOrNull()
        val matchedDirectly = matchesAll(directHay)
        val matchedMeta = !matchedDirectly && matchesAll(fullHay)
        if (matchedDirectly || matchedMeta || songLyricHit != null) {
            matchedSongIds.add(song.id)
            val reasonPair: Pair<SearchMatchReason, String>? = when {
                matchedDirectly -> null
                matchedMeta -> metaFields.firstOrNull { (_, value) ->
                    value.isNotBlank() && tokens.any { value.lowercase(Locale.ROOT).contains(it) }
                }
                songLyricHit != null -> SearchMatchReason.Lyric to
                    "${formatLyricTimestamp(songLyricHit.timeMs)} · ${songLyricHit.lineText}"
                else -> null
            }
            songHits.add(
                SearchSongHit(
                    song = song,
                    reason = reasonPair?.first,
                    reasonValue = reasonPair?.second.orEmpty()
                )
            )
        }
    }

    val byArtist = LinkedHashMap<String, MutableList<Song>>()
    for (song in structuredArtistPool) {
        song.members().forEach { name ->
            if (LibraryNormalizer.isUsableArtistText(name)) {
                byArtist.getOrPut(name) { mutableListOf() }.add(song)
            }
        }
    }
    val artistHits = byArtist.entries
        .asSequence()
        .filter { (name, _) -> matchesAll(name) }
        .map { (name, artistSongs) ->
            val cover = artistSongs.firstOrNull { name in browseNames(it.albumArtist) } ?: artistSongs.first()
            SearchArtistHit(
                name = name,
                songs = artistSongs,
                albumCount = artistSongs.filter(Song::hasStructuredAlbum).distinctBy { it.albumIdentityId() }.size,
                coverSong = cover
            )
        }
        .sortedWith(compareByDescending<SearchArtistHit> { it.songs.size }.thenBy { it.name.lowercase(Locale.ROOT) })
        .toList()

    val allReleases = releasesFor(structuredAlbumPool, structuredAllAlbumPool)
    val albumHits = allReleases.filter { release ->
        val labels = release.tracks.flatMap { it.customTags.albumPublisherValues() }.distinct().joinToString(" ")
        val hay = "${release.album.name} ${release.credit} ${release.album.year} $labels"
        matchesAll(hay)
    }

    val poolIds = pool.mapTo(HashSet()) { it.id }
    val playlistHits = playlists.mapNotNull { playlist ->
        val scopedTracks = playlistSongsById[playlist.id].orEmpty().filter { it.id in poolIds }
        if (scopedTracks.isEmpty() && !playlist.isFavorites) return@mapNotNull null
        val displayTitle = if (playlist.isFavorites && favoritesDisplayName.isNotBlank()) {
            "$favoritesDisplayName ${playlist.name}"
        } else {
            playlist.name
        }
        val nameMatched = matchesAll(displayTitle)
        val matchedCount = scopedTracks.count { it.id in matchedSongIds }
        if (!nameMatched && matchedCount == 0) return@mapNotNull null
        SearchPlaylistHit(
            playlist = playlist,
            tracks = scopedTracks,
            matchedTrackCount = matchedCount,
            nameMatched = nameMatched
        )
    }.sortedWith(
        compareByDescending<SearchPlaylistHit> { it.nameMatched }
            .thenByDescending { it.matchedTrackCount }
            .thenByDescending { it.tracks.size }
    )

    val trimmedLower = query.trim().lowercase(Locale.ROOT)
    val rankedSongHits = songHits.sortedBy { hit ->
        val titleLower = hit.song.title.lowercase(Locale.ROOT)
        when {
            titleLower == trimmedLower -> 0
            titleLower.startsWith(trimmedLower) -> 1
            tokens.all { it in titleLower } -> 2
            hit.reason == null -> 3
            hit.reason != SearchMatchReason.Lyric -> 4
            else -> 5
        }
    }

    val exactArtist = artistHits.firstOrNull { it.name.equals(trimmedLower, ignoreCase = true) }
        ?: artistHits.firstOrNull { it.name.lowercase(Locale.ROOT).startsWith(trimmedLower) && it.songs.size >= 2 }
    val exactAlbum = albumHits.firstOrNull { it.album.name.equals(trimmedLower, ignoreCase = true) }
        ?: albumHits.firstOrNull { it.album.name.lowercase(Locale.ROOT).startsWith(trimmedLower) }
    val exactSong = rankedSongHits.firstOrNull { it.song.title.equals(trimmedLower, ignoreCase = true) }
        ?: rankedSongHits.firstOrNull { it.song.title.lowercase(Locale.ROOT).startsWith(trimmedLower) }
        ?: rankedSongHits.firstOrNull { hit -> tokens.all { it in hit.song.title.lowercase(Locale.ROOT) } }
    val exactPlaylist = playlistHits.firstOrNull {
        it.nameMatched && it.playlist.name.lowercase(Locale.ROOT).startsWith(trimmedLower)
    }

    val topHit: SearchTopHit? = when {
        exactArtist != null -> SearchTopHit.Artist(exactArtist)
        exactAlbum != null -> SearchTopHit.Album(exactAlbum)
        exactSong != null -> SearchTopHit.Track(exactSong)
        exactPlaylist != null -> SearchTopHit.Playlist(exactPlaylist)
        artistHits.isNotEmpty() -> SearchTopHit.Artist(artistHits.first())
        rankedSongHits.isNotEmpty() -> SearchTopHit.Track(rankedSongHits.first())
        albumHits.isNotEmpty() -> SearchTopHit.Album(albumHits.first())
        playlistHits.isNotEmpty() -> SearchTopHit.Playlist(playlistHits.first())
        else -> null
    }

    return EditorialSearchResults(
        tokens = tokens,
        songs = rankedSongHits,
        artists = artistHits,
        albums = albumHits,
        playlists = playlistHits,
        lyrics = lyricHits,
        topHit = topHit
    )
}

internal fun findMatchingLyricHits(
    song: Song,
    lyrics: List<LyricLine>,
    query: String,
    maxPerSong: Int = 2
): List<SearchLyricHit> {
    val tokens = searchTokens(query)
    if (tokens.isEmpty() || lyrics.isEmpty()) return emptyList()
    val songMeta = "${song.title} ${song.artist}".lowercase(Locale.ROOT)
    val seenTexts = HashSet<String>()
    val hits = ArrayList<SearchLyricHit>(maxPerSong)

    for (line in lyrics) {
        if (line.isOpeningMetadata) continue
        val candidates = listOfNotNull(
            line.text.takeIf { it.isNotBlank() },
            line.translation?.takeIf { it.isNotBlank() },
            line.backgroundText?.takeIf { it.isNotBlank() }
        )
        for (raw in candidates) {
            val cleaned = raw.replace(Regex("\\s+"), " ").trim()
            if (cleaned.isBlank() || cleaned == "..." || cleaned == "…") continue
            val lower = cleaned.lowercase(Locale.ROOT)
            val combined = "$lower $songMeta"
            if (tokens.any { it in lower } && tokens.all { it in combined }) {
                if (seenTexts.add(lower)) {
                    hits.add(SearchLyricHit(song = song, timeMs = line.timeMs.coerceAtLeast(0L), lineText = cleaned))
                    if (hits.size >= maxPerSong) return hits
                }
                break
            }
        }
    }
    return hits
}

internal fun topSearchArtists(pool: List<Song>, limit: Int = 7): List<SearchArtistHit> {
    if (pool.isEmpty()) return emptyList()
    val ignored = setOf("various artists", "群星", "unknown artist", "未知艺术家")
    val byArtist = LinkedHashMap<String, MutableList<Song>>()
    for (song in pool) {
        song.members().forEach { name ->
            val trimmed = name.trim()
            if (LibraryNormalizer.isUsableArtistText(trimmed) && trimmed.lowercase(Locale.ROOT) !in ignored) {
                byArtist.getOrPut(trimmed) { mutableListOf() }.add(song)
            }
        }
    }
    return byArtist.entries
        .map { (name, songs) ->
            val cover = songs.firstOrNull { name in browseNames(it.albumArtist) } ?: songs.first()
            SearchArtistHit(
                name = name,
                songs = songs,
                albumCount = songs.filter(Song::hasStructuredAlbum).distinctBy { it.albumIdentityId() }.size,
                coverSong = cover
            )
        }
        .sortedWith(compareByDescending<SearchArtistHit> { it.songs.size }.thenBy { it.name.lowercase(Locale.ROOT) })
        .take(limit)
}

internal fun buildSearchBrowseBuckets(
    pool: List<Song>,
    catalog: MusicCatalog,
    hiResSongIds: Set<Long>,
    playbackStats: List<SongPlaybackStats>
): List<SearchBrowseBucket> {
    val hiResSongs = pool.filter { it.id in hiResSongIds }
    val offlineSongs = pool.filter { it.id in catalog.downloaded || catalog.local(it) }

    val ostSongs = pool.filter { song ->
        val g = song.genre.lowercase(Locale.ROOT)
        "soundtrack" in g || "ost" in g || "原声" in g || "game" in g
    }
    val popLiveSongs = pool.filter { song ->
        val g = song.genre.lowercase(Locale.ROOT)
        "live" in g || "pop" in g || "流行" in g || "现场" in g
    }

    val bucket3 = if (ostSongs.isNotEmpty()) {
        SearchBrowseBucket(
            key = "ost",
            titleRes = R.string.sr_browse_ost,
            subtitleRes = R.string.sr_browse_ost_sub,
            tone = SearchBrowseTone.Indigo,
            songs = ostSongs,
            albumCount = ostSongs.distinctBy { it.albumIdentityId() }.size
        )
    } else {
        val recent = pool.sortedByDescending { maxOf(it.dateAdded, it.dateModified) }.take(20)
        SearchBrowseBucket(
            key = "recent",
            titleRes = R.string.sr_browse_recent,
            subtitleRes = R.string.sr_browse_recent_sub,
            tone = SearchBrowseTone.Indigo,
            songs = recent,
            albumCount = recent.distinctBy { it.albumIdentityId() }.size
        )
    }

    val bucket4 = if (popLiveSongs.isNotEmpty()) {
        SearchBrowseBucket(
            key = "pop",
            titleRes = R.string.sr_browse_pop,
            subtitleRes = R.string.sr_browse_pop_sub,
            tone = SearchBrowseTone.Rose,
            songs = popLiveSongs,
            albumCount = popLiveSongs.distinctBy { it.albumIdentityId() }.size
        )
    } else {
        val playCountById = playbackStats.associate { it.songId to it.playCount }
        val frequent = pool.filter { (playCountById[it.id] ?: 0) > 0 }
            .sortedByDescending { playCountById[it.id] ?: 0 }
            .take(20)
        SearchBrowseBucket(
            key = "frequent",
            titleRes = R.string.sr_browse_frequent,
            subtitleRes = R.string.sr_browse_frequent_sub,
            tone = SearchBrowseTone.Rose,
            songs = frequent,
            albumCount = frequent.distinctBy { it.albumIdentityId() }.size
        )
    }

    return listOf(
        SearchBrowseBucket(
            key = "hires",
            titleRes = R.string.sr_browse_hires,
            subtitleRes = R.string.sr_browse_hires_sub,
            tone = SearchBrowseTone.Gold,
            songs = hiResSongs,
            albumCount = hiResSongs.distinctBy { it.albumIdentityId() }.size
        ),
        SearchBrowseBucket(
            key = "offline",
            titleRes = R.string.browse_offline,
            subtitleRes = R.string.sr_browse_offline_sub,
            tone = SearchBrowseTone.Green,
            songs = offlineSongs,
            albumCount = offlineSongs.distinctBy { it.albumIdentityId() }.size
        ),
        bucket3,
        bucket4
    )
}

internal fun buildHighlightedText(
    text: String,
    tokens: List<String>,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString {
    if (text.isBlank() || tokens.isEmpty()) return AnnotatedString(text)
    val pattern = tokens.sortedByDescending { it.length }
        .filter { it.isNotBlank() }
        .joinToString("|") { Regex.escape(it) }
    if (pattern.isBlank()) return AnnotatedString(text)
    val regex = Regex(pattern, RegexOption.IGNORE_CASE)
    return buildAnnotatedString {
        var lastIndex = 0
        for (match in regex.findAll(text)) {
            if (match.range.first > lastIndex) {
                append(text.substring(lastIndex, match.range.first))
            }
            pushStyle(SpanStyle(background = highlightBg, color = highlightFg, fontWeight = FontWeight.Bold))
            append(match.value)
            pop()
            lastIndex = match.range.last + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
        }
    }
}

internal const val MAX_REMOTE_LYRIC_PROBES = 60

private val LOSSY_AUDIO_EXTENSIONS = setOf("mp3", "aac", "ogg", "oga", "opus", "wma", "m4b", "mp2", "amr")
private val LOSSY_AUDIO_MIMES = setOf(
    "audio/mpeg",
    "audio/mp3",
    "audio/ogg",
    "audio/opus",
    "audio/aac",
    "audio/x-ms-wma"
)

internal fun isPlausiblyHiResCandidate(song: Song): Boolean {
    val mime = song.mimeType.trim().lowercase(Locale.ROOT)
    if (mime in LOSSY_AUDIO_MIMES) return false
    val ext = song.fileName.substringAfterLast('.', "")
        .ifBlank { song.path.substringBefore('?').substringAfterLast('.', "") }
        .trim()
        .lowercase(Locale.ROOT)
    if (ext in LOSSY_AUDIO_EXTENSIONS) return false
    return true
}

internal fun isHiResAudioInfo(info: AudioInfo?): Boolean {
    val tag = info?.let { audioQualitySummary(it).listTag }
    return tag == "HR" || tag == "MQ"
}

internal fun selectLyricSearchCandidates(
    songs: List<Song>,
    catalog: MusicCatalog,
    maxUncachedRemote: Int = MAX_REMOTE_LYRIC_PROBES
): List<Song> {
    if (songs.isEmpty()) return emptyList()
    val localOrInline = ArrayList<Song>()
    val uncachedRemote = ArrayList<Song>()
    for (song in songs) {
        val isLocal = song.id in catalog.downloaded || catalog.local(song)
        if (isLocal || song.onlineLyrics.isNotBlank()) {
            localOrInline.add(song)
        } else {
            uncachedRemote.add(song)
        }
    }
    val prioritizedLocal = localOrInline.sortedByDescending { song ->
        val offlineBoost = if (song.id in catalog.downloaded || catalog.local(song)) 2 else 0
        val textBoost = if (song.onlineLyrics.isNotBlank()) 1 else 0
        offlineBoost + textBoost
    }
    return prioritizedLocal + uncachedRemote.take(maxUncachedRemote.coerceAtLeast(0))
}
