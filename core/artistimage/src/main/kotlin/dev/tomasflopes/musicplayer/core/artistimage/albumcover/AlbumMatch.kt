package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher

private val BRACKETED = Regex("""\([^()]*\)|\[[^\[\]]*]|\{[^{}]*\}""")
private val PART_MARK = Regex("[ivx]{1,5}|\\p{L}")
private const val TYPO_MIN_LETTERS = 8

private enum class TitleMatch { EXACT, UNBRACKETED, UNSPACED, ONE_TYPO }

class AlbumMatch(
    private val matcher: ArtistNameMatcher,
    private val forms: (String) -> Set<String>,
) {
    fun best(
        hits: List<DeezerAlbumHit>,
        artists: List<String>,
        title: String,
    ): DeezerAlbumHit? = ranked(hits, artists, title).firstOrNull()

    fun ranked(
        hits: List<DeezerAlbumHit>,
        artists: List<String>,
        title: String,
    ): List<DeezerAlbumHit> =
        hits
            .mapNotNull { hit -> rank(hit, artists, title)?.let { hit to it } }
            .sortedBy { it.second }
            .map { it.first }

    fun exact(
        hit: DeezerAlbumHit,
        artists: List<String>,
        title: String,
    ): Boolean = rank(hit, artists, title) == TitleMatch.EXACT

    fun sameArtist(
        name: String,
        candidate: String,
    ): Boolean = matcher.matches(name, candidate) || matcher.matches(name.joined(), candidate.joined())

    private fun rank(
        hit: DeezerAlbumHit,
        artists: List<String>,
        title: String,
    ): TitleMatch? =
        when {
            !hit.renamed && artists.none { sameArtist(it, hit.artist) } -> null
            matcher.matches(title, hit.title) -> TitleMatch.EXACT
            hit.renamed -> null
            matcher.matches(unbracketed(title), unbracketed(hit.title)) -> TitleMatch.UNBRACKETED
            else -> looseRank(looseForms(title), looseForms(hit.title))
        }

    private fun looseRank(
        ours: Set<String>,
        theirs: Set<String>,
    ): TitleMatch? =
        when {
            ours.any { a -> theirs.any { b -> a.joined() == b.joined() } } -> TitleMatch.UNSPACED
            ours.any { a ->
                theirs.any { b -> sameParts(a, b) && oneTypoApart(a.joined(), b.joined()) }
            } -> TitleMatch.ONE_TYPO
            else -> null
        }

    private fun looseForms(title: String): Set<String> = forms(title.replace('$', 's'))

    private fun unbracketed(title: String): String = title.unbracketed()
}

internal fun String.unbracketed(): String = replace(BRACKETED, " ")

internal fun String.joined(): String = replace(" ", "")

internal fun sameParts(
    first: String,
    second: String,
): Boolean = partMarks(first) == partMarks(second)

private fun partMarks(form: String): List<String> = form.split(' ').filter(PART_MARK::matches)

internal fun oneTypoApart(
    first: String,
    second: String,
): Boolean {
    val (short, long) = listOf(first, second).sortedBy { it.length }
    return short.count(Char::isLetter) >= TYPO_MIN_LETTERS &&
        short.filter(Char::isDigit) == long.filter(Char::isDigit) &&
        when (long.length - short.length) {
            0 -> oneChangeOrSwap(short, long)
            1 -> short.commonPrefixWith(long).length.let { short.substring(it) == long.substring(it + 1) }
            else -> false
        }
}

private fun oneChangeOrSwap(
    first: String,
    second: String,
): Boolean {
    val differ = first.indices.filter { first[it] != second[it] }
    return differ.size == 1 ||
        differ.size == 2 &&
        differ[1] == differ[0] + 1 &&
        first[differ[0]] == second[differ[1]] &&
        first[differ[1]] == second[differ[0]]
}
