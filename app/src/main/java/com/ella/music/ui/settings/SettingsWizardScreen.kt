package com.ella.music.ui.settings

import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.ella.music.R
import com.ella.music.data.MusicScope
import com.ella.music.data.formatPhoneFolderLabel
import com.ella.music.data.model.Song
import com.ella.music.data.model.albumIdentityId
import com.ella.music.ui.components.*
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.IOException

private enum class Step(val number: Int) { Start(1), Local(2), Server(2), Ready(3) }

@Composable
internal fun SettingsWizardScreen(mainViewModel: MainViewModel, onFinish: (MusicScope?) -> Unit) {
    var page by rememberSaveable { mutableStateOf(Step.Start) }
    var added by rememberSaveable { mutableStateOf<MusicScope?>(null) }
    var last by rememberSaveable { mutableStateOf(Step.Start) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun finish() {
        if (saving) return
        saving = true
        scope.launch {
            try {
                mainViewModel.settingsManager.setSetupWizardCompleted(true)
                onFinish(added)
            } catch (_: IOException) {
                saveError = true
                saving = false
            }
        }
    }
    fun back() {
        if (saving) return
        when (page) {
            Step.Start -> finish()
            Step.Ready -> page = last
            else -> page = if (added != null && page != last) Step.Ready else Step.Start
        }
    }
    fun accept(source: MusicScope) {
        added = if (added == null || added == source) source else MusicScope.All
        last = page
        page = Step.Ready
    }
    BackHandler { back() }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFFAF9F6)).drawBehind {
        drawRect(Brush.radialGradient(listOf(Color(0xA8CEE5E8), Color.Transparent),
            Offset(size.width * .89f, size.height * .20f), size.height * .335f))
        drawRect(Brush.radialGradient(listOf(Color(0x82FFE1BB), Color.Transparent),
            Offset(size.width * .26f, size.height * .14f), size.height * .35f))
    }.windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
        val height = maxHeight
        val padding = (maxWidth * .066f).coerceIn(18.dp, 29.dp)
        val artWidth = minOf((maxWidth - padding * 2) * .88f, height * .45f, 372.dp)
        val titleSize = (maxWidth.value * .071f).toInt().coerceIn(25, 31)
        val scroll = key(page) { rememberScrollState() }
        Column(Modifier.padding(horizontal = padding).widthIn(max = 440.dp).fillMaxWidth()
            .verticalScroll(scroll).heightIn(min = height).padding(bottom = (height * .04f).coerceIn(20.dp, 42.dp)),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page != Step.Start) {
                    Box(Modifier.size(48.dp).offset(x = (-12).dp).clip(CircleShape)
                        .clickable(role = Role.Button) { back() }, contentAlignment = Alignment.Center) {
                        WelcomeIcon(Icons.Default.ChevronLeft, Ink, 26.dp, stringResource(R.string.common_back))
                    }
                }
                val progress = stringResource(R.string.settings_setup_wizard_step, page.number, 3)
                Row(Modifier.weight(1f).semantics { contentDescription = progress },
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 1..3) {
                        val color = when {
                            i == page.number -> Sea
                            i < page.number -> Color(0xFF72A09C)
                            else -> Sea.copy(alpha = .2f)
                        }
                        Spacer(Modifier.size(if (i == page.number) 24.dp else 7.dp, 7.dp).background(color, CircleShape))
                    }
                }
                if (page != Step.Ready) {
                    WelcomeText(stringResource(R.string.welcome_skip), 13, Color(0xFF526462), FontWeight.SemiBold,
                        Modifier.clip(CircleShape).clickable(role = Role.Button) { finish() }.padding(vertical = 15.dp))
                }
            }
            if (saveError) WelcomeError(R.string.welcome_save_failed)
            when (page) {
                Step.Start -> {
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(height * .02f))
                    WelcomeSleeve(artWidth)
                    Spacer(Modifier.height((height * .05f).coerceIn(24.dp, 48.dp)))
                    WelcomeText(stringResource(R.string.welcome_title), titleSize, weight = FontWeight.Bold, centered = true)
                    Spacer(Modifier.height(9.dp))
                    WelcomeText(stringResource(R.string.welcome_subtitle), 14, Muted, centered = true)
                    Spacer(Modifier.height(height * .035f))
                    Spacer(Modifier.weight(1f))
                    val cardHeight = (height * .105f).coerceIn(72.dp, 88.dp)
                    SourceCard(WelcomeBadge.Phone, R.string.welcome_phone, R.string.welcome_phone_hint, cardHeight) {
                        page = Step.Local
                    }
                    Spacer(Modifier.height(12.dp))
                    SourceCard(WelcomeBadge.Server, R.string.browse_server, R.string.welcome_server_hint, cardHeight) {
                        page = Step.Server
                    }
                    Spacer(Modifier.weight(1f))
                    WelcomeText(stringResource(R.string.welcome_both), 12, Muted,
                        modifier = Modifier.padding(top = (height * .04f).coerceIn(18.dp, 42.dp)), centered = true)
                }
                Step.Local, Step.Server -> {
                    val local = page == Step.Local
                    Column(Modifier.fillMaxWidth().padding(top = (height * .052f).coerceIn(22.dp, 54.dp),
                        bottom = (height * .038f).coerceIn(18.dp, 36.dp))) {
                        SourceBadge(if (local) WelcomeBadge.Phone else WelcomeBadge.Server, 56.dp)
                        Spacer(Modifier.height(18.dp))
                        WelcomeText(stringResource(if (local) R.string.welcome_local_title else R.string.welcome_server_title),
                            titleSize - 2, weight = FontWeight.Bold)
                        Spacer(Modifier.height(9.dp))
                        WelcomeText(stringResource(if (local) R.string.welcome_local_detail else R.string.welcome_server_detail),
                            14, Muted)
                    }
                    if (local) LocalSetup(mainViewModel) { accept(MusicScope.Phone) }
                    else ServerSetup(mainViewModel) { accept(MusicScope.Server) }
                }
                Step.Ready -> LibraryReady(mainViewModel, checkNotNull(added), ::finish) {
                    page = if (added == MusicScope.Phone) Step.Server else Step.Local
                }
            }
        }
    }
}

