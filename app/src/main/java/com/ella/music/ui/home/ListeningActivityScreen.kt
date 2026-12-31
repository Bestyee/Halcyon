package com.ella.music.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.CategoryResumeKeys
import com.ella.music.data.LibraryNormalizer
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.audioQualitySummary
import com.ella.music.data.hasStructuredAlbum
import com.ella.music.data.model.Song
import com.ella.music.ui.components.AudioQualityListBadge
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.RememberPlaybackSourceScreen
import com.ella.music.ui.components.SongMoreActionHost
import com.ella.music.ui.components.rememberSongDeleteRequester
import com.ella.music.ui.components.toast
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

internal enum class ListeningActivityGroup(val labelRes: Int) {
    Today(R.string.activity_group_today),
    Yesterday(R.string.activity_group_yesterday),
    ThisWeek(R.string.activity_group_this_week),
    Earlier(R.string.activity_group_earlier)
}

internal enum class ListeningRankRange(val labelRes: Int) {
    Days7(R.string.analytics_range_7d),
    Days30(R.string.activity_range_30d),
    ThisYear(R.string.analytics_range_cur_year),
    AllTime(R.string.analytics_range_all);

    fun cutoffMs(nowMs: Long): Long {
        if (this == AllTime) return 0L
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (this) {
            Days7 -> cal.add(Calendar.DAY_OF_YEAR, -7)
            Days30 -> cal.add(Calendar.DAY_OF_YEAR, -30)
            ThisYear -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
            }
            AllTime -> Unit
        }
        return cal.timeInMillis
    }
}

internal enum class ListeningRankMetric {
    Count,
    Duration
}

internal data class ListeningHistoryRow(
    val song: Song,
    val playedAtMs: Long,
    val matchingEntries: List<PlaybackHistoryEntry>,
    val group: ListeningActivityGroup
)

internal data class ListeningRankedRow(
    val song: Song,
    val playCount: Int,
    val listenedMs: Long
)

private fun resolveActivitySong(
    songsById: Map<Long, Song>,
    songs: List<Song>,
    songId: Long,
    title: String,
    artist: String,
    album: String
): Song? = songsById[songId] ?: songs.firstOrNull { candidate ->
    candidate.title.equals(title, ignoreCase = true) &&
        candidate.artist.equals(artist, ignoreCase = true) &&
        candidate.album.equals(album, ignoreCase = true)
}

internal fun classifyListeningGroup(playedAtMs: Long, nowMs: Long): ListeningActivityGroup {
    val startOfToday = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 86_400_000L
    val startOfWeek = startOfToday - 6L * 86_400_000L
    return when {
        playedAtMs >= startOfToday -> ListeningActivityGroup.Today
        playedAtMs >= startOfYesterday -> ListeningActivityGroup.Yesterday
        playedAtMs >= startOfWeek -> ListeningActivityGroup.ThisWeek
        else -> ListeningActivityGroup.Earlier
    }
}

/**
 * Deduplicates recent playback history by song, keeping only the latest play position per song
 * while retaining all historical entries for that song so removal deletes cleanly.
 */
internal fun buildDedupedListeningHistory(
    songs: List<Song>,
    history: List<PlaybackHistoryEntry>,
    nowMs: Long = System.currentTimeMillis()
): List<ListeningHistoryRow> {
    if (songs.isEmpty() || history.isEmpty()) return emptyList()
    val songsById = songs.associateBy(Song::id)
    val grouped = LinkedHashMap<Pair<Long, String>, MutableList<Pair<Song, PlaybackHistoryEntry>>>()
    history
        .sortedByDescending { it.playedAt }
        .forEach { entry ->
            val song = resolveActivitySong(songsById, songs, entry.songId, entry.title, entry.artist, entry.album)
                ?: return@forEach
            val key = song.id to song.path
            grouped.getOrPut(key) { mutableListOf() }.add(song to entry)
        }
    return grouped.values.map { pairs ->
        val firstSong = pairs.first().first
        val latestPlayedAt = pairs.maxOf { it.second.playedAt }
        ListeningHistoryRow(
            song = firstSong,
            playedAtMs = latestPlayedAt,
            matchingEntries = pairs.map { it.second },
            group = classifyListeningGroup(latestPlayedAt, nowMs)
        )
    }.sortedByDescending { it.playedAtMs }
}

