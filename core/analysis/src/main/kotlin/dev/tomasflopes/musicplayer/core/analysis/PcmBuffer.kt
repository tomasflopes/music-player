package dev.tomasflopes.musicplayer.core.analysis

private const val MS_PER_SECOND = 1_000L

data class PcmInfo(
    val sampleRate: Int,
    val channels: Int,
    val durationMs: Long,
)

class PcmBuffer(
    val sampleRate: Int,
    val channels: Int,
    val startMs: Long,
    val samples: FloatArray,
) {
    val frames: Int get() = samples.size / channels
    val durationMs: Long get() = frames * MS_PER_SECOND / sampleRate
}
