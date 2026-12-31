package com.ella.music.ui.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.BuildConfig
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.toast
import com.ella.music.ui.settings.EditorialNavRow
import com.ella.music.ui.settings.EditorialRowDivider
import com.ella.music.ui.settings.EditorialSectionHeader
import com.ella.music.ui.settings.EditorialSettingsCard
import com.ella.music.ui.settings.EditorialSettingsTopBar
import com.ella.music.ui.settings.editorialSettingsPalette
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

private data class AboutCreditEntry(
    val title: String,
    val summary: String,
    val url: String
)

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToUpdate: () -> Unit = {},
    onNavigateToLogs: () -> Unit = {}
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember(context) { SettingsManager.getInstance(context) }
    val palette = editorialSettingsPalette()

    var confirmReset by remember { mutableStateOf(false) }
    var creditsExpanded by rememberSaveable { mutableStateOf(false) }

    val credits = listOf(
        AboutCreditEntry("BetterLyrics", stringResource(R.string.about_summary_betterlyrics), "https://github.com/jayfunc/BetterLyrics"),
        AboutCreditEntry("Beautiful Lyrics", stringResource(R.string.about_summary_beautiful_lyrics), "https://github.com/surfbryce/beautiful-lyrics"),
        AboutCreditEntry("LySy", stringResource(R.string.about_summary_lysy), "https://github.com/pxeemo/LySy"),
        AboutCreditEntry("LunaBeat", stringResource(R.string.about_summary_lunabeat), "https://github.com/2755337087/LunaBeat"),
        AboutCreditEntry(stringResource(R.string.about_title_lightcone), stringResource(R.string.about_summary_lightcone), "https://coneplayer.trantor.ink/"),
        AboutCreditEntry("Miuix", stringResource(R.string.about_summary_miuix), "https://github.com/compose-miuix-ui/miuix"),
        AboutCreditEntry("AndroidX Media3", stringResource(R.string.about_summary_media3), "https://github.com/androidx/media"),
        AboutCreditEntry("FFmpeg", stringResource(R.string.about_summary_ffmpeg), "https://ffmpeg.org"),
        AboutCreditEntry("FFmpegKit", stringResource(R.string.about_summary_ffmpegkit), "https://github.com/arthenica/ffmpeg-kit"),
        AboutCreditEntry("Lyricon", stringResource(R.string.about_summary_lyricon), "https://github.com/proify/lyricon"),
        AboutCreditEntry("SuperLyricApi", stringResource(R.string.about_summary_superlyricapi), "https://github.com/HChenX/SuperLyricApi"),
        AboutCreditEntry("LyricGetter-API", stringResource(R.string.about_summary_lyricgetter), "https://github.com/xiaowine/Lyric-Getter-Api"),
        AboutCreditEntry("Lyrico", stringResource(R.string.about_summary_lyrico), "https://github.com/Replica0110/Lyrico"),
        AboutCreditEntry("Coil", stringResource(R.string.about_summary_coil), "https://github.com/coil-kt/coil"),
        AboutCreditEntry("Reorderable", stringResource(R.string.about_summary_reorderable), "https://github.com/Calvin-LL/Reorderable")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        EditorialSettingsTopBar(
            title = stringResource(R.string.about_ed_title),
            showBackButton = true,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(22.dp))
            Image(
                painter = painterResource(R.drawable.ic_about_hero),
                contentDescription = null,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.about_app_name),
                color = palette.ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                color = palette.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_ed_tagline),
                color = palette.muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            EditorialSectionHeader(
                title = stringResource(R.string.about_project),
                modifier = Modifier.fillMaxWidth()
            )
            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.about_github_project),
                    subtitle = stringResource(R.string.about_github_project_summary),
                    onClick = { uriHandler.openUri("https://github.com/Kifranei/Halcyon") }
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.about_open_source),
                    subtitle = "Apache-2.0",
                    onClick = { uriHandler.openUri("https://www.apache.org/licenses/LICENSE-2.0") }
                )
            }

            EditorialSectionHeader(
                title = stringResource(R.string.about_ed_section_diagnostics),
                modifier = Modifier.fillMaxWidth()
            )
            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.about_ed_logs_title),
                    subtitle = stringResource(R.string.about_ed_logs_summary),
                    onClick = onNavigateToLogs
                )
                EditorialRowDivider()
                EditorialNavRow(
                    title = stringResource(R.string.about_ed_reset_title),
                    subtitle = stringResource(R.string.about_ed_reset_summary),
                    isDanger = true,
                    showChevron = false,
                    onClick = { confirmReset = true }
                )
            }

            EditorialSectionHeader(
                title = stringResource(R.string.about_acknowledgements),
                modifier = Modifier.fillMaxWidth()
            )
            EditorialSettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { creditsExpanded = !creditsExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (creditsExpanded) {
                            stringResource(R.string.about_ed_credits_collapse)
                        } else {
                            stringResource(R.string.about_ed_credits_expand, credits.size)
                        },
                        color = palette.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (creditsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (creditsExpanded) {
                    credits.forEach { credit ->
                        EditorialRowDivider()
                        EditorialNavRow(
                            title = credit.title,
                            subtitle = credit.summary,
                            onClick = { uriHandler.openUri(credit.url) }
                        )
                    }
                }
            }
        }
    }

    ConfirmDangerDialog(
        show = confirmReset,
        title = stringResource(R.string.about_ed_reset_title),
        message = stringResource(R.string.about_ed_reset_confirm),
        confirmText = stringResource(R.string.common_reset),
        onDismiss = { confirmReset = false },
        onConfirm = {
            confirmReset = false
            scope.launch {
                settingsManager.resetPreferencesPreservingSources()
                context.toast(R.string.about_ed_reset_done)
            }
        }
    )
}
