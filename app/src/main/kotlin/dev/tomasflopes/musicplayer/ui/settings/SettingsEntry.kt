package dev.tomasflopes.musicplayer.ui.settings

import androidx.compose.runtime.Composable

enum class SettingsGroup(
    val title: String,
) {
    LIBRARY("Library"),
    ARTISTS("Artists"),
    PLAYBACK("Playback"),
    SOUND_AND_SYNC("Sound and sync"),

    DEBUG("Debug"),
}

internal fun <T> settingsSections(
    builtIn: Map<SettingsGroup, List<T>>,
    entries: List<SettingsEntry>,
    row: (SettingsEntry) -> T,
): List<Pair<SettingsGroup, List<T>>> =
    SettingsGroup.entries.mapNotNull { group ->
        val rows = builtIn[group].orEmpty() + entries.filter { it.group == group }.map(row)
        if (rows.isEmpty()) null else group to rows
    }

interface SettingsEntry {
    val id: String

    val group: SettingsGroup

    val order: Int

    @Composable
    fun Content(onNavigate: (String) -> Unit)
}
