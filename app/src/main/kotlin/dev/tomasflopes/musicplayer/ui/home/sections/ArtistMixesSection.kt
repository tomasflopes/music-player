package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.artistmix.ArtistMixCard
import dev.tomasflopes.musicplayer.ui.artistmix.ArtistMixesViewModel
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistRoute
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

class ArtistMixesSection
    @Inject
    constructor() : HomeSection {
        override val id = "artist-mixes"
        override val order = 17

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: ArtistMixesViewModel = hiltViewModel()
            val items by viewModel.items.collectAsStateWithLifecycle()
            if (items.isEmpty()) return
            Column {
                SectionHeader("Artist mixes", Modifier.padding(top = Spacing.l, bottom = Spacing.xxs))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    items(items, key = { it.artistId.value }) { item ->
                        ArtistMixCard(
                            item,
                            onPlay = { viewModel.start(item.artistId) },
                            onOpenArtist = { onNavigate(ArtistRoute.create(item.artistId)) },
                        )
                    }
                }
            }
        }
    }
