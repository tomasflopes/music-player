@file:Suppress("TooGenericExceptionCaught")

package dev.tomasflopes.musicplayer.debug.writespike

import android.os.Process
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val BULK = "bulk/"
private const val NEW_FILES = 100
private const val NAMES = "names/"
private const val QUESTION_NAME = "names/04 Que é isto?.mp3"
private const val HISTORY_PATH = "names/01 Plain.mp3"
private const val BACKGROUND_FILES = 10
private const val SAME_SIZE_ROUNDS = 3
private const val DURATION_SLACK_MS = 100

/** Content no player can read, so MediaStore has no duration for it. */
private val NO_DURATION = listOf("13 ", "14 ")
private val POLL = 100.milliseconds
private val DELETE_POLL = 20.milliseconds
private val RESCAN_LIMIT = 60.seconds

private class Step(
    val path: String,
    val time: Duration,
    val error: String?,
)

/** What the screen of a timed batch did: whether it [deleted] the files itself, and how long that took. */
private class Request(
    val deleted: Boolean,
    val time: Duration?,
)

private fun describe(e: Throwable) = "${e.javaClass.name}: ${e.message}"

/**
 * Runs each test against one [WriteCandidate] and returns the text for the report. It checks the result on [disk]
 * itself and never swallows a failure.
 */
