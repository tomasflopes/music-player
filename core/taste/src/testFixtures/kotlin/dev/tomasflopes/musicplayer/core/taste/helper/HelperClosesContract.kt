package dev.tomasflopes.musicplayer.core.taste.helper

import kotlinx.coroutines.runBlocking

/** What every [HelperCloses] must do. */
object HelperClosesContract {
    /** [closes] is a fresh store with nothing recorded. */
    fun check(closes: HelperCloses) =
        runBlocking {
            expect(closes, day = 100, count = 0)
            closes.addClose(100)
            closes.addClose(100)
            expect(closes, day = 100, count = 2)
            expect(closes, day = 101, count = 0)
            closes.addClose(101)
            expect(closes, day = 101, count = 1)
        }

    private suspend fun expect(
        closes: HelperCloses,
        day: Long,
        count: Int,
    ) {
        val found = closes.closesOn(day)
        check(found == count) { "day $day: expected $count closes, found $found" }
    }
}
