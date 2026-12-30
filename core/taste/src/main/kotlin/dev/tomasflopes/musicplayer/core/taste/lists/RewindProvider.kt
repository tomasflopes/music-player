package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.PlaylistAddSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.score.TasteSignals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/** The read-only views of the logs that [RewindProvider] needs, bundled so the provider stays small. */
class RewindLogs(
    val events: PlayEventSource,
    val playlistAdds: PlaylistAddSource,
    val searches: SearchEventSource,
)

/**
 * Songs loved a while ago and not heard since (design §7.7, ADR 0064). The work is [RewindPolicy]'s; this class
 * feeds it the library and the logs and re-picks when any of them changes. The cutoff, the logs' lower bound and
 * the random seed all come from the local day of [days] (ADR 0144), counted from its first instant: the same list
 * all day, also after a restart, another one the next day, and no drift while it is open. Its Home card is hidden
 * while it is empty (ADR 0145). Scoring runs on [computeOn] because it reads up to 300 days of log.
 */
class RewindProvider(
    private val songs: SongReader,
    private val logs: RewindLogs,
    private val policy: RewindPolicy,
    private val days: DailySeed,
    private val computeOn: CoroutineContext = Dispatchers.Default,
) : DynamicListProvider {
    override val id = ID
    override val title = "Rewind"
    override val order = 30
    override val playSource = PlaySource.REWIND
    override val showWhenEmpty = false

    override fun songs(): Flow<List<Song>> = days.during(::picks).flowOn(computeOn).distinctUntilChanged()

    override fun hold(): AutoCloseable = days.hold()

    private fun picks(day: ListDay): Flow<List<Song>> {
        val from = policy.logsFrom(day.startEpochMs)
        return combine(
            songs.observeSongs(),
            logs.events.observeSince(from),
            logs.playlistAdds.observeSince(from),
            logs.searches.observeSince(from),
        ) { library, plays, adds, found ->
            policy.pick(library, TasteSignals(plays, adds, found), day.startEpochMs, Random(day.seed))
        }
    }

    companion object {
        const val ID = "rewind"
    }
}
