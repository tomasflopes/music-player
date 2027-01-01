package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

class FakeCoverStore(
    var albums: List<CoverlessAlbum> = emptyList(),
) : AlbumCoverStore {
    val covers = mutableMapOf<AlbumId, AlbumCover>()

    override suspend fun coverlessAlbums() = albums.map { it.copy(cover = covers[it.id] ?: it.cover) }

    override suspend fun get(id: AlbumId) = covers[id]

    override suspend fun put(
        id: AlbumId,
        cover: AlbumCover,
    ) {
        covers[id] = cover
    }

    override suspend fun putUnlessChosen(covers: Map<AlbumId, AlbumCover>): List<AlbumCover> {
        val (rejected, accepted) =
            covers.entries.partition {
                this.covers[it.key]?.kind in listOf(AlbumCoverKind.CHOSEN, AlbumCoverKind.HIDDEN)
            }
        accepted.forEach { put(it.key, it.value) }
        return rejected.map { it.value }
    }

    override suspend fun remove(id: AlbumId) {
        covers.remove(id)
    }

    override suspend fun all() = covers.values.toList()

    override suspend fun forgetDeparted() = Unit

    override fun observeChanges(): Flow<Unit> = emptyFlow()

    override fun observeProgress(): Flow<AlbumCoverProgress> = emptyFlow()
}

class FakeCoverFiles : AlbumCoverFiles {
    val files = mutableMapOf<Pair<AlbumCoverKind, String>, ByteArray>()
    var broken = false
    private var next = 0

    override suspend fun save(
        bytes: ByteArray,
        kind: AlbumCoverKind,
    ): String? {
        if (broken) return null
        val name = "file${next++}"
        files[kind to name] = bytes
        return name
    }

    override fun exists(
        kind: AlbumCoverKind,
        fileName: String,
    ) = (kind to fileName) in files

    override fun delete(
        kind: AlbumCoverKind,
        fileName: String,
    ) {
        files.remove(kind to fileName)
    }

    override fun olderThan(
        kind: AlbumCoverKind,
        ageMs: Long,
    ) = files.keys.filter { it.first == kind }.map { it.second }
}

class FakeDeezer : DeezerAlbumClient {
    var albums: (String) -> String? = { NOTHING }
    var artists: () -> String? = { NOTHING }
    var listed: (Long) -> String? = { NOTHING }
    val albumQueries = mutableListOf<String>()
    val artistQueries = mutableListOf<String>()
    val lists = mutableListOf<Long>()
    var tracks: (Long, Int) -> String? = { _, _ -> NOTHING }
    val trackRequests = mutableListOf<Pair<Long, Int>>()

    override suspend fun albumTracks(
        albumId: Long,
        limit: Int,
        index: Int,
    ): String? {
        trackRequests += albumId to index
        return tracks(albumId, index)
    }

    override suspend fun searchAlbums(
        query: String,
        limit: Int,
    ): String? {
        albumQueries += query
        return albums(query)
    }

    override suspend fun searchArtists(
        query: String,
        limit: Int,
    ): String? {
        artistQueries += query
        return artists()
    }

    override suspend fun artistAlbums(
        artistId: Long,
        limit: Int,
    ): String? {
        lists += artistId
        return listed(artistId)
    }
}

const val NOTHING = """{"data":[]}"""

fun artistsJson(vararg artists: Pair<Long, String>) =
    artists.joinToString(",", """{"data":[""", "]}") { """{"id":${it.first},"name":"${it.second}"}""" }

fun listJson(vararg titles: String) =
    titles.joinToString(",", """{"data":[""", "]}") { """{"title":"$it","cover_xl":"cover of $it"}""" }
