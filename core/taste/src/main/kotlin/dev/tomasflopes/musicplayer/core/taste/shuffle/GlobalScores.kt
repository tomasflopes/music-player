package dev.tomasflopes.musicplayer.core.taste.shuffle

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

fun interface GlobalScores {
    fun snapshot(): Map<SongId, Double>
}

class BoardGlobalScores(
    board: ScoreBoard,
    scope: CoroutineScope,
) : GlobalScores {
    @Volatile private var latest: Map<SongId, Double> = emptyMap()

    init {
        board.observeRanked().onEach { ranked -> latest = ranked.associate { it.songId to it.score } }.launchIn(scope)
    }

    override fun snapshot(): Map<SongId, Double> = latest
}
