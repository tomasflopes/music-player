package dev.tomasflopes.musicplayer.tools.analyser

/** The `--name value` parsing that `analyse` and `publish` share. */
internal object OptionPairs {
    fun parse(
        args: List<String>,
        known: Set<String>,
        usage: String,
    ): Map<String, String> {
        val pairs = args.chunked(2)
        if (pairs.any { it.size != 2 || !it[0].startsWith("--") }) fail("Options come as '--name value' pairs", usage)
        val values = pairs.associate { (name, value) -> name.removePrefix("--") to value }
        val unknown = values.keys - known
        if (unknown.isNotEmpty()) fail("Unknown option --${unknown.first()}", usage)
        return values
    }

    fun threads(
        values: Map<String, String>,
        usage: String,
    ): Int =
        values["threads"]?.let {
            it.toIntOrNull()?.takeIf { n -> n > 0 } ?: fail("--threads must be a positive number", usage)
        } ?: Runtime.getRuntime().availableProcessors()

    fun fail(
        problem: String,
        usage: String,
    ): Nothing = throw UsageException("$problem\n$usage")
}
