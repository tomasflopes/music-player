package dev.tomasflopes.musicplayer.core.analysis.fixtures

import dev.tomasflopes.musicplayer.core.analysis.RawSoundProfile
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.PlaylistAddEvent
import dev.tomasflopes.musicplayer.core.model.log.SearchEvent
import dev.tomasflopes.musicplayer.core.model.log.SearchItemType
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import kotlin.math.pow
import kotlin.random.Random

/** The sizes and habits behind [FullSizeLog]. */
data class FullSizeLogConfig(
    val seed: Int = 20_261_230,
    val songs: Int = 14_000,
    val artists: Int = 900,
    val albums: Int = 1_400,
    val favourites: Int = 400,
    val favouriteShare: Double = 0.65,
    /** Above 1 makes the first favourites much more played than the last. */
    val favouriteSkew: Double = 2.0,
    val playsPerDay: Int = 110,
    val quietDayShare: Double = 0.1,
    val skipShare: Double = 0.22,
    val stoppedShare: Double = 0.03,
    val burstShare: Double = 0.1,
)

/**
 * An invented library with sound profiles and a plausible listening log of [rows] rows that ends at [nowEpochMs]
 * (task D4): favourites played often and a long tail, skips, browsing bursts, every source and quiet days. The same
 * seed gives the same data. Nothing in it comes from a real library.
 */
