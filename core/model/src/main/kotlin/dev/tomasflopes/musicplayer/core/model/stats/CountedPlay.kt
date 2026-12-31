package dev.tomasflopes.musicplayer.core.model.stats

import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent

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
