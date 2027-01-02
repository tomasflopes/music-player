package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.StyleTile
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.styles.StyleMixesViewModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private const val COLUMNS = 2

class StyleMixesSection
    @Inject
    constructor() : HomeSection {
        override val id = "style-mixes"
        override val order = 20

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: StyleMixesViewModel = hiltViewModel()
            val items by viewModel.items.collectAsStateWithLifecycle()
            if (items.isEmpty()) return
            Column {
                SectionHeader("By style", Modifier.padding(top = Spacing.l, bottom = Spacing.xxs))
                Column(
                    Modifier.padding(horizontal = Spacing.s),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    items.chunked(COLUMNS).forEach { pair ->
                        Row(
                            Modifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            pair.forEach { item ->
                                StyleTile(
                                    id = item.day.laneId,
                                    name = item.name,
                                    onClick = { viewModel.start(item.day) },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                            if (pair.size < COLUMNS) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
