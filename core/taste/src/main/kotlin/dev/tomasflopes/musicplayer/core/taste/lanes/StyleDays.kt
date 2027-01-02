package dev.tomasflopes.musicplayer.core.taste.lanes

import kotlin.random.Random

private const val DAYS_PER_CYCLE = 2L
private const val ALL_SHOWN_UP_TO = 4

fun stylesOfDay(
    styleIds: Collection<Int>,
    epochDay: Long,
): List<Int> {
    val order = styleIds.sorted().shuffled(Random(epochDay.floorDiv(DAYS_PER_CYCLE)))
    if (order.size <= ALL_SHOWN_UP_TO) return order
    val half = (order.size + 1) / 2
    return if (epochDay.mod(DAYS_PER_CYCLE) == 0L) order.take(half) else order.drop(half)
}
