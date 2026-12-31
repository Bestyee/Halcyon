package com.ella.music.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.remote.SavedRemoteServer
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.ui.components.GlassChevronBackwardIcon
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.util.Locale

internal enum class LyricSizePreset(
    val primarySp: Int,
    val secondarySp: Int
) {
    Small(primarySp = 26, secondarySp = 13),
    Standard(
        primarySp = SettingsManager.LYRIC_COMPACT_PRIMARY_TEXT_SIZE_DEFAULT_SP,
        secondarySp = SettingsManager.LYRIC_COMPACT_SECONDARY_TEXT_SIZE_DEFAULT_SP
    ),
    Large(primarySp = 38, secondarySp = 19)
}

internal fun lyricSizePresetFor(primarySp: Int): LyricSizePreset = when {
    primarySp <= 28 -> LyricSizePreset.Small
    primarySp >= 35 -> LyricSizePreset.Large
    else -> LyricSizePreset.Standard
}

internal data class StorageBreakdown(
    val offlineAudioBytes: Long = 0L,
    val cacheBytes: Long = 0L
) {
    val totalBytes: Long get() = (offlineAudioBytes.coerceAtLeast(0L) + cacheBytes.coerceAtLeast(0L))

    val offlineFraction: Float
        get() = if (totalBytes <= 0L) 0f else (offlineAudioBytes.coerceAtLeast(0L).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val cacheFraction: Float
        get() = if (totalBytes <= 0L) 0f else (cacheBytes.coerceAtLeast(0L).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

internal fun formatStorageSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    if (safe == 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        safe >= gb -> String.format(Locale.ROOT, "%.2f GB", safe / gb)
        safe >= mb -> String.format(Locale.ROOT, "%.1f MB", safe / mb)
        safe >= kb -> String.format(Locale.ROOT, "%.0f KB", safe / kb)
        else -> "$safe B"
    }
}

internal fun directorySizeBytes(target: File?): Long {
    if (target == null || !target.exists()) return 0L
    if (target.isFile) return target.length().coerceAtLeast(0L)
    var total = 0L
    val stack = ArrayDeque<File>()
    stack.add(target)
    while (stack.isNotEmpty()) {
        val current = stack.removeLast()
        val children = current.listFiles() ?: continue
        for (child in children) {
            if (child.isDirectory) {
                stack.add(child)
            } else if (child.isFile) {
                total += child.length().coerceAtLeast(0L)
            }
        }
    }
    return total
}

internal fun computeStorageBreakdown(cacheDir: File): StorageBreakdown {
    val offlineAudioBytes = directorySizeBytes(File(cacheDir, "remote_stream_audio")) +
        directorySizeBytes(File(cacheDir, "webdav_audio"))
    val cacheDirs = listOf(
        "coil3_disk_cache",
        "image_cache",
        "webdav_metadata_headers",
        "cover_share",
        "external_audio"
    )
    val cacheBytes = cacheDirs.sumOf { name -> directorySizeBytes(File(cacheDir, name)) }
    return StorageBreakdown(
        offlineAudioBytes = offlineAudioBytes,
        cacheBytes = cacheBytes
    )
}

internal fun resolveActiveNavidromeDisplayName(
    servers: List<SavedRemoteServer>,
    activeId: String
): String? {
    val configured = servers.filter { it.config.isConfigured }
    if (configured.isEmpty()) return null
    val active = configured.firstOrNull { it.id == activeId } ?: configured.first()
    val explicitName = active.name.trim().ifBlank { active.config.serverName.trim() }
    if (explicitName.isNotBlank()) return explicitName
    return active.config.baseUrl
        .trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .ifBlank { active.config.baseUrl.trim() }
}

internal fun formatRemoteBitRateLabel(bitRateKbps: Int, originalLabel: String): String =
    if (bitRateKbps <= 0) originalLabel else "$bitRateKbps kbps"

internal data class EditorialSettingsPalette(
    val isDark: Boolean,
    val paper: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val hairline: Color,
    val pillBg: Color,
    val accent: Color,
    val statusGreen: Color,
    val switchOnTrack: Color,
    val switchOffTrack: Color,
    val cacheBarBlue: Color
)

@Composable
internal fun editorialSettingsPalette(): EditorialSettingsPalette {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        EditorialSettingsPalette(
            isDark = true,
            paper = Color(0xFF0E0F13),
            card = Color(0xFF1A1C23),
            ink = Color(0xFFF3F3F5),
            muted = Color(0xFF9EA1AB),
            hairline = Color.White.copy(alpha = 0.08f),
            pillBg = Color(0xFF262933),
            accent = Color(0xFFE45149),
            statusGreen = Color(0xFF27A884),
            switchOnTrack = Color(0xFFE45149),
            switchOffTrack = Color(0xFF333642),
            cacheBarBlue = Color(0xFF6B85A8)
        )
    } else {
        EditorialSettingsPalette(
            isDark = false,
            paper = Color(0xFFFAF9F6),
            card = Color.White,
            ink = Color(0xFF181920),
            muted = Color(0xFF767982),
            hairline = Color(0xFF181C2C).copy(alpha = 0.07f),
            pillBg = Color(0xFFF2F1EC),
            accent = Color(0xFFCF4843),
            statusGreen = Color(0xFF18866B),
            switchOnTrack = Color(0xFF20232D),
            switchOffTrack = Color(0xFFDAD9D3),
            cacheBarBlue = Color(0xFF6E829C)
        )
    }
}

@Composable
internal fun EditorialSettingsTopBar(
    title: String,
    showBackButton: Boolean = true,
    onBack: () -> Unit = {}
) {
    val palette = editorialSettingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.paper)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = if (showBackButton) 8.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBackButton) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GlassChevronBackwardIcon,
                    contentDescription = stringResource(R.string.common_back),
                    tint = palette.ink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = title,
            color = palette.ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    val palette = editorialSettingsPalette()
    Text(
        text = title,
        color = palette.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        modifier = modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 8.dp)
    )
}

