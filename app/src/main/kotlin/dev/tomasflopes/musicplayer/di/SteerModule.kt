package dev.tomasflopes.musicplayer.di

import android.util.Log
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.undo.UndoSlot
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig
import dev.tomasflopes.musicplayer.core.taste.steer.SteerPolicy
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillSource
import dev.tomasflopes.musicplayer.steer.SteerQueue

@Module
@InstallIn(SingletonComponent::class)
object SteerModule {
    @Provides fun steerConfig() = SteerConfig()

    @Suppress("LongParameterList") // Hilt dependency list
    @Provides
    fun steerQueue(
        playback: PlaybackController,
        vectors: SoundVectorSource,
        sources: Lazy<Set<@JvmSuppressWildcards RefillSource>>,
        undo: UndoSlot,
        messages: ShortMessages,
        config: SteerConfig,
        radio: RadioConfig,
        mix: MixConfig,
        mixes: MixReader,
        lanes: Lanes,
        songs: SongReader,
    ) = SteerQueue(
        playback,
        vectors,
        { sources.get() },
        undo,
        messages,
        SteerPolicy(config),
        config,
        radio,
        mix,
        mixes,
        lanes,
        songs,
    ) { Log.w("SteerQueue", "steering failed", it) }
}
