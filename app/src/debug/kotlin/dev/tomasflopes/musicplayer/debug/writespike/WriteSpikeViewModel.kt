package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Process
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val BACKGROUND_DELAY_SECONDS = 20L
private const val FILLERS = 1100
private const val WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or WRITE

data class WriteSpikeUiState(
    val access: String = "",
    val candidates: List<String> = emptyList(),
    val chosen: String = "",
    /** The button label when the chosen candidate still needs a screen. */
    val needs: String = "",
    val canProbe: Boolean = false,
    val canStop: Boolean = false,
    val running: Boolean = false,
    val progress: String = "",
    val report: String = "",
)

@HiltViewModel
class WriteSpikeViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        candidates: Set<@JvmSuppressWildcards WriteCandidate>,
        private val runners: SpikeRunnerFactory,
        private val probe: DbLibraryProbe,
        private val listings: ListingCompare,
        private val contract: WriterContractRunner,
        private val filler: SafFiller,
        private val tree: SafTree,
        private val disk: SafSpikeDisk,
        private val rows: MediaRows,
        private val reports: ReportStore,
        val consent: ConsentBroker,
    ) : ViewModel() {
        private val all = candidates.sortedBy { it.id }
        private val mutableState =
            MutableStateFlow(
                WriteSpikeUiState(candidates = all.map { it.id }, chosen = all.first().id, report = reports.read()),
            )
        val state: StateFlow<WriteSpikeUiState> = mutableState.asStateFlow()
        private var job: Job? = null
        private val prefs = context.getSharedPreferences("write-spike", Context.MODE_PRIVATE)

        private val chosen get() = all.first { it.id == mutableState.value.chosen }

        fun choose(id: String) {
            mutableState.update { it.copy(chosen = id) }
            refresh()
        }

        fun needed(): AccessState.NeedsScreen? = chosen.access() as? AccessState.NeedsScreen

        fun refresh() {
            val access =
                "Music grant: read ${tree.grant()?.isReadPermission == true}, " +
                    "write ${tree.grant()?.isWritePermission == true}\n" +
                    all.joinToString("\n") { "${it.id}: ${describe(it.access())}" }
            val needs = (chosen.access() as? AccessState.NeedsScreen)?.label.orEmpty()
            mutableState.update {
                it.copy(
                    access = access,
                    needs = needs,
                    canProbe = chosen is RenameProbe,
                    canStop = chosen is StoppableCandidate,
                )
            }
        }

        private fun describe(state: AccessState) =
            when (state) {
                AccessState.Ready -> "ready"
                is AccessState.NeedsScreen -> "needs ${state.label}"
                is AccessState.Blocked -> "blocked, ${state.reason}"
            }

        fun names() = launch { runners.create(::progress).names(chosen) }

        fun replaceBulk() = launch { runners.create(::progress).replaceBulk(chosen) }

        fun deleteBulk() = launch { runners.create(::progress).deleteBulk(chosen) }

        fun history() = launch { runners.create(::progress).history(chosen, probe) }

        fun sameSize() = launch { runners.create(::progress).sameSize(chosen, probe) }

        /** The record for the check is on disk before the screen says to kill. */
        fun holdInside() =
            launch {
                val candidate = chosen
                runners.create(::progress).holdInside(candidate, probe) { held ->
                    prefs.edit(commit = true) { putString(candidate.id, held.toString()) }
                    record("${candidate.id}: holding inside a replace, kill pid ${Process.myPid()}; $held")
                    progress("holding: kill pid ${Process.myPid()}")
                }
            }

        fun afterKill() =
            launch {
                val held = prefs.getString(chosen.id, null) ?: return@launch "${chosen.id}: nothing was held"
                runners.create(::progress).afterKill(chosen, probe, Held.parse(held))
            }

        fun broken() = launch { runners.create(::progress).broken(chosen) }

        fun renameProbe() = launch { runners.create(::progress).renameProbe(chosen) }

        fun background() =
            launch {
                val candidate = chosen
                val text = runners.create(::progress).consentForBackground(candidate)
                if ("consent given" !in text) return@launch text
                val work =
                    OneTimeWorkRequestBuilder<SpikeReplaceWorker>()
                        .setInitialDelay(BACKGROUND_DELAY_SECONDS, TimeUnit.SECONDS)
                        .setInputData(workDataOf(SpikeReplaceWorker.CANDIDATE to candidate.id))
                        .build()
                WorkManager
                    .getInstance(context)
                    .enqueueUniqueWork(SpikeReplaceWorker.UNIQUE_NAME, ExistingWorkPolicy.REPLACE, work)
                "${text}replaces start in $BACKGROUND_DELAY_SECONDS s: press Home now"
            }

        fun writerContract() = launch { contract.run(::progress) }

        /** 100 replaces (and for `library-writer` 100 adds) for the writer and for `saf`, in bulk/ with 100 files and again with 1,200. */
        fun largeFolder() =
            launch {
                val out = StringBuilder("## large folder\n")
                val first = disk.files().filter { it.startsWith("bulk/") && it.endsWith(".mp3") }.minOrNull()
                if (first != null) {
                    val shouted = "Music/${SpikeFolder.NAME.uppercase()}/${first.uppercase()}"
                    val name = tree.uri(shouted).let { if (tree.exists(it)) tree.displayName(it) else null }
                    out.appendLine("id in another case ($shouted): ${name?.let { "found, name '$it'" } ?: "not found"}")
                }
                val both = all.filter { it.id == "library-writer" || it.id == "saf" }

                suspend fun round(label: String) {
                    both.forEach { out.appendLine("### $label\n${runners.create(::progress).replaceBulk(it)}") }
                    both.filter { it.id == "library-writer" }.forEach {
                        out.appendLine("### $label, 100 adds\n${runners.create(::progress).addBulk(it)}")
                    }
                }
                round("100 files in bulk/")
                progress("adding 1,100 files")
                val added = filler.fill("${SpikeFolder.PATH}/bulk", FILLERS)
                out.appendLine("added $added filler files")
                round("1,200 files in bulk/")
                out.toString()
            }

        fun compareListings() = launch { listings.run(::progress) }

        fun cancel() {
            job?.cancel()
        }

        /** MediaStore learns the pushed files, for this folder only; then who owns each. */
        fun scan() =
            launch {
                val folder = File(Environment.getExternalStorageDirectory(), SpikeFolder.PATH)
                context.scan(folder.path)
                val byPath = rows.all().associateBy { it.path }
                val files = disk.files().sorted()
                val owners = files.groupBy { byPath[it]?.let { row -> "owner ${row.owner}" } ?: "no MediaStore row" }
                "## scan: ${files.size} files\n" +
                    owners.entries.joinToString("\n") { (owner, paths) ->
                        "$owner: ${paths.size}" + if (paths.size > 10) "" else " ${paths.joinToString()}"
                    }
            }

        /** True when the write flag could be taken on the grant the app already has, without a picker. */
        fun takeWithoutPrompt(): Boolean {
            val uri = tree.grant()?.uri ?: return false
            val taken =
                try {
                    context.contentResolver.takePersistableUriPermission(uri, READ_WRITE)
                    true
                } catch (ignored: SecurityException) {
                    false
                }
            record("saf: write flag on the existing grant without a prompt: $taken")
            refresh()
            return taken
        }

        fun treePicked(uri: Uri) {
            if (SafTree.isMusic(uri)) {
                context.contentResolver.takePersistableUriPermission(uri, READ_WRITE)
                record("saf: Music picked, write grant kept")
            } else {
                record("saf: ERROR, picked $uri, not Music: grant not kept")
            }
            refresh()
        }

        fun dropWrite() {
            tree.grant()?.takeIf { it.isWritePermission }?.let {
                context.contentResolver.releasePersistableUriPermission(it.uri, WRITE)
            }
            refresh()
        }

        fun accessScreenShown(label: String) = record("access screen (once ever) for ${chosen.id}: $label")

        private fun record(line: String) {
            reports.append(line)
            mutableState.update { it.copy(report = reports.read()) }
        }

        private fun progress(text: String) = mutableState.update { it.copy(progress = text) }

        private fun launch(body: suspend () -> String) {
            if (mutableState.value.running) return
            mutableState.update { it.copy(running = true, progress = "") }
            job =
                viewModelScope.launch(Dispatchers.Default) {
                    try {
                        record(body())
                    } catch (e: CancellationException) {
                        record("cancelled")
                        throw e
                    } catch (
                        @Suppress("TooGenericExceptionCaught") e: Exception,
                    ) {
                        record("stopped: ${e.javaClass.name}: ${e.message}")
                    } finally {
                        mutableState.update { it.copy(running = false, progress = "") }
                        refresh()
                    }
                }
        }
    }
