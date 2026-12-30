package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.analysis.SoundVectorizer
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SoundViewModelTest {
    private var space = spaceOf(1L, 2L)
    private val source =
        object : SoundVectorSource {
            override suspend fun space() = this@SoundViewModelTest.space
        }
    private val profiles = TransitionProfileSource { profile() }
    private val viewModel =
        SoundViewModel(SoundRankings(source, UnconfinedTestDispatcher()), profiles)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    /** Every song is louder, brighter and heavier than the one before it. */
    private fun spaceOf(vararg ids: Long): SoundSpace {
        val dim = SoundVectorizer.DIM
        val values = FloatArray(ids.size * dim) { (it / dim).toFloat() }
        return SoundSpace(ids, dim, values, FloatArray(ids.size) { it.toFloat() })
    }

    private fun shownLoudness(): Float? =
        (viewModel.state.value.details as? SoundDetails.Analysed)?.scales?.first()?.place

    @Test
    fun `shows the song that was asked for`() {
        viewModel.show(SongId(2))

        assertEquals(SongId(2), viewModel.state.value.songId)
        assertEquals(1f, shownLoudness())
        assertEquals("92 BPM", (viewModel.state.value.details as SoundDetails.Analysed).tempo.value)
    }

    @Test
    fun `a song without a profile is not analysed yet`() {
        viewModel.show(SongId(7))

        assertEquals(SoundState(SongId(7), SoundDetails.NotAnalysed), viewModel.state.value)
    }

    @Test
    fun `a new version of the space is ranked again`() {
        viewModel.show(SongId(2))
        space = spaceOf(1L, 2L, 3L)

        viewModel.show(SongId(2))

        assertEquals(0.5f, shownLoudness())
    }
}
