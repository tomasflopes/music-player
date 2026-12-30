# 0145: An empty Rewind hides its Home card

Date: 2026-12-30 · Status: proposed

**Context.** Rewind needs songs loved more than 60 days ago. The log is younger than that until about 2027-01-13, so its card is always empty.
**Decision.** `DynamicListProvider.showWhenEmpty` (default `true`) is `false` for Rewind. The Home view model drops the card of an empty list that says so, and it appears by itself once the list has songs. The other lists keep their card at 0 songs.
**Alternatives.** A check for the Rewind id in the view model: breaks "a new list needs no change on Home". Hide every empty list: not asked, and "0 songs" says something for Recently added.
**Consequences.** The card row can change width while Home is open. Amends 0064.
