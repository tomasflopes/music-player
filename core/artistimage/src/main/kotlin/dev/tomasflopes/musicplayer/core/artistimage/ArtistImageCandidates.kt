package dev.tomasflopes.musicplayer.core.artistimage

data class ArtistImageCandidate(
    val name: String,
    val pictureUrl: String,
)

sealed interface CandidateResult {
    data object Disabled : CandidateResult

    data object Unavailable : CandidateResult

    data class Found(
        val candidates: List<ArtistImageCandidate>,
    ) : CandidateResult
}

class ArtistImageCandidates(
    private val client: DeezerClient,
    private val policy: OnlinePolicy,
) {
    suspend fun find(name: String): CandidateResult =
        if (name.isBlank() || !policy.allowed()) CandidateResult.Disabled else search(name)

    private suspend fun search(name: String): CandidateResult =
        when (val parsed = client.searchArtists(name, LIMIT)?.let(DeezerParser::parse)) {
            null, DeezerParse.Failed -> CandidateResult.Unavailable
            is DeezerParse.Hits ->
                CandidateResult.Found(
                    parsed.hits
                        .distinctBy { it.pictureUrl }
                        .take(LIMIT)
                        .map { ArtistImageCandidate(it.name, it.pictureUrl) },
                )
        }

    companion object {
        const val LIMIT = 5
    }
}
