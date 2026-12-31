package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.sync.ConfirmReason
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SyncAction
import dev.tomasflopes.musicplayer.core.sync.SyncMessages
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.core.sync.formatBytes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** [fraction] is null while there is nothing to measure: the bar is indeterminate. */
data class ProgressUi(
    val text: String,
    val fraction: Float?,
)

/** A run that waits for the owner. [key] is the manifest the question is about. */
data class QuestionUi(
    val title: String,
    val text: String,
    val button: String,
    val key: String,
    val allowsShrink: Boolean,
)

/** The button under a message; the other actions have their own place on the screen. */
enum class MessageAction { OPEN_TAILSCALE, REPLACE_TOKEN }

/** What the screen itself knows, beside the saved state and the runs. */
data class ScreenNotes(
    val blocked: SyncReport? = null,
    val notice: String? = null,
    val access: WriteAccess? = null,
)

/** Everything the Library sync screen and its Settings row draw. It never holds the token (ADR 0135). */
data class LibrarySyncUiState(
    val enabled: Boolean,
    val address: String?,
    val hasToken: Boolean,
    val wifiOnly: Boolean,
    val running: Boolean,
    val progress: ProgressUi?,
    val lastRun: String?,
    val blocked: String?,
    val rowValue: String,
    val question: QuestionUi?,
    val action: MessageAction?,
    val needsWriteGrant: Boolean,
    val notice: String?,
) {
    val canSync get() = !running && address != null && hasToken
}

fun librarySyncUi(
    settings: SyncSettings,
    hasToken: Boolean,
    status: SyncStatus,
    notes: ScreenNotes,
    now: Instant,
    zone: ZoneId,
): LibrarySyncUiState {
    val address = settings.baseUrl?.takeIf { it.isNotBlank() }
    val lastRun =
        status.last
            ?.takeUnless { askedInAnotherFolder(status) }
            ?.let { withTime(SyncMessages.of(it.outcome).text, formatRunTime(it.atMs, now, zone)) }
    val progress = status.progress
    val question = status.pending?.takeUnless { status.running }?.let(::questionUi)
    val shown = notes.blocked ?: status.last?.outcome
    return LibrarySyncUiState(
        enabled = settings.enabled,
        address = address,
        hasToken = hasToken,
        wifiOnly = settings.wifiOnly,
        running = status.running,
        progress = if (status.running) progressUi(progress) else null,
        lastRun = lastRun.takeUnless { alreadySaid(status, question, notes.access) },
        blocked = notes.blocked?.let { SyncMessages.of(it).text },
        rowValue = rowValue(settings.enabled, address != null && hasToken, status, lastRun),
        question = question,
        action = shown?.takeUnless { status.running }?.let(::actionFor),
        needsWriteGrant = !status.running && notes.access is WriteAccess.NeedsWriteGrant,
        notice = notes.notice,
    )
}

private fun rowValue(
    enabled: Boolean,
    setUp: Boolean,
    status: SyncStatus,
    lastRun: String?,
): String {
    val progress = status.progress
    return when {
        !enabled -> "Off"
        status.running && progress != null && progress.total > 0 -> "Syncing, ${progress.done} of ${progress.total}"
        status.running -> "Syncing"
        status.pending != null -> "Waiting for your answer"
        !setUp -> "Not set up"
        else -> lastRun ?: "On, not synced yet"
    }
}

/**
 * A run that asked is saved together with its question, so a missing question means it was asked in another music
 * folder and the controller left it out (ADR 0141): its numbers are that folder's.
 */
private fun askedInAnotherFolder(status: SyncStatus): Boolean =
    status.pending == null &&
        status.last
            ?.outcome
            ?.kind
            .let { it == ReportKind.NEEDS_CONFIRMATION || it == ReportKind.REFUSED_SHRUNK }

