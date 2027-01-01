package dev.tomasflopes.musicplayer.ui.library.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackStore
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.disc
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.playFrom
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
class AlbumViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val songReader: SongReader,
        private val albumReader: AlbumReader,
        private val trackStore: AlbumTrackStore,
        private val onlineSettings: AlbumCoverSettings,
    ) : ViewModel() {
        private val albumId = MutableStateFlow<AlbumId?>(null)

        val state: StateFlow<AlbumUiState> =
            albumId
                .flatMapLatest { id -> if (id == null) flowOf(AlbumUiState.Loading) else render(id) }
                .stateIn(viewModelScope, WhileSubscribed, AlbumUiState.Loading)

        fun open(id: AlbumId) {
            albumId.value = id
        }

        fun onPlay() = start(startIndex = 0, shuffle = false, picked = false)

        fun onShuffle() = start(startIndex = 0, shuffle = true, picked = false)

        fun onTrackClick(index: Int) = start(startIndex = index, shuffle = false, picked = true)

        fun onPlayNext(song: Song) = playback.playNext(listOf(song.ref))

        fun onAddToQueue(song: Song) = playback.addToQueue(listOf(song.ref))

        private fun start(
            startIndex: Int,
            shuffle: Boolean,
            picked: Boolean,
        ) {
            val ready = state.value as? AlbumUiState.Ready ?: return
            playback.playFrom(ready.songs, startIndex, shuffle, PlaySource.ALBUM, picked)
        }

        private fun render(id: AlbumId): Flow<AlbumUiState> =
            combine(
                albumReader.observeAlbum(id),
                songReader.observeAlbumSongs(id),
                trackStore.observeLookup(id),
                onlineSettings.mode,
            ) { album, songs, lookup, mode ->
                if (album == null) {
                    AlbumUiState.NotFound
                } else {
                    val cover = songs.firstOrNull { it.id == album.coverSongId }
                    val order = albumOrderNotice(songs, lookup, online = mode != OnlineMode.OFF)
                    AlbumUiState.Ready(album, cover, songs, entriesOf(songs), order)
                }
            }

        private fun entriesOf(songs: List<Song>): List<AlbumEntry> {
            val headers =
                songs
                    .filterNot { it.afterNumbered }
                    .map { it.disc }
                    .distinct()
                    .size > 1
            return buildList {
                var lastDisc: Int? = null
                songs.forEachIndexed { index, song ->
                    if (headers && !song.afterNumbered && song.disc != lastDisc) {
                        lastDisc = song.disc
                        add(AlbumEntry.DiscHeader(song.disc))
                    }
                    add(AlbumEntry.Track(index, song))
                }
            }
        }
    }
