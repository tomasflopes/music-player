package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import dev.tomasflopes.musicplayer.data.db.entity.PlayEventEntity

data class IdPlays(
    val id: Long,
    val plays: Int,
)

data class FirstPlayRow(
    @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "first_at") val firstAt: Long,
)

data class ArtistSongsRow(
    val id: Long,
    val songs: Int,
)

data class BucketRow(
    @ColumnInfo(name = "bucket_start") val bucketStart: Long,
    val plays: Int,
)

data class ListenedBucketRow(
    @ColumnInfo(name = "bucket_start") val bucketStart: Long,
    val listened: Long,
)

private const val COUNTED_PLAY = """
    (listened_ms >= :minListenedMs OR (song_duration_ms < :minListenedMs AND (ended_by = 'completed'
        OR (song_duration_ms > 0 AND CAST(listened_ms AS REAL) / song_duration_ms > :completedFraction))))
"""

@Dao
interface ListeningStatsDao {
    @Query(
        """
        SELECT song_id AS id, COUNT(*) AS plays FROM play_event
        WHERE started_at >= :from AND started_at < :to AND $COUNTED_PLAY
        GROUP BY song_id ORDER BY plays DESC, song_id ASC LIMIT :limit
        """,
    )
    suspend fun songPlays(
        from: Long,
        to: Long,
        limit: Int,
        minListenedMs: Long,
        completedFraction: Double,
    ): List<IdPlays>

    @Query(
        """
        SELECT s.artist_id AS id, COUNT(*) AS plays FROM play_event p JOIN song s ON s.id = p.song_id
        WHERE p.started_at >= :from AND p.started_at < :to AND $COUNTED_PLAY
        GROUP BY s.artist_id ORDER BY plays DESC, s.artist_id ASC LIMIT :limit
        """,
    )
    suspend fun artistPlays(
        from: Long,
        to: Long,
        limit: Int,
        minListenedMs: Long,
        completedFraction: Double,
    ): List<IdPlays>

    @Query(
        """
        SELECT s.album_id AS id, COUNT(*) AS plays FROM play_event p JOIN song s ON s.id = p.song_id
        WHERE p.started_at >= :from AND p.started_at < :to AND s.album_id IS NOT NULL AND $COUNTED_PLAY
        GROUP BY s.album_id ORDER BY plays DESC, s.album_id ASC LIMIT :limit
        """,
    )
    suspend fun albumPlays(
        from: Long,
        to: Long,
        limit: Int,
        minListenedMs: Long,
        completedFraction: Double,
    ): List<IdPlays>

    @Query(
        """
        SELECT p.song_id AS id, COUNT(*) AS plays FROM play_event p JOIN song s ON s.id = p.song_id
        WHERE p.started_at >= :from AND p.started_at < :to AND s.artist_id = :artistId AND $COUNTED_PLAY
        GROUP BY p.song_id ORDER BY plays DESC, p.song_id ASC LIMIT :limit
        """,
    )
    suspend fun artistSongPlays(
        from: Long,
        to: Long,
        artistId: Long,
        limit: Int,
        minListenedMs: Long,
        completedFraction: Double,
    ): List<IdPlays>

    @Query(
        """
        SELECT (started_at / :bucketMs) * :bucketMs AS bucket_start,
               SUM(MIN(listened_ms, song_duration_ms)) AS listened FROM play_event
        WHERE started_at >= :from AND started_at < :to
          AND listened_ms > 0 AND song_duration_ms > 0 AND song_duration_ms <= :maxSongMs
        GROUP BY started_at / :bucketMs ORDER BY bucket_start ASC
        """,
    )
    suspend fun listenedPerBucket(
        from: Long,
        to: Long,
        bucketMs: Long,
        maxSongMs: Long,
    ): List<ListenedBucketRow>

    @Query(
        """
        SELECT COALESCE(SUM(MIN(listened_ms, song_duration_ms)), 0) FROM play_event
        WHERE started_at >= :from AND started_at < :to
          AND listened_ms > 0 AND song_duration_ms > 0 AND song_duration_ms <= :maxSongMs
        """,
    )
    suspend fun listenedMs(
        from: Long,
        to: Long,
        maxSongMs: Long,
    ): Long

    @Query(
        """
        SELECT song_id, MIN(started_at) AS first_at FROM play_event
        GROUP BY song_id HAVING MIN(started_at) >= :from AND MIN(started_at) < :to
        ORDER BY first_at ASC, song_id ASC LIMIT :limit
        """,
    )
    suspend fun firstPlays(
        from: Long,
        to: Long,
        limit: Int,
    ): List<FirstPlayRow>

    @Query(
        """
        SELECT COUNT(*) FROM (
          SELECT song_id FROM play_event
          GROUP BY song_id HAVING MIN(started_at) >= :from AND MIN(started_at) < :to
        )
        """,
    )
    suspend fun firstPlayCount(
        from: Long,
        to: Long,
    ): Int

    @Query(
        """
        SELECT s.artist_id AS id, COUNT(*) AS songs FROM (
          SELECT song_id FROM play_event
          GROUP BY song_id HAVING MIN(started_at) >= :from AND MIN(started_at) < :to
        ) f JOIN song s ON s.id = f.song_id JOIN artist a ON a.id = s.artist_id
        LEFT JOIN (
          SELECT s2.artist_id AS artist_id, COUNT(*) AS plays FROM play_event p JOIN song s2 ON s2.id = p.song_id
          WHERE p.started_at >= :from AND p.started_at < :to AND $COUNTED_PLAY
          GROUP BY s2.artist_id
        ) r ON r.artist_id = s.artist_id
        GROUP BY s.artist_id HAVING COUNT(*) >= :minSongs
        ORDER BY songs DESC, COALESCE(r.plays, 0) DESC, a.sort_name COLLATE NOCASE ASC, s.artist_id ASC LIMIT :limit
        """,
    )
    suspend fun firstPlayArtists(
        from: Long,
        to: Long,
        limit: Int,
        minSongs: Int,
        minListenedMs: Long,
        completedFraction: Double,
    ): List<ArtistSongsRow>

    @Query(
        """
        SELECT (started_at / :bucketMs) * :bucketMs AS bucket_start, COUNT(*) AS plays FROM play_event
        WHERE started_at >= :from AND started_at < :to
        GROUP BY started_at / :bucketMs ORDER BY bucket_start ASC
        """,
    )
    suspend fun playsPerBucket(
        from: Long,
        to: Long,
        bucketMs: Long,
    ): List<BucketRow>

    @Query("SELECT * FROM play_event WHERE started_at >= :from AND started_at < :to ORDER BY started_at, id")
    suspend fun rowsInOrder(
        from: Long,
        to: Long,
    ): List<PlayEventEntity>

    @Query("SELECT MIN(started_at) FROM play_event")
    suspend fun earliestPlayAt(): Long?
}
