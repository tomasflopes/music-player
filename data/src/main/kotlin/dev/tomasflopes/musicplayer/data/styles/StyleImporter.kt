package dev.tomasflopes.musicplayer.data.styles

import android.util.Log
import androidx.room.withTransaction
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.SyncPaths
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.entity.SongStyleEntity
import dev.tomasflopes.musicplayer.data.db.entity.StyleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject

data class StyleImportResult(
    val matched: Int,
    val skipped: Int,
)

class StyleImporter
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val settings: SettingsRepository,
    ) {
        suspend fun importFrom(input: InputStream): StyleImportResult =
            withContext(Dispatchers.IO) {
                val root = checkNotNull(settings.musicRoot.first()) { "no music folder" }.relativePath
                val file = StyleFileReader.read(input)
                val styleIds = file.styles.mapTo(HashSet()) { it.id }
                db
                    .withTransaction {
                        val songIds = songIdsUnder(root)
                        val rows = LinkedHashMap<Long, SongStyleEntity>()
                        for (song in file.songs) {
                            val id = songIds[SyncPaths.key(song.path)]
                            if (id != null && song.styleId in styleIds) {
                                rows.putIfAbsent(id, SongStyleEntity(id, song.styleId, song.margin))
                            }
                        }
                        val dao = db.styleDao()
                        dao.clearSongStyles()
                        dao.clearStyles()
                        dao.insertStyles(file.styles.map { StyleEntity(it.id, it.name) })
                        dao.insertSongStyles(rows.values.toList())
                        StyleImportResult(rows.size, file.songs.size - rows.size)
                    }.also { Log.i(TAG, "styles: ${it.matched} songs, ${it.skipped} skipped") }
            }

        private suspend fun songIdsUnder(root: String): Map<String, Long> {
            val prefix = SyncPaths.key(root)
            val ids = HashMap<String, Long>()
            db
                .soundProfileDao()
                .importTargets()
                .sortedByDescending { it.inLibrary }
                .forEach {
                    val path = SyncPaths.key(it.path)
                    if (path.startsWith(prefix)) ids.putIfAbsent(path.removePrefix(prefix), it.id)
                }
            return ids
        }

        private companion object {
            const val TAG = "StyleImporter"
        }
    }
