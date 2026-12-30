package dev.tomasflopes.musicplayer.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoices
import dev.tomasflopes.musicplayer.core.taste.helper.HelperConfig
import dev.tomasflopes.musicplayer.core.taste.helper.HelperDecision
import dev.tomasflopes.musicplayer.core.taste.helper.LocalDay
import dev.tomasflopes.musicplayer.helper.FindHelperChoices
import dev.tomasflopes.musicplayer.helper.HelperDispatcher
import dev.tomasflopes.musicplayer.helper.StartHelperChoice
import dev.tomasflopes.musicplayer.mix.StartMix
import dev.tomasflopes.musicplayer.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock

/** The "Looking for something else?" card (ADR 0153): the core classes are plain, the annotations live here. */
@Module
@InstallIn(SingletonComponent::class)
object HelperModule {
    @Provides fun helperConfig() = HelperConfig()

    @Provides fun helperDecision(
        config: HelperConfig,
        taste: TasteConfig,
    ) = HelperDecision(config, taste)

    @Provides fun localDay(clock: Clock) = LocalDay(clock)

    @Provides fun findHelperChoices(
        mixes: MixReader,
        lastPlayed: LastPlayedMixSource,
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        songs: SongReader,
        config: HelperConfig,
    ) = FindHelperChoices(mixes, lastPlayed, providers, songs, HelperChoices(config))

    @Provides fun startHelperChoice(
        startMix: StartMix,
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        songs: SongReader,
        playback: PlaybackController,
    ) = StartHelperChoice({ startMix(it) }, providers, songs, playback)

    @Provides
    @HelperDispatcher
    fun helperDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
