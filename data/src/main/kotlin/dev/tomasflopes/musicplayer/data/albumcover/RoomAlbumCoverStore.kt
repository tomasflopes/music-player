package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCover
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverKind
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverStore
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.CoverlessAlbum
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.data.db.dao.AlbumCoverDao
import dev.tomasflopes.musicplayer.data.db.entity.AlbumCoverEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val CHOICES = listOf(AlbumCoverKind.CHOSEN.name, AlbumCoverKind.HIDDEN.name)
private val REFETCHABLE = listOf(AlbumCoverKind.FETCHED.name, AlbumCoverKind.NONE_FOUND.name)

private fun cover(
    kind: String?,
    fileName: String?,
    checkedAt: Long?,
): AlbumCover? =
    AlbumCoverKind.entries.firstOrNull { it.name == kind }?.let { AlbumCover(it, fileName, checkedAt ?: 0) }

private fun AlbumCover.entity(id: AlbumId) = AlbumCoverEntity(id.value, kind.name, fileName, checkedAtMs)

class RoomAlbumCoverStore(
    private val dao: AlbumCoverDao,
) : AlbumCoverStore {
    override suspend fun coverlessAlbums(): List<CoverlessAlbum> {
        val plays = dao.plays().associate { it.albumId to it.plays }
        return dao
            .coverless()
            .groupBy { it.id }
            .values
            .map { rows ->
                val first = rows.first()
                CoverlessAlbum(
                    AlbumId(first.id),
                    first.title,
                    first.albumArtist,
                    rows.map { it.songArtist }.distinct(),
                    cover(first.kind, first.fileName, first.checkedAt),
                )
            }.sortedByDescending { plays[it.id.value] ?: 0 }
    }

    override suspend fun get(id: AlbumId): AlbumCover? =
        dao.get(id.value)?.let { cover(it.kind, it.fileName, it.checkedAt) }

    override suspend fun put(
        id: AlbumId,
        cover: AlbumCover,
    ) = dao.put(cover.entity(id))

    override suspend fun putUnlessChosen(covers: Map<AlbumId, AlbumCover>): List<AlbumCover> =
        dao
            .putUnlessChosen(covers.map { (id, cover) -> cover.entity(id) }, CHOICES)
            .mapNotNull { cover(it.kind, it.fileName, it.checkedAt) }

    override suspend fun remove(id: AlbumId) = dao.remove(id.value)

    override suspend fun all(): List<AlbumCover> = dao.all().mapNotNull { cover(it.kind, it.fileName, it.checkedAt) }

    override suspend fun forgetDeparted() = dao.removeDeparted(REFETCHABLE)

    override fun observeChanges(): Flow<Unit> = dao.observeStamp().distinctUntilChanged().map { }

    override fun observeProgress(): Flow<AlbumCoverProgress> =
        dao.observeProgress().map { AlbumCoverProgress(it.total, it.checked, it.found) }.distinctUntilChanged()
}
