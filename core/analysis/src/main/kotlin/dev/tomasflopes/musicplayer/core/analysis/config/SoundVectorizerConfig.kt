package dev.tomasflopes.musicplayer.core.analysis.config

data class SoundVectorizerConfig(
    val lowPercentile: Double = 1.0,
    val highPercentile: Double = 99.0,
    val centroidWeight: Double = 1.0,
    val bassWeight: Double = 1.0,
    val onsetWeight: Double = 0.5,
    val beatStrengthWeight: Double = 0.8,
    val relativeDynamicsWeight: Double = 0.8,
    val flatnessWeight: Double = 0.6,
    val tempoWeight: Double = 0.4,
) {
    init {
        require(lowPercentile in 0.0..100.0) { "lowPercentile must be in 0..100: $lowPercentile" }
        require(highPercentile in 0.0..100.0) { "highPercentile must be in 0..100: $highPercentile" }
        require(lowPercentile < highPercentile) {
            "lowPercentile must be below highPercentile: $lowPercentile, $highPercentile"
        }
        weights().forEach { require(it.isFinite() && it >= 0.0) { "A weight must not be negative: $it" } }
    }

    fun weights(): List<Double> =
        listOf(
            centroidWeight,
            bassWeight,
            onsetWeight,
            beatStrengthWeight,
            relativeDynamicsWeight,
            flatnessWeight,
            tempoWeight,
        )
}
