package dev.tomasflopes.musicplayer.core.taste.lists

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

// The first implementation of the duplicate key's text rule (ADR 0070), kept as the reference the fast one is held
// to, on the JVM and on Android (whose regular expressions are another engine).

private val MARKS = Regex("\\p{M}+")
private val NOT_TEXT = Regex("[^\\p{L}\\p{N}\\s]+")
private val SPACES = Regex("\\s+")

fun referenceNormalised(text: String): String =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .lowercase(Locale.ROOT)
        .replace(NOT_TEXT, "")
        .replace(SPACES, " ")
        .trim()

private val EDGES =
    listOf(
        "",
        " ",
        "...",
        "!?-()",
        "  a  -  b  ",
        "a-b",
        "Não É Fácil (Ao Vivo)",
        "Coração ~ Saudade",
        "A\u0303o",
        "\u0301",
        "e\u0301\u0327",
        "İSTANBUL",
        "Straße",
        "ﬁm ﬂor Ǆ Ⅻ ½ ² ª º",
        "a\tb\nc\u000Bd\u000Ce\rf",
        "a\u00A0b",
        "a \u00A0 b",
        "\u00A0a\u00A0",
        "a\u0085b\u001Cc\u2003d\u2028e\u3000f",
        "ΟΔΟΣ ΣΟΦΙΑΣ",
        "Кино — Группа крови",
        "Don’t Stop – Remix…",
        "🔥 fogo 🔥",
        "𝐀𝐁𝐂 𝟙",
        "\uD800x\uDC00",
    )

private val ALPHABETS =
    listOf(
        (0..127).map { it.toChar().toString() },
        "abcdefghij KLMNOP 0123456789 -_'&().,!".map { it.toString() },
        "áàâãéêíóôõúçÁÀÂÃÉÊÍÓÔÕÚÇ ".map { it.toString() },
        (0x80 until 0x370).map { it.toChar().toString() },
        (0x370..Char.MAX_VALUE.code step BMP_STEP).map { it.toChar().toString() },
        (0x300 until 0x370).map { it.toChar().toString() },
        "абвгдеёжАБВГДЕЁЖ αβγΑΒΓΣςσ".map { it.toString() },
        listOf("🔥", "🎵", "𝐀", "İ", "ß", "ﬁ", "\t", "\u00A0", "\u2003", "’", "–", "…", " "),
    )

/** The edge cases, every character of the basic plane between two words, and [random] seeded random strings. */
fun duplicateKeyTexts(random: Int = 100_000): Sequence<String> {
    val generator = Random(RANDOM_SEED)
    return EDGES.asSequence() +
        (0..Char.MAX_VALUE.code).asSequence().map { "Ab ${it.toChar()} Σ".dropLast(it % 2 * 2) } +
        generateSequence { randomText(generator) }.take(random)
}

private fun randomText(random: Random): String {
    // Half of the strings stay in one or two alphabets, so that many of them never leave the fast path.
    val chosen = List(random.nextInt(1, 3)) { ALPHABETS.random(random) }
    return buildString {
        repeat(random.nextInt(0, MAX_LENGTH)) { append(chosen.random(random).random(random)) }
    }
}

private const val RANDOM_SEED = 151
private const val MAX_LENGTH = 24
private const val BMP_STEP = 7
