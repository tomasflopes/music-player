package dev.tomasflopes.musicplayer.shortcut

import android.content.Intent
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider

sealed interface ShortcutCommand {
    data class StartMix(
        val id: MixId,
    ) : ShortcutCommand

    data object StartDiscover : ShortcutCommand

    data object ShuffleAll : ShortcutCommand
}

object ShortcutIntents {
    const val ACTION_MIX = "dev.tomasflopes.musicplayer.action.START_MIX"
    const val ACTION_DISCOVER = "dev.tomasflopes.musicplayer.action.START_DISCOVER"
    const val ACTION_SHUFFLE_ALL = "dev.tomasflopes.musicplayer.action.SHUFFLE_ALL"
    const val EXTRA_MIX_ID = "mix_id"

    fun parse(
        action: String?,
        mixId: Long,
    ): ShortcutCommand? =
        when (action) {
            ACTION_MIX -> mixId.takeIf { it > 0 }?.let { ShortcutCommand.StartMix(MixId(it)) }
            ACTION_DISCOVER -> ShortcutCommand.StartDiscover
            ACTION_SHUFFLE_ALL -> ShortcutCommand.ShuffleAll
            else -> null
        }

    fun toRun(
        action: String?,
        mixId: Long,
        flags: Int,
        restored: Boolean,
    ): ShortcutCommand? {
        if (restored || flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        return parse(action, mixId)
    }
}

internal fun ShortcutCommand.toChoice(): HelperChoice =
    when (this) {
        is ShortcutCommand.StartMix -> HelperChoice.OfMix(id, "")
        ShortcutCommand.StartDiscover -> HelperChoice.OfList(DiscoverProvider.ID, "")
        ShortcutCommand.ShuffleAll -> HelperChoice.ShuffleAll
    }
