package dev.tomasflopes.musicplayer.data.analysis

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.analysis.HandBuiltProfilerV1
import dev.tomasflopes.musicplayer.core.analysis.ProfileBlobCodec
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.core.analysis.contract.SeededSoundSource
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundFixtureSong
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundLibraryEdits
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundSourceFactory
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundVectorSourceContract
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.rollout
import dev.tomasflopes.musicplayer.data.db.songEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The `SoundVectorSource` contract against Room, in `deviceCheck` (ADR 0009, 0069). Every scenario gets its own
 * in-memory database, so the contract's songs never see each other's rows.
 */
@RunWith(AndroidJUnit4::class)
class RoomSoundVectorSourceTest {
    private val profiler = HandBuiltProfilerV1()
    private val databases = mutableListOf<MusicDatabase>()

    @After
    fun close() {
        databases.forEach { it.close() }
    }

    private val factory =
        SoundSourceFactory { songs ->
            val db = inMemoryDatabase().also { databases += it }
            val library = RoomLibrary(db)
            songs.forEach(library::add)
            SeededSoundSource(RoomSoundVectorSource(db, rollout(db)), library, library.ids::getValue)
        }

    /** Song rows are 100 bytes long (`songEntity`); a replaced file is a profile made from another size. */
    private inner class RoomLibrary(
        private val db: MusicDatabase,
    ) : SoundLibraryEdits {
        val ids = HashMap<String, Long>()
        private val artist = runBlocking { db.artist("Artist") }
        private var writes = 0L

        override fun add(song: SoundFixtureSong) {
            val row = songEntity("${song.key}.mp3", artist, inLibrary = song.inLibrary)
            ids[song.key] = runBlocking { db.songScanDao().insert(row) }
            replace(song)
        }

        override fun replace(song: SoundFixtureSong) {
            val blob = ProfileBlobCodec.encode(SoundProfile(song.fixed(), FloatArray(3)))
            val version = if (song.currentVersion) profiler.version else profiler.version + 1
            val size = if (song.fileUnchanged) 100L else 999L
            val id = ids.getValue(song.key)
            runBlocking { db.soundProfileDao().upsert(SoundProfileEntity(id, version, blob, "mac", size, ++writes)) }
        }

        override fun retire(key: String) {
            runBlocking { db.songScanDao().setInLibrary(ids.getValue(key), false) }
        }
    }

    @Test
    fun twoCallsAtTheSameTimeAfterAChangeGiveOneInstance() =
        runBlocking {
            val seeded = factory.create(listOf(SoundFixtureSong("a", 500f, 0.1f, 1f, 0.2f, 0.02f)))
            val old = seeded.source.space()
            seeded.edits.add(SoundFixtureSong("b", 1500f, 0.3f, 2f, 0.4f, 0.04f))

            val (first, second) =
                listOf(async(Dispatchers.IO) { seeded.source.space() }, async(Dispatchers.IO) { seeded.source.space() })
                    .awaitAll()

            assertNotSame(old, first)
            assertSame(first, second)
        }

    @Test
    fun roomMeetsTheSoundVectorSourceContract() {
        val failures =
            SoundVectorSourceContract.checks(factory).mapNotNull { check ->
                runCatching { check.run() }.exceptionOrNull()?.let { "${check.name}: ${it.message}" }
            }

        assertTrue("Failed checks:\n${failures.joinToString("\n")}", failures.isEmpty())
    }
}
