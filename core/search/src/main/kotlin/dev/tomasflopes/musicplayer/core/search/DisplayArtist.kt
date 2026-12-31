package dev.tomasflopes.musicplayer.core.search

private val EXTENSION = Regex("""\.[A-Za-z0-9]{1,4}$""")
private val TRACK_PREFIX = Regex("""^(?:\d{1,3}\s*[.)_]\s*|\d{1,3}\s*-\s+(?=.*\s[-–—]\s)|0\d\s+)""")
private val TITLE_SEPARATOR = Regex("""\s[-–—]\s""")
private val FEATURING_TAIL = Regex("""(?i)\s+(?:feat|ft)\.?\s.*$""")
private val CREDIT_SPLIT = Regex("""(?i)\s*(?:[,;/&+]|\band\b|\bx\b|\b(?:feat|ft)\b\.?)\s*""")

object DisplayArtist {
    fun of(
        tagArtist: String,
        fileName: String,
    ): String {
        val fromFile = fromFileName(fileName) ?: return tagArtist
        return if (matches(tagArtist, fromFile)) tagArtist else fromFile
    }

    fun fromFileName(fileName: String): String? {
        val stem =
            fileName
                .replace(EXTENSION, "")
                .replace(TRACK_PREFIX, "")
                .trim()
        val artist = TITLE_SEPARATOR.find(stem)?.let { stem.substring(0, it.range.first) } ?: return null
        return artist
            .replace(FEATURING_TAIL, "")
            .trim()
            .takeIf { it.isNotEmpty() && it.any(Char::isLetter) }
    }

    fun matches(
        tagArtist: String,
        fileArtist: String,
    ): Boolean {
        val tag = TextNormalizer.variants(tagArtist)
        if (tag.isEmpty()) return false
        val credits = listOf(fileArtist) + fileArtist.split(CREDIT_SPLIT)
        return credits.any { credit -> TextNormalizer.variants(credit).any { it in tag } }
    }
}