/** The card or the write notice already says it; a granted folder makes the old grant message wrong. */
private fun alreadySaid(
    status: SyncStatus,
    question: QuestionUi?,
    access: WriteAccess?,
): Boolean =
    when (status.last?.outcome?.kind) {
        ReportKind.NEEDS_CONFIRMATION, ReportKind.REFUSED_SHRUNK -> question != null
        ReportKind.NO_WRITE_GRANT -> access != null && access != WriteAccess.NoMusicRoot
        else -> false
    }

private fun actionFor(report: SyncReport): MessageAction? =
    when {
        SyncMessages.of(report).action == SyncAction.OPEN_TAILSCALE -> MessageAction.OPEN_TAILSCALE
        report.kind == ReportKind.MANIFEST_UNAUTHORIZED -> MessageAction.REPLACE_TOKEN
        else -> null
    }

private fun questionUi(pending: PendingDecision): QuestionUi =
    when (pending) {
        is PendingDecision.Confirm -> confirmUi(pending)
        is PendingDecision.AllowShrink -> {
            val report =
                SyncReport(ReportKind.REFUSED_SHRUNK, published = pending.published, lastSynced = pending.lastSynced)
            QuestionUi(
                "The server has fewer songs",
                SyncMessages.of(report).text +
                    "\nIf you removed them on purpose, sync anyway. The songs stay on this phone.",
                "Sync anyway",
                pending.manifestKey,
                allowsShrink = true,
            )
        }
    }

private fun confirmUi(pending: PendingDecision.Confirm): QuestionUi {
    val s = pending.summary
    val first = ConfirmReason.FIRST_SYNC in pending.reasons
    val many = ConfirmReason.MANY_REPLACES in pending.reasons
    val report =
        SyncReport(
            ReportKind.NEEDS_CONFIRMATION,
            alreadyHere = s.alreadyHere,
            toDownload = s.toDownload,
            toReplace = s.toReplace,
            phoneOnly = s.phoneOnly,
        )
    val lines =
        listOfNotNull(
            SyncMessages.of(report).text,
            "Downloads ${formatBytes(s.bytesToFetch)}.".takeIf { s.bytesToFetch > 0 },
            "Nothing is deleted from this phone.".takeIf { first },
            "${s.toReplace} songs on this phone will be replaced with the server's version.".takeIf { many },
        )
    return QuestionUi(
        if (many && !first) "Many songs changed" else "First sync",
        lines.joinToString("\n"),
        if (many && !first) "Replace and sync" else "Start sync",
        pending.manifestKey,
        allowsShrink = false,
    )
}

private fun progressUi(p: SyncProgress?): ProgressUi {
    val text =
        when (p?.phase) {
            null -> "Starting"
            SyncPhase.RECOVERING -> "Checking earlier downloads"
            SyncPhase.PLANNING -> "Comparing with the server"
            SyncPhase.DOWNLOADING ->
                "${p.done} of ${p.total} songs, ${formatBytes(p.bytesDone)} of ${formatBytes(p.bytesTotal)}"
            SyncPhase.PROFILES -> "Getting sound profiles"
            SyncPhase.SCANNING -> "Updating the library"
            SyncPhase.IMPORTING -> "Importing sound profiles"
        }
    val measured = p?.takeIf { it.phase == SyncPhase.DOWNLOADING && it.total > 0 }
    return ProgressUi(text, measured?.let { it.done.toFloat() / it.total })
}

private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val DAY_AND_TIME = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH)

/** "08:14" for today, "21 Dec, 08:14" for any other day. */
fun formatRunTime(
    atMs: Long,
    now: Instant,
    zone: ZoneId,
): String {
    val at = Instant.ofEpochMilli(atMs).atZone(zone)
    val today = at.toLocalDate() == now.atZone(zone).toLocalDate()
    return (if (today) TIME else DAY_AND_TIME).format(at)
}

/** After a sentence the time goes on its own line. */
fun withTime(
    text: String,
    time: String,
): String = if (text.endsWith(".")) "$text\n$time" else "$text, $time"
