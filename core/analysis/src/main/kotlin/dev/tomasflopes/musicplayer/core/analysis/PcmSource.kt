package dev.tomasflopes.musicplayer.core.analysis

interface PcmSource {
    fun info(location: String): PcmInfo

    fun decodeAll(location: String): PcmBuffer

    fun decodeWindow(
        location: String,
        startMs: Long,
        lengthMs: Long,
    ): PcmBuffer

    fun decodeStream(
        location: String,
        sink: PcmChunkSink,
    )
}

interface PcmChunkSink {
    fun begin(
        sampleRate: Int,
        channels: Int,
    )

    // The decoder reuses `samples` after this returns: copy what you keep.
    fun accept(
        samples: FloatArray,
        count: Int,
    )

    companion object {
        const val MAX_CHUNK_SAMPLES = 1 shl 18
    }
}

class PcmDecodeException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
