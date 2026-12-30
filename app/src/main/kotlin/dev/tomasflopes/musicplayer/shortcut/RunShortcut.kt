package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.radio.ShortMessages

/** Starts what a shortcut asks for, as Home does; a shortcut to a deleted mix only says so. */
class RunShortcut(
    private val mixes: MixReader,
    private val start: suspend (HelperChoice) -> Unit,
    private val messages: ShortMessages,
) {
    suspend operator fun invoke(command: ShortcutCommand) {
        if (command is ShortcutCommand.StartMix && mixes.mix(command.id) == null) {
            messages.show(MIX_GONE)
        } else {
            start(command.toChoice())
        }
    }

    companion object {
        const val MIX_GONE = "That mix was deleted"
    }
}
