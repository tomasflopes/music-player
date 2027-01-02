package dev.tomasflopes.musicplayer.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.MainActivity
import dev.tomasflopes.musicplayer.core.sync.AddMusicLink
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.shortcut.ShortcutIntents
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val NOT_SET = "Set the Add music page in Library sync first"

@AndroidEntryPoint
class ShareActivity : ComponentActivity() {
    @Inject lateinit var settings: SyncSettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return finish()
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        lifecycleScope.launch {
            val url = AddMusicLink.of(settings.settings.first().addMusicPage, text)
            if (url == null) openSettings() else openInBrowser(this@ShareActivity, url)
            finish()
        }
    }

    private fun openSettings() {
        Toast.makeText(this, NOT_SET, Toast.LENGTH_LONG).show()
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(ShortcutIntents.ACTION_OPEN_LIBRARY_SYNC)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
        )
    }
}
