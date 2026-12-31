package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeStoredMixReader
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RunShortcutTest {
    private val started = mutableListOf<HelperChoice>()
    private val messages = FakeShortMessages()

    private val mixes = FakeStoredMixReader(Mix(MixId(1), "Evening", emptyList(), 0, 0))

    private val run = RunShortcut(mixes, { started += it }, messages)

    @Test
    fun `starts the mix, Discover and Shuffle all`() =
        runTest {
            run(ShortcutCommand.StartMix(MixId(1)))
            run(ShortcutCommand.StartDiscover)
            run(ShortcutCommand.ShuffleAll)

            assertEquals(
                listOf(HelperChoice.OfMix(MixId(1), ""), HelperChoice.OfList("discover", ""), HelperChoice.ShuffleAll),
                started,
            )
            assertEquals(emptyList<String>(), messages.shown)
        }

    @Test
    fun `a deleted mix says so and starts nothing`() =
        runTest {
            run(ShortcutCommand.StartMix(MixId(9)))

            assertEquals(emptyList<HelperChoice>(), started)
            assertEquals(listOf(RunShortcut.MIX_GONE), messages.shown)
        }
}