@Composable
internal fun EditorialSettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = editorialSettingsPalette()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(BorderStroke(0.8.dp, palette.hairline), RoundedCornerShape(16.dp)),
        content = content
    )
}

@Composable
internal fun EditorialRowDivider() {
    val palette = editorialSettingsPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.8.dp)
            .background(palette.hairline)
    )
}

@Composable
internal fun EditorialNavRow(
    title: String,
    subtitle: String? = null,
    statusDotColor: Color? = null,
    trailingValue: String? = null,
    trailingPill: Boolean = false,
    isDanger: Boolean = false,
    enabled: Boolean = true,
    showChevron: Boolean = true,
    onClick: () -> Unit
) {
    val palette = editorialSettingsPalette()
    val titleColor = when {
        !enabled -> palette.muted.copy(alpha = 0.6f)
        isDanger -> palette.accent
        else -> palette.ink
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (statusDotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                    }
                    Text(
                        text = subtitle,
                        color = palette.muted,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            if (trailingPill) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.pillBg)
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = trailingValue,
                        color = palette.ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = trailingValue,
                    color = palette.muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = palette.muted.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun EditorialSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = editorialSettingsPalette()
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.switchOnTrack else palette.switchOffTrack,
        animationSpec = tween(180),
        label = "editorialSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(180),
        label = "editorialSwitchThumb"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.muted,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .shadow(1.5.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
internal fun EditorialDropdownRow(
    title: String,
    subtitle: String? = null,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = editorialSettingsPalette()
    var expanded by remember { mutableStateOf(false) }
    val safeIndex = selectedIndex.coerceIn(options.indices)
    val currentLabel = options.getOrElse(safeIndex) { "" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.muted,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.pillBg)
                    .clickable { expanded = true }
                    .padding(start = 11.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = currentLabel,
                    color = palette.ink,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (expanded) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(0, 10),
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    Column(
                        modifier = Modifier
                            .width(168.dp)
                            .shadow(14.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.card)
                            .border(BorderStroke(0.8.dp, palette.hairline), RoundedCornerShape(14.dp))
                            .padding(vertical = 6.dp)
                    ) {
                        options.forEachIndexed { index, option ->
                            val selected = index == safeIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expanded = false
                                        onSelect(index)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = option,
                                    color = if (selected) palette.accent else palette.ink,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorialSegmentedRow(
    title: String,
    subtitle: String? = null,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val palette = editorialSettingsPalette()
    val safeIndex = selectedIndex.coerceIn(options.indices)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.muted,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(palette.pillBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == safeIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(1.dp, RoundedCornerShape(7.dp), clip = false)
                                    .background(palette.card)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) palette.ink else palette.muted,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

internal data class PlayerStyleOption(
    val styleId: Int,
    val labelRes: Int
)

internal val editorialPlayerStyleOptions = listOf(
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL, R.string.settings_player_page_style_twilight_vinyl),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_HALCYON, R.string.settings_player_page_style_halcyon),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC, R.string.settings_player_page_style_apple_music),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_IMMERSIVE_LYRICS, R.string.settings_player_page_style_immersive_lyrics),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_VINYL_TURNTABLE, R.string.settings_player_page_style_vinyl_turntable),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_EDITORIAL, R.string.settings_player_page_style_editorial),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_SIGNAL, R.string.settings_player_page_style_signal),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_CINEMASCOPE, R.string.settings_player_page_style_cinemascope),
    PlayerStyleOption(SettingsManager.PLAYER_PAGE_STYLE_FAN_CARDS, R.string.settings_player_page_style_fan_cards)
)

internal fun playerStyleLabelRes(styleId: Int): Int =
    editorialPlayerStyleOptions.firstOrNull { it.styleId == styleId }?.labelRes
        ?: R.string.settings_player_page_style_halcyon

