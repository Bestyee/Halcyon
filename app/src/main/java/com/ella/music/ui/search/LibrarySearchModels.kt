package com.ella.music.ui.search

import android.content.Context
import com.ella.music.data.SettingsManager
import com.ella.music.data.model.Song
import java.util.LinkedHashMap

internal data class SearchPlaybackSelection(
    val songs: List<Song>,
    val startIndex: Int
)

internal fun searchPlaybackSelection(
    resultSongs: List<Song>,
    selectedIndex: Int,
    excludeResultsFromPlaylist: Boolean,
    playbackMode: Int = SettingsManager.SEARCH_CLICK_REPLACE,
    currentQueue: List<Song> = emptyList(),
    currentSong: Song? = null
): SearchPlaybackSelection {
    if (resultSongs.isEmpty()) return SearchPlaybackSelection(emptyList(), 0)
    val safeIndex = selectedIndex.coerceIn(resultSongs.indices)
    val selectedResult = resultSongs[safeIndex]
    val incoming = if (excludeResultsFromPlaylist) {
        listOf(selectedResult)
    } else {
        resultSongs
    }
    val incomingIndex = incoming.indexOfFirst {
        it.id == selectedResult.id && it.path == selectedResult.path
    }.coerceAtLeast(0)
    return when (SettingsManager.normalizeSearchClickPlaybackMode(playbackMode)) {
        SettingsManager.SEARCH_CLICK_INSERT_NEXT -> {
            val currentIndex = currentSong?.let { playing ->
                currentQueue.indexOfFirst { it.id == playing.id && it.path == playing.path }
            } ?: -1
            val insertIndex = if (currentIndex >= 0) currentIndex + 1 else currentQueue.size
            val combined = currentQueue.toMutableList().apply { addAll(insertIndex, incoming) }
            SearchPlaybackSelection(combined, insertIndex + incomingIndex)
        }
        SettingsManager.SEARCH_CLICK_APPEND -> SearchPlaybackSelection(
            songs = currentQueue + incoming,
            startIndex = currentQueue.size + incomingIndex
        )
        else -> SearchPlaybackSelection(incoming, incomingIndex)
    }
}

internal fun Song.searchIdentityKey(): String = "$id|$path"

internal fun List<Song>.duplicateTitleAlbumSongs(): List<Song> =
    buildList {
        val firstByKey = HashMap<String, Song>()
        val duplicatesByKey = LinkedHashMap<String, MutableList<Song>>()
        this@duplicateTitleAlbumSongs.forEach { song ->
            val key = "${song.title.trim().lowercase()}|${song.album.trim().lowercase()}"
            val first = firstByKey.putIfAbsent(key, song)
            if (first != null) {
                val duplicates = duplicatesByKey.getOrPut(key) { mutableListOf(first) }
                duplicates += song
            }
        }
        duplicatesByKey.values.forEach(::addAll)
    }.sortedWith(
        compareBy<Song> { it.album.lowercase() }
            .thenBy { it.title.lowercase() }
            .thenBy { it.artist.lowercase() }
    )

internal fun loadSearchHistory(context: Context): List<String> =
    context.getSharedPreferences(SEARCH_PREFS, Context.MODE_PRIVATE)
        .getString(SEARCH_HISTORY_KEY, "")
        .orEmpty()
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

internal fun saveSearchHistory(context: Context, query: String): List<String> {
    val next = (listOf(query.trim()) + loadSearchHistory(context))
        .filter { it.isNotBlank() }
        .distinct()
        .take(20)
    saveSearchHistory(context, next)
    return next
}

internal fun saveSearchHistory(context: Context, history: List<String>) {
    context.getSharedPreferences(SEARCH_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(SEARCH_HISTORY_KEY, history.joinToString("\n"))
        .apply()
}

private const val SEARCH_PREFS = "library_search"
private const val SEARCH_HISTORY_KEY = "history"
