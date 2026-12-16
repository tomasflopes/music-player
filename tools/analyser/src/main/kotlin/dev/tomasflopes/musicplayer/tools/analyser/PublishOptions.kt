package dev.tomasflopes.musicplayer.tools.analyser

import java.nio.file.Path
import java.nio.file.Paths

/** `analyser publish --root <music folder> --out <publish folder> [--threads N] [--allow-shrink]` (ADR 0119). */
data class PublishOptions(
    val root: Path,
    val out: Path,
    val threads: Int = Runtime.getRuntime().availableProcessors(),
    val allowShrink: Boolean = false,
) {
    companion object {
        const val USAGE =
            "usage: analyser publish --root <folder> --out <publish folder> [--threads N] [--allow-shrink]"

        private const val FLAG = "--allow-shrink"
        private val known = setOf("root", "out", "threads")

        fun parse(args: List<String>): PublishOptions {
            val values = OptionPairs.parse(args.filter { it != FLAG }, known, USAGE)
            return PublishOptions(
                root = Paths.get(values["root"] ?: OptionPairs.fail("--root is required", USAGE)),
                out = Paths.get(values["out"] ?: OptionPairs.fail("--out is required", USAGE)),
                threads = OptionPairs.threads(values, USAGE),
                allowShrink = FLAG in args,
            )
        }
    }
}
