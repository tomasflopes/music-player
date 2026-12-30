package dev.tomasflopes.musicplayer.core.taste.lists

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** The local day a list is picked for: its [date], that day's first instant and the list's random seed for it. */
data class ListDay(
    val date: LocalDate,
    val startEpochMs: Long,
    val seed: Long,
)

/**
 * Hands out the [ListDay] of one dynamic list (ADR 0144). The first holder fixes the local day, everyone who joins
 * while somebody holds it gets the same one, and after the last holder has gone the next one takes the current day.
 * So an open list does not reshuffle at midnight and every collector sees the same songs. Thread safe; one instance
 * per list, and [listId] keeps two lists from sharing random numbers.
 *
 * [clock] only gives the instant; [zone] is read each time a day is fixed, since the owner may travel.
 */
class DailySeed(
    private val listId: String,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private var holders = 0
    private var held: ListDay? = null

    /** A share in the held day until [Hold.close]; closing twice is harmless. */
    @Synchronized
    fun hold(): Hold {
        val day = held?.takeIf { holders > 0 } ?: today().also { held = it }
        holders++
        return Hold(day)
    }

    /** [block] over the held day, which is held for as long as the collection runs, however it ends. */
    fun <T> during(block: (ListDay) -> Flow<T>): Flow<T> =
        flow {
            hold().use { emitAll(block(it.day)) }
        }

    inner class Hold internal constructor(
        val day: ListDay,
    ) : AutoCloseable {
        private var open = true

        override fun close() {
            synchronized(this@DailySeed) {
                if (open) holders--
                open = false
            }
        }
    }

    private fun today(): ListDay {
        val zoneNow = zone()
        return listDay(listId, clock.instant().atZone(zoneNow).toLocalDate(), zoneNow)
    }
}

/** The [ListDay] of [listId] on [date] in [zone], also for a day that has passed. */
fun listDay(
    listId: String,
    date: LocalDate,
    zone: ZoneId,
): ListDay {
    val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val seed = mix64((date.toEpochDay() shl Int.SIZE_BITS) + listId.hashCode())
    return ListDay(date, start, seed)
}