class FullSizeLog(
    val rows: Int,
    val nowEpochMs: Long,
    val config: FullSizeLogConfig = FullSizeLogConfig(),
) {
    private val random = Random(config.seed)

    val songs: List<Song> = List(config.songs) { song(it) }

    /** Invented feature values, one profile per song. */
    val profiles: List<RawSoundProfile> = songs.map { profile(it) }

    private val favourites: List<Song> = songs.shuffled(random).take(config.favourites)

    /** Oldest first, exactly [rows] of them. */
    val plays: List<PlayEvent> = log()

    val playlistAdds: List<PlaylistAddEvent> =
        List(rows / ROWS_PER_PLAYLIST_ADD) {
            val play = plays.random(random)
            PlaylistAddEvent(play.songId, 1L + random.nextInt(PLAYLISTS), play.startedAtEpochMs)
        }

    val searches: List<SearchEvent> =
        List(rows / ROWS_PER_SEARCH) {
            val play = plays.random(random)
            SearchEvent("query $it", SearchItemType.SONG, play.songId.value, play.startedAtEpochMs)
        }

    private fun song(index: Int): Song {
        val id = index + 1L
        val albumId = 1L + index % config.albums
        // An album belongs to one artist; squaring gives some artists more albums than others.
        val artistId = 1L + (albumId * albumId) % config.artists
        return Song(
            id = SongId(id),
            title = "Invented title $id",
            artistId = ArtistId(artistId),
            artistName = "Invented artist $artistId",
            albumId = AlbumId(albumId),
            albumTitle = "Invented album $albumId",
            albumArtist = "Invented artist $artistId",
            trackNumber = 1 + index / config.albums,
            discNumber = 1,
            durationMs = MIN_DURATION_MS + random.nextLong(DURATION_SPREAD_MS),
            volumeName = "external_primary",
            path = "Music/Album $albumId/Invented $id.mp3",
            fileName = "Invented $id.mp3",
            folderPath = "Music/Album $albumId",
            dateAddedEpochSec = nowEpochMs / MS_PER_SECOND - random.nextLong(ADDED_SPREAD_SEC),
            contentUri = "content://media/external/audio/media/$id",
            hasCover = true,
        )
    }

    private fun profile(song: Song): RawSoundProfile {
        val fixed = FloatArray(SoundProfile.FIXED_SIZE) { random.nextFloat() }
        fixed[SoundProfile.TEMPO] = MIN_TEMPO + random.nextFloat() * TEMPO_SPREAD
        fixed[SoundProfile.MEAN_LOUDNESS] = MIN_LOUDNESS + random.nextFloat() * LOUDNESS_SPREAD
        return RawSoundProfile(song.id.value, fixed)
    }

    /** Walks back one day at a time from now until there are [rows] rows. */
    private fun log(): List<PlayEvent> {
        val log = ArrayList<PlayEvent>(rows)
        var dayStart = nowEpochMs - MS_PER_DAY
        while (log.size < rows) {
            if (random.nextDouble() >= config.quietDayShare) log += day(dayStart).take(rows - log.size)
            dayStart -= MS_PER_DAY
        }
        return log.sortedBy { it.startedAtEpochMs }
    }

    private fun day(dayStart: Long): List<PlayEvent> {
        val wanted = config.playsPerDay / 2 + random.nextInt(config.playsPerDay + 1)
        val sessions = 2 + random.nextInt(MAX_EXTRA_SESSIONS)
        return (0 until sessions).flatMap { index ->
            session(dayStart + index * (MS_PER_DAY / sessions), wanted / sessions)
        }
    }

    private fun session(
        start: Long,
        length: Int,
    ): List<PlayEvent> {
        val source = PlaySource.entries[random.nextInt(PlaySource.entries.size)]
        val burst = if (random.nextDouble() < config.burstShare) MIN_BURST + random.nextInt(MIN_BURST) else 0
        var at = start
        return List(length) { index ->
            val event = play(at, source, browsing = index < burst, first = index == 0)
            at += event.listenedMs + GAP_MS
            event
        }
    }

    private fun play(
        at: Long,
        source: PlaySource,
        browsing: Boolean,
        first: Boolean,
    ): PlayEvent {
        val song = pick()
        val draw = random.nextDouble()
        val ended =
            when {
                browsing || draw < config.skipShare -> EndedBy.SKIPPED
                draw < config.skipShare + config.stoppedShare -> EndedBy.STOPPED
                else -> EndedBy.COMPLETED
            }
        val listened =
            when {
                browsing -> MS_PER_SECOND + random.nextLong(BURST_LISTEN_MS)
                ended == EndedBy.COMPLETED -> song.durationMs
                else -> random.nextLong(song.durationMs)
            }
        return PlayEvent(
            songId = song.id,
            startedAtEpochMs = at,
            listenedMs = listened,
            songDurationMs = song.durationMs,
            endedBy = ended,
            source = source,
            startedBy = startedBy(first, browsing),
            shuffle = source == PlaySource.SHUFFLE_ALL || source == PlaySource.ARTIST_SHUFFLE,
            mixId = if (source == PlaySource.MIX) 1L + random.nextInt(MIXES) else null,
            playlistId = if (source == PlaySource.PLAYLIST) 1L + random.nextInt(PLAYLISTS) else null,
        )
    }

    private fun startedBy(
        first: Boolean,
        browsing: Boolean,
    ): StartedBy =
        when {
            first -> StartedBy.PICKED
            browsing -> StartedBy.NAV
            else -> StartedBy.AUTO
        }

    private fun pick(): Song =
        if (random.nextDouble() < config.favouriteShare) {
            favourites[(random.nextDouble().pow(config.favouriteSkew) * favourites.size).toInt()]
        } else {
            songs[random.nextInt(songs.size)]
        }

    private companion object {
        const val MS_PER_SECOND = 1_000L
        const val MS_PER_DAY = 86_400_000L
        const val MIN_DURATION_MS = 130_000L
        const val DURATION_SPREAD_MS = 180_000L
        const val ADDED_SPREAD_SEC = 63_000_000L
        const val MIN_TEMPO = 60f
        const val TEMPO_SPREAD = 120f
        const val MIN_LOUDNESS = 0.02f
        const val LOUDNESS_SPREAD = 0.4f
        const val MAX_EXTRA_SESSIONS = 4
        const val MIN_BURST = 5
        const val BURST_LISTEN_MS = 5_000L
        const val GAP_MS = 500L
        const val MIXES = 3
        const val PLAYLISTS = 20
        const val ROWS_PER_PLAYLIST_ADD = 40
        const val ROWS_PER_SEARCH = 25
    }
}
