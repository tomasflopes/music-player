package dev.tomasflopes.musicplayer.data.benchmark

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.analysis.ProfileBlobCodec
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.core.analysis.fixtures.FullSizeLog
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.sound.SoundNeighbours
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregates
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.RewindConfig
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.config.countedPlay
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverInput
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.HeardRule
import dev.tomasflopes.musicplayer.core.taste.lists.HeardSongs
import dev.tomasflopes.musicplayer.core.taste.lists.RadioPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.RewindLogs
import dev.tomasflopes.musicplayer.core.taste.lists.RewindPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.core.taste.lists.SoundAwareDiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.OnDemandMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.OnDemandScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.PastScorer
import dev.tomasflopes.musicplayer.core.taste.score.TasteScorer
import dev.tomasflopes.musicplayer.core.taste.stats.ComebackArtist
import dev.tomasflopes.musicplayer.core.taste.stats.MostSkipped
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodCalendar
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodKind
import dev.tomasflopes.musicplayer.core.taste.stats.StatsComputer
import dev.tomasflopes.musicplayer.data.analysis.RoomSoundVectorSource
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.entity.AlbumEntity
import dev.tomasflopes.musicplayer.data.db.entity.ArtistEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlayEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.PlaylistAddEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.SearchEventEntity
import dev.tomasflopes.musicplayer.data.db.entity.SongEntity
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import dev.tomasflopes.musicplayer.data.db.rollout
import dev.tomasflopes.musicplayer.data.repo.RoomLibraryChanges
import dev.tomasflopes.musicplayer.data.repo.RoomListeningAggregates
import dev.tomasflopes.musicplayer.data.repo.RoomPlayHistory
import dev.tomasflopes.musicplayer.data.repo.RoomPlaylistAdds
import dev.tomasflopes.musicplayer.data.repo.RoomSearchHistory
import dev.tomasflopes.musicplayer.data.repo.RoomSongArtists
import dev.tomasflopes.musicplayer.data.repo.RoomSongReader
import dev.tomasflopes.musicplayer.data.repo.SharedSongReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

/**
 * The full-size log through Room (task D4): reading and computing, on whatever device runs it. Skipped unless asked
 * for, so `deviceCheck` stays as fast as before:
 * `./gradlew :data:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.benchmark=true
 * -Pandroid.testInstrumentationRunnerArguments.class=<this class>`. The report goes to logcat under `D4BENCH`.
 */
@RunWith(AndroidJUnit4::class)
class FullSizeLogRoomBenchmarkTest {
    private val now = Instant.parse("2026-12-28T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun scoresBatchesAndListsOverFullSizeLogs() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("benchmark") == "true")
        listOf(4_000, 25_000).forEach { rows ->
            context.deleteDatabase(NAME)
            val db = Room.databaseBuilder(context, MusicDatabase::class.java, NAME).build()
            try {
                val data = FullSizeLog(rows, now.toEpochMilli())
                runBlocking { seed(db, data) }
                Log.i(TAG, "rows $rows")
                Bench(db, data, RoomSongReader(db)).operations().forEach(::time)
                sharedReader(db, data)
            } finally {
                db.close()
                context.deleteDatabase(NAME)
            }
        }
    }

