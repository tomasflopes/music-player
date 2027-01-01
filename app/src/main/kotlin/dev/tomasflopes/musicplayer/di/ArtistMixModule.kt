package dev.tomasflopes.musicplayer.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.artistmix.StartArtistMix
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.ArtistMixConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillLibrary

@Module
@InstallIn(SingletonComponent::class)
object ArtistMixModule {
    @Provides fun artistMixConfig() = ArtistMixConfig()

    @Provides fun artistMix(
        engine: MixEngine,
        config: ArtistMixConfig,
    ) = ArtistMix(engine, config)

    @Provides fun artistMixScoreBoard(
        events: PlayEventSource,
        taste: TasteConfig,
        config: MixConfig,
    ) = ArtistMixScoreBoard(events, taste, config)

    @Suppress("LongParameterList") // Hilt dependency list
    @Provides
    fun startArtistMix(
        vectors: SoundVectorSource,
        library: RefillLibrary,
        scores: ArtistMixScoreBoard,
        mix: ArtistMix,
        config: MixConfig,
        playback: PlaybackController,
        messages: ShortMessages,
    ) = StartArtistMix(vectors, library, scores, mix, config, playback, messages)
}
