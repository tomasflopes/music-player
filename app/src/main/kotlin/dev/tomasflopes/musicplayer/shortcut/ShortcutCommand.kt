package dev.tomasflopes.musicplayer.shortcut

import android.content.Intent
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider

sealed interface ShortcutCommand

sealed interface PlayCommand : ShortcutCommand {
    data class StartMix(
        val id: MixId,
    ) : PlayCommand

    data object StartDiscover : PlayCommand

    data object ShuffleAll : PlayCommand
}

data class OpenLibrarySync(
    val sync: Boolean,
) : ShortcutCommand

object ShortcutIntents {
    const val ACTION_MIX = "dev.tomasflopes.musicplayer.action.START_MIX"
    const val ACTION_DISCOVER = "dev.tomasflopes.musicplayer.action.START_DISCOVER"
    const val ACTION_SHUFFLE_ALL = "dev.tomasflopes.musicplayer.action.SHUFFLE_ALL"
    const val ACTION_OPEN_LIBRARY_SYNC = "dev.tomasflopes.musicplayer.action.OPEN_LIBRARY_SYNC"
    const val ACTION_SYNC_NOW = "dev.tomasflopes.musicplayer.action.SYNC_NOW"
    const val EXTRA_MIX_ID = "mix_id"

    fun syncAlias(activity: Class<*>): String = "${activity.`package`?.name}.SyncNowShortcut"

    fun parse(
        action: String?,
        mixId: Long,
        fromSyncAlias: Boolean = false,
    ): ShortcutCommand? =
        when (action) {
            ACTION_MIX -> mixId.takeIf { it > 0 }?.let { PlayCommand.StartMix(MixId(it)) }
            ACTION_DISCOVER -> PlayCommand.StartDiscover
            ACTION_SHUFFLE_ALL -> PlayCommand.ShuffleAll
            ACTION_OPEN_LIBRARY_SYNC -> OpenLibrarySync(sync = false)
            ACTION_SYNC_NOW -> OpenLibrarySync(sync = true).takeIf { fromSyncAlias }
            else -> null
        }

    fun toRun(
        action: String?,
        mixId: Long,
        flags: Int,
        restored: Boolean,
        fromSyncAlias: Boolean = false,
    ): ShortcutCommand? {
        if (restored || flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return parse(action, mixId, fromSyncAlias)
    }
}

internal fun PlayCommand.toChoice(): HelperChoice =
    when (this) {
        is PlayCommand.StartMix -> HelperChoice.OfMix(id, "")
        PlayCommand.StartDiscover -> HelperChoice.OfList(DiscoverProvider.ID, "")
        PlayCommand.ShuffleAll -> HelperChoice.ShuffleAll
    }
