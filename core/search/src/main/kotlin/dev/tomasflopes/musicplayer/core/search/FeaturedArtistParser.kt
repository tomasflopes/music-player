package dev.tomasflopes.musicplayer.core.search

/**
 * The form two spellings of one artist share: lower case, no accents, punctuation or spaces (ADR 0164, 0165).
 * Empty for a name without letters or digits, which matches nothing.
 */
fun artistKey(name: String): String = TextNormalizer.compact(name).replace(" ", "")

/** [songCount] counts songs in the library. */
data class KnownArtist(
    val id: Long,
    val name: String,
    val songCount: Int,
)

private val JOINING_WORDS = setOf("e", "and", "x", "y", "com")

/** A name may run over this many more title words than the longest name has. */
private const val EXTRA_WORDS = 2

/** Artists by [artistKey], built once per scan. Artists without songs or with an empty key are left out. */
class ArtistNameIndex(
    artists: Collection<KnownArtist>,
) {
    private val byKey = mutableMapOf<String, MutableList<KnownArtist>>()
    private val ids = mutableMapOf<String, Long>()
    internal val maxWords: Int

    init {
        var longest = 0
        artists.filter { it.songCount > 0 }.forEach { artist ->
            val keys = keysOf(artist.name)
            if (keys.isEmpty()) return@forEach
            keys.forEach { byKey.getOrPut(it) { mutableListOf() }.add(artist) }
            ids[artist.name] = artist.id
            longest = maxOf(longest, artist.name.split(" ").count { it.isNotEmpty() })
        }
        maxWords = if (longest == 0) 0 else longest + EXTRA_WORDS
    }

    /** The id of a name [FeaturedArtistParser.parse] returned, or null when it is raw text. */
    fun id(name: String): Long? = ids[name]

    internal fun candidates(key: String): List<KnownArtist> = byKey[key].orEmpty()

    internal fun keysOf(name: String): Set<String> = setOf(artistKey(name), artistKey(name.replace('$', 's'))) - ""
}

/** A bracket starts a word of its own, even when written against the word before. */
private val WORD_BREAK = Regex("""\s+|(?=[(\[])""")

/** Which words sit in a `(...)` or `[...]` opened among them; an unclosed one runs to the end. */
private fun bracketed(words: List<String>): BooleanArray {
    var depth = 0
    return BooleanArray(words.size) { i ->
        var inside = depth > 0
        words[i].forEach { char ->
            if (char == '(' || char == '[') {
                depth++
                inside = true
            } else if ((char == ')' || char == ']') && depth > 0) {
                depth--
            }
        }
        inside
    }
}

/**
 * Parses featured artists out of a song title, e.g. `Artist - Song feat. Ed Kendrick Lamar`.
 *
 * The marker is `feat.`, `feat`, `ft.` or `ft` as a whole word (case-insensitive). Everything after it is
 * matched against the library's main artists by [artistKey], longest run of words first, so multi-word names like
 * `Kendrick Lamar` stay together. Anything that matches no known artist is kept as raw text, searchable but
 * never promoted to a real artist entry. Words in brackets opened after the marker are always raw text.
 */
object FeaturedArtistParser {
    private val MARKER = Regex("""(?i)\b(?:feat|ft)\.?\s+""")

    /** Matched artists' names and raw words, in title order. [mainArtist] is never listed as matched. */
    fun parse(
        title: String,
        artists: ArtistNameIndex,
        mainArtist: String? = null,
    ): List<String> {
        val tail = MARKER.find(title)?.let { title.substring(it.range.endInclusive + 1) } ?: return emptyList()
        val words = tail.split(WORD_BREAK).filter { it.isNotEmpty() }
        val raw = bracketed(words)
        val keys = words.map(::artistKey)
        val named = mainArtist?.let { artists.keysOf(it) }.orEmpty().toMutableSet()

        val result = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            var length = 0
            while (length < artists.maxWords && i + length < words.size && !raw[i + length]) length++
            var match: KnownArtist? = null
            while (length > 0 && match == null) {
                match = matchRun(words, keys, i, i + length, artists)
                if (match == null) length--
            }
            if (match == null) {
                result.add(words[i])
                i++
            } else {
                // Once per song, and never the main artist, under any of its spellings.
                val matchKeys = artists.keysOf(match.name)
                if (matchKeys.none { it in named }) result.add(match.name)
                named += matchKeys
                i += length
            }
        }
        return result
    }

    private fun matchRun(
        words: List<String>,
        keys: List<String>,
        from: Int,
        to: Int,
        artists: ArtistNameIndex,
    ): KnownArtist? {
        val found = artists.candidates(keys.subList(from, to).joinToString(""))
        if (found.isEmpty()) return null
        val run = words.subList(from, to).joinToString(" ")
        // A run glued through "e" or "&" is not a name, unless the artist is really written so.
        val glued = to - from > 1 && (joins(words[from], keys[from]) || joins(words[to - 1], keys[to - 1]))
        val allowed = if (glued) found.filter { it.name.equals(run, ignoreCase = true) } else found
        return allowed.minWithOrNull(
            compareBy<KnownArtist> { it.name != run }.thenByDescending { it.songCount }.thenBy { it.id },
        )
    }

    private fun joins(
        word: String,
        key: String,
    ) = key.isEmpty() || word.lowercase() in JOINING_WORDS

    /** The marker position, so callers can show the title with the feature part split off. */
    fun markerIndex(title: String): Int? = MARKER.find(title)?.range?.start
}
