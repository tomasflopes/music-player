package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import dev.tomasflopes.musicplayer.core.taste.mix.RowLearning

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
