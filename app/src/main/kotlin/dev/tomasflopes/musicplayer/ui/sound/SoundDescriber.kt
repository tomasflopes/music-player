package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.analysis.SoundStanding
import dev.tomasflopes.musicplayer.core.model.transition.CalibratedConfidenceReliability
import dev.tomasflopes.musicplayer.core.model.transition.TempoReliability
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import kotlin.math.roundToInt

/** What the Sound sheet shows for one song. */
sealed interface SoundDetails {
    data object NotAnalysed : SoundDetails

    data class Analysed(
        val tempo: TempoRow,
        val scales: List<ScaleRow>,
    ) : SoundDetails
}

/** [value] is in [unit] when the tempo is known. [spoken] is the whole row as one sentence, for TalkBack. */
data class TempoRow(
    val value: String,
    val spoken: String,
    val unit: String? = null,
)

/** A bar from [low] to [high] with the song at [place], 0 to 1. [spoken] is the whole row as one sentence. */
data class ScaleRow(
    val label: String,
    val low: String,
    val high: String,
    val place: Float,
    val spoken: String,
)

/** The values and words of the Sound sheet. A tempo the beat match would not trust (ADR 0099) reads "about". */
class SoundDescriber(
    private val reliability: TempoReliability = CalibratedConfidenceReliability(),
    private val config: TransitionConfig = TransitionConfig(),
) {
    fun describe(
        standing: SoundStanding?,
        profile: TransitionProfile?,
    ): SoundDetails {
        if (standing == null) return SoundDetails.NotAnalysed
        return SoundDetails.Analysed(
            tempo = tempo(profile),
            scales =
                listOf(
                    scale("Loudness", "calm", "loud", standing.loudness),
                    scale("Brightness", "dark", "bright", standing.brightness),
                    scale("Bass", "light", "heavy", standing.bass),
                ),
        )
    }

    private fun tempo(profile: TransitionProfile?): TempoRow {
        if (profile == null) return TempoRow("Not clear", "Tempo is not clear.")
        val about = if (reliability.isReliable(profile, config)) "" else "about "
        val bpm = profile.tempoBpm.roundToInt()
        return TempoRow("$about$bpm", "Tempo, $about$bpm beats per minute.", "BPM")
    }

    private fun scale(
        label: String,
        low: String,
        high: String,
        place: Float,
    ): ScaleRow {
        val percent = (place * PERCENT).roundToInt()
        val spoken = "$label, $percent percent of the way from $low to $high in your library."
        return ScaleRow(label, low, high, place, spoken)
    }

    private companion object {
        const val PERCENT = 100
    }
}
