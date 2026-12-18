package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.runBlocking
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

                        override fun childrenQueries() = 0

                        override fun fill(
                            dir: String,
                            count: Int,
                        ) = runBlocking {
                            repeat(count) { i ->
                                w.writePartial("$dir/fill$i.txt", 1, false) { it.write(1) }
                                w.commit("$dir/fill$i.txt", 1, 1)
                            }
                        }
                    }
                }.mapNotNull { c -> runCatching { c.run() }.exceptionOrNull()?.let { "${c.name}: ${it.message}" } }
        assertTrue(failures.isEmpty(), "Failed checks:\n${failures.joinToString("\n")}")
    }
}
