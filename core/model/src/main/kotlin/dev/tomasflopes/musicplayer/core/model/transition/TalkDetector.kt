package dev.tomasflopes.musicplayer.core.model.transition

data class TalkMeasure(
    val outroStartMs: Long,
    val endMs: Long,
    val bodyMean: Float,
    val tailMean: Float,
) {
    val tailMs: Long get() = endMs - outroStartMs

    val ratio: Float get() = if (bodyMean > 0f) tailMean / bodyMean else Float.POSITIVE_INFINITY

    fun isTalk(config: TransitionConfig): Boolean =
        tailMs >= config.talkMinMs && bodyMean > 0f && tailMean <= config.talkEnergyRatio * bodyMean
}

object TalkDetector {
    fun measure(
        profile: TransitionProfile,
        durationMs: Long,
    ): TalkMeasure? {
        val curve = profile.energyPerSecond
        val end = minOf(profile.musicEndMs, durationMs)
        val usable = profile.isUsable && end > profile.outroStartMs && curve.size * MS_PER_BIN >= end - MS_PER_BIN
        val body = if (usable) mean(curve, profile.introEndMs, profile.outroStartMs) else null
        val tail = if (usable) mean(curve, profile.outroStartMs, end) else null
        return if (body == null || tail == null) null else TalkMeasure(profile.outroStartMs, end, body, tail)
    }

    fun detect(
        profile: TransitionProfile,
        durationMs: Long,
        config: TransitionConfig,
    ): TalkMeasure? = measure(profile, durationMs)?.takeIf { it.isTalk(config) }

    private fun mean(
        curve: List<Float>,
        fromMs: Long,
        toMs: Long,
    ): Float? {
        var sum = 0.0
        var count = 0
        for (i in curve.indices) {
            val middle = i * MS_PER_BIN + MS_PER_BIN / 2
            if (middle in fromMs until toMs) {
                val value = curve[i]
                if (!value.isFinite() || value < 0f) return null
                sum += value
                count++
            }
        }
        return if (count == 0) null else (sum / count).toFloat()
    }

    private const val MS_PER_BIN = 1_000L
}
