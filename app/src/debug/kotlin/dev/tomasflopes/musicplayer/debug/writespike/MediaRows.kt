package dev.tomasflopes.musicplayer.debug.writespike

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

data class MediaRow(
    /** In the audio, video or image collection; null for other kinds, which the media requests do not take. */
    val uri: Uri?,
    val filesUri: Uri,
    val path: String,
    val size: Long,
    val owner: String?,
)

/** MediaStore rows of files under the spike folder. */
class MediaRows
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val folder: SpikeFolder,
    ) {
        private val resolver = context.contentResolver
        private val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        fun all(): List<MediaRow> =
            query(files, "${FileColumns.RELATIVE_PATH} LIKE ?", arrayOf("${SpikeFolder.PATH}/%"))

        fun count(): Int =
            checkNotNull(
                resolver.query(
                    files,
                    arrayOf(FileColumns._ID),
                    "${FileColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("${SpikeFolder.PATH}/%"),
                    null,
                ),
            ).use { it.count }

        fun find(path: String): MediaRow? {
            val full = folder.check(path)
            return query(
                files,
                "${FileColumns.RELATIVE_PATH} = ? AND ${FileColumns.DISPLAY_NAME} = ?",
                arrayOf(full.substringBeforeLast('/') + "/", full.substringAfterLast('/')),
            ).firstOrNull { it.path == path }
        }

        /** One file's row, pending or not; null when there is none. */
        fun state(path: String): IndexedRow? {
            val full = folder.check(path)
            val columns =
                arrayOf(FileColumns.IS_PENDING, FileColumns.SIZE, FileColumns.DATE_MODIFIED, FileColumns.DURATION)
            val args =
                Bundle().apply {
                    putString(
                        ContentResolver.QUERY_ARG_SQL_SELECTION,
                        "${FileColumns.RELATIVE_PATH} = ? AND ${FileColumns.DISPLAY_NAME} = ?",
                    )
                    putStringArray(
                        ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                        arrayOf(full.substringBeforeLast('/') + "/", full.substringAfterLast('/')),
                    )
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                }
            return checkNotNull(resolver.query(files, columns, args, null)).use {
                if (!it.moveToFirst()) return@use null

                fun long(column: Int) = if (it.isNull(column)) null else it.getLong(column)
                var column = 0
                IndexedRow(
                    pending = it.getInt(column++) != 0,
                    size = long(column++),
                    modifiedSec = long(column++),
                    durationMs = long(column),
                )
            }
        }

        /** Reads the row again, right before a write or a delete: throws if it is not inside the folder. */
        fun guard(uri: Uri) {
            val columns = arrayOf(FileColumns.RELATIVE_PATH, FileColumns.DISPLAY_NAME)
            checkNotNull(resolver.query(uri, columns, null, null, null)).use {
                check(it.moveToFirst()) { "No MediaStore row: $uri" }
                folder.checkStoragePath(it.getString(0) + it.getString(1))
            }
        }

        private fun query(
            collection: Uri,
            selection: String,
            args: Array<String>,
        ): List<MediaRow> {
            val columns =
                arrayOf(
                    FileColumns._ID,
                    FileColumns.RELATIVE_PATH,
                    FileColumns.DISPLAY_NAME,
                    FileColumns.SIZE,
                    FileColumns.OWNER_PACKAGE_NAME,
                    FileColumns.MEDIA_TYPE,
                    FileColumns.MIME_TYPE,
                )
            val rows = mutableListOf<MediaRow>()
            resolver.query(collection, columns, selection, args, null)?.use {
                while (it.moveToNext()) {
                    var column = 0
                    val id = it.getLong(column++)
                    val full = it.getString(column++) + it.getString(column++)
                    val size = it.getLong(column++)
                    val owner = it.getString(column++)
                    val type = it.getInt(column++)
                    // A folder row has no mime type.
                    if (it.getString(column) == null || !full.startsWith("${SpikeFolder.PATH}/")) continue
                    rows +=
                        MediaRow(
                            uri = mediaCollection(type)?.let { base -> ContentUris.withAppendedId(base, id) },
                            filesUri = ContentUris.withAppendedId(files, id),
                            path = folder.checkStoragePath(full),
                            size = size,
                            owner = owner,
                        )
                }
            }
            return rows
        }

        private fun mediaCollection(type: Int): Uri? {
            val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
            return when (type) {
                FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.getContentUri(volume)
                FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.getContentUri(volume)
                FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.getContentUri(volume)
                else -> null
            }
        }
    }
