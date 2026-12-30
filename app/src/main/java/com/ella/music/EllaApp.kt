package com.ella.music

import android.app.Application
import com.ella.music.data.AppLogcatCollector
import com.ella.music.data.AppLogStore
import com.ella.music.data.SettingsManager
import com.ella.music.data.repository.RemoteAudioCache
import com.ella.music.oem.AppMemoryTrimAdapter
import com.ella.music.ui.LibrarySortUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EllaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Before anything touches DataStore: tells a clean install apart from an over-install.
        runCatching { com.ella.music.data.AppUpgradeNotice.capture(this) }
        RemoteAudioCache.init(this)
        AppLogStore.install(this)
        AppLogcatCollector.start(this)
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            AppLogStore.crash(this, thread.name, throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
        AppLogStore.info(this, "EllaApp", "Application started")
        AppMemoryTrimAdapter.initialize(this)

        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val settingsManager = SettingsManager.getInstance(this)

        // Warm the process-wide sort singleton off the main thread. runBlocking here previously
        // stalled Application.onCreate (and cold start) whenever DataStore was slow — especially
        // painful after a huge Navidrome sync left a large prefs/cache footprint.
        // Lists may briefly use defaults then recompose once warmUp finishes (#210/#126/#133).
        appScope.launch {
            runCatching { LibrarySortUiState.warmUp(settingsManager) }
        }
    }
}
