package dev.tomasflopes.musicplayer.artistmix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import dev.tomasflopes.musicplayer.refill.randomFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("LongParameterList") // one argument per dependency, wired in a Hilt module
class StartArtistMix(
    private val vectors: SoundVectorSource,
    private val library: RefillLibrary,
    private val scores: ArtistMixScoreBoard,
    private val mix: ArtistMix,
    private val config: MixConfig,
    private val playback: PlaybackController,
    private val messages: ShortMessages,
) {
    suspend operator fun invoke(artist: ArtistId) {
        val batch =
            withContext(Dispatchers.Default) {
                mix.batch(
                    artist,
                    library.library(),
                    vectors.space(),
                    library.recentlyPlayed(config.recentDays),
                    randomFrom(config.seed),
                    scores.of(library.now()),
                )
            }
        if (batch.isEmpty()) {
            messages.show(StartLane.NO_SONGS)
        } else {
            playback.play(
                PlayRequest(
                    songs = batch.map { it.ref },
                    startIndex = 0,
                    shuffle = false,
                    source = PlaySource.ARTIST_MIX,
                    picked = true,
                    seed = RefillSeed.ArtistMix(artist.value),
                ),
            )
        }
    }
}
