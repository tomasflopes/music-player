package dev.tomasflopes.musicplayer.debug.synctest

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.debug.writespike.SafTree
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val DEFAULT_MINI = "https://macminis-mac-mini.tail215567.ts.net:8443"
private const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

data class SyncTestUiState(
    val target: TargetKind = TargetKind.FAKE,
    val miniUrl: String = DEFAULT_MINI,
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
    ) : ViewModel() {
        private val mutable = MutableStateFlow(SyncTestUiState(report = files.lastRun(), token = files.tokenStatus()))
        val state: StateFlow<SyncTestUiState> = mutable.asStateFlow()
        private var job: Job? = null
        private val target get() = mutable.value.let { Target(it.target, it.miniUrl.trim()) }

        fun choose(kind: TargetKind) = mutable.update { it.copy(target = kind) }

        fun miniUrl(url: String) = mutable.update { it.copy(miniUrl = url) }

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
