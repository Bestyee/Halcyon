package com.ella.music.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ella.music.R
import com.ella.music.data.exception.WritePermissionRequiredException
import com.ella.music.data.model.Song
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun SongMoreInfoActionSheets(
    context: Context,
    scope: CoroutineScope,
    mainViewModel: MainViewModel,
    ratingSong: Song?,
    onRatingSongChange: (Song?) -> Unit,
    infoSong: Song?,
    onInfoSongChange: (Song?) -> Unit,
    aiSong: Song?,
    onAiSongChange: (Song?) -> Unit,
    aiInterpretTitle: String,
    onWritePermissionRequired: (WritePermissionRequiredException, suspend () -> Unit) -> Unit
) {

    infoSong?.let { song ->
        val pickerTitle = androidx.compose.runtime.remember(song.id) { androidx.compose.runtime.mutableStateOf<String?>(null) }
        EllaMiuixBottomSheet(
            show = true,
            enableNestedScroll = false,
            title = pickerTitle.value ?: stringResource(R.string.player_song_info),
            onDismissRequest = { onInfoSongChange(null) }
        ) {
            SongInfoSheet(
                onPickerTitleChange = { pickerTitle.value = it },
                mainViewModel = mainViewModel,
                song = song,
                audioInfoLoader = mainViewModel::getAudioInfo,
                tagInfoLoader = mainViewModel::getSongTagInfo,
                onOpenMediaInfo = {
                    onInfoSongChange(null)
                    openSongWithMediaInfo(context, song)
                },
                onDismiss = { onInfoSongChange(null) },
                onUpdateModifiedTime = { mainViewModel.updateSongModifiedTime(song, it) },
                onWritePermissionRequired = onWritePermissionRequired
            )
        }
    }

    aiSong?.let { song ->
        EllaMiuixBottomSheet(
            show = true,
            enableNestedScroll = false,
            title = aiInterpretTitle,
            onDismissRequest = { onAiSongChange(null) }
        ) {
            SongAiInterpretationSheet(
                song = song,
                mainViewModel = mainViewModel,
                onDismiss = { onAiSongChange(null) }
            )
        }
    }
}
