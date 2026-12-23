# 0135: Library sync is its own screen, opened by a Settings entry that can navigate

Date: 2026-12-23 · Status: proposed · Extends 0019, 0132

**Context.** Library sync needs a switch, an address, a token, a network rule, progress, questions and a result. That is too much for one Settings row, and a registered entry could not open a screen.

**Decision.** `SettingsEntry.Content(onNavigate)` passes a route opener to every entry. `LibrarySyncSettingsEntry` is one row with the current state that opens `settings/library-sync`. The screen draws one pure UI state made from the settings, token flag, run status and blocked start.
**Token.** The owner pastes it; there is no QR scan, as there is one phone. The typed text lives only in `remember` in the composable: never in saved state, the UI state, a log or a `toString()`. It is emptied after saving, so a rotation loses an unsaved token.
**Address.** `ServerUrl` in `:core:sync` normalises it and holds the loopback rule that `HttpLibrarySource` also uses.
**Consequences.** Other entries ignore `onNavigate`. A new page reached from Settings needs only an entry and a destination.
