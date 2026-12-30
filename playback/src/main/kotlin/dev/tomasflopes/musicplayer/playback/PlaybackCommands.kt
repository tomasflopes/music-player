package dev.tomasflopes.musicplayer.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering

/** The session commands the app's own controller sends to the service; the queue lives in the service. */
internal object PlaybackCommands {
    val play = SessionCommand("musicplayer.PLAY", Bundle.EMPTY)
    val playNext = SessionCommand("musicplayer.PLAY_NEXT", Bundle.EMPTY)
    val addToQueue = SessionCommand("musicplayer.ADD_TO_QUEUE", Bundle.EMPTY)
    val jumpToUpcoming = SessionCommand("musicplayer.JUMP_TO_UPCOMING", Bundle.EMPTY)
    val jumpToQueueIndex = SessionCommand("musicplayer.JUMP_TO_QUEUE_INDEX", Bundle.EMPTY)
    val removeFromQueue = SessionCommand("musicplayer.REMOVE_FROM_QUEUE", Bundle.EMPTY)
    val restoreToQueue = SessionCommand("musicplayer.RESTORE_TO_QUEUE", Bundle.EMPTY)
    val appendBatch = SessionCommand("musicplayer.APPEND_BATCH", Bundle.EMPTY)
    val moveInQueue = SessionCommand("musicplayer.MOVE_IN_QUEUE", Bundle.EMPTY)
    val steer = SessionCommand("musicplayer.STEER", Bundle.EMPTY)
    val undoSteer = SessionCommand("musicplayer.UNDO_STEER", Bundle.EMPTY)
    val all =
        listOf(
            play,
            playNext,
            addToQueue,
            jumpToUpcoming,
            jumpToQueueIndex,
            removeFromQueue,
            restoreToQueue,
            appendBatch,
            moveInQueue,
            steer,
            undoSteer,
        )

    private const val SONG_IDS = "songIds"
    private const val ARTIST_IDS = "artistIds"
    private const val START = "start"
    private const val SHUFFLE = "shuffle"
    private const val SOURCE = "source"
    private const val PICKED = "picked"
    private const val PLAYLIST_ID = "playlistId"
    private const val MIX_ID = "mixId"
    private const val SOLO_SEED = "soloSeed"
    private const val LANE_SEED = "laneSeed"
    private const val SEED_KIND = "seedKind"
    private const val SEED_ID = "seedId"
    private const val SEED_MIX = "mix"
    private const val SEED_SONG = "song"
    private const val SEED_DISCOVER = "discover"
    private const val SEED_SHUFFLE = "shuffle"
    private const val SEED_LANE = "lane"
    private const val EPOCH = "epoch"
    private const val LEVEL = "level"
    private const val ANCHOR = "anchor"
    private const val INDEX = "index"
    private const val TO = "to"
    private const val SONG_ID = "songId"
    private const val ARTIST_ID = "artistId"
    private const val MANUAL = "manual"
    private const val WAS_CURRENT = "wasCurrent"
    private const val POSITION = "positionMs"
    private const val WAS_PLAYING = "wasPlaying"

    fun bundleOf(refs: List<SongRef>) =
        Bundle().apply {
            putLongArray(SONG_IDS, LongArray(refs.size) { refs[it].songId.value })
            putLongArray(ARTIST_IDS, LongArray(refs.size) { refs[it].mainArtistId.value })
        }

    fun refsOf(bundle: Bundle): List<SongRef> {
        val songs = bundle.getLongArray(SONG_IDS)
        val artists = bundle.getLongArray(ARTIST_IDS)
        if (songs == null || artists == null) return emptyList()
        return songs.indices.map { SongRef(SongId(songs[it]), ArtistId(artists[it])) }
    }

    fun bundleOf(request: PlayRequest) =
        bundleOf(request.songs).apply {
            putInt(START, request.startIndex)
            putBoolean(SHUFFLE, request.shuffle)
            putString(SOURCE, request.source.wire)
            putBoolean(PICKED, request.picked)
            request.playlistId?.let { putLong(PLAYLIST_ID, it) }
            request.mixId?.let { putLong(MIX_ID, it) }
            request.soloSeed?.let { putLong(SOLO_SEED, it) }
            request.laneSeed?.let { putLong(LANE_SEED, it) }
        }

    fun requestOf(bundle: Bundle) =
        PlayRequest(
            songs = refsOf(bundle),
            startIndex = bundle.getInt(START),
            shuffle = bundle.getBoolean(SHUFFLE),
            source = PlaySource.fromWire(bundle.getString(SOURCE) ?: PlaySource.SONGS.wire),
            picked = bundle.getBoolean(PICKED),
            playlistId = if (bundle.containsKey(PLAYLIST_ID)) bundle.getLong(PLAYLIST_ID) else null,
            mixId = if (bundle.containsKey(MIX_ID)) bundle.getLong(MIX_ID) else null,
            soloSeed = if (bundle.containsKey(SOLO_SEED)) bundle.getLong(SOLO_SEED) else null,
            laneSeed = if (bundle.containsKey(LANE_SEED)) bundle.getLong(LANE_SEED) else null,
        )

