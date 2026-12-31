package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import java.text.Normalizer
import java.util.Locale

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

private val FOLDED = CharArray(Char.MAX_VALUE.code + 1)

private fun fold(char: Char): Char {
    val known = FOLDED[char.code]
    if (known != UNKNOWN) return known
    val text = char.toString()
    val folded = slowNormalised(text)
    val result =
        when {
            char == '\u03A3' || char.isSurrogate() -> SLOW
            // Ask the running regex engine what white space is: the JVM's and Android's differ.
            SPACES.matches(text) -> ' '
            folded.isEmpty() -> DROPPED
            else -> folded.singleOrNull() ?: SLOW
        }
    FOLDED[char.code] = result
    return result
}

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

fun Song.duplicateKey(): String = normalised(tagArtistName) + SEPARATOR + normalised(title)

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
