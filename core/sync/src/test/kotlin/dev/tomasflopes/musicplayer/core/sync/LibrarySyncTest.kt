package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.InputStream

class LibrarySyncTest {
    private val log = mutableListOf<String>()

    private inner class Disk : LibraryWriter by InMemoryLibraryWriter() {
        val inner = InMemoryLibraryWriter()
        var access: WriteAccess = WriteAccess.Ready

        override suspend fun access() = access

        override suspend fun writePartial(
            path: String,
            version: Long,
            resume: Boolean,
            body: suspend (java.io.OutputStream) -> Unit,
        ) {
            log += "write:$path"
            inner.writePartial(path, version, resume, body)
        }

        override suspend fun commit(
            path: String,
            version: Long,
            expectedSize: Long,
        ) {
            log += "commit:$path"
            inner.commit(path, version, expectedSize)
        }

        override suspend fun discardPartial(
            path: String,
            version: Long,
        ) {
            log += "discard:$path"
            inner.discardPartial(path, version)
        }

        override suspend fun delete(path: String) = error("sync must never delete")

        override suspend fun partials() = inner.partials()
    }

    private class RecStore : SyncedFileStore {
        val rows = LinkedHashMap<String, SyncRecord>()
        var writes = 0

        override suspend fun all() = rows.values.toList()

        override suspend fun record(records: List<SyncRecord>) {
            writes++
            records.forEach { rows[it.path] = it }
        }

        override suspend fun forget(paths: List<String>) {
            writes++
            paths.forEach(rows::remove)
        }
    }

    private val disk = Disk()
    private val store = RecStore()
    private val reviews = InMemoryReviewStore()
    private var free = Long.MAX_VALUE
    private var importFails = false
    private var scans = 0

    private val dates =
        object : RecentlyAddedDates {
            override suspend fun applyFirstSeen(): Int {
                log += "dates"
                return 7
            }
        }
    private val refresh =
        object : LibraryRefresh {
            override suspend fun scanAndWait() {
                scans++
                log += "scan"
            }

            override fun request() {
                log += "request"
            }
        }
    private val staging =
        object : ProfileStaging {
            override suspend fun save(stream: InputStream) {
                stream.readBytes()
                log += "save"
            }

            override suspend fun importSaved(): Int {
                log += "import"
                check(!importFails) { "bad profiles" }
                return 3
            }
        }
    private var stylesImportFails = false
    private var stylesEtag: String? = null
    private val styleStaging =
        object : StyleStaging {
            override suspend fun save(stream: InputStream) {
                stream.readBytes()
                log += "save styles"
            }

            override suspend fun importSaved(): Int {
                log += "import styles"
                check(!stylesImportFails) { "bad styles" }
                return 3
            }
        }
    private var etag: String? = null
    private var currentRoot = "tree:A"
    private var syncedRoot: String? = "tree:A"
    private val meta =
        object : SyncMetaStore {
            override suspend fun stylesEtag() = this@LibrarySyncTest.stylesEtag

            override suspend fun setStylesEtag(etag: String?) {
                this@LibrarySyncTest.stylesEtag = etag
            }

            override suspend fun profilesEtag() = etag

            override suspend fun setProfilesEtag(etag: String?) {
                this@LibrarySyncTest.etag = etag
            }

            override suspend fun syncedRoot() = this@LibrarySyncTest.syncedRoot

            override suspend fun setSyncedRoot(root: String) {
                this@LibrarySyncTest.syncedRoot = root
            }
        }
    private val inventory =
        object : PhoneInventory {
            override suspend fun list() =
                disk.inner
                    .snapshot()
                    .filterKeys { !it.endsWith(SyncPaths.PARTIAL) }
                    .map { LocalFile(it.key, it.value.size.toLong()) }
        }
    private val indexer =
        object : MediaIndexer {
            override suspend fun refresh(path: String) = IndexResult.Indexed
        }

    private val server = FakeLibrarySource()
    private var source: LibrarySource = server
    private val config = SyncConfig(spareBytes = 0)

    private fun sync(c: SyncConfig = config) =
        LibrarySync(
            disk,
            inventory,
            { SongDownloader(it, disk, indexer, chunkSize = 1024) },
            SyncPlanner(c),
            c,
            store,
            reviews,
            dates,
            refresh,
            staging,
            styleStaging,
            meta,
            { free },
            { currentRoot },
            setOf(1),
            { 1000L },
        )

