# 0115: The talking outro needs an incoming intro that holds the whole overlap

Date: 2026-12-05 · Status: proposed · Extends 0104

**Context.** The talking outro plays the incoming song under the outgoing talk for up to 20 s. When the incoming intro is short, its vocals start while the talk is still going, and two voices at once spoil the start of the new song.

**Decision.** `TalkOutroTechnique` plans only when the incoming intro, from the incoming start (its first bar, or its music start when the tempo is not trusted) to `introEndMs`, is at least the overlap. Otherwise it gives null and the planner asks the beat match, then the crossfade. The overlap is not shortened to fit, because that would cut the talk. There is no setting.

**Consequences.** Fewer pairs get the talking outro. A pair it turns down never gets talk over vocals; it gets the beat match, which already needs the intro to hold its overlap, or the crossfade. `whyNot` still says nothing for the talking outro, so the tally does not count this reason.
