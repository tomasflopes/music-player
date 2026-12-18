package dev.tomasflopes.musicplayer.core.sync

/** An MP3 on the phone: [path] is relative to the music root, spelled as on disk. */
data class LocalFile(
    val path: String,
    val size: Long,
)

/** What the last sync recorded for a song, with the manifest's values. */
data class SyncedFile(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
)

data class SyncConfig(
    val minKeptPercent: Int = 90,
    val confirmReplacesAbove: Int = 200,
    /** Free space kept back beyond the bytes a sync fetches. */
    val spareBytes: Long = DEFAULT_SPARE_BYTES,
)

/** [kept] holds the phone paths the owner chose to keep. */
data class SyncInput(
    val manifest: Manifest,
    val local: List<LocalFile>,
    val synced: List<SyncedFile>,
    val kept: Set<String>,
    val allowShrink: Boolean = false,
)

/** A published song and the file that holds it on the phone. */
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

    /** There is deliberately no delete action: sync never removes a song from the phone. Lists are sorted by path. */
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
