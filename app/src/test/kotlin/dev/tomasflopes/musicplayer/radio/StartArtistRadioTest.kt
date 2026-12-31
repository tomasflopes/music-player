package dev.tomasflopes.musicplayer.radio

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.lists.ArtistRadioPolicy
import dev.tomasflopes.musicplayer.core.taste.shuffle.BatchOrdering
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakePlayedSinceSource
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeSoundVectorSource
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class StartArtistRadioTest {
    private val playback = FakePlaybackController()
    private val messages = FakeShortMessages()
    private val clock = Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC)
    private val config = RadioConfig(seed = 7)

    private val songs =
        (1L..40L).map {
            testSong(it, artistId = if (it <= 2) 100 else it, title = "Title $it", artistName = "Artist $it")
        }

    private fun radio(profiled: List<Long> = songs.map { it.id.value }) =
        StartArtistRadio(
            songs = FakeSongReader(songs = songs),
            vectors =
                FakeSoundVectorSource(
                    SoundSpace(profiled.toLongArray(), 1, profiled.map { it.toFloat() }.toFloatArray()),
                ),
            played = FakePlayedSinceSource(),
            playback = playback,
            messages = messages,
            policy = ArtistRadioPolicy(config, BatchOrdering.Identity),
            config = config,
            clock = clock,
        )

    @Test
    fun `plays one batch as a radio request`() =
        runTest {
            radio()(ArtistId(100))

            val request = playback.requests.single()
            assertEquals(0, request.startIndex)
            assertEquals(false, request.shuffle)
            assertEquals(PlaySource.RADIO, request.source)
            assertEquals(true, request.picked)
            assertEquals(25, request.songs.size)
            assertTrue(messages.shown.isEmpty())
        }

    @Test
    fun `an artist with no sound profile plays nothing and says so`() =
        runTest {
            radio(profiled = (3L..40L).toList())(ArtistId(100))

            assertTrue(playback.requests.isEmpty())
            assertEquals(listOf(StartArtistRadio.NO_PROFILE), messages.shown)
        }

    @Test
    fun `an empty space plays nothing and says so`() =
        runTest {
            radio(profiled = emptyList())(ArtistId(100))

            assertTrue(playback.requests.isEmpty())
            assertEquals(listOf("No sound profiles for this artist yet"), messages.shown)
        }
}
