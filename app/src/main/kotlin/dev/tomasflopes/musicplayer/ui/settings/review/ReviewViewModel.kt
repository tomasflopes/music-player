package dev.tomasflopes.musicplayer.ui.settings.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.PhoneOnlyReview
import dev.tomasflopes.musicplayer.core.sync.ReviewStore
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class Local(
    val access: WriteAccess? = null,
    /** Until known, nothing is listed. */
    val otherFolder: Boolean = true,
    val deleting: Boolean = false,
    val dialog: ReviewDialog? = null,
    val notice: String? = null,
)

/** The review list (ADR 0138). Leaving the screen cancels a delete between two songs. */
@HiltViewModel
class ReviewViewModel
    @Inject
    constructor(
        private val review: PhoneOnlyReview,
        store: ReviewStore,
        songs: SongReader,
        library: SettingsRepository,
        sync: SyncController,
        private val writer: LibraryWriter,
        private val playback: PlaybackController,
    ) : ViewModel() {
        private val local = MutableStateFlow(Local())

        /** Null until the list is read. */
        val state: StateFlow<ReviewUiState?> =
            combine(
                store.observe(),
                songs.observeSongs(),
                library.musicRoot,
                sync.status.map { it.running }.distinctUntilChanged(),
                local,
            ) { items, all, root, running, here ->
                val listed = if (here.otherFolder) emptyList() else items
                reviewUi(listed, all, root?.relativePath, running, here.access, here.deleting)
                    .copy(dialog = here.dialog, notice = here.notice)
            }.stateIn(viewModelScope, WhileSubscribed, null)

        init {
            // A finished run may have made the list belong to the folder picked now.
            viewModelScope.launch {
                sync.status
                    .map { it.running }
                    .distinctUntilChanged()
                    .collect { checkAccess() }
            }
        }

        fun checkAccess() {
            viewModelScope.launch {
                val access = writer.access()
                val other = review.listIsForAnotherFolder()
                local.update { it.copy(access = access, otherFolder = other) }
            }
        }

        fun keep(paths: Collection<String>) = change { review.keep(paths.toList()) }

        fun reviewAgain(path: String) = change { review.reopen(listOf(path)) }

        fun askKeepAll() {
            val ui = state.value?.takeIf { it.canAct && it.pending.isNotEmpty() } ?: return
            ask(keepAllDialog(ui.pending.size, ui.pending.map { it.path }))
        }

        fun askDelete(paths: Collection<String>) {
            val ui = state.value?.takeIf { it.canDelete } ?: return
            val rows = ui.pending.filter { it.path in paths }
            if (rows.isNotEmpty()) ask(deleteDialog(rows))
        }

        fun dismiss() = local.update { it.copy(dialog = null) }

        fun confirm() {
            val dialog = local.value.dialog ?: return
            dismiss()
            if (dialog.delete) delete(dialog.paths) else keep(dialog.paths)
        }

        fun play(path: String) {
            val ui = state.value ?: return
            val section = if (ui.pending.any { it.path == path }) ui.pending else ui.kept
            val listed = section.filter { it.song != null }
            val index = listed.indexOfFirst { it.path == path }
            if (index < 0) return
            val refs = listed.mapNotNull { it.song?.ref }
            playback.play(PlayRequest(refs, index, shuffle = false, PlaySource.SONGS, picked = true))
        }

        private fun ask(dialog: ReviewDialog) = local.update { it.copy(dialog = dialog, notice = null) }

        private fun change(action: suspend () -> Unit) {
            if (state.value?.canAct != true) return
            local.update { it.copy(notice = null) }
            viewModelScope.launch { action() }
        }

        private fun delete(paths: List<String>) {
            if (local.value.deleting) return
            local.update { it.copy(deleting = true, notice = null) }
            viewModelScope.launch {
                try {
                    val notice = deletedNotice(review.delete(paths))
                    local.update { it.copy(notice = notice) }
                } finally {
                    local.update { it.copy(deleting = false) }
                }
            }
        }
    }
