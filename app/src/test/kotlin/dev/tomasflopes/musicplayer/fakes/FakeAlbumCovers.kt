package dev.tomasflopes.musicplayer.fakes

import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCover
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverStore
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.CoverlessAlbum
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTracks
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.UnnumberedAlbum
import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map

class FakeAlbumCovers :
    AlbumCoverSettings,
    AlbumCoverScheduler,
    AlbumCoverStore {
    override val mode = MutableStateFlow(OnlineMode.DEFAULT)
    override val running = MutableStateFlow(false)
    val progress = MutableStateFlow(AlbumCoverProgress(0, 0, 0))

    override suspend fun setMode(mode: OnlineMode) {
        this.mode.value = mode
    }

    override fun observeProgress(): Flow<AlbumCoverProgress> = progress

    override fun observeChanges(): Flow<Unit> = emptyFlow()

    override suspend fun request() = Unit

    override suspend fun settingChanged() = Unit

    override suspend fun coverlessAlbums() = emptyList<CoverlessAlbum>()

    override suspend fun get(id: AlbumId): AlbumCover? = null

    override suspend fun put(
        id: AlbumId,
        cover: AlbumCover,
    ) = Unit

    override suspend fun putUnlessChosen(covers: Map<AlbumId, AlbumCover>) = emptyList<AlbumCover>()

    override suspend fun remove(id: AlbumId) = Unit

    override suspend fun all() = emptyList<AlbumCover>()

    override suspend fun forgetDeparted() = Unit
}

class FakeAlbumTracks : AlbumTrackStore {
    val progress = MutableStateFlow(AlbumTrackProgress(0, 0))

    override suspend fun unnumberedAlbums() = emptyList<UnnumberedAlbum>()

    override suspend fun keep(albums: List<AlbumTracks>) = Unit

    override suspend fun forgetDeparted() = Unit

    override fun observeProgress(): Flow<AlbumTrackProgress> = progress

    val lookups = MutableStateFlow(emptyMap<AlbumId, TrackLookup>())

    override fun observeLookup(album: AlbumId): Flow<TrackLookup?> = lookups.map { it[album] }
}
