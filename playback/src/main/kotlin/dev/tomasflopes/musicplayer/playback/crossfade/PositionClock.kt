package dev.tomasflopes.musicplayer.playback.crossfade

import kotlin.math.roundToLong

internal class PositionClock(
    private val now: () -> Long,
) {
    private class Look(
        val atMs: Long,
        val offsetMs: Double,
    )

    private val looks = ArrayDeque<Look>()
    private var speed = 1f

    var offsetMs: Double? = null
        private set

    fun look(
        positionMs: Long,
        speed: Float,
        playing: Boolean,
    ): Long {
        val at = now()
        val offset = at - positionMs / speed.toDouble()
        val known = offsetMs
        val jumpedBack = known != null && offset - known > RESTART_MS
        if (!playing || speed != this.speed || jumpedBack) looks.clear()
        this.speed = speed
        if (!playing) {
            offsetMs = null
            return positionMs
        }
        looks.addLast(Look(at, offset))
        while (at - looks.first().atMs > WINDOW_MS) looks.removeFirst()
        val smallest = looks.minOf { it.offsetMs }
        offsetMs = smallest
        return ((at - smallest) * speed).roundToLong()
    }

    private companion object {
        const val WINDOW_MS = 2_000L
        const val RESTART_MS = 600.0
    }
}
