package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What one list shows on Home: its name, how many songs it has now (`null` while loading), and its first two. */
data class DynamicListCard(
    val id: String,
    val title: String,
    val songCount: Int?,
    val covers: List<Song>,
)

/**
 * One card per registered [DynamicListProvider], in provider order; a new provider needs no change here. A card is
 * there from the first frame and fills in on its own, except a list that hides while empty
 * ([DynamicListProvider.showWhenEmpty]): its card appears once it has songs.
 */
@HiltViewModel
class DynamicListsViewModel
    @Inject
    constructor(
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
    ) : ViewModel() {
        private val ordered = providers.sortedWith(compareBy({ it.order }, { it.id }))

        val cards: StateFlow<List<DynamicListCard>> =
            ordered
                .map { it.cardsKeepingLast() }
                .combined()
                .stateIn(viewModelScope, WhileSubscribed, ordered.mapNotNull { it.placeholder() })

        /**
         * Every start of the flow (the first, and each return to Home) opens with the last card, so only the first
         * load shows a placeholder and no list holds back the others.
         */
        private fun DynamicListProvider.cardsKeepingLast(): Flow<DynamicListCard?> {
            var last = placeholder()
            return songs()
                .map { songs -> toCard(songs).also { last = it } }
                .onStart { emit(last) }
        }

        private fun DynamicListProvider.placeholder(): DynamicListCard? =
            if (showWhenEmpty) DynamicListCard(id, title, songCount = null, covers = emptyList()) else null

        private fun DynamicListProvider.toCard(songs: List<Song>): DynamicListCard? =
            if (songs.isEmpty() && !showWhenEmpty) null else DynamicListCard(id, title, songs.size, songs.take(COVERS))

        /** `combine` of no flows never emits; no providers must still mean "no cards". */
        private fun List<Flow<DynamicListCard?>>.combined(): Flow<List<DynamicListCard>> =
            if (isEmpty()) flowOf(emptyList()) else combine(this) { cards -> cards.filterNotNull() }

        private companion object {
            const val COVERS = 2
        }
    }
