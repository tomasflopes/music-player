package dev.tomasflopes.musicplayer.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.components.SettingsCard
import dev.tomasflopes.musicplayer.ui.components.SettingsDivider
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DaysWindowSheet
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.daysLabel
import dev.tomasflopes.musicplayer.ui.home.isRunning

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onPickFolder: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scan by viewModel.scan.collectAsStateWithLifecycle()
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var photosOpen by rememberSaveable { mutableStateOf(false) }
    var coversOpen by rememberSaveable { mutableStateOf(false) }

    val rows =
        settingsSections(
            builtIn =
                mapOf(
                    SettingsGroup.LIBRARY to
                        libraryRows(state, scan, onPickFolder, viewModel::onRescan) { pickerOpen = true },
                    SettingsGroup.ARTISTS to artistRows(state, { photosOpen = true }) { coversOpen = true },
                ),
            entries = viewModel.entries,
        ) { entry -> { key(entry.id) { entry.Content(onNavigate) } } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackTitleRow(onBack, title = "Settings")
        rows.forEach { (group, groupRows) ->
            key(group) {
                SettingsCard(group.title) {
                    groupRows.forEachIndexed { index, row ->
                        if (index > 0) SettingsDivider()
                        row()
                    }
                }
            }
        }
    }

    if (photosOpen) {
        OnlineModeSheet(
            title = ARTIST_PHOTOS_TITLE,
            explanation = "Looks up each artist's photo by name on Deezer. Nothing else is sent.",
            selected = state.artistPhotos,
            onSelect = viewModel::onArtistPhotoMode,
            onDismiss = { photosOpen = false },
        )
    }

    if (coversOpen) {
        OnlineModeSheet(
            title = ALBUM_COVERS_TITLE,
            explanation = "Looks up missing covers by artist and album title on Deezer. Nothing else is sent.",
            selected = state.albumCovers,
            onSelect = viewModel::onAlbumCoverMode,
            onDismiss = { coversOpen = false },
        )
    }

    if (pickerOpen) {
        DaysWindowSheet(
            window = state.recentlyAdded,
            onQuickOption = viewModel::onQuickDays,
            onCustom = viewModel::onCustomDays,
            onDismiss = {
                pickerOpen = false
                viewModel.onPickerDismissed()
            },
        )
    }
}

private fun libraryRows(
    state: SettingsUiState,
    scan: ScanProgress,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onPickWindow: () -> Unit,
): List<@Composable () -> Unit> =
    listOf(
        { SettingRow("Music folder", state.musicFolder ?: "Not set", onPickFolder) },
        {
            SettingRow("Rescan library", rescanSummary(scan), onRescan, enabled = !scan.isRunning(), opens = false)
        },
        { SettingRow("Recently added window", daysLabel(state.recentlyAdded.days), onPickWindow) },
    )

private fun artistRows(
    state: SettingsUiState,
    onPickPhotos: () -> Unit,
    onPickCovers: () -> Unit,
): List<@Composable () -> Unit> =
    listOf(
        { SettingRow(ARTIST_PHOTOS_TITLE, onlineModeLabel(state.artistPhotos), onPickPhotos) },
        {
            SettingRow(
                ALBUM_COVERS_TITLE,
                onlineModeLabel(state.albumCovers),
                onPickCovers,
                note = state.albumCoverStatus,
            )
        },
    )
