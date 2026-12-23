package dev.tomasflopes.musicplayer.ui.settings.sync

import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SyncPhase
import dev.tomasflopes.musicplayer.core.sync.SyncProgress
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class LibrarySyncUiStateTest {
    private val on = SyncSettings(enabled = true, baseUrl = "https://mini")
    private val now = Instant.parse("2026-12-23T12:00:00Z")
    private val last =
        LastRun(Instant.parse("2026-12-23T08:14:00Z").toEpochMilli(), SyncReport(ReportKind.COMPLETED, new = 12))

    private fun ui(
        settings: SyncSettings = on,
        hasToken: Boolean = true,
        status: SyncStatus = SyncStatus(),
    ) = librarySyncUi(settings, hasToken, status, null, now, ZoneOffset.UTC)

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
                SyncPhase.PLANNING to "Comparing with the mini",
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
