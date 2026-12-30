@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.ella.music.ui.artist

import com.ella.music.ui.components.EllaIcons
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import top.yukonga.miuix.kmp.basic.Button
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.ArtistDescriptionSaveResult
import com.ella.music.data.ArtistDescriptionStore
import com.ella.music.data.SettingsManager
import com.ella.music.ui.components.EllaMiuixBottomSheet
import com.ella.music.data.model.Album
import com.ella.music.data.model.Song
import com.ella.music.data.model.formatPlaybackDuration
import com.ella.music.ui.components.AppleStylePlayButton
import com.ella.music.ui.components.EllaCenteredLoadingIndicator
import com.ella.music.ui.components.ArtworkUsage
import com.ella.music.ui.components.DefaultAlbumCover
import com.ella.music.ui.components.EllaGlassPillTab
import com.ella.music.ui.components.SafeCoverImage
import com.ella.music.ui.components.ellaPageBackground
import com.ella.music.ui.components.rememberSongArtworkState
import com.ella.music.ui.components.toast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class ArtistTab(@param:StringRes val labelRes: Int) {
    Songs(R.string.artist_tab_songs),
    ParticipatedAlbums(R.string.artist_tab_participated_albums),
    ReleaseAlbums(R.string.artist_tab_release_albums),
    Biography(R.string.artist_tab_biography)
}

@Composable
internal fun ArtistJumpActions(
    hasComposerCategory: Boolean,
    hasArrangerCategory: Boolean,
    hasLyricistCategory: Boolean,
    hasProducerCategory: Boolean,
    hasNeteaseArtist: Boolean,
    onNeteaseWikiClick: (() -> Unit)? = null,
    onComposerClick: () -> Unit,
    onArrangerClick: () -> Unit,
    onLyricistClick: () -> Unit,
    onProducerClick: () -> Unit,
    onNeteaseClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hasComposerCategory) {
            ArtistJumpChip(stringResource(R.string.artist_composer_page), onComposerClick)
        }
        if (hasArrangerCategory) {
            ArtistJumpChip(stringResource(R.string.artist_arranger_page), onArrangerClick)
        }
        if (hasLyricistCategory) {
            ArtistJumpChip(stringResource(R.string.artist_lyricist_page), onLyricistClick)
        }
        if (hasProducerCategory) {
            ArtistJumpChip(stringResource(R.string.artist_producer_page), onProducerClick)
        }
        if (hasNeteaseArtist) {
            ArtistJumpChip(stringResource(R.string.artist_netease_artist_page), onNeteaseClick)
            onNeteaseWikiClick?.let { ArtistJumpChip(stringResource(R.string.netease_link_artist_wiki), it) }
        }
    }
}

@Composable
private fun ArtistJumpChip(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

internal fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

@Composable
internal fun ArtistBiographyPanel(
    artistName: String,
    songs: List<Song> = emptyList(),
    downloadMode: Int,
    onOpenLastFmSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.artist_biography_unavailable),
            fontSize = 14.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
internal fun ArtistTabRow(
    tabs: List<ArtistTab>,
    selectedTab: ArtistTab,
    onTabSelected: (ArtistTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            EllaGlassPillTab(
                text = stringResource(tab.labelRes),
                selected = tab == selectedTab,
                onClick = { onTabSelected(tab) },
            )
        }
    }
}

@Composable
internal fun ArtistHeader(
    artistName: String,
    wordmarkModel: Any? = null,
    fallbackCoverModel: Any?,
    songCount: Int,
    albumCount: Int,
    onPlayAll: () -> Unit,
    onIntroductionClick: () -> Unit,
    showIntroductionEntry: Boolean = true,
    onPreviewCover: ((Any?) -> Unit)? = null,
    headerBoundsChanged: ((Float, Float) -> Unit)? = null,
    titleBottomChanged: ((Float) -> Unit)? = null,
    titleAlpha: Float = 1f
) {
    val headerTextColor = Color.White
    val headerSubTextColor = Color.White.copy(alpha = 0.78f)
    val pageBackground = ellaPageBackground()
    val coverInteractionModifier = if (onPreviewCover == null) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = { onPreviewCover(fallbackCoverModel) }
            )
    }
    val headerHeight = 468.dp
    val meltFadeStart = 0.70f
    val softMeltModifier = Modifier
        .fillMaxSize()
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White,
                        meltFadeStart to Color.White,
                        0.88f to Color.White.copy(alpha = 0.55f),
                        1.00f to Color.Transparent
                    )
                ),
                blendMode = BlendMode.DstIn
            )
        }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
            .then(
                if (headerBoundsChanged != null) {
                    Modifier.onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInRoot()
                        headerBoundsChanged(bounds.top, bounds.bottom)
                    }
                } else Modifier
            )
    ) {
        Box(modifier = coverInteractionModifier) {
            if (fallbackCoverModel != null) {
                SafeCoverImage(
                    model = fallbackCoverModel,
                    contentDescription = null,
                    modifier = softMeltModifier,
                    contentScale = ContentScale.Crop,
                    sizePx = 3000,
                    loadOriginal = true
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                )
            }
        }

        // Light readability scrim — artwork already soft-melts via DstIn (AM player style).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black.copy(alpha = 0.10f),
                            0.45f to Color.Transparent,
                            0.72f to Color.Black.copy(alpha = 0.22f),
                            0.90f to pageBackground.copy(alpha = 0.55f),
                            1.00f to pageBackground
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (wordmarkModel != null) {
                // Wordmark art replaces the name text (AM artist-page wordmarks). Intrinsic
                // sizing keeps it hugging the left edge regardless of aspect ratio.
                coil3.compose.AsyncImage(
                    model = coil3.request.ImageRequest.Builder(LocalContext.current)
                        .data(wordmarkModel)
                        .size(coil3.size.Size.ORIGINAL)
                        .build(),
                    contentDescription = artistName.ifBlank { stringResource(R.string.player_unknown_artist) },
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .heightIn(max = 64.dp)
                        .alpha(titleAlpha)
                        .then(
                            if (titleBottomChanged != null) {
                                Modifier.onGloballyPositioned { coordinates ->
                                    titleBottomChanged(coordinates.boundsInRoot().bottom)
                                }
                            } else Modifier
                        ),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart
                )
            } else {
                Text(
                    text = artistName.ifBlank { stringResource(R.string.player_unknown_artist) },
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = headerTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .alpha(titleAlpha)
                        .then(
                            if (titleBottomChanged != null) {
                                Modifier.onGloballyPositioned { coordinates ->
                                    titleBottomChanged(coordinates.boundsInRoot().bottom)
                                }
                            } else Modifier
                        )
                )
            }

            Text(
                text = stringResource(R.string.artist_album_song_summary, albumCount, songCount),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = headerSubTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showIntroductionEntry) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onIntroductionClick)
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.artist_introduction_entry),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerSubTextColor
                    )
                    Icon(
                        imageVector = EllaIcons.ChevronForward,
                        contentDescription = null,
                        tint = headerSubTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AppleStylePlayButton(
                text = stringResource(R.string.play_all),
                onClick = onPlayAll,
                modifier = Modifier
                    .padding(top = 12.dp)
            )
        }
    }
}

