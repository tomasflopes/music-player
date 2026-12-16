package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/** The persisted grant on the Music tree (ADR 0005), and documents under it addressed by storage path. */
class SafTree
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val resolver = context.contentResolver

        fun grant() = resolver.persistedUriPermissions.firstOrNull { isMusic(it.uri) }

        fun tree(): Uri = checkNotNull(grant()) { "No grant on the Music folder: pick Music in the app first" }.uri

        fun uri(storagePath: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree(), id(storagePath))

        fun displayName(uri: Uri): String? =
            resolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }

        fun exists(uri: Uri): Boolean =
            try {
                displayName(uri) != null
            } catch (ignored: IllegalArgumentException) {
                // ExternalStorageProvider wraps FileNotFoundException like this for a missing document.
                false
            } catch (ignored: FileNotFoundException) {
                false
            }

        /** Storage paths of every file under [directory], cancellable between folders. */
        suspend fun walk(directory: String): List<String> =
            withContext(Dispatchers.IO) {
                val tree = tree()
                val files = mutableListOf<String>()
                val folders = ArrayDeque<String>()
                if (exists(uri(directory))) folders += id(directory)
                while (folders.isNotEmpty()) {
                    coroutineContext.ensureActive()
                    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folders.removeFirst())
                    val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
                    resolver.query(children, columns, null, null, null)?.use {
                        while (it.moveToNext()) {
                            val child = it.getString(0)
                            if (it.getString(1) == Document.MIME_TYPE_DIR) {
                                folders += child
                            } else {
                                files += child.removePrefix(VOLUME)
                            }
                        }
                    }
                }
                files
            }

        private fun id(storagePath: String) = VOLUME + storagePath

        companion object {
            const val VOLUME = "primary:"
            const val MUSIC_ID = "primary:Music"

            fun isMusic(tree: Uri) =
                DocumentsContract.isTreeUri(tree) && DocumentsContract.getTreeDocumentId(tree) == MUSIC_ID
        }
    }
