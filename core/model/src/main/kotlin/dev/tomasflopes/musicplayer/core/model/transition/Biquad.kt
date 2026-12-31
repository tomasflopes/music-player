package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class BiquadCoefficients(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    fun magnitudeDb(
        freqHz: Double,
        sampleRate: Int,
    ): Double {
        val w = 2 * PI * freqHz / sampleRate
        val c1 = cos(w)
        val s1 = sin(w)
        val c2 = cos(2 * w)
        val s2 = sin(2 * w)
        val numRe = b0 + b1 * c1 + b2 * c2
        val numIm = -(b1 * s1 + b2 * s2)
        val denRe = 1 + a1 * c1 + a2 * c2
        val denIm = -(a1 * s1 + a2 * s2)
        return DB_PER_DECADE * log10(hypot(numRe, numIm) / hypot(denRe, denIm))
    }

    companion object {
        private const val DB_PER_DECADE = 20.0

        val PASS_THROUGH = BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

        fun lowShelf(
            sampleRate: Int,
            freqHz: Double,
            gainDb: Double,
        ): BiquadCoefficients {
            if (gainDb == 0.0) return PASS_THROUGH
            val a = 10.0.pow(gainDb / DB_TO_AMPLITUDE_SQRT_DIVISOR)
            val w = 2 * PI * freqHz / sampleRate
            val cosW = cos(w)
            val alpha = sin(w) / 2 * sqrt(2.0)
            val beta = 2 * sqrt(a) * alpha
            val a0 = (a + 1) + (a - 1) * cosW + beta
            return BiquadCoefficients(
                b0 = a * ((a + 1) - (a - 1) * cosW + beta) / a0,
                b1 = 2 * a * ((a - 1) - (a + 1) * cosW) / a0,
                b2 = a * ((a + 1) - (a - 1) * cosW - beta) / a0,
                a1 = -2 * ((a - 1) + (a + 1) * cosW) / a0,
                a2 = ((a + 1) + (a - 1) * cosW - beta) / a0,
            )
        }

        private const val DB_TO_AMPLITUDE_SQRT_DIVISOR = 40.0
    }
}

class Biquad(
    var coefficients: BiquadCoefficients,
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Float): Float {
        val input = x.toDouble()
        val c = coefficients
        val y = c.b0 * input + z1
        z1 = c.b1 * input - c.a1 * y + z2
        z2 = c.b2 * input - c.a2 * y
        return y.toFloat()
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }
}
