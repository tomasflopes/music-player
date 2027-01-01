package dev.tomasflopes.musicplayer.ui.library.album

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.artistimage.CandidateResult
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverCandidates
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverEditor
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.ui.art.GalleryImageStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AlbumCoverViewModel
    @Inject
    constructor(
        private val candidates: AlbumCoverCandidates,
        private val editor: AlbumCoverEditor,
        private val gallery: GalleryImageStore,
    ) : ViewModel() {
        private val _online = MutableStateFlow<CandidateResult?>(null)
        val online: StateFlow<CandidateResult?> = _online.asStateFlow()
        private var loading: Job? = null

        fun loadOnline(album: Album) {
            clearOnline()
            loading = viewModelScope.launch { _online.value = candidates.find(album.albumArtist, album.title) }
        }

        fun clearOnline() {
            loading?.cancel()
            _online.value = null
        }

        fun useOnline(
            id: AlbumId,
            url: String,
        ) = edit { editor.useOnline(id, url) }

        fun useGallery(
            id: AlbumId,
            picked: Uri,
        ) = edit { gallery.readCover(picked)?.let { editor.useImage(id, it) } }

        fun useNone(id: AlbumId) = edit { editor.useNone(id) }

        fun useAutomatic(id: AlbumId) = edit { editor.useAutomatic(id) }

        private fun edit(block: suspend () -> Unit) {
            viewModelScope.launch { withContext(NonCancellable) { block() } }
        }
    }
