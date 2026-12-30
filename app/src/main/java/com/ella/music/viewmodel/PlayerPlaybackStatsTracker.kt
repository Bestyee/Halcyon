package com.ella.music.viewmodel

import com.ella.music.data.PlaybackStatsStore
import com.ella.music.data.model.Song

internal class PlayerPlaybackStatsTracker(
    private val playbackStatsStore: PlaybackStatsStore,
    private val onPlayCounted: (Song) -> Unit = {}
) {
    private var statsSongId: Long? = null
    private var statsSong: Song? = null
    private var playCountedSongId: Long? = null
    private var recentRecordedSongId: Long? = null
    private var recentRecordedEntryId: String? = null
    private var pendingListenMs = 0L
    private var sessionListenMs = 0L
    private var lastStatsTickMs = 0L

    suspend fun update(
        nowMs: Long,
        song: Song?,
        isPlaying: Boolean,
        countThresholdPercent: Int,
        countThresholdDurationMs: Long
    ) {
        val songId = song?.id

        if (songId != statsSongId || song?.playbackSourceKey != statsSong?.playbackSourceKey) {
            flush()
            statsSongId = songId
            statsSong = song
            playCountedSongId = null
            recentRecordedSongId = null
            recentRecordedEntryId = null
            sessionListenMs = 0L
            lastStatsTickMs = nowMs
            return
        }

        if (song != null && isPlaying) {
            if (recentRecordedSongId != song.id) {
                recentRecordedEntryId = playbackStatsStore.recordRecent(song)
                recentRecordedSongId = song.id
            }
            val elapsedMs = if (lastStatsTickMs > 0L) {
                (nowMs - lastStatsTickMs).coerceIn(0L, 1500L)
            } else {
                0L
            }
            if (lastStatsTickMs > 0L) {
                pendingListenMs += elapsedMs
                sessionListenMs += elapsedMs
            }
            val countThresholdMs = playbackCountThresholdMs(
                songDurationMs = song.duration,
                percent = countThresholdPercent,
                durationMs = countThresholdDurationMs
            )
            if (playCountedSongId != song.id && sessionListenMs >= countThresholdMs) {
                val counted = playbackStatsStore.recordPlay(song, recentRecordedEntryId)
                if (counted) onPlayCounted(song)
                playCountedSongId = song.id
            }
            if (pendingListenMs >= 5000L) {
                playbackStatsStore.addListenTime(song, pendingListenMs, recentRecordedEntryId)
                pendingListenMs = 0L
            }
        } else {
            flush()
        }
        lastStatsTickMs = nowMs
    }

    fun takePendingFlush(): PlayerPlaybackStatsPendingFlush? {
        val song = statsSong
        val listenedMs = pendingListenMs
        pendingListenMs = 0L
        return if (song != null && recentRecordedSongId == song.id && listenedMs > 0L) {
            PlayerPlaybackStatsPendingFlush(song, recentRecordedEntryId, listenedMs)
        } else {
            null
        }
    }

    private suspend fun flush() {
        val song = statsSong
        if (song != null && recentRecordedSongId == song.id && pendingListenMs > 0L) {
            playbackStatsStore.addListenTime(song, pendingListenMs, recentRecordedEntryId)
        }
        pendingListenMs = 0L
    }
}

/** Counts a play after either configured condition is met, matching issue #419. */
internal fun playbackCountThresholdMs(songDurationMs: Long, percent: Int, durationMs: Long): Long {
    val safePercent = percent.coerceIn(0, 100)
    val safeDurationMs = durationMs.coerceIn(0L, 360_000L)
    val percentageThresholdMs = if (safePercent == 0) {
        0L
    } else if (songDurationMs > 0L) {
        (songDurationMs * safePercent / 100L).coerceAtLeast(1L)
    } else {
        Long.MAX_VALUE
    }
    return minOf(percentageThresholdMs, safeDurationMs)
}

internal data class PlayerPlaybackStatsPendingFlush(
    val song: Song,
    val historyEntryId: String?,
    val listenedMs: Long
)
