package dev.tomasflopes.musicplayer.core.taste.helper

class InMemoryHelperCloses : HelperCloses {
    private var day = 0L
    private var count = 0

    override suspend fun closesOn(epochDay: Long): Int = if (epochDay == day) count else 0

    override suspend fun addClose(epochDay: Long) {
        count = closesOn(epochDay) + 1
        day = epochDay
    }
}
