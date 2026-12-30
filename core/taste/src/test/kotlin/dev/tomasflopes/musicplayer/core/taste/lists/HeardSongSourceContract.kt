package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.taste.score.completedPlay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Every [HeardSongSource] over the listening log must pass these. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class HeardSongSourceContract {
    /** A source over an empty log, and the way to append to that log. */
    abstract fun subject(): Pair<HeardSongSource, (PlayEvent) -> Unit>

    @Test
    fun `an empty log gives an empty set`() =
        runTest {
            assertEquals(emptySet<SongId>(), subject().first.observeHeardIds().first())
        }

    @Test
    fun `a full play is heard, however old it is`() =
        runTest {
            val (source, append) = subject()
            append(completedPlay(1, 0))

            assertEquals(setOf(SongId(1)), source.observeHeardIds().first())
        }

    @Test
    fun `it emits again only when the set changes`() =
        runTest {
            val (source, append) = subject()
            val seen = mutableListOf<Set<SongId>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { source.observeHeardIds().toList(seen) }

            append(completedPlay(1, 0))
            append(completedPlay(1, 500_000))
            append(completedPlay(2, 1_000_000))
            testScheduler.runCurrent()

            assertEquals(listOf(emptySet(), setOf(SongId(1)), setOf(SongId(1), SongId(2))), seen)
        }
}
