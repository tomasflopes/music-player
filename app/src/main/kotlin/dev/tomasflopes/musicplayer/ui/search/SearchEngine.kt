package dev.tomasflopes.musicplayer.ui.search

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.SearchItemType
import dev.tomasflopes.musicplayer.core.search.SearchConfig
import dev.tomasflopes.musicplayer.core.search.SearchHit
import dev.tomasflopes.musicplayer.core.search.SearchIndex
import dev.tomasflopes.musicplayer.core.search.SearchResults
import dev.tomasflopes.musicplayer.core.search.Searcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LibrarySnapshot(
    val artists: List<Artist>,
    val albums: List<Album>,
    val songs: List<Song>,
    val features: Map<SongId, List<String>>,
)

interface SearchEngine {
    suspend fun search(query: String): SearchResults

    suspend fun searchAll(
        query: String,
        type: SearchItemType,
    ): List<SearchHit>

    fun song(id: SongId): Song?
}

fun interface SearchEngineFactory {
    suspend fun build(snapshot: LibrarySnapshot): SearchEngine
}

class CoreSearchEngineFactory(
    private val config: SearchConfig = SearchConfig(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : SearchEngineFactory {
    override suspend fun build(snapshot: LibrarySnapshot): SearchEngine =
        withContext(dispatcher) {
            val index = SearchIndex()
            index.rebuild(snapshot.artists, snapshot.albums, snapshot.songs, snapshot.features)
            CoreSearchEngine(index, Searcher(index, config), dispatcher)
        }
}

private class CoreSearchEngine(
    private val index: SearchIndex,
    private val searcher: Searcher,
    private val dispatcher: CoroutineDispatcher,
) : SearchEngine {
    override suspend fun search(query: String): SearchResults = withContext(dispatcher) { searcher.search(query) }

    override suspend fun searchAll(
        query: String,
        type: SearchItemType,
    ): List<SearchHit> = withContext(dispatcher) { searcher.searchAll(query, type) }

    override fun song(id: SongId): Song? = index.song(id.value)
}
