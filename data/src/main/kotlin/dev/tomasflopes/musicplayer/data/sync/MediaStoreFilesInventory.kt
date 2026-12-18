package dev.tomasflopes.musicplayer.data.sync

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LocalFile
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.data.scan.MusicRootLocation
import dev.tomasflopes.musicplayer.data.scan.TreeUriMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The phone's MP3s from `MediaStore.Files`, so `.mp3` in any case and files the audio lister misses are seen
 * (ADR 0123). A pending row, or one without a size, takes its size from the document through the grant.
 */
class MediaStoreFilesInventory(
    private val resolver: ContentResolver,
    private val settings: SettingsRepository,
) : PhoneInventory {
    override suspend fun list(): List<LocalFile> =
        withContext(Dispatchers.IO) {
            val root = settings.musicRoot.first() ?: return@withContext emptyList()
            val tree = Uri.parse(root.treeUri)
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val selection =
                "${FileColumns.RELATIVE_PATH} LIKE ? ESCAPE '\\' AND ${FileColumns.DISPLAY_NAME} LIKE '%.mp3' " +
                    "AND ${FileColumns.DISPLAY_NAME} NOT LIKE '%.partial'"
            val args = arrayOf(TreeUriMapper.likePattern(MusicRootLocation(root.volumeName, root.relativePath)))
            val files = mutableListOf<LocalFile>()
            resolver.query(MediaStore.Files.getContentUri(root.volumeName), COLUMNS, selection, args, null)?.use {
                while (it.moveToNext()) {
                    val path =
                        InventoryPaths.localPath(root.relativePath, it.getString(PATH), it.getString(NAME)) ?: continue
                    val pending = it.getInt(PENDING) == 1
                    val size = if (pending || it.isNull(SIZE)) documentSize(tree, "$treeId/$path") else it.getLong(SIZE)
                    if (size != null) files += LocalFile(path, size)
                }
            }
            files
        }

    private fun documentSize(
        tree: Uri,
        id: String,
    ): Long? =
        runCatching {
            resolver
                .query(
                    DocumentsContract.buildDocumentUriUsingTree(tree, id),
                    arrayOf(Document.COLUMN_SIZE),
                    null,
                    null,
                    null,
                )?.use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }
        }.getOrNull()

    private companion object {
        const val PATH = 0
        const val NAME = 1
        const val SIZE = 2
        const val PENDING = 3
        val COLUMNS =
            arrayOf(FileColumns.RELATIVE_PATH, FileColumns.DISPLAY_NAME, FileColumns.SIZE, FileColumns.IS_PENDING)
    }
}
