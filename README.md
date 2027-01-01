# Music Player

An offline Android player for a large MP3 library that you own. It learns from what you play and skip.

What makes it different:

- Everything it learns comes from an append-only listening log on the phone. No account, no service, no streaming.
- Songs are analysed for how they sound, so mixes, radio and transitions work on any library, tagged or not.
- A library on your own server can be synced to the phone. Sync adds and updates; it never deletes a song.

## What it does

- **Home:** Shuffle all, Top 100, Discover, Rewind and Recently added, daily sound mixes, your mixes, just added songs
  and playlists.
- **Library and search:** artists, albums, songs and playlists, album and artist pages with featured songs, search that
  ignores case, accents and symbols.
- **Playing:** queue with play next and add to queue, smart shuffle, a queue that keeps playing and can be steered
  (calmer, harder, more like this), crossfade or a DJ-style beat match, notification and car controls, app shortcuts.
- **Radio and mixes:** radio from a song or an artist; mixes from a few seed songs that learn from skips.
- **Playlists:** quick add, reorder, undo, suggestions.
- **Stats:** minutes, top artists and songs, discoveries and listening times by month and year, and a story of a
  finished period.
- **Library sync:** copies new and changed songs from your server ([what it must offer](docs/library-server.md)).
- **Network:** used for three things only: artist photos, album covers with track numbers, and library sync. Each can be switched off.

## Requirements

- A phone with Android 17 (API 37).
- To build: macOS, JDK 21 (`brew install openjdk@21`), Android Studio 2026.2 or newer, and `ffmpeg`.

## Setup

1. In Android Studio's **SDK Manager** install **Android 17 (API 37)**, its **arm64** system image, **Platform-Tools**
   and **Emulator**.
2. Clone and run `scripts/setup.sh`. It enables the pre-push hook and lists what is still missing.
3. In **Device Manager** create a device with the Android 17 image, then run the app from Studio.

## Everyday commands

```sh
./gradlew check                 # ktlint, detekt and unit tests, all modules
./gradlew :core:model:check     # one module
./gradlew ktlintFormat          # fix formatting
./gradlew :app:installDebug     # install on the running emulator or phone
ANDROID_SERIAL=emulator-5554 ./gradlew deviceCheck   # instrumented tests
```

`deviceCheck` is not part of `check` or the pre-push hook. It runs on every connected device unless `ANDROID_SERIAL`
picks one. Its UI tests change the music folder while they run: **run it on the emulator only**, with the sample
library on it.

## Sample library

Silent MP3s with real tags: discs and tracks, albums without numbers, search traps, every ID3 version and covers.

```sh
./gradlew :core:tags:generateSamples   # writes core/tags/build/samples/
scripts/push-samples.sh                # generates, copies to the device and starts a media scan
```

Then pick `/sdcard/Music/Sample` as the music folder.

## Scripts

| Script | What it does |
| --- | --- |
| `setup.sh` | enables the git hooks and checks the machine |
| `check-env.sh` | lists what the machine still needs |
| `push-samples.sh` | puts the sample library on a device |
| `gen-test-mp3s.sh`, `gen-transition-mp3s.sh` | rebuild the committed test audio |
| `write-spike-files.sh` | test files for the debug "Write test" screen |
| `analyse` | writes sound profiles for a music folder, for import on the phone |
| `similar` | lists the songs that sound closest to one |
| `backup-phone.sh` | backs up the app's data to a server; set up `local.env` first |
| `skip_eval.py` | reports which picks get skipped, from a backup |
| `talk_check.py` | checks the talking-outro rule against sound profiles |
| `beat_grid_eval.py`, `embedding_eval.py` | offline experiments on beat grids and audio models |
| `check-private.sh` | stops a push that holds private details |

## Modules

| Module | Holds |
| --- | --- |
| `:app` | activity, navigation, Hilt wiring, Compose screens, ViewModels, HTTP |
| `:data` | Room, MediaStore scanner, DataStore, repositories, sync worker |
| `:playback` | media session service, ExoPlayer, queue, transitions |
| `:core:model` | domain types and rules |
| `:core:taste` | scoring, lists, shuffle, mixes, radio, stats |
| `:core:search` | normalising, match tiers, ranking |
| `:core:analysis` | sound-profile DSP, shared by the phone and the analyser |
| `:core:artistimage` | artist image sources and their chain |
| `:core:tags` | ID3 reader and the sample library generator |
| `:core:sync` | manifest, sync planning, the library source |
| `:tools:analyser` | command line tool: analyse a library and publish it |
| `build-logic/` | convention plugins |

`:core:*` is pure Kotlin and never depends on Android.

## Decisions

[`docs/adr/INDEX.md`](docs/adr/INDEX.md) lists every decision. [`CONTRIBUTING.md`](CONTRIBUTING.md) says how to add a
feature.
