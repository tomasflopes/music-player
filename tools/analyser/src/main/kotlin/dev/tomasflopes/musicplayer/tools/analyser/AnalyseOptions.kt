package dev.tomasflopes.musicplayer.tools.analyser

import java.nio.file.Path
import java.nio.file.Paths

/** `analyser analyse --root <music folder> --out <profiles.jsonl> [--threads N]` (ADR 0065). */
data class AnalyseOptions(
    val root: Path,
    val out: Path,
    val threads: Int = Runtime.getRuntime().availableProcessors(),
) {
    companion object {
        const val USAGE = "usage: analyser analyse --root <folder> --out <profiles.jsonl> [--threads N]"

        private val known = setOf("root", "out", "threads")

        fun parse(args: List<String>): AnalyseOptions {
            val values = OptionPairs.parse(args, known, USAGE)
            return AnalyseOptions(
                root = Paths.get(values["root"] ?: OptionPairs.fail("--root is required", USAGE)),
                out = Paths.get(values["out"] ?: OptionPairs.fail("--out is required", USAGE)),
                threads = OptionPairs.threads(values, USAGE),
            )
        }
    }
}
