package dev.tomasflopes.musicplayer.fakes

import androidx.compose.runtime.Composable
import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoMode
import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoSettings
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Folder
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.SearchEvent
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.ArtistReader
import dev.tomasflopes.musicplayer.core.model.ports.FolderReader
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.ScanPhase
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.core.model.ports.SearchHistoryWriter
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongFeatureReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.QueueContent
import dev.tomasflopes.musicplayer.playback.RefillSignal
import dev.tomasflopes.musicplayer.playback.RemovedQueueEntry
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class Steered(
    val songs: List<SongRef>,
    val seed: RefillSeed,
    val source: PlaySource,
    val steering: Steering,
    val epoch: Int,
)

class FakePlaybackController : PlaybackController {
    val playbackState = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = playbackState
    val playbackPosition = MutableStateFlow(PlaybackPosition())
    override val position: Flow<PlaybackPosition> = playbackPosition
    val requests = mutableListOf<PlayRequest>()

    val playNextCalls = mutableListOf<List<SongRef>>()
    val addToQueueCalls = mutableListOf<List<SongRef>>()

    var togglePlayPauseCalls = 0
    var nextCalls = 0
    var previousCalls = 0
    var repeatCycles = 0
    val seeks = mutableListOf<Long>()
    val jumps = mutableListOf<Int>()
    val shuffleCalls = mutableListOf<Boolean>()

    var queue = QueueContent(emptyList(), emptySet())

    override fun queueContent(): QueueContent = queue

    override fun play(request: PlayRequest) {
        requests += request
    }

    override fun playNext(songs: List<SongRef>) {
        playNextCalls += songs
    }

    override fun addToQueue(songs: List<SongRef>) {
        addToQueueCalls += songs
    }

    data class AppendedBatch(
        val songs: List<SongRef>,
        val seed: RefillSeed,
        val epoch: Int,
        val source: PlaySource,
    )

    val appendedBatches = mutableListOf<AppendedBatch>()

    override fun appendBatch(
        songs: List<SongRef>,
        seed: RefillSeed,
        epoch: Int,
        source: PlaySource,
    ) {
        appendedBatches += AppendedBatch(songs, seed, epoch, source)
    }

    var steerable: RefillSignal? = null
    val steered = mutableListOf<Steered>()
    var undoneSteers = 0

    override fun steerSignal(): RefillSignal? = steerable

    override fun steer(
        songs: List<SongRef>,
        seed: RefillSeed,
        source: PlaySource,
        steering: Steering,
        epoch: Int,
    ) {
        steered += Steered(songs, seed, source, steering, epoch)
    }

    override fun undoSteer() {
        undoneSteers++
    }

    override fun togglePlayPause() {
        togglePlayPauseCalls++
    }

    override fun next() {
        nextCalls++
    }

    override fun previous() {
        previousCalls++
    }

    override fun seekTo(positionMs: Long) {
        seeks += positionMs
    }

    override fun jumpToUpcoming(index: Int) {
        jumps += index
    }

    val queueJumps = mutableListOf<Pair<Int, SongId>>()
    val removals = mutableListOf<Pair<Int, SongId>>()
    val restored = mutableListOf<RemovedQueueEntry>()

    override fun jumpToQueueIndex(
        index: Int,
        songId: SongId,
    ) {
        queueJumps += index to songId
    }

    override fun removeFromQueue(
        index: Int,
        songId: SongId,
    ): RemovedQueueEntry? {
        removals += index to songId
        return RemovedQueueEntry(
            index = index,
            ref = SongRef(songId, ArtistId(1)),
            source = PlaySource.QUEUE,
            manual = false,
            playlistId = null,
            wasCurrent = false,
            positionMs = 0,
            wasPlaying = false,
        )
    }

    override fun restoreToQueue(entry: RemovedQueueEntry) {
        restored += entry
    }

    data class Move(
        val from: Int,
        val to: Int,
        val songId: SongId,
    )

    val moves = mutableListOf<Move>()

    override fun moveInQueue(
        from: Int,
        to: Int,
        songId: SongId,
    ) {
        moves += Move(from, to, songId)
    }

    override fun setShuffle(on: Boolean) {
        shuffleCalls += on
    }

    override fun cycleRepeatMode() {
        repeatCycles++
    }
}