/**
 * 艺术家头部封面：单图直接显示；多图时按设置在「轮播」（定时淡入淡出切换）与
 * 「随机」（每次进入随机取一张）之间选择。
 */
@Composable
private fun ArtistHeaderImageCover(
    imageUris: List<Uri>,
    carousel: Boolean,
    onVisibleUriChange: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    if (imageUris.size <= 1) {
        val uri = imageUris.firstOrNull()
        if (uri != null) {
            LaunchedEffect(uri) { onVisibleUriChange(uri) }
        }
        SafeCoverImage(
            model = uri,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            sizePx = 3000,
            loadOriginal = true
        )
        return
    }

    if (!carousel) {
        val randomUri = remember(imageUris) { imageUris.random() }
        LaunchedEffect(randomUri) { onVisibleUriChange(randomUri) }
        SafeCoverImage(
            model = randomUri,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            sizePx = 3000,
            loadOriginal = true
        )
        return
    }

    var index by remember(imageUris) { mutableStateOf(0) }
    LaunchedEffect(imageUris, index) {
        imageUris.getOrNull(index)?.let(onVisibleUriChange)
    }
    LaunchedEffect(imageUris) {
        while (true) {
            kotlinx.coroutines.delay(ARTIST_COVER_CAROUSEL_INTERVAL_MS)
            index = (index + 1) % imageUris.size
        }
    }
    Crossfade(
        targetState = index,
        animationSpec = tween(durationMillis = 900),
        modifier = modifier,
        label = "artist-cover-carousel"
    ) { current ->
        SafeCoverImage(
            model = imageUris[current.coerceIn(imageUris.indices)],
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            sizePx = 3000,
            loadOriginal = true
        )
    }
}

private const val ARTIST_COVER_CAROUSEL_INTERVAL_MS = 5000L

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.88f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
internal fun ArtistAlbumRow(
    album: Album,
    duration: Long,
    albumArtUri: Uri?,
    representativeSong: Song?,
    loadCoverArt: ((Song) -> Bitmap?)?,
    contextArtistName: String? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val coverState = rememberSongArtworkState(
        song = representativeSong,
        albumArtUri = albumArtUri,
        loadCoverArt = loadCoverArt,
        usage = ArtworkUsage.ArtistImage,
        showDefaultWhenMissing = false
    )
    val coverModel = coverState.model
    val summary = buildList {
        add(context.getString(R.string.artist_album_song_summary_detail, album.songCount))
        add(duration.formatArtistDetailDuration())
        if (album.year.isNotBlank()) add(album.year)
        album.contextualAlbumArtist(contextArtistName)?.let(::add)
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)
                else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            if (coverModel != null) {
                SafeCoverImage(
                    model = coverModel,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    sizePx = 256,
                    showDefaultPlaceholder = false
                )
            } else {
                DefaultAlbumCover(modifier = Modifier.fillMaxSize())
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name
                    .takeUnless(com.ella.music.data.LibraryNormalizer::isGeneratedUnknownAlbumPlaceholder)
                    ?: stringResource(R.string.player_unknown_album),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Text(
                text = summary,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        Icon(
            imageVector = EllaIcons.ChevronForward,
            contentDescription = null,
            tint = if (selectionMode && selected) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun Long.formatArtistDetailDuration(): String {
    return formatPlaybackDuration()
}

private fun Album.contextualAlbumArtist(contextArtistName: String?): String? {
    val currentName = contextArtistName?.trim().orEmpty()
    val albumArtist = albumArtist.trim()
    return albumArtist.takeIf {
        it.isNotBlank() && (currentName.isBlank() || !it.equals(currentName, ignoreCase = true))
    }
}
