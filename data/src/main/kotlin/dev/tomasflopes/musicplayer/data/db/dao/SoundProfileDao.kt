package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.data.db.entity.AnalysisFailureEntity
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import kotlinx.coroutines.flow.Flow

data class ImportTargetRow(
    val id: Long,
    val path: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "in_library") val inLibrary: Boolean,
)

data class AnalysisSummaryRow(
    val profiled: Int,
    val queued: Int,
)

data class QueuedSongRow(
    val id: Long,
    @ColumnInfo(name = "media_store_id") val mediaStoreId: Long,
    @ColumnInfo(name = "volume_name") val volumeName: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    val attempts: Int,
)

data class AnalysisProgressRow(
    val profiled: Int,
    val waiting: Int,
    @ColumnInfo(name = "gave_up") val gaveUp: Int,
)

class ImportedProfileRow(
    @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "media_store_id") val mediaStoreId: Long,
    @ColumnInfo(name = "volume_name") val volumeName: String,
    val features: ByteArray,
)

class SoundHeadRow(
    @ColumnInfo(name = "song_id") val songId: Long,
    val head: ByteArray,
)

data class SoundStamp(
    val profiles: Int,
    @ColumnInfo(name = "latest") val latestAnalysedAt: Long,
)

data class CoverageRow(
    val versions: String,
    val songs: Int,
)

private const val HEAD_BYTES = SoundProfile.FIXED_SIZE * 4

private const val QUEUE_FROM =
    "FROM song " +
        "LEFT JOIN sound_profile ON sound_profile.song_id = song.id " +
        "AND sound_profile.profiler_version = :profilerVersion AND sound_profile.file_size = song.file_size " +
        "LEFT JOIN analysis_failure ON analysis_failure.song_id = song.id " +
        "AND analysis_failure.profiler_version = :profilerVersion "

private const val WAITS_FOR_MAC =
    "EXISTS (SELECT 1 FROM sound_profile AS old WHERE old.song_id = song.id AND old.file_size = song.file_size " +
        "AND old.source = 'mac' AND length(old.features) >= $HEAD_BYTES " +
        "AND old.profiler_version >= :waitFrom AND old.profiler_version < :profilerVersion)"

private const val NOT_COVERED = "sound_profile.song_id IS NULL AND NOT $WAITS_FOR_MAC"

private const val HAS_OLDER =
    "EXISTS (SELECT 1 FROM sound_profile AS older WHERE older.song_id = song.id " +
        "AND older.file_size = song.file_size AND older.profiler_version < :profilerVersion)"

