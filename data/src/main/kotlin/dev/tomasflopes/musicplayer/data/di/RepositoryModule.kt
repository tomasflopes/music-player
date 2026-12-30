package dev.tomasflopes.musicplayer.data.di

import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistDismissals
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistReader
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistStore
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.ArtistReader
import dev.tomasflopes.musicplayer.core.model.ports.FolderReader
import dev.tomasflopes.musicplayer.core.model.ports.LibraryChanges
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryReader
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryWriter
import dev.tomasflopes.musicplayer.core.model.ports.PlaylistAddSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchHistoryWriter
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongArtistSource
import dev.tomasflopes.musicplayer.core.model.ports.SongFeatureReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.core.taste.score.OnDemandScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.TasteScorer
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.repo.RoomAlbumReader
import dev.tomasflopes.musicplayer.data.repo.RoomArtistReader
import dev.tomasflopes.musicplayer.data.repo.RoomFeatureReader
import dev.tomasflopes.musicplayer.data.repo.RoomFolderReader
import dev.tomasflopes.musicplayer.data.repo.RoomLibraryChanges
import dev.tomasflopes.musicplayer.data.repo.RoomPlayHistory
import dev.tomasflopes.musicplayer.data.repo.RoomPlaylistAdds
import dev.tomasflopes.musicplayer.data.repo.RoomPlaylistDismissals
import dev.tomasflopes.musicplayer.data.repo.RoomPlaylistReader
import dev.tomasflopes.musicplayer.data.repo.RoomPlaylistStore
import dev.tomasflopes.musicplayer.data.repo.RoomSearchHistory
import dev.tomasflopes.musicplayer.data.repo.RoomSongArtists
import dev.tomasflopes.musicplayer.data.repo.RoomSongReader
import dev.tomasflopes.musicplayer.data.repo.SharedSongReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Singleton

/** The `:core:model` ports, implemented over Room. */
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    /** One per process: it keeps the mapped library (ADR 0151). */
    @Provides @Singleton
    fun songReader(db: MusicDatabase): SongReader =
        SharedSongReader(RoomSongReader(db), CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
            Log.w("SharedSongReader", "reading the library failed", it)
        }

    @Provides fun songFeatureReader(db: MusicDatabase): SongFeatureReader = RoomFeatureReader(db)

    @Provides fun recentlyAddedProvider(
        songReader: SongReader,
        settings: SettingsRepository,
        clock: Clock,
    ): RecentlyAddedProvider = RecentlyAddedProvider(songReader, settings, clock)

    /** The decision point of ADR 0023: bind a cached `ScoreBoard` here to replace the on-demand one. */
    @Provides fun scoreBoard(
        events: PlayEventSource,
        playlistAdds: PlaylistAddSource,
        searches: SearchEventSource,
        artists: SongArtistSource,
        config: TasteConfig,
        clock: Clock,
    ): ScoreBoard =
        OnDemandScoreBoard(
            events,
            TasteScorer(config),
            config,
            clock,
            playlistAdds = playlistAdds,
            searches = searches,
            artists = artists,
        )

    @Provides fun topHundredProvider(
        board: ScoreBoard,
        songReader: SongReader,
        changes: LibraryChanges,
        config: TasteConfig,
    ): TopHundredProvider = TopHundredProvider(board, songReader, changes, config)

    @Provides fun libraryChanges(db: MusicDatabase): LibraryChanges = RoomLibraryChanges(db)

    @Provides fun artistReader(db: MusicDatabase): ArtistReader = RoomArtistReader(db)

    @Provides fun albumReader(db: MusicDatabase): AlbumReader = RoomAlbumReader(db)

    @Provides fun folderReader(db: MusicDatabase): FolderReader = RoomFolderReader(db)

    @Provides @Singleton
    fun playHistory(db: MusicDatabase): RoomPlayHistory = RoomPlayHistory(db)

    @Provides fun playHistoryWriter(history: RoomPlayHistory): PlayHistoryWriter = history

    @Provides fun playHistoryReader(history: RoomPlayHistory): PlayHistoryReader = history

    @Provides fun playEventSource(history: RoomPlayHistory): PlayEventSource = history

    @Provides fun playlistReader(db: MusicDatabase): PlaylistReader = RoomPlaylistReader(db)

    @Provides fun playlistStore(db: MusicDatabase): PlaylistStore = RoomPlaylistStore(db)

    @Provides fun playlistDismissals(db: MusicDatabase): PlaylistDismissals = RoomPlaylistDismissals(db)

    @Provides fun searchHistoryWriter(db: MusicDatabase): SearchHistoryWriter = RoomSearchHistory(db)

    @Provides fun searchEventSource(db: MusicDatabase): SearchEventSource = RoomSearchHistory(db)

    @Provides fun playlistAddSource(db: MusicDatabase): PlaylistAddSource = RoomPlaylistAdds(db)

    @Provides fun songArtistSource(db: MusicDatabase): SongArtistSource = RoomSongArtists(db)
}