    private fun run(
        request: SyncRequest = SyncRequest(),
        progress: (SyncProgress) -> Unit = {},
    ) = runBlocking { sync().run(source, request, progress) }

    private fun bytes(
        n: Int,
        seed: Int = 1,
    ) = ByteArray(n) { (it * seed).toByte() }

    private fun serve(vararg names: String) {
        names.forEach { server.songs[it] = FakeLibrarySource.Song(bytes(3000), 5_000) }
        server.publish()
    }

    private fun onPhone(
        path: String,
        data: ByteArray,
        version: Long = 5_000,
    ) = runBlocking {
        disk.inner.writePartial(path, version, false) { it.write(data) }
        disk.inner.commit(path, version, data.size.toLong())
    }

    private fun key() =
        ConfirmationKey.of(
            currentRoot,
            ((runBlocking { server.manifest(null) } as SourceResult.Ok).value as Fetched.Changed).etag!!,
        )

    private fun confirmed() = SyncRequest(confirmedManifest = key())

    private fun files() = disk.inner.snapshot().filterKeys { !it.endsWith(SyncPaths.PARTIAL) }

    private fun tally(o: SyncOutcome) = (o as? SyncOutcome.Completed)?.tally ?: (o as SyncOutcome.Stopped).tally

    @Test
    fun `first sync asks, then records matched songs without downloading or scanning`() {
        serve("A/a.mp3", "A/b.mp3")
        onPhone("A/a.mp3", bytes(3000))
        onPhone("A/b.mp3", bytes(3000))
        log.clear()
        val ask = run() as SyncOutcome.NeedsConfirmation
        assertEquals(setOf(ConfirmReason.FIRST_SYNC), ask.reasons)
        assertEquals(2, ask.summary.alreadyHere)
        assertEquals(emptyList<String>(), log)
        assertTrue(store.rows.isEmpty())
        val done = run(confirmed()) as SyncOutcome.Completed
        assertEquals(2, store.rows.size)
        assertTrue(store.rows.values.none { it.downloaded })
        assertFalse(done.tally.scanned)
        assertTrue(log.none { it.startsWith("write") || it == "scan" })
    }

    @Test
    fun `a confirmation for another manifest asks again`() {
        serve("A/a.mp3")
        val ask = run(SyncRequest(confirmedManifest = "old"))
        assertTrue(ask is SyncOutcome.NeedsConfirmation)
        assertEquals(key(), (ask as SyncOutcome.NeedsConfirmation).manifestKey)
    }

    private fun replaceSetup(n: Int) {
        val names = (1..n).map { "R/%03d.mp3".format(it) }
        serve(*names.toTypedArray())
        names.forEach { onPhone(it, bytes(10)) }
        names.forEach { store.rows[it] = SyncRecord(it, 10, 5_000, 5_000, 1, true, true) }
        log.clear()
    }

    @Test
    fun `201 replaces ask, 200 do not`() {
        replaceSetup(201)
        val ask = run() as SyncOutcome.NeedsConfirmation
        assertEquals(setOf(ConfirmReason.MANY_REPLACES), ask.reasons)
        assertTrue(log.isEmpty())
        disk.inner
            .snapshot()
            .keys
            .take(1)
            .forEach { onPhone(it, bytes(3000)) }
        store.rows["R/001.mp3"] = SyncRecord("R/001.mp3", 3000, 5_000, 5_000, 1, true, true)
        assertTrue(run() is SyncOutcome.Completed)
    }

    @Test
    fun `shrink guard refuses unless allowed for this manifest, empty is always refused`() {
        serve("A/1.mp3")
        (1..20).forEach { store.rows["Z/$it.mp3"] = SyncRecord("Z/$it.mp3", 1, 1, 1, 1, true, true) }
        val stop = run() as SyncOutcome.Stopped
        assertTrue((stop.reason as StopReason.Refused).reason == SyncDecision.Refused.Reason.SHRUNK)
        assertTrue(log.isEmpty())
        assertTrue(run(SyncRequest(allowShrinkFor = key())) is SyncOutcome.Completed)
        server.publishRaw(ManifestCodec.write(Manifest(0, 1, "Music", emptyList())))
        val empty = run(SyncRequest(allowShrinkFor = key())) as SyncOutcome.Stopped
        assertEquals(SyncDecision.Refused.Reason.EMPTY_MANIFEST, (empty.reason as StopReason.Refused).reason)
    }

