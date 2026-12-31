package com.ella.music.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.BuildConfig
import com.ella.music.R
import com.ella.music.data.MusicCatalog
import com.ella.music.data.MusicScope
import com.ella.music.data.PhoneScan
import com.ella.music.data.SettingsManager
import com.ella.music.player.BluetoothAutoPlayReceiver
import com.ella.music.resetPlatformApplicationLocale
import com.ella.music.syncPlatformApplicationLocale
import com.ella.music.ui.components.toast
import com.ella.music.ui.home.PhoneSettings
import com.ella.music.viewmodel.MainViewModel
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun SettingsScreen(
    onNavigateToAbout: () -> Unit,
    onNavigateToNavidromeSettings: () -> Unit = {},
    onNavigateToSearchPage: (String) -> Unit = {},
    onNavigateToSearchAppearancePage: (String) -> Unit = {},
    onNavigateToAppearanceSettings: () -> Unit = {},
    onNavigateToLibrarySettings: () -> Unit = {},
    onNavigateToIntegrationSettings: () -> Unit = {},
    onNavigateToLyricSettings: () -> Unit = {},
    onNavigateToAudioSettings: () -> Unit = {},
    onNavigateToBackupSettings: () -> Unit = {},
    onNavigateToLogs: () -> Unit = {},
    onNavigateToBottomNavigationSettings: () -> Unit = onNavigateToAppearanceSettings,
    onNavigateToPlayerShortcutSettings: (String) -> Unit = { onNavigateToAppearanceSettings() },
    onNavigateToHomeDisplaySettings: (String) -> Unit = { onNavigateToAppearanceSettings() },
    onNavigateToScanFolders: () -> Unit = onNavigateToLibrarySettings,
    onNavigateToHighlightedScanFolders: (String) -> Unit = { onNavigateToScanFolders() },
    onNavigateToLyricFont: () -> Unit = onNavigateToLyricSettings,
    onNavigateToLyricPluginSources: () -> Unit = onNavigateToLyricSettings,
    onNavigateToHighlightedLyricSettings: (String) -> Unit = { onNavigateToLyricSettings() },
    onNavigateToHighlightedAppearanceSettings: (String) -> Unit = { onNavigateToAppearanceSettings() },
    onNavigateToHighlightedLibrarySettings: (String) -> Unit = { onNavigateToLibrarySettings() },
    onNavigateToHighlightedIntegrationSettings: (String) -> Unit = { onNavigateToIntegrationSettings() },
    onNavigateToHighlightedAudioSettings: (String) -> Unit = { onNavigateToAudioSettings() },
    onNavigateToHighlightedBackupSettings: (String) -> Unit = { onNavigateToBackupSettings() },
    onNavigateToEqualizer: () -> Unit = onNavigateToAudioSettings,
    onNavigateToHighlightedEqualizer: (String) -> Unit = { onNavigateToEqualizer() },
    onNavigateToCoverMediaSettings: () -> Unit = onNavigateToAppearanceSettings,
    onNavigateToHighlightedCoverMediaSettings: (String) -> Unit = { onNavigateToCoverMediaSettings() },
    onNavigateToSetupWizard: () -> Unit = {},
    onNavigateToMaintenance: () -> Unit = {},
    onNavigateToOther: () -> Unit = {},
    onNavigateToExperimental: () -> Unit = {},
    onBack: () -> Unit = {},
    showBackButton: Boolean = true,
    mainViewModel: MainViewModel? = null,
    playerViewModel: PlayerViewModel? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val palette = editorialSettingsPalette()
    val scrollState = rememberSettingsScrollState("settings_root")

    // Live source & storage state
    val navidromeServers by settingsManager.navidromeServers.collectAsState(initial = emptyList())
    val navidromeActiveId by settingsManager.navidromeActiveServerId.collectAsState(initial = "")
    val catalogState = mainViewModel?.librarySources?.catalog?.collectAsState()
    val scanState = mainViewModel?.librarySources?.scan?.collectAsState()
    val downloadedRevisionState = mainViewModel?.downloadedRevision?.collectAsState()
    val catalog = catalogState?.value ?: MusicCatalog(emptyList())
    val scan = scanState?.value ?: PhoneScan(emptySet(), false)
    val downloadedRevision = downloadedRevisionState?.value ?: 0L

    var storageBreakdown by remember { mutableStateOf(StorageBreakdown()) }
    LaunchedEffect(downloadedRevision) {
        storageBreakdown = withContext(Dispatchers.IO) {
            computeStorageBreakdown(context.cacheDir)
        }
    }

    var showPhoneSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showPlayerStyleSheet by rememberSaveable { mutableStateOf(false) }

    // Playback preferences
    val replayGainMode by settingsManager.replayGainMode.collectAsStateSeeded(initial = SettingsManager.REPLAY_GAIN_OFF)
    val bluetoothAutoPlay by settingsManager.bluetoothAutoPlay.collectAsStateSeeded(initial = false)
    val openPlayerOnPlay by settingsManager.openPlayerOnPlay.collectAsStateSeeded(initial = false)
    val audioFocusDisabled by settingsManager.audioFocusDisabled.collectAsStateSeeded(initial = false)

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        scope.launch { settingsManager.setBluetoothAutoPlay(granted) }
        if (!granted) {
            context.toast(R.string.settings_bluetooth_auto_play_permission_denied)
        }
    }

    // Appearance & Lyrics preferences
    val themeMode by settingsManager.themeMode.collectAsStateSeeded(initial = 0)
    val playerPageStyle by settingsManager.playerPageStyle.collectAsStateSeeded(
        initial = SettingsManager.DEFAULT_PLAYER_PAGE_STYLE
    )
    val appLanguage by settingsManager.appLanguage.collectAsStateSeeded(
        initial = SettingsManager.APP_LANGUAGE_SYSTEM
    )
    val lyricCompactPrimaryTextSize by settingsManager.lyricCompactPrimaryTextSize.collectAsStateSeeded(
        initial = SettingsManager.LYRIC_COMPACT_PRIMARY_TEXT_SIZE_DEFAULT_SP
    )
    val globalCjkFontName by settingsManager.globalCjkFontName.collectAsStateSeeded(initial = "")
    val globalCjkFontPath by settingsManager.globalCjkFontPath.collectAsStateSeeded(initial = "")
    val legacyCjkFontName by settingsManager.lyricCjkFontName.collectAsStateSeeded(initial = "")
    val globalWesternFontName by settingsManager.globalWesternFontName.collectAsStateSeeded(initial = "")
    val globalWesternFontPath by settingsManager.globalWesternFontPath.collectAsStateSeeded(initial = "")
    val legacyWesternFontName by settingsManager.lyricWesternFontName.collectAsStateSeeded(initial = "")
    val liveUpdateLyricEnabled by settingsManager.liveUpdateLyricEnabled.collectAsStateSeeded(initial = false)
    val bluetoothLyricEnabled by settingsManager.bluetoothLyricEnabled.collectAsStateSeeded(initial = false)

    val replayGainLabels = listOf(
        stringResource(R.string.settings_replay_gain_off),
        stringResource(R.string.settings_replay_gain_track),
        stringResource(R.string.settings_replay_gain_album),
        stringResource(R.string.settings_replay_gain_auto)
    )
    val themeLabels = listOf(
        stringResource(R.string.theme_follow_system),
        stringResource(R.string.theme_light),
        stringResource(R.string.theme_dark)
    )
    val languageOptions = listOf(
        SettingsManager.APP_LANGUAGE_SYSTEM to stringResource(R.string.settings_language_system),
        SettingsManager.APP_LANGUAGE_ZH_CN to stringResource(R.string.settings_language_simplified_chinese),
        SettingsManager.APP_LANGUAGE_EN to stringResource(R.string.settings_language_english)
    )
    val selectedLanguageIndex = languageOptions.indexOfFirst { it.first == appLanguage }.takeIf { it >= 0 } ?: 0
    val lyricSizeLabels = listOf(
        stringResource(R.string.settings_ed_lyric_size_small),
        stringResource(R.string.settings_ed_lyric_size_standard),
        stringResource(R.string.settings_ed_lyric_size_large)
    )
    val selectedLyricSizePreset = lyricSizePresetFor(lyricCompactPrimaryTextSize)

    val systemDefaultFontLabel = stringResource(R.string.settings_lyric_font_system_default)
    val activeCjkFont = when {
        globalCjkFontPath == "system_default" -> systemDefaultFontLabel
        else -> globalCjkFontName.ifBlank { legacyCjkFontName.ifBlank { "MiSans Bold" } }
    }
    val activeWesternFont = when {
        globalWesternFontPath == "system_default" -> systemDefaultFontLabel
        else -> globalWesternFontName.ifBlank { legacyWesternFontName.ifBlank { "Inter Bold" } }
    }
    val activeFontDisplay = if (activeCjkFont == activeWesternFont) {
        activeCjkFont
    } else {
        "$activeCjkFont · $activeWesternFont"
    }

    val activeServerName = resolveActiveNavidromeDisplayName(navidromeServers, navidromeActiveId)
    val serverCount = catalog.tracks(MusicScope.Server).size
    val downloadedCount = catalog.tracks(MusicScope.Downloads).size
    val phoneEnabled = scan.system || scan.folders.isNotEmpty()
    val phoneSubtitle = when {
        scan.active -> stringResource(R.string.settings_ed_phone_scanning)
        scan.system -> stringResource(R.string.settings_ed_phone_system, scan.songs.size)
        scan.folders.isNotEmpty() -> stringResource(
            R.string.settings_ed_phone_folders,
            scan.folders.size,
            scan.songs.size
        )
        else -> stringResource(R.string.settings_ed_phone_disabled)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        EditorialSettingsTopBar(
            title = stringResource(R.string.settings),
            showBackButton = showBackButton,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
        ) {
            // 1. Sources & Storage
            EditorialSectionHeader(title = stringResource(R.string.settings_ed_section_sources))
            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_navidrome_title),
                    subtitle = if (activeServerName != null) {
                        stringResource(R.string.settings_ed_navidrome_connected, activeServerName, serverCount)
                    } else {
                        stringResource(R.string.settings_ed_navidrome_unconfigured)
                    },
                    statusDotColor = if (activeServerName != null) palette.statusGreen else palette.muted.copy(alpha = 0.5f),
                    onClick = onNavigateToNavidromeSettings
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_phone_title),
                    subtitle = phoneSubtitle,
                    statusDotColor = if (phoneEnabled) palette.statusGreen else palette.muted.copy(alpha = 0.5f),
                    onClick = {
                        if (mainViewModel != null) {
                            showPhoneSettingsSheet = true
                        } else {
                            onNavigateToScanFolders()
                        }
                    }
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_storage_title),
                    subtitle = stringResource(
                        R.string.settings_ed_storage_summary,
                        downloadedCount,
                        formatStorageSize(storageBreakdown.offlineAudioBytes),
                        formatStorageSize(storageBreakdown.cacheBytes)
                    ),
                    onClick = onNavigateToMaintenance
                )
            }

            // 2. Playback
            EditorialSectionHeader(title = stringResource(R.string.settings_ed_section_playback))
            EditorialSettingsCard {
                EditorialDropdownRow(
                    title = stringResource(R.string.settings_replay_gain),
                    subtitle = stringResource(R.string.settings_ed_replay_gain_subtitle),
                    options = replayGainLabels,
                    selectedIndex = replayGainMode.coerceIn(replayGainLabels.indices),
                    onSelect = { index ->
                        scope.launch { settingsManager.setReplayGainMode(index) }
                    }
                )
                EditorialRowDivider()
                EditorialSwitchRow(
                    title = stringResource(R.string.settings_bluetooth_auto_play),
                    subtitle = stringResource(R.string.settings_ed_bt_autoplay_subtitle),
                    checked = bluetoothAutoPlay,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            scope.launch { settingsManager.setBluetoothAutoPlay(false) }
                        } else if (
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            !BluetoothAutoPlayReceiver.hasBluetoothConnectPermission(context)
                        ) {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            scope.launch { settingsManager.setBluetoothAutoPlay(true) }
                        }
                    }
                )
                EditorialRowDivider()
                EditorialSwitchRow(
                    title = stringResource(R.string.settings_ed_open_player_title),
                    subtitle = stringResource(R.string.settings_ed_open_player_subtitle),
                    checked = openPlayerOnPlay,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsManager.setOpenPlayerOnPlay(enabled) }
                    }
                )
                EditorialRowDivider()
                EditorialSwitchRow(
                    title = stringResource(R.string.settings_ed_mix_audio_title),
                    subtitle = stringResource(R.string.settings_ed_mix_audio_subtitle),
                    checked = audioFocusDisabled,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsManager.setAudioFocusDisabled(enabled) }
                    }
                )
            }

            // 3. Appearance & Lyrics
            EditorialSectionHeader(title = stringResource(R.string.settings_ed_section_appearance_lyrics))
            EditorialSettingsCard {
                EditorialDropdownRow(
                    title = stringResource(R.string.settings_ed_theme_title),
                    options = themeLabels,
                    selectedIndex = themeMode.coerceIn(themeLabels.indices),
                    onSelect = { index ->
                        scope.launch { settingsManager.setThemeMode(index) }
                    }
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_player_style_title),
                    trailingValue = stringResource(playerStyleLabelRes(playerPageStyle)),
                    trailingPill = true,
                    onClick = { showPlayerStyleSheet = true }
                )
                EditorialRowDivider()
                EditorialDropdownRow(
                    title = stringResource(R.string.settings_language),
                    options = languageOptions.map { it.second },
                    selectedIndex = selectedLanguageIndex,
                    onSelect = { index ->
                        languageOptions.getOrNull(index)?.first?.let { language ->
                            scope.launch {
                                settingsManager.setAppLanguage(language)
                                if (language == SettingsManager.APP_LANGUAGE_SYSTEM) {
                                    context.resetPlatformApplicationLocale()
                                } else {
                                    context.syncPlatformApplicationLocale(language)
                                }
                            }
                        }
                    }
                )
                EditorialRowDivider()
                EditorialSegmentedRow(
                    title = stringResource(R.string.settings_ed_lyric_size_title),
                    subtitle = stringResource(R.string.settings_ed_lyric_size_subtitle),
                    options = lyricSizeLabels,
                    selectedIndex = selectedLyricSizePreset.ordinal,
                    onSelect = { index ->
                        val preset = LyricSizePreset.entries.getOrElse(index) { LyricSizePreset.Standard }
                        scope.launch {
                            settingsManager.setLyricFontScale(100)
                            settingsManager.setLyricSecondaryFontScale(100)
                            settingsManager.setLyricCompactPrimaryTextSize(preset.primarySp)
                            settingsManager.setLyricCompactSecondaryTextSize(preset.secondarySp)
                            settingsManager.setLyricWidePrimaryTextSize(preset.primarySp)
                            settingsManager.setLyricWideSecondaryTextSize(preset.secondarySp)
                        }
                    }
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.settings_lyric_font),
                    subtitle = stringResource(R.string.settings_ed_lyric_font_subtitle, activeFontDisplay),
                    onClick = onNavigateToLyricFont
                )
                EditorialRowDivider()
                EditorialSwitchRow(
                    title = stringResource(R.string.settings_ed_live_lyric_title),
                    subtitle = stringResource(R.string.settings_ed_live_lyric_subtitle),
                    checked = liveUpdateLyricEnabled,
                    onCheckedChange = { enabled ->
                        playerViewModel?.setLiveUpdateLyricEnabled(enabled)
                            ?: scope.launch { settingsManager.setLiveUpdateLyricEnabled(enabled) }
                    }
                )
                EditorialRowDivider()
                EditorialSwitchRow(
                    title = stringResource(R.string.settings_ed_bt_lyric_title),
                    subtitle = stringResource(R.string.settings_ed_bt_lyric_subtitle),
                    checked = bluetoothLyricEnabled,
                    onCheckedChange = { enabled ->
                        playerViewModel?.setBluetoothLyricEnabled(enabled)
                            ?: scope.launch { settingsManager.setBluetoothLyricEnabled(enabled) }
                    }
                )
            }

            // 4. About
            EditorialSectionHeader(title = stringResource(R.string.settings_ed_section_about))
            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.about_ed_title),
                    trailingValue = "v${BuildConfig.VERSION_NAME}",
                    onClick = onNavigateToAbout
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.welcome_reopen),
                    onClick = onNavigateToSetupWizard
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.settings_ed_footer_note),
                color = palette.muted.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
            )
        }
    }

    if (showPhoneSettingsSheet && mainViewModel != null) {
        PhoneSettings(
            sources = mainViewModel.librarySources,
            scan = scan,
            catalog = catalog,
            close = { showPhoneSettingsSheet = false }
        )
    }

    PlayerStylePickerSheet(
        show = showPlayerStyleSheet,
        currentStyle = playerPageStyle,
        onSelect = { style ->
            scope.launch { settingsManager.setPlayerPageStyle(style) }
        },
        onDismiss = { showPlayerStyleSheet = false }
    )
}
