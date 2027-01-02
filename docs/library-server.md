# Library server

What a server must offer to work with library sync (ADRs 0117, 0118, 0119, 0125, 0127). Any static file server on a private network will do.

## Files

| Path | What |
|---|---|
| `/manifest.json` | the song list (`manifest_version` 1), written by `analyser publish` |
| `/profiles.jsonl` | the sound profiles, written by `analyser publish` |
| `/styles.json` | optional: the musical style of each song, see below |
| `/music/<path>` | each song, `<path>` as in the manifest (relative to the music folder), each segment percent-encoded |

Serve nothing else: not the `state/` folder that publish keeps next to its files, and no dotfiles.

## styles.json

Optional. A server without it answers `404` and nothing changes on the phone. The same token and `ETag` rules apply.

```json
{"version":1,
 "styles":[{"id":11,"name":"Hard rap"},{"id":12,"name":"Guitars and ballads"}],
 "songs":[{"p":"Folder/Artist - Title.mp3","s":11,"m":0.1234}]}
```

- `version` is 1. No other fields, and at most 64 MB.
- `styles`: `id` from 11 to 30, each once; `name` not blank, at most 40 characters.
- `songs`: `p` is the path as in the manifest (NFC), `s` the style id, `m` a finite number, higher when the song belongs to the style more clearly. A song with an unknown style or path is skipped.

## HTTP

- HTTPS. The app refuses plain `http` except to loopback. The address is `https://host[:port]`, with no path. Redirects are not followed.
- Every request carries `Authorization: Bearer <token>`. Give each device its own token, so one can be cut off.
- `401` for a missing or wrong token, `404` for any other path.
- `ETag` on the JSON files and `profiles.jsonl`, with `304` for a matching `If-None-Match`.
- `Range` with `206` and `Content-Range: bytes <from>-<to>/<size>`.
- `416` with `Content-Range: bytes */<size>` for a range at or past the size.
- `If-Range` with an HTTP date: `206` when the file is unchanged, the whole file with `200` when not.
- `Last-Modified` on a song equals its `modified_ms` in the manifest, to the second, or the app treats it as changed.

## Publishing

`ffmpeg` and `ffprobe` must be installed on the machine that publishes.

```sh
./gradlew :tools:analyser:installDist
tools/analyser/build/install/analyser/bin/analyser publish --root <music folder> --out <publish folder>
```

It is safe to repeat. It refuses an empty music folder, and one with fewer than 90 % of the songs of the last publish unless `--allow-shrink` is passed. `--threads N` limits the analysis. Run it after adding music; a renamed or moved file is a new song for the phone.
