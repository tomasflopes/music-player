package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.analysis.config.SoundVectorizerConfig
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.sqrt

class RawSoundProfile(
    val songId: Long,
    val fixed: FloatArray,
) {
    init {
        require(fixed.size == SoundProfile.FIXED_SIZE) {
            "A profile has ${SoundProfile.FIXED_SIZE} fixed values, not ${fixed.size}"
        }
    }
}

class SoundVectorizer(
    private val config: SoundVectorizerConfig = SoundVectorizerConfig(),
) {
    fun vectorize(profiles: List<RawSoundProfile>): SoundSpace {
        val kept =
            profiles
                .mapNotNull { profile -> raw(profile.fixed)?.let { profile to it } }
                .sortedBy { it.first.songId }
        val rows = kept.map { it.first.songId to it.second }
        val columns = Array(DIM) { d -> DoubleArray(rows.size) { rows[it].second[d] } }
        val weights = config.weights()
        val values = FloatArray(rows.size * DIM)
        for (d in 0 until DIM) {
            val low = percentile(columns[d], config.lowPercentile)
            val high = percentile(columns[d], config.highPercentile)
            for (row in rows.indices) {
                var unit = scale(columns[d][row], low, high)
                if (d == BEAT_STRENGTH_DIM) unit = sqrt(unit)
                values[row * DIM + d] = (unit * weights[d]).toFloat()
            }
        }
        return SoundSpace(LongArray(rows.size) { rows[it].first }, DIM, values, levels(kept.map { it.first }))
    }

    private fun levels(profiles: List<RawSoundProfile>): FloatArray {
        val logs = DoubleArray(profiles.size) { ln(profiles[it].fixed[SoundProfile.MEAN_LOUDNESS].toDouble()) }
        val finite = logs.filter { it.isFinite() }.toDoubleArray()
        val low = percentile(finite, config.lowPercentile)
        val high = percentile(finite, config.highPercentile)
        return FloatArray(logs.size) { if (logs[it].isFinite()) scale(logs[it], low, high).toFloat() else 0f }
    }

    private fun raw(fixed: FloatArray): DoubleArray? {
        val mean = fixed[SoundProfile.MEAN_LOUDNESS].toDouble()
        val dynamics = if (mean > 0.0) fixed[SoundProfile.LOUDNESS_VARIATION] / mean else 0.0
        val row =
            doubleArrayOf(
                fixed[SoundProfile.SPECTRAL_CENTROID].toDouble(),
                fixed[SoundProfile.BASS_RATIO].toDouble(),
                fixed[SoundProfile.ONSET_DENSITY].toDouble(),
                fixed[SoundProfile.BEAT_STRENGTH].toDouble(),
                dynamics,
                tonalFlatness(fixed),
                log2(max(fixed[SoundProfile.TEMPO].toDouble(), 1.0)),
            )
        return row.takeIf { r -> r.all { it.isFinite() } }
    }

    private fun scale(
        value: Double,
        low: Double,
        high: Double,
    ): Double = if (high > low) ((value - low) / (high - low)).coerceIn(0.0, 1.0) else 0.0

    private fun percentile(
        values: DoubleArray,
        percent: Double,
    ): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sortedArray()
        val position = percent / PERCENT * (sorted.size - 1)
        val lower = floor(position).toInt()
        val upper = minOf(lower + 1, sorted.size - 1)
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (position - lower)
    }

    companion object {
        const val DIM = 7
        const val CENTROID_DIM = 0
        const val BASS_DIM = 1
        const val BEAT_STRENGTH_DIM = 3
        private const val PERCENT = 100.0

        internal fun tonalFlatness(fixed: FloatArray): Double {
            val chroma = DoubleArray(SoundProfile.CHROMA_BINS) { fixed[SoundProfile.CHROMA_FIRST + it].toDouble() }
            val sum = chroma.sum()
            return when {
                sum.isNaN() -> Double.NaN
                sum <= 0.0 -> 0.0
                else -> chroma.sumOf { entropyTerm(it / sum) } / ln(SoundProfile.CHROMA_BINS.toDouble())
            }
        }

        private fun entropyTerm(share: Double): Double = if (share > 0.0) -share * ln(share) else 0.0

        val NAMES: List<String> = listOf("centroid", "bass", "onset", "beat", "dynamics", "flatness", "tempo")
    }
}
