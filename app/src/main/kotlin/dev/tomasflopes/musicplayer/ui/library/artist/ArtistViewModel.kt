package dev.tomasflopes.musicplayer.ui.library.artist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.artistShuffleSongs
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.ArtistReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.library.albums.AlbumListItem
import dev.tomasflopes.musicplayer.ui.library.albums.withCovers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArtistViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val songReader: SongReader,
        private val artistReader: ArtistReader,
        private val albumReader: AlbumReader,
    ) : ViewModel() {
        private val artistId = MutableStateFlow<ArtistId?>(null)

        val state: StateFlow<ArtistUiState> =
            artistId
                .flatMapLatest { id -> if (id == null) flowOf(ArtistUiState.Loading) else render(id) }
                .stateIn(viewModelScope, WhileSubscribed, ArtistUiState.Loading)

        fun open(id: ArtistId) {
            artistId.value = id
        }

        fun onPlay() = playOwn(startIndex = 0, shuffle = false, picked = false)

        fun onShuffle() {
            val ready = state.value as? ArtistUiState.Ready ?: return
            val songs = artistShuffleSongs(ready.songs, ready.featuredOn)
            send(songs, 0, shuffle = true, PlaySource.ARTIST_SHUFFLE, picked = false)
        }

        fun onSongClick(index: Int) = playOwn(startIndex = index, shuffle = false, picked = true)

        fun onFeaturedClick(index: Int) {
            val ready = state.value as? ArtistUiState.Ready ?: return
            send(ready.featuredOn, index, shuffle = false, PlaySource.ARTIST, picked = true)
        }

        fun onPlayNext(song: Song) = playback.playNext(listOf(song.ref))

        fun onAddToQueue(song: Song) = playback.addToQueue(listOf(song.ref))

        private fun playOwn(
            startIndex: Int,
            shuffle: Boolean,
            picked: Boolean,
        ) {
            val ready = state.value as? ArtistUiState.Ready ?: return
            val source = PlaySource.ARTIST.withShuffle(shuffle)
            send(ready.songs, startIndex, shuffle, source, picked)
        }

        private fun send(
            songs: List<Song>,
            startIndex: Int,
            shuffle: Boolean,
            source: PlaySource,
            picked: Boolean,
        ) {
            if (startIndex !in songs.indices) return
            playback.play(PlayRequest(songs.map { it.ref }, startIndex, shuffle, source, picked))
        }

        private fun render(id: ArtistId): Flow<ArtistUiState> =
            combine(
                artistReader.observeArtist(id),
                songReader.observeArtistSongs(id),
                albumReader.observeArtistAlbums(id),
                songReader.observeFeaturedOn(id),
            ) { artist, songs, albums, featuredOn ->
                if (artist == null) {
                    ArtistUiState.NotFound
                } else {
                    val covered = songReader.withCovers(albums)
                    ArtistUiState.Ready(artist, songs, featuredOn, entriesOf(covered, songs, featuredOn))
                }
            }

        private fun entriesOf(
            albums: List<AlbumListItem>,
            songs: List<Song>,
            featuredOn: List<Song>,
        ): List<ArtistEntry> =
            buildList {
                if (albums.isNotEmpty()) {
                    add(ArtistEntry.Header(ArtistSection.ALBUMS))
                    add(ArtistEntry.Albums(albums))
                }
                if (songs.isNotEmpty()) {
                    add(ArtistEntry.Header(ArtistSection.SONGS))
                    songs.forEachIndexed { index, song -> add(ArtistEntry.Track(index, song)) }
                }
                if (featuredOn.isNotEmpty()) {
                    add(ArtistEntry.Header(ArtistSection.FEATURED_ON))
                    featuredOn.forEachIndexed { index, song -> add(ArtistEntry.Featured(index, song)) }
                }
            }
    }
