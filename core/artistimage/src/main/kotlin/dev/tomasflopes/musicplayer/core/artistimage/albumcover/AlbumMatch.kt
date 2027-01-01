package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher

private val BRACKETED = Regex("""\([^()]*\)|\[[^\[\]]*]|\{[^{}]*\}""")

class AlbumMatch(
    private val matcher: ArtistNameMatcher,
) {
    fun best(
        hits: List<DeezerAlbumHit>,
        album: CoverlessAlbum,
    ): DeezerAlbumHit? {
        val byArtist = hits.filter { hit -> album.artists.any { sameArtist(it, hit.artist) } }
        return byArtist.firstOrNull { matcher.matches(album.title, it.title) }
            ?: byArtist.firstOrNull { matcher.matches(unbracketed(album.title), unbracketed(it.title)) }
    }

    private fun sameArtist(
        name: String,
        candidate: String,
    ): Boolean = matcher.matches(name, candidate) || matcher.matches(joined(name), joined(candidate))

    private fun joined(name: String): String = name.replace(" ", "")

    private fun unbracketed(title: String): String = title.replace(BRACKETED, " ")
}
