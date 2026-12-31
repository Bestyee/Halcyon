package com.ella.music.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.SettingsManager
import com.ella.music.data.remote.*
import com.ella.music.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun welcomeServerUrl(raw: String): HttpUrl? = raw.trim().toHttpUrlOrNull()?.takeIf {
    it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null
}

internal fun HttpUrl.needsLanPermission(): Boolean {
    if (':' in host) {
        val prefix = host.substringBefore(':').toIntOrNull(16) ?: return false
        return prefix in 0xfc00..0xfdff || prefix in 0xfe80..0xfebf
    }
    val address = host.substringBefore('.')
    return !host.contains('.') || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa") ||
        address == "10" || host.startsWith("192.168.") || host.startsWith("169.254.") ||
        (address == "172" && host.split('.').getOrNull(1)?.toIntOrNull() in 16..31)
}

internal fun welcomeServer(
    url: HttpUrl, username: String, password: String, servers: List<SavedRemoteServer>, newId: () -> String
): SavedRemoteServer {
    val existing = servers.find {
        it.config.username == username && it.config.baseUrl.toHttpUrlOrNull()?.toString()?.trimEnd('/') ==
            url.toString().trimEnd('/')
    }
    if (existing != null) return existing.copy(config = existing.config.copy(password = password, token = ""))
    return SavedRemoteServer(newId(), url.host, RemoteMusicSourceConfig(
        provider = RemoteMusicProvider.Navidrome, baseUrl = url.toString().trimEnd('/'),
        username = username, password = password, serverName = url.host
    ))
}

@Composable
internal fun ColumnScope.ServerSetup(vm: MainViewModel, done: () -> Unit) {
    val settings = vm.settingsManager
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var address by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val current by settings.navidromeConfig.collectAsState(initial = null)
    val url = remember(address) { welcomeServerUrl(address) }
    fun connect() {
        val target = url ?: return
        if (username.isBlank() || password.isBlank()) {
            error = R.string.welcome_server_required
            return
        }
        busy = true
        scope.launch {
            try {
                val entry = welcomeServer(target, username.trim(), password,
                    settings.navidromeServers.first(), settings::newRemoteServerId)
                NavidromeService(context.applicationContext).test(entry.config.copy(secondaryBaseUrl = ""))
                settings.upsertNavidromeServer(entry)
                settings.setActiveNavidromeServer(entry.id)
                vm.setLibrarySource(SettingsManager.LIBRARY_SOURCE_NAVIDROME, forceRefresh = true)
                done()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = R.string.welcome_server_failed
            } finally {
                busy = false
            }
        }
    }
    val lan = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) connect() else error = R.string.welcome_server_lan
    }
    ServerField(R.string.welcome_server_address, address, KeyboardType.Uri, busy, "https://") {
        address = it
        error = 0
    }
    ServerField(R.string.welcome_username, username, KeyboardType.Text, busy) {
        username = it
        error = 0
    }
    ServerField(R.string.welcome_password, password, KeyboardType.Password, busy) {
        password = it
        error = 0
    }
    if (error != 0) WelcomeError(error)
    if (url?.isHttps == false) WelcomeText(stringResource(R.string.welcome_server_http), 12, Color(0xFF974A24))
    current?.takeIf { it.isConfigured && !busy }?.let { saved ->
        val name = saved.serverName.ifBlank { saved.baseUrl.toHttpUrlOrNull()?.host.orEmpty() }
        WelcomeLink(stringResource(R.string.welcome_server_existing, name)) {
            if (vm.librarySources.catalog.value.server.isEmpty() && !vm.isScanning.value) vm.scanMusic()
            done()
        }
    }
    Spacer(Modifier.weight(1f))
    Spacer(Modifier.height(16.dp))
    WelcomeAction(if (busy) R.string.welcome_server_busy else R.string.welcome_server_connect, !busy) {
        focus.clearFocus()
        when {
            url == null -> error = R.string.remote_source_url_invalid
            username.isBlank() || password.isBlank() -> error = R.string.welcome_server_required
            Build.VERSION.SDK_INT >= 37 && url.needsLanPermission() &&
                context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED ->
                lan.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            else -> connect()
        }
    }
}

@Composable
private fun ServerField(
    label: Int, value: String, type: KeyboardType, busy: Boolean, placeholder: String = "",
    change: (String) -> Unit
) {
    val text = stringResource(label)
    val secret = type == KeyboardType.Password
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(15.dp)
    Column(Modifier.fillMaxWidth().padding(bottom = 17.dp)) {
        WelcomeText(text, 13, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        BasicTextField(value, change, Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .background(Color.White, shape).border(1.dp, if (focused) Sea else Hairline, shape)
            .semantics { contentDescription = text }.padding(16.dp),
            interactionSource = interaction, enabled = !busy, singleLine = true,
            cursorBrush = SolidColor(Sea), textStyle = TextStyle(color = Ink, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(keyboardType = type,
                imeAction = if (secret) ImeAction.Done else ImeAction.Next, autoCorrectEnabled = false),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) WelcomeText(placeholder, 15, Muted)
                    inner()
                }
            })
    }
}
