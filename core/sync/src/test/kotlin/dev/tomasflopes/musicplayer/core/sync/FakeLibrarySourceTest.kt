package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FakeLibrarySourceTest {
    @Test
    fun `the fake source meets the contract`() {
        val failures =
            LibrarySourceContract
                .checks { FakeSourceHarness() }
                .mapNotNull { c -> runCatching { c.run() }.exceptionOrNull()?.let { "${c.name}: $it" } }
        assertTrue(failures.isEmpty()) { failures.joinToString("\n") }
    }
}
