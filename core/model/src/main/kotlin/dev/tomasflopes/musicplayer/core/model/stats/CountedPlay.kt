package dev.tomasflopes.musicplayer.core.model.stats

import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent

/**
 * Whether one log row holds enough listening to be a play (ADR 0143, ADR 0150): at least [minListenedMs], or a
 * completed play of a shorter song. Completed means logged as completed, or listened strictly past
 * [completedFraction] of the song. The numbers come from the taste config; there are no defaults here.
 */
data class CountedPlay(
    val minListenedMs: Long,
    val completedFraction: Double,
) {
    fun counts(event: PlayEvent): Boolean =
        event.listenedMs >= minListenedMs || (event.songDurationMs < minListenedMs && completed(event))

    private fun completed(event: PlayEvent): Boolean =
        event.endedBy == EndedBy.COMPLETED ||
            (event.songDurationMs > 0 && event.listenedMs.toDouble() / event.songDurationMs > completedFraction)
}
