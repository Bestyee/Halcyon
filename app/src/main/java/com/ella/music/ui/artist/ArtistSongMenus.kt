package com.ella.music.ui.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.ExternalAudioToolConfig
import com.ella.music.data.SettingsManager
import com.ella.music.data.decodeExternalAudioToolCustomApps
import com.ella.music.data.model.Song
import com.ella.music.ui.components.EllaMiuixDialog
import com.ella.music.ui.components.EllaMiuixDialogActions
import com.ella.music.ui.components.ExplicitSongTitle
import com.ella.music.ui.components.EllaMiuixMenuItem
import com.ella.music.ui.components.EllaMiuixSheetColumn
import com.ella.music.ui.components.EllaMiuixSheetHandle
import top.yukonga.miuix.kmp.basic.TextField
import com.ella.music.ui.components.SongInfoSheet
import com.ella.music.ui.components.SongMenuItem
import com.ella.music.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ArtistCreatePlaylistSheet(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    EllaMiuixDialog(
        show = true,
        title = stringResource(R.string.playlist_create_title),
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.playlist_name_label),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
            )
            EllaMiuixDialogActions(
                cancelText = stringResource(R.string.common_cancel),
                confirmText = stringResource(R.string.common_create),
                onCancel = onDismiss,
                onConfirm = { onCreate(name) }
            )
        }
    }
}

@Composable
internal fun ArtistSongInfoMenu(
    song: Song,
    mainViewModel: MainViewModel,
    onPickerTitleChange: (String?) -> Unit = {},
    onAiInterpret: () -> Unit,
    onDismiss: () -> Unit
) {
    SongInfoSheet(
        mainViewModel = mainViewModel,
        onPickerTitleChange = onPickerTitleChange,
        song = song,
        audioInfoLoader = mainViewModel::getAudioInfo,
        tagInfoLoader = mainViewModel::getSongTagInfo,
        onDismiss = onDismiss,
        onUpdateModifiedTime = { mainViewModel.updateSongModifiedTime(song, it) }
    )
}

@Composable
internal fun ArtistSheetColumn(content: @Composable ColumnScope.() -> Unit) {
    EllaMiuixSheetColumn(maxHeight = 400.dp, verticalPadding = 16.dp, showHandle = false, content = content)
}

@Composable
internal fun ArtistSheetHandle() {
    EllaMiuixSheetHandle()
}

@Composable
internal fun ArtistMenuItem(
    text: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    EllaMiuixMenuItem(text = text, onClick = onClick, danger = danger)
}
