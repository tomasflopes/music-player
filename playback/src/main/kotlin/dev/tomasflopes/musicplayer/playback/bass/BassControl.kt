package dev.tomasflopes.musicplayer.playback.bass

import androidx.media3.exoplayer.ExoPlayer

interface BassControl {
    val targetDb: Float

    fun setGainDb(db: Float)

    fun bypass()
}

val BassControl.isBypassed: Boolean get() = targetDb == 0f

object NoBassControl : BassControl {
    override val targetDb: Float = 0f

    override fun setGainDb(db: Float) = Unit

    override fun bypass() = Unit
}

fun interface BassControlSource {
    fun of(player: ExoPlayer): BassControl

    companion object {
        val None = BassControlSource { NoBassControl }
    }
}
