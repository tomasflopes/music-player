package dev.tomasflopes.musicplayer.benchmark

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.SoundVectorizer
import dev.tomasflopes.musicplayer.core.analysis.fixtures.FullSizeLog
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.ports.LibraryChanges
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.PlaylistAddSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongArtistSource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.stats.TimeBucketPlays
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixDays
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.RewindConfig
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneMap
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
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
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.OnDemandMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.OnDemandScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.PastScorer
import dev.tomasflopes.musicplayer.core.taste.score.TasteScorer
import dev.tomasflopes.musicplayer.core.taste.stats.ListeningClock
import dev.tomasflopes.musicplayer.core.taste.stats.MostSkipped
import dev.tomasflopes.musicplayer.fakes.FakeMixReader
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeSoundVectorSource
import dev.tomasflopes.musicplayer.fakes.FakeStyleSource
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.refill.MixRefillSource
import dev.tomasflopes.musicplayer.refill.RefillLibrary
import dev.tomasflopes.musicplayer.refill.signal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@EnabledIfEnvironmentVariable(named = "MUSICPLAYER_BENCH", matches = "1")
class FullSizeLogBenchmarkTest {
    private val now = Instant.parse("2026-12-28T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val report = StringBuilder()

    @Test
    fun `scores, batches and lists over 4 000 and 25 000 rows`() {
        listOf(4_000, 25_000).forEach { measure(FullSizeLog(it, now.toEpochMilli())) }
        File("build/full-size-log-benchmark.txt").writeText(report.toString())
    }

    private fun measure(data: FullSizeLog) {
        val days =
            data.plays
                .map { it.startedAtEpochMs / MS_PER_DAY }
                .distinct()
                .size
        line("rows ${data.rows}, $days days played")
        Bench(data).operations().forEach { time(it) }
    }

    private fun time(operation: Operation) {
        var size = 0
        repeat(WARM_UP) { size = runBlocking { operation.run() } }
        val times =
            List(RUNS) {
                val start = System.nanoTime()
                runBlocking { operation.run() }
                (System.nanoTime() - start) / NANOS_PER_MS
            }.sorted()
        val format = "%-28s median %7.1f ms, worst %7.1f ms, size %d"
        line(format.format(operation.name, times[RUNS / 2], times.last(), size))
    }

    private fun line(text: String) {
        println(text)
        report.appendLine(text)
    }

    private inner class Bench(
        private val data: FullSizeLog,
    ) {
        private val taste = TasteConfig()
        private val events = MemoryLog(data.plays)
        private val adds = PlaylistAddSource { since -> flowOf(data.playlistAdds.filter { it.atEpochMs >= since }) }
        private val searches = SearchEventSource { since -> flowOf(data.searches.filter { it.atEpochMs >= since }) }
        private val byId = data.songs.associateBy { it.id }
        private val artists =
            SongArtistSource { ids -> ids.associateWith { SongArtists(byId.getValue(it).artistId, emptyList()) } }
        private val songs = FakeSongReader(songs = data.songs)
        private val space: SoundSpace = SoundVectorizer().vectorize(data.profiles)
        private val board =
            OnDemandScoreBoard(
                events,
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
                HeardSongs(events, heardRule),
                board,
                SoundAwareDiscoverPolicy(DiscoverConfig(), fallback = DiscoverPolicy(DiscoverConfig())),
                DailySeed(DiscoverProvider.ID, clock),
                FakeSoundVectorSource(space),
            )
        private val rewind =
            RewindProvider(
                songs,
                RewindLogs(events, adds, searches),
                RewindPolicy(RewindConfig(), PastScorer(taste), heardRule),
                DailySeed(RewindProvider.ID, clock),
            )
        private val top = TopHundredProvider(board, songs, NoChanges, taste)
        private val mixConfig = MixConfig()
        private val mostPlayed =
            data.plays
                .groupingBy { it.songId }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(SEEDS)
                .map { it.key }
        private val seeds = mostPlayed.map { MixSeed(MixSeedKind.SONG, it.value) }
        private val library = RefillLibrary(songs, events, clock)
        private val mixScores = OnDemandMixScoreBoard(events, taste, mixConfig)
        private val mixSource =
            MixRefillSource(
                FakeMixReader(Mix(MixId(1), "Invented mix", seeds, 1, 1)),
                FakeSoundVectorSource(space),
                library,
                mixScores,
                MixEngine(mixConfig),
                mixConfig,
            )

        private val laneConfig = LaneConfig()
        private val laneDay = now.epochSecond / 86_400

        private fun coldLanes(): Lanes {
            val cold = SoundSpace(space.songIds, space.dim, space.values, space.levels)
            val version =
                object : ActiveProfilerVersion {
                    override suspend fun current() = laneConfig.profilerVersion

                    override fun observe() = flowOf(laneConfig.profilerVersion)
                }
            return Lanes(
                FakeSoundVectorSource(cold),
                version,
                songs,
                events,
                FakeStyleSource(),
                laneConfig,
                Dispatchers.Default,
            )
        }

        private val warmLanes = coldLanes()

        private suspend fun laneBatch(): Int {
            val playback = FakePlaybackController()
            val quiet =
                FakeShortMessages()
            StartLane(
                warmLanes,
                library,
                LaneScoreBoard(events, taste, mixConfig),
                MixEngine(mixConfig),
                mixConfig,
                playback,
                quiet,
            )(LaneDay(laneConfig.lanes.first().id, laneDay))
            return playback.requests
                .singleOrNull()
                ?.songs
                ?.size ?: 0
        }

        fun operations(): List<Operation> =
            listOf(
                Operation("lane map") {
                    LaneMap.of(space, data.songs, laneConfig).let { map ->
                        (1..6).sumOf { map.songs(it).size }
                    }
                },
                Operation("lane cards, cold (map+seeds)") {
                    val lanes = coldLanes()
                    val days = laneConfig.lanes.map { LaneDay(it.id, laneDay) }
                    lanes.seeds(lanes.snapshot(), days).count { it.isNotEmpty() }
                },
                Operation("lane seeds, six lanes") {
                    val days = laneConfig.lanes.map { LaneDay(it.id, laneDay) }
                    warmLanes.seeds(warmLanes.snapshot(), days).sumOf { it.size }
                },
                Operation("start lane batch") { laneBatch() },
                Operation("artist mix cards") { artistMixArtists().size },
                Operation("artist mix batch") { artistMixBatch() },
                Operation("sound space build") { SoundVectorizer().vectorize(data.profiles).size },
                Operation("song scores") { board.observeRanked().first().size },
                Operation("artist scores") { board.observeArtistRanked().first().size },
                Operation("mix batch (refill source)") {
                    mixSource.batch(signal(RefillSeed.Mix(1), emptyList())).songs.size
                },
                Operation("mix learning alone") { mixScores.of(MixId(1), clock.millis()).informativeRows },
                Operation("radio batch") { radio() },
                Operation("discover") { discover.songs().first().size },
                Operation("heard songs alone") { heardRule.heard(data.plays).size },
                Operation("rewind") { rewind.songs().first().size },
                Operation("top 100") { top.songs().first().size },
                Operation("most skipped (all rows)") { MostSkipped(taste, StatsConfig()).of(data.plays).size },
                Operation("wrapped clock (no SQL)") { clockOfAll() },
            )

        private suspend fun artistMixArtists(): List<ArtistId> =
            ArtistMixDays().artists(
                laneDay,
                ZoneOffset.UTC,
                data.songs,
                space,
                events.observeSince(0).first(),
            )

        private suspend fun artistMixBatch(): Int =
            ArtistMix(MixEngine(mixConfig))
                .batch(
                    byId.getValue(mostPlayed.first()).artistId,
                    library.library(),
                    space,
                    library.recentlyPlayed(mixConfig.recentDays),
                    Random(1),
                    ArtistMixScoreBoard(events, taste, mixConfig).of(clock.millis()),
                ).size

        private suspend fun radio(): Int {
            val seed = byId.getValue(mostPlayed.first())
            val recent = library.recentlyPlayed(RadioConfig().recentDays)
            return RadioPolicy(RadioConfig()).pick(seed, library.library(), space, recent, Random(1)).size
        }

        private fun clockOfAll(): Int {
            val buckets =
                data.plays
                    .groupingBy { it.startedAtEpochMs / BUCKET_MS * BUCKET_MS }
                    .eachCount()
                    .map { TimeBucketPlays(it.key, it.value) }
            return ListeningClock.from(buckets, ZoneOffset.UTC).total
        }
    }

    private class Operation(
        val name: String,
        val run: suspend () -> Int,
    )

    private class MemoryLog(
        private val rows: List<PlayEvent>,
    ) : PlayEventSource,
        PlayedSinceSource {
        override fun observeSince(sinceEpochMs: Long) = flowOf(rows.filter { it.startedAtEpochMs >= sinceEpochMs })

        override fun observePlayedIdsSince(sinceEpochMs: Long) =
            flowOf(rows.filter { it.startedAtEpochMs >= sinceEpochMs }.mapTo(HashSet()) { it.songId }.toSet())
    }

    private object NoChanges : LibraryChanges {
        override fun observe() = flowOf(Unit)
    }

    private companion object {
        const val WARM_UP = 5
        const val RUNS = 11
        const val SEEDS = 3
        const val NANOS_PER_MS = 1_000_000.0
        const val MS_PER_DAY = 86_400_000L
        const val BUCKET_MS = 900_000L
    }
}
