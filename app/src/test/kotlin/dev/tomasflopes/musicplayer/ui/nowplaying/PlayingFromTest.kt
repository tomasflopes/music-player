package dev.tomasflopes.musicplayer.ui.nowplaying

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayingFromTest {
    private val song = testSong(1, artistName = "Ada Finch")

    @Test
    fun `every source has its name`() {
        val names = SourceNames(mix = "Late desk", lane = "Dark and smooth", playlist = "Slow Sunday")
        val expected =
            mapOf(
                PlaySource.SHUFFLE_ALL to "All songs",
                PlaySource.ARTIST_SHUFFLE to "Ada Finch",
                PlaySource.SEARCH to "Search",
                PlaySource.ALBUM to song.albumTitle.orEmpty().ifBlank { "Album" },
                PlaySource.FOLDER to song.folderPath.trimEnd('/').substringAfterLast('/'),
                PlaySource.RECENTLY_ADDED to "Recently added",
                PlaySource.MIX to "Late desk",
                PlaySource.RADIO to "Radio",
                PlaySource.DISCOVER to "Discover",
                PlaySource.REWIND to "Rewind",
                PlaySource.TOP100 to "Top 100",
                PlaySource.STATS to "Your top songs",
                PlaySource.PLAYLIST to "Slow Sunday",
                PlaySource.QUEUE to "Your queue",
                PlaySource.SONGS to "All songs",
                PlaySource.ARTIST to "Ada Finch",
                PlaySource.LANE to "Dark and smooth",
            )

        assertEquals(PlaySource.entries.toSet(), expected.keys)
        assertEquals(expected, expected.mapValues { playingFrom(it.key, song, names) })
    }

    @Test
    fun `a deleted mix, an unknown lane and a lost playlist fall back to what they are`() {
        val unknownLane = LaneConfig().lanes.firstOrNull { it.id == 99 }?.name

        assertEquals("Mix", playingFrom(PlaySource.MIX, song, SourceNames()))
        assertEquals("Today's mix", playingFrom(PlaySource.LANE, song, SourceNames(lane = unknownLane)))
        assertEquals("Playlist", playingFrom(PlaySource.PLAYLIST, song, SourceNames()))
        assertEquals("Your queue", playingFrom(null, song, SourceNames()))
    }
}
