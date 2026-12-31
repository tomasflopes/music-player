package dev.tomasflopes.musicplayer.data.db

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.tomasflopes.musicplayer.core.analysis.ProfilerVersions
import dev.tomasflopes.musicplayer.data.analysis.MacWait
import dev.tomasflopes.musicplayer.data.analysis.ProfileRolloutStore
import dev.tomasflopes.musicplayer.data.analysis.RoomProfileRollout
import dev.tomasflopes.musicplayer.data.db.entity.AlbumEntity
import dev.tomasflopes.musicplayer.data.db.entity.ArtistEntity
import dev.tomasflopes.musicplayer.data.db.entity.SongEntity
import java.io.File
import java.util.UUID

internal fun inMemoryDatabase(): MusicDatabase =
    Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MusicDatabase::class.java)
        .allowMainThreadQueries()
        .build()

internal suspend fun MusicDatabase.artist(name: String): Long =
    artistDao().insert(ArtistEntity(name = name, sortName = name))

internal suspend fun MusicDatabase.album(
    title: String,
    albumArtist: String,
): Long = albumDao().insert(AlbumEntity(title = title, albumArtist = albumArtist, sortTitle = title))

internal fun songEntity(
    fileName: String,
    artistId: Long,
    albumId: Long? = null,
    disc: Int? = null,
    track: Int? = null,
    dateAdded: Long = 0,
    inLibrary: Boolean = true,
    folderPath: String = "Music/Album",
) = SongEntity(
    mediaStoreId = fileName.hashCode().toLong(),
    volumeName = "external_primary",
    path = "$folderPath/$fileName",
    fileName = fileName,
    folderPath = folderPath,
    title = fileName.substringBeforeLast('.'),
    sortTitle = fileName.substringBeforeLast('.').lowercase(),
    artistId = artistId,
    albumId = albumId,
    albumArtist = null,
    trackNumber = track,
    discNumber = disc,
    durationMs = 1_000,
    fileSize = 100,
    fileModified = 0,
    dateAdded = dateAdded,
    hasCover = false,
    tagVersion = "ID3V2_4",
    inLibrary = inLibrary,
)

internal fun rolloutStore(): ProfileRolloutStore {
    val dir = ApplicationProvider.getApplicationContext<Context>().cacheDir
    return ProfileRolloutStore(
        PreferenceDataStoreFactory.create { File(dir, "rollout-${UUID.randomUUID()}.preferences_pb") },
    )
}

internal fun rollout(
    db: MusicDatabase,
    vararg readable: Int = intArrayOf(1),
    store: ProfileRolloutStore = rolloutStore(),
): RoomProfileRollout = RoomProfileRollout(db, ProfilerVersions(readable.toSet(), readable.max()), store)

internal fun macWait(
    db: MusicDatabase,
    vararg readable: Int = intArrayOf(1),
    store: ProfileRolloutStore = rolloutStore(),
): MacWait = MacWait(rollout(db, *readable, store = store), store)
