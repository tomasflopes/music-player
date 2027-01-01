# 0181: Album covers are the second thing the app looks up online

Date: 2027-01-01 · Status: proposed · widens 0028

**Context.** 12,511 of 14,283 songs carry no cover. Of 100 sampled albums without one, Deezer had the right one for 71.
**Decision.** For an album with no cover in any file, the album artist (or a song's artist) and the album title go to Deezer's `search/album`. A hit counts only if artist and title both match; brackets may be dropped from titles, spaces from artist names. A title also counts without spaces, or with one typing mistake when it has 8 letters or more and the same digits. If the album search has no match, the albums of the artists of that name are searched, or of the first hit, whose titles must then be exact, as an artist may have a new name. Own setting (Off / Wi-Fi only / Always, default Wi-Fi only), checked before every request; Off keeps what is there. A unique worker, at most 2 requests at once and 25 in 5 s, most played albums first; quota or failures are retried later and never stored as "not found", "not found" is asked again after 30 days. No new permission or library; search and download use `HttpURLConnection` in `:data`.
**Alternatives.** Loose matching (wrong covers are worse than letters). Looking up only what is on screen (covers would not be there offline).
**Consequences.** Deezer learns the names of the albums that lack a cover.
