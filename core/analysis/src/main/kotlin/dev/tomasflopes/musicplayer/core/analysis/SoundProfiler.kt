package dev.tomasflopes.musicplayer.core.analysis

private const val CHUNK_SAMPLES = 65_536

interface SoundProfiler {
    val version: Int

    fun newStream(sampleRate: Int): ProfileStream
}

interface ProfileStream {
    fun feed(
        samples: FloatArray,
        count: Int = samples.size,
    )

    fun finish(): SoundProfile
}

fun SoundProfiler.analyse(mono: MonoPcm): SoundProfile {
    val stream = newStream(mono.sampleRate)
    var from = 0
    while (from < mono.samples.size) {
        val count = minOf(CHUNK_SAMPLES, mono.samples.size - from)
        stream.feed(mono.samples.copyOfRange(from, from + count), count)
        from += count
    }
    return stream.finish()
}

fun SoundProfiler.analyse(pcm: PcmBuffer): SoundProfile = analyse(MonoDownmix.toMono(pcm))
