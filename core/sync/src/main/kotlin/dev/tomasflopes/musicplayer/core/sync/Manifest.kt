package dev.tomasflopes.musicplayer.core.sync

data class ManifestFile(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
    val firstSeenMs: Long,
)

data class Manifest(
    val generatedAt: Long,
    val profilerVersion: Int,
    val musicRoot: String,
    val files: List<ManifestFile>,
)

class ManifestFormatException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
