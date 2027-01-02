package dev.tomasflopes.musicplayer.data.sync

import dev.tomasflopes.musicplayer.core.sync.ProfileStaging
import dev.tomasflopes.musicplayer.data.analysis.ProfileImporter
import java.io.File
import java.io.InputStream

class FileProfileStaging(
    filesDir: File,
    private val importer: ProfileImporter,
) : ProfileStaging {
    private val file = StagedFile(filesDir, "profiles.jsonl")

    override suspend fun save(stream: InputStream) = file.save(stream)

    override suspend fun importSaved(): Int =
        file.consume { saved -> saved.inputStream().let { importer.importFrom(it, saved.length()).matched } }
}
