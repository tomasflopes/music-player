package dev.tomasflopes.musicplayer.core.sync

import java.io.OutputStream
import java.text.Normalizer
import java.util.Locale

interface LibraryWriter {
    suspend fun access(): WriteAccess

    suspend fun writePartial(
        path: String,
        version: Long,
        resume: Boolean,
        body: suspend (OutputStream) -> Unit,
    )

    suspend fun commit(
        path: String,
        version: Long,
        expectedSize: Long,
    )

    suspend fun discardPartial(
        path: String,
        version: Long,
    )

    suspend fun delete(path: String)

    suspend fun exists(path: String): Boolean

    suspend fun partials(): List<PartialFile>
}

sealed interface WriteAccess {
    data object Ready : WriteAccess

    data object NoMusicRoot : WriteAccess

    data class NeedsWriteGrant(
        val treeUri: String,
    ) : WriteAccess
}

data class PartialFile(
    val path: String,
    val version: Long,
    val size: Long,
)

class WriteRefusedException(
    val path: String,
    message: String,
) : Exception(message)

interface PhoneInventory {
    suspend fun list(): List<LocalFile>
}

object SyncPaths {
    const val PARTIAL = ".partial"

    fun key(path: String): String = Normalizer.normalize(path, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    fun check(path: String) {
        require(path.isNotEmpty()) { "empty path" }
        require(!path.startsWith("/")) { "absolute path: $path" }
        val segments = path.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) { "bad segment in path: $path" }
        require(!segments.last().endsWith(PARTIAL)) { "path ends in $PARTIAL: $path" }
    }

    fun partialName(
        name: String,
        version: Long,
    ): String = "$name.$version$PARTIAL"

    fun partialPath(
        path: String,
        version: Long,
    ): String =
        path.substringBeforeLast('/', "").let { dir ->
            val name = partialName(path.substringAfterLast('/'), version)
            if (dir.isEmpty()) name else "$dir/$name"
        }

    fun parsePartial(partial: String): Pair<String, Long>? {
        val stem = partial.takeIf { it.endsWith(PARTIAL) }?.removeSuffix(PARTIAL)
        val dot = stem?.lastIndexOf('.') ?: -1
        val version = if (stem == null || dot < 0) null else stem.substring(dot + 1).toLongOrNull()
        return version?.let { stem!!.substring(0, dot) to it }
    }
}
