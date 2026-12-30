package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.score.BrowsingBursts
import dev.tomasflopes.musicplayer.core.taste.score.PlayOutcome
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules

/**
 * Which songs the log says the owner has heard (ADR 0143). A song is heard after one play of at least
 * [HeardConfig.minListenedMs], a completed play of a shorter song, or [HeardConfig.minSkips] rows that ended as
 * skipped. Rows inside a browsing burst ([BrowsingBursts]) never count. Outcomes and bursts are the taste code's own.
 */
class HeardRule(
    private val config: HeardConfig = HeardConfig(),
    tasteConfig: TasteConfig = TasteConfig(),
) {
    private val rules = SignalRules(tasteConfig.weights)
    private val bursts = BrowsingBursts(tasteConfig.burst)

    /**
     * The songs heard by the rows of [events] that started at or after [sinceEpochMs]. [events] is oldest first.
     * Bursts are found over all of [events], so one that began before [sinceEpochMs] is still a burst.
     */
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
            if (playedEnough(event, outcomes[index])) heard += event.songId
            if (event.endedBy == EndedBy.SKIPPED) skips.merge(event.songId, 1, Int::plus)
        }
        skips.forEach { (song, count) -> if (count >= config.minSkips) heard += song }
        return heard
    }

    private fun playedEnough(
        event: PlayEvent,
        outcome: PlayOutcome,
    ): Boolean =
        event.listenedMs >= config.minListenedMs ||
            (outcome == PlayOutcome.COMPLETED && event.songDurationMs < config.minListenedMs)
}
