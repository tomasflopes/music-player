package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaylistAddEvent
import dev.tomasflopes.musicplayer.core.model.log.SearchEvent
import kotlinx.coroutines.flow.Flow

interface PlayHistoryWriter {
    suspend fun append(event: PlayEvent)
}

interface PlayHistoryReader {
    fun observeRecent(limit: Int): Flow<List<PlayEvent>>

    fun observeCount(): Flow<Int>
}

interface PlayEventSource {
    fun observeSince(sinceEpochMs: Long): Flow<List<PlayEvent>>
}

fun interface LastPlayedMixSource {
    suspend fun mixIdsByLastPlayed(): List<Long>
}

fun interface HeardSongSource {
    fun observeHeardIds(): Flow<Set<SongId>>
}

fun interface PlayedSinceSource {
    fun observePlayedIdsSince(sinceEpochMs: Long): Flow<Set<SongId>>
}

interface SearchHistoryWriter {
    suspend fun append(event: SearchEvent)
}

fun interface PlaylistAddSource {
    fun observeSince(sinceEpochMs: Long): Flow<List<PlaylistAddEvent>>
}

fun interface SearchEventSource {
    fun observeSince(sinceEpochMs: Long): Flow<List<SearchEvent>>
}

fun interface SongArtistSource {
    suspend fun artistsOf(songs: Collection<SongId>): Map<SongId, SongArtists>
}
