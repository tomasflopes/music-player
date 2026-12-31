package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.R
import dev.tomasflopes.musicplayer.core.sync.FakeLibraryServer
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.SongBody
import dev.tomasflopes.musicplayer.core.sync.SourceResult
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/** `files/sync-test/`: the report, the token the owner pushes, and what this screen downloaded. */
@Singleton
class SyncFiles
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val dir = File(context.filesDir, "sync-test").apply { mkdirs() }
        private val report = File(dir, "report.md")
        private val downloaded = File(dir, "downloaded.txt")
        private val held = File(dir, "held.txt")
        private val token = File(dir, "token")
        private val commit = context.getString(R.string.git_commit)

        /** Null when the owner has not pushed it. Never written to the report. */
        fun token(): String? =
            token
                .takeIf { it.exists() }
                ?.readText()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

        /** The pushed file is deleted once its token is in the encrypted store. */
        fun deleteToken() {
            token.delete()
        }

        fun tokenStatus(): String = token()?.let { "present, ${it.length} characters" } ?: "absent"

        /** One run: a header (time, model, API, fingerprint, commit) and [block]. */
        fun append(block: String) =
            synchronized(LOCK) {
                val date = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                val header =
                    "# $date, ${Build.MODEL}, API ${Build.VERSION.SDK_INT}, ${Build.FINGERPRINT}, commit $commit"
                report.appendText("$header\n${block.trimEnd()}\n\n")
            }

        /** The last run only. */
        fun lastRun(): String =
            if (report.exists()) {
                report.readText().split("\n# ").last().let {
                    "# ${it.removePrefix("# ")}"
                }
            } else {
                ""
            }

        fun downloaded(): List<String> =
            if (downloaded.exists()) {
                downloaded.readLines().filter {
                    it.isNotEmpty()
                }
            } else {
                emptyList()
            }

        fun addDownloaded(path: String) {
            if (path !in downloaded()) downloaded.appendText("$path\n")
        }

        fun clearDownloaded() = downloaded.delete()

        fun saveHeld(lines: List<String>) = held.writeText(lines.joinToString("\n"))

        fun clearHeld() = held.delete()

        fun held(): List<String>? = held.takeIf { it.exists() }?.readLines()

        private companion object {
            val LOCK = Any()
        }
    }

/** A generated library of about 12 songs (1 to 6 MB), the same bytes on every start, so a restarted app serves the same manifest. */
class FakeLibrary : AutoCloseable {
    class Song(
        val bytes: ByteArray,
        val modifiedMs: Long,
    ) {
        val sha256: String by lazy { sha256(bytes) }
    }

    val server = FakeLibraryServer("fake-server-token")
    val songs: Map<String, Song> =
        SPEC.entries
            .mapIndexed { i, (path, kb) ->
                path to Song(Random(i).nextBytes(kb * KB), T0 + i * MS)
            }.toMap()

    init {
        songs.forEach { (path, song) -> server.put(path, song.bytes, song.modifiedMs) }
        server.publish()
    }

    /** Same size, other bytes, a later time: the file on the server changed after the manifest was read. */
    fun change(path: String) {
        val old = songs.getValue(path)
        server.put(path, ByteArray(old.bytes.size) { (old.bytes[it] + 1).toByte() }, old.modifiedMs + CHANGE_MS)
    }

    fun restore(path: String) {
        val old = songs.getValue(path)
        server.put(path, old.bytes, old.modifiedMs)
    }

    override fun close() = server.close()

    companion object {
        const val KB = 1024
        const val MS = 1000L
        const val CHANGE_MS = 5_000L
        const val T0 = 1_700_000_000_000L
        const val BIG = "Big/Long One.mp3"
        const val BIG2 = "Big/Longer Two.mp3"
        const val SMALL = "Mid/Four.mp3"

        /** Names with spaces, accents, `#`, `%` and `+`, an empty file and a deep folder. Sizes in KB. */
        private val SPEC =
            linkedMapOf(
                "Alpha/Album One/01 First Song.mp3" to 1_024,
                "Alpha/Album One/02 Second  Song.mp3" to 2_048,
                "M\u00fasica/Jos\u00e9 Gon\u00e7alves - Can\u00e7\u00e3o.mp3" to 3_072,
                "Hash # Artist/track #1.mp3" to 1_536,
                "Percent 100% Band/50% off.mp3" to 2_560,
                "Plus+Artist/a+b=c.mp3" to 1_229,
                BIG to 6_144,
                BIG2 to 5_632,
                SMALL to 4_096,
                "Mid/Five.mp3" to 3_584,
                "Empty/zero.mp3" to 0,
                "Deep/er/and/deeper/song.mp3" to 1_024,
            )
    }
}

fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
        "%02x".format(it)
    }

/** What a song call asked and got, and a hook that sees how far the body has been read (it may cancel or block). */
class ProbeSource(
    private val inner: LibrarySource,
    private val onBytes: (served: Long, total: Long) -> Unit = { _, _ -> },
) : LibrarySource by inner {
    class Call(
        val path: String,
        val from: Long,
    ) {
        var startsAt: Long? = null
        var total: Long? = null

        fun describe() =
            when {
                startsAt == null -> "from $from: no body"
                from > 0 && startsAt == from -> "from $from: 206 starting at $startsAt of $total"
                else -> "from $from: 200 whole, $total bytes"
            }
    }

    val calls = CopyOnWriteArrayList<Call>()

    override suspend fun <T> song(
        path: String,
        from: Long,
        modifiedMs: Long,
        read: suspend (SongBody) -> T,
    ): SourceResult<T> {
        val call = Call(path, from).also(calls::add)
        return inner.song(path, from, modifiedMs) { body ->
            call.startsAt = body.startsAt
            call.total = body.totalSize
            val counted = Counting(body.stream, body.startsAt) { onBytes(it, body.totalSize) }
            read(SongBody(body.startsAt, body.totalSize, body.lastModifiedMs, counted))
        }
    }

    private class Counting(
        stream: InputStream,
        private var at: Long,
        private val seen: (Long) -> Unit,
    ) : FilterInputStream(stream) {
        override fun read(): Int = throw UnsupportedOperationException()

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int =
            super.read(b, off, len).also {
                if (it > 0) {
                    at += it
                    seen(at)
                }
            }
    }
}
