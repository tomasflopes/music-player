package dev.tomasflopes.musicplayer.data.sync

import dev.tomasflopes.musicplayer.core.sync.StyleStaging
import dev.tomasflopes.musicplayer.data.styles.StyleImporter
import java.io.File
import java.io.InputStream

class FileStyleStaging(
    filesDir: File,
    private val importer: StyleImporter,
    maxBytes: Long = MAX_BYTES,
) : StyleStaging {
    private val file = StagedFile(filesDir, "styles.json", maxBytes)

    override suspend fun save(stream: InputStream) = file.save(stream)

    override suspend fun importSaved(): Int =
        file.consume { saved -> saved.inputStream().use { importer.importFrom(it).matched } }

    private companion object {
        const val MAX_BYTES = 64L * 1024 * 1024
    }
}
