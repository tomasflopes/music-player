package dev.tomasflopes.musicplayer.core.taste.shuffle

import dev.tomasflopes.musicplayer.core.model.SongRef
import kotlin.random.Random

fun interface ShuffleStrategy {
    fun order(
        items: List<SongRef>,
        random: Random,
    ): List<SongRef>

    fun orderAfter(
        preceding: List<SongRef>,
        items: List<SongRef>,
        random: Random,
    ): List<SongRef> = order(items, random)
}
