package dev.tomasflopes.musicplayer.core.taste.mix

internal fun <T : Any> notNull(value: T?): T = requireNotNull(value) { "expected a value, got null" }
