package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.SongArtistSource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace

internal fun suggestSong(
    id: Long,
    artist: Long = id,
    album: Long? = null,
) = Song(
    id = SongId(id),
    title = "Song $id",
    artistId = ArtistId(artist),
    artistName = "Artist $artist",
    albumId = album?.let(::AlbumId),
    albumTitle = album?.let { "Album $it" },
    albumArtist = null,
    trackNumber = null,
    discNumber = null,
    durationMs = 1_000,
    volumeName = "external_primary",
    path = "Music/$id.mp3",
    fileName = "$id.mp3",
    folderPath = "Music",
    dateAddedEpochSec = 0,
    contentUri = "content://media/external/audio/media/$id",
    hasCover = false,
)

internal class FakeSongArtists(
    private val library: List<Song> = emptyList(),
    private val featured: Map<Long, List<Long>> = emptyMap(),
) : SongArtistSource {
    val asked = mutableListOf<Collection<SongId>>()

    override suspend fun artistsOf(songs: Collection<SongId>): Map<SongId, SongArtists> {
        asked += songs.toList()
        return songs.associateWith { id ->
            SongArtists(
                main = library.first { it.id == id }.artistId,
                featured = featured[id.value].orEmpty().map(::ArtistId),
            )
        }
    }
}

internal fun contextOf(
    members: List<Song>,
    dismissed: List<Song> = emptyList(),
    featured: Map<SongId, List<Long>> = emptyMap(),
    songScores: Map<SongId, Double> = emptyMap(),
    artistScores: Map<ArtistId, Double> = emptyMap(),
): SuggestionContext {
    val artists =
        (members + dismissed).associate { song ->
            song.id to SongArtists(song.artistId, featured[song.id].orEmpty().map(::ArtistId))
        }
    return SuggestionContext(members, dismissed, artists, songScores, artistScores)
}

internal class FixedSound(
    vararg points: Pair<Long, Double>,
) : SoundVectorSource {
    private val space =
        SoundSpace(
            songIds = LongArray(points.size) { points[it].first },
            dim = 1,
            values = FloatArray(points.size) { points[it].second.toFloat() },
        )
    var reads = 0
        private set

    override suspend fun space(): SoundSpace {
        reads++
        return space
    }
}
