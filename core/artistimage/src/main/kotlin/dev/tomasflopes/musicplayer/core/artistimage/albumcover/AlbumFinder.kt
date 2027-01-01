package dev.tomasflopes.musicplayer.core.artistimage.albumcover

private const val SEARCH_LIMIT = 5

class AlbumFinder(
    private val client: DeezerAlbumClient,
    private val requests: AlbumCoverRequests,
    private val match: AlbumMatch,
) {
    private val byArtist = ArtistAlbums(client, requests, match)

    suspend fun find(
        artists: List<String>,
        title: String,
    ): DeezerAnswer<DeezerAlbumHit> {
        val query = "${artists.firstOrNull().orEmpty()} $title".trim()
        val search = requests.ask(DeezerAlbumParser::parse) { client.searchAlbums(query, SEARCH_LIMIT) }
        val missed = search is DeezerAnswer.Hits && match.best(search.hits, artists, title) == null
        val artist = artists.firstOrNull()
        return when (val answer = if (missed && artist != null) byArtist.of(artist) else search) {
            is DeezerAnswer.Hits -> DeezerAnswer.Hits(match.ranked(answer.hits, artists, title))
            is DeezerAnswer.NoHits -> answer
        }
    }
}
