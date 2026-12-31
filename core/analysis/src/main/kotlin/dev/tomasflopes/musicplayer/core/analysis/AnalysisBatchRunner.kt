package dev.tomasflopes.musicplayer.core.analysis

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class AnalysisTarget(
    val songId: Long,
    val location: String,
    val fileSize: Long,
    val attempts: Int,
)

interface AnalysisQueue {
    suspend fun next(
        limit: Int,
        skip: Set<Long>,
    ): List<AnalysisTarget>
}

interface AnalysisStore {
    suspend fun saveProfile(
        target: AnalysisTarget,
        profile: SoundProfile,
    )

    suspend fun recordFailure(
        target: AnalysisTarget,
        message: String,
    )
}

fun interface AnalysisClock {
    fun nowMs(): Long
}

data class BatchResult(
    val analysed: Int,
    val failed: Int,
    val finished: Boolean,
)

class AnalysisBatchRunner(
    private val source: PcmSource,
    private val profiler: SoundProfiler,
    private val queue: AnalysisQueue,
    private val store: AnalysisStore,
    private val clock: AnalysisClock,
    private val batchSize: Int = BATCH_SIZE,
) {
    suspend fun run(deadlineMs: Long): BatchResult {
        val tally = Tally()
        val finished = drain(deadlineMs, tally)
        return BatchResult(tally.analysed, tally.failed, finished)
    }

    private class Tally {
        val seen = mutableSetOf<Long>()
        var analysed = 0
        var failed = 0
    }

    private suspend fun drain(
        deadlineMs: Long,
        tally: Tally,
    ): Boolean {
        var dry = false
        while (!dry && clock.nowMs() < deadlineMs) {
            val batch = queue.next(batchSize, tally.seen)
            dry = batch.isEmpty()
            if (!batch.all { step(it, deadlineMs, tally) }) return false
        }
        return dry
    }

    private suspend fun step(
        target: AnalysisTarget,
        deadlineMs: Long,
        tally: Tally,
    ): Boolean {
        tally.seen += target.songId
        val givenUp = target.attempts >= MAX_ATTEMPTS
        val late = !givenUp && clock.nowMs() >= deadlineMs
        if (!givenUp && !late) {
            currentCoroutineContext().ensureActive()
            val profile = analyse(target)
            if (profile != null) store.saveProfile(target, profile)
            if (profile != null) tally.analysed++ else tally.failed++
        }
        return !late
    }

    private suspend fun analyse(target: AnalysisTarget): SoundProfile? {
        val failure =
            try {
                return profiler.analyseStream(source, target.location)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception, // any decoder failure is recorded
            ) {
                e
            }
        store.recordFailure(target, failure.message ?: failure::class.java.simpleName)
        return null
    }

    companion object {
        const val MAX_ATTEMPTS = 3
        const val BATCH_SIZE = 20
    }
}
