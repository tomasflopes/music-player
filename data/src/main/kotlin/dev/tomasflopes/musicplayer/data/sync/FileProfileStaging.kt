package dev.tomasflopes.musicplayer.data.sync

import dev.tomasflopes.musicplayer.core.sync.ProfileStaging
import dev.tomasflopes.musicplayer.data.analysis.ProfileImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/** `profiles.jsonl` waits in `filesDir/sync` until the scan has put the songs in `song` (ADR 0128). */
class FileProfileStaging(
    filesDir: File,
    private val importer: ProfileImporter,
) : ProfileStaging {
    private val dir = File(filesDir, "sync")
    private val saved = File(dir, "profiles.jsonl")
    private val part = File(dir, "profiles.jsonl.part")

    override suspend fun save(stream: InputStream) {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            part.outputStream().use { out -> stream.copyTo(out) }
            check(part.renameTo(saved)) { "profiles.jsonl could not be saved" }
        }
    }

    override suspend fun importSaved(): Int {
        check(saved.exists()) { "no saved profiles.jsonl" }
        val matched = saved.inputStream().let { importer.importFrom(it, saved.length()).matched }
        saved.delete()
        return matched
    }
}
