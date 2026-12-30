package dev.tomasflopes.musicplayer.core.sync

/**
 * What a question is about (ADR 0141): the manifest and the music folder it was asked in, so an answer given for one
 * folder counts for nothing in another. A key saved without a folder matches none.
 */
object ConfirmationKey {
    /** A `treeUri` is percent encoded, so it never holds a line break. */
    private const val SEPARATOR = "\n"

    /** [manifest] is the manifest's `etag`, or `generated:<generatedAt>` without one. */
    fun of(
        treeUri: String?,
        manifest: String,
    ): String = treeUri.orEmpty() + SEPARATOR + manifest

    fun isFor(
        key: String,
        treeUri: String?,
    ): Boolean = key.startsWith(treeUri.orEmpty() + SEPARATOR)
}

data class SyncRequest(
    /** The key the owner confirmed; it counts only for the same manifest in the same music folder. */
    val confirmedManifest: String? = null,
    /** The key the owner allowed to shrink the library, with the same limits. */
    val allowShrinkFor: String? = null,
)

enum class SyncPhase { RECOVERING, PLANNING, DOWNLOADING, PROFILES, SCANNING, IMPORTING }

data class SyncProgress(
    val phase: SyncPhase,
    val done: Int,
    val total: Int,
    val bytesDone: Long,
    val bytesTotal: Long,
    val currentPath: String?,
)

enum class ConfirmReason { FIRST_SYNC, MANY_REPLACES }

/** The dry-run text: "N already here, M to download, K to replace, D only on this phone". */
data class PlanSummary(
    val alreadyHere: Int,
    val toDownload: Int,
    val toReplace: Int,
    val phoneOnly: Int,
    val kept: Int,
    val bytesToFetch: Long,
)

sealed interface ProfilesResult {
    data object NotChanged : ProfilesResult

    data class Imported(
        val count: Int,
    ) : ProfilesResult

    data class Failed(
        val reason: String,
    ) : ProfilesResult

    /** The computer's profiles are of a profiler [version] this build can't read; the old ones stay (ADR 0149). */
    data class Unreadable(
        val version: Int,
    ) : ProfilesResult
}

data class RunTally(
    val downloaded: Int = 0,
    val replaced: Int = 0,
    val recovered: Int = 0,
    val changed: List<String> = emptyList(),
    val refused: Map<String, String> = emptyMap(),
    val failed: Map<String, SourceFailure> = emptyMap(),
    val profiles: ProfilesResult = ProfilesResult.NotChanged,
    val scanned: Boolean = false,
    val datesApplied: Int = 0,
)

sealed interface StopReason {
    data class NoWriteAccess(
        val access: WriteAccess,
    ) : StopReason

    data class ManifestFailed(
        val failure: SourceFailure,
    ) : StopReason

    data class Refused(
        val reason: SyncDecision.Refused.Reason,
        val published: Int,
        val lastSynced: Int,
        val manifestKey: String,
    ) : StopReason

    data class NotEnoughSpace(
        val needed: Long,
        val available: Long,
    ) : StopReason

    /** The server went away mid-run; the partial stays for the next run's recovery. */
    data class Lost(
        val failure: SourceFailure,
    ) : StopReason
}

sealed interface SyncOutcome {
    data class Completed(
        val summary: PlanSummary,
        val tally: RunTally,
    ) : SyncOutcome

    data class NeedsConfirmation(
        val summary: PlanSummary,
        val reasons: Set<ConfirmReason>,
        val manifestKey: String,
        /** This run had already been allowed to shrink, so the confirmation must carry that too (ADR 0134). */
        val shrinkAllowed: Boolean = false,
    ) : SyncOutcome

    data class Stopped(
        val reason: StopReason,
        val tally: RunTally,
    ) : SyncOutcome
}
