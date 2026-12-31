package dev.tomasflopes.musicplayer.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.artistShuffleSongs
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.SearchEvent
import dev.tomasflopes.musicplayer.core.model.log.SearchItemType
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.ArtistReader
import dev.tomasflopes.musicplayer.core.model.ports.SearchHistoryWriter
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongFeatureReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.search.AlbumHit
import dev.tomasflopes.musicplayer.core.search.ArtistHit
import dev.tomasflopes.musicplayer.core.search.SearchHit
import dev.tomasflopes.musicplayer.core.search.SearchResults
import dev.tomasflopes.musicplayer.core.search.SongHit
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@Suppress("LongParameterList") // Hilt dependency list
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val songReader: SongReader,
        artistReader: ArtistReader,
        albumReader: AlbumReader,
        private val featureReader: SongFeatureReader,
        private val history: SearchHistoryWriter,
        private val clock: Clock,
        settings: SettingsRepository,
        private val engineFactory: SearchEngineFactory,
        @SearchWorkDispatcher private val workDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val queryText = MutableStateFlow("")
        private val seeAllType = MutableStateFlow<SearchItemType?>(null)
        private val busy = MutableStateFlow(false)

        private val extendSingleSongs: StateFlow<Boolean> =
            settings.extendSingleSongs.stateIn(viewModelScope, SharingStarted.Eagerly, true)

        val query: StateFlow<String> = queryText.asStateFlow()

        val searching: StateFlow<Boolean> = busy.asStateFlow()

        private val engines: StateFlow<SearchEngine?> =
            combine(artistReader.observeArtists(), albumReader.observeAlbums(), songReader.observeSongs(), ::Triple)
                .flowOn(workDispatcher)
                // The debounce lets the scanner's featured artists land first: they have no change signal.
                .debounce(REBUILD_DEBOUNCE_MS)
                .mapLatest { (artists, albums, songs) ->
                    engineFactory.build(LibrarySnapshot(artists, albums, songs, featureReader.all()))
                }.stateIn(viewModelScope, SharingStarted.Lazily, null)

        val state: StateFlow<SearchUiState> =
            combine(queryText, seeAllType, engines, ::Triple)
                .transformLatest { (text, allType, engine) ->
                    busy.value = text.isNotBlank() && engine != null
                    try {
                        emit(render(text, allType, engine))
                    } finally {
                        busy.value = false
                    }
                }.stateIn(viewModelScope, WhileSubscribed, SearchUiState.Idle)

        fun onQueryChange(text: String) {
            queryText.value = text
            if (text.isBlank()) seeAllType.value = null
        }

        fun onSeeAll(type: SearchItemType) {
            seeAllType.value = type
        }

        fun onCloseSeeAll() {
            seeAllType.value = null
        }

        fun onPlayTop(item: SearchItem) = choose(item, shuffle = false)

        fun onShuffleTop(item: SearchItem) = choose(item, shuffle = true)

        fun onPlayNext(song: Song) = playback.playNext(listOf(song.ref))

        fun onAddToQueue(song: Song) = playback.addToQueue(listOf(song.ref))

        fun onOpenResult(item: SearchItem) {
            viewModelScope.launch { log(item) }
        }

        fun onSongClick(index: Int) {
            val shown = shownSongs()
            val song = shown.getOrNull(index) ?: return
            viewModelScope.launch {
                playback.play(songRequest(song, shown, index))
                log(SongItem(song))
            }
        }

        private fun choose(
            item: SearchItem,
            shuffle: Boolean,
        ) {
            viewModelScope.launch {
                when (item) {
                    is ArtistItem -> {
                        val own = songReader.observeArtistSongs(item.artist.id).firstOrNull().orEmpty()
                        val songs =
                            if (shuffle) {
                                val featured = songReader.observeFeaturedOn(item.artist.id).firstOrNull().orEmpty()
                                artistShuffleSongs(own, featured)
                            } else {
                                own
                            }
                        playList(songs, shuffle, if (shuffle) PlaySource.ARTIST_SHUFFLE else PlaySource.ARTIST)
                    }
                    is AlbumItem -> {
                        val songs = songReader.observeAlbumSongs(item.album.id).firstOrNull().orEmpty()
                        playList(songs, shuffle, PlaySource.ALBUM)
                    }
                    is SongItem -> playback.play(songRequest(item.song, listOf(item.song), 0))
                }
                log(item)
            }
        }

        private fun songRequest(
            song: Song,
            shown: List<Song>,
            index: Int,
        ): PlayRequest =
            if (extendSingleSongs.value) {
                PlayRequest(
                    listOf(song.ref),
                    0,
                    shuffle = false,
                    PlaySource.SEARCH,
                    picked = true,
                    seed = RefillSeed.Song(song.id.value),
                )
            } else {
                PlayRequest(shown.map { it.ref }, index, shuffle = false, PlaySource.SEARCH, picked = true)
            }

        private fun playList(
            songs: List<Song>,
            shuffle: Boolean,
            source: PlaySource,
        ) {
            if (songs.isEmpty()) return
            playback.play(PlayRequest(songs.map { it.ref }, 0, shuffle, source, picked = false))
        }

        private suspend fun log(item: SearchItem) {
            history.append(SearchEvent(queryText.value.trim(), item.type, item.id, clock.millis()))
        }

        private fun shownSongs(): List<Song> =
            when (val shown = state.value) {
                is SearchUiState.Results -> shown.sections.songs.map { it.song }
                is SearchUiState.SeeAll -> shown.items.filterIsInstance<SongItem>().map { it.song }
                else -> emptyList()
            }

        private suspend fun render(
            text: String,
            allType: SearchItemType?,
            engine: SearchEngine?,
        ): SearchUiState =
            when {
                text.isBlank() -> SearchUiState.Idle
                engine == null -> SearchUiState.Indexing
                allType != null -> {
                    val items = engine.searchAll(text, allType).map { it.toItem(engine) }
                    if (items.isEmpty()) SearchUiState.NoResults(text) else SearchUiState.SeeAll(allType, items)
                }
                else -> engine.search(text).toState(engine)
            }

        private fun SearchResults.toState(engine: SearchEngine): SearchUiState {
            val topHit = top ?: return SearchUiState.NoResults(this.query)
            return SearchUiState.Results(
                SearchSections(
                    top = topHit.toItem(engine),
                    artists = artists.map { ArtistItem(it.artist) },
                    albums = albums.map { it.toAlbumItem(engine) },
                    songs = songs.map { SongItem(it.song) },
                    moreArtists = moreArtists,
                    moreAlbums = moreAlbums,
                    moreSongs = moreSongs,
                ),
            )
        }

        private fun SearchHit.toItem(engine: SearchEngine): SearchItem =
            when (this) {
                is ArtistHit -> ArtistItem(artist)
                is AlbumHit -> toAlbumItem(engine)
                is SongHit -> SongItem(song)
            }

        private fun AlbumHit.toAlbumItem(engine: SearchEngine) = AlbumItem(album, album.coverSongId?.let(engine::song))

        private companion object {
            const val REBUILD_DEBOUNCE_MS = 300L
        }
    }
