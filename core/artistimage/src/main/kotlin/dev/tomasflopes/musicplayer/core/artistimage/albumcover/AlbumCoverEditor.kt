package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageCandidate
import dev.tomasflopes.musicplayer.core.artistimage.CandidateResult
import dev.tomasflopes.musicplayer.core.artistimage.OnlinePolicy
import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.model.AlbumId

private const val CANDIDATES = 5

class AlbumCoverRequests(
    private val policy: OnlinePolicy,
    private val pacer: RequestPacer,
) {
    suspend fun mayRequest(): Boolean {
        if (!policy.allowed()) return false
        pacer.awaitTurn()
        return policy.allowed()
    }

    suspend fun <T> ask(
        parse: (String) -> DeezerAnswer<T>,
        send: suspend () -> String?,
    ): DeezerAnswer<T> = if (mayRequest()) send()?.let(parse) ?: DeezerAnswer.Failed else DeezerAnswer.NotAllowed
}

class AlbumCoverCandidates(
    private val client: DeezerAlbumClient,
    private val requests: AlbumCoverRequests,
    private val match: AlbumMatch,
) {
    suspend fun find(
        artist: String,
        title: String,
    ): CandidateResult {
        val search =
            requests.ask(DeezerAlbumParser::parse) { client.searchAlbums("$artist $title".trim(), CANDIDATES) }
        return when (search) {
            is DeezerAnswer.Hits -> CandidateResult.Found(candidates(search.hits, artist, title))
            DeezerAnswer.NotAllowed -> CandidateResult.Disabled
            DeezerAnswer.Failed, DeezerAnswer.QuotaExceeded -> CandidateResult.Unavailable
        }
    }

    private suspend fun candidates(
        searched: List<DeezerAlbumHit>,
        artist: String,
        title: String,
    ): List<ArtistImageCandidate> {
        val artists = listOf(artist)
        val answer = if (artist.isBlank()) null else ArtistAlbums(client, requests, match).of(artist)
        val listed = (answer as? DeezerAnswer.Hits)?.hits.orEmpty()
        return (searched + match.ranked(listed, artists, title))
            .distinctBy { it.coverUrl }
            .sortedByDescending { match.exact(it, artists, title) }
            .take(CANDIDATES)
            .map { ArtistImageCandidate("${it.title}\n${it.artist}", it.coverUrl) }
    }
}

class AlbumCoverEditor(
    private val store: AlbumCoverStore,
    private val files: AlbumCoverFiles,
    private val images: ImageDownloader,
    private val requests: AlbumCoverRequests,
    private val time: TimeSource,
    private val scheduler: AlbumCoverScheduler,
) {
    suspend fun useOnline(
        id: AlbumId,
        url: String,
    ) {
        if (requests.mayRequest()) images.download(url)?.let { useImage(id, it) }
    }

    suspend fun useImage(
        id: AlbumId,
        bytes: ByteArray,
    ) {
        val fileName = files.save(bytes, AlbumCoverKind.CHOSEN) ?: return
        replace(id, AlbumCover(AlbumCoverKind.CHOSEN, fileName, time.nowMs()))
    }

    suspend fun useNone(id: AlbumId) = replace(id, AlbumCover(AlbumCoverKind.HIDDEN, null, time.nowMs()))

    suspend fun useAutomatic(id: AlbumId) {
        val old = store.get(id)
        store.remove(id)
        delete(old)
        scheduler.request()
    }

    private suspend fun replace(
        id: AlbumId,
        cover: AlbumCover,
    ) {
        val old = store.get(id)
        store.put(id, cover)
        delete(old)
    }

    private fun delete(cover: AlbumCover?) {
        cover?.fileName?.let { files.delete(cover.kind, it) }
    }
}