    @Test
    fun `an allowed shrink is carried into the confirmation, and a new manifest asks both again`() {
        replaceSetup(201)
        (1..100).forEach { store.rows["Z/$it.mp3"] = SyncRecord("Z/$it.mp3", 1, 1, 1, 1, true, true) }

        fun shrunk(o: SyncOutcome) =
            ((o as SyncOutcome.Stopped).reason as StopReason.Refused).reason == SyncDecision.Refused.Reason.SHRUNK
        assertTrue(shrunk(run()))
        val old = key()
        val ask = run(SyncRequest(allowShrinkFor = old)) as SyncOutcome.NeedsConfirmation
        assertEquals(setOf(ConfirmReason.MANY_REPLACES), ask.reasons)
        assertTrue(ask.shrinkAllowed)
        val answers = SyncRequest(ask.manifestKey, ask.manifestKey.takeIf { ask.shrinkAllowed })
        serve("R/new.mp3")
        assertTrue(shrunk(run(answers)))
        server.songs.remove("R/new.mp3")
        server.publish()
        val now = key()
        assertTrue(run(SyncRequest(now, now)) is SyncOutcome.Completed)
    }

    @Test
    fun `a replace the server cannot serve keeps the old song and record, the next run replaces it`() {
        serve("A/a.mp3")
        val old = bytes(10)
        onPhone("A/a.mp3", old)
        store.rows["A/a.mp3"] = SyncRecord("A/a.mp3", 10, 4_000, 4_000, 1, true, true)
        val real = server.songs.getValue("A/a.mp3")
        server.songs["A/a.mp3"] = FakeLibrarySource.Song(real.bytes, 9_000_000)
        val first = run() as SyncOutcome.Completed
        assertEquals(listOf("A/a.mp3"), first.tally.changed)
        assertTrue(old.contentEquals(files().getValue("A/a.mp3")))
        assertEquals(4_000, store.rows.getValue("A/a.mp3").modifiedMs)
        server.songs["A/a.mp3"] = real
        val second = run() as SyncOutcome.Completed
        assertEquals(1, second.tally.replaced)
        assertEquals(3000, files().getValue("A/a.mp3").size)
        assertEquals(5_000, store.rows.getValue("A/a.mp3").modifiedMs)
        assertTrue(store.rows.getValue("A/a.mp3").dateApplied)
    }

    @Test
    fun `changed on a download leaves no file and no record`() {
        serve("A/a.mp3")
        server.songs["A/a.mp3"] = FakeLibrarySource.Song(bytes(3000), 9_000_000)
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        val out = run() as SyncOutcome.Completed
        assertEquals(listOf("A/a.mp3"), out.tally.changed)
        assertTrue(files().isEmpty())
        assertFalse("A/a.mp3" in store.rows)
    }

    @Test
    fun `manifest failures touch nothing`() {
        serve("A/a.mp3")
        for (f in listOf(SourceFailure.Unreachable("tailscale off"), SourceFailure.Unauthorized)) {
            server.failure = f
            val stop = run(SyncRequest("x")) as SyncOutcome.Stopped
            assertEquals(StopReason.ManifestFailed(f), stop.reason)
        }
        assertTrue(log.isEmpty())
        assertEquals(0, store.writes)
    }

    @Test
    fun `no write access stops before any source call`() {
        serve("A/a.mp3")
        disk.access = WriteAccess.NeedsWriteGrant("tree")
        val stop = run() as SyncOutcome.Stopped
        assertEquals(StopReason.NoWriteAccess(WriteAccess.NeedsWriteGrant("tree")), stop.reason)
        assertTrue(server.songCalls.isEmpty())
    }

    private class Dropping(
        val inner: FakeLibrarySource,
        var songsLeft: Int,
    ) : LibrarySource by inner {
        override suspend fun <T> song(
            path: String,
            from: Long,
            modifiedMs: Long,
            read: suspend (SongBody) -> T,
        ): SourceResult<T> =
            if (songsLeft-- <= 0) {
                SourceResult.Failed(SourceFailure.Unreachable("gone"))
            } else {
                inner.song(path, from, modifiedMs, read)
            }
    }

