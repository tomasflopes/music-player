package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.Flow

/** What the Library sync screen (slice 4c) shows. */
data class SyncStatus(
    val running: Boolean = false,
    val progress: SyncProgress? = null,
    val last: LastRun? = null,
    val pending: PendingDecision? = null,
)

data class LastRun(
    val atMs: Long,
    val outcome: SyncReport,
)

/** A run that stopped and waits for the owner. The key ties the answer to the manifest it was asked about. */
sealed interface PendingDecision {
    val manifestKey: String

    data class Confirm(
        val summary: PlanSummary,
        val reasons: Set<ConfirmReason>,
        override val manifestKey: String,
        val shrinkAllowed: Boolean = false,
    ) : PendingDecision

    data class AllowShrink(
        val published: Int,
        val lastSynced: Int,
        override val manifestKey: String,
    ) : PendingDecision
}

enum class ReportKind {
    COMPLETED,
    NEEDS_CONFIRMATION,
    DISABLED,
    NOT_CONFIGURED,
    NO_NETWORK,
    NEEDS_WIFI,
    STORAGE_LOW,
    NO_WRITE_GRANT,
    NO_MUSIC_ROOT,
    MANIFEST_UNREACHABLE,
    MANIFEST_UNAUTHORIZED,
    MANIFEST_ERROR,
    NOT_ENOUGH_SPACE,
    REFUSED_EMPTY,
    REFUSED_SHRUNK,
    REFUSED_COLLIDE,
    LOST,
    CANCELLED,
    CRASHED,
}

/**
 * A small, serializable summary of one run. Which fields count depends on [kind]; the rest stay 0.
 * It never holds the token.
 */
data class SyncReport(
    val kind: ReportKind,
    val new: Int = 0,
    val updated: Int = 0,
    val recovered: Int = 0,
    val phoneOnly: Int = 0,
    val changed: Int = 0,
    val refused: Int = 0,
    val failed: Int = 0,
    val alreadyHere: Int = 0,
    val toDownload: Int = 0,
    val toReplace: Int = 0,
    val published: Int = 0,
    val lastSynced: Int = 0,
    val done: Int = 0,
    val total: Int = 0,
    /** Bytes: needed and available for [ReportKind.NOT_ENOUGH_SPACE]; available for [ReportKind.STORAGE_LOW]. */
    val needed: Long = 0,
    val available: Long = 0,
    /** A short reason for [ReportKind.MANIFEST_ERROR], or the exception class for [ReportKind.CRASHED]. */
    val detail: String? = null,
    val message: String? = null,
    val profilesFailed: Boolean = false,
    /** The version of profiles this build can't read, or 0. */
    val unreadableProfiles: Int = 0,
) {
    companion object {
        fun crashed(e: Throwable) =
            SyncReport(ReportKind.CRASHED, detail = e.javaClass.simpleName, message = e.message.orEmpty())

        /** [last] is the last progress the run reported; it gives a lost run its "N of M". */
        fun of(
            outcome: SyncOutcome,
            last: SyncProgress? = null,
        ): SyncReport =
            when (outcome) {
                is SyncOutcome.Completed -> completed(outcome)
                is SyncOutcome.NeedsConfirmation ->
                    SyncReport(
                        ReportKind.NEEDS_CONFIRMATION,
                        alreadyHere = outcome.summary.alreadyHere,
                        toDownload = outcome.summary.toDownload,
                        toReplace = outcome.summary.toReplace,
                        phoneOnly = outcome.summary.phoneOnly,
                    )
                is SyncOutcome.Stopped -> stopped(outcome.reason, last)
            }

        private fun completed(o: SyncOutcome.Completed) =
            SyncReport(
                ReportKind.COMPLETED,
                new = o.tally.downloaded,
                updated = o.tally.replaced,
                recovered = o.tally.recovered,
                phoneOnly = o.summary.phoneOnly,
                changed = o.tally.changed.size,
                refused = o.tally.refused.size,
                failed = o.tally.failed.size,
                profilesFailed = o.tally.profiles is ProfilesResult.Failed,
                unreadableProfiles = (o.tally.profiles as? ProfilesResult.Unreadable)?.version ?: 0,
            )

        private fun stopped(
            reason: StopReason,
            last: SyncProgress?,
        ): SyncReport =
            when (reason) {
                is StopReason.NoWriteAccess ->
                    SyncReport(
                        if (reason.access is WriteAccess.NoMusicRoot) {
                            ReportKind.NO_MUSIC_ROOT
                        } else {
                            ReportKind.NO_WRITE_GRANT
                        },
                    )
                is StopReason.ManifestFailed -> manifestFailed(reason.failure)
                is StopReason.Refused ->
                    SyncReport(
                        when (reason.reason) {
                            SyncDecision.Refused.Reason.EMPTY_MANIFEST -> ReportKind.REFUSED_EMPTY
                            SyncDecision.Refused.Reason.SHRUNK -> ReportKind.REFUSED_SHRUNK
                            SyncDecision.Refused.Reason.PATHS_COLLIDE -> ReportKind.REFUSED_COLLIDE
                        },
                        published = reason.published,
                        lastSynced = reason.lastSynced,
                    )
                is StopReason.NotEnoughSpace ->
                    SyncReport(ReportKind.NOT_ENOUGH_SPACE, needed = reason.needed, available = reason.available)
                is StopReason.Lost -> lost(last)
            }

        fun lost(last: SyncProgress?) = SyncReport(ReportKind.LOST, done = last?.done ?: 0, total = last?.total ?: 0)

        fun cancelled(last: SyncProgress?) = lost(last).copy(kind = ReportKind.CANCELLED)

        private fun manifestFailed(f: SourceFailure): SyncReport =
            when (f) {
                is SourceFailure.Unreachable -> SyncReport(ReportKind.MANIFEST_UNREACHABLE)
                SourceFailure.Unauthorized -> SyncReport(ReportKind.MANIFEST_UNAUTHORIZED)
                else -> SyncReport(ReportKind.MANIFEST_ERROR, detail = shortReason(f))
            }

        private fun shortReason(f: SourceFailure): String =
            when (f) {
                is SourceFailure.HttpStatus -> "HTTP ${f.code}"
                SourceFailure.NotFound -> "not found"
                is SourceFailure.BadManifest -> "bad manifest"
                is SourceFailure.Interrupted -> "interrupted"
                is SourceFailure.RangeNotSatisfiable -> "range"
                is SourceFailure.Unreachable -> "unreachable"
                SourceFailure.Unauthorized -> "unauthorized"
            }
    }
}

