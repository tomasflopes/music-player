package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.analysis.PcmSource
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import java.io.PrintStream
import java.nio.file.Files

/**
 * `analyser analyse`: profiles every MP3 under the music folder, in parallel, into one JSON Lines file (ADR 0003,
 * 0065). Rerunning resumes: songs already in the file with the same size are skipped, so Ctrl-C costs nothing.
 */
class AnalyseCommand(
    source: PcmSource,
    private val profiler: SoundProfiler,
    private val out: PrintStream,
) {
    private val analyser = SongAnalyser(source, profiler, out)

    fun run(options: AnalyseOptions): Int {
        val files = Mp3Finder.find(options.root)
        if (files.isEmpty()) return fail("No .mp3 files under ${options.root}")
        val hint =
            options.root
                .toAbsolutePath()
                .normalize()
                .fileName
                ?.toString()
                .orEmpty()
        ProfileFile(options.out, profiler.version, hint).use { file ->
            val done = file.open()
            val todo = files.entries.sortedBy { it.key }.filter { done[it.key] != Files.size(it.value) }
            out.println("Found ${files.size} files, ${files.size - todo.size} already done, ${todo.size} to analyse")
            val outcome = analyser.analyse(todo.map { it.key to it.value }, file, options.threads)
            val failures = outcome.failures + outcome.changed.map { "$it: changed or vanished while being read" }
            report(todo.size, failures)
            return if (todo.isNotEmpty() && failures.size == todo.size) 1 else 0
        }
    }

    private fun report(
        total: Int,
        failures: List<String>,
    ) {
        out.println("Analysed ${total - failures.size} songs, ${failures.size} failed")
        failures.sorted().forEach { out.println("  failed: $it") }
    }

    private fun fail(message: String): Int {
        System.err.println(message)
        return 1
    }
}
