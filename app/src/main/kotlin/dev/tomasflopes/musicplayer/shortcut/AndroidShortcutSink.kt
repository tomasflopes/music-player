package dev.tomasflopes.musicplayer.shortcut

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import dev.tomasflopes.musicplayer.MainActivity
import dev.tomasflopes.musicplayer.R
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice

/** The shortcuts as dynamic shortcuts of the platform's [ShortcutManager], first choice first. */
class AndroidShortcutSink(
    private val context: Context,
) : ShortcutSink {
    override fun publish(shortcuts: List<HelperChoice>): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        val infos =
            shortcuts
                .take(manager.maxShortcutCountPerActivity)
                .mapIndexed { rank, choice -> info(choice, rank) }
        return manager.setDynamicShortcuts(infos)
    }

    private fun info(
        choice: HelperChoice,
        rank: Int,
    ): ShortcutInfo =
        when (choice) {
            is HelperChoice.OfMix ->
                info("mix-${choice.id.value}", choice.name, R.drawable.ic_shortcut_mix, rank) {
                    action = ShortcutIntents.ACTION_MIX
                    putExtra(ShortcutIntents.EXTRA_MIX_ID, choice.id.value)
                }
            is HelperChoice.OfList ->
                info("list-${choice.listId}", choice.title, R.drawable.ic_shortcut_discover, rank) {
                    action = ShortcutIntents.ACTION_DISCOVER
                }
            HelperChoice.ShuffleAll ->
                info("shuffle-all", "Shuffle all", R.drawable.ic_shortcut_shuffle, rank) {
                    action = ShortcutIntents.ACTION_SHUFFLE_ALL
                }
        }

    private fun info(
        id: String,
        label: String,
        icon: Int,
        rank: Int,
        request: Intent.() -> Unit,
    ): ShortcutInfo {
        // An open app takes the tap in the activity it has, so it stays on the screen it was on.
        val intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply(request)
        return ShortcutInfo
            .Builder(context, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(Icon.createWithResource(context, icon))
            .setIntent(intent)
            .setRank(rank)
            .build()
    }
}
