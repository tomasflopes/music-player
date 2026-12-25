package dev.tomasflopes.musicplayer.core.sync

import java.io.OutputStream
import java.text.Normalizer
import java.util.Locale

/** Where the app writes songs under the music root (ADR 0121). Paths are relative to it, with `/`. */
interface LibraryWriter {
    suspend fun access(): WriteAccess

    /**
     * Writes `<name>.<version>.partial` beside the target, creating folders.
     * With [resume] it appends to that partial. Syncs to disk before returning.
     */
    suspend fun writePartial(
        path: String,
        version: Long,
        resume: Boolean,
        body: suspend (OutputStream) -> Unit,
    )

    /** The partial becomes [path]: checks its size is [expectedSize], deletes the old file if any, renames. */
    suspend fun commit(
        path: String,
        version: Long,
        expectedSize: Long,
    )

    suspend fun discardPartial(
        path: String,
        version: Long,
    )

    /** Deletes a song. Used only by the review list (ADR 0120). Missing file: does nothing. */
    suspend fun delete(path: String)

    /** Whether a file is at [path], found without listing its folder. */
    suspend fun exists(path: String): Boolean

    suspend fun partials(): List<PartialFile>
}

sealed interface WriteAccess {
    data object Ready : WriteAccess

    data object NoMusicRoot : WriteAccess

    /** The folder grant is read only: the UI (slice 4) opens the picker at [treeUri]. */
    data class NeedsWriteGrant(
        val treeUri: String,
    ) : WriteAccess
}

data class PartialFile(
    val path: String,
    val version: Long,
    val size: Long,
)

/** The file could not be stored under this exact name (for example `?`), or its size was wrong. */
class WriteRefusedException(
    val path: String,
    message: String,
) : Exception(message)

interface PhoneInventory {
    suspend fun list(): List<LocalFile>
}

object SyncPaths {
    const val PARTIAL = ".partial"

    /** Two paths with the same key are the same file to phone storage: NFC, ignoring case. */
    fun key(path: String): String = Normalizer.normalize(path, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    /** Throws for a path no writer may touch. Every [LibraryWriter] calls this first. */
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

    /** `a/b.mp3` + 5 -> `a/b.mp3.5.partial`. */
    fun partialPath(
        path: String,
        version: Long,
    ): String =
        path.substringBeforeLast('/', "").let { dir ->
            val name = partialName(path.substringAfterLast('/'), version)
            if (dir.isEmpty()) name else "$dir/$name"
        }

    /** Inverse of [partialPath]; null when [partial] is not a partial name. */
    fun parsePartial(partial: String): Pair<String, Long>? {
        val stem = partial.takeIf { it.endsWith(PARTIAL) }?.removeSuffix(PARTIAL)
        val dot = stem?.lastIndexOf('.') ?: -1
        val version = if (stem == null || dot < 0) null else stem.substring(dot + 1).toLongOrNull()
        return version?.let { stem!!.substring(0, dot) to it }
    }
}
