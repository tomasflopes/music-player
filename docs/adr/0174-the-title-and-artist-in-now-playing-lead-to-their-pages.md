# 0174: The title and artist in Now playing lead to the album and the artist

Date: 2026-12-31 · Status: proposed

**Context.** A tap on the title and artist opened the Sound sheet, as the "Sound" button does: two ways to one sheet, none to the pages.
**Decision.** The title opens the album (the artist without one); the second line has two targets, artist and album. The page opens in the tab that is open, the sheet closes, and a page already showing is not stacked again (`SongPage`, `LocalOpenPage`, as `LocalNewMix`). Sound has one way in, its button.
**Alternatives.** A menu on the title: one tap more for the same two pages.
**Consequences.** The second line is 48 dp tall; the gaps above the title and above the seek bar are gone to pay for it.
