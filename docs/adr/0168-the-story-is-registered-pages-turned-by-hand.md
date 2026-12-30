# 0168: The story is registered pages, turned by hand, for closed periods only

Date: 2026-12-30 · Status: proposed

**Context.** A finished month or year is worth a look back, unlike the running one, whose numbers still move.
**Decision.** `StoryPage`s (`id`, `order`, `hasContent`, `Content`) are bound `@IntoSet`; a page without content is left out.
The route `story/{key}` lies in a nav host above the tabs, so it has no navigation bar or mini-player.
It opens only from the story card of a closed period with a counted play, never by itself.
A swipe or a tap turns it (left third back); there is no timer, and it never changes the music by itself.
**Alternatives.** Hiding the bars inside the tab host: the dashboard jumps during the transition.
Timed pages: the reader sets the pace.
**Consequences.** A new page is one class and one binding.
