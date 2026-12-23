package dev.tomasflopes.musicplayer.data.sync

import androidx.work.WorkInfo
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StoppedReportTest {
    private val at = SyncProgress(SyncPhase.DOWNLOADING, 5, 9, 0, 0, null)

    @Test
    fun `only the app's own cancel is a cancelled run`() {
        assertEquals(
            SyncReport(ReportKind.CANCELLED, done = 5, total = 9),
            stoppedReport(WorkInfo.STOP_REASON_CANCELLED_BY_APP, at),
        )
        val others =
            listOf(
                WorkInfo.STOP_REASON_NOT_STOPPED,
                WorkInfo.STOP_REASON_TIMEOUT,
                WorkInfo.STOP_REASON_USER,
                WorkInfo.STOP_REASON_FOREGROUND_SERVICE_TIMEOUT,
            )
        others.forEach { assertEquals(ReportKind.LOST, stoppedReport(it, at).kind) }
    }
}
