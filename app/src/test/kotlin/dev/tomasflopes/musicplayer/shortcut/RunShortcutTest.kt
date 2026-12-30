package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.radio.ShortMessages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RunShortcutTest {
    private val started = mutableListOf<HelperChoice>()
    private val said = mutableListOf<String>()

    private val mixes =
        object : MixReader {
            private val only = Mix(MixId(1), "Evening", emptyList(), 0, 0)

            override fun observeMixes(): Flow<List<Mix>> = flowOf(listOf(only))

            override fun observeMix(id: MixId): Flow<Mix?> = flowOf(only.takeIf { it.id == id })

            override suspend fun mix(id: MixId): Mix? = only.takeIf { it.id == id }
        }

    private val run = RunShortcut(mixes, { started += it }, ShortMessages { said += it })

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
            assertEquals(emptyList<String>(), said)
        }

    @Test
    fun `a deleted mix says so and starts nothing`() =
        runTest {
            run(ShortcutCommand.StartMix(MixId(9)))

            assertEquals(emptyList<HelperChoice>(), started)
            assertEquals(listOf(RunShortcut.MIX_GONE), said)
        }
}
