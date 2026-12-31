package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SyncMessagesTest {
    private fun check(
        r: SyncReport,
        text: String,
        action: SyncAction,
    ) = assertEquals(SyncMessage(text, action), SyncMessages.of(r))

    @Suppress("LongMethod") // every message checked in one place
    @Test
    fun `every message has the exact text and action`() {
        check(
            SyncReport(ReportKind.MANIFEST_UNREACHABLE),
            "Can't reach the server. Turn on Tailscale and try again.",
            SyncAction.OPEN_TAILSCALE,
        )
        check(
            SyncReport(ReportKind.MANIFEST_UNAUTHORIZED),
            "The server refused this phone's token. Paste the token again in Library sync.",
            SyncAction.OPEN_SETTINGS,
        )
        check(
            SyncReport(ReportKind.MANIFEST_ERROR, detail = "HTTP 500"),
            "The server answered with an error (HTTP 500). Nothing was changed.",
            SyncAction.RETRY,
        )
        check(
            SyncReport(ReportKind.NEEDS_WIFI),
            "Sync is set to Wi-Fi only. Connect to Wi-Fi and try again.",
            SyncAction.NONE,
        )
        check(SyncReport(ReportKind.NO_NETWORK), "No network connection. Connect and try again.", SyncAction.NONE)
        check(
            SyncReport(ReportKind.STORAGE_LOW, available = 100L * 1024 * 1024),
            "The phone is almost full (100 MB free). Free some space and try again.",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.NOT_ENOUGH_SPACE, needed = 3L * 1024 * 1024 * 1024, available = 350L * 1024 * 1024),
            "This sync needs 3.0 GB and the phone has 350 MB free.",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.NO_WRITE_GRANT),
            "Allow the app to write to your music folder.",
            SyncAction.GRANT_WRITE,
        )
        check(SyncReport(ReportKind.NO_MUSIC_ROOT), "Choose your music folder first.", SyncAction.OPEN_SETTINGS)
        check(
            SyncReport(ReportKind.NOT_CONFIGURED),
            "Add the server's address and this phone's token in Library sync.",
            SyncAction.OPEN_SETTINGS,
        )
        check(SyncReport(ReportKind.DISABLED), "Library sync is off.", SyncAction.NONE)
        check(
            SyncReport(ReportKind.REFUSED_EMPTY),
            "The server's song list is empty, so nothing was changed.",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.REFUSED_SHRUNK, published = 10, lastSynced = 20),
            "The server lists 10 songs, fewer than 90 % of the 20 from the last sync. Nothing was changed.",
            SyncAction.ALLOW_SHRINK,
        )
        check(
            SyncReport(ReportKind.REFUSED_COLLIDE),
            "Two songs on the server differ only in upper and lower case. Rename one on the server.",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.NEEDS_CONFIRMATION, alreadyHere = 1, toDownload = 2, toReplace = 3, phoneOnly = 4),
            "1 already here, 2 to download, 3 to replace, 4 only on this phone.",
            SyncAction.CONFIRM,
        )
        check(
            SyncReport(ReportKind.LOST, done = 5, total = 9),
            "The connection dropped after 5 of 9 songs. Tap Sync now to finish.",
            SyncAction.RETRY,
        )
        check(
            SyncReport(ReportKind.COMPLETED, new = 7, updated = 2, phoneOnly = 1),
            "+7 new, 2 updated, 1 only on this phone",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.LOST),
            "The connection dropped. Tap Sync now to finish.",
            SyncAction.RETRY,
        )
        check(
            SyncReport(ReportKind.CANCELLED, done = 5, total = 9),
            "Cancelled after 5 of 9 songs. Tap Sync now to finish.",
            SyncAction.RETRY,
        )
        check(SyncReport(ReportKind.CANCELLED), "Sync cancelled.", SyncAction.RETRY)
        val done = SyncReport(ReportKind.COMPLETED, new = 7, updated = 2, phoneOnly = 1)
        val base = "+7 new, 2 updated, 1 only on this phone"
        check(done.copy(recovered = 1), "$base, 1 finished from last time", SyncAction.NONE)
        check(done.copy(changed = 1, refused = 1, failed = 1), "$base, 3 not synced", SyncAction.NONE)
        check(done.copy(profilesFailed = true), "$base, sound profiles not updated", SyncAction.NONE)
        check(
            done.copy(unreadableProfiles = 2),
            "$base, sound profiles not updated: this app cannot read version 2, update the app",
            SyncAction.NONE,
        )
        check(
            done.copy(recovered = 1, failed = 3, profilesFailed = true),
            "$base, 1 finished from last time, 3 not synced, sound profiles not updated",
            SyncAction.NONE,
        )
        check(
            SyncReport(ReportKind.CRASHED, detail = "IOException", message = "boom"),
            "Sync stopped: IOException: boom.",
            SyncAction.RETRY,
        )
    }

    @Test
    fun `outcomes map to reports`() {
        val r = SyncReport.of(SyncOutcome.Stopped(StopReason.NoWriteAccess(WriteAccess.NoMusicRoot), RunTally()))
        assertEquals(ReportKind.NO_MUSIC_ROOT, r.kind)
        val lost =
            SyncReport.of(
                SyncOutcome.Stopped(StopReason.Lost(SourceFailure.Interrupted("x")), RunTally()),
                SyncProgress(SyncPhase.DOWNLOADING, 3, 8, 0, 0, null),
            )
        assertEquals(SyncReport(ReportKind.LOST, done = 3, total = 8), lost)
        assertEquals(
            "HTTP 503",
            SyncReport
                .of(
                    SyncOutcome.Stopped(StopReason.ManifestFailed(SourceFailure.HttpStatus(503)), RunTally()),
                ).detail,
        )
    }

    @Test
    fun `a failed profiles step reaches the report`() {
        val summary = PlanSummary(0, 0, 0, 0, 0, 0)
        val tally = RunTally(profiles = ProfilesResult.Failed("boom"))
        assertEquals(true, SyncReport.of(SyncOutcome.Completed(summary, tally)).profilesFailed)
        assertEquals(false, SyncReport.of(SyncOutcome.Completed(summary, RunTally())).profilesFailed)
    }

    @Test
    fun `sizes are formatted once`() {
        assertEquals("1.2 GB", formatBytes((1.2 * 1024 * 1024 * 1024).toLong()))
        assertEquals("350 MB", formatBytes(350L * 1024 * 1024))
        assertEquals("12 KB", formatBytes(12L * 1024))
        assertEquals("900 B", formatBytes(900))
    }

    @Test
    fun `preflight answers in order`() {
        val on = SyncSettings(enabled = true, baseUrl = "https://x")
        assertEquals(ReportKind.DISABLED, SyncPreflight.blocked(SyncSettings(), true, NetworkState.UNMETERED)?.kind)
        assertEquals(ReportKind.NOT_CONFIGURED, SyncPreflight.blocked(on, false, NetworkState.UNMETERED)?.kind)
        assertEquals(
            ReportKind.NOT_CONFIGURED,
            SyncPreflight.blocked(on.copy(baseUrl = null), true, NetworkState.UNMETERED)?.kind,
        )
        assertEquals(ReportKind.NO_NETWORK, SyncPreflight.blocked(on, true, NetworkState.NONE)?.kind)
        assertEquals(ReportKind.NEEDS_WIFI, SyncPreflight.blocked(on, true, NetworkState.METERED)?.kind)
        assertNull(SyncPreflight.blocked(on.copy(wifiOnly = false), true, NetworkState.METERED))
        assertNull(SyncPreflight.blocked(on, true, NetworkState.UNMETERED))
    }

    @Test
    fun `throttle lets one update per interval and the last file through`() {
        val t = ProgressThrottle(500)

        fun p(done: Int) = SyncProgress(SyncPhase.DOWNLOADING, done, 10, 0, 0, null)
        assertEquals(true, t.shouldEmit(0, p(1)))
        assertEquals(false, t.shouldEmit(100, p(2)))
        assertEquals(false, t.shouldEmit(499, p(3)))
        assertEquals(true, t.shouldEmit(500, p(4)))
        assertEquals(true, t.shouldEmit(510, p(10)))
    }
}
