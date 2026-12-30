package dev.tomasflopes.musicplayer.debug.labels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

/** The time of day in milliseconds. */
fun interface LabelClock {
    fun now(): Long
}

/** What the screen shows. It never holds a title, an artist or a cover: a name must not steer a score. */
sealed interface LabelUiState {
    data object Loading : LabelUiState

    data class TooFewSongs(
        val profiled: Int,
    ) : LabelUiState

    data object BrokenFile : LabelUiState

    data class Item(
        /** Counts from 1. */
        val number: Int,
        val total: Int,
        val energy: Int?,
        val mood: Int?,
    ) : LabelUiState {
        val canGoOn: Boolean get() = energy != null && mood != null
    }

    data class Done(
        val rated: Int,
        val skipped: Int,
    ) : LabelUiState
}

/**
 * Debug-only (ADR 0148): the owner rates energy and mood of songs from all over the sound space. Every answer is
 * saved at once, so leaving or a killed process goes on at the same item.
 */
@HiltViewModel
class LabelViewModel
    @Inject
    constructor(
        private val source: SessionSource,
        private val store: LabelStore,
        private val player: ClipPlayer,
        private val clock: LabelClock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow<LabelUiState>(LabelUiState.Loading)
        val state: StateFlow<LabelUiState> = mutableState.asStateFlow()

        private val mutableMessage = MutableStateFlow("")
        val message: StateFlow<String> = mutableMessage.asStateFlow()

        private var session: LabelSession? = null
        private var locations: Map<Long, String> = emptyMap()
        private var visible = false

        /** An item came up while the screen was not yet visible. */
        private var playWhenVisible = false

        init {
            viewModelScope.launch {
                when (val stored = store.load()) {
                    Stored.Missing -> create()
                    Stored.Broken -> mutableState.value = LabelUiState.BrokenFile
                    is Stored.Session -> open(stored.session)
                }
            }
        }

        fun onVisible() {
            visible = true
            if (playWhenVisible) onPlayAgain()
        }

        fun onHidden() {
            visible = false
            player.release()
        }

        fun onEnergy(value: Int) = change { it.rateEnergy(value, clock.now()) }

        fun onMood(value: Int) = change { it.rateMood(value, clock.now()) }

        fun onNext() = change { it.next() }

        fun onSkip() = change { it.skip(clock.now()) }

        fun onBack() = change { it.back() }

        fun onPlayAgain() {
            val item = session?.current ?: return
            if (!visible) {
                playWhenVisible = true
                return
            }
            playWhenVisible = false
            mutableMessage.value = ""
            val uri = locations[item.songId]
            if (uri == null) {
                player.release()
                mutableMessage.value = CANNOT_PLAY
            } else {
                player.play(uri, item.clipStartMs) { mutableMessage.value = CANNOT_PLAY }
            }
        }

        /** The caller has asked the owner first. The old file is kept under another name. */
        fun onStartOver() {
            player.release()
            session = null
            mutableState.value = LabelUiState.Loading
            mutableMessage.value = ""
            viewModelScope.launch {
                try {
                    store.archive(clock.now())
                    create()
                } catch (e: IOException) {
                    mutableState.value = LabelUiState.BrokenFile
                    mutableMessage.value = "Could not start over: ${e.javaClass.simpleName}"
                }
            }
        }

        /** Writes the JSON Lines file to what [open] gives. */
        fun onExport(open: () -> OutputStream?) {
            val text = LabelJson.export(session ?: return)
            viewModelScope.launch {
                mutableMessage.value =
                    try {
                        withContext(Dispatchers.IO) {
                            val out = open() ?: throw IOException("No stream")
                            out.use { it.write(text.toByteArray()) }
                        }
                        "Exported"
                    } catch (e: IOException) {
                        "Export failed: ${e.javaClass.simpleName}"
                    }
            }
        }

        override fun onCleared() = player.release()

        private suspend fun create() {
            val now = clock.now()
            when (val made = source.create(seed = now, now = now)) {
                is NewSession.TooFewSongs -> mutableState.value = LabelUiState.TooFewSongs(made.profiled)
                is NewSession.Created -> {
                    save(made.session)
                    open(made.session)
                }
            }
        }

        private suspend fun open(opened: LabelSession) {
            locations = source.locations()
            session = opened
            show(opened)
            onPlayAgain()
        }

        private fun change(change: (LabelSession) -> LabelSession) {
            val old = session ?: return
            val new = change(old)
            if (new == old) return
            session = new
            save(new)
            show(new)
            if (new.cursor != old.cursor) {
                if (new.current == null) player.release() else onPlayAgain()
            }
        }

        private fun save(session: LabelSession) {
            try {
                store.save(session)
            } catch (e: IOException) {
                mutableMessage.value = "Not saved: ${e.javaClass.simpleName}"
            }
        }

        private fun show(session: LabelSession) {
            val item = session.current
            mutableState.value =
                if (item == null) {
                    LabelUiState.Done(session.items.count { it.rated }, session.items.count { it.skipped })
                } else {
                    LabelUiState.Item(session.cursor + 1, session.items.size, item.energy, item.mood)
                }
        }

        private companion object {
            const val CANNOT_PLAY = "This one cannot be played. Skip it."
        }
    }