@Dao
interface SoundProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: SoundProfileEntity)

    @Query("SELECT id, path, file_size, in_library FROM song")
    suspend fun importTargets(): List<ImportTargetRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN sound_profile.song_id IS NULL THEN 0 ELSE 1 END), 0) AS profiled, " +
            "COALESCE(SUM(CASE WHEN sound_profile.song_id IS NULL THEN 1 ELSE 0 END), 0) AS queued " +
            "FROM song LEFT JOIN sound_profile ON sound_profile.song_id = song.id " +
            "AND sound_profile.profiler_version = :profilerVersion AND sound_profile.file_size = song.file_size " +
            "WHERE song.in_library = 1",
    )
    fun observeSummary(profilerVersion: Int): Flow<AnalysisSummaryRow>

    @Query(
        "SELECT song.id, song.media_store_id, song.volume_name, song.file_size, " +
            "COALESCE(analysis_failure.attempts, 0) AS attempts " + QUEUE_FROM +
            "WHERE song.in_library = 1 AND $NOT_COVERED " +
            "AND COALESCE(analysis_failure.attempts, 0) < :maxAttempts AND song.id NOT IN (:skip) " +
            "ORDER BY $HAS_OLDER, song.date_added DESC, song.id LIMIT :limit",
    )
    suspend fun nextQueued(
        profilerVersion: Int,
        waitFrom: Int,
        maxAttempts: Int,
        skip: List<Long>,
        limit: Int,
    ): List<QueuedSongRow>

    @Query(
        "SELECT COUNT(*) " + QUEUE_FROM +
            "WHERE song.in_library = 1 AND $NOT_COVERED " +
            "AND COALESCE(analysis_failure.attempts, 0) < :maxAttempts",
    )
    suspend fun countWaiting(
        profilerVersion: Int,
        waitFrom: Int,
        maxAttempts: Int,
    ): Int

    @Query(
        "SELECT " +
            "COALESCE(SUM(CASE WHEN $NOT_COVERED THEN 0 ELSE 1 END), 0) AS profiled, " +
            "COALESCE(SUM(CASE WHEN $NOT_COVERED " +
            "AND COALESCE(analysis_failure.attempts, 0) < :maxAttempts THEN 1 ELSE 0 END), 0) AS waiting, " +
            "COALESCE(SUM(CASE WHEN $NOT_COVERED " +
            "AND COALESCE(analysis_failure.attempts, 0) >= :maxAttempts THEN 1 ELSE 0 END), 0) AS gave_up " +
            QUEUE_FROM + "WHERE song.in_library = 1",
    )
    fun observeProgress(
        profilerVersion: Int,
        waitFrom: Int,
        maxAttempts: Int,
    ): Flow<AnalysisProgressRow>

    @Query("SELECT attempts FROM analysis_failure WHERE song_id = :songId AND profiler_version = :profilerVersion")
    suspend fun failedAttempts(
        songId: Long,
        profilerVersion: Int,
    ): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFailure(failure: AnalysisFailureEntity)

    @Query("DELETE FROM analysis_failure WHERE song_id = :songId")
    suspend fun deleteFailures(songId: Long)

    @Query(
        "SELECT sound_profile.song_id, song.media_store_id, song.volume_name, sound_profile.features " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.in_library = 1 AND sound_profile.source = 'mac' " +
            "AND sound_profile.profiler_version = :profilerVersion AND sound_profile.file_size = song.file_size " +
            "ORDER BY RANDOM() LIMIT :limit",
    )
    suspend fun importedSample(
        profilerVersion: Int,
        limit: Int,
    ): List<ImportedProfileRow>

    @Query(
        "SELECT sound_profile.song_id AS song_id, substr(sound_profile.features, 1, $HEAD_BYTES) AS head " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.in_library = 1 AND sound_profile.profiler_version = :profilerVersion " +
            "AND sound_profile.file_size = song.file_size AND length(sound_profile.features) >= $HEAD_BYTES " +
            "ORDER BY sound_profile.song_id",
    )
    suspend fun soundHeads(profilerVersion: Int): List<SoundHeadRow>

    @Query(
        "SELECT COUNT(*) AS profiles, COALESCE(MAX(sound_profile.analysed_at), 0) AS latest " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.in_library = 1 AND sound_profile.profiler_version = :profilerVersion " +
            "AND sound_profile.file_size = song.file_size AND length(sound_profile.features) >= $HEAD_BYTES",
    )
    suspend fun soundStamp(profilerVersion: Int): SoundStamp

    @Query(
        "SELECT substr(sound_profile.features, 1, $HEAD_BYTES) " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.id = :songId AND song.in_library = 1 AND sound_profile.profiler_version = :profilerVersion " +
            "AND sound_profile.file_size = song.file_size AND length(sound_profile.features) >= $HEAD_BYTES",
    )
    suspend fun soundHead(
        songId: Long,
        profilerVersion: Int,
    ): ByteArray?

    @Query(
        "SELECT sound_profile.features " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.id = :songId AND song.in_library = 1 AND sound_profile.profiler_version = :profilerVersion " +
            "AND sound_profile.file_size = song.file_size AND length(sound_profile.features) >= $HEAD_BYTES",
    )
    suspend fun soundBlob(
        songId: Long,
        profilerVersion: Int,
    ): ByteArray?

    @Query(
        "SELECT versions, COUNT(*) AS songs FROM (" +
            "SELECT group_concat(sound_profile.profiler_version) AS versions " +
            "FROM sound_profile JOIN song ON song.id = sound_profile.song_id " +
            "WHERE song.in_library = 1 AND sound_profile.profiler_version IN (:versions) " +
            "AND sound_profile.file_size = song.file_size AND length(sound_profile.features) >= $HEAD_BYTES " +
            "GROUP BY sound_profile.song_id) GROUP BY versions",
    )
    suspend fun coverage(versions: List<Int>): List<CoverageRow>

    @Query("SELECT COUNT(*) FROM song WHERE in_library = 1")
    suspend fun librarySize(): Int

    @Query(
        "DELETE FROM sound_profile WHERE profiler_version < :version AND song_id IN (" +
            "SELECT newer.song_id FROM sound_profile AS newer JOIN song ON song.id = newer.song_id " +
            "WHERE newer.profiler_version = :version AND newer.file_size = song.file_size " +
            "AND length(newer.features) >= $HEAD_BYTES)",
    )
    suspend fun deleteProfilesOlderThan(version: Int): Int
}
