package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ScanRequestRuleTest {
    @Test fun `nothing running starts`() = assertEquals(ScanRequest.START, ScanRequestRule.decide(false, false))

    @Test fun `one running queues one more`() =
        assertEquals(
            ScanRequest.QUEUE_ONE_MORE,
            ScanRequestRule.decide(true, false),
        )

    @Test fun `one waiting does nothing`() {
        assertEquals(ScanRequest.NOTHING, ScanRequestRule.decide(true, true))
        assertEquals(ScanRequest.NOTHING, ScanRequestRule.decide(false, true))
    }
}
