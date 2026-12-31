package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.DownloadOutcome
import dev.tomasflopes.musicplayer.core.sync.Fetched
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceFactory
import dev.tomasflopes.musicplayer.core.sync.Manifest
import dev.tomasflopes.musicplayer.core.sync.ManifestCodec
import dev.tomasflopes.musicplayer.core.sync.ManifestFile
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
import dev.tomasflopes.musicplayer.core.sync.PartialRecovery
import dev.tomasflopes.musicplayer.core.sync.PhoneSongRemover
import dev.tomasflopes.musicplayer.core.sync.RecoveryStep
import dev.tomasflopes.musicplayer.core.sync.ServerAddress
import dev.tomasflopes.musicplayer.core.sync.SongDownloader
import dev.tomasflopes.musicplayer.core.sync.SourceFailure
import dev.tomasflopes.musicplayer.core.sync.SourceResult
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.data.sync.AndroidMediaIndexer
import dev.tomasflopes.musicplayer.data.sync.SafLibraryWriter
import dev.tomasflopes.musicplayer.debug.writespike.FileStat
import dev.tomasflopes.musicplayer.debug.writespike.MediaRows
import dev.tomasflopes.musicplayer.debug.writespike.SafSpikeDisk
import dev.tomasflopes.musicplayer.debug.writespike.SpikeFolder
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.TimeSource

enum class TargetKind { FAKE, SERVER }

data class Target(
    val kind: TargetKind,
    val serverUrl: String,
)

/**
 * The tests of the Sync test screen (ADR 0127). Everything lands under `Music/zz-sync-spike/`: the writer and the
 * indexer are rooted there, so a manifest path `X` is `zz-sync-spike/X`. Each function returns one report block.
 */
