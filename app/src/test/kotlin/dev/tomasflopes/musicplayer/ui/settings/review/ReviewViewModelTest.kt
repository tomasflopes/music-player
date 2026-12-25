package dev.tomasflopes.musicplayer.ui.settings.review

import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.sync.InMemoryLibraryWriter
import dev.tomasflopes.musicplayer.core.sync.InMemoryReviewStore
import dev.tomasflopes.musicplayer.core.sync.IndexResult
import dev.tomasflopes.musicplayer.core.sync.LibraryRefresh
import dev.tomasflopes.musicplayer.core.sync.MediaIndexer
import dev.tomasflopes.musicplayer.core.sync.PhoneOnlyReview
import dev.tomasflopes.musicplayer.core.sync.PhoneSongRemover
import dev.tomasflopes.musicplayer.core.sync.SyncRecord
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.SyncedFileStore
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeSyncController
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModelTest {
    private val writer = InMemoryLibraryWriter()
    private val reviews = InMemoryReviewStore()
    private val controller = FakeSyncController()
    private val playback = FakePlaybackController()
    private val songs = FakeSongReader(songs = listOf(testSong(2).copy(path = "Music/b.mp3")))
    private val library = FakeSettingsRepository().apply { root.value = MusicRoot("t", "v", "Music/") }
    private val synced =
        object : SyncedFileStore {
            override suspend fun all() = emptyList<SyncRecord>()

            override suspend fun record(records: List<SyncRecord>) = Unit

            override suspend fun forget(paths: List<String>) = Unit
        }
    private val refresh =
        object : LibraryRefresh {
            override suspend fun scanAndWait() = Unit

            override fun request() = Unit
        }
    private var otherFolder = false
    private val indexer =
        object : MediaIndexer {
            override suspend fun refresh(path: String) = IndexResult.Indexed
        }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            listOf("a.mp3", "b.mp3", "c.mp3").forEach {
                writer.writePartial(it, 1, false) { out -> out.write(1) }
                writer.commit(it, 1, 1)
            }
            reviews.replacePending(listOf("a.mp3", "b.mp3", "c.mp3"), 1)
        }
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): ReviewViewModel {
        val review =
            PhoneOnlyReview(
                writer,
                PhoneSongRemover(writer, indexer),
                reviews,
                synced,
                refresh,
                { controller.status.first().running },
                { otherFolder },
            )
        val model = ReviewViewModel(review, reviews, songs, library, controller, writer, playback)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect {} }
        model.checkAccess()
        return model
    }

    private fun ReviewViewModel.ui() = checkNotNull(state.value)

    private fun ReviewViewModel.pending() = ui().pending.map { it.path }

    private fun ReviewViewModel.kept() = ui().kept.map { it.path }

    @Test
    fun `keep and review again move a song between the lists`() =
        runTest {
            val model = viewModel()
            model.keep(listOf("a.mp3"))
            assertEquals(listOf("a.mp3"), model.kept())
            model.reviewAgain("a.mp3")
            assertEquals(emptyList<String>(), model.kept())
            assertEquals(3, model.pending().size)
        }

    @Test
    fun `keep all asks first`() =
        runTest {
            val model = viewModel()
            model.askKeepAll()
            assertEquals("Keep all 3 songs? You can undo this below.", model.ui().dialog?.text)
            assertEquals(3, model.pending().size)
            model.confirm()
            assertEquals(3, model.kept().size)
            assertNull(model.ui().dialog)
        }

    @Test
    fun `another folder's list is not shown, and comes back with its folder`() =
        runTest {
            otherFolder = true
            val model = viewModel()
            assertEquals(emptyList<String>(), model.pending())
            assertNull(model.ui().rowValue)
            otherFolder = false
            model.checkAccess()
            assertEquals(3, model.pending().size)
        }

    @Test
    fun `a delete happens only when confirmed`() =
        runTest {
            val model = viewModel()
            model.askDelete(setOf("a.mp3"))
            model.dismiss()
            assertEquals(3, writer.snapshot().size)
            model.confirm()
            assertEquals(3, writer.snapshot().size)
            model.askDelete(setOf("a.mp3", "c.mp3"))
            model.confirm()
            assertEquals(setOf("b.mp3"), writer.snapshot().keys)
            assertEquals("Deleted 2 songs.", model.ui().notice)
        }

    @Test
    fun `while a sync runs nothing is asked or changed`() =
        runTest {
            val model = viewModel()
            controller.status.value = SyncStatus(running = true)
            model.askDelete(setOf("a.mp3"))
            model.askKeepAll()
            model.keep(listOf("a.mp3"))
            assertNull(model.ui().dialog)
            assertFalse(model.ui().canAct)
            assertEquals(3, model.pending().size)
        }

    @Test
    fun `a tap plays the listed songs from that one, an unlisted file nothing`() =
        runTest {
            val model = viewModel()
            model.play("a.mp3")
            assertEquals(0, playback.requests.size)
            model.play("b.mp3")
            assertEquals(
                1,
                playback.requests
                    .single()
                    .songs.size,
            )
        }
}
