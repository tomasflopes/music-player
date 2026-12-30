package dev.tomasflopes.musicplayer.core.sync

import dev.tomasflopes.musicplayer.core.sync.DownloadOutcome.Changed
import kotlin.coroutines.cancellation.CancellationException

/**
 * One sync run (ADR 0128). Nothing is written before the confirmation gate passes. It never deletes a song
 * (ADR 0120): there is no call to [LibraryWriter.delete] here.
 */
@Suppress("LongParameterList", "ReturnCount")
class LibrarySync(
    private val writer: LibraryWriter,
    private val inventory: PhoneInventory,
    private val downloaderFactory: SongDownloaderFactory,
    private val planner: SyncPlanner,
    private val config: SyncConfig,
    private val store: SyncedFileStore,
    private val reviews: ReviewStore,
    private val recentlyAdded: RecentlyAddedDates,
    private val refresh: LibraryRefresh,
    private val staging: ProfileStaging,
    private val meta: SyncMetaStore,
    private val freeSpace: FreeSpace,
    private val musicRoot: CurrentMusicRoot,
    /** The profiler versions this build can import (ADR 0149). */
    private val readableProfiles: Set<Int>,
    private val now: () -> Long,
) {
    suspend fun run(
        source: LibrarySource,
        request: SyncRequest = SyncRequest(),
        onProgress: (SyncProgress) -> Unit = {},
    ): SyncOutcome {
        val access = writer.access()
        if (access !is WriteAccess.Ready) return stopped(StopReason.NoWriteAccess(access))
        val fetched =
            when (val r = source.manifest(null)) {
                is SourceResult.Failed -> return stopped(StopReason.ManifestFailed(r.failure))
                is SourceResult.Ok -> r.value
            }
        if (fetched !is Fetched.Changed) {
            return stopped(StopReason.ManifestFailed(SourceFailure.BadManifest("304 without an ETag")))
        }
        val manifest = fetched.value
        val root = musicRoot.treeUri()
        val key = ConfirmationKey.of(root, fetched.etag ?: "generated:${manifest.generatedAt}")
        return Session(source, request, onProgress, manifest, key, root).execute()
    }

    private fun stopped(
        reason: StopReason,
        tally: RunTally = RunTally(),
    ) = SyncOutcome.Stopped(reason, tally)

    private enum class Kind { DOWNLOAD, REPLACE, RECOVER }

    private inner class Session(
        val source: LibrarySource,
        val request: SyncRequest,
        val onProgress: (SyncProgress) -> Unit,
        val manifest: Manifest,
        val key: String,
        val root: String?,
    ) {
        val downloader = downloaderFactory.create(source)
        val known = HashMap<String, SyncRecord>()
        var tally = RunTally()
        var committed = 0
        var done = 0
        var total = 0
        var bytesDone = 0L
        var bytesTotal = 0L

        /** The records belong to another music folder (ADR 0137): until confirmed they are neither used nor touched. */
        var otherRoot = false

        suspend fun execute(): SyncOutcome =
            try {
                proceed()
            } catch (e: CancellationException) {
                if (committed > 0) refresh.request()
                throw e
            }

        private fun emit(
            phase: SyncPhase,
            path: String? = null,
        ) = onProgress(SyncProgress(phase, done, total, bytesDone, bytesTotal, path))

        private suspend fun proceed(): SyncOutcome {
            store.all().forEach { known[SyncPaths.key(it.path)] = it }
            val synced = meta.syncedRoot()
            otherRoot = root != synced && (synced != null || known.isNotEmpty())
            emit(SyncPhase.RECOVERING)
            recover()?.let { return stop(it) }

            emit(SyncPhase.PLANNING)
            val plan =
                when (val d = decide()) {
                    is SyncDecision.Refused ->
                        return stop(StopReason.Refused(d.reason, d.published, d.lastSynced, key))
                    is SyncDecision.Plan -> d
                }
            val summary =
                PlanSummary(
                    alreadyHere = plan.unchanged.size,
                    toDownload = plan.downloads.size,
                    toReplace = plan.replaces.size,
                    phoneOnly = plan.phoneOnly.size,
                    kept = plan.kept.size,
                    bytesToFetch = plan.bytesToFetch,
                )
            if (plan.needsConfirmation && request.confirmedManifest != key) {
                finishWrites()
                return SyncOutcome.NeedsConfirmation(summary, reasons(plan), key, request.allowShrinkFor == key)
            }
            val available = freeSpace.bytesAvailable()
            val needed = plan.bytesToFetch + config.spareBytes
            if (available < needed) return stop(StopReason.NotEnoughSpace(needed, available))

            bookkeep(plan)
            val lost = downloadAll(plan)
            if (lost != null) return stop(lost)

            var profilesEtag: String? = null
            val profilesChanged = fetchProfiles { profilesEtag = it }
            finishWrites(always = true)
            if (profilesChanged) importProfiles(profilesEtag)
            return SyncOutcome.Completed(summary, tally)
        }

        /** Another music folder's records and kept songs say nothing about this one. */
        private suspend fun decide(): SyncDecision =
            planner.plan(
                SyncInput(
                    manifest = manifest,
                    local = inventory.list(),
                    synced =
                        if (otherRoot) {
                            emptyList()
                        } else {
                            known.values.map { SyncedFile(it.path, it.size, it.modifiedMs) }
                        },
                    kept = if (otherRoot) emptySet() else reviews.kept(),
                    allowShrink = request.allowShrinkFor == key,
                ),
            )

        private fun reasons(plan: SyncDecision.Plan) =
            buildSet {
                if (otherRoot || known.isEmpty()) add(ConfirmReason.FIRST_SYNC)
                if (plan.replaces.size > config.confirmReplacesAbove) add(ConfirmReason.MANY_REPLACES)
            }

        private suspend fun stop(reason: StopReason): SyncOutcome {
            finishWrites()
            return SyncOutcome.Stopped(reason, tally)
        }

        /** Steps 10 and 11: one scan after the last write, then the dates. */
        private suspend fun finishWrites(always: Boolean = false) {
            if (committed > 0) {
                emit(SyncPhase.SCANNING)
                refresh.scanAndWait()
                tally = tally.copy(scanned = true)
            }
            if (always || committed > 0) tally = tally.copy(datesApplied = recentlyAdded.applyFirstSeen())
        }

        private suspend fun recover(): StopReason? {
            val byPath = manifest.files.associateBy { it.path }
            for (step in PartialRecovery.plan(writer.partials(), manifest)) {
                val p = step.partial
                val outcome =
                    when (step) {
                        is RecoveryStep.Discard -> {
                            writer.discardPartial(p.path, p.version)
                            continue
                        }
                        is RecoveryStep.Commit -> downloader.commitExisting(byPath.getValue(p.path))
                        is RecoveryStep.Resume -> downloader.download(byPath.getValue(p.path), step.from)
                    }
                settle(byPath.getValue(p.path), outcome, Kind.RECOVER)?.let { return it }
            }
            return null
        }

        private suspend fun bookkeep(plan: SyncDecision.Plan) {
            if (otherRoot) {
                reviews.forget((reviews.kept() + reviews.pending()).toList())
                store.forget(known.values.map { it.path })
                known.clear()
                otherRoot = false
            }
            reviews.replacePending(plan.phoneOnly.map { it.path }, now())
            reviews.forget(plan.staleKept)
            store.forget(plan.forget)
            plan.forget.forEach { known.remove(SyncPaths.key(it)) }
            val at = now()
            val records =
                plan.unchanged.map { m ->
                    val old = known[SyncPaths.key(m.file.path)]
                    SyncRecord(
                        m.file.path,
                        m.file.size,
                        m.file.modifiedMs,
                        m.file.firstSeenMs,
                        syncedAt = old?.syncedAt ?: at,
                        downloaded = old?.downloaded ?: false,
                        dateApplied = old?.dateApplied ?: false,
                    )
                }
            // A case-only rename on the mini is the same song: drop the old spelling's record (SQLite keys are exact).
            store.forget(respelled(records))
            store.record(records)
            records.forEach { known[SyncPaths.key(it.path)] = it }
            // Last: a crash before this asks again.
            root?.let { meta.setSyncedRoot(it) }
        }

        private suspend fun downloadAll(plan: SyncDecision.Plan): StopReason? {
            total = plan.downloads.size + plan.replaces.size
            bytesTotal = plan.bytesToFetch
            emit(SyncPhase.DOWNLOADING)
            val work = plan.downloads.map { it to Kind.DOWNLOAD } + plan.replaces.map { it.file to Kind.REPLACE }
            for ((file, kind) in work) {
                emit(SyncPhase.DOWNLOADING, file.path)
                val lost = settle(file, downloader.download(file, 0), kind)
                done++
                emit(SyncPhase.DOWNLOADING, file.path)
                if (lost != null) return lost
            }
            return null
        }

        /** Records or tallies one outcome. Returns a stop reason when the server is gone. */
        private suspend fun settle(
            file: ManifestFile,
            outcome: DownloadOutcome,
            kind: Kind,
        ): StopReason? {
            when (outcome) {
                is DownloadOutcome.Done -> {
                    committed++
                    // Recovered partials are not in the plan's bytesToFetch, so they don't count towards it.
                    if (kind != Kind.RECOVER) bytesDone += file.size
                    // Nothing is recorded for a new folder before its confirmation.
                    if (!otherRoot) record(file, kind)
                }
                Changed -> tally = tally.copy(changed = tally.changed + file.path)
                is DownloadOutcome.Refused ->
                    tally = tally.copy(refused = tally.refused + (file.path to outcome.reason))
                is DownloadOutcome.Interrupted -> return StopReason.Lost(SourceFailure.Interrupted("connection lost"))
                is DownloadOutcome.Failed ->
                    when (outcome.failure) {
                        is SourceFailure.Unreachable, SourceFailure.Unauthorized, is SourceFailure.Interrupted ->
                            return StopReason.Lost(outcome.failure)
                        else -> tally = tally.copy(failed = tally.failed + (file.path to outcome.failure))
                    }
            }
            return null
        }

        private suspend fun record(
            file: ManifestFile,
            kind: Kind,
        ) {
            val old = known[SyncPaths.key(file.path)]
            val record =
                SyncRecord(
                    file.path,
                    file.size,
                    file.modifiedMs,
                    file.firstSeenMs,
                    syncedAt = now(),
                    downloaded = if (kind == Kind.DOWNLOAD) true else old?.downloaded ?: (kind == Kind.RECOVER),
                    dateApplied = if (kind == Kind.DOWNLOAD) false else old?.dateApplied ?: false,
                )
            store.forget(respelled(listOf(record)))
            store.record(listOf(record))
            known[SyncPaths.key(file.path)] = record
            tally =
                when (kind) {
                    Kind.DOWNLOAD -> tally.copy(downloaded = tally.downloaded + 1)
                    Kind.REPLACE -> tally.copy(replaced = tally.replaced + 1)
                    Kind.RECOVER -> tally.copy(recovered = tally.recovered + 1)
                }
        }

        /** Paths of existing records that the new [records] replace under another spelling. */
        private fun respelled(records: List<SyncRecord>): List<String> =
            records.mapNotNull { r -> known[SyncPaths.key(r.path)]?.path?.takeIf { it != r.path } }

        /** Saves profiles.jsonl; true when it changed and an import is pending. */
        @Suppress("TooGenericExceptionCaught")
        private suspend fun fetchProfiles(onEtag: (String?) -> Unit): Boolean {
            emit(SyncPhase.PROFILES)
            // Not fetched: the import would refuse it, and without a kept ETag it would be fetched every run.
            if (manifest.profilerVersion !in readableProfiles) {
                tally = tally.copy(profiles = ProfilesResult.Unreadable(manifest.profilerVersion))
                return false
            }
            val result =
                try {
                    source.profiles(meta.profilesEtag()) { staging.save(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    tally = tally.copy(profiles = ProfilesResult.Failed(e.message ?: e.javaClass.simpleName))
                    return false
                }
            return when (result) {
                is SourceResult.Failed -> {
                    tally = tally.copy(profiles = ProfilesResult.Failed(result.failure.toString()))
                    false
                }
                is SourceResult.Ok ->
                    (result.value as? Fetched.Changed)?.let {
                        onEtag(it.etag)
                        true
                    } ?: false
            }
        }

        @Suppress("TooGenericExceptionCaught")
        private suspend fun importProfiles(etag: String?) {
            emit(SyncPhase.IMPORTING)
            tally =
                try {
                    val count = staging.importSaved()
                    meta.setProfilesEtag(etag)
                    tally.copy(profiles = ProfilesResult.Imported(count))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    tally.copy(profiles = ProfilesResult.Failed(e.message ?: e.javaClass.simpleName))
                }
        }
    }
}
