# 0179: Lists and play sources describe themselves

Date: 2026-12-31 · Status: proposed

**Context.** Screens and the helper checked a list's id to decide what it could do, and facts about a play source sat in sets, maps and `else` branches that a new source fell into unnoticed.
**Decision.** A list says what it does as members with defaults on `DynamicListProvider` (day window, place among the helper's choices), and its tile look says where it sits on Home. Each fact about a `PlaySource` is one `when` without `else`, in the module that owns the fact, with no new member on the enum. A new setting gets its own small interface, like `ArtistPhotoSettings`.
**Alternatives.** Members on `PlaySource`: `:core:model` would hold facts that belong to taste, playback and the screens.
**Consequences.** A new source does not compile until each fact is answered. Nothing yet stops someone adding an `else`; a guard for that is decided separately.
