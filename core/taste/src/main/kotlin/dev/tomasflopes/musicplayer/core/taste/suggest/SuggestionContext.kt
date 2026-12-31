package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.SongId
import kotlin.math.ln

class SuggestionContext(
    val members: List<Song>,
    val dismissed: List<Song>,
    private val artists: Map<SongId, SongArtists> = emptyMap(),
    private val songScores: Map<SongId, Double> = emptyMap(),
    private val artistScores: Map<ArtistId, Double> = emptyMap(),
) {
    val memberMainArtists: Map<ArtistId, Int> = members.groupingBy { it.artistId }.eachCount()

    val memberArtists: Map<ArtistId, Int> = members.flatMap(::artistIdsOf).groupingBy { it }.eachCount()

    val memberAlbums: Map<AlbumId, Int> = members.mapNotNull { it.albumId }.groupingBy { it }.eachCount()

    val dismissedMainArtists: Map<ArtistId, Int> = dismissed.groupingBy { it.artistId }.eachCount()

    val dismissedAlbums: Map<AlbumId, Int> = dismissed.mapNotNull { it.albumId }.groupingBy { it }.eachCount()

    fun artistIdsOf(song: Song): List<ArtistId> {
        val known = artists[song.id]
        return (listOf(known?.main ?: song.artistId) + known?.featured.orEmpty()).distinct()
    }

    fun songScore(id: SongId): Double = songScores[id] ?: 0.0

    fun artistScore(id: ArtistId): Double = artistScores[id] ?: 0.0
}

internal fun repeatBoost(count: Int): Double = if (count <= 0) 0.0 else 1.0 + ln(count.toDouble())
