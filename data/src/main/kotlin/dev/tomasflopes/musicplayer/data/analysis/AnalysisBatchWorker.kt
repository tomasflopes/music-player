package dev.tomasflopes.musicplayer.data.analysis

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.tomasflopes.musicplayer.core.analysis.AnalysisBatchRunner
import dev.tomasflopes.musicplayer.core.analysis.AnalysisClock
import dev.tomasflopes.musicplayer.core.analysis.AnalysisConstraintRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

@HiltWorker
class AnalysisBatchWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val runner: AnalysisBatchRunner,
        private val clock: AnalysisClock,
        private val scheduler: WorkManagerAnalysisScheduler,
        private val rollout: RoomProfileRollout,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val deadline = clock.nowMs() + TimeUnit.MINUTES.toMillis(AnalysisConstraintRule.BATCH_MINUTES)
            return try {
                val result = withContext(Dispatchers.Default) { runner.run(deadline) }
                rollout.removeSuperseded()
                if (result.analysed + result.failed > 0) scheduler.requestAfterBatch()
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception, // any crash is logged and fails the work
            ) {
                Log.e(TAG, "analysis batch failed", e)
                Result.failure()
            }
        }

        companion object {
            private const val TAG = "AnalysisBatch"
        }
    }
