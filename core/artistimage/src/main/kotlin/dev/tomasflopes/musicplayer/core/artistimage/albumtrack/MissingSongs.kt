package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

private const val FEW_SONGS = 4

data class KnownAlbum(
    val id: AlbumId,
    val songs: List<AlbumSong>,
    val signature: String,
    val matched: Int,
    val unmatched: List<MissingTrack>,
)

data class LibrarySong(
    val album: AlbumId?,
    val title: String,
    val artists: List<String>,
)

interface MissingSongStore {
    fun observeKnown(album: AlbumId?): Flow<List<KnownAlbum>>

    suspend fun songsBy(artistKeys: Set<String>): List<LibrarySong>

    suspend fun setHidden(
        album: AlbumId,
        trackId: Long,
        hidden: Boolean,
    )
}

class MissingSongs(
    private val store: MissingSongStore,
    private val keysOf: (String) -> Set<String>,
    private val titles: TrackMatch,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    fun observe(album: AlbumId): Flow<List<MissingTrack>> = observeEach(album).map { it[album].orEmpty() }

    fun observeCounts(): Flow<Map<AlbumId, Int>> =
        observeEach(null)
            .map { albums ->
                albums.mapValues { (_, tracks) -> tracks.count { !it.hidden } }.filterValues { it > 0 }
            }.distinctUntilChanged()

    suspend fun setHidden(
        album: AlbumId,
        trackId: Long,
        hidden: Boolean,
    ) = store.setHidden(album, trackId, hidden)

    private fun observeEach(album: AlbumId?): Flow<Map<AlbumId, List<MissingTrack>>> =
        store
            .observeKnown(album)
            .map { known -> missingOf(known.filter { it.signature == trackSignature(it.songs) }) }
            .distinctUntilChanged()
            .flowOn(dispatcher)

    private suspend fun missingOf(albums: List<KnownAlbum>): Map<AlbumId, List<MissingTrack>> {
        if (albums.isEmpty()) return emptyMap()
        val wanted = albums.flatMap { album -> album.unmatched.flatMap { keysOf(it.artist) } }.toSet()
        val byArtist = mutableMapOf<String, MutableList<LibrarySong>>()
        store.songsBy(wanted).forEach { song ->
            song.artists
                .flatMap(keysOf)
                .distinct()
                .forEach { byArtist.getOrPut(it) { mutableListOf() }.add(song) }
        }
        return albums.associate { album ->
            val missing =
                album.unmatched.filterNot { track ->
                    keysOf(track.artist).any { key ->
                        byArtist[key].orEmpty().any {
                            it.album != album.id && titles.sameTitle(it.title, track.title)
                        }
                    }
                }
            val total = album.matched + album.unmatched.size
            val singles = album.songs.size < FEW_SONGS && missing.size * 2 > total
            album.id to if (singles) emptyList() else missing
        }
    }
}
