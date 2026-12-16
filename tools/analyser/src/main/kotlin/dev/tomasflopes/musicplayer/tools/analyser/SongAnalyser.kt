package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.analysis.ExportRecord
import dev.tomasflopes.musicplayer.core.analysis.PcmDecodeException
import dev.tomasflopes.musicplayer.core.analysis.PcmSource
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.core.analysis.analyse
import java.io.IOException
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

private const val PROGRESS_EVERY = 100
private const val SECONDS_PER_MINUTE = 60L
private const val NANOS_PER_SECOND = 1_000_000_000L

/** One song as found on disk. Equal snapshots mean the file did not change in between. */
data class Snapshot(
    val key: String,
    val file: Path,
    val size: Long,
    val modifiedMs: Long,
) {
    companion object {
        /** Null when the file vanished or cannot be read, which leaves it for the next run. */
        fun of(
            key: String,
            file: Path,
        ): Snapshot? =
            try {
                Snapshot(key, file, Files.size(file), Files.getLastModifiedTime(file).toMillis())
            } catch (ignored: IOException) {
                null
            }
    }
}

/** Songs with no profile: [failures] as lines, [changed] as paths that changed or vanished while being read. */
data class AnalysisOutcome(
    val failures: List<String>,
    val changed: Set<String>,
)

/** The decode, profile and append loop `analyse` and `publish` share (ADR 0065). A decode failure is a line. */
class SongAnalyser(
    private val source: PcmSource,
    private val profiler: SoundProfiler,
    private val out: PrintStream,
) {
    /** Analyses [todo] (relative path to file) on [threads] threads into [file]. */
    fun analyse(
        todo: List<Pair<String, Path>>,
        file: ProfileFile,
        threads: Int,
    ): AnalysisOutcome {
        val failures = ConcurrentLinkedQueue<String>()
        val changed = ConcurrentLinkedQueue<String>()
        val finished = AtomicInteger()
        val started = System.nanoTime()
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val tasks =
                todo.map { (key, path) ->
                    Callable {
                        analyseOne(key, path, file, changed)?.let { failures += it }
                        val count = finished.incrementAndGet()
                        if (count % PROGRESS_EVERY == 0) progress(count, todo.size, failures.size, started)
                    }
                }
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdown()
        }
        return AnalysisOutcome(failures.toList(), changed.toSet())
    }

    /**
     * Returns the failure line, or null. A file that is not the same before and after decoding (still being copied,
     * or gone) goes to [changed] with no profile, so a later run takes it.
     */
    private fun analyseOne(
        key: String,
        path: Path,
        file: ProfileFile,
        changed: MutableCollection<String>,
    ): String? {
        val before = Snapshot.of(key, path)
        var failure: String? = null
        val record =
            try {
                before?.let {
                    val pcm = source.decodeAll(path.toString())
                    ExportRecord(key, it.size, pcm.durationMs, profiler.analyse(pcm))
                }
            } catch (e: PcmDecodeException) {
                failure = "$key: ${e.message}"
                null
            } catch (e: IOException) {
                failure = "$key: ${e.message}"
                null
            }
        if (before == null || Snapshot.of(key, path) != before) {
            changed += key
            return null
        }
        record?.let { file.append(it) }
        return failure
    }

    private fun progress(
        count: Int,
        total: Int,
        failed: Int,
        started: Long,
    ) {
        val seconds = (System.nanoTime() - started) / NANOS_PER_SECOND
        val elapsed = "${seconds / SECONDS_PER_MINUTE} min ${seconds % SECONDS_PER_MINUTE} s"
        out.println("Analysed $count/$total ($failed failed), $elapsed")
    }
}
