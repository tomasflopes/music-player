package dev.tomasflopes.musicplayer.core.analysis

import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val FLOAT_BYTES = 4

object ProfileBlobCodec {
    fun encode(profile: SoundProfile): ByteArray {
        val buffer =
            ByteBuffer.allocate((SoundProfile.FIXED_SIZE + profile.energyCurve.size) * FLOAT_BYTES).order(ORDER)
        profile.fixed.forEach { buffer.putFloat(it) }
        profile.energyCurve.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    fun decode(bytes: ByteArray): SoundProfile {
        require(bytes.size % FLOAT_BYTES == 0 && bytes.size >= SoundProfile.FIXED_SIZE * FLOAT_BYTES) {
            "Not a sound profile: ${bytes.size} bytes"
        }
        val buffer = ByteBuffer.wrap(bytes).order(ORDER)
        val fixed = FloatArray(SoundProfile.FIXED_SIZE) { buffer.getFloat() }
        val curve = FloatArray(buffer.remaining() / FLOAT_BYTES) { buffer.getFloat() }
        return SoundProfile(fixed, curve)
    }

    fun decodeFixed(bytes: ByteArray): FloatArray {
        require(bytes.size >= SoundProfile.FIXED_SIZE * FLOAT_BYTES) { "Not a sound profile head: ${bytes.size} bytes" }
        val buffer = ByteBuffer.wrap(bytes).order(ORDER)
        return FloatArray(SoundProfile.FIXED_SIZE) { buffer.getFloat() }
    }

    private val ORDER = ByteOrder.LITTLE_ENDIAN
}
