package dev.tomasflopes.musicplayer.data.db

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTracks
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.SongNumber
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.AlbumOrder
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.data.albumcover.RoomAlbumTrackStore
import dev.tomasflopes.musicplayer.data.albumcover.RoomMissingSongStore
import dev.tomasflopes.musicplayer.data.repo.RoomSongReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumTrackStoreTest {
    private val db = inMemoryDatabase()
    private val store = RoomAlbumTrackStore(db.albumTrackDao(), db.albumCoverDao())
    private val reader = RoomSongReader(db)

    @After
    fun close() = db.close()

    private class Fixture(
        val album: Long,
        val artist: Long,
        val songs: List<Long>,
    )

    private suspend fun fixture(vararg files: String): Fixture {
        val artist = db.artist("A")
        val album = db.album("Alpha", "A")
        return Fixture(album, artist, files.map { db.songScanDao().insert(songEntity(it, artist, album)) })
    }

    private suspend fun keep(
        album: Long,
        vararg numbers: Pair<Long, Pair<Int, Int>>,
    ) = store.keep(
        listOf(
            AlbumTracks(
                AlbumId(album),
                TrackLookup(true, 5, "signature"),
                numbers.map { SongNumber(SongId(it.first), it.second.second, it.second.first) },
            ),
        ),
    )

    private suspend fun listed(album: Long) =
        reader.observeAlbumSongs(AlbumId(album)).first().map { Triple(it.fileName, it.discNumber, it.trackNumber) }

    @Test
    fun onlyAlbumsWithTwoSongsAndNoNumberOfTheirOwnAreAsked() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")
            val single = db.album("Single", "A")
            db.songScanDao().insert(songEntity("s.mp3", two.artist, single))
            val numbered = db.album("Numbered", "A")
            db.songScanDao().insert(songEntity("n1.mp3", two.artist, numbered, track = 1))
            db.songScanDao().insert(songEntity("n2.mp3", two.artist, numbered))

            assertEquals(listOf(two.album), store.unnumberedAlbums().map { it.id.value })
            assertEquals(AlbumTrackProgress(1, 0), store.observeProgress().first())

            keep(two.album)

            assertEquals(TrackLookup(true, 5, "signature"), store.unnumberedAlbums().single().lookup)
            assertEquals(AlbumTrackProgress(1, 1), store.observeProgress().first())
        }

    @Test
    fun theLookupOfOneAlbumIsObserved() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")

            assertEquals(null, store.observeLookup(AlbumId(two.album)).first())

            keep(two.album)

            assertEquals(TrackLookup(true, 5, "signature"), store.observeLookup(AlbumId(two.album)).first())
        }

    @Test
    fun fetchedNumbersCountUntilOneSongBringsItsOwn() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3", "c.mp3")
            val (a, b) = two.songs

            keep(two.album, a to (2 to 1), b to (1 to 2))

            assertEquals(
                listOf(Triple("b.mp3", 1, 2), Triple("a.mp3", 2, 1), Triple("c.mp3", null, null)),
                listed(two.album),
            )

            db.songScanDao().insert(songEntity("d.mp3", two.artist, two.album, track = 4))

            assertEquals(
                listOf(
                    Triple("d.mp3", null, 4),
                    Triple("a.mp3", null, null),
                    Triple("b.mp3", null, null),
                    Triple("c.mp3", null, null),
                ),
                listed(two.album),
            )
        }

    @Test
    fun theQueryAndAlbumOrderAgree() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3", "c.mp3", "d.mp3", "e.mp3")
            val (a, b, c) = two.songs
            keep(two.album, c to (1 to 1), a to (2 to 1), b to (1 to 2))

            val queried =
                db
                    .songDao()
                    .observeAlbumSongs(two.album)
                    .first()
                    .map { it.song.fileName }
            val ordered =
                reader
                    .observeSongs()
                    .first()
                    .sortedWith(AlbumOrder)
                    .map { it.fileName }

            assertEquals(listOf("c.mp3", "b.mp3", "a.mp3", "d.mp3", "e.mp3"), queried)
            assertEquals(queried, ordered)
        }

    @Test
    fun aSongThatMovesLosesItsNumberAndDepartedAlbumsAreForgotten() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")
            val (a, b) = two.songs
            keep(two.album, a to (1 to 1), b to (1 to 2))
            val other = db.album("Other", "A")

            db.openHelper.writableDatabase.execSQL("UPDATE song SET album_id = $other WHERE id = $a")

            assertEquals(listOf(Triple("a.mp3", null, null)), listed(other))

            db.songScanDao().setInLibrary(a, false)
            db.songScanDao().setInLibrary(b, false)
            store.forgetDeparted()
            db.songScanDao().setInLibrary(b, true)

            assertEquals(listOf(Triple("b.mp3", null, null)), listed(two.album))
        }

    @Test
    fun aNewLookupReplacesTheMissingTracksButKeepsThemHidden() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")

            fun lookup(vararg ids: Long) =
                AlbumTracks(
                    AlbumId(two.album),
                    TrackLookup(true, 5, "signature", tracksKnown = true),
                    emptyList(),
                    ids.map { MissingTrack(it, "T$it", "A", it.toInt(), 1, 100) },
                )

            fun rows() =
                db.query("SELECT track_id, hidden FROM album_missing_track ORDER BY track_id", null).use {
                    buildList { while (it.moveToNext()) add(it.getLong(0) to it.getInt(1)) }
                }

            store.keep(listOf(lookup(3, 4)))
            db.openHelper.writableDatabase.execSQL("UPDATE album_missing_track SET hidden = 1 WHERE track_id = 4")
            store.keep(listOf(lookup(4, 5)))

            assertEquals(listOf(4L to 1, 5L to 0), rows())

            two.songs.forEach { db.songScanDao().setInLibrary(it, false) }
            store.forgetDeparted()

            assertEquals(emptyList<Pair<Long, Int>>(), rows())
        }

    @Test
    fun aFoundAlbumIsStillAskedAfterASongBringsItsOwnNumber() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")
            keep(two.album)

            db.songScanDao().insert(songEntity("c.mp3", two.artist, two.album, track = 3))

            assertEquals(
                3,
                store
                    .unnumberedAlbums()
                    .single()
                    .songs.size,
            )
        }

    @Test
    fun missingTracksComeWithTheirAlbumAndTheArtistsOtherSongs() =
        runBlocking {
            val two = fixture("a.mp3", "b.mp3")
            val guest = db.artist("G")
            val loose = db.songScanDao().insert(songEntity("c.mp3", guest, null))
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO song_feature (song_id, artist_id, raw_name) VALUES ($loose, ${two.artist}, NULL)",
            )
            val missing = RoomMissingSongStore(db.albumTrackDao()) { setOf(it) }
            store.keep(
                listOf(
                    AlbumTracks(
                        AlbumId(two.album),
                        TrackLookup(true, 5, "signature", tracksKnown = true),
                        emptyList(),
                        listOf(MissingTrack(3, "T", "A", 3, 1, 100)),
                    ),
                ),
            )
            missing.setHidden(AlbumId(two.album), 3, true)

            val known = missing.observeKnown(AlbumId(two.album)).first().single()

            assertEquals(two.songs, known.songs.map { it.id.value })
            assertEquals(listOf(true), known.unmatched.map { it.hidden })
            assertEquals(listOf("G", "A"), missing.songsBy(setOf("A")).single { it.album == null }.artists)
        }
}
