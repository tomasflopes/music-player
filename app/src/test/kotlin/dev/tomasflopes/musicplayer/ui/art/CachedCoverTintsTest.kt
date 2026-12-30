package dev.tomasflopes.musicplayer.ui.art

import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CachedCoverTintsTest {
    @Test
    fun `places asking together for one album share one computation`() =
        runTest {
            var reads = 0
            val tints =
                CachedCoverTints({ _ ->
                    reads++
                    delay(10)
                    null
                }, StandardTestDispatcher(testScheduler))

            val results =
                listOf(1, 2, 3)
                    .map { id -> async { tints.tint(testSong(id.toLong(), albumId = 7)) } }
                    .awaitAll()

            assertEquals(1, reads)
            assertEquals(1, results.toSet().size)
        }

    @Test
    fun `a song without a cover takes its tile's colour`() =
        runTest {
            val song = testSong(1)
            val tints = CachedCoverTints({ null }, StandardTestDispatcher(testScheduler))

            assertEquals(song.coverTile().color, tints.tint(song))
        }
}
