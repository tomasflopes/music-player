package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.SongId

data class MixLearning(
    val liked: List<SongId> = emptyList(),
    val banned: Set<SongId> = emptySet(),
    val playedInMix: Set<SongId> = emptySet(),
    val informativeRows: Int = 0,
) {
    init {
        require(informativeRows >= 0) { "informativeRows must not be negative: $informativeRows" }
    }

    companion object {
        val EMPTY = MixLearning()
    }
}
