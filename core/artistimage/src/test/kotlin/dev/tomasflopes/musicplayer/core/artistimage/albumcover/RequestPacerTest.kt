package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RequestPacerTest {
    @Test
    fun `at most 25 requests in five seconds`() =
        runTest {
            var now = 0L
            val waits = mutableListOf<Long>()
            val pacer =
                RequestPacer({ now }, wait = {
                    waits += it
                    now += it
                })

            repeat(25) { pacer.awaitTurn() }
            assertEquals(emptyList<Long>(), waits)
            now = 2_000
            pacer.awaitTurn()

            assertEquals(listOf(3_000L), waits)
        }
}
