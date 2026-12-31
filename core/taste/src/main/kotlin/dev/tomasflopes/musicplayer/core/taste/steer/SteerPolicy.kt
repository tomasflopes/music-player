package dev.tomasflopes.musicplayer.core.taste.steer

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig

enum class SteerAction { CALMER, HARDER, MORE_LIKE_THIS }

class SteerPolicy(
    private val config: SteerConfig = SteerConfig(),
) {
    fun next(
        action: SteerAction,
        now: Steering?,
        current: SongId,
        currentLevel: Double,
    ): Steering? {
        if (action == SteerAction.MORE_LIKE_THIS) return Steering(currentLevel, current)
        val from = now?.level ?: currentLevel
        val direction = if (action == SteerAction.CALMER) -1 else 1
        val level = (from + direction * config.step).coerceIn(config.minLevel, config.maxLevel)
        return if ((level - from) * direction > LEVEL_SLACK) Steering(level, now?.anchor) else null
    }

    private companion object {
        const val LEVEL_SLACK = 1e-6
    }
}
