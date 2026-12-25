package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.runBlocking
import java.text.Normalizer

/** A writer on a fresh, empty folder plus a way to see what is really stored there. */
interface WriterHarness {
    val writer: LibraryWriter

    /** Every file by the path it is stored under, partials included. */
    fun files(): Map<String, ByteArray>

    /** How many times the writer has asked for the children of a folder since it was made. */
    fun childrenQueries(): Int

    /** Puts [count] other files in the existing folder [dir], without the writer. */
    fun fill(
        dir: String,
        count: Int,
    )
}

fun interface WriterHarnessFactory {
    fun create(): WriterHarness
}

/** One named check; plain code, so JUnit 5 and the debug screen both run it. */
class WriterCheck(
    val name: String,
    val run: () -> Unit,
)

/** What every [LibraryWriter] must do (ADRs 0121, 0122). */
object LibraryWriterContract {
    private const val LARGE_FOLDER = 1200

    private fun b(s: String) = s.toByteArray()

    private fun WriterHarness.put(
        path: String,
        text: String,
        version: Long = 1,
    ) = runBlocking {
        writer.writePartial(path, version, false) { it.write(b(text)) }
        writer.commit(path, version, b(text).size.toLong())
    }

    private fun Map<String, ByteArray>.text() = mapValues { String(it.value) }

    private inline fun <reified T : Throwable> raises(block: () -> Unit) {
        val thrown = runCatching(block).exceptionOrNull()
        check(thrown is T) { "expected ${T::class.simpleName}, got $thrown" }
    }

