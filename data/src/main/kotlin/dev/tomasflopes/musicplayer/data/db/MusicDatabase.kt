package dev.tomasflopes.musicplayer.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dev.tomasflopes.musicplayer.data.db.dao.AlbumCoverDao
import dev.tomasflopes.musicplayer.data.db.dao.AlbumDao
import dev.tomasflopes.musicplayer.data.db.dao.AlbumTrackDao
import dev.tomasflopes.musicplayer.data.db.dao.ArtistDao
import dev.tomasflopes.musicplayer.data.db.dao.ArtistImageDao
import dev.tomasflopes.musicplayer.data.db.dao.FolderDao
import dev.tomasflopes.musicplayer.data.db.dao.ListeningStatsDao
import dev.tomasflopes.musicplayer.data.db.dao.MixDao
import dev.tomasflopes.musicplayer.data.db.dao.PhoneOnlyReviewDao
import dev.tomasflopes.musicplayer.data.db.dao.PlayEventDao
import dev.tomasflopes.musicplayer.data.db.dao.PlaylistAddEventDao
import dev.tomasflopes.musicplayer.data.db.dao.PlaylistDao
import dev.tomasflopes.musicplayer.data.db.dao.PlaylistDismissedDao
import dev.tomasflopes.musicplayer.data.db.dao.SearchEventDao
import dev.tomasflopes.musicplayer.data.db.dao.SongArtistDao
import dev.tomasflopes.musicplayer.data.db.dao.SongDao
import dev.tomasflopes.musicplayer.data.db.dao.SongFeatureDao
import dev.tomasflopes.musicplayer.data.db.dao.SongScanDao
import dev.tomasflopes.musicplayer.data.db.dao.SoundProfileDao
import dev.tomasflopes.musicplayer.data.db.dao.StyleDao
import dev.tomasflopes.musicplayer.data.db.dao.SyncedFileDao
import dev.tomasflopes.musicplayer.data.db.entity.AlbumCoverEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumMissingTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackLookupEntity
import dev.tomasflopes.musicplayer.data.db.entity.AnalysisFailureEntity
import dev.tomasflopes.musicplayer.data.db.entity.ArtistEntity
import dev.tomasflopes.musicplayer.data.db.entity.ArtistImageLookupEntity
import dev.tomasflopes.musicplayer.data.db.entity.ArtistImageOverrideEntity
import dev.tomasflopes.musicplayer.data.db.entity.FolderEntity
import dev.tomasflopes.musicplayer.data.db.entity.MixEntity
import dev.tomasflopes.musicplayer.data.db.entity.MixSeedEntity
import dev.tomasflopes.musicplayer.data.db.entity.PhoneOnlyReviewEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlayEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistAddEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistDismissedEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistSongEntity
import dev.tomasflopes.musicplayer.data.db.entity.SearchEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.SongEntity
import dev.tomasflopes.musicplayer.data.db.entity.SongFeatureEntity
import dev.tomasflopes.musicplayer.data.db.entity.SongStyleEntity
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import dev.tomasflopes.musicplayer.data.db.entity.StyleEntity
import dev.tomasflopes.musicplayer.data.db.entity.SyncedFileEntity

@Database(
    version = 13,
    exportSchema = true,
    entities = [
        SongEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        FolderEntity::class,
        SongFeatureEntity::class,
        PlayEventEntity::class,
        SearchEventEntity::class,
        ArtistImageOverrideEntity::class,
        ArtistImageLookupEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        PlaylistAddEventEntity::class,
        PlaylistDismissedEntity::class,
        SoundProfileEntity::class,
        AnalysisFailureEntity::class,
        MixEntity::class,
        MixSeedEntity::class,
        SyncedFileEntity::class,
        PhoneOnlyReviewEntity::class,
        AlbumCoverEntity::class,
        AlbumTrackEntity::class,
        AlbumTrackLookupEntity::class,
        StyleEntity::class,
        SongStyleEntity::class,
        AlbumMissingTrackEntity::class,
    ],
)
@TypeConverters(Converters::class)
@Suppress("TooManyFunctions") // one accessor per DAO
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    abstract fun songScanDao(): SongScanDao

    abstract fun artistDao(): ArtistDao

    abstract fun albumDao(): AlbumDao

    abstract fun albumCoverDao(): AlbumCoverDao

    abstract fun albumTrackDao(): AlbumTrackDao

    abstract fun folderDao(): FolderDao

    abstract fun songFeatureDao(): SongFeatureDao

    abstract fun playEventDao(): PlayEventDao

    abstract fun searchEventDao(): SearchEventDao

    abstract fun artistImageDao(): ArtistImageDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun playlistAddEventDao(): PlaylistAddEventDao

    abstract fun playlistDismissedDao(): PlaylistDismissedDao

    abstract fun mixDao(): MixDao

    abstract fun songArtistDao(): SongArtistDao

    abstract fun listeningStatsDao(): ListeningStatsDao

    abstract fun soundProfileDao(): SoundProfileDao

    abstract fun styleDao(): StyleDao

    abstract fun syncedFileDao(): SyncedFileDao

    abstract fun phoneOnlyReviewDao(): PhoneOnlyReviewDao

    companion object {
        const val NAME = "music.db"
    }
}
