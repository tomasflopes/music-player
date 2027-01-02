package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.Normalizer

interface SourceHarness : AutoCloseable {
    val source: LibrarySource

    val wrongTokenSource: LibrarySource

    fun put(
        path: String,
        bytes: ByteArray,
        modifiedMs: Long,
    )

    fun publish()

    fun publishRaw(text: String)

    fun setProfiles(text: String)

    fun setStyles(text: String)

    fun dropNextSongAfter(
        path: String,
        bytes: Int,
    )
}

fun interface SourceHarnessFactory {
    fun create(): SourceHarness
}

object LibrarySourceContract {
    private const val T0 = 1_700_000_000_000L
    private val big = ByteArray(300_000) { (it * 31 + it / 7).toByte() }

    private class Got(
        val startsAt: Long,
        val total: Long,
        val lastModifiedMs: Long?,
        val bytes: ByteArray,
    )

    private fun LibrarySource.get(
        path: String,
        from: Long,
        modifiedMs: Long,
    ): SourceResult<Got> =
        runBlocking {
            song(path, from, modifiedMs) { body ->
                val out = ByteArrayOutputStream()
                body.stream.copyTo(out)
                Got(body.startsAt, body.totalSize, body.lastModifiedMs, out.toByteArray())
            }
        }

    private fun <T> SourceResult<T>.ok(): T = (this as? SourceResult.Ok)?.value ?: error("expected Ok, got $this")

    private fun SourceResult<*>.failure(): SourceFailure =
        (this as? SourceResult.Failed)?.failure ?: error("expected a failure, got $this")

    private fun SourceHarness.library() {
        put("A/one.mp3", big, T0)
        put("A/empty.mp3", ByteArray(0), T0)
        publish()
    }

    private fun manifestOf(source: LibrarySource) =
        (runBlocking { source.manifest(null) }.ok() as Fetched.Changed).also { check(it.etag != null) { "no ETag" } }

