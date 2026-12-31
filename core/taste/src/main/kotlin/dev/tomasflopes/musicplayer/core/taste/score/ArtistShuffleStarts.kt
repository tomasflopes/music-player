package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongArtists
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.taste.config.ArtistRule

data class ArtistShuffleStart(
    val artistId: ArtistId,
    val atEpochMs: Long,
)

class ArtistShuffleStarts(
    private val rule: ArtistRule = ArtistRule(),
) {
    fun find(
        plays: List<PlayEvent>,
        artists: Map<SongId, SongArtists>,
    ): List<ArtistShuffleStart> = runsOf(plays).mapNotNull { run -> startOf(run, artists) }

    private fun runsOf(plays: List<PlayEvent>): List<List<PlayEvent>> {
        val runs = mutableListOf<MutableList<PlayEvent>>()
        var current: MutableList<PlayEvent>? = null
        plays.forEach { play ->
            val last = current?.last()
            val continues =
                play.source == PlaySource.ARTIST_SHUFFLE &&
                    last != null &&
                    play.startedAtEpochMs - last.startedAtEpochMs <= rule.shuffleGapMs
            when {
                continues -> current!!.add(play)
                play.source == PlaySource.ARTIST_SHUFFLE -> current = mutableListOf(play).also { runs += it }
                else -> current = null
            }
        }
        return runs
    }

    private fun startOf(
        run: List<PlayEvent>,
        artists: Map<SongId, SongArtists>,
    ): ArtistShuffleStart? {
        val first = run.first()
        if (first.startedBy != StartedBy.PICKED) return null
        val mains = run.mapNotNull { artists[it.songId]?.main }
        val winner =
            mains.groupingBy { it }.eachCount().maxWithOrNull(
                compareBy({ it.value }, { -mains.indexOf(it.key) }),
            )
        return winner?.let { ArtistShuffleStart(it.key, first.startedAtEpochMs) }
    }
}
