package dev.tomasflopes.musicplayer.debug.labels

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class LabelViewModelTest {
    @TempDir lateinit var folder: File

    private val played = mutableListOf<String>()
    private var releases = 0
    private var created = 0

    private val player =
        object : ClipPlayer {
            override fun play(
                uri: String,
                startMs: Long,
                onError: () -> Unit,
            ) {
                played += uri
            }

            override fun release() {
                releases++
            }
        }

    private val source =
        object : SessionSource {
            override suspend fun create(
                seed: Long,
                now: Long,
            ): NewSession {
                created++
                return NewSession.Created(testSession())
            }

            override suspend fun locations() = (1L..60L).associateWith { "uri $it" }
        }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LabelViewModel(source, LabelStore(folder), player) { 1_000 }

    private fun LabelViewModel.item() = state.value as LabelUiState.Item

    private fun uriOfItem(index: Int) = "uri ${testSession().items[index].songId}"

    @Test
    fun `next is blocked until both are rated`() {
        val viewModel = viewModel()

        viewModel.onNext()
        viewModel.onEnergy(2)
        viewModel.onNext()

        assertEquals(1, viewModel.item().number)
        assertFalse(viewModel.item().canGoOn)
        viewModel.onMood(3)
        assertTrue(viewModel.item().canGoOn)
        viewModel.onNext()
        assertEquals(2, viewModel.item().number)
    }

    @Test
    fun `plays once visible, then on every new item, and releases when hidden`() {
        val viewModel = viewModel()
        assertEquals(emptyList<String>(), played)

        viewModel.onVisible()
        viewModel.onSkip()
        viewModel.onHidden()

        assertEquals(listOf(uriOfItem(0), uriOfItem(1)), played)
        assertEquals(1, releases)
    }

    @Test
    fun `a new view model goes on at the same item with the answer given`() {
        viewModel().apply {
            onSkip()
            onEnergy(4)
        }

        val resumed = viewModel()

        assertEquals(LabelUiState.Item(number = 2, total = 70, energy = 4, mood = null), resumed.item())
        assertEquals(1, created)
    }

    @Test
    fun `start over keeps the old file and makes a new session`() {
        val viewModel = viewModel()
        viewModel.onSkip()

        viewModel.onStartOver()

        assertEquals(1, viewModel.item().number)
        assertEquals(2, created)
        assertEquals(listOf("session-1000.json", "session.json"), folder.list()!!.sorted())
    }

    @Test
    fun `a broken file is not replaced until start over`() {
        File(folder, "session.json").writeText("half")

        val viewModel = viewModel()

        assertEquals(LabelUiState.BrokenFile, viewModel.state.value)
        assertEquals(0, created)
    }
}
