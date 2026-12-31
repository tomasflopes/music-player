package dev.tomasflopes.musicplayer.core.model.stats

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InMemoryListeningAggregatesTest {
    @Test
    fun `the in-memory aggregates meet the contract`() {
        val failures =
            ListeningAggregatesContract
                .checks { songs, plays ->
                    InMemoryListeningAggregates(songs, plays, ListeningAggregatesContract.countedPlay)
                }.mapNotNull { check ->
                    runCatching { check.run() }.exceptionOrNull()?.let { "${check.name}: ${it.message}" }
                }

        assertTrue(failures.isEmpty(), "Failed checks:\n${failures.joinToString("\n")}")
    }
}
