package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile

/** Where the 20 s of a song start: in the middle of its body, or at 40 % without profile times; inside the song. */
object ClipStart {
    fun of(
        durationMs: Long,
        profile: TransitionProfile?,
    ): Long {
        val start =
            if (profile != null && profile.outroStartMs > profile.introEndMs) {
                (profile.introEndMs + profile.outroStartMs) / 2 - LabelConfig.CLIP_MS / 2
            } else {
                (durationMs * LabelConfig.FALLBACK_START).toLong()
            }
        return start.coerceIn(0, (durationMs - LabelConfig.CLIP_MS).coerceAtLeast(0))
    }
}