/**
 * Builds Most Played rankings scoped by [range] and ordered by [metric].
 * Resolves against [songs] (`MusicScope.All`) so both Navidrome and phone local tracks participate.
 */
internal fun buildListeningRankingRows(
    songs: List<Song>,
    history: List<PlaybackHistoryEntry>,
    allTimeStats: List<SongPlaybackStats>,
    range: ListeningRankRange,
    metric: ListeningRankMetric,
    nowMs: Long = System.currentTimeMillis()
): List<ListeningRankedRow> {
    if (songs.isEmpty()) return emptyList()
    val songsById = songs.associateBy(Song::id)
    val cutoff = range.cutoffMs(nowMs)
    val countsBySong = LinkedHashMap<Pair<Long, String>, Triple<Song, Int, Long>>()

    history
        .asSequence()
        .filter { it.playedAt >= cutoff }
        .forEach { entry ->
            val song = resolveActivitySong(songsById, songs, entry.songId, entry.title, entry.artist, entry.album)
                ?: return@forEach
            val key = song.id to song.path
            val prev = countsBySong[key]
            val addCount = if (entry.playCounted) 1 else 0
            val addMs = entry.listenedMs.coerceAtLeast(0L)
            countsBySong[key] = Triple(
                song,
                (prev?.second ?: 0) + addCount,
                (prev?.third ?: 0L) + addMs
            )
        }

    if (range == ListeningRankRange.AllTime) {
        allTimeStats.forEach { stat ->
            val song = resolveActivitySong(songsById, songs, stat.songId, stat.title, stat.artist, stat.album)
                ?: return@forEach
            val key = song.id to song.path
            val prev = countsBySong[key]
            val mergedCount = maxOf(prev?.second ?: 0, stat.playCount)
            val mergedMs = maxOf(prev?.third ?: 0L, stat.listenedMs)
            countsBySong[key] = Triple(song, mergedCount, mergedMs)
        }
    }

    return countsBySong.values
        .map { (song, count, ms) -> ListeningRankedRow(song = song, playCount = count, listenedMs = ms) }
        .filter { row ->
            when (metric) {
                ListeningRankMetric.Count -> row.playCount > 0
                ListeningRankMetric.Duration -> row.listenedMs > 0L
            }
        }
        .sortedWith(
            when (metric) {
                ListeningRankMetric.Count -> compareByDescending<ListeningRankedRow> { it.playCount }
                    .thenByDescending { it.listenedMs }
                ListeningRankMetric.Duration -> compareByDescending<ListeningRankedRow> { it.listenedMs }
                    .thenByDescending { it.playCount }
            }
        )
}

internal fun formatListeningDurationCompact(
    listenedMs: Long,
    hoursMinutes: (Int, Int) -> String,
    minutesOnly: (Int) -> String
): String {
    val totalMinutes = (listenedMs / 60_000L).coerceAtLeast(1L).toInt()
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) hoursMinutes(hours, mins) else minutesOnly(totalMinutes)
}

