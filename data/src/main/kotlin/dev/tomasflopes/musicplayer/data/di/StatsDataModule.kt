package dev.tomasflopes.musicplayer.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryReader
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregates
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.config.countedPlay
import dev.tomasflopes.musicplayer.core.taste.stats.ComebackArtist
import dev.tomasflopes.musicplayer.core.taste.stats.MostSkipped
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodCalendar
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsComputer
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.repo.RoomListeningAggregates
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StatsDataModule {
    @Provides fun statsConfig(): StatsConfig = StatsConfig()

    @Provides @Singleton
    fun listeningAggregates(
        db: MusicDatabase,
        heardConfig: HeardConfig,
        tasteConfig: TasteConfig,
    ): ListeningAggregates = RoomListeningAggregates(db, countedPlay(heardConfig, tasteConfig.weights))

    @Provides @Singleton
    fun periodStatsSource(
        aggregates: ListeningAggregates,
        history: PlayHistoryReader,
        tasteConfig: TasteConfig,
        config: StatsConfig,
        clock: Clock,
    ): PeriodStatsSource {
        val zone = ZoneId.systemDefault()
        return PeriodStatsSource(
            computer =
                StatsComputer(
                    aggregates,
                    zone,
                    config,
                    MostSkipped(tasteConfig, config),
                    ComebackArtist(config),
                ),
            history = history,
            aggregates = aggregates,
            calendar = PeriodCalendar(zone),
            clock = clock.withZone(zone),
            config = config,
            dispatcher = Dispatchers.Default,
        )
    }
}
