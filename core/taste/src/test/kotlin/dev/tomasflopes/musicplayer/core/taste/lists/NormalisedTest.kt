package dev.tomasflopes.musicplayer.core.taste.lists

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.io.File
import kotlin.random.Random

class NormalisedTest {
    @Test
    fun `gives exactly the reference's string`() {
        duplicateKeyTexts().forEach { text ->
            assertEquals(referenceNormalised(text), normalised(text)) { text.map { it.code }.toString() }
        }
    }

    /** `MUSICPLAYER_BENCH=1`; the report is in `build/duplicate-key-benchmark.txt`. */
    @Test
    @EnabledIfEnvironmentVariable(named = "MUSICPLAYER_BENCH", matches = "1")
    fun `speed over a mixed library of 14,000 songs`() {
        val words = listOf("Amor", "Coração", "Não", "Saudade", "Noite", "the", "Love", "(feat. X)", "-", "Vol. 2")
        val rare = listOf("Don’t", "Кино", "🔥")
        val random = Random(1)
        val texts =
            List(SONGS * 2) {
                val name = List(random.nextInt(1, 6)) { words.random(random) }.joinToString(" ")
                if (random.nextInt(RARE_EVERY) == 0) "$name ${rare.random(random)}" else name
            }

        fun median(normalise: (String) -> String): Double {
            val times =
                List(RUNS) {
                    val start = System.nanoTime()
                    texts.forEach { normalise(it) }
                    (System.nanoTime() - start) / NANOS_PER_MS
                }
            return times.sorted()[RUNS / 2]
        }

        val report = "duplicate keys, $SONGS songs: before %.1f ms, after %.1f ms\n"
        File("build/duplicate-key-benchmark.txt")
            .writeText(report.format(median(::referenceNormalised), median(::normalised)))
    }

    private companion object {
        const val SONGS = 14_000
        const val RARE_EVERY = 20
        const val RUNS = 21
        const val NANOS_PER_MS = 1_000_000.0
    }
}
