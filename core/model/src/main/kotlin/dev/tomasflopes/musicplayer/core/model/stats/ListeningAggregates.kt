package dev.tomasflopes.musicplayer.core.model.stats

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent

data class TimeRange(
    val startEpochMs: Long,
    val endEpochMs: Long,
) {
    init {
        require(endEpochMs > startEpochMs) { "a range must not be empty: $startEpochMs..$endEpochMs" }
    }

    operator fun contains(atEpochMs: Long): Boolean = atEpochMs >= startEpochMs && atEpochMs < endEpochMs
}

data class SongPlays(
    val songId: SongId,
    val plays: Int,
)

data class ArtistPlays(
    val artistId: ArtistId,
    val plays: Int,
)

data class AlbumPlays(
    val albumId: AlbumId,
    val plays: Int,
)

data class ArtistNewSongs(
    val artistId: ArtistId,
    val songs: Int,
)

data class FirstPlay(
    val songId: SongId,
    val firstPlayedAtEpochMs: Long,
)

data class TimeBucketPlays(
    val bucketStartEpochMs: Long,
    val plays: Int,
)

data class TimeBucketListened(
    val bucketStartEpochMs: Long,
    val listenedMs: Long,
)

interface ListeningAggregates {
    suspend fun songPlays(
        range: TimeRange,
        limit: Int,
    ): List<SongPlays>

    suspend fun artistSongPlays(
        range: TimeRange,
        artistId: ArtistId,
        limit: Int,
    ): List<SongPlays>

    suspend fun artistPlays(
        range: TimeRange,
        limit: Int,
    ): List<ArtistPlays>

    suspend fun albumPlays(
        range: TimeRange,
        limit: Int,
    ): List<AlbumPlays>

    suspend fun listenedMs(range: TimeRange): Long

    suspend fun listenedPerBucket(range: TimeRange): List<TimeBucketListened>

    suspend fun firstPlays(
        range: TimeRange,
        limit: Int,
    ): List<FirstPlay>

    suspend fun firstPlayCount(range: TimeRange): Int

    suspend fun firstPlayArtists(
        range: TimeRange,
        limit: Int,
    ): List<ArtistNewSongs>

    suspend fun playsPerBucket(range: TimeRange): List<TimeBucketPlays>

    suspend fun playsInOrder(range: TimeRange): List<PlayEvent>

    suspend fun earliestPlayAt(): Long?

    companion object {
        const val ALL: Int = Int.MAX_VALUE

        const val MIN_NEW_SONGS: Int = 2

        const val BUCKET_MS: Long = 15L * 60 * 1000
    }
}
