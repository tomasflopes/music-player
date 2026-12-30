package dev.tomasflopes.musicplayer.helper

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StartHelperChoiceTest {
    private val playback = FakePlaybackController()

    private fun start(songs: FakeSongReader) = StartHelperChoice({ }, emptySet(), songs, playback)

    @Test
    fun `Shuffle all asks for the same play as Home`() =
        runTest {
            start(FakeSongReader(refs = listOf(SongRef(SongId(1), ArtistId(1)))))(HelperChoice.ShuffleAll)

            val request = playback.requests.single()
            assertEquals(PlaySource.SHUFFLE_ALL, request.source)
            assertEquals(true, request.shuffle)
        }

    @Test
    fun `a list that is gone and an empty library play nothing`() =
        runTest {
            val start = start(FakeSongReader())

            start(HelperChoice.OfList("rewind", "Rewind"))
            start(HelperChoice.ShuffleAll)

            assertEquals(0, playback.requests.size)
        }
}