class SpikeRunner(
    private val disk: SpikeDisk,
    private val consent: ConsentHost,
    private val index: MediaIndex,
    private val work: BackgroundWork,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val stamp: () -> Long = System::currentTimeMillis,
    private val pid: () -> Int = Process::myPid,
    private val progress: (String) -> Unit = {},
) {
    suspend fun names(candidate: WriteCandidate): String =
        test(candidate, "names") {
            val originals = disk.files().filter { it.startsWith(NAMES) }.sorted()
            check(originals.isNotEmpty()) { "No files in $NAMES: push them first" }
            val old = originals.associateWith { disk.read(it) }
            val replaced = old.mapValues { (path, bytes) -> rewritten(bytes, path, stamp()) }
            line("Replace")
            phase(WriteBatch.Kind.REPLACE, candidate, replaced) { candidate.replace(it, replaced.getValue(it)) }

            val sources = originals + listOfNotNull(QUESTION_NAME.takeUnless { it in originals })
            val added =
                sources.associate { source ->
                    val path = "${source.substringBeforeLast('/')}/N${source.substringAfterLast('/')}"
                    path to rewritten(old[source] ?: old.values.first(), path, stamp())
                }
            line("Add")
            phase(null, candidate, added) { candidate.add(it, added.getValue(it)) }

            line("Delete")
            val present = disk.files().toSet()
            val all = (originals + added.keys).filter { it in present }
            phase(WriteBatch.Kind.DELETE, candidate, all.associateWith { null }) { candidate.delete(it) }
        }

    suspend fun replaceBulk(candidate: WriteCandidate): String =
        test(candidate, "replace bulk") {
            val contents = sharedBody(bulk())
            timed(candidate, WriteBatch.Kind.REPLACE, contents) { candidate.replace(it, contents.getValue(it)) }
        }

    /** 100 adds of new names in bulk/, removed again so the next round starts from the same files. */
    suspend fun addBulk(candidate: WriteCandidate): String =
        test(candidate, "add bulk") {
            val body = audioOf(disk.read(bulk().first()))
            val added =
                (1..NEW_FILES).associate {
                    "${BULK}new-$it.mp3" to
                        content(
                            "${BULK}new-$it.mp3",
                            stamp(),
                            body,
                        )
                }
            try {
                timed(candidate, WriteBatch.Kind.REPLACE, added) { candidate.add(it, added.getValue(it)) }
            } finally {
                added.keys.forEach { path -> runCatching { candidate.delete(path) } }
            }
        }

    suspend fun deleteBulk(candidate: WriteCandidate): String =
        test(candidate, "delete bulk") {
            timed(candidate, WriteBatch.Kind.DELETE, bulk().associateWith { null }) { candidate.delete(it) }
        }

    suspend fun broken(candidate: WriteCandidate): String =
        test(candidate, "broken replace") {
            val path = bulk().first()
            val old = disk.read(path)
            val content = BrokenContent(rewritten(old, path, stamp()))
            val before = disk.files().toSet()
            screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, listOf(path))) ?: return@test
            val step = step(path) { candidate.replace(path, content) }
            line("replace threw: ${step.error ?: "nothing (unexpected)"}")
            val after = disk.files().toSet()
            val left = if (path in after) disk.read(path) else null
            line(
                when {
                    left == null -> "left: nothing"
                    left.contentEquals(old) -> "left: old file intact"
                    else -> "left: half file, ${left.size} of ${content.size} bytes (old ${old.size})"
                },
            )
            line("new files that stay: ${(after - before).ifEmpty { setOf("none") }.joinToString()}")
        }

    suspend fun history(
        candidate: WriteCandidate,
        probe: LibraryProbe,
    ): String =
        test(candidate, "history") {
            val before = checkNotNull(probe.song(HISTORY_PATH)) { "Not in the library: pick Music, scan, play it" }
            line("before: $before")
            if (before.plays == 0) line("WARNING: no play event to keep, play it in the app first")
            val run = stamp()
            val content = rewritten(disk.read(HISTORY_PATH), HISTORY_PATH, run)
            screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, listOf(HISTORY_PATH))) ?: return@test
            failIfAny(step(HISTORY_PATH) { candidate.replace(HISTORY_PATH, content) })
            val title = titleOf(HISTORY_PATH, run)
            val after = await(probe, "the new title after replace") { it?.title == title } ?: return@test
            line("after replace: ${after.song}")
            val song = checkNotNull(after.song)
            val pass =
                song.id == before.id &&
                    song.plays == before.plays &&
                    song.dateAdded == before.dateAdded &&
                    song.inLibrary
            line("replace keeps history: ${if (pass) "PASS" else "FAIL"}")
            line("MediaStore id changed: ${song.mediaStoreId != before.mediaStoreId}")

            screen(candidate, WriteBatch(WriteBatch.Kind.DELETE, listOf(HISTORY_PATH))) ?: return@test
            failIfAny(step(HISTORY_PATH) { candidate.delete(HISTORY_PATH) })
            val gone =
                await(probe, "the song to leave the library after delete") { it?.inLibrary != true } ?: return@test
            line("after delete: ${gone.song}")
            failIfAny(step(HISTORY_PATH) { candidate.add(HISTORY_PATH, content) })
            val again =
                await(probe, "the song to come back after add") { it?.inLibrary == true } ?: return@test
            line("after add again: ${again.song}")
            line("same song.id after delete and add: ${if (again.song?.id == before.id) "PASS" else "FAIL"}")
        }

    /** Replaces one file with content of one size: only the modified time can tell the app's scan. */
    suspend fun sameSize(
        candidate: WriteCandidate,
        probe: LibraryProbe,
    ): String =
        test(candidate, "same-size replace") {
            val before = checkNotNull(probe.song(HISTORY_PATH)) { "Not in the library: pick Music and scan" }
            line("before: $before")
            val body = audioOf(disk.read(HISTORY_PATH))
            screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, listOf(HISTORY_PATH))) ?: return@test
            // Round 0 only reaches the new size.
            for (round in 0..SAME_SIZE_ROUNDS) {
                val name = if (round == 0) "the replace before round 1" else "round $round"
                val run = stamp()
                val content = content(HISTORY_PATH, run, body)
                failIfAny(step(HISTORY_PATH) { candidate.replace(HISTORY_PATH, content) })
                val title = titleOf(HISTORY_PATH, run)
                val seen = await(probe, "the title of $name") { it?.title == title } ?: return@test
                if (round == 0) continue
                val song = checkNotNull(seen.song)
                val file = disk.stat(HISTORY_PATH)
                val wrong =
                    listOfNotNull(
                        "file_size ${song.fileSize}, file ${file.size}".takeIf { song.fileSize != file.size },
                        "file_modified ${song.fileModified}, file ${file.modifiedSec}"
                            .takeIf { song.fileModified != file.modifiedSec },
                        // The audio never changes, so neither may the duration.
                        "duration_ms ${song.durationMs}, before ${before.durationMs}".takeIf {
                            song.durationMs <= 0 || abs(song.durationMs - before.durationMs) > DURATION_SLACK_MS
                        },
                    )
                line("$name: ${if (wrong.isEmpty()) "PASS" else "FAIL: ${wrong.joinToString()}"}")
            }
        }

    /** Stops inside a replace and never returns: the process has to be killed. */
    suspend fun holdInside(
        candidate: WriteCandidate,
        probe: LibraryProbe,
        held: (Held) -> Unit,
    ): String =
        test(candidate, "killed inside a replace") {
            val stoppable = candidate as? StoppableCandidate ?: return@test line("not for this candidate")
            val song = checkNotNull(probe.song(HISTORY_PATH)) { "Not in the library: pick Music and scan" }
            val bytes = disk.read(HISTORY_PATH)
            val content = rewritten(bytes, HISTORY_PATH, stamp())
            val old = bytes.inputStream().fingerprint()
            stoppable.replaceStopping(HISTORY_PATH, content) {
                held(Held(song.id, old, content.fingerprint))
                awaitCancellation()
            }
        }

    suspend fun afterKill(
        candidate: WriteCandidate,
        probe: LibraryProbe,
        held: Held,
    ): String =
        test(candidate, "killed inside a replace, after the restart") {
            val partial = "$HISTORY_PATH.partial"
            val left = disk.files().toSet()
            val partials = left.filter { it.startsWith("$HISTORY_PATH.") && it.endsWith(".partial") }
            (listOf("target" to HISTORY_PATH) + partials.map { ".partial" to it }).forEach { (label, path) ->
                line("$label: ${if (path in left) describe(disk.fingerprint(path), held) else "nothing"}")
            }
            if (partials.isEmpty()) line(".partial: nothing")
            line("song row: ${probe.song(HISTORY_PATH)}")
            val run: Long
            if (candidate is RecoverableCandidate) {
                // The recovery of a sync start: no new write, no download.
                run = 0
                candidate.recover(HISTORY_PATH, held.new.size).forEach { line(it) }
                val now = disk.fingerprint(HISTORY_PATH)
                line("target is the new content: ${if (now == held.new) "PASS" else "FAIL ($now)"}")
            } else {
                val body = audioOf(disk.read(if (HISTORY_PATH in left) HISTORY_PATH else partial))
                run = stamp()
                val content = content(HISTORY_PATH, run, body)
                screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, listOf(HISTORY_PATH))) ?: return@test
                val step = step(HISTORY_PATH) { candidate.replace(HISTORY_PATH, content) }
                val problems = problems(listOf(step), mapOf(HISTORY_PATH to content), left)
                line("ends right: ${if (problems.isEmpty()) "PASS" else "FAIL: $problems"}")
            }
            line("no .partial: ${if (disk.files().any { it.endsWith(".partial") }) "FAIL" else "PASS"}")
            val title = titleOf(HISTORY_PATH, run)
            val seen =
                await(probe, "the new content") {
                    if (candidate is RecoverableCandidate) it?.inLibrary == true else it?.title == title
                } ?: return@test
            line("after: ${seen.song}")
            val same = seen.song?.id == held.songId && seen.song.inLibrary
            line("same song.id: ${if (same) "PASS" else "FAIL"} (before the kill ${held.songId})")
        }

    private fun describe(
        found: Fingerprint,
        held: Held,
    ): String {
        val which =
            when (found) {
                held.old -> "old"
                held.new -> "new"
                else -> "other"
            }
        return "${found.size} bytes, $which content"
    }

    suspend fun renameProbe(candidate: WriteCandidate): String =
        test(candidate, "rename over target (not timed)") {
            val probe = candidate as? RenameProbe ?: return@test line("not for this candidate")
            val path = bulk().first()
            val content = rewritten(disk.read(path), path, stamp())
            screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, listOf(path))) ?: return@test
            try {
                line(probe.probeRename(path, content))
                line(
                    "content after: ${if (disk.fingerprint(path) == content.fingerprint) "new" else "not the new one"}",
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                line("failed: ${describe(e)}")
            }
        }

    /** The screen of the background test, shown before the app is closed. */
    suspend fun consentForBackground(candidate: WriteCandidate): String =
        test(candidate, "background consent") {
            screen(candidate, WriteBatch(WriteBatch.Kind.REPLACE, bulk().take(BACKGROUND_FILES))) ?: return@test
            line("consent given, pid ${pid()}")
        }

    /** The replaces of the background test: no screen, the grant of [consentForBackground] is all there is. */
    suspend fun background(candidate: WriteCandidate): String =
        test(candidate, "background replaces") {
            val paths = bulk().take(BACKGROUND_FILES)
            val contents = sharedBody(paths)
            val before = disk.files().toSet()
            val steps = paths.map { path -> step(path) { candidate.replace(path, contents.getValue(path)) } }
            val problems = problems(steps, contents, before)
            val replaced = paths.count { it !in problems }
            line("$replaced of ${paths.size} replaced, pid ${pid()}")
            problems.forEach { (path, problem) -> line("$path: $problem") }
        }

    private suspend fun test(
        candidate: WriteCandidate,
        name: String,
        body: suspend StringBuilder.() -> Unit,
    ): String {
        val out = StringBuilder("## ${candidate.id}: $name\n")
        val access = candidate.access()
        if (access != AccessState.Ready) {
            val reason = (access as? AccessState.Blocked)?.reason ?: (access as AccessState.NeedsScreen).label
            return out.appendLine("not run: $reason").toString()
        }
        try {
            out.body()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            out.appendLine("stopped: ${describe(e)}")
        }
        return out.toString()
    }

    private fun StringBuilder.line(text: String) {
        appendLine(text)
    }

    private suspend fun bulk(): List<String> {
        val paths = disk.files().filter { it.startsWith(BULK) && it.endsWith(".mp3") }.sorted()
        check(paths.isNotEmpty()) { "No files in $BULK: push them first" }
        return paths
    }

    /** New content for every file over one audio array: all bulk files hold the same audio. */
    private suspend fun sharedBody(paths: List<String>): Map<String, BytesContent> {
        val body = audioOf(disk.read(paths.first()))
        return paths.associateWith { content(it, stamp(), body) }
    }

    /** Shows the system screen of [batch] if there is one. Null: refused. */
    private suspend fun StringBuilder.screen(
        candidate: WriteCandidate,
        batch: WriteBatch,
    ): Unit? {
        val sender = candidate.consentFor(batch) ?: return Unit
        val result = consent.show(sender)
        report(batch, result)
        return Unit.takeIf { result.granted }
    }

    private suspend fun step(
        path: String,
        op: suspend () -> Unit,
    ): Step {
        progress(path)
        val mark = clock.markNow()
        return try {
            op()
            Step(path, mark.elapsedNow(), null)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Step(path, mark.elapsedNow(), describe(e))
        }
    }

    private fun failIfAny(step: Step) = check(step.error == null) { "${step.path}: ${step.error}" }

    /** Path to what is wrong with it: its own error, the content on disk, or a file nobody asked for. */
    private suspend fun StringBuilder.problems(
        steps: List<Step>,
        expected: Map<String, BytesContent?>,
        before: Set<String>,
    ): Map<String, String> {
        val after = disk.files().toSet()
        // Before any content is read back: opening a file makes Android scan it, which would repair its row.
        val rows =
            steps
                .filter { it.error == null && expected.getValue(it.path) != null && it.path in after }
                .associate { it.path to rowProblem(it.path) }
        if (rows.isNotEmpty()) line("MediaStore row right: ${rows.count { it.value == null }} of ${rows.size}")
        val found = linkedMapOf<String, String>()
        steps.forEach { step ->
            val want = expected.getValue(step.path)
            val wrong =
                when {
                    step.error != null -> step.error
                    want == null -> "still there".takeIf { step.path in after }
                    step.path !in after -> "missing under this name"
                    else -> {
                        val content = "wrong content".takeUnless { disk.fingerprint(step.path) == want.fingerprint }
                        listOfNotNull(content, rows[step.path]).joinToString("; ").ifEmpty { null }
                    }
                }
            if (wrong != null) found[step.path] = wrong
        }
        (after - before - expected.keys).forEach { found[it] = "unexpected file $it" }
        return found
    }

    private suspend fun rowProblem(path: String): String? {
        val row = index.row(path) ?: return "MediaStore: no row"
        val file = disk.stat(path)
        val name = path.substringAfterLast('/').removePrefix("N")
        val needsDuration = NO_DURATION.none(name::startsWith)
        return listOfNotNull(
            "IS_PENDING 1".takeIf { row.pending },
            "size ${row.size}, file ${file.size}".takeIf { row.size != file.size },
            "DATE_MODIFIED ${row.modifiedSec}, file ${file.modifiedSec}".takeIf { row.modifiedSec != file.modifiedSec },
            "duration ${row.durationMs}".takeIf { needsDuration && (row.durationMs ?: 0) <= 0 },
        ).joinToString().ifEmpty { null }?.let { "MediaStore: $it" }
    }

    /** Names test: screen, run, one line per name. */
    private suspend fun StringBuilder.phase(
        kind: WriteBatch.Kind?,
        candidate: WriteCandidate,
        expected: Map<String, BytesContent?>,
        op: suspend (String) -> Unit,
    ) {
        if (kind != null) screen(candidate, WriteBatch(kind, expected.keys.toList())) ?: return
        val before = disk.files().toSet()
        val steps = expected.keys.map { path -> step(path) { op(path) } }
        val problems = problems(steps, expected, before)
        steps.forEach { line("${it.path}: ${problems[it.path] ?: "ok"}") }
        problems.filterKeys { it !in expected }.values.forEach { line(it) }
    }

    private suspend fun StringBuilder.timed(
        candidate: WriteCandidate,
        kind: WriteBatch.Kind,
        expected: Map<String, BytesContent?>,
        op: suspend (String) -> Unit,
    ) {
        work.quiet()
        val started = mutableSetOf<String>()
        coroutineScope {
            val watcher =
                launch {
                    while (true) {
                        started += work.running()
                        delay(POLL)
                    }
                }
            measure(candidate, kind, expected, op)
            watcher.cancel()
        }
        if (started.isNotEmpty()) line("NOTE: started during the run: ${started.joinToString()}")
    }

    private suspend fun StringBuilder.measure(
        candidate: WriteCandidate,
        kind: WriteBatch.Kind,
        expected: Map<String, BytesContent?>,
        op: suspend (String) -> Unit,
    ) {
        val before = disk.files().toSet()
        val screen = request(candidate, WriteBatch(kind, expected.keys.toList())) ?: return
        val run = clock.markNow()
        val steps = expected.keys.map { path -> step(path) { op(path) } }
        val total = run.elapsedNow()
        val indexed = index.await(expected.mapValues { it.value?.size })
        val problems = problems(steps, expected, before)
        val files = "files ${steps.size}"
        when {
            // The request deleted everything at once: per file numbers would mean nothing.
            screen.deleted && screen.time == null -> line("$files, not measured, under $DELETE_POLL")
            screen.deleted -> line("$files, total ${checkNotNull(screen.time) + total} (the request included)")
            else -> {
                val times = steps.map { it.time }.sorted()
                val slowest = steps.maxBy { it.time }
                line(
                    "$files, total $total, median ${times[times.size / 2]}, " +
                        "slowest ${slowest.time} (${slowest.path})",
                )
            }
        }
        line("MediaStore ${indexed ?: "did not show all changes in time"}")
        line("failures ${problems.size}")
        problems.forEach { (path, problem) -> line("$path: $problem") }
    }

    /**
     * The system screen of a timed batch; null when refused. A delete request deletes inside the screen, so the row
     * count is polled meanwhile: with a dialog the clock starts when the first row goes, not at the tap.
     */
    private suspend fun StringBuilder.request(
        candidate: WriteCandidate,
        batch: WriteBatch,
    ): Request? {
        val sender = candidate.consentFor(batch)
        if (sender == null) {
            line("system screen: none")
            return Request(deleted = false, time = null)
        }
        val deletes = batch.kind == WriteBatch.Kind.DELETE
        val rows = if (deletes) index.count() else 0
        val asked = clock.markNow()
        var firstGone: TimeMark? = null
        var allAtOnce = false
        val result =
            coroutineScope {
                val watch =
                    launch {
                        while (deletes && firstGone == null) {
                            delay(DELETE_POLL)
                            val left = index.count()
                            if (left < rows) {
                                firstGone = clock.markNow()
                                allAtOnce = left <= rows - batch.paths.size
                            }
                        }
                    }
                consent.show(sender).also { watch.cancelAndJoin() }
            }
        report(batch, result)
        if (!result.granted) return null
        if (!deletes) return Request(deleted = false, time = null)
        // Without a dialog nobody had to tap, so the whole request counts.
        val start = if (result.dialogShown) firstGone.takeUnless { allAtOnce } else asked
        return Request(deleted = true, time = start?.elapsedNow())
    }

    private fun StringBuilder.report(
        batch: WriteBatch,
        result: ConsentResult,
    ) {
        val request = if (batch.kind == WriteBatch.Kind.REPLACE) "createWriteRequest" else "createDeleteRequest"
        val lost = result.focusLostMs
        val shown =
            when {
                lost == null -> "no dialog"
                result.dialogShown -> "dialog shown (focus lost $lost ms)"
                else -> "dialog unknown (focus lost $lost ms)"
            }
        line(
            "system screen: $request for ${batch.paths.size} files, every batch, $shown, " +
                "granted ${result.granted}",
        )
    }

    private class Seen(
        val song: SongSnapshot?,
    )

    /** Waits for the rescan. Null: it never came, and the report says which wait that was. */
    private suspend fun StringBuilder.await(
        probe: LibraryProbe,
        what: String,
        done: (SongSnapshot?) -> Boolean,
    ): Seen? {
        val mark = clock.markNow()
        var song = probe.song(HISTORY_PATH)
        while (!done(song) && mark.elapsedNow() < RESCAN_LIMIT) {
            delay(POLL)
            song = probe.song(HISTORY_PATH)
        }
        if (done(song)) return Seen(song)
        line("FAIL: timed out waiting for $what; last seen: $song")
        return null
    }
}
