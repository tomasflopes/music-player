package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.taste.config.BurstRule

class BrowsingBursts(
    private val rule: BurstRule = BurstRule(),
) {
    fun softened(
        events: List<PlayEvent>,
        outcomes: List<PlayOutcome>,
    ): BooleanArray {
        val result = BooleanArray(events.size)
        quickSkipRuns(events, outcomes).flatten().forEach { result[it] = true }
        return result
    }

    fun ongoing(
        events: List<PlayEvent>,
        outcomes: List<PlayOutcome>,
    ): List<PlayEvent>? =
        quickSkipRuns(events, outcomes)
            .lastOrNull()
            ?.takeIf { it.last() == events.lastIndex }
            ?.map(events::get)

    private fun quickSkipRuns(
        events: List<PlayEvent>,
        outcomes: List<PlayOutcome>,
    ): List<List<Int>> {
        val runs = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()

        fun close() {
            if (current.size >= rule.minSkips) runs += current
            current = mutableListOf()
        }

        events.indices.forEach { index ->
            val quick = outcomes[index] == PlayOutcome.SKIPPED_EARLY
            val previous = current.lastOrNull()
            val tooFarApart =
                previous != null && events[index].startedAtEpochMs - events[previous].startedAtEpochMs > rule.maxGapMs
            if (!quick || tooFarApart) close()
            if (quick) current += index
        }
        close()
        return runs
    }
}
