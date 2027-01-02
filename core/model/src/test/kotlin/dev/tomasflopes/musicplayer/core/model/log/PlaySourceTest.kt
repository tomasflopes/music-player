package dev.tomasflopes.musicplayer.core.model.log

import dev.tomasflopes.musicplayer.core.model.log.PlaySource.ALBUM
import dev.tomasflopes.musicplayer.core.model.log.PlaySource.ARTIST
import dev.tomasflopes.musicplayer.core.model.log.PlaySource.ARTIST_SHUFFLE
import dev.tomasflopes.musicplayer.core.model.log.PlaySource.SHUFFLE_ALL
import dev.tomasflopes.musicplayer.core.model.log.PlaySource.SONGS
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlaySourceTest {
    @Test
    fun `source wire values are the design's 13 plus songs, artist, lane, artist mix and style mix`() {
        val expected =
            setOf(
                "shuffle_all",
                "artist_shuffle",
                "search",
                "album",
                "folder",
                "recently_added",
                "mix",
                "radio",
                "discover",
                "rewind",
                "top100",
                "playlist",
                "queue",
                "songs",
                "artist",
                "lane",
                "artist_mix",
                "stats",
                "style_mix",
            )

        assertEquals(expected, PlaySource.entries.map { it.wire }.toSet())
    }

    @Test
    fun `shuffle relabels only the two paired sources`() {
        assertEquals(ARTIST_SHUFFLE, ARTIST.withShuffle(true))
        assertEquals(ARTIST, ARTIST_SHUFFLE.withShuffle(false))
        assertEquals(SHUFFLE_ALL, SONGS.withShuffle(true))
        assertEquals(SONGS, SHUFFLE_ALL.withShuffle(false))
        assertEquals(ALBUM, ALBUM.withShuffle(true))
        assertEquals(ARTIST_SHUFFLE, ARTIST_SHUFFLE.withShuffle(true))
        assertEquals(SONGS, SONGS.withShuffle(false))
    }

    @Test
    fun `every source has its label with shuffle on and off`() {
        val on =
            mapOf(
                PlaySource.SHUFFLE_ALL to PlaySource.SHUFFLE_ALL,
                PlaySource.ARTIST_SHUFFLE to PlaySource.ARTIST_SHUFFLE,
                PlaySource.SEARCH to PlaySource.SEARCH,
                PlaySource.ALBUM to PlaySource.ALBUM,
                PlaySource.FOLDER to PlaySource.FOLDER,
                PlaySource.RECENTLY_ADDED to PlaySource.RECENTLY_ADDED,
                PlaySource.MIX to PlaySource.MIX,
                PlaySource.RADIO to PlaySource.RADIO,
                PlaySource.DISCOVER to PlaySource.DISCOVER,
                PlaySource.REWIND to PlaySource.REWIND,
                PlaySource.TOP100 to PlaySource.TOP100,
                PlaySource.PLAYLIST to PlaySource.PLAYLIST,
                PlaySource.QUEUE to PlaySource.QUEUE,
                PlaySource.SONGS to PlaySource.SHUFFLE_ALL,
                PlaySource.ARTIST to PlaySource.ARTIST_SHUFFLE,
                PlaySource.LANE to PlaySource.LANE,
                PlaySource.ARTIST_MIX to PlaySource.ARTIST_MIX,
                PlaySource.STATS to PlaySource.STATS,
                PlaySource.STYLE_MIX to PlaySource.STYLE_MIX,
            )
        val off =
            mapOf(
                PlaySource.SHUFFLE_ALL to PlaySource.SONGS,
                PlaySource.ARTIST_SHUFFLE to PlaySource.ARTIST,
                PlaySource.SEARCH to PlaySource.SEARCH,
                PlaySource.ALBUM to PlaySource.ALBUM,
                PlaySource.FOLDER to PlaySource.FOLDER,
                PlaySource.RECENTLY_ADDED to PlaySource.RECENTLY_ADDED,
                PlaySource.MIX to PlaySource.MIX,
                PlaySource.RADIO to PlaySource.RADIO,
                PlaySource.DISCOVER to PlaySource.DISCOVER,
                PlaySource.REWIND to PlaySource.REWIND,
                PlaySource.TOP100 to PlaySource.TOP100,
                PlaySource.PLAYLIST to PlaySource.PLAYLIST,
                PlaySource.QUEUE to PlaySource.QUEUE,
                PlaySource.SONGS to PlaySource.SONGS,
                PlaySource.ARTIST to PlaySource.ARTIST,
                PlaySource.LANE to PlaySource.LANE,
                PlaySource.ARTIST_MIX to PlaySource.ARTIST_MIX,
                PlaySource.STATS to PlaySource.STATS,
                PlaySource.STYLE_MIX to PlaySource.STYLE_MIX,
            )

        assertEquals(on, PlaySource.entries.associateWith { it.withShuffle(true) })
        assertEquals(off, PlaySource.entries.associateWith { it.withShuffle(false) })
    }

    @Test
    fun `ended-by and started-by wire values are the log's`() {
        assertEquals(listOf("completed", "skipped", "stopped"), EndedBy.entries.map { it.wire })
        assertEquals(listOf("picked", "auto", "nav"), StartedBy.entries.map { it.wire })
    }

    @Test
    fun `wire values are unique, so they can be read back`() {
        assertEquals(
            PlaySource.entries.size,
            PlaySource.entries
                .map { it.wire }
                .toSet()
                .size,
        )
        assertEquals(ALBUM, PlaySource.fromWire("album"))
        assertEquals(StartedBy.NAV, StartedBy.fromWire("nav"))
        assertEquals(EndedBy.SKIPPED, EndedBy.fromWire("skipped"))
    }
}
