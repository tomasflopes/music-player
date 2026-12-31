package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import dev.tomasflopes.musicplayer.core.model.config.LibraryConfig
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DaysWindowEditor(
    private val settings: SettingsRepository,
    private val config: LibraryConfig,
    private val scope: CoroutineScope,
) {
    private val rejected = MutableStateFlow<DaysError?>(null)

    val error: StateFlow<DaysError?> = rejected

    fun applyDays(days: Int): Boolean {
        if (days !in config.recentlyAddedDaysRange) {
            rejected.value = DaysError.OUT_OF_RANGE
            return false
        }
        rejected.value = null
        scope.launch { settings.setRecentlyAddedDays(days) }
        return true
    }

    fun applyText(text: String): Boolean {
        val days = text.trim().toIntOrNull()
        if (days == null) {
            rejected.value = DaysError.NOT_A_NUMBER
            return false
        }
        return applyDays(days)
    }

    fun clearError() {
        rejected.value = null
    }

    fun window(
        days: Int,
        error: DaysError?,
    ) = DaysWindow(days, config.recentlyAddedQuickOptions, config.recentlyAddedDaysRange, error)
}
