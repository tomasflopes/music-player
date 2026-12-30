package dev.tomasflopes.musicplayer.core.taste.helper

import org.junit.jupiter.api.Test

class InMemoryHelperClosesTest {
    @Test
    fun `meets the contract`() = HelperClosesContract.check(InMemoryHelperCloses())
}
