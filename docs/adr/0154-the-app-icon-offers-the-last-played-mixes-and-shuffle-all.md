# 0154: The app icon offers the last played mixes and Shuffle all

Date: 2026-12-30 · Status: proposed

**Context.** Starting a mix takes opening the app and finding it on Home.
**Decision.** Up to 4 dynamic shortcuts (platform `ShortcutManager`): the 3 mixes played last (never played ones follow, oldest first), Discover once when there are fewer than 3 and it has songs, then Shuffle all; none while the library is empty. They are set again when the mixes, the log's row count or the scan phase change, and only when the list differs, as the system limits how often; a refused list is retried at the next change or when the app comes to the front. A tap starts the context through `StartHelperChoice`, so rows are logged as from Home.
**Intents.** `MainActivity` is exported: only three actions and a positive mix id are read, and they only start music. A rebuilt activity or a reopen from the recent apps does not run them again. A deleted mix gets a short message. The activity is `singleTop`, so an open app takes the tap where it is.
**Alternatives.** Static shortcuts: can't name mixes. A Quick Settings tile: later.
**Consequences.** "Played" means a row in the log, so the order moves when a song of the mix ends. Mix names show in the launcher. A shortcut pinned to the home screen keeps working until its mix is deleted.
