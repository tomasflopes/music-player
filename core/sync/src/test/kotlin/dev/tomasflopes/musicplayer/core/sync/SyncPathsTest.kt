package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SyncPathsTest {
    @Test fun `bad paths throw`() {
        listOf("", "/x.mp3", "a//b.mp3", "../x.mp3", "a/./b.mp3", "a/", "x.mp3.partial").forEach {
            assertThrows(IllegalArgumentException::class.java, { SyncPaths.check(it) }, it)
        }
    }

    @Test fun `good paths pass`() {
        SyncPaths.check("HH/Corja - Nós.mp3")
    }

    @Test fun `partial names round trip`() {
        val p = SyncPaths.partialPath("a/b.c.mp3", 12)
        assertEquals("a/b.c.mp3.12.partial", p)
        assertEquals("a/b.c.mp3" to 12L, SyncPaths.parsePartial(p))
        assertEquals(null, SyncPaths.parsePartial("a/b.mp3"))
    }
}
