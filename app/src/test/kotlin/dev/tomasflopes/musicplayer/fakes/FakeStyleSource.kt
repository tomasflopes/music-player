package dev.tomasflopes.musicplayer.fakes

import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.model.styles.Styles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeStyleSource(
    styles: Styles = Styles(emptyList(), emptyList()),
) : StyleSource {
    val state = MutableStateFlow(styles)

    override fun observe() = state

    override fun observeStyles() = state.map { it.styles }
}
