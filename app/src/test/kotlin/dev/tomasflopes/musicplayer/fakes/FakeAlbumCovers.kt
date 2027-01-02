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
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.KnownAlbum
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.LibrarySong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingSongStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingSongs
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackMatch
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.UnnumberedAlbum
import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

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

class FakeMissingSongStore : MissingSongStore {
    val known = MutableStateFlow(emptyList<KnownAlbum>())

    override fun observeKnown(album: AlbumId?): Flow<List<KnownAlbum>> =
        known.map { all -> all.filter { album == null || it.id == album } }

    override suspend fun songsBy(artistKeys: Set<String>) = emptyList<LibrarySong>()

    override suspend fun setHidden(
        album: AlbumId,
        trackId: Long,
        hidden: Boolean,
    ) = known.update { all ->
        all.map { known ->
            val unmatched = known.unmatched.map { if (it.trackId == trackId) it.copy(hidden = hidden) else it }
            if (known.id == album) known.copy(unmatched = unmatched) else known
        }
    }
}

fun fakeMissingSongs(store: MissingSongStore = FakeMissingSongStore()) =
    MissingSongs(store, { setOf(it) }, TrackMatch({ a, b -> a == b }, { setOf(it) }), Dispatchers.Unconfined)

class FakeAlbumTracks : AlbumTrackStore {
    val progress = MutableStateFlow(AlbumTrackProgress(0, 0))

    override suspend fun unnumberedAlbums() = emptyList<UnnumberedAlbum>()

    override suspend fun keep(albums: List<AlbumTracks>) = Unit

    override suspend fun forgetDeparted() = Unit

    override fun observeProgress(): Flow<AlbumTrackProgress> = progress

    val lookups = MutableStateFlow(emptyMap<AlbumId, TrackLookup>())

    override fun observeLookup(album: AlbumId): Flow<TrackLookup?> = lookups.map { it[album] }
}
