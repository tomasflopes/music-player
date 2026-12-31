package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import kotlinx.coroutines.flow.first
import java.time.Clock
import kotlin.random.Random

private const val MS_PER_DAY = 86_400_000L

internal suspend fun PlayedSinceSource.playedInLastDays(
    days: Int,
    clock: Clock,
): Set<SongId> = observePlayedIdsSince(clock.millis() - days * MS_PER_DAY).first()

internal fun randomFrom(seed: Long?): Random = seed?.let { Random(it) } ?: Random.Default
