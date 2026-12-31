package dev.tomasflopes.musicplayer.core.sync

data class LocalFile(
    val path: String,
    val size: Long,
)

data class SyncedFile(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
)

data class SyncConfig(
    val minKeptPercent: Int = 90,
    val confirmReplacesAbove: Int = 200,
    val spareBytes: Long = DEFAULT_SPARE_BYTES,
)

data class SyncInput(
    val manifest: Manifest,
    val local: List<LocalFile>,
    val synced: List<SyncedFile>,
    val kept: Set<String>,
    val allowShrink: Boolean = false,
)

data class MatchedFile(
    val file: ManifestFile,
    val localPath: String,
)

sealed interface SyncDecision {
    data class Refused(
        val reason: Reason,
        val published: Int,
        val lastSynced: Int,
    ) : SyncDecision {
        enum class Reason { EMPTY_MANIFEST, SHRUNK, PATHS_COLLIDE }
    }

    data class Plan(
        val downloads: List<ManifestFile>,
        val replaces: List<MatchedFile>,
        val phoneOnly: List<LocalFile>,
        val kept: List<LocalFile>,
        val unchanged: List<MatchedFile>,
        val forget: List<String>,
        val staleKept: List<String>,
        val bytesToFetch: Long,
        val needsConfirmation: Boolean,
    ) : SyncDecision
}

private const val DEFAULT_SPARE_BYTES = 256L * 1024 * 1024
