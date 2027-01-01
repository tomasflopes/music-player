# 0187: A song without a cover shows its artist's photo

Date: 2027-01-01 · Status: proposed

**Context.** Songs without a cover showed initials although the app often has a photo of the artist.
**Decision.** `AlbumArt` and `CoverFill` show the cover, else the photo of the song's main artist, else initials. Only `Remote` and `LocalFile` images count: the collage is made of covers and would call itself. The artist photo setting decides, through the resolver. At 60 dp or smaller only `peek` is used, so scrolling starts no requests; larger pictures may resolve. A known photo is drawn from the first frame over the plain tile. Tints keep the tile's colour.
**Alternatives.** Resolving for every row: a scroll would send a request per artist. Saving the photo as the song's cover: data to keep in step.
**Consequences.** A row shows the photo only once something else has resolved that artist since the app started or the answers were reset.
