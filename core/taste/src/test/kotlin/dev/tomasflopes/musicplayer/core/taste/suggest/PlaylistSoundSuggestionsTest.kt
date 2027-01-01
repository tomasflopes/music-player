package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.playlists.InMemoryDismissals
import dev.tomasflopes.musicplayer.core.model.playlists.InMemoryPlaylists
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.lists.FakeScoreBoard
import dev.tomasflopes.musicplayer.core.taste.lists.FakeSongReader
import dev.tomasflopes.musicplayer.core.taste.mix.AnchorQuery
import dev.tomasflopes.musicplayer.core.taste.mix.MixQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistSoundSuggestionsTest {
    private val dismissals = InMemoryDismissals()

    private val member = suggestSong(1, artist = 1, album = 1)
    private val soundIds = (101L..112L).toList()
    private val linkIds = (201L..212L).toList()

    private fun soundSongs(count: Int = 12) = soundIds.take(count).map { suggestSong(it) }

    private fun linkSongs(count: Int = 12) = linkIds.take(count).map { suggestSong(it, album = 1) }

    private fun nearTo(songs: List<Song>) =
        FixedSound(1L to 0.0, *songs.map { it.id.value to (it.id.value - 100.0) }.toTypedArray())

    private fun suggestions(
        library: List<Song>,
        playlists: InMemoryPlaylists,
        vectors: SoundVectorSource,
        query: MixQuery = AnchorQuery(),
    ) = PlaylistSuggestions(
        playlists = playlists,
        dismissals = dismissals,
        library = FakeSongReader(library),
        artists = FakeSongArtists(library),
        board = FakeScoreBoard(emptyList()),
        ranker =
            SuggestionRanker(
                setOf(ArtistLinkFilter(), AlbumLinkFilter(), TasteScoreFilter(), DismissedNeighbourFilter()),
            ),
        vectors = vectors,
        soundRanker = SoundSuggestionRanker(query = query),
        computeOn = EmptyCoroutineContext,
    )

    private suspend fun InMemoryPlaylists.with(vararg songs: Long): PlaylistId {
        val id = create("Gym", 1)
        addSongs(id, songs.map(::SongId), 1)
        return id
    }

    private suspend fun page(
        library: List<Song>,
        vectors: SoundVectorSource,
        members: LongArray = longArrayOf(1),
        dismissed: List<Long> = emptyList(),
    ): List<Long> {
        val playlists = InMemoryPlaylists(library)
        val id = playlists.with(*members)
        dismissed.forEach { dismissals.dismiss(id, SongId(it), 1) }
        return suggestions(library, playlists, vectors)
            .observe(id, SuggestionPlace.PLAYLIST_PAGE)
            .first()
            .map { it.id.value }
    }

    @Test
    fun `eight places go to sound and two to links`() =
        runTest {
            val library = listOf(member) + soundSongs() + linkSongs()

            assertEquals(soundIds.take(8) + linkIds.take(2), page(library, nearTo(soundSongs())))
        }

    @Test
    fun `links fill the places sound leaves empty`() =
        runTest {
            val library = listOf(member) + soundSongs(3) + linkSongs()

            assertEquals(soundIds.take(3) + linkIds.take(7), page(library, nearTo(soundSongs(3))))
        }

    @Test
    fun `sound fills the places links leave empty`() =
        runTest {
            val library = listOf(member) + soundSongs() + linkSongs(1)

            assertEquals(soundIds.take(9) + linkIds.take(1), page(library, nearTo(soundSongs())))
        }

    @Test
    fun `each main artist is suggested once, on both sides together`() =
        runTest {
            val library =
                listOf(
                    member,
                    suggestSong(101, artist = 5),
                    suggestSong(102, artist = 5),
                    suggestSong(103, artist = 6),
                    suggestSong(201, artist = 6, album = 1),
                    suggestSong(202, artist = 1),
                    suggestSong(203, artist = 1),
                )
            val vectors = FixedSound(1L to 0.0, 101L to 1.0, 102L to 2.0, 103L to 3.0)

            assertEquals(listOf(101L, 103L, 202L), page(library, vectors))
        }

    private fun refusing(members: Int): List<Song> =
        (1L..members).map { suggestSong(it, artist = 1) } +
            (11L..13L).map { suggestSong(it, artist = 9) } +
            suggestSong(101, artist = 9) +
            suggestSong(201, artist = 9, album = 1) +
            suggestSong(102, artist = 5)

    private val refusingSound = FixedSound(1L to 0.0, 101L to 1.0, 102L to 2.0)

    private fun albumMember(library: List<Song>) = library.map { if (it.id.value == 1L) member else it }

    @Test
    fun `two dismissals leave the artist in`() =
        runTest {
            val shown = page(albumMember(refusing(1)), refusingSound, dismissed = listOf(11, 12))

            assertEquals(listOf(101L, 102L), shown)
        }

    @Test
    fun `three dismissals take the artist out on both sides`() =
        runTest {
            val shown = page(albumMember(refusing(1)), refusingSound, dismissed = listOf(11, 12, 13))

            assertEquals(listOf(102L), shown)
        }

    @Test
    fun `an artist with as many playlist songs as dismissals stays`() =
        runTest {
            val library =
                (1L..3L).map { suggestSong(it, artist = 9) } +
                    (11L..13L).map { suggestSong(it, artist = 9) } +
                    suggestSong(101, artist = 9)
            val vectors = FixedSound(1L to 0.0, 101L to 1.0)

            val shown = page(library, vectors, members = longArrayOf(1, 2, 3), dismissed = listOf(11, 12, 13))

            assertEquals(listOf(101L), shown)
        }

    @Test
    fun `a copy of a playlist song does not come in through the links`() =
        runTest {
            val copy = suggestSong(201, artist = 1, album = 1).copy(title = "Song 1", tagArtistName = "Artist 1")
            val library = listOf(member, copy, suggestSong(202, artist = 1, album = 1))

            assertEquals(listOf(202L), page(library, FixedSound()))
        }

    @Test
    fun `a copy of a dismissed song does not come in on either side`() =
        runTest {
            val dismissed = suggestSong(11, artist = 9).copy(title = "Same", tagArtistName = "Nine")
            val library =
                listOf(
                    member,
                    dismissed,
                    suggestSong(101, artist = 9).copy(title = "Same", tagArtistName = "Nine"),
                    suggestSong(201, artist = 9, album = 1).copy(title = "Same", tagArtistName = "Nine"),
                    suggestSong(102, artist = 5),
                )

            val shown = page(library, FixedSound(1L to 0.0, 101L to 1.0, 102L to 2.0), dismissed = listOf(11))

            assertEquals(listOf(102L), shown)
        }

    @Test
    fun `a song that sounds the same as a dismissed one is a copy of it`() =
        runTest {
            val library = listOf(member, suggestSong(11), suggestSong(101), suggestSong(102))
            val vectors = FixedSound(1L to 0.0, 11L to 1.0, 101L to 1.0, 102L to 2.0)

            assertEquals(listOf(102L), page(library, vectors, dismissed = listOf(11)))
        }

    @Test
    fun `without profiles the links fill every place`() =
        runTest {
            val library = listOf(member) + soundSongs() + linkSongs()

            assertEquals(linkIds.take(10), page(library, FixedSound()))
            assertEquals(linkIds.take(10), page(library, FixedSound(101L to 1.0, 102L to 2.0)))
        }

    @Test
    fun `a sound source that fails counts as no sound`() =
        runTest {
            val library = listOf(member) + linkSongs(2)
            val broken =
                object : SoundVectorSource {
                    override suspend fun space(): SoundSpace = error("unreadable")
                }

            assertEquals(linkIds.take(2), page(library, broken))
        }

    @Test
    fun `adding and dismissing renew the list without reading sound or the anchors again`() =
        runTest {
            val library = listOf(member) + soundSongs(3)
            val playlists = InMemoryPlaylists(library)
            val id = playlists.with(1)
            val vectors = nearTo(soundSongs(3))
            var prepared = 0
            val counting =
                object : MixQuery {
                    override fun ranking(
                        space: SoundSpace,
                        anchors: List<DoubleArray>,
                    ) = AnchorQuery().ranking(space, anchors).also { prepared++ }
                }
            val seen = mutableListOf<List<Long>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                suggestions(library, playlists, vectors, counting)
                    .observe(id, SuggestionPlace.PLAYLIST_PAGE)
                    .collect { shown -> seen += shown.map { it.id.value } }
            }

            dismissals.dismiss(id, SongId(102), 2)
            assertEquals(1, prepared)

            playlists.addSongs(id, listOf(SongId(101)), 3)

            assertEquals(listOf(listOf(101L, 102L, 103L), listOf(101L, 103L), listOf(103L)), seen)
            assertEquals(1, vectors.reads)
        }
}
