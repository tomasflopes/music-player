package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `playback respects the onion rules`() = OnionRules.checkOuter("playback")
}
