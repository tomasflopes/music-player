package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import java.text.Normalizer
import java.util.Locale

// The duplicate rule of ADR 0070. The library holds the same recording under two file names (HH/Chill and
// HH/Dillaz are examples), so "not heard yet" has to look past the song id. Pure Kotlin, internal to this package.

private val MARKS = Regex("\\p{M}+")
private val NOT_TEXT = Regex("[^\\p{L}\\p{N}\\s]+")
private val SPACES = Regex("\\s+")
private const val SEPARATOR = '\u0000'

private fun slowNormalised(text: String): String =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .lowercase(Locale.ROOT)
        .replace(NOT_TEXT, "")
        .replace(SPACES, " ")
        .trim()

private const val UNKNOWN = '\u0000'
private const val DROPPED = '\u0001'
private const val SLOW = '\u0002'

// Nothing depends on a character's neighbours: marks are all dropped, and the one lower case with a context is the
// Greek capital sigma. So each character is folded once, by the slow way, when first met; that also asks the running
// regular expression engine what white space is (the JVM's and Android's differ). Two threads that meet a new
// character both write the same value.
private val FOLDED = CharArray(Char.MAX_VALUE.code + 1)

private fun fold(char: Char): Char {
    val known = FOLDED[char.code]
    if (known != UNKNOWN) return known
    val text = char.toString()
    val folded = slowNormalised(text)
    val result =
        when {
            char == '\u03A3' || char.isSurrogate() -> SLOW
            SPACES.matches(text) -> ' '
            folded.isEmpty() -> DROPPED
            else -> folded.singleOrNull() ?: SLOW
        }
    FOLDED[char.code] = result
    return result
}

/** [slowNormalised] in one pass; a text with any character that can't be folded on its own goes the slow way. */
internal fun normalised(text: String): String {
    val out = CharArray(text.length)
    var length = 0
    var space = false
    for (char in text) {
        when (val folded = fold(char)) {
            SLOW -> return slowNormalised(text)
            ' ' -> space = true
            DROPPED -> Unit
            else -> {
                if (space && length > 0) out[length++] = ' '
                space = false
                out[length++] = folded
            }
        }
    }
    return String(out, 0, length)
}

/** Normalised main artist and title: lower case, accents and punctuation gone, spaces collapsed. */
fun Song.duplicateKey(): String = normalised(tagArtistName) + SEPARATOR + normalised(title)

/**
 * The songs Discover may pick from: not heard, and not a copy of a heard song. A song counts as heard when any
 * copy with the same key is in [heard]. Of the copies that are left, only the one with the lowest song id stays.
 * Ordered by song id.
 */
internal fun List<Song>.unheard(heard: Set<SongId>): List<Song> {
    val keyed = map { it to it.duplicateKey() }
    val heardKeys = keyed.filter { it.first.id in heard }.mapTo(HashSet()) { it.second }
    return keyed
        .filter { (song, key) -> song.id !in heard && key !in heardKeys }
        .groupBy({ it.second }, { it.first })
        .values
        .map { copies -> copies.minBy { it.id.value } }
        .sortedBy { it.id.value }
}
