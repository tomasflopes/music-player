package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SyncReportCodecTest {
    private val full =
        SyncReport(
            ReportKind.COMPLETED,
            new = 1,
            updated = 2,
            recovered = 3,
            phoneOnly = 4,
            changed = 5,
            refused = 6,
            failed = 7,
            alreadyHere = 8,
            toDownload = 9,
            toReplace = 10,
            published = 11,
            lastSynced = 12,
            done = 13,
            total = 14,
            needed = 15_000_000_000,
            available = 16,
            detail = "d",
            message = "m",
            profilesFailed = true,
            unreadableProfiles = 2,
        )

    @Test
    fun `every report kind round trips`() {
        for (kind in ReportKind.entries) {
            val run = LastRun(1234, full.copy(kind = kind))
            assertEquals(run, SyncReportCodec.decodeLastRun(SyncReportCodec.encode(run)))
        }
        val bare = LastRun(1, SyncReport(ReportKind.DISABLED))
        assertEquals(bare, SyncReportCodec.decodeLastRun(SyncReportCodec.encode(bare)))
    }

    @Test
    fun `both pending kinds round trip`() {
        val confirm =
            PendingDecision.Confirm(
                PlanSummary(1, 2, 3, 4, 5, 6_000_000_000),
                setOf(ConfirmReason.FIRST_SYNC, ConfirmReason.MANY_REPLACES),
                "\"m1\"",
            )
        val shrink = PendingDecision.AllowShrink(10, 20, "k")
        assertEquals(confirm, SyncReportCodec.decodePending(SyncReportCodec.encode(confirm)))
        assertEquals(shrink, SyncReportCodec.decodePending(SyncReportCodec.encode(shrink)))
    }

    @Test
    fun `an allowed shrink round trips, and old json has neither new field`() {
        val confirm = PendingDecision.Confirm(PlanSummary(1, 2, 3, 4, 5, 6), emptySet(), "k", shrinkAllowed = true)
        assertEquals(confirm, SyncReportCodec.decodePending(SyncReportCodec.encode(confirm)))
        val old =
            "{\"type\":\"confirm\",\"key\":\"k\",\"alreadyHere\":1,\"toDownload\":2,\"toReplace\":3," +
                "\"phoneOnly\":4,\"kept\":5,\"bytes\":6,\"reasons\":[]}"
        assertEquals(confirm.copy(shrinkAllowed = false), SyncReportCodec.decodePending(old))
        assertEquals(
            LastRun(1, SyncReport(ReportKind.COMPLETED)),
            SyncReportCodec.decodeLastRun("{\"at\":1,\"report\":{\"kind\":\"COMPLETED\"}}"),
        )
    }

    @Test
    fun `bad json is null`() {
        for (bad in listOf("", "nope", "[]", "{}", "{\"at\":1}", "{\"at\":1,\"report\":{\"kind\":\"NOPE\"}}")) {
            assertNull(SyncReportCodec.decodeLastRun(bad))
            assertNull(SyncReportCodec.decodePending(bad))
        }
    }
}
