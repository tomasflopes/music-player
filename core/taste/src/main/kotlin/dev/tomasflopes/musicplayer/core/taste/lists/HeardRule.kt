package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.config.countedPlay
import dev.tomasflopes.musicplayer.core.taste.score.BrowsingBursts
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules

class HeardRule(
    private val config: HeardConfig = HeardConfig(),
    tasteConfig: TasteConfig = TasteConfig(),
) {
    private val rules = SignalRules(tasteConfig.weights)
    private val bursts = BrowsingBursts(tasteConfig.burst)
    private val countedPlay = countedPlay(config, tasteConfig.weights)

    fun heard(
        events: List<PlayEvent>,
        sinceEpochMs: Long = Long.MIN_VALUE,
    ): Set<SongId> {
        val outcomes = events.map(rules::outcomeOf)
        val inBurst = bursts.softened(events, outcomes)
        val heard = HashSet<SongId>()
        val skips = HashMap<SongId, Int>()
        events.forEachIndexed { index, event ->
            if (event.startedAtEpochMs < sinceEpochMs || inBurst[index]) return@forEachIndexed
            if (countedPlay.counts(event)) heard += event.songId
            if (event.endedBy == EndedBy.SKIPPED) skips.merge(event.songId, 1, Int::plus)
        }
        skips.forEach { (song, count) -> if (count >= config.minSkips) heard += song }
        return heard
    }
}
