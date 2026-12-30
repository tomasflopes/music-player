# 0164: Featured artists are matched by a folded name

Date: 2026-12-30 · Status: proposed

**Context.** Titles spell featured artists with other spacing, accents or punctuation (`Hazynbd` for `Hazy NBD`), so letter-by-letter matching misses them.
**Decision.** Names and runs of title words are compared by `artistKey`: lower case, no accents, punctuation or spaces; `$` also reads as `s`. Longest run first. A longer run may not start or end with a joining word or bare sign unless written so. Among artists with one key the exact spelling, then the most songs, then the lowest id wins. Only artists with songs count.
**Alternatives.** Fuzzy distance: links different artists. A hand-kept alias list: upkeep.
**Consequences.** "Featured on", artist shuffle and everything else that reads `song_feature` sees more songs; which artist a name belongs to is decided at the scan.
A bracket opened after the marker holds raw text only; it never matches an artist.
