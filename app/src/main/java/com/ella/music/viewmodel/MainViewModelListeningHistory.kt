package com.ella.music.viewmodel

import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.model.Song
import java.util.Locale

/**
 * Keeps local and Last.fm records as two sources until presentation time.  This avoids copying
 * remote history into the local database and lets the source selector remain reversible.
 */
internal fun mergePlaybackHistorySources(
    local: List<PlaybackHistoryEntry>,
    remote: List<PlaybackHistoryEntry>
): List<PlaybackHistoryEntry> {
    val retained = ArrayList<PlaybackHistoryEntry>(local.size + remote.size)
    val occupiedBuckets = HashSet<String>(local.size * 3)

    fun bucketKey(entry: PlaybackHistoryEntry, bucket: Long): String =
        "${entry.historyFingerprint()}@$bucket"

    local.sortedByDescending(PlaybackHistoryEntry::playedAt).forEach { entry ->
        retained += entry
        val baseBucket = entry.playedAt / HISTORY_DEDUP_WINDOW_MS
        (-1L..1L).forEach { offset -> occupiedBuckets += bucketKey(entry, baseBucket + offset) }
    }
    remote.sortedByDescending(PlaybackHistoryEntry::playedAt).forEach { entry ->
        val baseBucket = entry.playedAt / HISTORY_DEDUP_WINDOW_MS
        if (bucketKey(entry, baseBucket) !in occupiedBuckets) {
            retained += entry
            (-1L..1L).forEach { offset -> occupiedBuckets += bucketKey(entry, baseBucket + offset) }
        }
    }
    return retained.sortedByDescending(PlaybackHistoryEntry::playedAt)
}

internal fun mergeDailyListenMs(
    local: Map<String, Long>,
    remote: Map<String, Long>
): Map<String, Long> = buildMap {
    local.forEach { (date, duration) -> put(date, duration.coerceAtLeast(0L)) }
    remote.forEach { (date, duration) ->
        put(date, (get(date) ?: 0L) + duration.coerceAtLeast(0L))
    }
}.toSortedMap()

private fun PlaybackHistoryEntry.historyFingerprint(): String =
    listOf(title, artist, album).joinToString("|") { it.historyKeyPart() }

private fun String.historyKeyPart(): String =
    trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

private const val HISTORY_DEDUP_WINDOW_MS = 120_000L
