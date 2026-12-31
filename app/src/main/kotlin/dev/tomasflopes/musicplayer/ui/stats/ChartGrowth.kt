package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver

class ChartGrowth(
    private var grown: String? = null,
) {
    fun opened(period: String) {
        if (grown != period) grown = null
    }

    fun hasGrown(period: String) = grown == period

    fun claim(period: String): Boolean = !hasGrown(period).also { grown = period }

    companion object {
        val Saver = Saver<ChartGrowth, String>(save = { it.grown.orEmpty() }, restore = { ChartGrowth(it) })
    }
}

val LocalChartGrowth = compositionLocalOf { ChartGrowth() }
