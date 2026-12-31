package dev.tomasflopes.musicplayer.core.taste.lists

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class ListDay(
    val date: LocalDate,
    val startEpochMs: Long,
    val seed: Long,
)

class DailySeed(
    private val listId: String,
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private var holders = 0
    private var held: ListDay? = null

    @Synchronized
    fun hold(): Hold {
        val day = held?.takeIf { holders > 0 } ?: today().also { held = it }
        holders++
        return Hold(day)
    }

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

fun listDay(
    listId: String,
    date: LocalDate,
    zone: ZoneId,
): ListDay {
    val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val seed = mix64((date.toEpochDay() shl Int.SIZE_BITS) + listId.hashCode())
    return ListDay(date, start, seed)
}