    @Test
    fun `lost on file 3 of 5 stops, scans once, applies dates, and the next run finishes`() {
        serve("A/1.mp3", "A/2.mp3", "A/3.mp3", "A/4.mp3", "A/5.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        source = Dropping(server, 2)
        val stop = run() as SyncOutcome.Stopped
        assertEquals(StopReason.Lost(SourceFailure.Unreachable("gone")), stop.reason)
        assertEquals(2, store.rows.keys.count { it.startsWith("A/") })
        assertEquals(1, scans)
        assertEquals(1, log.count { it == "dates" })
        assertEquals(7, stop.tally.datesApplied)
        source = server
        val next = run() as SyncOutcome.Completed
        assertEquals(3, next.tally.downloaded)
        assertEquals(5, files().size)
    }

    @Test
    fun `a connection broken mid-file keeps the partial and the next run resumes it`() {
        serve("A/1.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        server.breakAfter = 1500
        val stop = run() as SyncOutcome.Stopped
        assertTrue(stop.reason is StopReason.Lost)
        server.songCalls.clear()
        val next = run() as SyncOutcome.Completed
        assertEquals(1, next.tally.recovered)
        assertEquals(1500L, server.songCalls.single().from)
        assertEquals(3000, files().getValue("A/1.mp3").size)
    }

    @Test
    fun `not enough space stops with nothing written`() {
        serve("A/a.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        free = 100
        val stop = run() as SyncOutcome.Stopped
        assertTrue(stop.reason is StopReason.NotEnoughSpace)
        assertTrue(log.isEmpty())
        assertEquals(0, store.writes)
    }

    @Test
    fun `recovery commits a whole partial and discards a stale one`() {
        serve("A/a.mp3", "A/b.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        runBlocking {
            disk.inner.writePartial("A/a.mp3", 5_000, false) { it.write(bytes(3000)) }
            disk.inner.writePartial("A/b.mp3", 1, false) { it.write(bytes(100)) }
        }
        val out = run() as SyncOutcome.Completed
        assertEquals(1, out.tally.recovered)
        assertEquals(1, out.tally.downloaded)
        assertTrue(store.rows.getValue("A/a.mp3").downloaded)
        assertTrue("discard:A/b.mp3" in log)
        assertTrue(
            disk.inner
                .snapshot()
                .keys
                .none { it.endsWith(SyncPaths.PARTIAL) },
        )
    }

    @Test
    fun `a refused name is tallied and the run goes on`() {
        serve("A/what?.mp3", "A/ok.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        val out = run() as SyncOutcome.Completed
        assertEquals(setOf("A/what?.mp3"), out.tally.refused.keys)
        assertEquals(1, out.tally.downloaded)
    }

    @Test
    fun `review rows follow the phone-only set`() {
        serve("A/a.mp3")
        onPhone("A/a.mp3", bytes(3000))
        onPhone("X/only.mp3", bytes(10))
        onPhone("X/kept.mp3", bytes(10))
        store.rows["A/a.mp3"] = SyncRecord("A/a.mp3", 3000, 5_000, 5_000, 1, true, true)
        runBlocking { reviews.keep(listOf("X/kept.mp3", "X/gone.mp3")) }
        runBlocking { reviews.replacePending(listOf("A/a.mp3"), 1) }
        run()
        assertEquals(setOf("X/only.mp3"), runBlocking { reviews.pending() })
        assertEquals(setOf("X/kept.mp3"), runBlocking { reviews.kept() })
    }

    @Test
    fun `scan runs once after writes and never without them, delete is never called`() {
        serve("A/1.mp3", "A/2.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        run()
        assertEquals(1, scans)
        run()
        assertEquals(1, scans)
        assertEquals(1, log.count { it == "dates" } - 1)
    }

    @Test
    fun `profiles are saved, scanned, dated, imported in order and the etag is kept only after import`() {
        serve("A/1.mp3")
        server.profiles = "{}"
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        importFails = true
        val failed = run() as SyncOutcome.Completed
        assertTrue(failed.tally.profiles is ProfilesResult.Failed)
        assertEquals(null, etag)
        importFails = false
        server.songs["A/2.mp3"] = FakeLibrarySource.Song(bytes(3000), 5_000)
        server.publish()
        log.clear()
        val ok = run() as SyncOutcome.Completed
        assertEquals(ProfilesResult.Imported(3), ok.tally.profiles)
        val order = setOf("save", "scan", "dates", "import")
        assertEquals(listOf("save", "scan", "dates", "import"), log.filter { it in order })
        assertEquals(key().substringAfter('\n'), etag)
        log.clear()
        assertEquals(ProfilesResult.NotChanged, (run() as SyncOutcome.Completed).tally.profiles)
        assertFalse("import" in log)
    }

    @Test
    fun `styles are imported after the scan, only when changed, and the etag is kept only after a good import`() {
        serve("A/1.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        server.styles = "{}"
        stylesImportFails = true
        val failed = run() as SyncOutcome.Completed
        assertTrue(failed.tally.stylesFailed)
        assertTrue(SyncReport.of(failed).stylesFailed)
        assertEquals(null, stylesEtag)
        assertTrue(log.indexOf("import styles") > log.indexOf("scan"))
        stylesImportFails = false
        log.clear()
        assertFalse((run() as SyncOutcome.Completed).tally.stylesFailed)
        assertTrue("import styles" in log)
        assertTrue(stylesEtag != null)
        log.clear()
        run()
        assertFalse("save styles" in log || "import styles" in log)
    }

    @Test
    fun `a server without styles is not a failure`() {
        serve("A/1.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)

        val done = run() as SyncOutcome.Completed

        assertFalse(done.tally.stylesFailed)
        assertFalse(SyncReport.of(done).stylesFailed)
        assertTrue(log.none { "styles" in it })
    }

    @Test
    fun `profiles of an unreadable version are not fetched and the songs still sync`() {
        serve("A/1.mp3")
        val manifest = ((runBlocking { server.manifest(null) } as SourceResult.Ok).value as Fetched.Changed).value
        server.publishRaw(ManifestCodec.write(manifest.copy(profilerVersion = 2)))
        server.profiles = "{}"
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        etag = "of the last import"

        val done = run() as SyncOutcome.Completed

        assertEquals(1, done.tally.downloaded)
        assertEquals(ProfilesResult.Unreadable(2), done.tally.profiles)
        assertTrue(log.none { it == "save" || it == "import" })
        assertEquals("of the last import", etag)
        assertEquals(2, SyncReport.of(done).unreadableProfiles)
    }

    @Test
    fun `cancel mid-download rethrows, requests a scan once and keeps finished records`() {
        serve("A/1.mp3", "A/2.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        val job = kotlinx.coroutines.Job()
        server.onBytesRead = { if (server.songCalls.size == 2 && it > 1000) job.cancel() }
        assertThrows<CancellationException> {
            runBlocking(job) { sync().run(source, SyncRequest()) }
        }
        assertEquals(1, log.count { it == "request" })
        assertTrue("A/1.mp3" in store.rows)
        assertFalse("A/2.mp3" in store.rows)
        assertEquals(0, scans)
    }

    @Test
    fun `progress is monotonic and ends at total`() {
        serve("A/1.mp3", "A/2.mp3", "A/3.mp3")
        store.rows["Z"] = SyncRecord("Z", 1, 1, 1, 1, true, true)
        val seen = mutableListOf<SyncProgress>()
        run(progress = { seen += it })
        assertEquals(seen.map { it.done }.sorted(), seen.map { it.done })
        assertEquals(seen.map { it.bytesDone }.sorted(), seen.map { it.bytesDone })
        assertEquals(3, seen.last().total)
        assertEquals(3, seen.last().done)
    }

    @Test
    fun `a case-only rename on the server replaces the old spelling's record`() {
        serve("A/x.mp3")
        onPhone("A/X.mp3", bytes(3000))
        store.rows["A/X.mp3"] = SyncRecord("A/X.mp3", 3000, 5_000, 5_000, 1, true, true)
        assertTrue(run() is SyncOutcome.Completed)
        assertEquals(setOf("A/x.mp3"), store.rows.keys)
        assertTrue(store.rows.getValue("A/x.mp3").downloaded)
    }

    @Test
    fun `recovered partials do not push progress past its total`() {
        serve("A/a.mp3", "A/b.mp3")
        store.rows["A/zz.mp3"] = SyncRecord("A/zz.mp3", 1, 1, 1, 1, false, false)
        runBlocking { disk.inner.writePartial("A/a.mp3", 5_000, false) { it.write(bytes(3000)) } }
        val seen = mutableListOf<SyncProgress>()
        run(progress = { seen += it })
        assertTrue(seen.none { it.bytesTotal > 0 && it.bytesDone > it.bytesTotal })
        assertEquals(seen.last().bytesTotal, seen.last().bytesDone)
    }

    private fun syncedInA() {
        serve("A/a.mp3")
        onPhone("A/a.mp3", bytes(3000))
        store.rows["A/old.mp3"] = SyncRecord("A/old.mp3", 1, 1, 1, 1, true, true)
        runBlocking { reviews.keep(listOf("mine.mp3")) }
        log.clear()
    }

    @Test
    fun `the same music folder asks nothing`() {
        syncedInA()
        assertTrue(run() is SyncOutcome.Completed)
    }

    @Test
    fun `another music folder asks like a first sync and keeps the old rows until confirmed`() {
        syncedInA()
        currentRoot = "tree:B"
        val ask = run() as SyncOutcome.NeedsConfirmation
        assertEquals(setOf(ConfirmReason.FIRST_SYNC), ask.reasons)
        assertEquals(0, ask.summary.kept)
        assertEquals(setOf("A/old.mp3"), store.rows.keys)
        assertEquals(setOf("mine.mp3"), runBlocking { reviews.kept() })
        assertEquals("tree:A", syncedRoot)

        assertTrue(run(confirmed()) is SyncOutcome.Completed)
        assertEquals(setOf("A/a.mp3"), store.rows.keys)
        assertEquals(emptySet<String>(), runBlocking { reviews.kept() })
        assertEquals("tree:B", syncedRoot)
        assertTrue(run() is SyncOutcome.Completed)

        currentRoot = "tree:A"
        assertTrue(run() is SyncOutcome.NeedsConfirmation)
    }

    @Test
    fun `records without a synced folder ask, and a first sync sets it`() {
        syncedInA()
        syncedRoot = null
        assertTrue(run() is SyncOutcome.NeedsConfirmation)
        run(confirmed())
        assertEquals("tree:A", syncedRoot)
    }

    @Test
    fun `a partial recovered in another folder records nothing before the confirmation`() {
        serve("A/a.mp3")
        store.rows["A/old.mp3"] = SyncRecord("A/old.mp3", 1, 1, 1, 1, true, true)
        currentRoot = "tree:B"
        runBlocking { disk.inner.writePartial("A/a.mp3", 5_000, false) { it.write(bytes(3000)) } }
        assertTrue(run() is SyncOutcome.NeedsConfirmation)
        assertEquals(setOf("A/old.mp3"), store.rows.keys)
    }

    @Test
    fun `a confirmation given in another folder asks again and nothing is downloaded, recorded or reviewed`() {
        serve("A/a.mp3")
        onPhone("mine.mp3", bytes(10))
        store.rows.clear()
        syncedRoot = null
        val inA = confirmed()
        currentRoot = "tree:B"
        log.clear()

        val ask = run(inA) as SyncOutcome.NeedsConfirmation

        assertEquals(key(), ask.manifestKey)
        assertTrue(server.songCalls.isEmpty())
        assertEquals(setOf("mine.mp3"), files().keys)
        assertTrue(store.rows.isEmpty())
        assertEquals(emptySet<String>(), runBlocking { reviews.pending() })
        assertEquals(null, syncedRoot)
    }

    @Test
    fun `a shrink allowed in another folder is refused again`() {
        serve("A/1.mp3")
        (1..20).forEach { store.rows["Z/$it.mp3"] = SyncRecord("Z/$it.mp3", 1, 1, 1, 1, true, true) }
        syncedRoot = "tree:B"
        val inA = SyncRequest(allowShrinkFor = key())
        currentRoot = "tree:B"

        val stop = run(inA) as SyncOutcome.Stopped

        val reason = stop.reason as StopReason.Refused
        assertEquals(SyncDecision.Refused.Reason.SHRUNK, reason.reason)
        assertEquals(key(), reason.manifestKey)
    }
}
