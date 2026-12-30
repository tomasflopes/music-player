package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.score.BrowsingBursts
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules

/**
 * Whether the log asks for the card now (ADR 0153). A burst is what [BrowsingBursts] says it is. Each burst is
 * offered once: the caller keeps [Verdict.handledUntilMs] and passes it back, so a burst that grows stays handled.
 */
class HelperDecision(
    private val config: HelperConfig = HelperConfig(),
    taste: TasteConfig = TasteConfig(),
) {
    private val bursts = BrowsingBursts(taste.burst)
    private val rules = SignalRules(taste.weights)
    private val maxGapMs = taste.burst.maxGapMs

    data class Verdict(
        val show: Boolean,
        val handledUntilMs: Long,
    )

    /** [events] are the last rows of the log, oldest first. */
    fun decide(
        events: List<PlayEvent>,
        nowMs: Long,
        handledUntilMs: Long,
        closesToday: Int,
    ): Verdict {
        val burst =
            bursts
                .ongoing(events, events.map(rules::outcomeOf))
                ?.takeIf { nowMs - it.last().startedAtEpochMs <= maxGapMs }
                ?: return Verdict(show = false, handledUntilMs)
        val isNew = burst.first().startedAtEpochMs > handledUntilMs
        return Verdict(
            show = isNew && closesToday < config.closesUntilQuiet,
            handledUntilMs = maxOf(handledUntilMs, burst.last().startedAtEpochMs),
        )
    }
}
