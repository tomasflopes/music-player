package dev.tomasflopes.musicplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tomasflopes.musicplayer.shortcut.ShortcutIntents
import dev.tomasflopes.musicplayer.shortcut.ShortcutPublisher
import dev.tomasflopes.musicplayer.shortcut.ShortcutViewModel
import dev.tomasflopes.musicplayer.ui.art.ArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.CoverArtLoader
import dev.tomasflopes.musicplayer.ui.art.CoverTints
import dev.tomasflopes.musicplayer.ui.art.LocalArtistAnswers
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.LocalCoverArtLoader
import dev.tomasflopes.musicplayer.ui.art.LocalCoverTints
import dev.tomasflopes.musicplayer.ui.components.LocalPlayingSong
import dev.tomasflopes.musicplayer.ui.navigation.AppShell
import dev.tomasflopes.musicplayer.ui.settings.sync.LocalLibrarySyncRequest
import dev.tomasflopes.musicplayer.ui.shell.ShellViewModel
import dev.tomasflopes.musicplayer.ui.theme.MusicPlayerTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val shell: ShellViewModel by viewModels()

    private val shortcuts: ShortcutViewModel by viewModels()

    @Inject lateinit var shortcutPublisher: ShortcutPublisher

    @Inject lateinit var coverArtLoader: CoverArtLoader

    @Inject lateinit var coverTints: CoverTints

    @Inject lateinit var artistImageHost: ArtistImageHost

    private var audioRefused by mutableStateOf(false)

    private val audioPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { audioRefused = !it }

    private val picker =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            uri ?: return@registerForActivityResult
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            shell.folderPicked(uri.toString(), DocumentsContract.getTreeDocumentId(uri))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runShortcut(intent, restored = savedInstanceState != null)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        audioPermission.launch(Manifest.permission.READ_MEDIA_AUDIO)
        setContent {
            MusicPlayerTheme {
                val playing = shell.playingSong.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalPlayingSong provides playing,
                    LocalLibrarySyncRequest provides shortcuts.librarySync,
                    LocalCoverArtLoader provides coverArtLoader,
                    LocalCoverTints provides coverTints,
                    LocalArtistImageHost provides artistImageHost,
                    LocalArtistAnswers provides
                        artistImageHost.resolver.changes
                            .collectAsState()
                            .value,
                ) {
                    AppShell(shell, audioRefused, onPickFolder = { picker.launch(null) })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runShortcut(intent, restored = false)
    }

    override fun onStart() {
        super.onStart()
        shortcutPublisher.refresh()
    }

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            audioRefused = false
        }
    }

    private fun runShortcut(
        intent: Intent,
        restored: Boolean,
    ) {
        val mixId = intent.getLongExtra(ShortcutIntents.EXTRA_MIX_ID, 0)
        val fromSyncAlias = intent.component?.className == ShortcutIntents.syncAlias(MainActivity::class.java)
        ShortcutIntents
            .toRun(intent.action, mixId, intent.flags, restored, fromSyncAlias)
            ?.let(shortcuts::run)
    }
}
