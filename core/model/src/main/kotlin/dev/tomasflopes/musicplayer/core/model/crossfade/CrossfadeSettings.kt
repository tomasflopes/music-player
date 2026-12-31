package dev.tomasflopes.musicplayer.core.model.crossfade

// Stored by name in the settings: never rename.
enum class TransitionStyle {
    CROSSFADE,

    DJ_MIX,
}

data class CrossfadeSettings(
    val enabled: Boolean = false,
    val durationMs: Long = DEFAULT_DURATION_MS,
    val style: TransitionStyle = TransitionStyle.CROSSFADE,
) {
    fun coerced() = copy(durationMs = durationMs.coerceIn(DURATION_RANGE_MS))

    companion object {
        const val DEFAULT_DURATION_MS = 4_000L

        val DURATION_RANGE_MS = 1_000L..12_000L
    }
}
