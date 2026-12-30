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
    private val red = IntArray(16) { 0xFFCC2222.toInt() }

    @Test
    fun `places asking together for one album share one computation`() =
        runTest {
            var reads = 0
            val tints =
                CachedCoverTints({ _ ->
                    reads++
                    delay(10)
                    red
                }, StandardTestDispatcher(testScheduler))

            val results =
                listOf(1, 2, 3)
                    .map { id -> async { tints.tint(testSong(id.toLong(), albumId = 7, hasCover = true)) } }
                    .awaitAll()

            assertEquals(1, reads)
            assertEquals(setOf(tintFromPixels(red)), results.toSet())
        }

    @Test
    fun `a song without a cover does not colour its album`() =
        runTest {
            val tints =
                CachedCoverTints({ song -> red.takeIf { song.hasCover } }, StandardTestDispatcher(testScheduler))

            tints.tint(testSong(1, albumId = 7))

            assertEquals(tintFromPixels(red), tints.tint(testSong(2, albumId = 7, hasCover = true)))
        }

    @Test
    fun `a failed read is not kept`() =
        runTest {
            var reads = 0
            val tints = CachedCoverTints({ red.takeIf { reads++ > 0 } }, StandardTestDispatcher(testScheduler))
            val song = testSong(1, hasCover = true)

            assertEquals(song.coverTile().color, tints.tint(song))
            assertEquals(tintFromPixels(red), tints.tint(song))
        }

    @Test
    fun `a song without a cover takes its tile's colour`() =
        runTest {
            val song = testSong(1)
            val tints = CachedCoverTints({ null }, StandardTestDispatcher(testScheduler))

            assertEquals(song.coverTile().color, tints.tint(song))
        }
}