    fun checks(factory: SourceHarnessFactory): List<WriterCheck> =
        listOf(
            case("the manifest comes back parsed with an ETag") {
                library()
                val m = manifestOf(source)
                check(m.value.files.map { it.path } == listOf("A/empty.mp3", "A/one.mp3")) { "got ${m.value.files}" }
                check(
                    m.value.files
                        .last()
                        .size == big.size.toLong(),
                ) { "size" }
            },
            case("the same ETag is not modified, a new publish is not") {
                library()
                val etag = manifestOf(source).etag
                check(runBlocking { source.manifest(etag) }.ok() == Fetched.NotModified) { "not 304" }
                put("A/two.mp3", big, T0)
                publish()
                val again = runBlocking { source.manifest(etag) }.ok()
                check(again is Fetched.Changed && again.etag != etag && again.value.files.size == 3) { "got $again" }
            },
            case("a manifest the codec rejects is a format error") {
                publishRaw("{ not a manifest")
                check(
                    runBlocking { source.manifest(null) }.failure() is SourceFailure.BadManifest,
                ) { "not BadManifest" }
            },
            case("a wrong token is unauthorized, for the manifest and for a song") {
                library()
                check(
                    runBlocking { wrongTokenSource.manifest(null) }.failure() == SourceFailure.Unauthorized,
                ) { "manifest" }
                check(wrongTokenSource.get("A/one.mp3", 0, T0).failure() == SourceFailure.Unauthorized) { "song" }
            },
            case("a whole song: start 0, size, last modified, bytes") {
                library()
                val got = source.get("A/one.mp3", 0, T0).ok()
                check(got.startsAt == 0L && got.total == big.size.toLong()) { "start/total" }
                check(got.lastModifiedMs == T0) { "last modified ${got.lastModifiedMs}" }
                check(got.bytes.contentEquals(big)) { "bytes differ" }
            },
            case("a range with a matching If-Range is the tail only") {
                library()
                val got = source.get("A/one.mp3", 100_000, T0).ok()
                check(got.startsAt == 100_000L && got.total == big.size.toLong()) { "start ${got.startsAt}" }
                check(got.bytes.contentEquals(big.copyOfRange(100_000, big.size))) { "tail differs" }
            },
            case("a range after the file changed comes back whole") {
                library()
                val changed = big.reversedArray()
                put("A/one.mp3", changed, T0 + 5_000)
                val got = source.get("A/one.mp3", 100_000, T0).ok()
                check(got.startsAt == 0L && got.bytes.contentEquals(changed)) { "start ${got.startsAt}" }
                check(got.lastModifiedMs == T0 + 5_000) { "last modified ${got.lastModifiedMs}" }
            },
            case("a range at the size is not satisfiable, with the size") {
                library()
                val f = source.get("A/one.mp3", big.size.toLong(), T0).failure()
                check(f == SourceFailure.RangeNotSatisfiable(big.size.toLong())) { "got $f" }
            },
            case("a 0-byte song is empty and whole") {
                library()
                val got = source.get("A/empty.mp3", 0, T0).ok()
                check(got.total == 0L && got.bytes.isEmpty()) { "got ${got.total}" }
            },
            case("a missing song is not found") {
                library()
                check(source.get("A/none.mp3", 0, T0).failure() == SourceFailure.NotFound) { "not 404" }
            },
            case("odd names round-trip, and NFD input finds the NFC file") {
                val names =
                    listOf(
                        "M\u00fasica  Americana/Jos\u00e9 #1 100% a+b [x].mp3",
                        "a b/c_d.mp3",
                        "x/\u00e7\u00e3o ~ 'q' & (z).mp3",
                    )
                names.forEachIndexed { i, n -> put(n, byteArrayOf(i.toByte(), 9, 9), T0) }
                publish()
                for ((i, n) in names.withIndex()) {
                    for (form in listOf(Normalizer.Form.NFC, Normalizer.Form.NFD)) {
                        val got = source.get(Normalizer.normalize(n, form), 0, T0).ok()
                        check(got.bytes.contentEquals(byteArrayOf(i.toByte(), 9, 9))) { "$n as $form" }
                    }
                }
            },
            case("a stream cut after the response started is interrupted") {
                library()
                dropNextSongAfter("A/one.mp3", 50_000)
                val f = source.get("A/one.mp3", 0, T0).failure()
                check(f is SourceFailure.Interrupted) { "got $f" }
            },
            case("an exception from the reader is not a source failure") {
                library()
                val e =
                    runCatching { runBlocking { source.song("A/one.mp3", 0, T0) { throw IOException("no space") } } }
                        .exceptionOrNull()
                check(e is IOException && e !is StreamInterruptedException && e.message == "no space") { "got $e" }
            },
            case("profiles stream to the sink and a repeat ETag is not modified") {
                setProfiles("line one\nline two\n")
                val out = ByteArrayOutputStream()
                val r = runBlocking { source.profiles(null) { it.copyTo(out) } }.ok()
                check(r is Fetched.Changed && out.toString() == "line one\nline two\n") { "got $r" }
                val again = runBlocking { source.profiles(r.etag) { error("no body") } }.ok()
                check(again == Fetched.NotModified) { "got $again" }
            },
            case("styles are not found until served, then stream once per ETag") {
                library()
                val missing = runBlocking { source.styles(null) { error("no body") } }.failure()
                check(missing == SourceFailure.NotFound) { "got $missing" }
                setStyles("{}")
                val out = ByteArrayOutputStream()
                val r = runBlocking { source.styles(null) { it.copyTo(out) } }.ok()
                check(r is Fetched.Changed && out.toString() == "{}") { "got $r" }
                val again = runBlocking { source.styles(r.etag) { error("no body") } }.ok()
                check(again == Fetched.NotModified) { "got $again" }
            },
        ).map { c -> WriterCheck(c.name) { factory.create().use { c.run(it) } } }

    private class Case(
        val name: String,
        val run: (SourceHarness) -> Unit,
    )

    private fun case(
        name: String,
        body: SourceHarness.() -> Unit,
    ) = Case(name) { it.body() }

    private fun <T> T.use(block: (T) -> Unit) where T : AutoCloseable {
        try {
            block(this)
        } finally {
            close()
        }
    }
}
