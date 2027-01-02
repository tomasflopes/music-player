package dev.tomasflopes.musicplayer.core.sync

object ConfirmationKey {
    private const val SEPARATOR = "\n"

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
    val confirmedManifest: String? = null,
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

// Stored by name in the saved sync report: never rename.
enum class ConfirmReason { FIRST_SYNC, MANY_REPLACES }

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
    val stylesFailed: Boolean = false,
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
        val shrinkAllowed: Boolean = false,
    ) : SyncOutcome

    data class Stopped(
        val reason: StopReason,
        val tally: RunTally,
    ) : SyncOutcome
}
