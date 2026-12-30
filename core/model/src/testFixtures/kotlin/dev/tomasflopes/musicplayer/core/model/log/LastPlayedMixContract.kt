package dev.tomasflopes.musicplayer.core.model.log

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import kotlinx.coroutines.runBlocking

/** What every [LastPlayedMixSource] must do; plain code, so JUnit 5 and JUnit 4 (Room) can both run it. */
object LastPlayedMixContract {
    /** [sourceWith] builds a fresh source whose log holds exactly these rows. */
    fun check(sourceWith: (List<PlayEvent>) -> LastPlayedMixSource) =
        runBlocking {
            val none = sourceWith(emptyList()).mixIdsByLastPlayed()
            check(none.isEmpty()) { "no rows must mean no mixes: $none" }

            val rows = listOf(row(1, 10), row(2, 20), row(null, 30), row(1, 40), row(3, 5))
            val ids = sourceWith(rows).mixIdsByLastPlayed()
            check(ids == listOf(1L, 2L, 3L)) { "each mix once by its latest row, none for rows of no mix: $ids" }
        }

    private fun row(
        mixId: Long?,
        at: Long,
    ) = PlayEvent(SongId(1), at, 200_000, 200_000, EndedBy.COMPLETED, PlaySource.MIX, StartedBy.AUTO, false, mixId)
}