@Composable
internal fun WelcomeError(message: Int) {
    WelcomeText(stringResource(message), 13, Color(0xFFAD3527),
        modifier = Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun ColumnScope.LocalSetup(vm: MainViewModel, done: () -> Unit) {
    val sources = vm.librarySources
    val context = LocalContext.current
    var system by rememberSaveable { mutableStateOf(sources.scan.value.system) }
    var folders by rememberSaveable { mutableStateOf(ArrayList(sources.scan.value.folders)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            if (uri.toString() !in folders) folders = ArrayList(folders + uri.toString())
            denied = false
        }
    }
    fun scanSystem() {
        sources.refresh(system = true)
        done()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scanSystem() else denied = true
    }
    val granted = context.checkSelfPermission(sources.permission) == PackageManager.PERMISSION_GRANTED
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceCard(WelcomeBadge.Folder, R.string.browse_folder, R.string.browse_folder_hint, selected = !system) {
            system = false
            denied = false
        }
        SourceCard(WelcomeBadge.System, R.string.browse_system, R.string.welcome_system_hint, selected = system) {
            system = true
            denied = false
        }
    }
    if (!system && folders.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(start = 16.dp)) {
            for (folder in folders) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val path = Uri.parse(folder).lastPathSegment.orEmpty()
                    WelcomeText(formatPhoneFolderLabel(path).ifBlank { path }, 13, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable {
                        folders = ArrayList(folders - folder)
                    }, contentAlignment = Alignment.Center) {
                        WelcomeIcon(Icons.Default.Close, Muted, 18.dp, stringResource(R.string.common_remove))
                    }
                }
            }
        }
        WelcomeLink(stringResource(R.string.welcome_folder_more)) { picker.launch(null) }
    }
    if (denied) WelcomeError(R.string.browse_denied)
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(28.dp))
    WelcomeAction(when {
        system && granted -> R.string.welcome_system_again
        system -> R.string.welcome_system_scan
        folders.isEmpty() -> R.string.welcome_folder_add
        else -> R.string.welcome_folder_scan
    }) {
        when {
            system && granted -> scanSystem()
            system -> permission.launch(sources.permission)
            folders.isEmpty() -> picker.launch(null)
            sources.useFolders(folders.toSet()) -> done()
            else -> denied = true
        }
    }
    WelcomeText(stringResource(if (system) R.string.welcome_system_note else R.string.welcome_folder_note),
        12, Muted, modifier = Modifier.padding(top = 14.dp), centered = true)
}

