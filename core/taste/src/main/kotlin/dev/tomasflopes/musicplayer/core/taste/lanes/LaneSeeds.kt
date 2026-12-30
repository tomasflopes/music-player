package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.sound.IsolationGuard
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.lists.listDay
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * The seed songs of a lane's day (ADR 0156): enjoyed songs first, distinct ones after them and in the places the
 * enjoyed ones leave. The same for the same lane, day, library and log, because only rows from before the day count.
 * Empty when the lane has no mix.
 */
class LaneSeeds(
    private val config: LaneConfig = LaneConfig(),
    private val guard: IsolationGuard = IsolationGuard(),
) {
    fun pick(
        day: LaneDay,
        zone: ZoneId,
        map: LaneMap,
        space: SoundSpace,
        events: List<PlayEvent>,
    ): List<Song> {
        val songs = map.songs(day.laneId)
        if (songs.size < config.minSongs) return emptyList()
        val listDay = listDay("lane-${day.laneId}", LocalDate.ofEpochDay(day.epochDay), zone)
        val random = Random(listDay.seed)
        val picked = mutableListOf<Song>()
        val keys = HashSet<String>()

        // Isolation is asked only about drawn songs: it scans the whole space.
        fun draw(
            from: List<Song>,
            upTo: Int,
        ) {
            for (song in from.shuffled(random)) {
                if (picked.size >= upTo) return
                val key = song.duplicateKey()
                if (key in keys || guard.isIsolated(space, space.indexOf(song.id.value))) continue
                keys += key
                picked += song
            }
        }

        val half = songs.take((songs.size * config.enjoyedPoolShare).toInt())
        draw(enjoyed(half, events, listDay.startEpochMs), config.enjoyedSeeds)
        draw(songs.take(config.distinctPool), config.seeds)
        return picked
    }

    /** Those of [songs] with a row from before [before] that was listened to for the needed share. */
    private fun enjoyed(
        songs: List<Song>,
        events: List<PlayEvent>,
        before: Long,
    ): List<Song> {
        val durations = songs.associate { it.id to it.durationMs }
        val ids = HashSet<SongId>()
        for (event in events) {
            val duration = durations[event.songId] ?: continue
            val listened = event.listenedMs >= duration * config.enjoyedListenedShare
            if (event.startedAtEpochMs < before && listened) ids += event.songId
        }
        return songs.filter { it.id in ids }
    }
}
