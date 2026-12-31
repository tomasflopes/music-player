package dev.tomasflopes.musicplayer.core.tags

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `core tags respects the onion rules`() = OnionRules.checkCore("tags")
}
