package dev.tomasflopes.musicplayer.core.taste.helper

import java.time.Clock
import java.time.ZoneId

interface HelperCloses {
    suspend fun closesOn(epochDay: Long): Int

    suspend fun addClose(epochDay: Long)
}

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
