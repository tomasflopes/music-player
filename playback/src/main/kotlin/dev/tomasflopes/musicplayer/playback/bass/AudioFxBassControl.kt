package dev.tomasflopes.musicplayer.playback.bass

import android.media.audiofx.Equalizer

class AudioFxBassControl(
    audioSessionId: Int,
    private val depthDb: Float = DEFAULT_DEPTH_DB,
) : BassControl {
    private val equalizer = Equalizer(PRIORITY, audioSessionId)
    private val range = equalizer.bandLevelRange

    @Volatile override var targetDb: Float = 0f
        private set

    override fun setGainDb(db: Float) {
        if (db.isNaN()) return
        targetDb = db.coerceIn(depthDb, 0f)
        val level = (targetDb * MILLIBELS_PER_DB).toInt().coerceIn(range[0].toInt(), range[1].toInt())
        equalizer.setBandLevel(BASS_BAND, level.toShort())
        equalizer.enabled = true
    }

    override fun bypass() {
        targetDb = 0f
        equalizer.enabled = false
    }

    fun release() = equalizer.release()

    private companion object {
        const val DEFAULT_DEPTH_DB = -24f
        const val PRIORITY = 0
        const val BASS_BAND: Short = 0
        const val MILLIBELS_PER_DB = 100
    }
}
