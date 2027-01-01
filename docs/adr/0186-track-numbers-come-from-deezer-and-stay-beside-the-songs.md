# 0186: Track numbers come from Deezer and are kept beside the songs

Date: 2027-01-01 · Status: proposed · widens 0181 · database version 11

**Context.** Most albums carry no track numbers, so they play by file name. Deezer, already asked for covers, knows the order.
**Decision.** Only albums with at least two songs and no number in any file are looked up, as for covers (same setting, now "Album covers and track numbers", pacer and retry rules), after the cover work. Of up to three matching editions the one with most songs matched by title wins; accepted from 2 songs and half of the album. Length only chooses between equal titles. Numbers live in `album_track`, never in the MP3s; `album_track_lookup` holds a signature of ids and titles, and "not found" is asked again after 30 days. One file number makes the files count for the whole album. Songs left unmatched sort after all numbered ones. The album page says in one line whether its order is the album's own, and a lookup whose signature no longer fits counts as none.
**Alternatives.** Writing tags (ruled out). Matching by length too (files are often cut). Mixing file and fetched numbers.
**Consequences.** Deezer learns the names of albums without numbers. Which song's file lends an album its cover still goes by file numbers.
