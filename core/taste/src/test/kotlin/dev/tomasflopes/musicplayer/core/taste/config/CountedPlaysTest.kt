package dev.tomasflopes.musicplayer.core.taste.config

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregatesContract
import dev.tomasflopes.musicplayer.core.taste.score.PlayOutcome
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CountedPlaysTest {
    private val counted = countedPlay(HeardConfig(), TasteConfig().weights)

    @Test
    fun `the aggregate contract checks the numbers the app uses`() {
        assertEquals(ListeningAggregatesContract.countedPlay, counted)
    }

    @Test
    fun `a shorter song counts exactly when the scorer calls it completed`() {
        val rules = SignalRules(TasteConfig().weights)
        val rows =
            EndedBy.entries.flatMap { endedBy ->
                listOf(0L, 1L, 15_999L, 16_000L, 16_001L, 20_000L).flatMap { listened ->
                    listOf(0L, 20_000L).map { duration ->
                        val source = PlaySource.SHUFFLE_ALL
                        PlayEvent(SongId(1), 0, listened, duration, endedBy, source, StartedBy.AUTO, false)
                    }
                }
            }

        rows.forEach { row ->
            assertEquals(rules.outcomeOf(row) == PlayOutcome.COMPLETED, counted.counts(row), "$row")
        }
    }
}
