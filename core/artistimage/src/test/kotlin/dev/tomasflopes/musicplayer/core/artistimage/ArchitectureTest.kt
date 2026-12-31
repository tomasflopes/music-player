package dev.tomasflopes.musicplayer.core.artistimage

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `core artistimage respects the onion rules`() = OnionRules.checkCore("artistimage")
}
