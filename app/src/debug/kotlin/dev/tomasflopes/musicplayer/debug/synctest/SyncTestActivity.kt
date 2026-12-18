package dev.tomasflopes.musicplayer.debug.synctest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.debug.writespike.musicPicker
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme

@AndroidEntryPoint
class SyncTestActivity : ComponentActivity() {
    private val viewModel: SyncTestViewModel by viewModels()

    private val picker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            result.data?.data?.let(viewModel::treePicked)
            viewModel.refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MusicPlayerTheme { SyncTestScreen(viewModel) { picker.launch(musicPicker()) } } }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}
