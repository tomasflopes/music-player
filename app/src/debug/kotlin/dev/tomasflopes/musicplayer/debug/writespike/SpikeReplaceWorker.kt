package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** The background test: the replaces of one candidate, as the real sync would do them after the app is closed. */
@HiltWorker
class SpikeReplaceWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val candidates: Set<@JvmSuppressWildcards WriteCandidate>,
        private val runners: SpikeRunnerFactory,
        private val reports: ReportStore,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val candidate = candidates.first { it.id == inputData.getString(CANDIDATE) }
            reports.append(runners.create().background(candidate))
            return Result.success()
        }

        companion object {
            const val CANDIDATE = "candidate"
            const val UNIQUE_NAME = "write-spike-background"
        }
    }
