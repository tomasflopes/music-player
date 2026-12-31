package dev.tomasflopes.musicplayer.playback.crossfade

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import kotlin.math.min

internal class VirtualPlayer(
    private val now: () -> Long,
    var durationMs: Long = 60_000L,
    var stepMs: Long = 0,
    var stepPhaseMs: Long = 0,
    var startDelayMs: Long = 0,
) {
    var playWhenReady = false
        private set
    var volume = 1f
        private set
    var speed = 1f
        private set
    var ready = true
    var hasItem = false
        private set
    var firstSoundAt = -1L
        private set
    val calls = mutableListOf<String>()
    private var basePosition = 0L
    private var baseTime = 0L

    val position: Long get() = positionAt(now())

    private val reportedPosition: Long
        get() = if (stepMs == 0L) position else positionAt(now() - Math.floorMod(now() - stepPhaseMs, stepMs))

    private fun positionAt(time: Long): Long {
        if (!playWhenReady || !hasItem || !ready) return basePosition
        return min(durationMs, basePosition + ((time - baseTime).coerceAtLeast(0) * speed).toLong())
    }

    val state: Int
        get() =
            when {
                !hasItem -> Player.STATE_IDLE
                !ready -> Player.STATE_BUFFERING
                position >= durationMs -> Player.STATE_ENDED
                else -> Player.STATE_READY
            }

    fun load(startMs: Long = 0L) {
        hasItem = true
        basePosition = startMs
        baseTime = now()
    }

    fun play() = changePlayWhenReady(true)

    val player: ExoPlayer =
        Proxy.newProxyInstance(
            ExoPlayer::class.java.classLoader,
            arrayOf(ExoPlayer::class.java),
            Handler(),
        ) as ExoPlayer

    private fun rebase() {
        basePosition = position
        baseTime = maxOf(baseTime, now())
    }

    private fun changePlayWhenReady(value: Boolean) {
        rebase()
        if (value && !playWhenReady) {
            baseTime = now() + startDelayMs
            firstSoundAt = baseTime
        } else if (!value) {
            baseTime = now()
        }
        playWhenReady = value
    }

    private inner class Handler : InvocationHandler {
        override fun invoke(
            proxy: Any,
            method: Method,
            args: Array<Any?>?,
        ): Any? {
            val list = args?.toList().orEmpty()
            return playback(method.name) ?: items(method.name, proxy, list) ?: command(method, list)
        }

        private fun playback(name: String): Any? =
            when (name) {
                "getCurrentPosition" -> reportedPosition
                "getDuration" -> durationMs
                "getPlaybackState" -> state
                "isPlaying" -> playWhenReady && state == Player.STATE_READY
                "getPlayWhenReady" -> playWhenReady
                "getVolume" -> volume
                "getPlaybackParameters" -> if (speed == 1f) PlaybackParameters.DEFAULT else PlaybackParameters(speed)
                else -> null
            }

        private fun items(
            name: String,
            proxy: Any,
            list: List<Any?>,
        ): Any? =
            when (name) {
                "getMediaItemCount" -> if (hasItem) 1 else 0
                "getCurrentMediaItemIndex" -> 0
                "getMediaItemAt" -> MediaItem.EMPTY
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === list[0]
                "toString" -> "VirtualPlayer"
                else -> null
            }

        private fun command(
            method: Method,
            list: List<Any?>,
        ): Any? =
            when (method.name) {
                "setPlayWhenReady" -> record(method, list) { changePlayWhenReady(list[0] as Boolean) }
                "play" -> record(method, list) { changePlayWhenReady(true) }
                "pause" -> record(method, list) { changePlayWhenReady(false) }
                "setVolume" -> record(method, list) { volume = list[0] as Float }
                "setPlaybackParameters" ->
                    record(method, list) {
                        rebase()
                        speed = (list[0] as PlaybackParameters).speed
                    }
                "setMediaItem" ->
                    record(method, list) {
                        hasItem = true
                        basePosition = list.getOrNull(1) as? Long ?: 0L
                        baseTime = now()
                    }
                "clearMediaItems" ->
                    record(method, list) {
                        rebase()
                        hasItem = false
                        basePosition = 0L
                    }
                else -> record(method, list) {}
            }

        private fun record(
            method: Method,
            args: List<Any?>,
            change: () -> Unit,
        ): Any? {
            change()
            calls += method.name + args
            return when (method.returnType) {
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                Boolean::class.javaPrimitiveType -> false
                Float::class.javaPrimitiveType -> 0f
                else -> null
            }
        }
    }
}