@Composable
internal fun ListeningActivityScreen(
    initialTab: Int = 0,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onNavigateToLibrary: () -> Unit = {},
    onNavigateToPlayer: () -> Unit = {},
    onNavigateToAlbum: (Long) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {}
) {
    RememberPlaybackSourceScreen(CategoryResumeKeys.DASHBOARD)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
    val allSongs = remember(catalog) { catalog.tracks(MusicScope.All) }
    val recentHistory by mainViewModel.recentPlaybackHistory.collectAsState()
    val qualifiedHistory by mainViewModel.playbackHistory.collectAsState()
    val allTimeStats by mainViewModel.playbackStats.collectAsState()
    val currentSong by playerViewModel.currentSong.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val currentQueue by playerViewModel.playlist.collectAsState()
    val openPlayerOnPlay by mainViewModel.settingsManager.openPlayerOnPlay.collectAsState(initial = false)
    val requestDeleteSongs = rememberSongDeleteRequester(mainViewModel)

    var tab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var rankRange by rememberSaveable { mutableStateOf(ListeningRankRange.AllTime) }
    var rankMetric by rememberSaveable { mutableStateOf(ListeningRankMetric.Count) }
    var showMorePopup by remember { mutableStateOf(false) }
    var showRangePopup by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var actionSong by remember { mutableStateOf<Song?>(null) }
    var actionHistoryRow by remember { mutableStateOf<ListeningHistoryRow?>(null) }

    val nowMs = remember(recentHistory, qualifiedHistory, tab) { System.currentTimeMillis() }
    val recentRows = remember(allSongs, recentHistory, nowMs) {
        buildDedupedListeningHistory(songs = allSongs, history = recentHistory, nowMs = nowMs)
    }
    val groupedRecent = remember(recentRows) {
        ListeningActivityGroup.entries
            .map { group -> group to recentRows.filter { it.group == group } }
            .filter { (_, rows) -> rows.isNotEmpty() }
    }
    val rankedRows = remember(allSongs, qualifiedHistory, allTimeStats, rankRange, rankMetric, nowMs) {
        buildListeningRankingRows(
            songs = allSongs,
            history = qualifiedHistory,
            allTimeStats = allTimeStats,
            range = rankRange,
            metric = rankMetric,
            nowMs = nowMs
        )
    }

    val activeSongs = remember(tab, recentRows, rankedRows) {
        if (tab == 0) recentRows.map { it.song } else rankedRows.map { it.song }
    }
    val isCurrentQueueMatching = remember(activeSongs, currentQueue, tab) {
        activeSongs.isNotEmpty() && currentQueue.size == activeSongs.size && if (tab == 0) {
            val queueIds = currentQueue.mapTo(HashSet()) { it.id }
            activeSongs.all { it.id in queueIds }
        } else {
            activeSongs.indices.all { i -> currentQueue[i].id == activeSongs[i].id }
        }
    }

    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8 }
    }
    val isDark = browsePaper.luminance() < 0.5f
    val relativeLabels = remember(context) {
        RelativeTimeLabels(
            justNow = context.getString(R.string.home_time_just_now),
            minutesAgo = { context.getString(R.string.home_time_minutes_ago, it) },
            hoursAgo = { context.getString(R.string.home_time_hours_ago, it) },
            yesterday = context.getString(R.string.home_time_yesterday),
            daysAgo = { context.getString(R.string.home_time_days_ago, it) }
        )
    }
    val yesterdayTimeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun playFromList(queue: List<Song>, index: Int = 0, shuffle: Boolean = false) {
        if (queue.isEmpty()) return
        if (shuffle) {
            playerViewModel.setShuffledPlaylist(queue, resumeCategoryKey = CategoryResumeKeys.DASHBOARD)
        } else {
            playerViewModel.setPlaylist(queue, index, resumeCategoryKey = CategoryResumeKeys.DASHBOARD)
        }
        if (openPlayerOnPlay) onNavigateToPlayer()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(browsePaper)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky warm-editorial header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(browsePaper)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundAction(EllaIcons.ChevronBackward, R.string.common_back, action = onBack)
                    Label(
                        text = stringResource(R.string.activity_title),
                        size = 18.5f,
                        color = browseInk,
                        bold = true,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .clickable { scope.launch { listState.animateScrollToItem(0) } }
                    )
                    if (tab == 0 && recentRows.isNotEmpty()) {
                        Box {
                            RoundAction(Icons.Default.MoreHoriz, R.string.browse_details) { showMorePopup = true }
                            if (showMorePopup) {
                                BrowsePopup({ showMorePopup = false }) {
                                    MenuLine(
                                        title = stringResource(R.string.activity_clear_history),
                                        icon = EllaIcons.Delete
                                    ) {
                                        showMorePopup = false
                                        confirmClearHistory = true
                                    }
                                }
                            }
                        }
                    }
                }

                BrowseTabs(
                    tabs = listOf(R.string.home_tab_recent_played, R.string.home_tab_most_played),
                    selected = tab,
                    onTab = { next ->
                        tab = next
                        scope.launch { listState.scrollToItem(0) }
                    }
                ) {
                    if (tab == 0) {
                        Label(
                            text = stringResource(R.string.browse_count, recentRows.size),
                            size = 12f
                        )
                    } else {
                        Box {
                            val filtered = rankRange != ListeningRankRange.AllTime
                            val pillBg = when {
                                filtered && isDark -> Color(0xFF422222)
                                filtered -> Color(0xFFF9E6E4)
                                else -> browseInk.copy(alpha = 0.055f)
                            }
                            val pillFg = when {
                                filtered && isDark -> Color(0xFFFF9691)
                                filtered -> Color(0xFFB63F39)
                                else -> browseInk
                            }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .clickable { showRangePopup = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Label(stringResource(rankRange.labelRes), 12f, pillFg, true)
                                Icon(Icons.Default.ExpandMore, null, Modifier.size(15.dp), tint = pillFg)
                            }
                            if (showRangePopup) {
                                BrowsePopup({ showRangePopup = false }) {
                                    ListeningRankRange.entries.forEach { option ->
                                        MenuLine(
                                            title = stringResource(option.labelRes),
                                            icon = Icons.Default.Schedule,
                                            active = option == rankRange
                                        ) {
                                            rankRange = option
                                            showRangePopup = false
                                            scope.launch { listState.scrollToItem(0) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (scrolled) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(browseInk.copy(alpha = 0.07f))
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 148.dp)
            ) {
                if (tab == 0) {
                    if (recentRows.isEmpty()) {
                        item(key = "recent_empty") {
                            ActivityEmptyState(
                                title = stringResource(R.string.activity_empty_recent_title),
                                subtitle = stringResource(R.string.activity_empty_recent_sub),
                                actionLabel = stringResource(R.string.activity_go_library),
                                onAction = onNavigateToLibrary
                            )
                        }
                    } else {
                        item(key = "recent_controls") {
                            ActivityActionBar(
                                primaryLabel = stringResource(
                                    when {
                                        isCurrentQueueMatching && isPlaying -> R.string.common_pause
                                        isCurrentQueueMatching -> R.string.pl_resume
                                        else -> R.string.activity_play_recent
                                    }
                                ),
                                isPlayingPrimary = isCurrentQueueMatching && isPlaying,
                                onPrimaryClick = {
                                    if (isCurrentQueueMatching) playerViewModel.togglePlayPause()
                                    else playFromList(activeSongs, 0)
                                },
                                onShuffleClick = { playFromList(activeSongs, shuffle = true) },
                                trailing = null
                            )
                        }
                        groupedRecent.forEach { (group, rows) ->
                            item(key = "group_${group.name}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Label(stringResource(group.labelRes), 12.5f, browseMuted, true)
                                    Label(stringResource(R.string.browse_tracks, rows.size), 11.5f, browseMuted.copy(alpha = 0.72f))
                                }
                            }
                            itemsIndexed(
                                items = rows,
                                key = { _, row -> "recent_${row.song.id}_${row.song.path}" }
                            ) { _, row ->
                                val timeText = if (row.group == ListeningActivityGroup.Yesterday) {
                                    "${stringResource(R.string.home_time_yesterday)} ${yesterdayTimeFormat.format(Date(row.playedAtMs))}"
                                } else {
                                    formatHomeRelativeTime(row.playedAtMs, nowMs, relativeLabels)
                                }
                                val flatIndex = activeSongs.indexOfFirst { it.id == row.song.id && it.path == row.song.path }.coerceAtLeast(0)
                                ActivityTrackRow(
                                    song = row.song,
                                    catalog = catalog,
                                    mainViewModel = mainViewModel,
                                    isCurrent = currentSong?.id == row.song.id,
                                    rankNumber = null,
                                    statText = timeText,
                                    onPlay = {
                                        if (currentSong?.id == row.song.id && isCurrentQueueMatching) {
                                            playerViewModel.togglePlayPause()
                                        } else {
                                            playFromList(activeSongs, flatIndex)
                                        }
                                    },
                                    onMore = {
                                        actionSong = row.song
                                        actionHistoryRow = row
                                    }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "ranked_controls") {
                        ActivityActionBar(
                            primaryLabel = stringResource(
                                when {
                                    isCurrentQueueMatching && isPlaying -> R.string.common_pause
                                    isCurrentQueueMatching -> R.string.pl_resume
                                    else -> R.string.activity_play_chart
                                }
                            ),
                            isPlayingPrimary = isCurrentQueueMatching && isPlaying,
                            enabled = rankedRows.isNotEmpty(),
                            onPrimaryClick = {
                                if (isCurrentQueueMatching) playerViewModel.togglePlayPause()
                                else playFromList(activeSongs, 0)
                            },
                            onShuffleClick = { playFromList(activeSongs, shuffle = true) },
                            trailing = {
                                ActivityMetricSegment(
                                    selected = rankMetric,
                                    isDark = isDark,
                                    onSelect = { rankMetric = it }
                                )
                            }
                        )
                    }
                    if (rankedRows.isEmpty()) {
                        item(key = "ranked_empty") {
                            ActivityEmptyState(
                                title = stringResource(R.string.activity_empty_chart_title, stringResource(rankRange.labelRes)),
                                subtitle = stringResource(
                                    if (rankRange == ListeningRankRange.AllTime) {
                                        R.string.activity_empty_chart_sub_all_time
                                    } else {
                                        R.string.activity_empty_chart_sub
                                    }
                                ),
                                actionLabel = if (rankRange != ListeningRankRange.AllTime) {
                                    stringResource(R.string.activity_switch_all_time)
                                } else null,
                                onAction = { rankRange = ListeningRankRange.AllTime }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = rankedRows,
                            key = { _, row -> "rank_${row.song.id}_${row.song.path}" }
                        ) { index, row ->
                            val statText = when (rankMetric) {
                                ListeningRankMetric.Count -> stringResource(R.string.home_play_count_times, row.playCount)
                                ListeningRankMetric.Duration -> formatListeningDurationCompact(
                                    listenedMs = row.listenedMs,
                                    hoursMinutes = { h, m -> context.getString(R.string.activity_duration_hours_minutes, h, m) },
                                    minutesOnly = { m -> context.getString(R.string.activity_duration_minutes, m) }
                                )
                            }
                            ActivityTrackRow(
                                song = row.song,
                                catalog = catalog,
                                mainViewModel = mainViewModel,
                                isCurrent = currentSong?.id == row.song.id,
                                rankNumber = index + 1,
                                statText = statText,
                                onPlay = {
                                    if (currentSong?.id == row.song.id && isCurrentQueueMatching) {
                                        playerViewModel.togglePlayPause()
                                    } else {
                                        playFromList(activeSongs, index)
                                    }
                                },
                                onMore = {
                                    actionSong = row.song
                                    actionHistoryRow = null
                                }
                            )
                        }
                    }
                }
            }
        }

        SongMoreActionHost(
            actionSong = actionSong,
            mainViewModel = mainViewModel,
            playerViewModel = playerViewModel,
            onDismissAction = {
                actionSong = null
                actionHistoryRow = null
            },
            onNavigateToAlbum = onNavigateToAlbum,
            onNavigateToArtist = onNavigateToArtist,
            onDeleteSong = { song -> requestDeleteSongs(listOf(song)) },
            onDeleteSingleRecentPlayback = actionHistoryRow?.let { rowToRemove ->
                {
                    actionSong = null
                    actionHistoryRow = null
                    scope.launch {
                        mainViewModel.removeRecentPlaybackHistoryEntries(rowToRemove.matchingEntries)
                        context.toast(R.string.activity_removed_from_history)
                    }
                }
            }
        )

        ConfirmDangerDialog(
            show = confirmClearHistory,
            title = stringResource(R.string.activity_clear_history),
            message = stringResource(R.string.activity_clear_history_message),
            confirmText = stringResource(R.string.common_clear),
            onDismiss = { confirmClearHistory = false },
            onConfirm = {
                confirmClearHistory = false
                scope.launch {
                    mainViewModel.removeRecentPlaybackHistoryEntries(recentHistory)
                    context.toast(R.string.activity_cleared_history)
                }
            }
        )
    }
}

@Composable
private fun ActivityActionBar(
    primaryLabel: String,
    isPlayingPrimary: Boolean,
    enabled: Boolean = true,
    onPrimaryClick: () -> Unit,
    onShuffleClick: () -> Unit,
    trailing: (@Composable () -> Unit)?
) {
    val primaryBg = if (browseInk.luminance() > 0.5f) Color.White else Color(0xFF20232D)
    val primaryFg = if (browseInk.luminance() > 0.5f) Color(0xFF18191D) else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(CircleShape)
                .background(if (enabled) primaryBg else primaryBg.copy(alpha = 0.4f))
                .clickable(enabled = enabled, onClick = onPrimaryClick)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isPlayingPrimary) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = null,
                tint = primaryFg,
                modifier = Modifier.size(17.dp)
            )
            Label(primaryLabel, 13f, primaryFg, true)
        }
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(CircleShape)
                .background(browseInk.copy(alpha = 0.065f))
                .clickable(enabled = enabled, onClick = onShuffleClick)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = null,
                tint = browseInk,
                modifier = Modifier.size(16.dp)
            )
            Label(stringResource(R.string.activity_shuffle_short), 13f, browseInk, true)
        }
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
private fun ActivityMetricSegment(
    selected: ListeningRankMetric,
    isDark: Boolean,
    onSelect: (ListeningRankMetric) -> Unit
) {
    val activeBg = if (isDark) Color(0xFF282B36) else Color.White
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(browseInk.copy(alpha = 0.065f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(
            ListeningRankMetric.Count to R.string.activity_metric_count,
            ListeningRankMetric.Duration to R.string.activity_metric_duration
        ).forEach { (metric, labelRes) ->
            val active = selected == metric
            Box(
                modifier = Modifier
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(if (active) activeBg else Color.Transparent)
                    .clickable { onSelect(metric) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Label(
                    text = stringResource(labelRes),
                    size = 12f,
                    color = if (active) browseInk else browseMuted,
                    bold = active
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActivityTrackRow(
    song: Song,
    catalog: MusicCatalog,
    mainViewModel: MainViewModel,
    isCurrent: Boolean,
    rankNumber: Int?,
    statText: String,
    onPlay: () -> Unit,
    onMore: () -> Unit
) {
    val badge by produceState<String?>(null, song) {
        value = withContext(Dispatchers.IO) {
            runCatching { audioQualitySummary(mainViewModel.getAudioQualityInfo(song)).listTag }.getOrNull()
        }
    }
    val displayArtist = LibraryNormalizer.cleanedArtistText(song.artist)
        .ifBlank { stringResource(R.string.player_unknown_artist) }
        .replace(" • ", " · ")
    val displayPlace = LibraryNormalizer.cleanedAlbumText(song.album)
        .ifBlank { catalog.folderOf(song) }
    val subLine = listOf(displayArtist, displayPlace).filter(String::isNotBlank).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onPlay, onLongClick = onMore)
            .padding(start = 18.dp, end = 10.dp)
            .height(63.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rankNumber != null) {
            Box(
                modifier = Modifier.width(26.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (isCurrent) {
                    Icon(Icons.Default.Equalizer, null, Modifier.size(18.dp), tint = browseRed)
                } else {
                    Label(
                        text = rankNumber.toString().padStart(2, '0'),
                        size = 13.5f,
                        color = if (rankNumber <= 3) browseRed else browseMuted,
                        bold = true
                    )
                }
            }
        }
        BrowseCover(
            song = song,
            vm = mainViewModel,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        ) {
            Label(song.title, 14.5f, if (isCurrent) browseRed else browseInk, true)
            Row(
                modifier = Modifier.padding(top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (song.id in catalog.downloaded) {
                    Icon(EllaIcons.Download, stringResource(R.string.browse_downloads), Modifier.size(13.dp), tint = browseGreen)
                }
                if (catalog.local(song)) {
                    Icon(Icons.Default.Smartphone, stringResource(R.string.browse_phone), Modifier.size(13.dp), tint = Color(0xFF597BD1))
                }
                badge?.takeIf(String::isNotBlank)?.let { AudioQualityListBadge(it) }
                Label(subLine, 12f)
            }
        }
        if (statText.isNotBlank()) {
            Label(statText, 12f, browseMuted)
            Spacer(Modifier.width(2.dp))
        }
        RoundAction(Icons.Default.MoreVert, R.string.browse_details, size = 34, action = onMore)
    }
}

@Composable
private fun ActivityEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val buttonBg = if (browseInk.luminance() > 0.5f) Color.White else Color(0xFF20232D)
    val buttonFg = if (browseInk.luminance() > 0.5f) Color(0xFF18191D) else Color.White
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = null,
            tint = browseMuted.copy(alpha = 0.7f),
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = browseInk,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = browseMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        if (!actionLabel.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(buttonBg)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Label(actionLabel, 13f, buttonFg, true)
            }
        }
    }
}
