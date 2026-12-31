package com.ella.music.ui.online

import com.ella.music.ui.components.EllaIcons
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.isInsecureHttpUrl
import com.ella.music.data.remote.NavidromeService
import com.ella.music.data.remote.RemoteMusicProvider
import com.ella.music.data.remote.RemoteMusicSourceConfig
import com.ella.music.data.remote.SavedRemoteServer
import com.ella.music.data.remote.isSubsonicLike
import com.ella.music.ui.components.ConfirmDangerDialog
import com.ella.music.ui.components.EllaSmallTopAppBar
import com.ella.music.ui.components.GlassChevronBackwardIcon
import com.ella.music.ui.components.ellaLayerBackdrop
import com.ella.music.ui.components.toast
import com.ella.music.ui.settings.EditorialNavRow
import com.ella.music.ui.settings.EditorialRowDivider
import com.ella.music.ui.settings.EditorialSectionHeader
import com.ella.music.ui.settings.EditorialSettingsCard
import com.ella.music.ui.settings.EditorialSettingsPalette
import com.ella.music.ui.settings.EditorialSettingsTopBar
import com.ella.music.ui.settings.SettingsCardGroup
import com.ella.music.ui.settings.editorialSettingsPalette
import com.ella.music.ui.settings.formatRemoteBitRateLabel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Manage multiple saved servers for a remote music [provider] (Navidrome / OpenSubsonic / Emby): add, edit,
 * delete, and pick the active one. The active server backs [SettingsManager.navidromeConfig] /
 * [SettingsManager.embyConfig] used by the rest of the app.
 */
@Composable
fun RemoteServerSettingsScreen(
    provider: RemoteMusicProvider,
    onBack: () -> Unit,
    onNavigateToEditor: (serverId: String?) -> Unit = {},
    onSyncNow: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val palette = editorialSettingsPalette()
    val providerName = when (provider) {
        RemoteMusicProvider.Navidrome -> stringResource(R.string.remote_source_navidrome)
        RemoteMusicProvider.OpenSubsonic -> stringResource(R.string.remote_source_opensubsonic)
        RemoteMusicProvider.Emby -> stringResource(R.string.remote_source_emby)
        RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
    }
    val screenTitle = if (provider == RemoteMusicProvider.Navidrome) {
        stringResource(R.string.settings_ed_navidrome_title)
    } else {
        stringResource(R.string.remote_server_manage_title, providerName)
    }
    val servers by when (provider) {
        RemoteMusicProvider.Navidrome -> settingsManager.navidromeServers
        RemoteMusicProvider.OpenSubsonic -> settingsManager.openSubsonicServers
        RemoteMusicProvider.Emby -> settingsManager.embyServers
        RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
    }.collectAsState(initial = emptyList())
    val activeId by when (provider) {
        RemoteMusicProvider.Navidrome -> settingsManager.navidromeActiveServerId
        RemoteMusicProvider.OpenSubsonic -> settingsManager.openSubsonicActiveServerId
        RemoteMusicProvider.Emby -> settingsManager.embyActiveServerId
        RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
    }.collectAsState(initial = "")

    var pendingDelete by remember { mutableStateOf<SavedRemoteServer?>(null) }

    fun activateServer(server: SavedRemoteServer) {
        scope.launch {
            when (provider) {
                RemoteMusicProvider.Navidrome -> settingsManager.setActiveNavidromeServer(server.id)
                RemoteMusicProvider.OpenSubsonic -> settingsManager.setActiveOpenSubsonicServer(server.id)
                RemoteMusicProvider.Emby -> settingsManager.setActiveEmbyServer(server.id)
                RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
            }
            val label = server.name.ifBlank { server.config.baseUrl }
            context.toast(context.getString(R.string.settings_ed_servers_switched_toast, label))
            onSyncNow?.invoke()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        EditorialSettingsTopBar(
            title = screenTitle,
            showBackButton = true,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 120.dp)
        ) {
            EditorialSectionHeader(title = stringResource(R.string.settings_ed_servers_section_configured))
            EditorialSettingsCard {
                if (servers.isEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                        Text(
                            text = stringResource(R.string.remote_server_empty),
                            color = palette.ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.remote_server_manage_summary),
                            color = palette.muted,
                            fontSize = 12.5.sp
                        )
                    }
                } else {
                    servers.forEachIndexed { index, server ->
                        if (index > 0) EditorialRowDivider()
                        CompactRemoteServerRow(
                            server = server,
                            provider = provider,
                            isActive = server.id == activeId,
                            palette = palette,
                            onActivate = { activateServer(server) },
                            onEdit = { onNavigateToEditor(server.id) },
                            onDelete = { pendingDelete = server }
                        )
                    }
                }
            }

            EditorialSectionHeader(title = stringResource(R.string.settings_ed_servers_section_actions))
            EditorialSettingsCard {
                EditorialNavRow(
                    title = stringResource(R.string.settings_ed_servers_add_named, providerName),
                    subtitle = stringResource(R.string.settings_ed_servers_add_summary),
                    onClick = { onNavigateToEditor(null) }
                )
                if (onSyncNow != null) {
                    val hasActiveServer = servers.any { it.config.isConfigured }
                    EditorialRowDivider()
                    EditorialNavRow(
                        title = stringResource(R.string.settings_ed_servers_sync_now),
                        subtitle = stringResource(R.string.settings_ed_servers_sync_now_summary),
                        enabled = hasActiveServer,
                        onClick = {
                            context.toast(R.string.settings_ed_servers_syncing_toast)
                            onSyncNow()
                        }
                    )
                }
            }
        }
    }

    pendingDelete?.let { server ->
        ConfirmDangerDialog(
            show = true,
            title = stringResource(R.string.common_delete),
            message = stringResource(R.string.remote_server_delete_message, server.name.ifBlank { server.config.baseUrl }),
            confirmText = stringResource(R.string.common_delete),
            onDismiss = { pendingDelete = null },
            onConfirm = {
                scope.launch {
                    when (provider) {
                        RemoteMusicProvider.Navidrome -> settingsManager.deleteNavidromeServer(server.id)
                        RemoteMusicProvider.OpenSubsonic -> settingsManager.deleteOpenSubsonicServer(server.id)
                        RemoteMusicProvider.Emby -> settingsManager.deleteEmbyServer(server.id)
                        RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
                    }
                }
                pendingDelete = null
            }
        )
    }
}

