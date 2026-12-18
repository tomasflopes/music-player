package dev.tomasflopes.musicplayer.data.scan

import androidx.work.WorkInfo.State
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScanSettledTest {
    @Test
    fun `no work is settled`() = assertTrue(isScanSettled(emptyList()))

    @Test
    fun `finished work is settled`() = assertTrue(isScanSettled(listOf(State.SUCCEEDED, State.FAILED, State.CANCELLED)))

    @Test
    fun `running, enqueued or blocked work is not`() {
        for (s in listOf(State.RUNNING, State.ENQUEUED, State.BLOCKED)) {
            assertFalse(isScanSettled(listOf(State.SUCCEEDED, s)))
        }
    }
}