@Singleton
@Suppress("TooManyFunctions")
class SyncTestRunner
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        settings: SettingsRepository,
        journal: PartialJournal,
        private val sources: LibrarySourceFactory,
        private val rows: MediaRows,
        private val disk: SafSpikeDisk,
        private val files: SyncFiles,
    ) {
        private val writer = SafLibraryWriter(context.contentResolver, settings, journal, SpikeFolder.NAME)
        private val indexer = AndroidMediaIndexer(context, settings, SpikeFolder.NAME)
        private val remover = PhoneSongRemover(writer, indexer)
        private var fakeLibrary: FakeLibrary? = null

        private class Session(
            val source: LibrarySource,
            val manifest: Manifest,
        )

        private class Applied(
            val text: String,
            val outcome: DownloadOutcome?,
        )

        @Synchronized
        private fun fake(): FakeLibrary = fakeLibrary ?: FakeLibrary().also { fakeLibrary = it }

        suspend fun writeAccess(): WriteAccess = writer.access()

        private fun baseUrl(t: Target) = if (t.kind == TargetKind.FAKE) fake().server.baseUrl else t.serverUrl

        fun address(t: Target): ServerAddress =
            if (t.kind == TargetKind.FAKE) {
                ServerAddress(fake().server.baseUrl, fake().server.token)
            } else {
                ServerAddress(t.serverUrl, checkNotNull(files.token()) { "no token file: push files/sync-test/token" })
            }

        private suspend fun session(t: Target): Session {
            val source = sources.create(address(t))
            val fetched = (source.manifest(null) as? SourceResult.Ok)?.value as? Fetched.Changed
            return Session(source, checkNotNull(fetched) { "manifest fetch failed" }.value)
        }

        private fun downloader(source: LibrarySource) = SongDownloader(source, writer, indexer)

        private fun ms(since: TimeSource.Monotonic.ValueTimeMark) = "${since.elapsedNow().inWholeMilliseconds} ms"

        suspend fun manifest(t: Target): String {
            val source = sources.create(address(t))
            val start = TimeSource.Monotonic.markNow()
            val first =
                (source.manifest(null) as? SourceResult.Ok)?.value as? Fetched.Changed
                    ?: return "first fetch failed"
            val firstTime = ms(start)
            val bytes = ManifestCodec.write(first.value).toByteArray().size
            val again = TimeSource.Monotonic.markNow()
            val second = source.manifest(first.etag)
            return "## manifest (${t.kind})\n" +
                "files ${first.value.files.size}, $bytes bytes (re-encoded), first fetch $firstTime, " +
                "ETag ${first.etag}\n" +
                "second fetch with the ETag: $second in ${ms(again)}; not modified: " +
                "${(second as? SourceResult.Ok)?.value == Fetched.NotModified}"
        }

        suspend fun download(t: Target): String {
            val s = session(t)
            val picks =
                if (t.kind == TargetKind.FAKE) {
                    s.manifest.files
                } else {
                    s.manifest.files
                        .filter { it.size > MB }
                        .sortedBy { it.size }
                        .take(FIVE)
                }
            val d = downloader(s.source)
            val lines =
                picks.map { f ->
                    val start = TimeSource.Monotonic.markNow()
                    val out = d.download(f)
                    val time = ms(start)
                    "${f.path}: $out, $time" + if (out is DownloadOutcome.Done) after(t, f) else ""
                }
            return "## download ${picks.size} (${t.kind})\n${lines.joinToString("\n")}"
        }

        /** The row, the hash and, on the fake, whether the hash is the generated one. */
        private suspend fun after(
            t: Target,
            file: ManifestFile,
        ): String {
            files.addDownloaded(file.path)
            val sha = disk.fingerprint(file.path).sha256
            val expected = if (t.kind == TargetKind.FAKE) fake().songs[file.path]?.sha256 else null
            val match =
                expected
                    ?.let {
                        if (it ==
                            sha
                        ) {
                            ", matches the source"
                        } else {
                            ", DIFFERS from the source"
                        }
                    }.orEmpty()
            return ", row ${rowText(file.path)}, sha256 $sha$match"
        }

        private fun rowText(path: String) = rows.find(path)?.let { "yes (size ${it.size})" } ?: "no"

        suspend fun resume(t: Target): String {
            val s = session(t)
            val file = bigFile(s) ?: return "## resume\nno song of at least 5 MB"
            clean(file.path)
            val cut = cutAt40(s, file)
            val steps = PartialRecovery.plan(writer.partials(), s.manifest).filter { it.partial.path == file.path }
            val probe = ProbeSource(s.source)
            val applied = steps.map { apply(downloader(probe), s.manifest, it) }
            val call = probe.calls.lastOrNull()
            val sixOhSix = call != null && cut > 0 && call.from == cut && call.startsAt == cut
            return "## resume (${t.kind}) ${file.path}, ${file.size} bytes\n" +
                "cancelled at about $CUT_PERCENT %: partial $cut bytes\n" +
                "plan: ${steps.joinToString { it::class.simpleName.orEmpty() }}\n" +
                "outcome: ${applied.joinToString { it.text }}\n" +
                "second request: ${call?.describe()}; a 206 from the partial's size: $sixOhSix\n" +
                finalHash(t, file, applied.lastOrNull()?.outcome)
        }

        suspend fun hold(
            t: Target,
            onHeld: (String) -> Unit,
        ): String {
            val s = session(t)
            val file = bigFile(s) ?: return "## kill test: hold\nno song of at least 5 MB"
            clean(file.path)
            val before = snapshot(file.path)
            files.saveHeld(listOf(file.path) + before.map { (p, st) -> "$p\t${st.size}\t${st.modifiedMs}" })
            val stop = file.size * CUT_PERCENT / PERCENT
            val probe =
                ProbeSource(s.source) { served, _ ->
                    if (served >= stop) {
                        onHeld(
                            "kill test: holding ${file.path} at $served of ${file.size} bytes; kill pid ${android.os.Process.myPid()}",
                        )
                        @Suppress("LoopWithTooManyJumpStatements")
                        while (true) Thread.sleep(HOLD_MS)
                    }
                }
            return "## kill test: hold\nfinished without a hold: ${downloader(probe).download(file)}"
        }

        suspend fun check(t: Target): String {
            val held = files.held() ?: return "## kill test: check\nnothing was held"
            val path = held.first()
            val s = session(t)
            val partials = writer.partials()
            val steps = PartialRecovery.plan(partials, s.manifest)
            val probe = ProbeSource(s.source)
            val applied = steps.map { apply(downloader(probe), s.manifest, it) }
            val file = s.manifest.files.firstOrNull { it.path == path }
            val saved = held.drop(1).associate { line -> line.split('\t').let { it[0] to (it[1] to it[2]) } }
            val now = snapshot(path).mapValues { (_, st) -> st.size.toString() to st.modifiedMs.toString() }
            val changed = (saved.keys + now.keys).filter { saved[it] != now[it] }
            files.clearHeld()
            return "## kill test: check (${t.kind}) $path\n" +
                "partials found: ${partials.joinToString { "${it.path} ${it.size}" }.ifEmpty { "none" }}\n" +
                "plan: ${steps.joinToString { it::class.simpleName.orEmpty() }}\n" +
                "outcome: ${applied.joinToString { it.text }}\n" +
                "requests: ${probe.calls.joinToString { it.describe() }}\n" +
                (file?.let { finalHash(t, it, applied.lastOrNull()?.outcome) } ?: "song not in the manifest") + "\n" +
                "no other file changed: ${changed.isEmpty()}${if (changed.isEmpty()) "" else " $changed"}"
        }

        suspend fun changedOnServer(t: Target): String {
            if (t.kind != TargetKind.FAKE) return "## changed on server\nFake server only"
            val library = fake()
            val s = session(t)
            val fresh = s.manifest.files.first { it.path == FakeLibrary.SMALL }
            clean(fresh.path)
            library.change(fresh.path)
            val freshOut = downloader(s.source).download(fresh)
            val freshLeft = leftBehind(fresh.path)
            library.restore(fresh.path)

            val resumed = s.manifest.files.first { it.path == FakeLibrary.BIG2 }
            clean(resumed.path)
            val cut = cutAt40(s, resumed)
            library.change(resumed.path)
            val steps = PartialRecovery.plan(writer.partials(), s.manifest).filter { it.partial.path == resumed.path }
            val applied = steps.map { apply(downloader(s.source), s.manifest, it) }
            val resumeLeft = leftBehind(resumed.path)
            library.restore(resumed.path)
            return "## changed on server (FAKE)\n" +
                "fresh ${fresh.path}: $freshOut; committed or left behind: $freshLeft\n" +
                "resume ${resumed.path} from a $cut byte partial: ${applied.joinToString { it.text }}; " +
                "committed or left behind: $resumeLeft"
        }

        private suspend fun leftBehind(path: String): String {
            val onDisk = disk.files().filter { it == path || it.startsWith("$path.") }
            return "file/partials ${onDisk.ifEmpty { listOf("none") }}, row ${rowText(path)}"
        }

        suspend fun wrongToken(t: Target): String {
            val result = sources.create(ServerAddress(baseUrl(t), "wrong-token")).manifest(null)
            val failure = (result as? SourceResult.Failed)?.failure
            return "## wrong token (${t.kind})\n$result; unauthorized: ${failure == SourceFailure.Unauthorized}"
        }

        suspend fun unreachable(t: Target): String {
            val url =
                baseUrl(t)
                    .toHttpUrl()
                    .newBuilder()
                    .port(1)
                    .build()
                    .toString()
                    .trimEnd('/')
            val start = TimeSource.Monotonic.markNow()
            val result = sources.create(ServerAddress(url, "unused")).manifest(null)
            val failure = (result as? SourceResult.Failed)?.failure
            return "## unreachable ($url)\n$result after ${ms(
                start,
            )}; unreachable: ${failure is SourceFailure.Unreachable}"
        }

        suspend fun deleteDownloaded(): String {
            val paths = files.downloaded()
            val results = paths.map { it to remover.remove(it) }
            val left = disk.files().toSet()
            val lines =
                results.map { (p, index) ->
                    "$p: index $index, file gone ${p !in left}, row gone ${rows.find(p) == null}"
                }
            files.clearDownloaded()
            return "## delete downloaded: ${paths.size}\n${lines.joinToString("\n")}"
        }

        fun localNetwork(): String {
            val pm = context.packageManager
            val exists = runCatching { pm.getPermissionInfo(LOCAL_NETWORK, 0) }.isSuccess
            val held = context.checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
            return "## local network\nAPI ${Build.VERSION.SDK_INT}: $LOCAL_NETWORK exists on this device: $exists; " +
                "the app holds it: $held (not in the manifest)"
        }

        private fun bigFile(s: Session) =
            s.manifest.files
                .filter { it.size >= BIG_BYTES }
                .minByOrNull { it.size }

        /** Removes the song and any partials of it, so a run starts from nothing. */
        private suspend fun clean(path: String) {
            writer.partials().filter { it.path == path }.forEach { writer.discardPartial(it.path, it.version) }
            if (path in disk.files()) remover.remove(path)
        }

        /** Cancels a download when about 40 % is read; the partial stays. Returns its size. */
        private suspend fun cutAt40(
            s: Session,
            file: ManifestFile,
        ): Long =
            coroutineScope {
                val stop = file.size * CUT_PERCENT / PERCENT
                var job: Job? = null
                val probe = ProbeSource(s.source) { served, _ -> if (served >= stop) job?.cancel() }
                job = launch(start = CoroutineStart.LAZY) { downloader(probe).download(file) }
                job.start()
                job.join()
                writer.partials().firstOrNull { it.path == file.path && it.version == file.modifiedMs }?.size ?: 0
            }

        private suspend fun apply(
            d: SongDownloader,
            manifest: Manifest,
            step: RecoveryStep,
        ): Applied {
            val file = manifest.files.firstOrNull { it.path == step.partial.path }
            val applied =
                when {
                    step is RecoveryStep.Resume && file != null ->
                        d.download(file, step.from).let { Applied("resume from ${step.from}: $it", it) }
                    step is RecoveryStep.Commit && file != null ->
                        d.commitExisting(file).let { Applied("commit: $it", it) }
                    else -> {
                        writer.discardPartial(step.partial.path, step.partial.version)
                        Applied("discarded ${step.partial.path}", null)
                    }
                }
            if (applied.outcome is DownloadOutcome.Done && file != null) files.addDownloaded(file.path)
            return applied
        }

        private suspend fun finalHash(
            t: Target,
            file: ManifestFile,
            outcome: DownloadOutcome?,
        ): String = if (outcome is DownloadOutcome.Done) "done${after(t, file)}" else "not committed: $outcome"

        private suspend fun snapshot(except: String): Map<String, FileStat> =
            disk.files().filter { it != except && !it.endsWith(".partial") }.associateWith { disk.stat(it) }

        private companion object {
            const val MB = 1_000_000L
            const val BIG_BYTES = 5L * 1024 * 1024
            const val FIVE = 5
            const val CUT_PERCENT = 40L
            const val PERCENT = 100L
            const val HOLD_MS = 1_000L
            const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        }
    }
