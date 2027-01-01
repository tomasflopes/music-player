package dev.tomasflopes.musicplayer.core.artistimage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ModeOnlinePolicy(
    private val modes: Flow<OnlineMode>,
    private val network: () -> NetworkKind,
) : OnlinePolicy {
    override suspend fun allowed(): Boolean {
        val mode = modes.first()
        return mode != OnlineMode.OFF && mode.allowsRequest(network())
    }
}
