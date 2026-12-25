package dev.tomasflopes.musicplayer.core.sync

class InMemoryPartialJournal : PartialJournal {
    private val entries = LinkedHashSet<Pair<String, PartialEntry>>()

    override suspend fun all(root: String) = entries.filter { it.first == root }.map { it.second }

    override suspend fun add(
        root: String,
        path: String,
        version: Long,
    ) {
        entries += root to PartialEntry(path, version)
    }

    override suspend fun remove(
        root: String,
        path: String,
        version: Long,
    ) {
        entries -= root to PartialEntry(path, version)
    }
}
