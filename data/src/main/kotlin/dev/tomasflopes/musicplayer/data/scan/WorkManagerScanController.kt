package dev.tomasflopes.musicplayer.data.scan

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.core.sync.ScanRequest
import dev.tomasflopes.musicplayer.core.sync.ScanRequestRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class WorkManagerScanController(
    private val workManager: WorkManager,
    private val bus: ScanProgressBus,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : LibraryScanController {
    private val requests = Mutex()

    override val progress: StateFlow<ScanProgress> = bus.progress

    override fun requestScan() {
        scope.launch { requests.withLock { enqueue() } }
    }

    suspend fun requestAndAwait(timeoutMs: Long = SCAN_WAIT_MS) {
        requests.withLock { enqueue() }
        withTimeoutOrNull(timeoutMs) {
            workManager
                .getWorkInfosForUniqueWorkFlow(LibraryScanWorker.UNIQUE_NAME)
                .first { infos -> isScanSettled(infos.map { it.state }) }
        }
    }

    private fun enqueue() {
        val states = workManager.getWorkInfosForUniqueWork(LibraryScanWorker.UNIQUE_NAME).get().map { it.state }
        val running = WorkInfo.State.RUNNING in states
        val waiting = states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
        val policy =
            when (ScanRequestRule.decide(running, waiting)) {
                ScanRequest.NOTHING -> return
                ScanRequest.START -> ExistingWorkPolicy.KEEP
                ScanRequest.QUEUE_ONE_MORE -> ExistingWorkPolicy.APPEND_OR_REPLACE
            }
        workManager.enqueueUniqueWork(
            LibraryScanWorker.UNIQUE_NAME,
            policy,
            OneTimeWorkRequestBuilder<LibraryScanWorker>().build(),
        )
    }
}

private const val SCAN_WAIT_MS = 10 * 60 * 1000L

fun isScanSettled(states: List<WorkInfo.State>): Boolean =
    states.none { it == WorkInfo.State.RUNNING || it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
