package dev.tomasflopes.musicplayer.playback.bass

import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import org.junit.jupiter.api.Test

class ShelfAudioProcessorContractTest {
    @Test
    fun `the shelf processor keeps the bass control contract`() {
        val failures =
            BassControlContract
                .checks(TransitionConfig().bassCutDb) { ShelfAudioProcessor(TransitionConfig()) }
                .mapNotNull { runCatching(it.run).exceptionOrNull()?.let { e -> "${it.name}: $e" } }

        check(failures.isEmpty()) { failures.joinToString("; ") }
    }
}
