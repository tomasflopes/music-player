package dev.tomasflopes.musicplayer.core.taste.lists

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DailySeedTest {
    private val clock = MutableClock(Instant.parse("2026-12-30T23:59:00Z"))
    private var zone: ZoneId = ZoneOffset.UTC
    private val days = DailySeed("discover", clock, { zone })
    private val today = LocalDate.parse("2026-12-30")
    private val tomorrow = today.plusDays(1)

    private fun passMidnight() {
        clock.now = Instant.parse("2026-12-31T00:01:00Z")
    }

    private suspend fun collectedDay(): ListDay = days.during { flowOf(it) }.first()

    @Test
    fun `the same day twice gives the same day and seed`() =
        runTest {
            val first = collectedDay()
            clock.now = Instant.parse("2026-12-30T00:00:00Z")

            assertEquals(first, collectedDay())
            assertEquals(today, first.date)
            assertEquals(Instant.parse("2026-12-30T00:00:00Z").toEpochMilli(), first.startEpochMs)
        }

    @Test
    fun `the next day is taken once everyone has left`() =
        runTest {
            val first = collectedDay()
            passMidnight()

            val second = collectedDay()

            assertEquals(tomorrow, second.date)
            assertNotEquals(first.seed, second.seed)
        }

    @Test
    fun `midnight does not move the day while somebody collects, also for a later collector`() =
        runTest {
            val seen = mutableListOf<ListDay>()
            val first =
                backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                    days.during { forever(it) }.collect { seen += it }
                }
            passMidnight()

            assertEquals(today, collectedDay().date)
            assertEquals(listOf(today), seen.map { it.date })

            first.cancel()
            assertEquals(tomorrow, collectedDay().date)
        }

    @Test
    fun `a failing collection releases the day`() =
        runTest {
            val failing = days.during<ListDay> { flow { error("broken log") } }
            assertThrows(IllegalStateException::class.java) { runBlocking { failing.first() } }
            passMidnight()

            assertEquals(tomorrow, collectedDay().date)
        }

    @Test
    fun `a hold keeps the day without a collector until closed`() =
        runTest {
            val hold = days.hold()
            passMidnight()

            assertEquals(today, collectedDay().date)

            hold.close()
            assertEquals(tomorrow, collectedDay().date)
        }

    @Test
    fun `closing a hold twice does not release another one`() {
        val first = days.hold()
        days.hold()
        first.close()
        first.close()
        passMidnight()

        assertEquals(today, days.hold().day.date)
    }

    @Test
    fun `the time zone is read each time a day is fixed`() =
        runTest {
            val hold = days.hold()
            zone = ZoneOffset.ofHours(2)

            assertEquals(today, collectedDay().date)

            hold.close()
            val travelled = collectedDay()
            assertEquals(tomorrow, travelled.date)
            assertEquals(Instant.parse("2026-12-30T22:00:00Z").toEpochMilli(), travelled.startEpochMs)
        }

    @Test
    fun `two lists get different seeds for the same day`() {
        val other = DailySeed("rewind", clock, { zone })

        assertNotEquals(days.hold().day.seed, other.hold().day.seed)
    }

    private fun forever(day: ListDay): Flow<ListDay> =
        flow {
            emit(day)
            awaitCancellation()
        }
}
