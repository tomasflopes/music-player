package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.taste.score.FakePlayEventSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

class HeardSongsTest : HeardSongSourceContract() {
    override fun subject(): Pair<HeardSongSource, (PlayEvent) -> Unit> {
        val log = FakePlayEventSource()
        return HeardSongs(log, HeardRule(), EmptyCoroutineContext) to log::append
    }

    @Test
    fun `it asks for the whole log`() =
        runTest {
            val log = FakePlayEventSource()

            HeardSongs(log, HeardRule(), EmptyCoroutineContext).observeHeardIds().first()

            assertEquals(listOf(0L), log.requestedSince)
        }
}
