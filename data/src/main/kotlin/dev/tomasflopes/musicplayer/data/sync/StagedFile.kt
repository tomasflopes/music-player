package dev.tomasflopes.musicplayer.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

internal class StagedFile(
    filesDir: File,
    private val name: String,
    private val maxBytes: Long = Long.MAX_VALUE,
) {
    private val dir = File(filesDir, "sync")
    private val saved = File(dir, name)
    private val part = File(dir, "$name.part")

    suspend fun save(stream: InputStream) {
        withContext(Dispatchers.IO) {
            dir.mkdirs()
            part.outputStream().use { out ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                var read = stream.read(buffer)
                while (read >= 0) {
                    total += read
                    check(total <= maxBytes) { "$name is larger than $maxBytes bytes" }
                    out.write(buffer, 0, read)
                    read = stream.read(buffer)
                }
            }
            check(part.renameTo(saved)) { "$name could not be saved" }
        }
    }

    suspend fun <T> consume(block: suspend (File) -> T): T {
        check(saved.exists()) { "no saved $name" }
        val result = block(saved)
        saved.delete()
        return result
    }
}
