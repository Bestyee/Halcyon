package com.ella.music.uilab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.ui.components.EllaIcons
import com.ella.music.ui.components.frostedCardColor
import com.ella.music.ui.components.frostedCardModifier
import com.ella.music.ui.player.LocalPlayerSurfaceActive
import com.ella.music.ui.player.TwilightVinylPlayer
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class UiLabEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val usesAmbientBackdrop: Boolean = true,
    val content: @Composable () -> Unit
)

internal object UiLabRegistry {
    val entries: List<UiLabEntry> = listOf(
        UiLabEntry(
            id = "twilight_vinyl",
            title = "暮光黑胶",
            subtitle = "复用正式 TwilightVinylPlayer，无状态驱动双语歌词与播放态",
            usesAmbientBackdrop = false,
            content = { TwilightVinylLabPreview() }
        ),
        UiLabEntry(
            id = "glass_surface",
            title = "Miuix 玻璃画布",
            subtitle = "真实 Miuix 液态玻璃 + 背景模糊采样模板，新页面直接复用",
            usesAmbientBackdrop = true,
            content = { MiuixGlassSurfaceLabPreview() }
        )
    )

    fun findOrDefault(id: String?): UiLabEntry =
        entries.firstOrNull { it.id == id } ?: entries.first()
}

@Composable
private fun TwilightVinylLabPreview() {
    var playing by remember { mutableStateOf(false) }
    var showTranslation by remember { mutableStateOf(true) }
    var lyricIndex by remember { mutableIntStateOf(8) }
    var progress by remember { mutableFloatStateOf(0.32f) }
    val song = UiLabFixtures.lifeWillChange
    val lyrics = UiLabFixtures.bilingualLyrics

    LaunchedEffect(playing) {
        while (playing) {
            delay(2_200L)
            lyricIndex = (lyricIndex + 1) % lyrics.size
            progress = (lyricIndex + 0.5f) / lyrics.size
        }
    }

    CompositionLocalProvider(LocalPlayerSurfaceActive provides true) {
        TwilightVinylPlayer(
            song = song,
            playing = playing,
            lyrics = lyrics,
            lyricIndex = lyricIndex,
            loading = false,
            font = null,
            showTranslation = showTranslation,
            currentPosition = (song.duration * progress).toLong(),
            duration = song.duration,
            allowTapSeek = true,
            queueExpanded = false,
            reserveStatus = true,
            reserveNavigation = true,
            swipeModifier = Modifier,
            onPlayPause = { playing = !playing },
            onMenu = { showTranslation = !showTranslation },
            onArtist = {},
            onLyrics = {
                lyricIndex = (lyricIndex + 1) % lyrics.size
                progress = (lyricIndex + 0.5f) / lyrics.size
            },
            onSeek = { ratio ->
                progress = ratio.coerceIn(0f, 1f)
                lyricIndex = (progress * lyrics.lastIndex).toInt().coerceIn(0, lyrics.lastIndex)
            },
            artwork = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1F1622), Color(0xFFB3232C), Color(0xFF181920))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "P5",
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            },
            video = {},
            controls = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showTranslation = !showTranslation }) {
                        Icon(
                            imageVector = EllaIcons.NotesOutline,
                            contentDescription = "切换双语",
                            tint = Color.White.copy(alpha = if (showTranslation) 1f else 0.45f)
                        )
                    }
                    IconButton(onClick = {
                        lyricIndex = (lyricIndex - 1 + lyrics.size) % lyrics.size
                        progress = (lyricIndex + 0.5f) / lyrics.size
                    }) {
                        Icon(EllaIcons.ChevronBackward, contentDescription = "上一句", tint = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable { playing = !playing },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playing) EllaIcons.Pause else EllaIcons.Play,
                            contentDescription = "播放/暂停",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(onClick = {
                        lyricIndex = (lyricIndex + 1) % lyrics.size
                        progress = (lyricIndex + 0.5f) / lyrics.size
                    }) {
                        Icon(EllaIcons.ChevronForward, contentDescription = "下一句", tint = Color.White)
                    }
                    IconButton(onClick = { playing = false; lyricIndex = 8; progress = 0.32f }) {
                        Icon(EllaIcons.Reset, contentDescription = "重置", tint = Color.White)
                    }
                }
            }
        )
    }
}

@Composable
private fun MiuixGlassSurfaceLabPreview() {
    var selectedVariant by remember { mutableIntStateOf(0) }
    val variants = listOf("方案 A · 紧凑", "方案 B · 舒展")
    val cardPadding = if (selectedVariant == 0) 16.dp else 22.dp
    val cardRadius = if (selectedVariant == 0) 20.dp else 26.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "UI Lab · 真实 Miuix 渲染",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onBackground
        )
        Text(
            text = "这里直接使用正式包的 MiuixTheme、液态玻璃毛玻璃与字体配置，调完可直接接 ViewModel 转正。",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            variants.forEachIndexed { index, label ->
                val active = index == selectedVariant
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (active) MiuixTheme.colorScheme.primary
                            else frostedCardColor(defaultAlpha = 0.5f)
                        )
                        .clickable { selectedVariant = index }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) Color.White else MiuixTheme.colorScheme.onSurface
                    )
                }
            }
        }

        UiLabFixtures.sampleSongs.forEach { song ->
            Card(
                modifier = frostedCardModifier(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = cardRadius
                ),
                cornerRadius = cardRadius,
                colors = CardDefaults.defaultColors(color = frostedCardColor(defaultAlpha = 0.52f))
            ) {
                Column(
                    modifier = Modifier.padding(cardPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = song.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${song.artist} · ${song.album} · ${song.year}",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }

        Spacer(Modifier.height(96.dp))
    }
}
