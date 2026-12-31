package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace

fun interface MixRanking {
    fun keyOf(row: Int): Double
}

interface MixQuery {
    fun ranking(
        space: SoundSpace,
        anchors: List<DoubleArray>,
    ): MixRanking?
}
