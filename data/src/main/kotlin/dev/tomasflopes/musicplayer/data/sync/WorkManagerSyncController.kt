package dev.tomasflopes.musicplayer.data.sync

import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.tomasflopes.musicplayer.core.sync.ConfirmationKey
import dev.tomasflopes.musicplayer.core.sync.NetworkCheck
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncPreflight
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.SyncStatusStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs [SyncWorker] as the unique work `library-sync`; a second request while one runs does nothing (KEEP). */
class WorkManagerSyncController(
    private val workManager: WorkManager,
    private val settings: SyncSettingsStore,
    private val tokens: SyncTokenStore,
    private val network: NetworkCheck,
    private val statusStore: SyncStatusStore,
    /** The `treeUri` of the picked music folder: a question shows only in the folder it was asked in (ADR 0141). */
    private val musicRoot: Flow<String?>,
) : SyncController {
    private val requests = Mutex()

    override val status: Flow<SyncStatus> =
        combine(
            statusStore.last,
            statusStore.pending,
            workManager.getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_NAME),
            musicRoot,
        ) { last, pending, infos, root ->
            val live = infos.filter { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
            SyncStatus(
                running = live.isNotEmpty(),
                progress = live.firstOrNull { it.state == WorkInfo.State.RUNNING }?.progress?.toSyncProgress(),
                last = last,
                // Only hidden, not cleared: going back to that folder shows it again.
                pending = pending?.takeIf { ConfirmationKey.isFor(it.manifestKey, root) },
            )
        }

    override suspend fun syncNow(): StartResult {
        SyncPreflight.blocked(settings.settings.first(), tokens.read() != null, network.current())?.let {
            return StartResult.Blocked(it)
        }
        return enqueue(Data.EMPTY)
    }

    override suspend fun confirm(manifestKey: String) {
        val input = Data.Builder().putString(SyncWorker.CONFIRMED_MANIFEST, manifestKey)
        val asked = statusStore.pending.first() as? PendingDecision.Confirm
        if (asked?.manifestKey == manifestKey && asked.shrinkAllowed) {
            input.putString(SyncWorker.ALLOW_SHRINK_FOR, manifestKey)
        }
        enqueue(input.build())
    }

    override suspend fun allowShrink(manifestKey: String) {
        enqueue(Data.Builder().putString(SyncWorker.ALLOW_SHRINK_FOR, manifestKey).build())
    }

    override fun cancel() {
        workManager.cancelUniqueWork(SyncWorker.UNIQUE_NAME)
    }

    private suspend fun enqueue(input: Data): StartResult =
        requests.withLock {
            val infos = workManager.getWorkInfosForUniqueWorkFlow(SyncWorker.UNIQUE_NAME).first()
            if (infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }) {
                return StartResult.AlreadyRunning
            }
            workManager.enqueueUniqueWork(
                SyncWorker.UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<SyncWorker>().setInputData(input).build(),
            )
            StartResult.Started
        }
}
