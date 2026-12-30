package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import dev.tomasflopes.musicplayer.core.taste.mix.RowLearning

/**
 * What a lane learned (ADR 0158): the mix rules over the rows logged as `lane` whose song is in the lane now, so an
 * off-lane song of a steered queue teaches nothing.
 */
class LaneScoreBoard(
    events: PlayEventSource,
    taste: TasteConfig,
    config: MixConfig,
) {
    private val learning = RowLearning(events, taste, config)

    suspend fun of(
        laneSongs: Set<SongId>,
        now: Long,
    ): MixLearning = learning.of(now) { it.source == PlaySource.LANE && it.songId in laneSongs }
}
