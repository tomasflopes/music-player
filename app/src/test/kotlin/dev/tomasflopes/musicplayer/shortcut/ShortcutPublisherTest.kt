package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShortcutPublisherTest {
    private val changes = MutableSharedFlow<Any>()
    private var current = Shortcuts(listOf(HelperChoice.ShuffleAll))
    private var accepts = true
    private val asked = mutableListOf<Shortcuts>()

    private fun TestScope.started() =
        ShortcutPublisher(
            changes = { changes },
            find = { current },
            sink = { list ->
                asked += list
                accepts
            },
            scope = backgroundScope,
        ).also { it.start() }

    private fun test(body: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) { body() }

    @Test
    fun `sets the list only when it changes`() =
        test {
            started()
            changes.emit(1)
            changes.emit(2)
            val renamed = Shortcuts(listOf(HelperChoice.OfMix(MixId(1), "Night"), HelperChoice.ShuffleAll))
            current = renamed
            changes.emit(3)

            assertEquals(listOf(Shortcuts(listOf(HelperChoice.ShuffleAll)), renamed), asked)
        }

    @Test
    fun `setting sync up is a change`() =
        test {
            started()
            changes.emit(1)
            current = current.copy(syncNow = true)
            changes.emit(2)

            assertEquals(listOf(false, true), asked.map { it.syncNow })
        }

    @Test
    fun `a refused list is tried again when the app comes to the front`() =
        test {
            val publisher = started()
            accepts = false
            changes.emit(1)
            accepts = true
            publisher.refresh()
            publisher.refresh()

            assertEquals(2, asked.size)
        }
}
