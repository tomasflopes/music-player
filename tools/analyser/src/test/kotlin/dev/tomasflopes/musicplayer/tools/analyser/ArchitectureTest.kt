package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.architecture.OnionRules
import org.junit.jupiter.api.Test

class ArchitectureTest {
    @Test
    fun `the analyser depends on core only`() = OnionRules.checkTool("analyser")
}
