package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.analysis.ExportRecord
import dev.tomasflopes.musicplayer.core.analysis.PcmDecodeException
import dev.tomasflopes.musicplayer.core.analysis.PcmSource
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.core.analysis.analyse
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

/** The decode, profile and append loop that `analyse` and `publish` share (ADR 0065). A decode failure is a line, not a stop. */
class SongAnalyser(
    private val source: PcmSource,
    private val profiler: SoundProfiler,
    private val out: PrintStream,
) {
    /** Analyses [todo] (relative path to file) on [threads] threads into [file]; returns one line per failed song. */
    fun analyse(
        todo: List<Pair<String, Path>>,
        file: ProfileFile,
        threads: Int,
    ): List<String> {
        val failures = ConcurrentLinkedQueue<String>()
        val finished = AtomicInteger()
        val started = System.nanoTime()
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val tasks =
                todo.map { (key, path) ->
                    Callable {
                        analyseOne(key, path, file)?.let { failures += it }
                        val count = finished.incrementAndGet()
                        if (count % PROGRESS_EVERY == 0) progress(count, todo.size, failures.size, started)
                    }
                }
            pool.invokeAll(tasks).forEach { it.get() }
        } finally {
            pool.shutdown()
        }
        return failures.toList()
    }

    /** Null when the song is in the file, otherwise the line for the failure list. */
    private fun analyseOne(
        key: String,
        path: Path,
        file: ProfileFile,
    ): String? =
        try {
            val pcm = source.decodeAll(path.toString())
            file.append(ExportRecord(key, Files.size(path), pcm.durationMs, profiler.analyse(pcm)))
            null
        } catch (e: PcmDecodeException) {
            "$key: ${e.message}"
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
