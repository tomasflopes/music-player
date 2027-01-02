# 0189: Style mixes come from a small server file and are lanes with given songs

Date: 2027-01-01 · Status: proposed

**Context.** The six lanes (0155) group songs by a few sound values. The server can also sort songs into musical styles with an audio model.
**Decision.** The server may offer `styles.json` with each song's style; 404 means no styles. The app imports it into `style` and
`song_style` (database version 12). A style mix is a lane whose songs come from `song_style`, not from centres: ids 11 to 30,
new `PlaySource.STYLE_MIX`. Seeds, refills, steering and learning work as for a lane. Half of the styles show each day, all of
them every two days, in an order seeded by the cycle; four or fewer all show daily.
**Alternatives.** The model on the phone; styles in the manifest or the profiles; the lane source for both.
**Consequences.** An app without the source can't read a log that has `style_mix` rows. The queue file layout does not change.
