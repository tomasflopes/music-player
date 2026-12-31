package dev.tomasflopes.musicplayer.core.sync

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `core sync respects the onion rules`() = OnionRules.checkCore("sync")
}
