package dev.tomasflopes.musicplayer.data.albumcover

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.sync.ScanRequest
import dev.tomasflopes.musicplayer.core.sync.ScanRequestRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

fun interface AlbumTrackRequest {
    suspend fun request()
}

class WorkManagerAlbumCoverScheduler(
    private val workManager: WorkManager,
    private val modes: Flow<OnlineMode>,
) : AlbumCoverScheduler {
    override val running: Flow<Boolean> =
        combine(isRunning(AlbumCoverWorker.UNIQUE_NAME), isRunning(AlbumTrackWorker.UNIQUE_NAME), Boolean::or)

    val tracks = AlbumTrackRequest { request(AlbumTrackWorker.UNIQUE_NAME, AlbumTrackWorker::class.java) }

    override suspend fun request() = request(AlbumCoverWorker.UNIQUE_NAME, AlbumCoverWorker::class.java)

    override suspend fun settingChanged() {
        val mode = modes.first()
        workManager.cancelUniqueWork(AlbumTrackWorker.UNIQUE_NAME)
        if (mode == OnlineMode.OFF) {
            workManager.cancelUniqueWork(AlbumCoverWorker.UNIQUE_NAME)
        } else {
            enqueue(mode, AlbumCoverWorker.UNIQUE_NAME, AlbumCoverWorker::class.java, ExistingWorkPolicy.REPLACE)
        }
    }

    private fun isRunning(name: String): Flow<Boolean> =
        workManager
            .getWorkInfosForUniqueWorkFlow(name)
            .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING } }

    private suspend fun request(
        name: String,
        worker: Class<out ListenableWorker>,
    ) {
        val mode = modes.first()
        if (mode == OnlineMode.OFF) return
        val states = workManager.getWorkInfosForUniqueWorkFlow(name).first().map { it.state }
        val running = WorkInfo.State.RUNNING in states
        val waiting = states.any { it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.BLOCKED }
        when (ScanRequestRule.decide(running, waiting)) {
            ScanRequest.NOTHING -> Unit
            ScanRequest.START -> enqueue(mode, name, worker, ExistingWorkPolicy.KEEP)
            ScanRequest.QUEUE_ONE_MORE -> enqueue(mode, name, worker, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
    }

    private fun enqueue(
        mode: OnlineMode,
        name: String,
        worker: Class<out ListenableWorker>,
        policy: ExistingWorkPolicy,
    ) {
        val network = if (mode == OnlineMode.WIFI_ONLY) NetworkType.UNMETERED else NetworkType.CONNECTED
        val work =
            OneTimeWorkRequest
                .Builder(worker)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .build()
        workManager.enqueueUniqueWork(name, policy, work)
    }
}
