package dev.tomasflopes.musicplayer.playback.crossfade

import android.content.Context
import kotlinx.coroutines.CoroutineScope

object SinglePlayerEngine : CrossfadeEngine {
    override fun attach(host: CrossfadeHost) = Unit

    override fun invalidate() = Unit

    override fun onPlayingChanged(playing: Boolean) = Unit

    override fun release() = Unit

    val factory =
        CrossfadeEngineFactory { _: Context, _: CoroutineScope -> SinglePlayerEngine }
}
