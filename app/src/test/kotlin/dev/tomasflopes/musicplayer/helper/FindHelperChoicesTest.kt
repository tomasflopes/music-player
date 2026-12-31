package dev.tomasflopes.musicplayer.helper

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoices
import dev.tomasflopes.musicplayer.fakes.FakeDynamicListProvider
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FindHelperChoicesTest {
    private val songs = FakeSongReader(refs = listOf(SongRef(SongId(1), ArtistId(1))), songs = listOf(testSong(1)))

    private val mixes =
        object : MixReader {
            override fun observeMixes() = flowOf(emptyList<Mix>())

            override suspend fun mix(id: MixId): Mix? = null

            override fun observeMix(id: MixId) = flowOf<Mix?>(null)
        }

    private fun list(
        id: String,
        title: String,
        order: Int,
        source: PlaySource,
        helperOrder: Int? = null,
    ) = FakeDynamicListProvider(id, order, title, source, listOf(testSong(1)), helperOrder = helperOrder)

    @Test
    fun `only Discover and then Rewind are offered, however the lists are given`() =
        runTest {
            val providers =
                setOf(
                    list("rewind", "Rewind", 30, PlaySource.REWIND, helperOrder = 1),
                    list("top_100", "Top 100", 10, PlaySource.TOP100),
                    list("recently_added", "Recently added", 0, PlaySource.RECENTLY_ADDED),
                    list("discover", "Discover", 20, PlaySource.DISCOVER, helperOrder = 0),
                )
            val find = FindHelperChoices(mixes, { emptyList() }, providers, songs, HelperChoices())

            val choices = find(PlaybackState(source = PlaySource.SONGS))

            val expected =
                listOf(
                    HelperChoice.OfList("discover", "Discover"),
                    HelperChoice.OfList("rewind", "Rewind"),
                    HelperChoice.ShuffleAll,
                )
            assertEquals(expected, choices)
        }
}
