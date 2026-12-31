package dev.tomasflopes.musicplayer.core.model.crossfade

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class FadeGains(
    val outgoing: Float,
    val incoming: Float,
)

object FadeCurve {
    fun gains(progress: Float): FadeGains =
        when {
            progress.isNaN() || progress <= 0f -> FadeGains(outgoing = 1f, incoming = 0f)
            progress >= 1f -> FadeGains(outgoing = 0f, incoming = 1f)
            else -> {
                val angle = progress.toDouble() * PI / 2
                FadeGains(outgoing = cos(angle).toFloat(), incoming = sin(angle).toFloat())
            }
        }
}
