package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.score.BrowsingBursts
import dev.tomasflopes.musicplayer.core.taste.score.PlayOutcome
import dev.tomasflopes.musicplayer.core.taste.score.SignalRules
import dev.tomasflopes.musicplayer.core.taste.score.TasteScorer
import kotlinx.coroutines.flow.first

private const val MS_PER_DAY = 86_400_000L

fun interface MixScoreBoard {
    suspend fun of(
        mixId: MixId,
        now: Long,
    ): MixLearning
}

class OnDemandMixScoreBoard(
    private val events: PlayEventSource,
    taste: TasteConfig,
    config: MixConfig,
) : MixScoreBoard {
    private val learning = RowLearning(events, taste, config)

    override suspend fun of(
        mixId: MixId,
        now: Long,
    ): MixLearning = learning.of(now) { it.mixId == mixId.value }
}

class RowLearning(
    private val events: PlayEventSource,
    taste: TasteConfig,
    private val config: MixConfig,
) {
    private val horizonMs = taste.decay.horizonMs
    private val scorer = TasteScorer(taste.copy(skipShare = 1.0))
    private val rules = SignalRules(taste.weights)
    private val bursts = BrowsingBursts(taste.burst)

    suspend fun of(
        now: Long,
        own: (PlayEvent) -> Boolean,
    ): MixLearning {
        val since = now - horizonMs
        val rows = events.observeSince(since).first().filter { own(it) && it.startedAtEpochMs >= since }
        if (rows.isEmpty()) return MixLearning.EMPTY
        val scores = scorer.score(rows, now)
        val coolDownFrom = now - config.mixRepeatDays * MS_PER_DAY
        val outcomes = rows.map(rules::outcomeOf)
        val softened = bursts.softened(rows, outcomes)
        return MixLearning(
            liked = scores.filter { it.score >= config.likedMinScore }.map { it.songId },
            banned = scores.filter { it.score <= config.bannedScore }.mapTo(HashSet()) { it.songId },
            playedInMix = rows.filter { it.startedAtEpochMs >= coolDownFrom }.mapTo(HashSet()) { it.songId },
            informativeRows = rows.indices.count { outcomes[it] != PlayOutcome.NEUTRAL && !softened[it] },
        )
    }
}
