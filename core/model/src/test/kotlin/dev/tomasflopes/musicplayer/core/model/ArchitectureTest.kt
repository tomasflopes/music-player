package dev.tomasflopes.musicplayer.core.model

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `core model respects the onion rules`() = OnionRules.checkCore("model")
}
