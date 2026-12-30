package com.ella.music.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.EllaSpinnerPreference
import com.ella.music.viewmodel.PlayerViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
internal fun SettingsLiveUpdateLyricControls(
    playerViewModel: PlayerViewModel?,
    highlightKey: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val enabled by settingsManager.liveUpdateLyricEnabled.collectAsStateSeeded(initial = false)
    val mode by settingsManager.liveUpdateLyricMode.collectAsState(
        initial = SettingsManager.LIVE_UPDATE_LYRIC_MODE_ORIGINAL
    )
    val displayMode by settingsManager.liveUpdateLyricDisplayMode.collectAsState(
        initial = SettingsManager.LIVE_UPDATE_LYRIC_DISPLAY_MODE_COMPACT
    )
    val secondaryMode by settingsManager.liveUpdateLyricSecondaryMode.collectAsState(
        initial = SettingsManager.LIVE_UPDATE_LYRIC_SECONDARY_MODE_SONG
    )
    val labels = listOf(
        stringResource(R.string.settings_live_update_lyric_original),
        stringResource(R.string.settings_live_update_lyric_translation),
        stringResource(R.string.settings_live_update_lyric_pronunciation)
    )
    val entries = remember(labels) { labels.map { DropdownItem(title = it) } }
    val selectedMode = mode.coerceIn(0, labels.lastIndex)

    val displayLabels = listOf(
        stringResource(R.string.settings_live_update_lyric_display_compact),
        stringResource(R.string.settings_live_update_lyric_display_full)
    )
    val displayEntries = remember(displayLabels) { displayLabels.map { DropdownItem(title = it) } }
    val selectedDisplayMode = displayMode.coerceIn(0, displayLabels.lastIndex)

    val secondaryLabels = listOf(
        stringResource(R.string.settings_live_update_lyric_secondary_song),
        stringResource(R.string.settings_live_update_lyric_secondary_translation),
        stringResource(R.string.settings_live_update_lyric_secondary_pronunciation)
    )
    val secondaryEntries = remember(secondaryLabels) { secondaryLabels.map { DropdownItem(title = it) } }
    val selectedSecondaryMode = secondaryMode.coerceIn(0, secondaryLabels.lastIndex)

    SettingsFocusAnchor(active = highlightKey == "live_update_lyric") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_enable_live_update_lyric) {
        SwitchPreference(
            title = stringResource(R.string.settings_enable_live_update_lyric),
            summary = stringResource(R.string.settings_enable_live_update_lyric_summary),
            checked = enabled,
            onCheckedChange = { nextEnabled ->
                playerViewModel?.setLiveUpdateLyricEnabled(nextEnabled)
                    ?: scope.launch { settingsManager.setLiveUpdateLyricEnabled(nextEnabled) }
            }
        )
        } // search-anchor:end
    }

    if (enabled /* search-reveal */ || SettingsSearchFocus.reveals(R.string.settings_live_update_lyric_content, R.string.settings_live_update_lyric_display, R.string.settings_live_update_lyric_secondary)) {
        SettingsFocusAnchor(active = highlightKey == "live_update_lyric_content") {
            // search-anchor:start
            SettingsSearchAnchor(R.string.settings_live_update_lyric_content) {
            EllaSpinnerPreference(
                title = stringResource(R.string.settings_live_update_lyric_content),
                summary = stringResource(R.string.settings_live_update_lyric_content_summary),
                items = entries,
                selectedIndex = selectedMode,
                onSelectedIndexChange = { index ->
                    playerViewModel?.setLiveUpdateLyricMode(index)
                        ?: scope.launch { settingsManager.setLiveUpdateLyricMode(index) }
                }
            )
            } // search-anchor:end
        }

        SettingsFocusAnchor(active = highlightKey == "live_update_lyric_display") {
            // search-anchor:start
            SettingsSearchAnchor(R.string.settings_live_update_lyric_display) {
            EllaSpinnerPreference(
                title = stringResource(R.string.settings_live_update_lyric_display),
                summary = stringResource(R.string.settings_live_update_lyric_display_summary),
                items = displayEntries,
                selectedIndex = selectedDisplayMode,
                onSelectedIndexChange = { index ->
                    playerViewModel?.setLiveUpdateLyricDisplayMode(index)
                        ?: scope.launch { settingsManager.setLiveUpdateLyricDisplayMode(index) }
                }
            )
            } // search-anchor:end
        }

        SettingsFocusAnchor(active = highlightKey == "live_update_lyric_secondary") {
            // search-anchor:start
            SettingsSearchAnchor(R.string.settings_live_update_lyric_secondary) {
            EllaSpinnerPreference(
                title = stringResource(R.string.settings_live_update_lyric_secondary),
                summary = stringResource(R.string.settings_live_update_lyric_secondary_summary),
                items = secondaryEntries,
                selectedIndex = selectedSecondaryMode,
                onSelectedIndexChange = { index ->
                    playerViewModel?.setLiveUpdateLyricSecondaryMode(index)
                        ?: scope.launch { settingsManager.setLiveUpdateLyricSecondaryMode(index) }
                }
            )
            } // search-anchor:end
        }
    }
}

