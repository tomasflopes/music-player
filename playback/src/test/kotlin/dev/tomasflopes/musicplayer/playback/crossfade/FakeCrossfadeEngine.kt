package dev.tomasflopes.musicplayer.playback.crossfade

internal class FakeCrossfadeEngine : CrossfadeEngine {
    lateinit var host: CrossfadeHost
    var invalidations = 0
    val playing = mutableListOf<Boolean>()
    var released = false

    override fun attach(host: CrossfadeHost) {
        this.host = host
    }

    override fun invalidate() {
        invalidations++
    }

    override fun onPlayingChanged(playing: Boolean) {
        this.playing += playing
    }

    override fun release() {
        released = true
    }
}