class FakeSongReader(
    private val refs: List<SongRef> = emptyList(),
    songs: List<Song> = emptyList(),
    private val artistSongs: Map<ArtistId, List<Song>> = emptyMap(),
    private val albumSongs: Map<AlbumId, List<Song>> = emptyMap(),
    private val featuredOn: Map<ArtistId, List<Song>> = emptyMap(),
    private val folderSongs: Map<String, List<Song>> = emptyMap(),
) : SongReader {
    val library = MutableStateFlow(songs)

    override fun observeSongs(): Flow<List<Song>> = library

    override fun observeAddedSince(epochSec: Long): Flow<List<Song>> =
        library.map { list ->
            list
                .filter { it.dateAddedEpochSec >= epochSec }
                .sortedByDescending { it.dateAddedEpochSec }
        }

    override fun observeAlbumSongs(id: AlbumId): Flow<List<Song>> = flowOf(albumSongs[id].orEmpty())

    override fun observeArtistSongs(id: ArtistId): Flow<List<Song>> = flowOf(artistSongs[id].orEmpty())

    override fun observeFeaturedOn(id: ArtistId): Flow<List<Song>> = flowOf(featuredOn[id].orEmpty())

    override fun observeFolderSongs(folderPath: String): Flow<List<Song>> = flowOf(folderSongs[folderPath].orEmpty())

    override suspend fun songsByIds(ids: List<SongId>): List<Song> {
        val byId = library.value.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    override suspend fun allSongRefs(): List<SongRef> = refs
}

class FakeArtistReader(
    artists: List<Artist> = emptyList(),
) : ArtistReader {
    val library = MutableStateFlow(artists)

    override fun observeArtists(): Flow<List<Artist>> = library

    override fun observeArtist(id: ArtistId): Flow<Artist?> = library.map { list -> list.firstOrNull { it.id == id } }
}

class FakeAlbumReader(
    albums: List<Album> = emptyList(),
    private val artistAlbums: Map<ArtistId, List<Album>> = emptyMap(),
) : AlbumReader {
    val library = MutableStateFlow(albums)

    override fun observeAlbums(): Flow<List<Album>> = library

    override fun observeAlbum(id: AlbumId): Flow<Album?> = library.map { list -> list.firstOrNull { it.id == id } }

    override fun observeArtistAlbums(id: ArtistId): Flow<List<Album>> = flowOf(artistAlbums[id].orEmpty())
}

class FakeFolderReader(
    private val children: Map<String?, List<Folder>> = emptyMap(),
) : FolderReader {
    override fun observeChildren(parentPath: String?): Flow<List<Folder>> = flowOf(children[parentPath].orEmpty())
}

class FakeSongFeatureReader(
    var features: Map<SongId, List<String>> = emptyMap(),
) : SongFeatureReader {
    override suspend fun namesFor(songId: SongId): List<String> = features[songId].orEmpty()

    override suspend fun all(): Map<SongId, List<String>> = features
}

class FakeSearchHistoryWriter : SearchHistoryWriter {
    val events = mutableListOf<SearchEvent>()

    override suspend fun append(event: SearchEvent) {
        events += event
    }
}

class FakeSettingsRepository : SettingsRepository {
    val root = MutableStateFlow<MusicRoot?>(null)
    override val musicRoot: Flow<MusicRoot?> = root

    val days = MutableStateFlow(20)
    override val recentlyAddedDays: Flow<Int> = days

    val savedDays = mutableListOf<Int>()

    override suspend fun setMusicRoot(root: MusicRoot) {
        this.root.value = root
    }

    override suspend fun setRecentlyAddedDays(days: Int) {
        savedDays += days
        this.days.value = days
    }

    val crossfadeSettings = MutableStateFlow(CrossfadeSettings())
    override val crossfade: Flow<CrossfadeSettings> = crossfadeSettings

    override suspend fun setCrossfade(settings: CrossfadeSettings) {
        crossfadeSettings.value = settings.coerced()
    }

    val extendSingleSongsOn = MutableStateFlow(true)
    override val extendSingleSongs: Flow<Boolean> = extendSingleSongsOn

    override suspend fun setExtendSingleSongs(on: Boolean) {
        extendSingleSongsOn.value = on
    }
}

class FakeArtistPhotoSettings : ArtistPhotoSettings {
    val current = MutableStateFlow(ArtistPhotoMode.DEFAULT)
    override val mode: Flow<ArtistPhotoMode> = current

    override suspend fun setMode(mode: ArtistPhotoMode) {
        current.value = mode
    }
}

class FakeDynamicListProvider(
    override val id: String,
    override val order: Int = 0,
    override val title: String = id,
    override val playSource: PlaySource = PlaySource.MIX,
    songs: List<Song> = emptyList(),
    override val showWhenEmpty: Boolean = true,
    override val helperOrder: Int? = null,
) : DynamicListProvider {
    val list = MutableStateFlow(songs)

    var holds = 0
        private set

    override fun songs(): Flow<List<Song>> = list

    override fun hold(): AutoCloseable {
        holds++
        return AutoCloseable { holds-- }
    }
}

class FakeHomeSection(
    override val id: String,
    override val order: Int = 0,
) : HomeSection {
    @Composable
    override fun Content(onNavigate: (String) -> Unit) = Unit
}

class FakeSettingsEntry(
    override val id: String,
    override val order: Int = 0,
    override val group: SettingsGroup = SettingsGroup.PLAYBACK,
) : SettingsEntry {
    @Composable
    override fun Content(onNavigate: (String) -> Unit) = Unit
}

class FakeScanController : LibraryScanController {
    val state = MutableStateFlow(ScanProgress(ScanPhase.IDLE, 0, 0))
    override val progress: StateFlow<ScanProgress> = state
    var scanRequests = 0

    override fun requestScan() {
        scanRequests++
    }
}
