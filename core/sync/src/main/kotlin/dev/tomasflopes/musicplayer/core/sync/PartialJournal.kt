package dev.tomasflopes.musicplayer.core.sync

data class PartialEntry(
    val path: String,
    val version: Long,
)

interface PartialJournal {
    suspend fun all(root: String): List<PartialEntry>

    suspend fun add(
        root: String,
        path: String,
        version: Long,
    )

    suspend fun remove(
        root: String,
        path: String,
        version: Long,
    )
}

suspend fun PartialJournal.partials(
    root: String,
    rootReadable: () -> Boolean,
    sizeOf: (String) -> Long?,
): List<PartialFile> =
    all(root).mapNotNull { entry ->
        val size = sizeOf(SyncPaths.partialPath(entry.path, entry.version))
        if (size == null && rootReadable()) remove(root, entry.path, entry.version)
        size?.let { PartialFile(entry.path, entry.version, it) }
    }