internal fun welcomeAlbums(tracks: List<Song>): List<Song> =
    tracks.asSequence().distinctBy { it.albumIdentityId() }.take(3).toList()

@Composable
private fun ColumnScope.LibraryReady(vm: MainViewModel, added: MusicScope, finish: () -> Unit, add: () -> Unit) {
    val catalog by vm.librarySources.catalog.collectAsState()
    val scan by vm.librarySources.scan.collectAsState()
    val scanning by vm.isScanning.collectAsState()
    val loaded by vm.libraryCacheLoaded.collectAsState()
    val tracks = catalog.tracks(added)
    val local = added != MusicScope.Server
    val server = added != MusicScope.Phone
    val busy = (local && scan.active) || (server && (scanning || !loaded))
    val covers = remember(tracks) { welcomeAlbums(tracks) }
    Spacer(Modifier.weight(1f))
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 50.dp), contentAlignment = Alignment.Center) {
        val side = maxWidth * .39f
        for (i in listOf(-1, 1, 0)) {
            val song = covers.getOrNull(if (i == -1) 2 else i)
            if (i != 0 && song == null) continue
            AlbumTile(vm, song, Modifier.offset(x = side * (.66f * i), y = if (i == 0) 0.dp else side * .08f)
                .size(if (i == 0) side else side * .9f).graphicsLayer { rotationZ = i * 14f }
                .shadow(14.dp, RoundedCornerShape(13)))
        }
    }
    WelcomeText(stringResource(if (busy) R.string.welcome_ready_loading else R.string.welcome_ready),
        28, weight = FontWeight.Bold, centered = true)
    if (!busy) {
        WelcomeText(if (tracks.isEmpty()) stringResource(R.string.welcome_ready_empty)
            else stringResource(R.string.welcome_ready_count, tracks.size), 14, Muted,
            modifier = Modifier.padding(top = 9.dp), centered = true)
    }
    Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp).background(Color.White, RoundedCornerShape(19.dp))
        .padding(horizontal = 16.dp)) {
        if (local) ResultRow(WelcomeBadge.Phone, R.string.welcome_phone, catalog.phone.size, scan.active)
        if (local && server) Spacer(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
        if (server) ResultRow(WelcomeBadge.Server, R.string.browse_server, catalog.server.size, scanning || !loaded)
    }
    if (local && scan.skipped > 0) WelcomeText(stringResource(R.string.browse_skipped, scan.skipped), 12, Muted)
    Spacer(Modifier.weight(1f))
    WelcomeAction(R.string.welcome_enter, onClick = finish)
    if (added == MusicScope.All) {
        WelcomeText(stringResource(R.string.welcome_dedup), 12, Muted, modifier = Modifier.padding(top = 16.dp))
    } else {
        WelcomeLink(stringResource(if (local) R.string.welcome_add_server else R.string.welcome_add_phone), add)
    }
}

@Composable
private fun ResultRow(badge: WelcomeBadge, label: Int, count: Int, busy: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SourceBadge(badge, 36.dp)
        WelcomeText(stringResource(label), 15, weight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        WelcomeText(if (busy) stringResource(R.string.browse_scanning) else stringResource(R.string.browse_tracks, count), 13, Muted)
        if (!busy && count > 0) WelcomeIcon(Icons.Default.CheckCircle, Sea, 20.dp)
    }
}

@Composable
private fun AlbumTile(vm: MainViewModel, song: Song?, modifier: Modifier) {
    if (song == null) {
        Image(painterResource(R.drawable.welcome_sleeve), null, modifier)
    } else {
        val art = rememberSongArtworkState(song, vm.getAlbumArtUri(song.albumId), vm::getCoverArtBitmap,
            ArtworkUsage.ListThumbnail, loadOriginalCoverArt = vm::getOriginalCoverModel)
        SafeCoverImage(art.model, null, modifier, sizePx = 512)
    }
}