sealed interface StartResult {
    data object Started : StartResult

    data object AlreadyRunning : StartResult

    data class Blocked(
        val report: SyncReport,
    ) : StartResult
}

/** The checks that need no network call. The worker adds the storage check. */
object SyncPreflight {
    fun blocked(
        settings: SyncSettings,
        hasToken: Boolean,
        network: NetworkState,
    ): SyncReport? =
        when {
            !settings.enabled -> SyncReport(ReportKind.DISABLED)
            settings.baseUrl.isNullOrBlank() || !hasToken -> SyncReport(ReportKind.NOT_CONFIGURED)
            network == NetworkState.NONE -> SyncReport(ReportKind.NO_NETWORK)
            network == NetworkState.METERED && settings.wifiOnly -> SyncReport(ReportKind.NEEDS_WIFI)
            else -> null
        }
}

/** Lets a progress update through at most every [intervalMs], and always the last file. */
class ProgressThrottle(
    private val intervalMs: Long = 500,
) {
    private var lastMs: Long? = null

    fun shouldEmit(
        nowMs: Long,
        progress: SyncProgress,
    ): Boolean {
        val last = lastMs
        val emit = last == null || nowMs - last >= intervalMs || (progress.total > 0 && progress.done >= progress.total)
        if (emit) lastMs = nowMs
        return emit
    }
}

interface SyncStatusStore {
    val last: Flow<LastRun?>
    val pending: Flow<PendingDecision?>

    /** Saves both in one write; a null [pending] clears it. */
    suspend fun save(
        last: LastRun,
        pending: PendingDecision?,
    )
}

interface SyncController {
    val status: Flow<SyncStatus>

    suspend fun syncNow(): StartResult

    suspend fun confirm(manifestKey: String)

    suspend fun allowShrink(manifestKey: String)

    fun cancel()
}
