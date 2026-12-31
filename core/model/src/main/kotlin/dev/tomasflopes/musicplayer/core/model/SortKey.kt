package dev.tomasflopes.musicplayer.core.model

import java.text.Normalizer
import java.util.Locale

object SortKey {
    private val ACCENTS = Regex("\\p{Mn}+")
    private val LEADING_ARTICLE = Regex("^(the|a|an) ", RegexOption.IGNORE_CASE)

    fun of(text: String): String {
        val plain =
            Normalizer
                .normalize(text, Normalizer.Form.NFD)
                .replace(ACCENTS, "")
                .lowercase(Locale.ROOT)
                .trim()
        return plain.replace(LEADING_ARTICLE, "").ifEmpty { plain }
    }
}
