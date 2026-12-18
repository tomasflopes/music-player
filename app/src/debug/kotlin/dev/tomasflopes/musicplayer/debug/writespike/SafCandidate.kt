package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import javax.inject.Inject

private const val PARTIAL_MIME = "application/octet-stream"

/** A write grant on the Music tree. `renameDocument` cannot replace, so replace deletes the target first. */
class SafCandidate
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val folder: SpikeFolder,
        private val tree: SafTree,
    ) : StoppableCandidate {
        override val id = "saf"
        private val resolver = context.contentResolver

        override fun access(): AccessState =
            when {
                Environment.isExternalStorageManager() -> AccessState.Blocked("all files access is on")
                tree.grant()?.isWritePermission == true -> AccessState.Ready
                else -> AccessState.NeedsScreen(picker(), "Write access to Music")
            }

        private fun picker(): Intent {
            val music = DocumentsContract.buildDocumentUri(AUTHORITY, SafTree.MUSIC_ID)
            return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI, music)
        }

        override suspend fun consentFor(batch: WriteBatch): IntentSender? = null

        override suspend fun add(
            path: String,
            content: SpikeContent,
        ) = withContext(Dispatchers.IO) { rename(writePartial(path, content), path) }

        override suspend fun replace(
            path: String,
            content: SpikeContent,
        ) = replaceStopping(path, content) {}

        override suspend fun replaceStopping(
            path: String,
            content: SpikeContent,
            between: suspend () -> Unit,
        ) = withContext(Dispatchers.IO) {
            val partial = writePartial(path, content)
            remove(path)
            between()
            rename(partial, path)
        }

        override suspend fun delete(path: String) = withContext(Dispatchers.IO) { remove(path) }

        private fun remove(path: String) {
            val uri = tree.uri(folder.check(path))
            if (!tree.exists(uri)) return
            guard(uri)
            check(DocumentsContract.deleteDocument(resolver, uri)) { "deleteDocument returned false" }
        }

        private fun writePartial(
            path: String,
            content: SpikeContent,
        ): Uri {
            // A leftover would make createDocument pick "name (1)".
            remove("$path.partial")
            val full = folder.check("$path.partial")
            val name = full.substringAfterLast('/')
            val parent = tree.uri(full.substringBeforeLast('/'))
            val uri = checkNotNull(DocumentsContract.createDocument(resolver, parent, PARTIAL_MIME, name))
            guard(uri)
            requireName(uri, name)
            checkNotNull(resolver.openFileDescriptor(uri, "wt")).use { descriptor ->
                FileOutputStream(descriptor.fileDescriptor).use {
                    content.writeTo(it)
                    it.fd.sync()
                }
            }
            return uri
        }

        private fun rename(
            partial: Uri,
            path: String,
        ) {
            val name = folder.check(path).substringAfterLast('/')
            guard(partial)
            val renamed = DocumentsContract.renameDocument(resolver, partial, name) ?: partial
            requireName(renamed, name)
        }

        private fun guard(uri: Uri) {
            folder.checkStoragePath(DocumentsContract.getDocumentId(uri).removePrefix(SafTree.VOLUME))
        }

        private fun requireName(
            uri: Uri,
            name: String,
        ) {
            val final = tree.displayName(uri)
            check(final == name) { "Final name is '$final', asked for '$name'" }
        }

        private companion object {
            const val AUTHORITY = "com.android.externalstorage.documents"
        }
    }
