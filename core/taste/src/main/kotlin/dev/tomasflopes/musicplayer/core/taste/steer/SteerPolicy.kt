package dev.tomasflopes.musicplayer.core.taste.steer

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig

enum class SteerAction { CALMER, HARDER, MORE_LIKE_THIS }

/** What one tap steers to (ADR 0147). Pure Kotlin. */
class SteerPolicy(
    private val config: SteerConfig = SteerConfig(),
) {
    /**
     * The steering after [action] on a queue steered as [now], with [current] playing at [currentLevel]; null when the
     * level cannot move that way. The first tap starts from the current song's level, later ones add up. "More like
     * this" takes the current song's exact level and makes it the anchor.
     */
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
        // A level past the limit must not be pulled back against the tap: a very quiet song never goes up on Calmer.
        return if ((level - from) * direction > LEVEL_SLACK) Steering(level, now?.anchor) else null
    }

    private companion object {
        /** Levels come from floats: 0.9f is not quite 0.9. */
        const val LEVEL_SLACK = 1e-6
    }
}
