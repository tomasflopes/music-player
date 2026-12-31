package dev.tomasflopes.musicplayer.debug.labels

import kotlin.random.Random

data class Slot(
    val songId: Long,
    val repeat: Boolean,
    val test: Boolean,
)

object SessionOrder {
    fun of(
        songs: List<Long>,
        seed: Long,
    ): List<Slot> {
        val random = Random(seed)
        val test = songs.shuffled(random).take(LabelConfig.TEST_SONGS).toHashSet()
        val order = songs.shuffled(random).mapTo(ArrayList()) { Slot(it, repeat = false, test = it in test) }
        val repeated =
            order
                .take((order.size - LabelConfig.REPEAT_DISTANCE + 1).coerceAtLeast(0))
                .shuffled(random)
                .take(LabelConfig.REPEATS)
        for (first in repeated) {
            val earliest = order.indexOf(first) + LabelConfig.REPEAT_DISTANCE
            order.add(random.nextInt(earliest, order.size + 1), first.copy(repeat = true))
        }
        return order
    }
}
