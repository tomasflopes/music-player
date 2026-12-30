package dev.tomasflopes.musicplayer.ui.settings

import dev.tomasflopes.musicplayer.fakes.FakeSettingsEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SettingsSectionsTest {
    @Test
    fun `groups stand in order, built-in rows first and entries as given inside them`() {
        val entries =
            listOf(
                FakeSettingsEntry("debug", group = SettingsGroup.DEBUG),
                FakeSettingsEntry("sync", group = SettingsGroup.SOUND_AND_SYNC),
                FakeSettingsEntry("fade", group = SettingsGroup.PLAYBACK),
                FakeSettingsEntry("extend", group = SettingsGroup.PLAYBACK),
                FakeSettingsEntry("extra", group = SettingsGroup.LIBRARY),
            )

        val sections = settingsSections(mapOf(SettingsGroup.LIBRARY to listOf("folder")), entries) { it.id }

        assertEquals(
            listOf(
                SettingsGroup.LIBRARY to listOf("folder", "extra"),
                SettingsGroup.PLAYBACK to listOf("fade", "extend"),
                SettingsGroup.SOUND_AND_SYNC to listOf("sync"),
                SettingsGroup.DEBUG to listOf("debug"),
            ),
            sections,
        )
    }

    @Test
    fun `a group without a row is not shown`() {
        assertEquals(emptyList<Any>(), settingsSections<String>(emptyMap(), emptyList()) { it.id })
    }
}
