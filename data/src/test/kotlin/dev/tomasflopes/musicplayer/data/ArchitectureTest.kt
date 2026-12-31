package dev.tomasflopes.musicplayer.data

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `data respects the onion rules`() = OnionRules.checkOuter("data")
}
