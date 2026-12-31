package dev.tomasflopes.musicplayer.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme

@AndroidEntryPoint
class ConsistencyReportActivity : ComponentActivity() {
    private val viewModel: ConsistencyReportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MusicPlayerTheme { ConsistencyReportScreen(viewModel) } }
    }
}
