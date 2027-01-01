package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val ARTIST_HITS = 5
private const val SAME_NAME_ARTISTS = 3
private const val ALBUMS_PER_ARTIST = 100

class ArtistAlbums(
    private val client: DeezerAlbumClient,
    private val requests: AlbumCoverRequests,
    private val match: AlbumMatch,
) {
    private val lock = Mutex()
    private val known = mutableMapOf<String, List<DeezerAlbumHit>>()

    suspend fun of(artist: String): DeezerAnswer<DeezerAlbumHit> =
        lock.withLock {
            known[artist]?.let { DeezerAnswer.Hits(it) }
                ?: look(artist).also { if (it is DeezerAnswer.Hits) known[artist] = it.hits }
        }

    private suspend fun look(artist: String): DeezerAnswer<DeezerAlbumHit> {
        val found =
            requests.ask(DeezerAlbumParser::parseArtists) { client.searchArtists(artist, ARTIST_HITS) }
        return when (found) {
            is DeezerAnswer.Hits -> albumsOf(artist, found.hits)
            is DeezerAnswer.NoHits -> found
        }
    }

    private suspend fun albumsOf(
        artist: String,
        hits: List<DeezerArtist>,
    ): DeezerAnswer<DeezerAlbumHit> {
        val sameName = hits.filter { match.sameArtist(artist, it.name) }.take(SAME_NAME_ARTISTS)
        val renamed = sameName.isEmpty()
        val albums = mutableListOf<DeezerAlbumHit>()
        for (found in sameName.ifEmpty { hits.take(1) }) {
            val answer =
                requests.ask({ DeezerAlbumParser.parseArtistAlbums(it, found.name, renamed) }) {
                    client.artistAlbums(found.id, ALBUMS_PER_ARTIST)
                }
            when (answer) {
                is DeezerAnswer.Hits -> albums += answer.hits
                is DeezerAnswer.NoHits -> return answer
            }
        }
        return DeezerAnswer.Hits(albums)
    }
}
