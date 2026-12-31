package dev.tomasflopes.musicplayer.core.analysis

class ProfilingSink(
    private val profiler: SoundProfiler,
) : PcmChunkSink {
    private var stream: ProfileStream? = null
    private var channels = 1
    private var mono = FloatArray(0)

    override fun begin(
        sampleRate: Int,
        channels: Int,
    ) {
        require(channels >= 1) { "A stream has at least one channel" }
        check(stream == null) { "begin was called twice" }
        this.channels = channels
        stream = profiler.newStream(sampleRate)
    }

    override fun accept(
        samples: FloatArray,
        count: Int,
    ) {
        val current = checkNotNull(stream) { "accept before begin" }
        val frames = count / channels
        if (mono.size < frames) mono = FloatArray(frames)
        if (channels == 1) {
            System.arraycopy(samples, 0, mono, 0, frames)
        } else {
            for (frame in 0 until frames) {
                var sum = 0f
                for (channel in 0 until channels) sum += samples[frame * channels + channel]
                mono[frame] = sum / channels
            }
        }
        current.feed(mono, frames)
    }

    fun finish(): SoundProfile = checkNotNull(stream) { "The decoder delivered no audio" }.finish()
}

fun SoundProfiler.analyseStream(
    source: PcmSource,
    location: String,
): SoundProfile {
    val sink = ProfilingSink(this)
    source.decodeStream(location, sink)
    return sink.finish()
}
