package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistAddEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistAddEventDao {
    @Insert
    suspend fun insertAll(events: List<PlaylistAddEventEntity>)

    @Query("SELECT * FROM playlist_add_event WHERE at >= :since ORDER BY at, id")
    fun observeSince(since: Long): Flow<List<PlaylistAddEventEntity>>

    @Query("SELECT COUNT(*) FROM playlist_add_event")
    suspend fun count(): Int
}
