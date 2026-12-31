package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.score.BrowsingBursts
import dev.tomasflopes.musicplayer.core.taste.score.PlayOutcome
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules

data class SongSkips(
    val songId: SongId,
    val skips: Int,
)

class MostSkipped(
    tasteConfig: TasteConfig,
    private val config: StatsConfig,
) {
    private val rules = SignalRules(tasteConfig.weights)
    private val bursts = BrowsingBursts(tasteConfig.burst)

    fun of(rows: List<PlayEvent>): List<SongSkips> {
        val outcomes = rows.map(rules::outcomeOf)
        val inBurst = bursts.softened(rows, outcomes)
        return rows.indices
            .filter { rows[it].endedBy == EndedBy.SKIPPED && outcomes[it] in SKIPS && !inBurst[it] }
            .groupingBy { rows[it].songId.value }
            .eachCount()
            .filterValues { it >= config.minSkips }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })
            .take(config.topSize)
            .map { SongSkips(SongId(it.key), it.value) }
    }

    private companion object {
        val SKIPS = setOf(PlayOutcome.SKIPPED_EARLY, PlayOutcome.SKIPPED_MID, PlayOutcome.SKIPPED_LATE)
    }
}
