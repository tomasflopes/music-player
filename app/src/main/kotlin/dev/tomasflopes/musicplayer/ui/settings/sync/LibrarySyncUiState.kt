package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.sync.SyncMessages
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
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
) {
    val canSync get() = !running && address != null && hasToken
}

fun librarySyncUi(
    settings: SyncSettings,
    hasToken: Boolean,
    status: SyncStatus,
    blocked: SyncReport?,
    now: Instant,
    zone: ZoneId,
): LibrarySyncUiState {
    val address = settings.baseUrl?.takeIf { it.isNotBlank() }
    val lastRun =
        status.last?.let { withTime(SyncMessages.of(it.outcome).text, formatRunTime(it.atMs, now, zone)) }
    val progress = status.progress
    return LibrarySyncUiState(
        enabled = settings.enabled,
        address = address,
        hasToken = hasToken,
        wifiOnly = settings.wifiOnly,
        running = status.running,
        progress = if (status.running) progressUi(progress) else null,
        lastRun = lastRun,
        blocked = blocked?.let { SyncMessages.of(it).text },
        rowValue =
            when {
                !settings.enabled -> "Off"
                status.running && progress != null && progress.total > 0 ->
                    "Syncing, ${progress.done} of ${progress.total}"
                status.running -> "Syncing"
                status.pending != null -> "Waiting for your answer"
                address == null || !hasToken -> "Not set up"
                else -> lastRun ?: "On, not synced yet"
            },
    )
}

private fun progressUi(p: SyncProgress?): ProgressUi {
    val text =
        when (p?.phase) {
            null -> "Starting"
            SyncPhase.RECOVERING -> "Checking earlier downloads"
            SyncPhase.PLANNING -> "Comparing with the mini"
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
