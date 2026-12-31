package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncMessages
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.core.sync.formatBytes
import dev.tomasflopes.musicplayer.debug.writespike.SafTree
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

private const val STOP_MS = 5_000L
private const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** The "Worker" section: what [SyncController] reports, in words. */
data class WorkerUi(
    val tokenSaved: Boolean = false,
    val message: String = "",
    val progress: String = "",
    val lastRun: String = "",
    val canConfirm: Boolean = false,
    val canAllowShrink: Boolean = false,
    val running: Boolean = false,
    val wifiOnly: Boolean = true,
)

data class SyncTestUiState(
    val target: TargetKind = TargetKind.FAKE,
    val serverUrl: String = "",
    val token: String = "",
    val access: String = "",
    val needsGrant: Boolean = false,
    val running: Boolean = false,
    val report: String = "",
)

@HiltViewModel
class SyncTestViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val runner: SyncTestRunner,
        private val files: SyncFiles,
        private val tree: SafTree,
        private val syncSettings: SyncSettingsStore,
        private val syncTokens: SyncTokenStore,
        private val syncController: SyncController,
    ) : ViewModel() {
        private val blocked = MutableStateFlow<String?>(null)

        val worker: StateFlow<WorkerUi> =
            combine(
                syncController.status,
                syncTokens.hasToken,
                blocked,
                syncSettings.settings,
            ) { status, hasToken, note, s ->
                workerUi(status, hasToken, note).copy(wifiOnly = s.wifiOnly)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), WorkerUi())

        private val mutable = MutableStateFlow(SyncTestUiState(report = files.lastRun(), token = files.tokenStatus()))
        val state: StateFlow<SyncTestUiState> = mutable.asStateFlow()
        private var job: Job? = null
        private val target get() = mutable.value.let { Target(it.target, it.serverUrl.trim()) }

        init {
            viewModelScope.launch {
                val saved = syncSettings.settings.first().baseUrl ?: return@launch
                mutable.update { if (it.serverUrl.isEmpty()) it.copy(serverUrl = saved) else it }
            }
        }

        fun choose(kind: TargetKind) = mutable.update { it.copy(target = kind) }

        fun serverUrl(url: String) = mutable.update { it.copy(serverUrl = url) }

        fun refresh() {
            viewModelScope.launch(Dispatchers.IO) {
                val access = runner.writeAccess()
                val grant = tree.grant()
                mutable.update {
                    it.copy(
                        token = files.tokenStatus(),
                        needsGrant = access is WriteAccess.NeedsWriteGrant,
                        access =
                            "Music grant: read ${grant?.isReadPermission == true}, " +
                                "write ${grant?.isWritePermission == true}; $access",
                    )
                }
            }
        }

        /** The picker's answer: keep the read and write grant on the Music folder only. */
        fun treePicked(uri: Uri) {
            if (SafTree.isMusic(uri)) {
                context.contentResolver.takePersistableUriPermission(uri, READ_WRITE)
                record("Music picked, write grant kept")
            } else {
                record("ERROR: picked $uri, not Music: grant not kept")
            }
            refresh()
        }

        fun manifest() = launch { runner.manifest(target) }

        fun download() = launch { runner.download(target) }

        fun resume() = launch { runner.resume(target) }

        fun hold() =
            launch {
                runner.hold(target) { line ->
                    record("$line (pid ${Process.myPid()})")
                }
            }

        fun check() = launch { runner.check(target) }

        fun changed() = launch { runner.changedOnServer(target) }

        fun wrongToken() = launch { runner.wrongToken(target) }

        fun unreachable() = launch { runner.unreachable(target) }

        fun deleteDownloaded() = launch { runner.deleteDownloaded() }

        fun localNetwork() = launch { runner.localNetwork() }

        fun cancel() {
            job?.cancel()
        }

        /** Points sync at the chosen target and turns it on. A pushed token file moves into the encrypted store. */
        fun useForSync() {
            viewModelScope.launch(Dispatchers.IO) {
                val address = runCatching { runner.address(target) }
                if (target.kind == TargetKind.FAKE) {
                    address.getOrNull()?.let { syncTokens.save(it.token) }
                } else {
                    files.token()?.let {
                        syncTokens.save(it)
                        files.deleteToken()
                    }
                }
                syncSettings.setBaseUrl(
                    if (target.kind ==
                        TargetKind.FAKE
                    ) {
                        address.getOrNull()?.baseUrl
                    } else {
                        target.serverUrl
                    },
                )
                // The network rule is left as the owner set it (default Wi-Fi only); the switch below changes it.
                syncSettings.setEnabled(true)
                mutable.update { it.copy(token = files.tokenStatus()) }
            }
        }

        fun syncNow() {
            viewModelScope.launch {
                blocked.value =
                    (syncController.syncNow() as? StartResult.Blocked)?.let { SyncMessages.of(it.report).text }
            }
        }

        fun cancelSync() = syncController.cancel()

        /** The emulator's network can count as metered, so the rule can be switched off here for a run. */
        fun toggleWifiOnly() {
            viewModelScope.launch { syncSettings.setWifiOnly(!syncSettings.settings.first().wifiOnly) }
        }

        private var pendingNow: PendingDecision? = null

        fun confirmPending() {
            (pendingNow as? PendingDecision.Confirm)?.let {
                viewModelScope.launch {
                    syncController.confirm(
                        it.manifestKey,
                    )
                }
            }
        }

        fun allowShrinkPending() {
            (pendingNow as? PendingDecision.AllowShrink)?.let {
                viewModelScope.launch { syncController.allowShrink(it.manifestKey) }
            }
        }

        private fun workerUi(
            status: SyncStatus,
            hasToken: Boolean,
            note: String?,
        ): WorkerUi {
            pendingNow = status.pending
            val p = status.progress
            return WorkerUi(
                tokenSaved = hasToken,
                message = note ?: status.last?.let { SyncMessages.of(it.outcome).text }.orEmpty(),
                progress = p?.let { "${it.done} of ${it.total}, ${formatBytes(it.bytesDone)}" }.orEmpty(),
                lastRun = status.last?.let { DateFormat.getDateTimeInstance().format(Date(it.atMs)) }.orEmpty(),
                canConfirm = status.pending is PendingDecision.Confirm,
                canAllowShrink = status.pending is PendingDecision.AllowShrink,
                running = status.running,
            )
        }

        private fun record(block: String) {
            files.append(block)
            mutable.update { it.copy(report = files.lastRun()) }
        }

        private fun launch(body: suspend () -> String) {
            if (mutable.value.running) return
            mutable.update { it.copy(running = true) }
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
                        mutable.update { it.copy(running = false) }
                        refresh()
                    }
                }
        }
    }
