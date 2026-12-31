package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.fakes.FakePlayedSinceSource
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.RefillSignal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

internal val refillSongs: List<Song> =
    (1L..60L).map { testSong(it, artistId = it, title = "Title $it", artistName = "Artist $it") }

internal fun spaceOf(
    ids: List<Long> = refillSongs.map { it.id.value },
    level: ((Long) -> Float)? = null,
) = SoundSpace(
    ids.toLongArray(),
    1,
    ids.map { it.toFloat() }.toFloatArray(),
    level?.let { of -> ids.map(of).toFloatArray() },
)

internal fun refillLibrary(songs: List<Song> = refillSongs) =
    RefillLibrary(
        FakeSongReader(songs = songs),
        FakePlayedSinceSource(),
        Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC),
    )

internal fun refs(vararg ids: Long) = ids.map { id -> SongRef(SongId(id), ArtistId(id)) }

internal fun signal(
    seed: RefillSeed,
    queued: List<SongRef>,
    nonManualAhead: Int = 0,
    epoch: Int = 1,
    lastArtists: List<ArtistId> = emptyList(),
) = RefillSignal(seed, nonManualAhead, queued, lastArtists, epoch)
