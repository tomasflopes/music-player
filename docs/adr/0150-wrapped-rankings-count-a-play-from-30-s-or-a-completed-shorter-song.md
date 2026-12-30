# 0150: Wrapped's rankings count a play from 30 s, or a completed shorter song

Date: 2026-12-30 · Status: proposed · amends 0089

**Context.** Under 0089 every log row was a play, so a song skipped after 2 s again and again could rank in top songs.
**Decision.** Top songs, artists and albums count a row only with 30 s of listening, or as a completed play (logged as completed or past 80 %) of a shorter song. It is the first half of `HeardRule` (0143), as one `CountedPlay` predicate with the minimum from `HeardConfig`; the Room query says the same in SQL. The skip and burst halves of `HeardRule` do not apply.
**Comeback.** It reads the artist ranking, so both periods count the same way and its "plays" match the top artists card.
**Unchanged.** Minutes listened keeps every second (0090), the listening clock and first plays read every row, and Most skipped is as in 0089. None of them shows a play count that could disagree with a ranking.
**Alternatives.** Songs only: an artist could lead the artists card with none of their songs counted.
**Consequences.** A song with only short plays is in no ranking, and can still be a new discovery. A period of only short plays shows no top cards. Closed periods are cached in memory only, so nothing is migrated. Early rows with unreliable listened time (0025) count only if long enough or completed.