    fun checks(factory: WriterHarnessFactory): List<WriterCheck> =
        listOf(
            WriterCheck("a new path gets its exact bytes") {
                val h = factory.create()
                h.put("A/B/x.mp3", "hello")
                check(h.files().text() == mapOf("A/B/x.mp3" to "hello")) { "got ${h.files().text()}" }
            },
            WriterCheck("commit replaces an existing song, and only that song") {
                val h = factory.create()
                h.put("a.mp3", "old")
                h.put("b.mp3", "other")
                h.put("a.mp3", "newer!", version = 2)
                check(h.files().text() == mapOf("a.mp3" to "newer!", "b.mp3" to "other")) { "got ${h.files().text()}" }
            },
            WriterCheck("resume appends") {
                val h = factory.create()
                runBlocking {
                    h.writer.writePartial("a.mp3", 3, false) { it.write(b("abc")) }
                    h.writer.writePartial("a.mp3", 3, true) { it.write(b("def")) }
                    h.writer.commit("a.mp3", 3, 6)
                }
                check(h.files().text() == mapOf("a.mp3" to "abcdef")) { "got ${h.files().text()}" }
            },
            WriterCheck("a body that fails keeps what it wrote as the partial, and a resume appends") {
                val h = factory.create()
                raises<IllegalStateException> {
                    runBlocking {
                        h.writer.writePartial("a.mp3", 3, false) {
                            it.write(b("abc"))
                            error("broke")
                        }
                    }
                }
                check(runBlocking { h.writer.partials() } == listOf(PartialFile("a.mp3", 3, 3))) { "no partial" }
                runBlocking { h.writer.writePartial("a.mp3", 3, true) { it.write(b("def")) } }
                runBlocking { h.writer.commit("a.mp3", 3, 6) }
                check(h.files().text() == mapOf("a.mp3" to "abcdef")) { "got ${h.files().text()}" }
            },
            WriterCheck("commit with a wrong size throws and leaves the partial and the old song") {
                val h = factory.create()
                h.put("a.mp3", "old")
                runBlocking { h.writer.writePartial("a.mp3", 2, false) { it.write(b("xyz")) } }
                raises<WriteRefusedException> { runBlocking { h.writer.commit("a.mp3", 2, 10) } }
                check(runBlocking { h.writer.partials() } == listOf(PartialFile("a.mp3", 2, 3))) { "partial changed" }
                check(h.files().text()["a.mp3"] == "old") { "old song changed" }
            },
            WriterCheck("a name with ? throws and leaves nothing behind") {
                val h = factory.create()
                raises<WriteRefusedException> {
                    runBlocking {
                        h.writer.writePartial(
                            "d/what?.mp3",
                            1,
                            false,
                        ) { it.write(b("x")) }
                    }
                }
                check(h.files().isEmpty()) { "left ${h.files().keys}" }
            },
            WriterCheck("a folder that exists in another case is reused") {
                val h = factory.create()
                h.put("HH/a.mp3", "1")
                h.put("hh/b.mp3", "2")
                check(h.files().keys == setOf("HH/a.mp3", "HH/b.mp3")) { "got ${h.files().keys}" }
            },
            WriterCheck("delete of a missing file does nothing, delete removes only that file") {
                val h = factory.create()
                h.put("a.mp3", "1")
                h.put("b.mp3", "2")
                runBlocking { h.writer.delete("zz/none.mp3") }
                check(h.files().size == 2) { "missing delete changed files" }
                runBlocking { h.writer.delete("a.mp3") }
                check(h.files().text() == mapOf("b.mp3" to "2")) { "got ${h.files().text()}" }
            },
            WriterCheck("exists says whether the file is there") {
                val h = factory.create()
                h.put("d/a.mp3", "1")

                fun exists(p: String) = runBlocking { h.writer.exists(p) }
                check(exists("d/a.mp3")) { "not found" }
                check(!exists("d/b.mp3") && !exists("zz/a.mp3") && !exists("d")) { "found what is not a file there" }
                val before = h.childrenQueries()
                runBlocking { h.writer.delete("d/a.mp3") }
                check(!exists("d/a.mp3") && h.childrenQueries() == before) { "still there, or listed" }
            },
            WriterCheck("partials reports path, version and size, and discard removes only that partial") {
                val h = factory.create()
                h.put("keep.mp3", "k")
                runBlocking {
                    h.writer.writePartial("d/p.mp3", 5, false) { it.write(b("12345")) }
                    h.writer.writePartial("d/q.mp3", 6, false) { it.write(b("12")) }
                }
                val found = runBlocking { h.writer.partials() }.toSet()
                check(found == setOf(PartialFile("d/p.mp3", 5, 5), PartialFile("d/q.mp3", 6, 2))) { "got $found" }
                runBlocking { h.writer.discardPartial("d/p.mp3", 5) }
                check(
                    runBlocking { h.writer.partials() } == listOf(PartialFile("d/q.mp3", 6, 2)),
                ) { "discard removed too much" }
                check(h.files().text()["keep.mp3"] == "k") { "song touched" }
            },
            WriterCheck("bad paths are refused before anything changes") {
                val h = factory.create()
                h.put("keep.mp3", "k")
                for (bad in listOf("../x.mp3", "/x.mp3", "a//b.mp3", "x.mp3.partial")) {
                    raises<IllegalArgumentException> {
                        runBlocking {
                            h.writer.writePartial(
                                bad,
                                1,
                                false,
                            ) { it.write(1) }
                        }
                    }
                    raises<IllegalArgumentException> { runBlocking { h.writer.commit(bad, 1, 1) } }
                    raises<IllegalArgumentException> { runBlocking { h.writer.discardPartial(bad, 1) } }
                    raises<IllegalArgumentException> { runBlocking { h.writer.delete(bad) } }
                    raises<IllegalArgumentException> { runBlocking { h.writer.exists(bad) } }
                }
                check(h.files().text() == mapOf("keep.mp3" to "k")) { "got ${h.files().text()}" }
            },
            WriterCheck("a commit replaces a song stored in another case") {
                val h = factory.create()
                h.put("d/Song.mp3", "old")
                h.put("d/song.mp3", "newer!", version = 2)
                check(h.files().text() == mapOf("d/song.mp3" to "newer!")) { "got ${h.files().text()}" }
            },
            WriterCheck("a large folder costs an add or a replace no children queries") {
                fun queries(others: Int): Pair<Int, Int> {
                    val h = factory.create()
                    h.put("d/a.mp3", "old")
                    h.fill("d", others)
                    val before = h.childrenQueries()
                    h.put("d/new.mp3", "added")
                    val added = h.childrenQueries() - before
                    h.put("d/a.mp3", "newer!", version = 2)
                    return added to h.childrenQueries() - before - added
                }
                val (added, replaced) = queries(LARGE_FOLDER)
                check(
                    added == 0 && replaced == 0,
                ) { "with $LARGE_FOLDER other files: $added queries to add, $replaced to replace" }
            },
            WriterCheck("partials asks for no folder's children") {
                val h = factory.create()
                h.put("d/a.mp3", "old")
                h.fill("d", LARGE_FOLDER)
                runBlocking { h.writer.writePartial("d/new.mp3", 1, false) { it.write(b("ab")) } }
                val before = h.childrenQueries()
                val found = runBlocking { h.writer.partials() }
                val queries = h.childrenQueries() - before
                check(found == listOf(PartialFile("d/new.mp3", 1, 2))) { "got $found" }
                check(queries == 0) { "$queries children queries" }
            },
            WriterCheck("odd names round trip exactly") {
                val h = factory.create()
                val names =
                    listOf(
                        "a#b.mp3",
                        "a%b.mp3",
                        "a+b.mp3",
                        "a[b].mp3",
                        "a'b.mp3",
                        Normalizer.normalize("caf\u00e9 nfc.mp3", Normalizer.Form.NFC),
                        Normalizer.normalize("caf\u00e9 nfd.mp3", Normalizer.Form.NFD),
                        "x.mP3",
                        "n".repeat(142) + ".mp3",
                    )
                check(names.last().toByteArray().size == 146)
                names.forEach { h.put("odd/$it", it) }
                val stored = h.files().keys
                val missing = names.filter { "odd/$it" !in stored }
                check(
                    missing.isEmpty(),
                ) { "not stored as asked: ${missing.map { it.take(20) }}; stored ${stored.map { it.take(30) }}" }
            },
        )
}
