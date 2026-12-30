package dev.tomasflopes.musicplayer.core.taste.helper

import java.time.Clock
import java.time.ZoneId

/** How often the card was closed on a day. Only the latest day is kept. */
interface HelperCloses {
    /** Closes recorded for [epochDay]; 0 for any other day than the latest one. */
    suspend fun closesOn(epochDay: Long): Int

    suspend fun addClose(epochDay: Long)
}

/** The owner's calendar day, which "until tomorrow" goes by. */
class LocalDay(
    private val clock: Clock,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    fun epochDay(): Long =
        clock
            .instant()
            .atZone(zone())
            .toLocalDate()
            .toEpochDay()
}
