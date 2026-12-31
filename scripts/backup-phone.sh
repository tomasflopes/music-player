#!/usr/bin/env bash
# Backs up the app's data (listening history, playlists, mixes, settings) from the phone to the server (ADR 0142).
# Set PHONE_SERIAL, BACKUP_HOST and BACKUP_DIR in the environment or scripts/local.env (see local.env.example).
# usage: scripts/backup-phone.sh, with the phone plugged in, no music playing and the server reachable.
set -euo pipefail

here_dir=$(cd "$(dirname "$0")" && pwd)
env_file=$here_dir/local.env
[ -f "$env_file" ] || env_file=$(git -C "$here_dir" rev-parse --path-format=absolute --git-common-dir)/../scripts/local.env
given=$(export -p | grep -E ' (PHONE_SERIAL|BACKUP_HOST|BACKUP_DIR)=' || true)
if [ -f "$env_file" ]; then . "$env_file"; fi
eval "$given"
for name in PHONE_SERIAL BACKUP_HOST BACKUP_DIR; do
    [ -n "${!name:-}" ] || { echo "FAILED: $name is not set; see scripts/local.env.example" >&2; exit 1; }
done
SERIAL=$PHONE_SERIAL
HOST=$BACKUP_HOST
PKG=dev.tomasflopes.musicplayer
DIR=$BACKUP_DIR # relative to the home folder on the server
NAME=phone-$(date +%Y-%m-%d_%H%M%S).tar
cd "$(dirname "$0")/.."
export PATH="$PATH:$HOME/Library/Android/sdk/platform-tools"
phone() { adb -s "$SERIAL" "$@"; }
fail() { echo "FAILED: $*" >&2; exit 1; }

[ "$(phone get-state 2>/dev/null)" = device ] || fail "phone $SERIAL is not connected"
ssh -o ConnectTimeout=10 "$HOST" "umask 077; mkdir -p $DIR" || fail "can't reach the server (Tailscale on?)"
sessions=$(phone shell dumpsys media_session)
if [[ $sessions == *state=PLAYING* ]]; then fail "music is playing; pause it first"; fi

TMP=$(mktemp -d)
SWAPPED=no
finish() {
    code=$?
    trap - EXIT
    if [ "$SWAPPED" = yes ]; then
        if phone install -r "$TMP/installed.apk" >/dev/null && ! phone shell run-as $PKG true >/dev/null 2>&1; then
            echo "The release build is back on the phone."
        else
            cp "$TMP/installed.apk" build/release-to-put-back.apk
            echo "FAILED to put the release build back. Run: adb -s $SERIAL install -r build/release-to-put-back.apk" >&2
            code=1
        fi
    fi
    if [ "${STOPPED:-no}" = yes ]; then phone shell am start -n $PKG/.MainActivity >/dev/null 2>&1 || true; fi
    rm -rf "$TMP"
    exit $code
}
trap finish EXIT

if phone shell run-as $PKG true >/dev/null 2>&1; then
    echo "A debug build is installed; no swap needed."
else
    echo "Building the debug APK..."
    ./gradlew :app:assembleDebug -q
    apk=$(phone shell pm path $PKG | tr -d '\r' | sed 's/^package://')
    [ "$(printf '%s\n' "$apk" | wc -l)" -eq 1 ] || fail "expected one installed APK"
    phone pull "$apk" "$TMP/installed.apk" >/dev/null
    here=$(shasum -a 256 <"$TMP/installed.apk" | cut -c1-64)
    there=$(phone shell sha256sum "$apk" | cut -c1-64)
    [ "$here" = "$there" ] || fail "the copy of the installed APK is damaged"
fi

STOPPED=yes
phone shell am force-stop $PKG
if [ -f "$TMP/installed.apk" ]; then
    SWAPPED=yes
    phone install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
fi
[ -z "$(phone shell pidof $PKG || true)" ] || fail "the app started by itself; run this again"

echo "Copying to the server..."
sum=$(phone exec-out run-as $PKG sha256sum databases/music.db | cut -c1-64)
phone exec-out run-as $PKG tar cf - databases files shared_prefs no_backup |
    ssh "$HOST" "umask 077; cat > $DIR/$NAME.part"
[ -z "$(phone shell pidof $PKG || true)" ] || fail "the app started during the copy; run this again"

ssh "$HOST" "python3 - $DIR $NAME $sum" <<'PY' || fail "the backup did not pass its checks; left on the server as $NAME.part"
import hashlib, os, sqlite3, sys, tarfile, tempfile
folder, name, wanted = sys.argv[1:]
folder = os.path.expanduser("~/" + folder)
part = os.path.join(folder, name + ".part")


def read(path):
    """Opens the database in a backup (with its -wal file) from a temporary copy."""
    with tempfile.TemporaryDirectory() as tmp, tarfile.open(path) as tar:
        for member in ("music.db", "music.db-wal"):
            try:
                data = tar.extractfile("databases/" + member).read()
            except KeyError:
                continue
            with open(os.path.join(tmp, member), "wb") as out:
                out.write(data)
        with open(os.path.join(tmp, "music.db"), "rb") as f:
            digest = hashlib.sha256(f.read()).hexdigest()
        db = sqlite3.connect(os.path.join(tmp, "music.db"))
        one = lambda sql: db.execute(sql).fetchone()[0]
        result = dict(
            digest=digest, integrity=one("pragma integrity_check"), version=one("pragma user_version"),
            plays=one("select count(*) from play_event"), songs=one("select count(*) from song where in_library = 1"),
            playlists=one("select count(*) from playlist"), mixes=one("select count(*) from mix"),
        )
        db.close()
        return result


new = read(part)
if new["digest"] != wanted or new["integrity"] != "ok" or new["plays"] == 0:
    sys.exit("not the phone's database, damaged or empty: %s" % new)
older = sorted(f for f in os.listdir(folder) if f.startswith("phone-") and f.endswith(".tar"))
before = read(os.path.join(folder, older[-1]))["plays"] if older else 0
os.rename(part, os.path.join(folder, name))
print("Saved ~/%s on the server (%.0f MB)" % (os.path.relpath(os.path.join(folder, name), os.path.expanduser("~")),
                                            os.path.getsize(os.path.join(folder, name)) / 1e6))
print("%(plays)d plays, %(songs)d songs, %(playlists)d playlists, %(mixes)d mixes, database version %(version)d" % new)
if new["plays"] < before:
    print("WARNING: the last backup had more plays (%d). Keep it, and find out why." % before)
elif older:
    print("%d plays since the last backup (%s)" % (new["plays"] - before, older[-1]))
PY