    /** The same batches and lists with the library kept in memory (ADR 0151), and what keeping it costs. */
    private fun sharedReader(
        db: MusicDatabase,
        data: FullSizeLog,
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val shared = SharedSongReader(RoomSongReader(db), scope) { throw AssertionError(it) }
            val before = usedHeap()
            val size = runBlocking { shared.observeSongs().first().size }
            Log.i(TAG, "memory: mapped library %.1f MB, size %d".format((usedHeap() - before) / BYTES_PER_MB, size))
            Bench(db, data, shared).withKeptLibrary().forEach(::time)
        } finally {
            scope.cancel()
        }
    }

    private fun usedHeap(): Long {
        val runtime = Runtime.getRuntime()
        repeat(GC_PASSES) {
            runtime.gc()
            Thread.sleep(GC_PAUSE_MS)
        }
        return runtime.totalMemory() - runtime.freeMemory()
    }

    private fun time(operation: Operation) {
        repeat(WARM_UP) { runBlocking { operation.run() } }
        var size = 0
        val times =
            List(RUNS) {
                val start = System.nanoTime()
                size = runBlocking { operation.run() }
                (System.nanoTime() - start) / NANOS_PER_MS
            }.sorted()
        val line = "%-28s median %7.1f ms, worst %7.1f ms, size %d"
        Log.i(TAG, line.format(operation.name, times[RUNS / 2], times.last(), size))
    }

    private suspend fun seed(
        db: MusicDatabase,
        data: FullSizeLog,
    ) = db.withTransaction {
        data.songs.map { it.artistId.value to it.artistName }.distinct().forEach { (id, name) ->
            db.artistDao().insert(ArtistEntity(id, name, name))
        }
        data.songs.distinctBy { it.albumId }.forEach {
            val title = it.albumTitle.orEmpty()
            db.albumDao().insert(AlbumEntity(it.albumId!!.value, title, it.artistName, title))
        }
        data.songs.forEach { song ->
            db.songScanDao().insert(
                SongEntity(
                    id = song.id.value,
                    mediaStoreId = song.id.value,
                    volumeName = song.volumeName,
                    path = song.path,
                    fileName = song.fileName,
                    folderPath = song.folderPath,
                    title = song.title,
                    sortTitle = song.title.lowercase(),
                    artistId = song.artistId.value,
                    albumId = song.albumId?.value,
                    albumArtist = song.albumArtist,
                    trackNumber = song.trackNumber,
                    discNumber = song.discNumber,
                    durationMs = song.durationMs,
                    fileSize = FILE_SIZE,
                    fileModified = 0,
                    dateAdded = song.dateAddedEpochSec,
                    hasCover = song.hasCover,
                    tagVersion = "ID3V2_4",
                    inLibrary = true,
                ),
            )
        }
        data.profiles.forEach {
            val blob = ProfileBlobCodec.encode(SoundProfile(it.fixed, FloatArray(ENERGY_POINTS)))
            db.soundProfileDao().upsert(SoundProfileEntity(it.songId, 1, blob, "mac", FILE_SIZE, it.songId))
        }
        data.plays.forEach { db.playEventDao().insert(PlayEventEntity.from(it)) }
        db.playlistAddEventDao().insertAll(
            data.playlistAdds.map {
                PlaylistAddEventEntity(songId = it.songId.value, playlistId = it.playlistId, at = it.atEpochMs)
            },
        )
        data.searches.forEach { db.searchEventDao().insert(SearchEventEntity.from(it)) }
    }

    private class Operation(
        val name: String,
        val run: suspend () -> Int,
    )

    private inner class Bench(
        private val db: MusicDatabase,
        data: FullSizeLog,
        private val songs: SongReader,
    ) {
        private val taste = TasteConfig()
        private val history = RoomPlayHistory(db)
        private val adds = RoomPlaylistAdds(db)
        private val searches = RoomSearchHistory(db)
        private val artists = RoomSongArtists(db)
        private val vectors = RoomSoundVectorSource(db, rollout(db))
        private val board =
            OnDemandScoreBoard(
                history,
                TasteScorer(taste),
                taste,
                clock,
                playlistAdds = adds,
                searches = searches,
                artists = artists,
            )
        private val heardRule = HeardRule(HeardConfig(), taste)
        private val discover =
            DiscoverProvider(
                songs,
                HeardSongs(history, heardRule),
                board,
                SoundAwareDiscoverPolicy(DiscoverConfig(), fallback = DiscoverPolicy(DiscoverConfig())),
                DailySeed(DiscoverProvider.ID, clock),
                vectors,
            )
        private val rewind =
            RewindProvider(
                songs,
                RewindLogs(history, adds, searches),
                RewindPolicy(RewindConfig(), PastScorer(taste), heardRule),
                DailySeed(RewindProvider.ID, clock),
            )
        private val top = TopHundredProvider(board, songs, RoomLibraryChanges(db), taste)
        private val mixConfig = MixConfig()
        private val engine = MixEngine(mixConfig)
        private val mixScores = OnDemandMixScoreBoard(history, taste, mixConfig)
        private val mostPlayed: List<SongId> =
            data.plays
                .groupingBy { it.songId }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(SEEDS)
                .map { it.key }
        private val aggregates = RoomListeningAggregates(db, countedPlay(HeardConfig(), taste.weights))
        private val stats = StatsConfig()
        private val mostSkipped = MostSkipped(taste, stats)
        private val computer =
            StatsComputer(aggregates, ZoneOffset.UTC, stats, mostSkipped, ComebackArtist(stats))
        private val year = PeriodCalendar(ZoneOffset.UTC).containing(PeriodKind.YEAR, now.toEpochMilli())
        private val range = year.range(ZoneOffset.UTC)
        private val since = now.toEpochMilli() - taste.decay.horizonMs

        fun operations(): List<Operation> = reads() + computing() + whole()

        fun withKeptLibrary(): List<Operation> =
            (listOf(Operation("read: library") { songs.observeSongs().first().size }) + whole())
                .map { Operation("kept: ${it.name}", it.run) }

        /** The database reads on their own, to set against the whole operations. */
        private fun reads(): List<Operation> =
            listOf(
                Operation("read: log, score window") { history.observeSince(since).first().size },
                Operation("read: log, all rows") { history.observeSince(0).first().size },
                Operation("read: library") { songs.observeSongs().first().size },
                Operation("read: played recently") { recent(MixConfig().recentDays).size },
                Operation("read: space, unchanged") { vectors.space().size },
                Operation("space, cold build") { RoomSoundVectorSource(db, rollout(db)).space().size },
                Operation("wrapped: top songs") { aggregates.songPlays(range, stats.topSize).size },
                Operation("wrapped: first plays x2") {
                    aggregates.firstPlayCount(range) + aggregates.firstPlays(range, stats.topSize).size
                },
                Operation("wrapped: all artists x2") {
                    aggregates.artistPlays(range, ListeningAggregates.ALL).size +
                        aggregates.artistPlays(year.previous().range(ZoneOffset.UTC), ListeningAggregates.ALL).size
                },
                Operation("wrapped: rows in order") { aggregates.playsInOrder(range).size },
            )

        /** The batches' own work with everything already read, and the text keys they make for every song. */
        private fun computing(): List<Operation> {
            val library = runBlocking { songs.observeSongs().first() }
            val space = runBlocking { vectors.space() }
            val heard = runBlocking { HeardSongs(history, heardRule).observeHeardIds().first() }
            val input =
                DiscoverInput(
                    library,
                    heard,
                    runBlocking { board.observeArtistRanked().first() }.associate { it.artistId to it.score },
                    runBlocking { board.observeRanked().first() },
                    space,
                )
            val policy = SoundAwareDiscoverPolicy(DiscoverConfig(), fallback = DiscoverPolicy(DiscoverConfig()))
            val seed = library.first { it.id == mostPlayed.first() }
            return listOf(
                Operation("compute: duplicate keys once") { library.map { it.duplicateKey() }.size },
                Operation("compute: file keys once") { library.map { SoundNeighbours.fileKey(it.fileName) }.size },
                Operation("compute: heard songs") { heardRule.heard(history.observeSince(0).first()).size },
                Operation("compute: discover pick") { policy.pick(input, Random(1)).size },
                Operation("compute: radio pick") {
                    RadioPolicy(RadioConfig()).pick(seed, library, space, emptySet(), Random(1)).size
                },
                Operation("compute: mix refill") {
                    engine
                        .refill(
                            seeds = mostPlayed.map { MixSeed(MixSeedKind.SONG, it.value) },
                            library = library,
                            space = space,
                            recentlyPlayed = emptySet(),
                            random = Random(1),
                            exclude = emptyList(),
                            precedingArtists = emptyList(),
                            learning = mixScores.of(MixId(1), now.toEpochMilli()),
                        ).size
                },
            )
        }

        private fun whole(): List<Operation> =
            listOf(
                Operation("song scores") { board.observeRanked().first().size },
                Operation("artist scores") { board.observeArtistRanked().first().size },
                Operation("mix batch") { mixBatch() },
                Operation("radio batch") { radioBatch() },
                Operation("discover") { discover.songs().first().size },
                Operation("rewind") { rewind.songs().first().size },
                Operation("top 100") { top.songs().first().size },
                Operation("most skipped, year") { mostSkipped.of(aggregates.playsInOrder(range)).size },
                Operation("wrapped year") { computer.compute(year).totalPlays },
            )

        private suspend fun recent(days: Int): Set<SongId> =
            history.observePlayedIdsSince(now.toEpochMilli() - days * MS_PER_DAY).first()

        /** What `MixRefillSource` does (it lives in `:app`). */
        private suspend fun mixBatch(): Int {
            val library = songs.observeSongs().first()
            val learning = mixScores.of(MixId(1), now.toEpochMilli())
            return engine
                .refill(
                    seeds = mostPlayed.map { MixSeed(MixSeedKind.SONG, it.value) },
                    library = library,
                    space = vectors.space(),
                    recentlyPlayed = recent(mixConfig.recentDays),
                    random = Random(1),
                    exclude = emptyList(),
                    precedingArtists = emptyList(),
                    learning = learning,
                ).size
        }

        /** What `StartRadio` does (it lives in `:app`). */
        private suspend fun radioBatch(): Int {
            val seed = songs.songsByIds(mostPlayed.take(1)).first()
            val space = vectors.space()
            val library = songs.observeSongs().first()
            val config = RadioConfig()
            return RadioPolicy(config).pick(seed, library, space, recent(config.recentDays), Random(1)).size
        }
    }

    private companion object {
        const val TAG = "D4BENCH"
        const val NAME = "d4-benchmark.db"
        const val WARM_UP = 3
        const val RUNS = 11
        const val SEEDS = 3
        const val FILE_SIZE = 100L
        const val ENERGY_POINTS = 100
        const val NANOS_PER_MS = 1_000_000.0
        const val MS_PER_DAY = 86_400_000L
        const val BYTES_PER_MB = 1_048_576.0
        const val GC_PASSES = 3
        const val GC_PAUSE_MS = 200L
    }
}
