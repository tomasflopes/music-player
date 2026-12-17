package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import kotlinx.coroutines.launch

@AndroidEntryPoint
class WriteSpikeActivity : ComponentActivity() {
    private val viewModel: WriteSpikeViewModel by viewModels()

    // shortcut: a request in flight is lost if the activity is recreated; run again.
    private var pending: ConsentBroker.Request? = null
    private var lostAt: Long? = null
    private var lostMs: Long? = null

    private val consent =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            pending?.result?.complete(ConsentResult(it.resultCode == RESULT_OK, lostMs ?: lostAt?.let(::since)))
            pending = null
        }

    private val access =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            result.data?.data?.let(viewModel::treePicked)
            viewModel.refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MusicPlayerTheme { WriteSpikeScreen(viewModel, ::grant) } }
        lifecycleScope.launch {
            // Only the screen in front takes requests: the broker is shared with any older instance in the task.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                for (request in viewModel.consent.requests) {
                    pending = request
                    lostAt = null
                    lostMs = null
                    consent.launch(IntentSenderRequest.Builder(request.sender).build())
                    request.result.await()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (pending == null) return
        if (!hasFocus) {
            lostAt = SystemClock.elapsedRealtime()
        } else {
            lostMs = lostAt?.let(::since) ?: lostMs
        }
    }

    private fun since(start: Long) = SystemClock.elapsedRealtime() - start

    private fun grant(candidate: AccessState.NeedsScreen) {
        val picker = candidate.intent.action == Intent.ACTION_OPEN_DOCUMENT_TREE
        if (picker && viewModel.takeWithoutPrompt()) return
        viewModel.accessScreenShown(candidate.label)
        access.launch(candidate.intent)
    }
}
