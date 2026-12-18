package dev.tomasflopes.musicplayer.data.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class InventoryPathsTest {
    @Test
    fun `strips the root prefix`() = assertEquals("a.mp3", InventoryPaths.localPath("Music/", "Music/", "a.mp3"))

    @Test
    fun `keeps nested folders`() =
        assertEquals("HH/Corja/Nós.mp3", InventoryPaths.localPath("Music/", "Music/HH/Corja/", "Nós.mp3"))

    @Test
    fun `any case of mp3 counts and is spelled as stored`() =
        assertEquals("x.mP3", InventoryPaths.localPath("Music/", "Music/", "x.mP3"))

    @Test
    fun `partials and other types are left out`() {
        assertNull(InventoryPaths.localPath("Music/", "Music/", "x.mp3.12.partial"))
        assertNull(InventoryPaths.localPath("Music/", "Music/", "x.mp3.PARTIAL"))
        assertNull(InventoryPaths.localPath("Music/", "Music/", "x.flac"))
    }

    @Test
    fun `rows outside the root or without a name are left out`() {
        assertNull(InventoryPaths.localPath("Music/", "Download/", "x.mp3"))
        assertNull(InventoryPaths.localPath("Music/", null, "x.mp3"))
        assertNull(InventoryPaths.localPath("Music/", "Music/", null))
    }

    @Test
    fun `a volume root has an empty prefix`() =
        assertEquals("Music/x.mp3", InventoryPaths.localPath("", "Music/", "x.mp3"))
}
