package dev.tomasflopes.musicplayer.di

import android.util.Log
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import dev.tomasflopes.musicplayer.core.taste.config.SoloExtensionConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRefill
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRule
import dev.tomasflopes.musicplayer.core.taste.lists.RadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.TasteShufflePolicy
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.refill.ArtistMixRefillSource
import dev.tomasflopes.musicplayer.refill.DiscoverRefillSource
import dev.tomasflopes.musicplayer.refill.LaneRefillSource
import dev.tomasflopes.musicplayer.refill.MixRefillSource
import dev.tomasflopes.musicplayer.refill.QueueRefiller
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import dev.tomasflopes.musicplayer.refill.RefillSource
import dev.tomasflopes.musicplayer.refill.ShuffleRefillSource
import dev.tomasflopes.musicplayer.refill.SoloRefillSource
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RefillModule {
    @Provides fun soloExtensionConfig() = SoloExtensionConfig()

    @Provides fun refillLibrary(
        songs: SongReader,
        played: PlayedSinceSource,
        clock: Clock,
    ) = RefillLibrary(songs, played, clock)

    @Provides @IntoSet
    fun mixRefillSource(
        mixes: MixReader,
        vectors: SoundVectorSource,
        library: RefillLibrary,
        scores: MixScoreBoard,
        engine: MixEngine,
        config: MixConfig,
    ): RefillSource = MixRefillSource(mixes, vectors, library, scores, engine, config)

    @Provides @IntoSet
    fun laneRefillSource(
        lanes: Lanes,
        library: RefillLibrary,
        scores: LaneScoreBoard,
        engine: MixEngine,
        config: MixConfig,
    ): RefillSource = LaneRefillSource(lanes, library, scores, engine, config)

    @Suppress("LongParameterList") // Hilt dependency list
    @Provides
    @IntoSet
    fun artistMixRefillSource(
        vectors: SoundVectorSource,
        library: RefillLibrary,
        scores: ArtistMixScoreBoard,
        mix: ArtistMix,
        engine: MixEngine,
        config: MixConfig,
    ): RefillSource = ArtistMixRefillSource(vectors, library, scores, mix, engine, config)

    @Provides @IntoSet
    fun soloRefillSource(
        settings: SettingsRepository,
        vectors: SoundVectorSource,
        library: RefillLibrary,
        solo: SoloExtensionConfig,
        radio: RadioConfig,
    ): RefillSource = SoloRefillSource(settings, vectors, library, RadioPolicy(solo.radioConfig(radio)), solo, radio)

    @Provides fun shuffleRefillConfig() = ShuffleRefillConfig()

    @Provides @IntoSet
    fun shuffleRefillSource(
        settings: SettingsRepository,
        library: RefillLibrary,
        board: ScoreBoard,
        config: ShuffleRefillConfig,
    ): RefillSource = ShuffleRefillSource(settings, library, board, TasteShufflePolicy(config), config)

    @Provides @IntoSet
    fun discoverRefillSource(
        settings: SettingsRepository,
        library: RefillLibrary,
        heard: HeardSongSource,
        board: ScoreBoard,
        vectors: SoundVectorSource,
        rule: DiscoverRule,
        config: DiscoverConfig,
    ): RefillSource =
        DiscoverRefillSource(settings, library, heard, board, vectors, DiscoverRefill(rule, config), config)

    @Provides @Singleton
    fun queueRefiller(
        playback: PlaybackController,
        sources: Lazy<Set<@JvmSuppressWildcards RefillSource>>,
    ) = QueueRefiller(
        signals = playback.state.map { it.refill },
        sources = { sources.get() },
        playback = playback,
        scope =
            CoroutineScope(
                SupervisorJob() + Dispatchers.Default +
                    CoroutineExceptionHandler { _, e -> Log.w(TAG, "Queue refiller failed", e) },
            ),
        onFailure = { signal, e -> Log.w(TAG, "Refill failed (seed=${signal.seed}, epoch=${signal.epoch})", e) },
    )

    private const val TAG = "QueueRefiller"
}
