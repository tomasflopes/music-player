# 0185: An artist mix is one artist and songs that sound close

Date: 2027-01-01 · Status: proposed

**Context.** More ready-made mixes are wanted, built around artists who are enjoyed.
**Decision.** An artist qualifies with 5 different enjoyed songs (half played) and 8 songs with a sound profile. Four a
day, from an order seeded per cycle of 7 epoch days, counting plays from before the cycle only. A batch of 25 is up to 8
songs by the artist and the rest from `MixEngine` with the artist as only seed over everyone else. Plays are logged as
`artist_mix` (chosen by the app), the seed is `RefillSeed.ArtistMix`, and queue file 6 adds it and still reads 4 and 5.
Learning covers `artist_mix` rows only, without liked anchors. A steered queue is a plain mix of the artist.
**Alternatives.** Anchoring on the artist with the whole library; a stored mix per artist; days drawn one by one.
**Consequences.** No artist twice in a cycle with 28 or more, but one may return across the cycle border. An app without
this source can't read a log that has it. Extends 0157, 0158, 0178.
