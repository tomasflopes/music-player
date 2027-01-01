package dev.tomasflopes.musicplayer.artistmix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.fakes.FakePlayEventSource
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSoundVectorSource
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.playback.RefillSignal
import dev.tomasflopes.musicplayer.refill.ArtistMixRefillSource
import dev.tomasflopes.musicplayer.refill.refillLibrary
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArtistMixPlayTest {
    private val songs = (1L..60L).map { testSong(it, artistId = if (it <= 12) 1 else it) }
    private val vectors = FakeSoundVectorSource(SoundSpace(LongArray(60) { it + 1L }, 1, FloatArray(60) { it * 0.01f }))
    private val library = refillLibrary(songs)
    private val scores = ArtistMixScoreBoard(FakePlayEventSource(), TasteConfig(), MixConfig())
    private val mix = ArtistMix(MixEngine())
    private val playback = FakePlaybackController()
    private val messages = FakeShortMessages()
    private val start = StartArtistMix(vectors, library, scores, mix, MixConfig(), playback, messages)
    private val refill = ArtistMixRefillSource(vectors, library, scores, mix, MixEngine(), MixConfig())

    private fun signal(artist: Long) =
        RefillSignal(RefillSeed.ArtistMix(artist), 0, songs.take(4).map { it.ref }, emptyList(), 0)

    @Test
    fun `a tap plays the mix as its own source and seed`() =
        runTest {
            start(ArtistId(1))

            val request = playback.requests.single()
            assertEquals(PlaySource.ARTIST_MIX, request.source)
            assertEquals(RefillSeed.ArtistMix(1), request.seed)
            assertEquals(8, request.songs.count { it.mainArtistId == ArtistId(1) })
        }

    @Test
    fun `a refill leaves out what is queued`() =
        runTest {
            val batch = refill.batch(signal(1))

            assertEquals(PlaySource.ARTIST_MIX, batch.source)
            assertTrue(batch.songs.isNotEmpty())
            assertTrue(batch.songs.none { it.id.value <= 4 })
        }

    @Test
    fun `an artist gone from the library gives nothing`() =
        runTest {
            start(ArtistId(999))

            assertTrue(playback.requests.isEmpty())
            assertEquals(listOf(StartLane.NO_SONGS), messages.shown)
            assertTrue(refill.batch(signal(999)).songs.isEmpty())
        }
}
