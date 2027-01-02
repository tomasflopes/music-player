# 0191: The songs missing from an album are shown, and never downloaded

Date: 2027-01-02 · Status: proposed · widens 0186 · database version 13

**Context.** The owner wants to see which songs of an album are not in the library. Deezer's track list was read and then thrown away.
**Decision.** The unmatched tracks of the accepted edition are kept in `album_missing_track`; on equal matches the edition with the fewest tracks wins, so a deluxe one does not make a whole album look incomplete. Albums found before are asked once more (`tracks_known`). A found album stays in the set to match after a file brings a number of its own, so an arriving song is still matched. A new answer replaces the missing tracks; `hidden` stays for the same track id.
**Shown.** Worked out when read, off the main thread, by `MissingSongs`: not those the same artist has under that title elsewhere in the library; none while the lookup does not fit the songs; none for fewer than 4 songs with more than half the tracks missing. Only the songs of the artists concerned are loaded.
**Where.** After the album's songs, outside playing, shuffling, selecting, search and counts; and as a filter of the album list. A tap opens the "Add music" page (0190) with the artist, title, album and length, so that the added song joins the album. The app downloads no music.
**Alternatives.** Storing the filtered result (stale after every sync). Downloading (ruled out).
**Consequences.** Only albums that were looked up (no file numbers, two songs or more) can show missing songs. No new data leaves the phone beyond 0186, apart from the one extra lookup.
