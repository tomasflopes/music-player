package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

abstract class DynamicListProviderContract {
    abstract fun provider(): DynamicListProvider

    open val showsPlaces = false

    open val helperOrder: Int? = null

    open val windowDays: Int? = null

    @Test
    fun `is offered by the helper only in its own place`() {
        assertEquals(helperOrder, provider().helperOrder)
    }

    @Test
    fun `says how many days it covers only if it has a window`() =
        runTest {
            assertEquals(windowDays, provider().windowDays().first())
        }

    @Test
    fun `only a ranked list numbers its songs`() {
        assertEquals(showsPlaces, provider().showsPlaces)
    }

    @Test
    fun `id is non-blank and stable`() {
        assertTrue(provider().id.isNotBlank())
        assertEquals(provider().id, provider().id)
    }

    @Test
    fun `title is non-blank`() {
        assertTrue(provider().title.isNotBlank())
    }

    @Test
    fun `songs emits at least once and the first list is not empty`() =
        runTest {
            assertTrue(provider().songs().first().isNotEmpty())
        }

    @Test
    fun `no song appears twice`() =
        runTest {
            val songs = provider().songs().first()

            assertEquals(songs.size, songs.map { it.id }.toSet().size)
        }
}
