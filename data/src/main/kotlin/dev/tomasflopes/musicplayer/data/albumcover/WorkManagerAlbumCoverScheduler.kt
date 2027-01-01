package dev.tomasflopes.musicplayer.data.albumcover

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.sync.ScanRequest
import dev.tomasflopes.musicplayer.core.sync.ScanRequestRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class WorkManagerAlbumCoverScheduler(
    private val workManager: WorkManager,
    private val modes: Flow<OnlineMode>,
) : AlbumCoverScheduler {
    override val running: Flow<Boolean> =
        workManager
            .getWorkInfosForUniqueWorkFlow(AlbumCoverWorker.UNIQUE_NAME)
            .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING } }

    override suspend fun request() {
        val mode = modes.first()
        if (mode == OnlineMode.OFF) return
        val states =
            workManager.getWorkInfosForUniqueWorkFlow(AlbumCoverWorker.UNIQUE_NAME).first().map { it.state }
        val running = WorkInfo.State.RUNNING in states
        val waiting = states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
        when (ScanRequestRule.decide(running, waiting)) {
            ScanRequest.NOTHING -> Unit
            ScanRequest.START -> enqueue(mode, ExistingWorkPolicy.KEEP)
            ScanRequest.QUEUE_ONE_MORE -> enqueue(mode, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
    }

    override suspend fun settingChanged() {
        val mode = modes.first()
        if (mode == OnlineMode.OFF) {
            workManager.cancelUniqueWork(AlbumCoverWorker.UNIQUE_NAME)
        } else {
            enqueue(mode, ExistingWorkPolicy.REPLACE)
        }
    }

    private fun enqueue(
        mode: OnlineMode,
        policy: ExistingWorkPolicy,
    ) {
        val network = if (mode == OnlineMode.WIFI_ONLY) NetworkType.UNMETERED else NetworkType.CONNECTED
        val work =
            OneTimeWorkRequestBuilder<AlbumCoverWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build()
        workManager.enqueueUniqueWork(AlbumCoverWorker.UNIQUE_NAME, policy, work)
    }
}
