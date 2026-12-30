package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SongArtistKeys
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.Normalizer
import javax.inject.Inject

sealed interface NewSession {
    data class Created(
        val session: LabelSession,
    ) : NewSession

    /** Only [profiled] different songs have a sound profile; a session needs [LabelConfig.SONGS]. */
    data class TooFewSongs(
        val profiled: Int,
    ) : NewSession
}

/** Where sessions come from and where a song's audio is. */
interface SessionSource {
    suspend fun create(
        seed: Long,
        now: Long,
    ): NewSession

    /** The address of each song still in the library. */
    suspend fun locations(): Map<Long, String>
}

/** The size of each file of the library, by song id. */
fun interface FileSizes {
    suspend fun all(): Map<Long, Long>
}

/** Sessions from the library on this phone. */
@Suppress("LongParameterList")
class LibrarySessionSource
    @Inject
    constructor(
        private val songReader: SongReader,
        private val vectors: SoundVectorSource,
        private val profiles: TransitionProfileSource,
        private val settings: SettingsRepository,
        private val fileSizes: FileSizes,
        private val active: ActiveProfilerVersion,
    ) : SessionSource {
        private val picker = SongPicker()

        override suspend fun create(
            seed: Long,
            now: Long,
        ): NewSession =
            withContext(Dispatchers.Default) {
                val songs = songs()
                val space = vectors.space()
                val pickSongs = songs.mapValues { (_, song) -> pickSong(song) }
                val available = picker.eligible(space, pickSongs::get).size
                if (available < LabelConfig.SONGS) return@withContext NewSession.TooFewSongs(available)
                val picked = picker.pick(space, LabelConfig.SONGS, seed, pickSongs::get)
                val root =
                    settings.musicRoot
                        .first()
                        ?.relativePath
                        .orEmpty()
                        .trim('/')
                val prefix = if (root.isEmpty()) "" else "$root/"
                val sizes = fileSizes.all()
                val starts = picked.associateWith { ClipStart.of(songs.getValue(it).durationMs, profiles.profile(it)) }
                val items =
                    SessionOrder.of(picked, seed).map { slot ->
                        val path = songs.getValue(slot.songId).path
                        LabelItem(
                            songId = slot.songId,
                            path = Normalizer.normalize(path, Normalizer.Form.NFC).removePrefix(prefix),
                            size = sizes.getValue(slot.songId),
                            clipStartMs = starts.getValue(slot.songId),
                            repeat = slot.repeat,
                            test = slot.test,
                        )
                    }
                NewSession.Created(LabelSession(now, seed, active.current(), items))
            }

        override suspend fun locations(): Map<Long, String> = songs().mapValues { it.value.contentUri }

        private suspend fun songs(): Map<Long, Song> = songReader.observeSongs().first().associateBy { it.id.value }

        private fun pickSong(song: Song) = PickSong(song.duplicateKey(), SongArtistKeys.key(song.tagArtistName))
    }
