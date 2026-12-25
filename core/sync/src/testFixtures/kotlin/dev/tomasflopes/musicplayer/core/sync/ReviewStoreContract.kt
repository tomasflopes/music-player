package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.first

/** What every [ReviewStore] must do (ADRs 0120, 0138). [store] is empty. */
object ReviewStoreContract {
    suspend fun check(store: ReviewStore) {
        suspend fun seen() = store.observe().first().map { it.path to it.kept }

        store.replacePending(listOf("b", "a"), 1)
        store.keep(listOf("b"))
        check(seen() == listOf("a" to false, "b" to true)) { "sorted by path: ${seen()}" }
        store.reopen(listOf("b", "none"))
        check(seen() == listOf("a" to false, "b" to false)) { "reopen: ${seen()}" }
        check(store.pending() == setOf("a", "b") && store.kept().isEmpty())
        store.forget(listOf("a"))
        check(seen() == listOf("b" to false)) { "forget: ${seen()}" }
    }
}