@Composable
private fun CompactRemoteServerRow(
    server: SavedRemoteServer,
    provider: RemoteMusicProvider,
    isActive: Boolean,
    palette: EditorialSettingsPalette,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val activeBadgeBg = if (palette.isDark) Color(0xFF16382C) else Color(0xFFE6F4EE)
    val activeBadgeFg = if (palette.isDark) Color(0xFF63D9B0) else Color(0xFF1A7256)
    val rowTint = if (isActive) {
        palette.statusGreen.copy(alpha = if (palette.isDark) 0.08f else 0.045f)
    } else {
        Color.Transparent
    }
    val originalLabel = stringResource(R.string.settings_ed_servers_bitrate_original)
    val urlLine = buildString {
        append(server.config.baseUrl)
        if (server.config.secondaryBaseUrl.isNotBlank()) {
            append(" · ")
            append(stringResource(R.string.settings_ed_servers_has_backup))
        }
    }
    val bitrateLine = if (provider.isSubsonicLike) {
        stringResource(
            R.string.settings_ed_servers_bitrate_summary,
            formatRemoteBitRateLabel(server.config.streamMaxBitRate, originalLabel),
            formatRemoteBitRateLabel(server.config.downloadMaxBitRate, originalLabel)
        )
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowTint)
            .clickable {
                if (isActive) onEdit() else onActivate()
            }
            .padding(start = 16.dp, end = 8.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(palette.statusGreen)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .border(BorderStroke(1.4.dp, palette.muted.copy(alpha = 0.45f)), CircleShape)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = server.name.ifBlank { server.config.baseUrl },
                    color = palette.ink,
                    fontSize = 15.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(activeBadgeBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_ed_servers_current_badge),
                            color = activeBadgeFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = urlLine,
                color = palette.muted,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (bitrateLine != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = bitrateLine,
                    color = palette.muted.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { menuExpanded = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.browse_details),
                    tint = palette.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (menuExpanded) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(0, 8),
                    onDismissRequest = { menuExpanded = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .shadow(14.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.card)
                            .border(BorderStroke(0.8.dp, palette.hairline), RoundedCornerShape(14.dp))
                            .padding(vertical = 6.dp)
                    ) {
                        if (!isActive) {
                            ServerPopupActionRow(
                                label = stringResource(R.string.remote_server_set_active),
                                color = palette.statusGreen,
                                bold = true
                            ) {
                                menuExpanded = false
                                onActivate()
                            }
                        }
                        ServerPopupActionRow(
                            label = stringResource(R.string.remote_server_edit),
                            color = palette.ink
                        ) {
                            menuExpanded = false
                            onEdit()
                        }
                        ServerPopupActionRow(
                            label = stringResource(R.string.common_delete),
                            color = palette.accent
                        ) {
                            menuExpanded = false
                            onDelete()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerPopupActionRow(
    label: String,
    color: Color,
    bold: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 14.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RemoteServerEditorScreen(
    provider: RemoteMusicProvider,
    serverId: String? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val navidromeService = remember(context) { NavidromeService(context) }
    val isSubsonicLike = provider.isSubsonicLike
    val providerName = stringResource(
        when (provider) {
            RemoteMusicProvider.Navidrome -> R.string.remote_source_navidrome
            RemoteMusicProvider.OpenSubsonic -> R.string.remote_source_opensubsonic
            RemoteMusicProvider.Emby -> R.string.remote_source_emby
            RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
        }
    )

    val servers by when (provider) {
        RemoteMusicProvider.Navidrome -> settingsManager.navidromeServers
        RemoteMusicProvider.OpenSubsonic -> settingsManager.openSubsonicServers
        RemoteMusicProvider.Emby -> settingsManager.embyServers
        RemoteMusicProvider.Lx -> error("Unsupported remote server provider: ${provider.id}")
    }.collectAsState(initial = emptyList())

    val existing = remember(servers, serverId) {
        if (serverId != null) servers.firstOrNull { it.id == serverId } else null
    }

    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var secondaryUrl by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var remoteWriteEnabled by remember { mutableStateOf(false) }
    var streamMaxBitRate by remember { mutableStateOf("") }
    var downloadMaxBitRate by remember { mutableStateOf("") }
    var coverArtSize by remember { mutableStateOf("512") }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var isInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(existing, serverId) {
        if (!isInitialized) {
            if (serverId == null) {
                isInitialized = true
            } else if (existing != null) {
                name = existing.name
                url = existing.config.baseUrl
                secondaryUrl = existing.config.secondaryBaseUrl
                user = existing.config.username
                password = existing.config.password
                remoteWriteEnabled = existing.config.remoteWriteEnabled
                streamMaxBitRate = existing.config.streamMaxBitRate.takeIf { it > 0 }?.toString().orEmpty()
                downloadMaxBitRate = existing.config.downloadMaxBitRate.takeIf { it > 0 }?.toString().orEmpty()
                coverArtSize = (existing.config.coverArtSize.takeIf { it > 0 } ?: 512).toString()
                isInitialized = true
            }
        }
    }

    val pageBackground = com.ella.music.ui.settings.editorialSettingsPalette().paper

    val doSave = {
        if (!saving && url.isNotBlank()) {
            saving = true
            status = null
            scope.launch {
                val id = existing?.id ?: serverId ?: settingsManager.newRemoteServerId()
                val trimmedUrl = url.trim().trimEnd('/')
                val displayName = name.trim().ifBlank {
                    trimmedUrl.substringAfter("://").substringBefore('/').ifBlank { trimmedUrl }
                }
                runCatching {
                    if (isSubsonicLike) {
                        val config = RemoteMusicSourceConfig(
                            provider = provider,
                            baseUrl = trimmedUrl,
                            username = user.trim(),
                            password = password,
                            secondaryBaseUrl = secondaryUrl.trim().trimEnd('/'),
                            remoteWriteEnabled = remoteWriteEnabled,
                            streamMaxBitRate = streamMaxBitRate.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            downloadMaxBitRate = downloadMaxBitRate.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            coverArtSize = coverArtSize.toIntOrNull()?.coerceIn(64, 2048) ?: 512
                        )
                        navidromeService.test(config)
                        val server = SavedRemoteServer(id = id, name = displayName, config = config)
                        when (provider) {
                            RemoteMusicProvider.Navidrome -> settingsManager.upsertNavidromeServer(server)
                            RemoteMusicProvider.OpenSubsonic -> settingsManager.upsertOpenSubsonicServer(server)
                            RemoteMusicProvider.Emby,
                            RemoteMusicProvider.Lx -> error("Unsupported Subsonic-like provider: ${provider.id}")
                        }
                    } else {
                        error("Unsupported remote server provider: ${provider.id}")
                    }
                }.onSuccess {
                    context.toast(context.getString(R.string.remote_source_saved_named, providerName))
                    saving = false
                    onSaved()
                }.onFailure { error ->
                    saving = false
                    status = error.localizedMessage ?: context.getString(R.string.remote_source_request_failed)
                }
            }
        }
    }

    BackHandler(onBack = onBack)

    val editorBackdrop = rememberLayerBackdrop()
    androidx.compose.runtime.CompositionLocalProvider(
        com.ella.music.ui.components.LocalSharedAppBackgroundVisible provides false,
        com.ella.music.ui.components.LocalSettingsCardFrosting provides null
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        EllaSmallTopAppBar(
            backdrop = editorBackdrop,
            title = stringResource(if (serverId == null) R.string.remote_server_add else R.string.remote_server_edit),
            color = pageBackground,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = GlassChevronBackwardIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = doSave,
                    enabled = !saving && url.isNotBlank()
                ) {
                    Icon(
                        imageVector = EllaIcons.Ok,
                        contentDescription = stringResource(R.string.common_save),
                        tint = if (!saving && url.isNotBlank()) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .ellaLayerBackdrop(editorBackdrop)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            SettingsCardGroup {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WebDavTextField(stringResource(R.string.remote_server_name_label), name, onValueChange = { name = it })
                    WebDavTextField(stringResource(R.string.webdav_url), url, onValueChange = { url = it })
                    // Plain HTTP is supported on purpose (a self-hosted machine without a
                    // certificate), so say out loud what that costs instead of refusing it.
                    if (isInsecureHttpUrl(url) || isInsecureHttpUrl(secondaryUrl)) {
                        Text(
                            text = stringResource(R.string.remote_server_http_warning),
                            color = MiuixTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    if (isSubsonicLike) {
                        WebDavTextField(
                            stringResource(R.string.remote_server_secondary_url_label),
                            secondaryUrl,
                            onValueChange = { secondaryUrl = it }
                        )
                    }
                    WebDavTextField(stringResource(R.string.webdav_username), user, onValueChange = { user = it })
                    WebDavTextField(
                        label = stringResource(R.string.webdav_password),
                        value = password,
                        onValueChange = { password = it },
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (isSubsonicLike) {
                        WebDavTextField(
                            stringResource(R.string.remote_server_stream_bitrate_label),
                            streamMaxBitRate,
                            onValueChange = { streamMaxBitRate = it.filter(Char::isDigit).take(4) }
                        )
                        WebDavTextField(
                            stringResource(R.string.remote_server_download_bitrate_label),
                            downloadMaxBitRate,
                            onValueChange = { downloadMaxBitRate = it.filter(Char::isDigit).take(4) }
                        )
                        WebDavTextField(
                            stringResource(R.string.remote_server_cover_size_label),
                            coverArtSize,
                            onValueChange = { coverArtSize = it.filter(Char::isDigit).take(4) }
                        )
                        SwitchPreference(
                            title = stringResource(R.string.remote_playlist_write_title),
                            summary = stringResource(R.string.remote_playlist_write_summary),
                            checked = remoteWriteEnabled,
                            onCheckedChange = { remoteWriteEnabled = it }
                        )
                    }
                }
            }

            status?.let {
                Text(
                    text = it,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Button(
                onClick = doSave,
                enabled = !saving && url.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = stringResource(R.string.common_save),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
    }
}

@Composable
private fun WebDavTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        singleLine = true,
        visualTransformation = visualTransformation,
        modifier = modifier
    )
}
