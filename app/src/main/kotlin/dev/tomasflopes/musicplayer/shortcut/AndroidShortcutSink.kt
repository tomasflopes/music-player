package dev.tomasflopes.musicplayer.shortcut

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import dev.tomasflopes.musicplayer.MainActivity
import dev.tomasflopes.musicplayer.R
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice

class AndroidShortcutSink(
    private val context: Context,
) : ShortcutSink {
    @SuppressLint("ReportShortcutUsage") // reporting use would change what the launcher suggests
    override fun publish(shortcuts: Shortcuts): Boolean {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return false
        val plays = shortcuts.plays.mapIndexed { rank, choice -> info(choice, rank) }
        val sync = if (shortcuts.syncNow) listOf(syncNow(rank = plays.size)) else emptyList()
        val infos = (plays + sync).take(manager.maxShortcutCountPerActivity)
        return manager.setDynamicShortcuts(infos)
    }

    private fun syncNow(rank: Int): ShortcutInfo =
        info("sync-now", "Sync now", R.drawable.ic_shortcut_sync, rank) {
            // Only this not exported alias may start a sync: any app can reach MainActivity.
            component = ComponentName(context, ShortcutIntents.syncAlias(MainActivity::class.java))
            action = ShortcutIntents.ACTION_SYNC_NOW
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
