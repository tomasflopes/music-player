package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.analysis.contract.SeededSoundSource
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundFixtureSong
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundLibraryEdits
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundSourceFactory
import dev.tomasflopes.musicplayer.core.analysis.contract.SoundVectorSourceContract
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

class FakeSoundVectorSource(
    songs: List<SoundFixtureSong>,
    private val ids: MutableMap<String, Long>,
) : SoundVectorSource,
    SoundLibraryEdits {
    private val songs = songs.associateByTo(LinkedHashMap()) { it.key }
    private var built: SoundSpace? = null

    override suspend fun space(): SoundSpace =
        built ?: SoundVectorizer()
            .vectorize(
                songs.values
                    .filter { it.inLibrary && it.currentVersion && it.fileUnchanged }
                    .map { RawSoundProfile(ids.getValue(it.key), it.fixed()) },
            ).also { built = it }

    override fun add(song: SoundFixtureSong) {
        ids[song.key] = ids.values.max() + 1
        replace(song)
    }

    override fun replace(song: SoundFixtureSong) {
        songs[song.key] = song
        built = null
    }

    override fun retire(key: String) {
        songs.remove(key)
        built = null
    }
}

class FakeSoundVectorSourceContractTest {
    @TestFactory
    fun `the fake meets the sound vector source contract`(): List<DynamicTest> =
        SoundVectorSourceContract
            .checks(
                SoundSourceFactory { songs ->
                    val ids = songs.mapIndexed { index, song -> song.key to (100L - index * 7) }.toMap().toMutableMap()
                    val fake = FakeSoundVectorSource(songs, ids)
                    SeededSoundSource(fake, fake) { ids.getValue(it) }
                },
            ).map { check -> DynamicTest.dynamicTest(check.name) { check.run() } }
}
