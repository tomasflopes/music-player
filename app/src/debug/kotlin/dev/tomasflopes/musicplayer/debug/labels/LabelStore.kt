package dev.tomasflopes.musicplayer.debug.labels

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

sealed interface Stored {
    data object Missing : Stored

    data object Broken : Stored

    data class Session(
        val session: LabelSession,
    ) : Stored
}

class LabelStore(
    private val folder: File,
) {
    private val file = File(folder, FILE)

    fun load(): Stored =
        when {
            !file.exists() -> Stored.Missing
            else ->
                try {
                    Stored.Session(LabelJson.decode(file.readText()))
                } catch (e: IllegalArgumentException) {
                    Stored.Broken.also { e.message }
                } catch (e: NoSuchElementException) {
                    Stored.Broken.also { e.message }
                } catch (e: IOException) {
                    Stored.Broken.also { e.message }
                }
        }

    @Throws(IOException::class)
    fun save(session: LabelSession) {
        folder.mkdirs()
        val temp = File(folder, "$FILE.tmp")
        FileOutputStream(temp).use {
            it.write(LabelJson.encode(session).toByteArray())
            it.fd.sync()
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    @Throws(IOException::class)
    fun archive(now: Long) {
        if (!file.exists()) return
        var target = File(folder, "session-$now.json")
        var copy = 1
        while (target.exists()) target = File(folder, "session-$now-${copy++}.json")
        Files.move(file.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    private companion object {
        const val FILE = "session.json"
    }
}
