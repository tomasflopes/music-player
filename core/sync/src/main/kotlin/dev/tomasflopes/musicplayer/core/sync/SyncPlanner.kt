package dev.tomasflopes.musicplayer.core.sync

import dev.tomasflopes.musicplayer.core.sync.SyncDecision.Plan
import dev.tomasflopes.musicplayer.core.sync.SyncDecision.Refused
import java.text.Normalizer
import java.util.Locale

/** Compares the published list with the phone and says what a sync should do. */
class SyncPlanner(
    private val config: SyncConfig = SyncConfig(),
) {
    fun plan(input: SyncInput): SyncDecision = refusal(input) ?: compare(input)

    private fun refusal(input: SyncInput): Refused? {
        val files = input.manifest.files
        // Long: the products can pass Int.MAX_VALUE.
        val shrunk = files.size * 100L < config.minKeptPercent.toLong() * input.synced.size
        val reason =
            when {
                files.isEmpty() -> Refused.Reason.EMPTY_MANIFEST
                shrunk && !input.allowShrink -> Refused.Reason.SHRUNK
                files.distinctBy { fold(it.path) }.size < files.size -> Refused.Reason.PATHS_COLLIDE
                else -> return null
            }
        return Refused(reason, files.size, input.synced.size)
    }

    private fun compare(input: SyncInput): Plan {
        val files = input.manifest.files.sortedBy { it.path }
        val paths = files.map { it.path }
        val local = input.local.associateBy { it.path }
        val synced = input.synced.associateBy { it.path }
        val onPhone = match(paths, local.keys)
        val recorded = match(paths, synced.keys)

        val downloads = mutableListOf<ManifestFile>()
        val replaces = mutableListOf<MatchedFile>()
        val unchanged = mutableListOf<MatchedFile>()
        for (file in files) {
            val localPath = onPhone[file.path]
            if (localPath == null) {
                downloads += file
                continue
            }
            val last = recorded[file.path]?.let(synced::getValue)
            val changed =
                local.getValue(localPath).size != file.size || (last != null && last.modifiedMs != file.modifiedMs)
            (if (changed) replaces else unchanged) += MatchedFile(file, localPath)
        }

        val extra = (local.keys - onPhone.values.toSet()).sorted()
        val keptAs = match(extra, input.kept)
        val (kept, phoneOnly) = extra.partition { it in keptAs }

        return Plan(
            downloads = downloads,
            replaces = replaces,
            phoneOnly = phoneOnly.map(local::getValue),
            kept = kept.map(local::getValue),
            unchanged = unchanged,
            forget = (synced.keys - recorded.values.toSet()).sorted(),
            staleKept = (input.kept - keptAs.values.toSet()).sorted(),
            bytesToFetch = downloads.sumOf { it.size } + replaces.sumOf { it.file.size },
            needsConfirmation = input.synced.isEmpty() || replaces.size > config.confirmReplacesAbove,
        )
    }

    /**
     * Pairs each wanted path with at most one candidate, and each candidate with at most one wanted path. All exact
     * (NFC) matches are taken first, then matches ignoring case, because phone storage ignores case.
     */
    private fun match(
        wanted: List<String>,
        candidates: Collection<String>,
    ): Map<String, String> {
        val matches = HashMap<String, String>()
        val free = candidates.sorted().toMutableList()
        for (key in listOf(::nfc, ::fold)) {
            val byKey = free.groupByTo(HashMap(), key)
            for (path in wanted) {
                if (path in matches) continue
                byKey[key(path)]?.removeFirstOrNull()?.let { matches[path] = it }
            }
            free.retainAll(byKey.values.flatten().toSet())
        }
        return matches
    }

    private fun nfc(path: String) = Normalizer.normalize(path, Normalizer.Form.NFC)

    private fun fold(path: String) = nfc(path).lowercase(Locale.ROOT)
}
