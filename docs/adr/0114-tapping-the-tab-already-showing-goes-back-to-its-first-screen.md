# 0114: Tapping the tab already showing goes back to its first screen

Date: 2026-12-05 · Status: proposed · Extends 0091

**Context.** The bottom tabs only switched between tabs. Tapping the tab already showing did nothing, so from an album opened in Library there was no quick way back to Library. On those pages no tab was selected, because the graph is flat and the old check looked only at the current destination's hierarchy.

**Decision.** `TabTapRule` (pure, unit tested) names the tab that owns the screen: the last tab route in the back stack. A tap on another tab switches as before (`navigateToTopLevel`, saved state kept). A tap on the owning tab while on a page opened from it pops to the tab's first screen. Search, already on its first screen, raises the focus request so the keyboard opens again. Any other tab on its first screen does nothing. The owning tab is the selected one in the bar, with a filled icon; the others show the outlined one. The tab order is Home, Library, Stats, Search, with Search at the right edge.

**Consequences.** Album, artist, playlist, Settings and Wrapped pages now keep their tab highlighted. `HomeStackRule` stays: its pop to Home is now also covered by the reselect pop, and it is still used when switching to Home. Re-tap does not scroll a list to the top; that would need each screen to listen for a reselect event.
