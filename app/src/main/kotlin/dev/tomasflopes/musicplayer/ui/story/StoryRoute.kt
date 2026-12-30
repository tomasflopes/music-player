package dev.tomasflopes.musicplayer.ui.story

import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod

/** The story of one finished period. */
object StoryRoute {
    const val ARG_KEY = "key"
    const val PATTERN = "story/{$ARG_KEY}"

    fun create(period: StatsPeriod): String = "story/${period.key}"
}
