package dev.tomasflopes.musicplayer.debug.labels

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme

/** Opened from Settings in debug builds (ADR 0019, 0148). Its player lives only while it is on screen. */
@AndroidEntryPoint
class LabelActivity : ComponentActivity() {
    private val viewModel: LabelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MusicPlayerTheme { LabelScreen(viewModel) } }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onVisible()
    }

    override fun onStop() {
        viewModel.onHidden()
        super.onStop()
    }
}
