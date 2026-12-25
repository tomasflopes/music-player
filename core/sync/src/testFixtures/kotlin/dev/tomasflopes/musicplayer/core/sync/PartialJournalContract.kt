package dev.tomasflopes.musicplayer.core.sync

/** What every [PartialJournal] must do (ADR 0136). [journal] is empty. */
object PartialJournalContract {
    suspend fun check(journal: PartialJournal) {
        journal.add("a/", "x.mp3", 1)
        journal.add("a/", "x.mp3", 1)
        journal.add("a/", "d/\"q\",y.mp3", 2)
        journal.add("b/", "x.mp3", 1)
        val a = setOf(PartialEntry("x.mp3", 1), PartialEntry("d/\"q\",y.mp3", 2))
        check(journal.all("a/").sortedBy { it.version } == a.sortedBy { it.version }) { "got ${journal.all("a/")}" }
        journal.remove("a/", "x.mp3", 2)
        journal.remove("a/", "x.mp3", 1)
        check(journal.all("a/") == listOf(PartialEntry("d/\"q\",y.mp3", 2))) { "remove: ${journal.all("a/")}" }
        check(journal.all("b/") == listOf(PartialEntry("x.mp3", 1))) { "other root changed" }
    }
}