    /** A refill batch (ADR 0078): the songs, what they extend, the queue epoch they were built for, their source. */
    fun bundleOf(
        songs: List<SongRef>,
        seed: RefillSeed,
        epoch: Int,
        source: PlaySource,
    ) = bundleOf(songs).apply {
        val (kind, id) =
            when (seed) {
                is RefillSeed.Mix -> SEED_MIX to seed.id
                is RefillSeed.Song -> SEED_SONG to seed.id
                is RefillSeed.Lane -> SEED_LANE to seed.day.packed()
                RefillSeed.Discover -> SEED_DISCOVER to 0L
                RefillSeed.Shuffle -> SEED_SHUFFLE to 0L
            }
        putString(SEED_KIND, kind)
        putLong(SEED_ID, id)
        putInt(EPOCH, epoch)
        putString(SOURCE, source.wire)
    }

    fun seedOf(bundle: Bundle): RefillSeed {
        val id = bundle.getLong(SEED_ID)
        return when (bundle.getString(SEED_KIND)) {
            SEED_MIX -> RefillSeed.Mix(id)
            SEED_LANE -> LaneDay.unpack(id)?.let(RefillSeed::Lane) ?: RefillSeed.Song(id)
            SEED_DISCOVER -> RefillSeed.Discover
            SEED_SHUFFLE -> RefillSeed.Shuffle
            else -> RefillSeed.Song(id)
        }
    }

    /** A steering swap (ADR 0147): a batch like a refill's, and the steering that goes with it. */
    fun bundleOf(
        songs: List<SongRef>,
        seed: RefillSeed,
        epoch: Int,
        source: PlaySource,
        steering: Steering,
    ) = bundleOf(songs, seed, epoch, source).apply {
        putDouble(LEVEL, steering.level)
        steering.anchor?.let { putLong(ANCHOR, it.value) }
    }

    fun steeringOf(bundle: Bundle) =
        Steering(
            level = bundle.getDouble(LEVEL),
            anchor = if (bundle.containsKey(ANCHOR)) SongId(bundle.getLong(ANCHOR)) else null,
        )

    fun epochOf(bundle: Bundle) = bundle.getInt(EPOCH)

    fun sourceOf(bundle: Bundle) = PlaySource.fromWire(bundle.getString(SOURCE) ?: PlaySource.RADIO.wire)

    fun bundleOf(index: Int) = Bundle().apply { putInt(INDEX, index) }

    fun indexOf(bundle: Bundle) = bundle.getInt(INDEX)

    /** A queue entry named by place and song, so a stale place is caught by the engine. */
    fun bundleOf(
        index: Int,
        songId: SongId,
    ) = bundleOf(index).apply { putLong(SONG_ID, songId.value) }

    fun songIdOf(bundle: Bundle) = SongId(bundle.getLong(SONG_ID))

    /** A reorder (ADR 0081): the place the song is at, the place it is dragged to, and the song. */
    fun bundleOf(
        from: Int,
        to: Int,
        songId: SongId,
    ) = bundleOf(from, songId).apply { putInt(TO, to) }

    fun toOf(bundle: Bundle) = bundle.getInt(TO)

    fun bundleOf(removed: RemovedQueueEntry) =
        bundleOf(removed.index, removed.ref.songId).apply {
            putLong(ARTIST_ID, removed.ref.mainArtistId.value)
            putString(SOURCE, removed.source.wire)
            putBoolean(MANUAL, removed.manual)
            removed.playlistId?.let { putLong(PLAYLIST_ID, it) }
            removed.mixId?.let { putLong(MIX_ID, it) }
            removed.soloSeed?.let { putLong(SOLO_SEED, it) }
            removed.laneSeed?.let { putLong(LANE_SEED, it) }
            putBoolean(WAS_CURRENT, removed.wasCurrent)
            putLong(POSITION, removed.positionMs)
            putBoolean(WAS_PLAYING, removed.wasPlaying)
        }

    fun removedOf(bundle: Bundle) =
        RemovedQueueEntry(
            index = indexOf(bundle),
            ref = SongRef(songIdOf(bundle), ArtistId(bundle.getLong(ARTIST_ID))),
            source = PlaySource.fromWire(bundle.getString(SOURCE) ?: PlaySource.QUEUE.wire),
            manual = bundle.getBoolean(MANUAL),
            playlistId = if (bundle.containsKey(PLAYLIST_ID)) bundle.getLong(PLAYLIST_ID) else null,
            wasCurrent = bundle.getBoolean(WAS_CURRENT),
            positionMs = bundle.getLong(POSITION),
            wasPlaying = bundle.getBoolean(WAS_PLAYING),
            mixId = if (bundle.containsKey(MIX_ID)) bundle.getLong(MIX_ID) else null,
            soloSeed = if (bundle.containsKey(SOLO_SEED)) bundle.getLong(SOLO_SEED) else null,
            laneSeed = if (bundle.containsKey(LANE_SEED)) bundle.getLong(LANE_SEED) else null,
        )
}
