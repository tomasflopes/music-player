package dev.tomasflopes.musicplayer.core.taste.artistmix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.ArtistMixConfig
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.lists.mix64
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class ArtistMixDays(
    private val config: ArtistMixConfig = ArtistMixConfig(),
) {
    fun artists(
        epochDay: Long,
        zone: ZoneId,
        library: List<Song>,
        space: SoundSpace,
        events: List<PlayEvent>,
    ): List<ArtistId> {
        val cycle = Math.floorDiv(epochDay, config.cycleDays.toLong())
        val start = LocalDate.ofEpochDay(cycle * config.cycleDays).atStartOfDay(zone).toInstant()
        val order = qualifying(library, space, events, start.toEpochMilli()).shuffled(Random(mix64(cycle)))
        val place = Math.floorMod(epochDay, config.cycleDays.toLong()).toInt() * config.perDay
        return List(minOf(config.perDay, order.size)) { order[(place + it) % order.size] }
    }

    private fun qualifying(
        library: List<Song>,
        space: SoundSpace,
        events: List<PlayEvent>,
        before: Long,
    ): List<ArtistId> {
        val byId = library.associateBy { it.id }
        val enjoyed = HashSet<SongId>()
        for (event in events) {
            val song = byId[event.songId] ?: continue
            val listened = event.listenedMs >= song.durationMs * config.enjoyedListenedShare
            if (event.startedAtEpochMs < before && listened) enjoyed += song.id
        }
        val profiled = library.filter { space.indexOf(it.id.value) >= 0 }.groupingBy { it.artistId }.eachCount()
        return enjoyed
            .map { byId.getValue(it) }
            .groupBy { it.artistId }
            .filter { (artist, songs) ->
                (profiled[artist] ?: 0) >= config.minSongs &&
                    songs.distinctBy { it.duplicateKey() }.size >= config.minEnjoyed
            }.keys
            .sortedBy { it.value }
    }
}
