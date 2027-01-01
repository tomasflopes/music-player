package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverFiles
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverKind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

const val MAX_COVER_BYTES = 2 * 1024 * 1024

private const val FETCHED_FOLDER = "album_covers"
private const val CHOSEN_FOLDER = "album_covers_chosen"

class AlbumCoverFileStore(
    private val root: File,
    private val decodes: (ByteArray) -> Boolean,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AlbumCoverFiles {
    fun file(
        kind: AlbumCoverKind,
        fileName: String,
    ): File = File(folder(kind), fileName)

    @Suppress("SwallowedException") // a full disk is a failed save
    override suspend fun save(
        bytes: ByteArray,
        kind: AlbumCoverKind,
    ): String? =
        withContext(io) {
            if (bytes.size >= MAX_COVER_BYTES || !decodes(bytes)) return@withContext null
            val name = UUID.randomUUID().toString()
            val temporary = File(folder(kind), "$name.tmp")
            try {
                folder(kind).mkdirs()
                temporary.writeBytes(bytes)
                name.takeIf { temporary.renameTo(file(kind, name)) }
            } catch (e: IOException) {
                null
            } finally {
                temporary.delete()
            }
        }

    override fun exists(
        kind: AlbumCoverKind,
        fileName: String,
    ): Boolean = file(kind, fileName).isFile

    override fun delete(
        kind: AlbumCoverKind,
        fileName: String,
    ) {
        file(kind, fileName).delete()
    }

    override fun olderThan(
        kind: AlbumCoverKind,
        ageMs: Long,
    ): List<String> {
        val before = System.currentTimeMillis() - ageMs
        return folder(kind)
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < before }
            .map { it.name }
    }

    private fun folder(kind: AlbumCoverKind): File = File(root, coverFolder(kind))
}

internal fun coverFolder(kind: AlbumCoverKind): String =
    if (kind == AlbumCoverKind.CHOSEN) CHOSEN_FOLDER else FETCHED_FOLDER
