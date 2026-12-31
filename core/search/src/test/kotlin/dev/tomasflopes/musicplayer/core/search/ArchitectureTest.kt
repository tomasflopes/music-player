package dev.tomasflopes.musicplayer.core.search

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `core search respects the onion rules`() = OnionRules.checkCore("search")
}
