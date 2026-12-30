package dev.tomasflopes.musicplayer.debug.labels

import kotlin.random.Random

/** One place in the order: which song, whether it is its second time, and whether the song is kept aside. */
data class Slot(
    val songId: Long,
    val repeat: Boolean,
    val test: Boolean,
)

/** The seeded order of a session: every song once, some a second time, later, and some marked as test songs. */
object SessionOrder {
    fun of(
        songs: List<Long>,
        seed: Long,
    ): List<Slot> {
        val random = Random(seed)
        val test = songs.shuffled(random).take(LabelConfig.TEST_SONGS).toHashSet()
        val order = songs.shuffled(random).mapTo(ArrayList()) { Slot(it, repeat = false, test = it in test) }
        // Only a song with enough places after it can come back. Inserting never brings an earlier pair closer.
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
