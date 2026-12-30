package com.ella.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTileMigrationTest {
    @Test fun migrationKeepsVisibleOrderAndSeparatesGroups() {
        val order = "artist,album,recent_playback,playlist,downloads,genre,year"
        val shortcuts = migratedHomeItems(order, "album", true).split(',')
        val features = migratedHomeItems(order, "album", false).split(',')
        assertEquals(listOf("artist", "recent_playback", "playlist", "downloads"), shortcuts)
        assertEquals("genre", features.first())
        assertTrue(shortcuts.intersect(features.toSet()).isEmpty())
        assertFalse("album" in features)
    }

    @Test fun tabletsDefaultToEightShortcutsWhilePhonesKeepFour() {
        val order = SettingsManager.DEFAULT_HOME_LIBRARY_TILE_ORDER
        assertEquals(4, defaultHomeShortcutCount(599))
        assertEquals(8, defaultHomeShortcutCount(600))
        val shortcuts = migratedHomeItems(order, "", true, defaultHomeShortcutCount(800)).split(',')
        val features = migratedHomeItems(order, "", false, defaultHomeShortcutCount(800)).split(',')
        assertEquals(order.split(',').take(8), shortcuts)
        assertTrue(shortcuts.intersect(features.toSet()).isEmpty())
        assertEquals(4, migratedHomeItems(order, "", true).split(',').size)
    }
}
