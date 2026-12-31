package dev.tomasflopes.musicplayer.tools.analyser

import dev.tomasflopes.musicplayer.core.model.sound.SongArtistKeys

object FileNameArtists {
    private const val DASH = " - "
    private const val MP3 = ".mp3"
    private val MARKER = Regex("""(?i)\b(?:feat|ft)\.?\s+""")
    private val LIST_SEPARATOR = Regex("""\s*[,&]\s*""")
    private val WORD_SEPARATOR = Regex("""\s+""")

    fun main(pathOrName: String): String? = parse(pathOrName)?.main

    fun parse(
        pathOrName: String,
        known: Set<String> = emptySet(),
    ): SongArtistKeys? {
        val file = pathOrName.substringAfterLast('/')
        val name = if (file.endsWith(MP3, ignoreCase = true)) file.dropLast(MP3.length) else file
        val dash = name.indexOf(DASH)
        if (dash <= 0) return null
        val title = name.substring(dash + DASH.length)
        val tail = MARKER.find(title)?.let { title.substring(it.range.last + 1).trimEnd(')', ']', ' ') }
        val featured = if (tail == null) emptySet() else featured(tail, known)
        return SongArtistKeys(SongArtistKeys.key(name.substring(0, dash)), featured)
    }

    private fun featured(
        tail: String,
        known: Set<String>,
    ): Set<String> =
        tail
            .split(LIST_SEPARATOR)
            .flatMap { chunk -> names(chunk.trim().split(WORD_SEPARATOR).filter { it.isNotEmpty() }, known) }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun names(
        words: List<String>,
        known: Set<String>,
    ): List<String> {
        val result = ArrayList<String>()
        val unknown = ArrayList<String>()
        var i = 0
        while (i < words.size) {
            val length = (words.size - i downTo 1).firstOrNull { keyOf(words.subList(i, i + it)) in known }
            if (length == null) {
                unknown += words[i]
                i++
            } else {
                if (unknown.isNotEmpty()) {
                    result += keyOf(unknown)
                    unknown.clear()
                }
                result += keyOf(words.subList(i, i + length))
                i += length
            }
        }
        if (unknown.isNotEmpty()) result += keyOf(unknown)
        return result
    }

    private fun keyOf(words: List<String>): String = SongArtistKeys.key(words.joinToString(" "))
}
