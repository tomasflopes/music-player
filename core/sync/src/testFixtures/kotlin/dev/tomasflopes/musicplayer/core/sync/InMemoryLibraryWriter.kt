package dev.tomasflopes.musicplayer.core.sync

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/** A FAT-like folder: names ignore case, `?` becomes `_`, and a rename cannot overwrite. */
class InMemoryLibraryWriter(
    private val journal: PartialJournal = InMemoryPartialJournal(),
) : LibraryWriter {
    /** Test seams: inside [commit] between the delete and the rename, and an unreadable music root. */
    var beforeRename: () -> Unit = {}
    var rootReadable = true

    private val files = LinkedHashMap<String, ByteArray>()
    private val dirs = LinkedHashSet<String>()

    /** Every file by the path it is stored under, partials included. */
    fun snapshot(): Map<String, ByteArray> = files.mapValues { it.value.copyOf() }

    private fun stored(name: String) = name.replace('?', '_')

    private fun findFile(path: String): String? = files.keys.firstOrNull { it.equals(path, ignoreCase = true) }

    /** Resolves folders to their stored spelling, creating missing ones when [create]. */
    private fun place(
        path: String,
        create: Boolean,
    ): String? {
        val segs = path.split('/')
        var dir = ""
        for (seg in segs.dropLast(1)) {
            val want = if (dir.isEmpty()) stored(seg) else "$dir/${stored(seg)}"
            val existing = dirs.firstOrNull { it.equals(want, ignoreCase = true) }
            if (existing != null) {
                dir = existing
            } else if (create) {
                dirs += want
                dir = want
            } else {
                return null
            }
        }
        val name = stored(segs.last())
        return if (dir.isEmpty()) name else "$dir/$name"
    }

    override suspend fun access(): WriteAccess = WriteAccess.Ready

    override suspend fun writePartial(
        path: String,
        version: Long,
        resume: Boolean,
        body: suspend (OutputStream) -> Unit,
    ) {
        SyncPaths.check(path)
        val partial = SyncPaths.partialPath(path, version)
        if (stored(partial) != partial) throw WriteRefusedException(path, "name not stored as asked: $path")
        journal.add(ROOT, path, version)
        val at = place(partial, create = true)!!
        val key = findFile(at)
        val out = ByteArrayOutputStream()
        if (resume && key != null) out.write(files.getValue(key))
        try {
            body(out)
        } finally {
            // Like a file: what was written before a failure or a cancel stays.
            if (key != null) files.remove(key)
            files[at] = out.toByteArray()
        }
    }

    override suspend fun commit(
        path: String,
        version: Long,
        expectedSize: Long,
    ) {
        SyncPaths.check(path)
        val partialKey =
            place(SyncPaths.partialPath(path, version), create = false)?.let(::findFile)
                ?: throw WriteRefusedException(path, "no partial")
        val bytes = files.getValue(partialKey)
        if (bytes.size.toLong() !=
            expectedSize
        ) {
            throw WriteRefusedException(path, "size ${bytes.size}, expected $expectedSize")
        }
        val target = place(path, create = false)!!
        findFile(target)?.let { files.remove(it) }
        check(findFile(target) == null) { "rename cannot overwrite" }
        beforeRename()
        files.remove(partialKey)
        files[target] = bytes
        journal.remove(ROOT, path, version)
    }

    override suspend fun discardPartial(
        path: String,
        version: Long,
    ) {
        SyncPaths.check(path)
        place(SyncPaths.partialPath(path, version), create = false)?.let(::findFile)?.let { files.remove(it) }
        journal.remove(ROOT, path, version)
    }

    override suspend fun delete(path: String) {
        SyncPaths.check(path)
        place(path, create = false)?.let(::findFile)?.let { files.remove(it) }
    }

    override suspend fun exists(path: String): Boolean {
        SyncPaths.check(path)
        return place(path, create = false)?.let(::findFile) != null
    }

    override suspend fun partials(): List<PartialFile> =
        journal.partials(ROOT, { rootReadable }) { p -> findFile(p)?.let { files.getValue(it).size.toLong() } }

    companion object {
        const val ROOT = "memory/"
    }
}
