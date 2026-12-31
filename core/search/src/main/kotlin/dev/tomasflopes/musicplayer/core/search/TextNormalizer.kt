package dev.tomasflopes.musicplayer.core.search

import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val MARKS = Regex("\\p{Mn}+")
private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
private val NON_ALPHANUMERIC_OR_SPACE = Regex("[^\\p{L}\\p{N} ]+")
private val WHITESPACE = Regex("\\s+")

private const val MAX_CACHED_VARIANTS = 100_000

object TextNormalizer {
    private val variantCache = ConcurrentHashMap<String, Set<String>>()

    fun spaced(text: String): String =
        base(text)
            .replace(NON_ALPHANUMERIC, " ")
            .replace(WHITESPACE, " ")
            .trim()

    fun compact(text: String): String =
        base(text)
            .replace(NON_ALPHANUMERIC_OR_SPACE, "")
            .replace(WHITESPACE, " ")
            .trim()

    fun variants(text: String): Set<String> {
        if (variantCache.size >= MAX_CACHED_VARIANTS) variantCache.clear()
        return variantCache.getOrPut(text) { foldVariants(text) }
    }

    private fun foldVariants(text: String): Set<String> {
        val result = linkedSetOf<String>()
        result += spaced(text)
        result += compact(text)
        if (text.contains('$')) result += compact(text.replace('$', 's'))
        result.remove("")
        return result.toSet()
    }

    fun tokens(normalized: String): List<String> = normalized.split(' ').filter { it.isNotEmpty() }

    private fun base(text: String): String =
        Normalizer
            .normalize(text, Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase(Locale.ROOT)
}
