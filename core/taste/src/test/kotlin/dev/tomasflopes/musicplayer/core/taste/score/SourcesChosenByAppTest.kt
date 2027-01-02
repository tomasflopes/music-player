package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SourcesChosenByAppTest {
    private val config = TasteConfig(skipShare = 0.5)

    private fun event(
        source: PlaySource,
        listenedMs: Long,
        endedBy: EndedBy,
    ) = PlayEvent(SongId(1), 0, listenedMs, 200_000, endedBy, source, StartedBy.AUTO, false)

    @Test
    fun `a completion in order counts only where the app chose the song`() {
        val rules = SignalRules(config.weights)
        val expected =
            mapOf(
                PlaySource.SHUFFLE_ALL to 0.0,
                PlaySource.ARTIST_SHUFFLE to 0.0,
                PlaySource.SEARCH to 0.0,
                PlaySource.ALBUM to 0.0,
                PlaySource.FOLDER to 0.0,
                PlaySource.RECENTLY_ADDED to 0.0,
                PlaySource.MIX to 1.0,
                PlaySource.RADIO to 1.0,
                PlaySource.DISCOVER to 0.0,
                PlaySource.REWIND to 0.0,
                PlaySource.TOP100 to 0.0,
                PlaySource.PLAYLIST to 0.0,
                PlaySource.QUEUE to 0.0,
                PlaySource.SONGS to 0.0,
                PlaySource.ARTIST to 0.0,
                PlaySource.LANE to 1.0,
                PlaySource.ARTIST_MIX to 1.0,
                PlaySource.STATS to 0.0,
                PlaySource.STYLE_MIX to 1.0,
            )

        val actual =
            PlaySource.entries.associateWith {
                val completed = event(it, 200_000, EndedBy.COMPLETED)
                rules.weightOf(completed, rules.outcomeOf(completed))
            }

        assertEquals(expected, actual)
    }

    @Test
    fun `a skip weighs less only where the app chose the song`() {
        val scorer = TasteScorer(config)
        val expected =
            mapOf(
                PlaySource.SHUFFLE_ALL to -2.0,
                PlaySource.ARTIST_SHUFFLE to -2.0,
                PlaySource.SEARCH to -2.0,
                PlaySource.ALBUM to -2.0,
                PlaySource.FOLDER to -2.0,
                PlaySource.RECENTLY_ADDED to -2.0,
                PlaySource.MIX to -1.0,
                PlaySource.RADIO to -1.0,
                PlaySource.DISCOVER to -2.0,
                PlaySource.REWIND to -2.0,
                PlaySource.TOP100 to -2.0,
                PlaySource.PLAYLIST to -2.0,
                PlaySource.QUEUE to -2.0,
                PlaySource.SONGS to -2.0,
                PlaySource.ARTIST to -2.0,
                PlaySource.LANE to -1.0,
                PlaySource.ARTIST_MIX to -1.0,
                PlaySource.STATS to -2.0,
                PlaySource.STYLE_MIX to -1.0,
            )

        val actual =
            PlaySource.entries.associateWith {
                scorer.score(listOf(event(it, 2_000, EndedBy.SKIPPED)), 0).single().score
            }

        assertEquals(expected, actual)
    }
}
