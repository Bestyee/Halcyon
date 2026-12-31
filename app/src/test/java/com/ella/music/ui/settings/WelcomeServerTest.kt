package com.ella.music.ui.settings

import com.ella.music.data.remote.RemoteMusicProvider
import com.ella.music.data.remote.RemoteMusicSourceConfig
import com.ella.music.data.remote.SavedRemoteServer
import org.junit.Assert.*
import org.junit.Test

class WelcomeServerTest {
    private val server = SavedRemoteServer("home", "My music", RemoteMusicSourceConfig(
        RemoteMusicProvider.Navidrome, "https://music.example.org/sub", "one",
        secondaryBaseUrl = "http://nas.local", streamMaxBitRate = 160
    ))

    @Test
    fun rejectsEmbeddedSecretsAndUnsupportedAddressForms() {
        for (url in listOf("ftp://host", "example.org", "https://user:pass@host", "https://host/?token=x", "https://host/#fragment")) {
            assertNull(url, welcomeServerUrl(url))
        }
    }

    @Test
    fun recognizesLocalAddressesWithoutPromptingForPublicHosts() {
        for (host in listOf("nas.local", "nas", "192.168.1.3", "172.31.1.2", "10.0.0.2", "[fd00::1]")) {
            assertTrue(host, welcomeServerUrl("http://$host:4533")!!.needsLanPermission())
        }
        for (host in listOf("music.example.org", "172.32.1.1", "[2001:db8::2]")) {
            assertFalse(host, welcomeServerUrl("https://$host")!!.needsLanPermission())
        }
    }

    @Test
    fun matchingAccountKeepsIdentityAndAdvancedSettings() {
        val url = welcomeServerUrl("  https://MUSIC.example.org:443/sub/ ")!!
        val result = welcomeServer(url, "one", "replacement", listOf(server)) { error("Duplicate account") }
        assertEquals(server.copy(config = server.config.copy(password = "replacement")), result)
    }

    @Test
    fun differentAccountGetsItsOwnEntryWithoutInheritingPrivateSettings() {
        val url = welcomeServerUrl("https://music.example.org/sub/")!!
        val result = welcomeServer(url, "two", "pass", listOf(server)) { "new" }
        assertEquals("new", result.id)
        assertEquals("https://music.example.org/sub", result.config.baseUrl)
        assertEquals("", result.config.secondaryBaseUrl)
        assertEquals(0, result.config.streamMaxBitRate)
    }
}
