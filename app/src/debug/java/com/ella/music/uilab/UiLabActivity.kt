package com.ella.music.uilab

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.ui.about.aboutCardBlendColors
import com.ella.music.ui.components.LocalBackdrop
import com.ella.music.ui.components.LocalOverlayBackdrop
import com.ella.music.ui.components.LocalSettingsCardFrosting
import com.ella.music.ui.components.LocalSharedAppBackgroundVisible
import com.ella.music.ui.components.SettingsCardFrosting
import com.ella.music.ui.theme.EllaTheme
import com.ella.music.ui.theme.THEME_DARK
import com.ella.music.ui.theme.THEME_LIGHT
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop as layerMiuixBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Debug-only host activity for previewing stateless Compose pages on device / scrcpy.
 *
 * Launch directly to any registered page via ADB:
 * `adb shell am start -n com.ella.music.kano/com.ella.music.uilab.UiLabActivity --es page twilight_vinyl --es theme light`
 */
class UiLabActivity : ComponentActivity() {
    private var activePageId by mutableStateOf(UiLabRegistry.entries.first().id)
    private var themeMode by mutableIntStateOf(THEME_LIGHT)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyLaunchIntent(intent)
        setContent {
            UiLabHost(
                activePageId = activePageId,
                themeMode = themeMode,
                onSelectPage = { activePageId = it },
                onToggleTheme = {
                    themeMode = if (themeMode == THEME_DARK) THEME_LIGHT else THEME_DARK
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyLaunchIntent(intent)
    }

    private fun applyLaunchIntent(intent: Intent?) {
        intent?.getStringExtra(EXTRA_PAGE)?.takeIf { it.isNotBlank() }?.let { page ->
            activePageId = UiLabRegistry.findOrDefault(page).id
        }
        when (intent?.getStringExtra(EXTRA_THEME)?.lowercase()) {
            "dark" -> themeMode = THEME_DARK
            "light" -> themeMode = THEME_LIGHT
        }
    }

    companion object {
        const val EXTRA_PAGE = "page"
        const val EXTRA_THEME = "theme"
    }
}

@Composable
private fun UiLabHost(
    activePageId: String,
    themeMode: Int,
    onSelectPage: (String) -> Unit,
    onToggleTheme: () -> Unit
) {
    val entry = UiLabRegistry.findOrDefault(activePageId)
    var useAmbientBackdrop by remember(entry.id) { mutableStateOf(entry.usesAmbientBackdrop) }
    var toolbarExpanded by remember { mutableStateOf(true) }

    EllaTheme(themeMode = themeMode) {
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val sharedBackdrop = rememberLayerBackdrop()
        val blurSupported = remember { isRenderEffectSupported() }
        val cardBlendColors = remember(isDark) { aboutCardBlendColors(isDark) }
        val frosting = remember(sharedBackdrop, blurSupported, cardBlendColors) {
            SettingsCardFrosting(sharedBackdrop, blurSupported, cardBlendColors)
        }

        CompositionLocalProvider(
            LocalSharedAppBackgroundVisible provides useAmbientBackdrop,
            LocalBackdrop provides if (useAmbientBackdrop) sharedBackdrop else null,
            LocalOverlayBackdrop provides if (useAmbientBackdrop) sharedBackdrop else null,
            LocalSettingsCardFrosting provides if (useAmbientBackdrop) frosting else null
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (useAmbientBackdrop) Modifier.layerMiuixBackdrop(sharedBackdrop) else Modifier)
                        .background(
                            if (useAmbientBackdrop) {
                                labAmbientBrush(isDark)
                            } else {
                                Brush.verticalGradient(
                                    listOf(MiuixTheme.colorScheme.background, MiuixTheme.colorScheme.background)
                                )
                            }
                        )
                )

                entry.content()

                LabFloatingControls(
                    entry = entry,
                    isDark = isDark,
                    useAmbientBackdrop = useAmbientBackdrop,
                    expanded = toolbarExpanded,
                    onSelectPage = onSelectPage,
                    onToggleTheme = onToggleTheme,
                    onToggleBackdrop = { useAmbientBackdrop = !useAmbientBackdrop },
                    onToggleExpanded = { toolbarExpanded = !toolbarExpanded },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

private fun labAmbientBrush(isDark: Boolean): Brush = if (isDark) {
    Brush.linearGradient(
        colors = listOf(Color(0xFF1E1A22), Color(0xFF171A24), Color(0xFF1D171C)),
        start = Offset.Zero,
        end = Offset(1000f, 2200f)
    )
} else {
    Brush.linearGradient(
        colors = listOf(Color(0xFFC4B6B2), Color(0xFFD2C7C4), Color(0xFFC8BDBB)),
        start = Offset.Zero,
        end = Offset(1000f, 2200f)
    )
}

@Composable
private fun LabFloatingControls(
    entry: UiLabEntry,
    isDark: Boolean,
    useAmbientBackdrop: Boolean,
    expanded: Boolean,
    onSelectPage: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleBackdrop: () -> Unit,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBg = Color(0xCC16181F)
    if (!expanded) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(999.dp))
                .background(pillBg)
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("UI Lab · ${entry.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        return
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(pillBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiLabRegistry.entries.forEach { item ->
                val selected = item.id == entry.id
                LabChip(
                    text = item.title,
                    selected = selected,
                    onClick = { onSelectPage(item.id) }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LabChip(
                text = if (isDark) "深色" else "浅色",
                selected = false,
                onClick = onToggleTheme
            )
            LabChip(
                text = if (useAmbientBackdrop) "毛玻璃背景" else "纯色背景",
                selected = useAmbientBackdrop,
                onClick = onToggleBackdrop
            )
            LabChip(
                text = "收起",
                selected = false,
                onClick = onToggleExpanded
            )
        }
    }
}

@Composable
private fun LabChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color(0xFF3B7BFF) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
