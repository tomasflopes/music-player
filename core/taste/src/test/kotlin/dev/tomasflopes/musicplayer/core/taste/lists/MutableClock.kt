package dev.tomasflopes.musicplayer.core.taste.lists

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A UTC clock that a test moves by hand, like the app's `Clock.systemUTC()`. */
internal class MutableClock(
    var now: Instant = Instant.parse("2026-12-30T12:00:00Z"),
) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}
