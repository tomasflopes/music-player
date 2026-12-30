# 0171: Artist, album and playlist pages have one main round button and a menu

Date: 2026-12-30 · Status: proposed · Amends: 0048, 0044

**Context.** The big header and the rows of buttons push the songs off the screen.
**Decision.**
- Artist and album share one header: the picture behind the status bar, the name over its lower edge, round 48 dp buttons beside it, and a bar in the tint once the name has scrolled away.
- Main button: Shuffle for an artist, Play for an album (heard in order; Shuffle sits quiet beside it). A playlist uses the compact row of 0163 with Shuffle.
- Everything else is in "More options", a sheet like the song menu; "Save as playlist" keeps the limits of 0044.
- These two routes are the only ones that draw behind the status bar; every other destination is wrapped by `screen`.
**Alternatives.** Keeping the pair of buttons (0048): a row of height for an action used rarely. Edge to edge everywhere: every screen would change.
**Consequences.** Play in order is one tap further away. A new page with a picture uses `DetailPage`.