@Composable
internal fun SettingsLyricOutputControls(
    playerViewModel: PlayerViewModel?,
    highlightKey: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val bluetoothLyricEnabled by settingsManager.bluetoothLyricEnabled.collectAsStateSeeded(initial = false)
    val bluetoothLyricTranslation by settingsManager.bluetoothLyricTranslation.collectAsStateSeeded(initial = true)
    val bluetoothLyricPronunciation by settingsManager.bluetoothLyricPronunciation.collectAsStateSeeded(initial = false)
    val labels = rememberLyricSecondaryLabels()
    val entries = remember(labels) { labels.map { DropdownItem(title = it) } }

    SettingsFocusAnchor(active = highlightKey == "lyric_output") {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_enable_bluetooth_lyric) {
        SwitchPreference(
            title = stringResource(R.string.settings_enable_bluetooth_lyric),
            summary = stringResource(R.string.settings_enable_bluetooth_lyric_summary),
            checked = bluetoothLyricEnabled,
            onCheckedChange = { enabled ->
                playerViewModel?.setBluetoothLyricEnabled(enabled)
                    ?: scope.launch { settingsManager.setBluetoothLyricEnabled(enabled) }
            }
        )
        } // search-anchor:end
    }

    if (bluetoothLyricEnabled /* search-reveal */ || SettingsSearchFocus.reveals(R.string.settings_secondary_delivery_content)) {
        // search-anchor:start
        SettingsSearchAnchor(R.string.settings_secondary_delivery_content) {
        EllaSpinnerPreference(
            title = stringResource(R.string.settings_secondary_delivery_content),
            summary = stringResource(R.string.settings_secondary_delivery_content_summary),
            items = entries,
            selectedIndex = lyricSecondaryIndex(bluetoothLyricTranslation, bluetoothLyricPronunciation),
            onSelectedIndexChange = { index ->
                when (index) {
                    SettingsManager.LYRIC_SECONDARY_TRANSLATION -> {
                        playerViewModel?.setBluetoothLyricTranslation(true)
                            ?: scope.launch {
                                settingsManager.setBluetoothLyricTranslation(true)
                                settingsManager.setBluetoothLyricPronunciation(false)
                            }
                    }
                    SettingsManager.LYRIC_SECONDARY_PRONUNCIATION -> {
                        playerViewModel?.setBluetoothLyricPronunciation(true)
                            ?: scope.launch {
                                settingsManager.setBluetoothLyricPronunciation(true)
                                settingsManager.setBluetoothLyricTranslation(false)
                            }
                    }
                    else -> {
                        playerViewModel?.let {
                            it.setBluetoothLyricTranslation(false)
                            it.setBluetoothLyricPronunciation(false)
                        } ?: scope.launch {
                            settingsManager.setBluetoothLyricTranslation(false)
                            settingsManager.setBluetoothLyricPronunciation(false)
                        }
                    }
                }
            }
        )
        } // search-anchor:end
    }
}

@Composable
private fun rememberLyricSecondaryLabels(): List<String> {
    val off = stringResource(R.string.settings_status_secondary_off)
    val translation = stringResource(R.string.settings_status_secondary_translation)
    val pronunciation = stringResource(R.string.settings_status_secondary_pronunciation)
    return remember(off, translation, pronunciation) {
        listOf(off, translation, pronunciation)
    }
}

private fun lyricSecondaryIndex(translation: Boolean, pronunciation: Boolean): Int = when {
    pronunciation -> SettingsManager.LYRIC_SECONDARY_PRONUNCIATION
    translation -> SettingsManager.LYRIC_SECONDARY_TRANSLATION
    else -> SettingsManager.LYRIC_SECONDARY_OFF
}
