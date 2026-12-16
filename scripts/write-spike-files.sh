#!/bin/sh
# Test files for the debug "Write test" screen (phase 9 spike). Writes only to build/write-spike/ on the Mac and to
# /sdcard/Music/zz-sync-spike on the device. Needs ffmpeg with libmp3lame and python3.
# Usage: scripts/write-spike-files.sh <serial> make|push|clean|verify
set -eu
cd "$(dirname "$0")/.."

[ $# -eq 2 ] || { echo "usage: $0 <serial> make|push|clean|verify" >&2; exit 2; }
SERIAL="$1"
PHONE=/sdcard/Music/zz-sync-spike
OUT=build/write-spike
ADB="${ADB:-$(command -v adb || echo "$HOME/Library/Android/sdk/platform-tools/adb")}"
adb_() { "$ADB" -s "$SERIAL" "$@"; }

make_files() {
  rm -rf "$OUT"
  mkdir -p "$OUT/zz-sync-spike/bulk" "$OUT/zz-sync-spike/names"
  python3 -I - "$OUT" <<'PY'
import os, subprocess, sys, unicodedata

out = sys.argv[1]
root = os.path.join(out, "zz-sync-spike")

def ffmpeg(*args):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *args], check=True)

def audio(name, seconds):
    path = os.path.join(out, name)
    ffmpeg("-f", "lavfi", "-i", f"anoisesrc=d={seconds}:r=44100:a=0.1:seed=9", "-ac", "2",
           "-c:a", "libmp3lame", "-b:a", "320k", "-write_id3v2", "0", "-map_metadata", "-1", path)
    return path

def tag(source, relative, *extra):
    target = os.path.join(root, relative)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    title = os.path.basename(relative) + " v1"
    ffmpeg("-i", source, "-c", "copy", "-id3v2_version", "3", "-metadata", "artist=zz Sync Spike",
           "-metadata", "album=zz Sync Spike", "-metadata", "title=" + title, *extra, "-f", "mp3", target)

# 320 kbit/s is 40 kB a second: 135 s is about 5.4 MB.
big, small = audio("bulk.mp3", 135), audio("small.mp3", 5)
for i in range(1, 101):
    tag(big, f"bulk/{i:03}.mp3")

long_name = "12 " + "padding words to reach the length of the longest name in the library " * 3
long_name = long_name[:146 - len(".mp3")] + ".mp3"
assert len(long_name.encode()) == 146

for name in [
    "01 Plain.mp3",
    "02 Balas Perdidas #2.mp3",
    "03 100% Molho.mp3",
    "04 Que é isto?.mp3",
    unicodedata.normalize("NFC", "05 Nós e Ação nfc.mp3"),
    unicodedata.normalize("NFD", "06 Coração nfd.mp3"),
    "07 Odd ending.mP3",
    "08 Odd ending two.Mp3",
    "09 Milagre + Fórmulas & Miragens.mp3",
    "10 Sex [Last Nite].mp3",
    "11 Heaven's Door.mp3",
    long_name,
    "Música  Dupla/15 Inside.mp3",
]:
    tag(small, "names/" + name)

mp4 = os.path.join(root, "names/13 MP4 inside.mp3")
ffmpeg("-i", small, "-c:a", "aac", "-f", "mp4", mp4)
open(os.path.join(root, "names/14 Empty.mp3"), "wb").close()
os.remove(big)
os.remove(small)
PY
  echo "Made $(find "$OUT/zz-sync-spike" -type f | wc -l | tr -d ' ') files in $OUT/zz-sync-spike"
}

clean() { adb_ shell "rm -rf $PHONE"; }

push() {
  [ -d "$OUT/zz-sync-spike" ] || make_files
  clean
  # One push of the folder, so no name passes through a remote shell unquoted. adb stops at the first name the
  # device refuses ("?" on shared storage), so then everything goes again without it.
  if ! adb_ push "$OUT/zz-sync-spike" /sdcard/Music/; then
    echo "The device refused a name: pushing again without 04 (\"?\")"
    rm -rf "$OUT/retry" && mkdir -p "$OUT/retry" && cp -R "$OUT/zz-sync-spike" "$OUT/retry/"
    rm "$OUT/retry/zz-sync-spike/names/04 "*
    clean
    adb_ push "$OUT/retry/zz-sync-spike" /sdcard/Music/
  fi
}

# Path, size and SHA-256 of every file, as adb sees them.
verify() {
  adb_ shell "[ -d $PHONE ] && cd $PHONE && find . -type f -exec sh -c 'for f; do printf \"%s\t%s\t%s\n\" \"\$f\" \"\$(stat -c %s \"\$f\")\" \"\$(sha256sum < \"\$f\" | cut -c1-64)\"; done' sh {} + | sort || echo 'no $PHONE'"
}

case "$2" in
  make) make_files ;;
  push) push ;;
  clean) clean ;;
  verify) verify ;;
  *) echo "unknown command: $2" >&2; exit 2 ;;
esac
