package dev.tomasflopes.musicplayer.ui.artistmix

import dev.tomasflopes.musicplayer.artistmix.StartArtistMix
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.ArtistMixConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.fakes.FakePlayEventSource
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeSoundVectorSource
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.refill.refillLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@ExtendWith(MainDispatcherExtension::class)
class ArtistMixesViewModelTest {
    private val songs = (1L..8L).map { testSong(it, artistId = 3, artistName = "Nia Vale") }
    private val vectors = FakeSoundVectorSource(SoundSpace(LongArray(8) { it + 1L }, 1, FloatArray(8)))
    private val plays =
        songs.map {
            PlayEvent(
                it.id,
                0,
                it.durationMs,
                it.durationMs,
                EndedBy.COMPLETED,
                PlaySource.SONGS,
                StartedBy.PICKED,
                false,
            )
        }

    private fun viewModel(events: List<PlayEvent>): ArtistMixesViewModel {
        val log = FakePlayEventSource(events)
        val start =
            StartArtistMix(
                vectors,
                refillLibrary(songs),
                ArtistMixScoreBoard(log, TasteConfig(), MixConfig()),
                ArtistMix(MixEngine()),
                MixConfig(),
                FakePlaybackController(),
                FakeShortMessages(),
            )
        val clock = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC)
        return ArtistMixesViewModel(
            FakeSongReader(songs = songs),
            log,
            vectors,
            ArtistMixConfig(),
            start,
            clock,
            Dispatchers.Unconfined,
        )
    }

    @Test
    fun `a qualifying artist gets a card with their name`() =
        runTest {
            val cards = viewModel(plays).items.first { it.isNotEmpty() }

            assertEquals(listOf(ArtistMixItem(ArtistId(3), "Nia Vale")), cards)
        }

    @Test
    fun `with nothing enjoyed there is no card`() =
        runTest {
            assertEquals(emptyList<ArtistMixItem>(), viewModel(emptyList()).items.value)
        }
}
