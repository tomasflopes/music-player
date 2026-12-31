package dev.tomasflopes.musicplayer.ui.mixes

import androidx.lifecycle.SavedStateHandle
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.CreateMix
import dev.tomasflopes.musicplayer.core.model.mixes.DeleteMix
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.mixes.MixStore
import dev.tomasflopes.musicplayer.core.model.mixes.UpdateMix
import dev.tomasflopes.musicplayer.fakes.FakeArtistReader
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class MixEditorViewModelTest {
    private val stored = Mix(MixId(7), "Old", listOf(MixSeed(MixSeedKind.SONG, 3)), 0, 0)
    private val created = mutableListOf<Pair<String, List<MixSeed>>>()
    private val mixes =
        object : MixReader {
            override fun observeMixes(): Flow<List<Mix>> = flowOf(listOf(stored))

            override fun observeMix(id: MixId): Flow<Mix?> = flowOf(stored.takeIf { it.id == id })

            override suspend fun mix(id: MixId): Mix? = stored.takeIf { it.id == id }
        }
    private val store =
        object : MixStore {
            override suspend fun create(
                name: String,
                seeds: List<MixSeed>,
                nowEpochMs: Long,
            ): MixId {
                created += name to seeds
                return MixId(1)
            }

            override suspend fun rename(
                id: MixId,
                name: String,
                nowEpochMs: Long,
            ) = Unit

            override suspend fun replaceSeeds(
                id: MixId,
                seeds: List<MixSeed>,
                nowEpochMs: Long,
            ) = Unit

            override suspend fun delete(id: MixId) = Unit
        }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle) =
        MixEditorViewModel(
            handle,
            mixes,
            FakeSongReader(songs = (1L..4L).map { testSong(it) }),
            FakeArtistReader(),
            CreateMix(store, Clock.systemUTC()),
            UpdateMix(store, Clock.systemUTC()),
            DeleteMix(store),
        )

    private fun routeWith(vararg ids: Long) = SavedStateHandle(mapOf(NewMixRoute.ARG_SEEDS to ids.joinToString(",")))

    private suspend fun MixEditorViewModel.shown() = state.first { it.seeds.isNotEmpty() }

    private fun songSeeds(state: MixEditorState) = state.seeds.map { it.seed.refId }

    @Test
    fun `the route's songs fill a new mix, with the artist as its name, and nothing is saved`() =
        runTest {
            val state = viewModel(routeWith(2, 1)).shown()

            assertEquals(listOf(2L, 1L), songSeeds(state))
            assertEquals("Artist", state.name)
            assertEquals(true, state.isNew)
            assertEquals(emptyList<Pair<String, List<MixSeed>>>(), created)
        }

    @Test
    fun `a song that left the library is not a seed`() =
        runTest {
            assertEquals(listOf(4L), songSeeds(viewModel(routeWith(99, 4)).shown()))
        }

    @Test
    fun `fewer than three songs open as they are and saving asks for the rest`() =
        runTest {
            val viewModel = viewModel(routeWith(1))
            viewModel.shown()

            assertEquals(false, viewModel.save())
            assertEquals("Pick 3 to 5 songs or artists", viewModel.state.first { it.message != null }.message)
        }

    @Test
    fun `it asks for more only while there are fewer than three`() =
        runTest {
            val viewModel = viewModel(routeWith(1, 2))
            assertEquals(true, viewModel.shown().needsMore)

            viewModel.toggle(MixSeed(MixSeedKind.ARTIST, 1))

            assertEquals(false, viewModel.state.first { it.seeds.size == 3 }.needsMore)
        }

    @Test
    fun `what was typed and picked comes back after the process died, over the route's songs`() =
        runTest {
            val handle = routeWith(1, 2)
            val first = viewModel(handle)
            first.shown()
            first.onNameChange("Mine")
            first.toggle(MixSeed(MixSeedKind.SONG, 1))
            first.toggle(MixSeed(MixSeedKind.ARTIST, 1))

            val state = viewModel(handle).shown()

            assertEquals("Mine", state.name)
            assertEquals(listOf(MixSeedKind.SONG, MixSeedKind.ARTIST), state.seeds.map { it.seed.kind })
            assertEquals(listOf(2L, 1L), songSeeds(state))
        }

    @Test
    fun `an edit survives too, and is not overwritten by the stored mix`() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(handle)
            first.open(7)
            first.onNameChange("New name")

            val second = viewModel(handle)
            second.open(7)
            val state = second.shown()

            assertEquals("New name", state.name)
            assertEquals(false, state.isNew)
        }

    @Test
    fun `the route carries the songs both ways`() {
        val ids = listOf(SongId(5), SongId(6))

        assertEquals("mix/new?seeds=5,6", NewMixRoute.create(ids))
        assertEquals("mix/new", NewMixRoute.create())
        assertEquals(ids, NewMixRoute.parseSeeds("5,6"))
        assertEquals(emptyList<SongId>(), NewMixRoute.parseSeeds(null))
    }
}
