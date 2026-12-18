package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.data.scan.MediaStoreSongLister
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.time.measureTimedValue

private const val SHOWN = 20

/** Which listing of the whole picked folder sees every file. Opens no file and changes nothing. */
class ListingCompare
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val settings: SettingsRepository,
        private val tree: SafTree,
        private val inventory: PhoneInventory,
    ) {
        suspend fun run(progress: (String) -> Unit): String =
            withContext(Dispatchers.IO) {
                val root = checkNotNull(settings.musicRoot.first()) { "No music folder picked" }
                val folder = root.relativePath.trimEnd('/')
                val out = StringBuilder("## listings of $folder \n")
                val listings =
                    linkedMapOf<String, suspend () -> List<String>>(
                        "app lister" to { MediaStoreSongLister(context.contentResolver).list(root).map { it.path } },
                        "MediaStore.Files" to { mediaStoreFiles(folder) },
                        "PhoneInventory" to { inventory.list().map { root.relativePath + it.path } },
                        "SAF walk" to { tree.walk(folder).filter(::isMp3) },
                    )
                val seen =
                    listings.mapValues { (name, list) ->
                        progress("Listing: $name")
                        try {
                            val (paths, time) = measureTimedValue { list() }
                            out.appendLine("$name: ${paths.size} files in $time")
                            paths.toSet()
                        } catch (e: SecurityException) {
                            out.appendLine("$name: failed, ${e.javaClass.name}: ${e.message}")
                            null
                        }
                    }
                seen.forEach { (one, first) ->
                    seen.forEach { (other, second) ->
                        val missing = if (first == null || second == null) emptySet() else first - second
                        if (missing.isNotEmpty()) {
                            out.appendLine("in $one, not in $other: ${missing.size}")
                            missing.sorted().take(SHOWN).forEach { out.appendLine("  $it") }
                        }
                    }
                }
                out.toString()
            }

        private fun isMp3(path: String) = path.endsWith(".mp3", ignoreCase = true)

        private fun mediaStoreFiles(folder: String): List<String> {
            val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val columns = arrayOf(FileColumns.RELATIVE_PATH, FileColumns.DISPLAY_NAME)
            val paths = mutableListOf<String>()
            context.contentResolver
                .query(files, columns, "${FileColumns.RELATIVE_PATH} LIKE ?", arrayOf("$folder/%"), null)
                ?.use {
                    while (it.moveToNext()) {
                        val path = it.getString(0) + it.getString(1)
                        if (isMp3(path)) paths += path
                    }
                }
            return paths
        }
    }
