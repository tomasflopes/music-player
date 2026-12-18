package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InMemoryLibraryWriterTest {
    @Test
    fun `the in-memory writer meets the contract`() {
        val failures =
            LibraryWriterContract
                .checks {
                    val w = InMemoryLibraryWriter()
                    object : WriterHarness {
                        override val writer = w

                        override fun files() = w.snapshot()
                    }
                }.mapNotNull { c -> runCatching { c.run() }.exceptionOrNull()?.let { "${c.name}: ${it.message}" } }
        assertTrue(failures.isEmpty(), "Failed checks:\n${failures.joinToString("\n")}")
    }
}
