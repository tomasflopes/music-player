package dev.tomasflopes.musicplayer.ui.settings.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

private const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
private const val TAILSCALE = "com.tailscale.ipn"

/** Keeps read and write access to a picked folder (ADR 0121). */
fun interface WriteGrant {
    /** False when Android holds no grant on [treeUri] to keep. */
    fun take(treeUri: String): Boolean
}

fun interface TailscaleLauncher {
    /** False when Tailscale is not installed. */
    fun open(): Boolean
}

class ContentResolverWriteGrant
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : WriteGrant {
        override fun take(treeUri: String): Boolean =
            try {
                context.contentResolver.takePersistableUriPermission(Uri.parse(treeUri), READ_WRITE)
                true
            } catch (ignored: SecurityException) {
                false
            }
    }

class IntentTailscaleLauncher
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : TailscaleLauncher {
        override fun open(): Boolean {
            val intent = context.packageManager.getLaunchIntentForPackage(TAILSCALE) ?: return false
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class PhoneActionsModule {
    @Binds
    abstract fun writeGrant(grant: ContentResolverWriteGrant): WriteGrant

    @Binds
    abstract fun tailscale(launcher: IntentTailscaleLauncher): TailscaleLauncher
}
