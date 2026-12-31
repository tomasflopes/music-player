package dev.tomasflopes.musicplayer.core.tags

object SilentMp3 {
    private const val SAMPLE_RATE = 44_100
    private const val SAMPLES_PER_FRAME = 1_152
    private const val FRAME_BYTES = 104

    private val FRAME_HEADER = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x10, 0xC0.toByte())

    fun frames(seconds: Int): ByteArray {
        val frameCount = (seconds * SAMPLE_RATE + SAMPLES_PER_FRAME - 1) / SAMPLES_PER_FRAME
        val frame = FRAME_HEADER.copyOf(FRAME_BYTES)
        return ByteArray(frameCount * FRAME_BYTES) { index -> frame[index % FRAME_BYTES] }
    }
}
