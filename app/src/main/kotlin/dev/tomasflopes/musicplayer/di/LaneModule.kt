package dev.tomasflopes.musicplayer.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import dev.tomasflopes.musicplayer.ui.sound.SoundWorkDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LaneModule {
    @Provides fun laneConfig() = LaneConfig()

    @Suppress("LongParameterList") // Hilt dependency list
    @Provides
    @Singleton
    fun lanes(
        vectors: SoundVectorSource,
        version: ActiveProfilerVersion,
        songs: SongReader,
        events: PlayEventSource,
        styles: StyleSource,
        config: LaneConfig,
        @SoundWorkDispatcher dispatcher: CoroutineDispatcher,
    ) = Lanes(vectors, version, songs, events, styles, config, dispatcher)

    @Provides fun laneScoreBoard(
        events: PlayEventSource,
        taste: TasteConfig,
        config: MixConfig,
    ) = LaneScoreBoard(events, taste, config)

    @Suppress("LongParameterList") // Hilt dependency list
    @Provides
    fun startLane(
        lanes: Lanes,
        library: RefillLibrary,
        scores: LaneScoreBoard,
        engine: MixEngine,
        config: MixConfig,
        playback: PlaybackController,
        messages: ShortMessages,
    ) = StartLane(lanes, library, scores, engine, config, playback, messages)
}
