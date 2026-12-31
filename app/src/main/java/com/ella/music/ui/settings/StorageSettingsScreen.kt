package com.ella.music.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.MusicScope
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.toast
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun StorageSettingsScreen(
    onBack: () -> Unit,
    onNavigateToDownloads: () -> Unit,
    mainViewModel: MainViewModel,
    playerViewModel: PlayerViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = editorialSettingsPalette()
    val catalog by mainViewModel.librarySources.catalog.collectAsState()
    val downloadedRevision by mainViewModel.downloadedRevision.collectAsState()
    val downloadedCount = catalog.tracks(MusicScope.Downloads).size

    var refreshTick by remember { mutableIntStateOf(0) }
    var breakdown by remember { mutableStateOf(StorageBreakdown()) }
    var confirmClearOffline by remember { mutableStateOf(false) }

    LaunchedEffect(downloadedRevision, refreshTick) {
        breakdown = withContext(Dispatchers.IO) {
            computeStorageBreakdown(context.cacheDir)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        EditorialSettingsTopBar(
            title = stringResource(R.string.settings_ed_storage_title),
            showBackButton = true,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 110.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            EditorialSettingsCard {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.settings_ed_storage_used_label),
                        color = palette.muted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatStorageSize(breakdown.totalBytes),
                        color = palette.ink,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(palette.pillBg)
                    ) {
                        if (breakdown.totalBytes > 0L) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                if (breakdown.offlineFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .weight(breakdown.offlineFraction.coerceAtLeast(0.02f))
                                            .background(palette.accent)
                                    )
                                }
                                if (breakdown.cacheFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .weight(breakdown.cacheFraction.coerceAtLeast(0.02f))
                                            .background(palette.cacheBarBlue)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    StorageLegendRow(
                        dotColor = palette.accent,
                        label = "${stringResource(R.string.settings_ed_storage_offline_audio)} · ${stringResource(R.string.settings_ed_storage_offline_count, downloadedCount)}",
                        sizeText = formatStorageSize(breakdown.offlineAudioBytes),
                        palette = palette
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    StorageLegendRow(
                        dotColor = palette.cacheBarBlue,
                        label = stringResource(R.string.settings_ed_storage_cache),
                        sizeText = formatStorageSize(breakdown.cacheBytes),
                        palette = palette
                    )
                }
            }

            EditorialSectionHeader(title = stringResource(R.string.settings_ed_storage_section_manage))

            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_storage_view_downloads),
                    subtitle = stringResource(R.string.settings_ed_storage_view_downloads_summary, downloadedCount),
                    onClick = onNavigateToDownloads
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_storage_clear_cache),
                    subtitle = stringResource(R.string.settings_ed_storage_clear_cache_summary),
                    trailingValue = formatStorageSize(breakdown.cacheBytes),
                    showChevron = false,
                    onClick = {
                        scope.launch {
                            mainViewModel.clearCoverAndLyricCache()
                            playerViewModel.clearCoverAndLyricCache()
                            refreshTick++
                            context.toast(R.string.settings_ed_storage_clear_cache_done)
                        }
                    }
                )
                EditorialRowDivider()
                val hasOfflineAudio = downloadedCount > 0 || breakdown.offlineAudioBytes > 0L
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_storage_clear_offline),
                    subtitle = if (hasOfflineAudio) {
                        stringResource(R.string.settings_ed_storage_clear_offline_summary, downloadedCount)
                    } else {
                        stringResource(R.string.settings_ed_storage_clear_offline_empty)
                    },
                    isDanger = hasOfflineAudio,
                    enabled = hasOfflineAudio,
                    showChevron = false,
                    onClick = { confirmClearOffline = true }
                )
            }
        }
    }

    ConfirmDangerDialog(
        show = confirmClearOffline,
        title = stringResource(R.string.settings_ed_storage_clear_offline),
        message = stringResource(
            R.string.settings_ed_storage_clear_offline_confirm,
            downloadedCount,
            formatStorageSize(breakdown.offlineAudioBytes)
        ),
        onDismiss = { confirmClearOffline = false },
        onConfirm = {
            confirmClearOffline = false
            scope.launch {
                withContext(Dispatchers.IO) {
                    mainViewModel.clearRemoteAudioCache()
                }
                refreshTick++
                context.toast(R.string.settings_ed_storage_clear_offline_done)
            }
        }
    )
}

@Composable
private fun StorageLegendRow(
    dotColor: Color,
    label: String,
    sizeText: String,
    palette: EditorialSettingsPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = palette.muted,
                fontSize = 13.sp
            )
        }
        Text(
            text = sizeText,
            color = palette.ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