@Composable
internal fun PlayerStylePickerSheet(
    show: Boolean,
    currentStyle: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (!show) return
    val palette = editorialSettingsPalette()
    EllaMiuixBottomSheet(
        show = true,
        title = stringResource(R.string.settings_ed_player_style_sheet_title),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_ed_player_style_sheet_hint),
                color = palette.muted,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(bottom = 14.dp)
            )
            editorialPlayerStyleOptions.chunked(3).forEachIndexed { rowIdx, rowItems ->
                if (rowIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { option ->
                        val selected = option.styleId == currentStyle
                        PlayerStyleTile(
                            option = option,
                            selected = selected,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSelect(option.styleId)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerStyleTile(
    option: PlayerStyleOption,
    selected: Boolean,
    palette: EditorialSettingsPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.accent.copy(alpha = 0.08f) else palette.pillBg)
            .border(
                BorderStroke(
                    width = if (selected) 1.6.dp else 0.8.dp,
                    color = if (selected) palette.accent else palette.hairline
                ),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.86f)
                .clip(RoundedCornerShape(9.dp))
        ) {
            PlayerStyleMiniArt(styleId = option.styleId)
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = stringResource(option.labelRes),
            color = if (selected) palette.accent else palette.ink,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerStyleMiniArt(styleId: Int) {
    when (styleId) {
        SettingsManager.PLAYER_PAGE_STYLE_TWILIGHT_VINYL -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF1F2438), Color(0xFF10121B)))),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0B0F))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCF4843))
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .width(34.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.45f))
                )
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_HALCYON -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF34425B), Color(0xFF1B2230))))
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFD88878), Color(0xFF7B5780))))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.width(38.dp).height(3.5.dp).clip(CircleShape).background(Color.White.copy(0.85f)))
                    Box(Modifier.width(26.dp).height(2.5.dp).clip(CircleShape).background(Color.White.copy(0.4f)))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(0.6f)))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(0.6f)))
                }
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_APPLE_MUSIC -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(Color(0xFF6A2E47), Color(0xFF28203B))))
                    .padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFE58C7D)))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.width(26.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(0.9f)))
                        Box(Modifier.width(18.dp).height(2.dp).clip(CircleShape).background(Color.White.copy(0.45f)))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(CircleShape).background(Color.White.copy(0.4f)))
                    Box(Modifier.fillMaxWidth(0.92f).height(5.dp).clip(CircleShape).background(Color.White))
                    Box(Modifier.fillMaxWidth(0.62f).height(4.dp).clip(CircleShape).background(Color.White.copy(0.35f)))
                }
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(0.35f)))
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_IMMERSIVE_LYRICS -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF243440), Color(0xFF121820))))
                    .padding(horizontal = 9.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.fillMaxWidth(0.65f).height(4.dp).clip(CircleShape).background(Color.White.copy(0.28f)))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.92f).height(6.dp).clip(CircleShape).background(Color.White))
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth(0.72f).height(4.dp).clip(CircleShape).background(Color.White.copy(0.72f)))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.55f).height(4.dp).clip(CircleShape).background(Color.White.copy(0.28f)))
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_VINYL_TURNTABLE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF2B231D), Color(0xFF171310)))),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF121214))
                        .border(2.dp, Color(0xFF42372F), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD6A468))
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp)
                        .width(3.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD4CFC7))
                )
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_EDITORIAL -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF3EFE6))
                    .padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(Modifier.width(24.dp).height(2.5.dp).clip(CircleShape).background(Color(0xFFCF4843)))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF3E4A59), Color(0xFF8C6954))))
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.fillMaxWidth(0.8f).height(4.dp).clip(CircleShape).background(Color(0xFF1A1B20)))
                    Box(Modifier.fillMaxWidth(0.55f).height(2.5.dp).clip(CircleShape).background(Color(0xFF7D7B76)))
                }
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_SIGNAL -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF151923), Color(0xFF0D1017))))
                    .padding(9.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF2E6E65)))
                Row(
                    modifier = Modifier.fillMaxWidth().height(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0.35f, 0.7f, 1f, 0.55f, 0.85f, 0.45f, 0.75f, 0.4f).forEach { h ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(h)
                                .clip(CircleShape)
                                .background(Color(0xFF4FD1B5))
                        )
                    }
                }
                Box(Modifier.fillMaxWidth(0.6f).height(3.dp).clip(CircleShape).background(Color.White.copy(0.5f)))
            }
        }
        SettingsManager.PLAYER_PAGE_STYLE_CINEMASCOPE -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E0F12)),
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Brush.linearGradient(listOf(Color(0xFF9E5A4C), Color(0xFF2F3E56))))
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(0.75f))
                )
            }
        }
        else -> {
            // Fan Cards
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF2C263B), Color(0xFF16131F)))),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = (-10).dp, y = 2.dp)
                        .size(width = 28.dp, height = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF6B5B95).copy(alpha = 0.65f))
                )
                Box(
                    modifier = Modifier
                        .offset(x = 10.dp, y = 2.dp)
                        .size(width = 28.dp, height = 36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF4F7A8A).copy(alpha = 0.65f))
                )
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 40.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFE07A5F), Color(0xFF8E5572))))
                )
            }
        }
    }
}
