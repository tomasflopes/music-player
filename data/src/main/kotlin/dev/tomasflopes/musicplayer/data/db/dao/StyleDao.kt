package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.tomasflopes.musicplayer.data.db.entity.SongStyleEntity
import dev.tomasflopes.musicplayer.data.db.entity.StyleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StyleDao {
    @Query("SELECT * FROM style ORDER BY id")
    fun observeStyles(): Flow<List<StyleEntity>>

    @Query("SELECT * FROM song_style")
    fun observeSongStyles(): Flow<List<SongStyleEntity>>

    @Query("DELETE FROM style")
    suspend fun clearStyles()

    @Query("DELETE FROM song_style")
    suspend fun clearSongStyles()

    @Insert
    suspend fun insertStyles(styles: List<StyleEntity>)

    @Insert
    suspend fun insertSongStyles(songs: List<SongStyleEntity>)
}
