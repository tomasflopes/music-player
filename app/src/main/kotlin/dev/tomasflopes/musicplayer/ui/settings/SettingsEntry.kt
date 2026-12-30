package dev.tomasflopes.musicplayer.ui.settings

import androidx.compose.runtime.Composable

/** The groups of the Settings screen, in the order they stand in (ADR 0172). */
enum class SettingsGroup(
    val title: String,
) {
    LIBRARY("Library"),
    ARTISTS("Artists"),
    PLAYBACK("Playback"),
    SOUND_AND_SYNC("Sound and sync"),

    /** Debug builds only; last. */
    DEBUG("Debug"),
}

/**
 * The rows of each group, the built-in ones before the registered [entries], which keep the order given. A group
 * without a row is left out.
 */
internal fun <T> settingsSections(
    builtIn: Map<SettingsGroup, List<T>>,
    entries: List<SettingsEntry>,
    row: (SettingsEntry) -> T,
): List<Pair<SettingsGroup, List<T>>> =
    SettingsGroup.entries.mapNotNull { group ->
        val rows = builtIn[group].orEmpty() + entries.filter { it.group == group }.map(row)
        if (rows.isEmpty()) null else group to rows
    }

/**
 * One extra row of the Settings screen, contributed with a Hilt `@IntoSet` binding (ADR 0019). Settings draws the
 * set by [group], then [order], and never names a member; the debug source set adds the link to its screen this way.
 */
interface SettingsEntry {
    /** Unique among entries; keys the row. */
    val id: String

    /** The group whose card holds the row. */
    val group: SettingsGroup

    /** Position below the group's built-in rows; lower comes first, ties are broken by [id]. */
    val order: Int

    /** [onNavigate] opens a route of the app's navigation graph; most entries ignore it. */
    @Composable
    fun Content(onNavigate: (String) -> Unit)
}
