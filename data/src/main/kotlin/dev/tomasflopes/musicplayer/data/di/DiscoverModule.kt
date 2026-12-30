package dev.tomasflopes.musicplayer.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRule
import dev.tomasflopes.musicplayer.core.taste.lists.HeardRule
import dev.tomasflopes.musicplayer.core.taste.lists.HeardSongs
import dev.tomasflopes.musicplayer.core.taste.lists.SoundAwareDiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import java.time.Clock
import javax.inject.Singleton

/** What the Discover list needs, apart from [RepositoryModule] to keep that one under the function limit. */
@Module
@InstallIn(SingletonComponent::class)
object DiscoverModule {
    /** Also Wrapped's minimum for a counted play (ADR 0150). */
    @Provides fun heardConfig() = HeardConfig()

    /** Shared by Discover and Rewind (ADR 0143); bursts and outcomes follow the scorer's [TasteConfig]. */
    @Provides fun heardRule(
        config: HeardConfig,
        tasteConfig: TasteConfig,
    ) = HeardRule(config, tasteConfig)

    @Provides fun heardSongSource(
        events: PlayEventSource,
        rule: HeardRule,
    ): HeardSongSource = HeardSongs(events, rule)

    @Provides fun discoverConfig() = DiscoverConfig()

    /** The sound-aware rule (ADR 0071), shared by the Discover list and the Discover refill (ADR 0116). */
    @Provides fun discoverRule(config: DiscoverConfig): DiscoverRule =
        SoundAwareDiscoverPolicy(config, fallback = DiscoverPolicy(config))

    /**
     * One instance for the process, so the Home card and the list screen share one [DailySeed] and show the same
     * songs (ADR 0144). `DiscoverPolicy` stays as the artist-only alternative and as the sound-aware rule's fallback.
     */
    @Provides @Singleton
    fun discoverProvider(
        songReader: SongReader,
        heard: HeardSongSource,
        board: ScoreBoard,
        vectors: SoundVectorSource,
        rule: DiscoverRule,
        clock: Clock,
    ): DiscoverProvider {
        val days = DailySeed(DiscoverProvider.ID, clock)
        return DiscoverProvider(songReader, heard, board, rule, days, vectors)
    }
}
