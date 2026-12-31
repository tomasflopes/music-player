package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.sync.ConfirmReason
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.PlanSummary
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class LibrarySyncUiStateTest {
    private val on = SyncSettings(enabled = true, baseUrl = "https://server")
    private val now = Instant.parse("2026-12-23T12:00:00Z")
    private val last =
        LastRun(Instant.parse("2026-12-23T08:14:00Z").toEpochMilli(), SyncReport(ReportKind.COMPLETED, new = 12))

    private fun ui(
        settings: SyncSettings = on,
        hasToken: Boolean = true,
        status: SyncStatus = SyncStatus(),
        notes: ScreenNotes = ScreenNotes(),
    ) = librarySyncUi(settings, hasToken, status, notes, now, ZoneOffset.UTC)

    private fun progress(
        phase: SyncPhase,
        done: Int = 3,
        total: Int = 12,
    ) = SyncProgress(phase, done, total, 14L * 1024 * 1024, 60L * 1024 * 1024, null)

    @Test
    fun `the row shows the first state that applies`() {
        val ask = PendingDecision.AllowShrink(1, 20, "k")
        val running = SyncStatus(running = true, progress = progress(SyncPhase.DOWNLOADING), pending = ask)
        assertEquals("Off", ui(SyncSettings(), status = running).rowValue)
        assertEquals("Syncing, 3 of 12", ui(status = running).rowValue)
        assertEquals("Syncing", ui(status = SyncStatus(running = true)).rowValue)
        val unknown = SyncStatus(running = true, progress = progress(SyncPhase.PLANNING, 0, 0))
        assertEquals("Syncing", ui(status = unknown).rowValue)
        assertEquals("Waiting for your answer", ui(hasToken = false, status = SyncStatus(pending = ask)).rowValue)
        assertEquals("Not set up", ui(hasToken = false, status = SyncStatus(last = last)).rowValue)
        assertEquals("Not set up", ui(on.copy(baseUrl = null)).rowValue)
        assertEquals("+12 new, 0 updated, 0 only on this phone, 08:14", ui(status = SyncStatus(last = last)).rowValue)
        assertEquals("On, not synced yet", ui().rowValue)
    }

    @Test
    fun `each phase has its text, and only a download has a measure`() {
        fun of(p: SyncProgress?) = ui(status = SyncStatus(running = true, progress = p)).progress
        assertEquals(ProgressUi("Starting", null), of(null))
        val texts =
            mapOf(
                SyncPhase.RECOVERING to "Checking earlier downloads",
                SyncPhase.PLANNING to "Comparing with the server",
                SyncPhase.PROFILES to "Getting sound profiles",
                SyncPhase.SCANNING to "Updating the library",
                SyncPhase.IMPORTING to "Importing sound profiles",
            )
        texts.forEach { (phase, text) -> assertEquals(ProgressUi(text, null), of(progress(phase))) }
        assertEquals(ProgressUi("3 of 12 songs, 14 MB of 60 MB", 0.25f), of(progress(SyncPhase.DOWNLOADING)))
        assertNull(of(progress(SyncPhase.DOWNLOADING, 0, 0))?.fraction)
    }

    @Test
    fun `sync now needs an address, a token and no run`() {
        assertEquals(true, ui().canSync)
        assertEquals(false, ui(hasToken = false).canSync)
        assertEquals(false, ui(on.copy(baseUrl = null)).canSync)
        assertEquals(false, ui(status = SyncStatus(running = true)).canSync)
    }

    private val summary = PlanSummary(1, 2, 201, 4, 0, 1_288_490_189)

    private fun card(vararg reasons: ConfirmReason) =
        ui(status = SyncStatus(pending = PendingDecision.Confirm(summary, reasons.toSet(), "k"))).question

    @Test
    fun `each question has its title, text and button`() {
        val head = "1 already here, 2 to download, 201 to replace, 4 only on this phone.\nDownloads 1.2 GB."
        val keep = "Nothing is deleted from this phone."
        val replace = "201 songs on this phone will be replaced with the server's version."
        assertEquals(
            QuestionUi("First sync", "$head\n$keep", "Start sync", "k", false),
            card(ConfirmReason.FIRST_SYNC),
        )
        assertEquals(
            QuestionUi("Many songs changed", "$head\n$replace", "Replace and sync", "k", false),
            card(ConfirmReason.MANY_REPLACES),
        )
        assertEquals(
            QuestionUi("First sync", "$head\n$keep\n$replace", "Start sync", "k", false),
            card(ConfirmReason.FIRST_SYNC, ConfirmReason.MANY_REPLACES),
        )
        val shrink = ui(status = SyncStatus(pending = PendingDecision.AllowShrink(10, 20, "s"))).question
        assertEquals(
            QuestionUi(
                "The server has fewer songs",
                "The server lists 10 songs, fewer than 90 % of the 20 from the last sync. Nothing was changed.\n" +
                    "If you removed them on purpose, sync anyway. The songs stay on this phone.",
                "Sync anyway",
                "s",
                true,
            ),
            shrink,
        )
    }

    @Test
    fun `the question is not repeated, stays beside a failed check and hides while running`() {
        val ask = PendingDecision.AllowShrink(10, 20, "s")

        fun status(kind: ReportKind) = SyncStatus(last = LastRun(last.atMs, SyncReport(kind)), pending = ask)
        assertNull(ui(status = status(ReportKind.REFUSED_SHRUNK)).lastRun)
        assertNull(ui(status = status(ReportKind.NEEDS_CONFIRMATION)).lastRun)
        val wifi = ui(status = status(ReportKind.NEEDS_WIFI))
        assertEquals("s", wifi.question?.key)
        assertEquals("Sync is set to Wi-Fi only. Connect to Wi-Fi and try again.\n08:14", wifi.lastRun)
        assertNull(ui(status = status(ReportKind.NEEDS_WIFI).copy(running = true)).question)
    }

    @Test
    fun `a question of another folder leaves no card and none of its numbers`() {
        listOf(ReportKind.NEEDS_CONFIRMATION, ReportKind.REFUSED_SHRUNK).forEach { kind ->
            val report = SyncReport(kind, toDownload = 12, published = 10, lastSynced = 20)
            // The controller gives no pending decision when the saved one is for another folder.
            val state = ui(status = SyncStatus(last = LastRun(last.atMs, report)))

            assertNull(state.question)
            assertNull(state.lastRun)
            assertEquals("On, not synced yet", state.rowValue)
        }
    }

    @Test
    fun `a message has a button only when the screen has none for it`() {
        fun action(kind: ReportKind) = ui(status = SyncStatus(last = LastRun(last.atMs, SyncReport(kind)))).action
        assertEquals(MessageAction.OPEN_TAILSCALE, action(ReportKind.MANIFEST_UNREACHABLE))
        assertEquals(MessageAction.REPLACE_TOKEN, action(ReportKind.MANIFEST_UNAUTHORIZED))
        listOf(ReportKind.NOT_CONFIGURED, ReportKind.NO_MUSIC_ROOT, ReportKind.LOST, ReportKind.COMPLETED)
            .forEach { assertNull(action(it)) }
    }

    @Test
    fun `the write message is shown once`() {
        val status = SyncStatus(last = LastRun(last.atMs, SyncReport(ReportKind.NO_WRITE_GRANT)))
        val missing = ui(status = status, notes = ScreenNotes(access = WriteAccess.NeedsWriteGrant("t")))
        assertEquals(true, missing.needsWriteGrant)
        assertNull(missing.lastRun)
        val granted = ui(status = status, notes = ScreenNotes(access = WriteAccess.Ready))
        assertEquals(false, granted.needsWriteGrant)
        assertNull(granted.lastRun)
    }

    @Test
    fun `today shows the time, any earlier day the date too, in the given zone`() {
        fun at(
            text: String,
            zone: ZoneId = ZoneOffset.UTC,
        ) = formatRunTime(Instant.parse(text).toEpochMilli(), Instant.parse("2026-12-23T00:05:00Z"), zone)
        assertEquals("00:00", at("2026-12-23T00:00:00Z"))
        assertEquals("22 Dec, 23:59", at("2026-12-22T23:59:00Z"))
        assertEquals("00:59", at("2026-12-22T23:59:00Z", ZoneOffset.ofHours(1)))
        assertEquals("21 Dec, 08:14", at("2026-12-21T08:14:00Z"))
    }

    @Test
    fun `a sentence gets the time on its own line`() {
        assertEquals("Sync cancelled.\n08:14", withTime("Sync cancelled.", "08:14"))
        assertEquals("+0 new, 08:14", withTime("+0 new", "08:14"))
    }
}
