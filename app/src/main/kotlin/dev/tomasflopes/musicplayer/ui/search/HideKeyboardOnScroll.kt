package dev.tomasflopes.musicplayer.ui.search

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

class HideKeyboardOnScroll(
    private val hideKeyboard: () -> Unit,
) : NestedScrollConnection {
    private var armed = true

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (armed && source == NestedScrollSource.UserInput && consumed.y != 0f) {
            armed = false
            hideKeyboard()
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        armed = true
        return Velocity.Zero
    }
}
