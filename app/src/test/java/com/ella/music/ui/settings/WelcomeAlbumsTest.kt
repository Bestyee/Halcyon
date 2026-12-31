package com.ella.music.ui.settings

import com.ella.music.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class WelcomeAlbumsTest {
    @Test
    fun choosesThreeDistinctAlbumsEvenWhenRemoteAlbumIdsAreAllZero() {
        val tracks = listOf("A", "A", "B", "C", "D").mapIndexed { index, album ->
            Song(index.toLong(), "Track $index", "Artist", album, 0L, 120000L, "/$index", "$index.flac")
        }
        assertEquals(listOf("A", "B", "C"), welcomeAlbums(tracks).map { it.album })
    }
}
