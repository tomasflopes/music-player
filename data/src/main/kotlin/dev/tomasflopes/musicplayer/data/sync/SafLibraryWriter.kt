package dev.tomasflopes.musicplayer.data.sync

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.PartialFile
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
import dev.tomasflopes.musicplayer.core.sync.SyncPaths
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.core.sync.WriteRefusedException
import dev.tomasflopes.musicplayer.core.sync.partials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.OutputStream

data class StoredFile(
    val path: String,
    val uri: Uri,
    val size: Long,
)

@Suppress("TooManyFunctions") // all the steps of one SAF writer
class SafLibraryWriter(
    private val resolver: ContentResolver,
    private val settings: SettingsRepository,
    private val journal: PartialJournal,
    private val base: String = "",
    private val beforeRename: suspend () -> Unit = {},
    private val onListing: () -> Unit = {},
) : LibraryWriter {
    private class Node(
        val id: String,
        val name: String,
        val isDir: Boolean,
        val size: Long,
    )

    private class Scope(
        val tree: Uri,
        val treeId: String,
    )

    override suspend fun access(): WriteAccess =
        withContext(Dispatchers.IO) {
            val root = settings.musicRoot.first()
            val grant =
                root?.let { r ->
                    resolver.persistedUriPermissions.firstOrNull { it.uri.toString() == r.treeUri }
                }
            when {
                root == null -> WriteAccess.NoMusicRoot
                grant?.isWritePermission == true -> WriteAccess.Ready
                else -> WriteAccess.NeedsWriteGrant(root.treeUri)
            }
        }

    override suspend fun writePartial(
        path: String,
        version: Long,
        resume: Boolean,
        body: suspend (OutputStream) -> Unit,
    ) {
        SyncPaths.check(path)
        withContext(Dispatchers.IO) {
            val scope = scope()
            // Journal before the file exists, so no partial can be on disk without an entry.
            journal.add(prefix(scope), path, version)
            val dir = resolveDir(scope, path.split('/').dropLast(1), create = true)!!
            val name = SyncPaths.partialName(path.substringAfterLast('/'), version)
            val old = find(scope, dir, name)
            val appending = resume && old != null
            // A leftover would make createDocument pick "name (1)".
            if (old != null && !appending) remove(scope, old.id)
            val uri =
                if (appending) {
                    uriOf(scope, old.id)
                } else {
                    create(scope, dir, name, MIME_PARTIAL, path)
                }
            val mode = if (appending) "wa" else "w"
            checkNotNull(resolver.openFileDescriptor(uri, mode)).use { descriptor ->
                FileOutputStream(descriptor.fileDescriptor).use { out ->
                    body(out)
                    out.flush()
                    out.fd.sync()
                }
            }
        }
    }

    override suspend fun commit(
        path: String,
        version: Long,
        expectedSize: Long,
    ) {
        SyncPaths.check(path)
        withContext(Dispatchers.IO) {
            val scope = scope()
            val dir = resolveDir(scope, path.split('/').dropLast(1), create = false)
            val name = path.substringAfterLast('/')
            val partial =
                dir?.let { find(scope, it, SyncPaths.partialName(name, version)) }
                    ?: refuse(path, "no partial for $path")
            if (partial.size != expectedSize) {
                refuse(path, "partial is ${partial.size} bytes, expected $expectedSize")
            }
            find(scope, dir, name)?.let { remove(scope, it.id) }
            beforeRename()
            require(partial.id.startsWith(prefix(scope))) { "outside the writer folder: ${partial.id}" }
            val renamed = DocumentsContract.renameDocument(resolver, uriOf(scope, partial.id), name)
            val final = displayName(renamed ?: uriOf(scope, partial.id))
            if (final != name) refuse(path, "stored as '$final', asked for '$name'")
            journal.remove(prefix(scope), path, version)
        }
    }

    override suspend fun discardPartial(
        path: String,
        version: Long,
    ) {
        SyncPaths.check(path)
        withContext(Dispatchers.IO) {
            val scope = scope()
            val dir = resolveDir(scope, path.split('/').dropLast(1), create = false)
            val name = SyncPaths.partialName(path.substringAfterLast('/'), version)
            dir?.let { find(scope, it, name) }?.let { remove(scope, it.id) }
            journal.remove(prefix(scope), path, version)
        }
    }

    override suspend fun delete(path: String) {
        SyncPaths.check(path)
        withContext(Dispatchers.IO) {
            val scope = scope()
            val dir = resolveDir(scope, path.split('/').dropLast(1), create = false)
            dir?.let { find(scope, it, path.substringAfterLast('/')) }?.let { remove(scope, it.id) }
        }
    }

    override suspend fun exists(path: String): Boolean {
        SyncPaths.check(path)
        return withContext(Dispatchers.IO) {
            val scope = scope()
            val dir = resolveDir(scope, path.split('/').dropLast(1), create = false)
            dir != null && find(scope, dir, path.substringAfterLast('/')) != null
        }
    }

    override suspend fun partials(): List<PartialFile> =
        withContext(Dispatchers.IO) {
            val scope = scope()
            val prefix = prefix(scope)
            journal.partials(prefix, rootReadable = { lookup(scope, scope.treeId) != null }) { partial ->
                lookup(scope, prefix + partial)?.takeUnless { it.isDir }?.size
            }
        }

    suspend fun listing(): List<StoredFile> =
        withContext(Dispatchers.IO) {
            val scope = scope()
            val root = resolveDir(scope, emptyList(), create = false) ?: return@withContext emptyList()
            val files = mutableListOf<StoredFile>()
            val folders = ArrayDeque(listOf(root))
            while (folders.isNotEmpty()) {
                for (node in children(scope, folders.removeFirst())) {
                    if (node.isDir) {
                        folders += node.id
                    } else {
                        files += StoredFile(node.id.removePrefix(prefix(scope)), uriOf(scope, node.id), node.size)
                    }
                }
            }
            files
        }

    suspend fun clear() {
        require(base.isNotEmpty()) { "clear needs a base folder" }
        withContext(Dispatchers.IO) {
            val scope = scope()
            resolveDir(scope, emptyList(), create = false)?.let { root ->
                children(scope, root).forEach { remove(scope, it.id) }
            }
            val prefix = prefix(scope)
            journal.all(prefix).forEach { journal.remove(prefix, it.path, it.version) }
        }
    }

    private suspend fun scope(): Scope {
        val root = checkNotNull(settings.musicRoot.first()) { "No music folder picked" }
        val tree = root.treeUri.toUri()
        return Scope(tree, DocumentsContract.getTreeDocumentId(tree))
    }

    private fun prefix(scope: Scope) = (if (base.isEmpty()) scope.treeId else "${scope.treeId}/$base") + "/"

    private fun uriOf(
        scope: Scope,
        id: String,
    ): Uri = DocumentsContract.buildDocumentUriUsingTree(scope.tree, id)

    private fun resolveDir(
        scope: Scope,
        dirs: List<String>,
        create: Boolean,
    ): String? {
        var current = scope.treeId
        for (segment in base.split('/').filter { it.isNotEmpty() } + dirs) {
            val existing = find(scope, current, segment, dir = true)
            current =
                when {
                    existing != null -> existing.id
                    create ->
                        DocumentsContract.getDocumentId(
                            create(scope, current, segment, Document.MIME_TYPE_DIR, segment),
                        )
                    else -> return null
                }
        }
        return current
    }

    private fun create(
        scope: Scope,
        parent: String,
        name: String,
        mime: String,
        path: String,
    ): Uri {
        val childId = "$parent/$name"
        require(childId.startsWith(prefix(scope)) || prefix(scope).startsWith("$childId/")) {
            "outside the writer folder: $childId"
        }
        val uri =
            checkNotNull(DocumentsContract.createDocument(resolver, uriOf(scope, parent), mime, name)) {
                "createDocument returned null for $name"
            }
        val final = displayName(uri)
        if (final != name) {
            DocumentsContract.deleteDocument(resolver, uri)
            refuse(path, "stored as '$final', asked for '$name'")
        }
        return uri
    }

    private fun remove(
        scope: Scope,
        id: String,
    ) {
        require(id.startsWith(prefix(scope))) { "outside the writer folder: $id" }
        check(DocumentsContract.deleteDocument(resolver, uriOf(scope, id))) { "deleteDocument returned false for $id" }
    }

    // Emulated storage is case-insensitive: a missing id means no such name in any case, so never list the folder.
    private fun find(
        scope: Scope,
        parent: String,
        name: String,
        dir: Boolean = false,
    ): Node? = lookup(scope, "$parent/$name")?.takeIf { it.isDir == dir }

    private fun lookup(
        scope: Scope,
        id: String,
    ): Node? =
        try {
            resolver.query(uriOf(scope, id), CHILD_COLUMNS, null, null, null)?.use {
                if (it.moveToFirst()) nodeOf(it) else null
            }
        } catch (ignored: FileNotFoundException) {
            null
        } catch (ignored: IllegalArgumentException) {
            // ExternalStorageProvider wraps FileNotFoundException like this for a missing document.
            null
        }

    private fun nodeOf(it: Cursor) =
        Node(
            id = it.getString(ID),
            name = it.getString(NAME),
            isDir = it.getString(MIME) == Document.MIME_TYPE_DIR,
            size = it.getLong(SIZE),
        )

    private fun children(
        scope: Scope,
        parent: String,
    ): List<Node> {
        onListing()
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(scope.tree, parent)
        val nodes = mutableListOf<Node>()
        resolver.query(uri, CHILD_COLUMNS, null, null, null)?.use {
            while (it.moveToNext()) nodes += nodeOf(it)
        }
        return nodes
    }

    private fun displayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun refuse(
        path: String,
        message: String,
    ): Nothing = throw WriteRefusedException(path, message)

    private companion object {
        const val MIME_PARTIAL = "application/octet-stream"
        const val ID = 0
        const val NAME = 1
        const val MIME = 2
        const val SIZE = 3
        val CHILD_COLUMNS =
            arrayOf(
                Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE,
                Document.COLUMN_SIZE,
            )
    }
}
