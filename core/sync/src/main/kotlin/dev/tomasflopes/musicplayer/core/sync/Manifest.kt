package dev.tomasflopes.musicplayer.core.sync

/** One published song. [path] is NFC-normalised, relative to the music root, with `/` (ADR 0057). Times are epoch ms. */
data class ManifestFile(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
    val firstSeenMs: Long,
)

/** The published list of songs. `file_count` and `total_bytes` are derived from [files], never stored here. */
data class Manifest(
    val generatedAt: Long,
    val profilerVersion: Int,
    val musicRoot: String,
    val files: List<ManifestFile>,
)

/** The manifest cannot be trusted: the reader says why. The phone writes files at these paths, so it must not guess. */
class ManifestFormatException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
