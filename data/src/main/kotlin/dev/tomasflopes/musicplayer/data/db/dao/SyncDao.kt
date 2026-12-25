package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import dev.tomasflopes.musicplayer.data.db.entity.PhoneOnlyReviewEntity
import dev.tomasflopes.musicplayer.data.db.entity.SyncedFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncedFileDao {
    @Query("SELECT * FROM synced_file")
    suspend fun all(): List<SyncedFileEntity>

    @Upsert
    suspend fun upsert(rows: List<SyncedFileEntity>)

    @Query("DELETE FROM synced_file WHERE path IN (:paths)")
    suspend fun delete(paths: List<String>)

    @Query("SELECT * FROM synced_file WHERE downloaded = 1 AND date_applied = 0")
    suspend fun awaitingDate(): List<SyncedFileEntity>

    @Query("UPDATE synced_file SET date_applied = 1 WHERE path IN (:paths)")
    suspend fun markApplied(paths: List<String>)
}

@Dao
interface PhoneOnlyReviewDao {
    @Query("SELECT * FROM phone_only_review ORDER BY path")
    fun observe(): Flow<List<PhoneOnlyReviewEntity>>

    @Query("UPDATE phone_only_review SET state = 'PENDING' WHERE state = 'KEPT' AND path IN (:paths)")
    suspend fun reopen(paths: List<String>)

    @Query("SELECT * FROM phone_only_review WHERE state = :state")
    suspend fun inState(state: String): List<PhoneOnlyReviewEntity>

    @Query("DELETE FROM phone_only_review WHERE state = 'PENDING'")
    suspend fun clearPending()

    /** Keeps an existing row, so a kept path never turns pending. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(rows: List<PhoneOnlyReviewEntity>)

    @Upsert
    suspend fun upsert(rows: List<PhoneOnlyReviewEntity>)

    @Query("DELETE FROM phone_only_review WHERE path IN (:paths)")
    suspend fun delete(paths: List<String>)
}
