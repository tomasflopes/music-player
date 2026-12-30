package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.HandBuiltProfilerV1
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LibrarySessionSourceTest {
    private val songs = (1L..80L).map { testSong(it, artistName = "Invented $it") }
    private val settings =
        FakeSettingsRepository().apply {
            root.value =
                MusicRoot(
                    "tree",
                    "external_primary",
                    "Music/",
                )
        }

    private fun source(profiled: Int): LibrarySessionSource {
        val space = randomSpace(profiled)
        return LibrarySessionSource(
            FakeSongReader(songs = songs),
            object : SoundVectorSource {
                override suspend fun space(): SoundSpace = space
            },
            { null },
            settings,
            { songs.associate { it.id.value to it.id.value * 10 } },
            object : ActiveProfilerVersion {
                override suspend fun current(): Int = HandBuiltProfilerV1.VERSION

                override fun observe(): Flow<Int> = flowOf(HandBuiltProfilerV1.VERSION)
            },
        )
    }

    @Test
    fun `a session names files relative to the music folder, with their size`() =
        runTest {
            val made = source(profiled = 80).create(seed = 5, now = 9) as NewSession.Created

            assertEquals(70, made.session.items.size)
            assertEquals(HandBuiltProfilerV1.VERSION, made.session.profilerVersion)
            for (item in made.session.items) {
                assertEquals("Song ${item.songId}.mp3", item.path)
                assertEquals(item.songId * 10, item.size)
                assertEquals(0, item.clipStartMs)
            }
        }

    @Test
    fun `fewer than 60 profiled songs make no session`() =
        runTest {
            assertEquals(NewSession.TooFewSongs(59), source(profiled = 59).create(seed = 5, now = 9))
        }
}
