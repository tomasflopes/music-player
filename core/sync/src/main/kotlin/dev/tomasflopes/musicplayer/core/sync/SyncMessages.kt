package dev.tomasflopes.musicplayer.core.sync

import java.util.Locale

enum class SyncAction { NONE, OPEN_TAILSCALE, GRANT_WRITE, OPEN_SETTINGS, CONFIRM, ALLOW_SHRINK, RETRY }

data class SyncMessage(
    val text: String,
    val action: SyncAction,
)

/** The one place that words a [SyncReport] for the owner. */
object SyncMessages {
    @Suppress("CyclomaticComplexMethod", "LongMethod") // one branch per report kind
    fun of(r: SyncReport): SyncMessage =
        when (r.kind) {
            ReportKind.MANIFEST_UNREACHABLE ->
                SyncMessage("Can't reach the server. Turn on Tailscale and try again.", SyncAction.OPEN_TAILSCALE)
            ReportKind.MANIFEST_UNAUTHORIZED ->
                SyncMessage(
                    "The server refused this phone's token. Paste the token again in Library sync.",
                    SyncAction.OPEN_SETTINGS,
                )
            ReportKind.MANIFEST_ERROR ->
                SyncMessage("The server answered with an error (${r.detail}). Nothing was changed.", SyncAction.RETRY)
            ReportKind.NEEDS_WIFI ->
                SyncMessage("Sync is set to Wi-Fi only. Connect to Wi-Fi and try again.", SyncAction.NONE)
            ReportKind.NO_NETWORK -> SyncMessage("No network connection. Connect and try again.", SyncAction.NONE)
            ReportKind.STORAGE_LOW ->
                SyncMessage(
                    "The phone is almost full (${formatBytes(r.available)} free). Free some space and try again.",
                    SyncAction.NONE,
                )
            ReportKind.NOT_ENOUGH_SPACE ->
                SyncMessage(
                    "This sync needs ${formatBytes(r.needed)} and the phone has ${formatBytes(r.available)} free.",
                    SyncAction.NONE,
                )
            ReportKind.NO_WRITE_GRANT ->
                SyncMessage(
                    "Allow the app to write to your music folder.",
                    SyncAction.GRANT_WRITE,
                )
            ReportKind.NO_MUSIC_ROOT -> SyncMessage("Choose your music folder first.", SyncAction.OPEN_SETTINGS)
            ReportKind.NOT_CONFIGURED ->
                SyncMessage(
                    "Add the server's address and this phone's token in Library sync.",
                    SyncAction.OPEN_SETTINGS,
                )
            ReportKind.DISABLED -> SyncMessage("Library sync is off.", SyncAction.NONE)
            ReportKind.REFUSED_EMPTY ->
                SyncMessage(
                    "The server's song list is empty, so nothing was changed.",
                    SyncAction.NONE,
                )
            ReportKind.REFUSED_SHRUNK ->
                SyncMessage(
                    "The server lists ${r.published} songs, fewer than 90 % of the ${r.lastSynced} " +
                        "from the last sync. " +
                        "Nothing was changed.",
                    SyncAction.ALLOW_SHRINK,
                )
            ReportKind.REFUSED_COLLIDE ->
                SyncMessage(
                    "Two songs on the server differ only in upper and lower case. Rename one on the server.",
                    SyncAction.NONE,
                )
            ReportKind.NEEDS_CONFIRMATION ->
                SyncMessage(
                    "${r.alreadyHere} already here, ${r.toDownload} to download, ${r.toReplace} to replace, " +
                        "${r.phoneOnly} only on this phone.",
                    SyncAction.CONFIRM,
                )
            ReportKind.LOST ->
                SyncMessage(
                    if (r.total > 0) {
                        "The connection dropped after ${r.done} of ${r.total} songs. Tap Sync now to finish."
                    } else {
                        "The connection dropped. Tap Sync now to finish."
                    },
                    SyncAction.RETRY,
                )
            ReportKind.CANCELLED ->
                SyncMessage(
                    if (r.total > 0) {
                        "Cancelled after ${r.done} of ${r.total} songs. Tap Sync now to finish."
                    } else {
                        "Sync cancelled."
                    },
                    SyncAction.RETRY,
                )
            ReportKind.COMPLETED -> SyncMessage(completed(r), SyncAction.NONE)
            ReportKind.CRASHED -> SyncMessage("Sync stopped: ${r.detail}: ${r.message}.", SyncAction.RETRY)
        }

    private fun completed(r: SyncReport) =
        buildString {
            append("+${r.new} new, ${r.updated} updated, ${r.phoneOnly} only on this phone")
            if (r.recovered > 0) append(", ${r.recovered} finished from last time")
            val notSynced = r.changed + r.refused + r.failed
            if (notSynced > 0) append(", $notSynced not synced")
            if (r.profilesFailed) append(", sound profiles not updated")
            if (r.unreadableProfiles > 0) {
                append(", sound profiles not updated: this app cannot read version ${r.unreadableProfiles}, ")
                append("update the app")
            }
        }
}

private const val KIB = 1024L

/** "1.2 GB", "350 MB", "12 KB", "900 B" (1024 steps). */
fun formatBytes(bytes: Long): String =
    when {
        bytes >= KIB * KIB * KIB -> String.format(Locale.ROOT, "%.1f GB", bytes.toDouble() / (KIB * KIB * KIB))
        bytes >= KIB * KIB -> "${bytes / (KIB * KIB)} MB"
        bytes >= KIB -> "${bytes / KIB} KB"
        else -> "$bytes B"
    }
