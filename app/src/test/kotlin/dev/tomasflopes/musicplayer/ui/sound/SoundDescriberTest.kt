package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.analysis.SoundStanding
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SoundDescriberTest {
    private val describer = SoundDescriber()

    private fun analysed(
        place: Float = 0.5f,
        confidence: Float = 0.3f,
        bpm: Double = 92.0,
    ) = describer.describe(SoundStanding(place, place, place), profile(bpm, confidence)) as SoundDetails.Analysed

    @Test
    fun `a trusted tempo is a whole number of BPM`() {
        assertEquals(TempoRow("92", "Tempo, 92 beats per minute.", "BPM"), analysed(bpm = 91.6).tempo)
    }

    @Test
    fun `a tempo of low confidence reads about`() {
        assertEquals(
            TempoRow("about 92", "Tempo, about 92 beats per minute.", "BPM"),
            analysed(confidence = 0.1f).tempo,
        )
    }

    @Test
    fun `a profile without a usable beat grid has no clear tempo`() {
        val details = describer.describe(SoundStanding(0f, 0f, 0f), null) as SoundDetails.Analysed

        assertEquals("Not clear", details.tempo.value)
    }

    @Test
    fun `the three scales are named with their ends`() {
        assertEquals(
            listOf("Loudness calm loud", "Brightness dark bright", "Bass light heavy"),
            analysed().scales.map { "${it.label} ${it.low} ${it.high}" },
        )
    }

    @Test
    fun `the lowest, the highest and halfway are each one sentence`() {
        assertEquals(
            "Loudness, 0 percent of the way from calm to loud in your library.",
            analysed(place = 0f).scales[0].spoken,
        )
        assertEquals(
            "Brightness, 100 percent of the way from dark to bright in your library.",
            analysed(place = 1f).scales[1].spoken,
        )
        assertEquals(
            "Bass, 50 percent of the way from light to heavy in your library.",
            analysed(place = 0.5f).scales[2].spoken,
        )
    }

    @Test
    fun `no standing means not analysed, whatever the profile`() {
        assertEquals(SoundDetails.NotAnalysed, describer.describe(null, null))
        assertEquals(SoundDetails.NotAnalysed, describer.describe(null, profile()))
    }
}
