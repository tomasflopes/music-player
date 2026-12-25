package dev.tomasflopes.musicplayer.core.sync

data class PartialEntry(
    val path: String,
    val version: Long,
)

/**
 * The partials a writer has started (ADR 0136), so none has to be searched for. [root] is the writer's own folder:
 * writers on other folders never see each other's entries.
 */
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

/**
 * The journalled partials that are on disk, with the size [sizeOf] the partial path reports. An entry with no file is
 * dropped, but only while [rootReadable]: an unreadable folder looks empty.
 */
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
