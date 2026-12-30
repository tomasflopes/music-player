#!/usr/bin/env python3
"""Replays the real play log against the stored sound profiles (ADR 0139): which picks get skipped, and why.

Read only. Takes a phone backup (.tar with databases/) or a music.db and prints totals, never song names.

  python3 scripts/skip_eval.py ~/Backups/music-player/phone-2026-12-23/app-data-v8-before-release.tar
  python3 scripts/skip_eval.py <backup> --since 2027-01-10     only plays from that day on (after a change)

A skip here is a song left before half of it was heard. Runs of 3 or more skips under 15 s, starting at most 60 s
apart, are browsing (design 7.4) and are left out. A radio's seed is the last picked radio or search song before it.
Standard library only.
"""
import argparse
import datetime
import math
import os
import random
import sqlite3
import statistics
import struct
import tarfile
import tempfile

FIXED = 33  # floats at the head of a profile (ADR 0065)
TEMPO, LOUDNESS, VARIATION, CENTROID, BASS, ONSET, BEAT, CHROMA = 0, 1, 2, 3, 4, 5, 6, 17
WEIGHTS = {"centroid": 1.0, "bass": 1.0, "onset": 0.5, "beat": 0.8, "dynamics": 0.8, "flatness": 0.6, "tempo": 0.4}
TOLERANCES = (0.05, 0.075, 0.1, 0.15, 0.2)


def percentile(values, percent):
    values = sorted(values)
    position = percent / 100 * (len(values) - 1)
    low = int(position)
    return values[low] + (values[min(low + 1, len(values) - 1)] - values[low]) * (position - low)


def load_features(db):
    """Every feature clipped to p1..p99 and scaled to 0..1, as SoundVectorizer does (ADR 0087), plus the level."""
    raw = {}
    for song, blob in db.execute("SELECT song_id, features FROM sound_profile WHERE profiler_version = 1"):
        f = struct.unpack("<%df" % FIXED, blob[: FIXED * 4])
        if not all(map(math.isfinite, f)) or f[LOUDNESS] <= 0:
            continue
        chroma = f[CHROMA : CHROMA + 12]
        total = sum(chroma)
        flat = -sum(c / total * math.log(c / total) for c in chroma if c > 0) / math.log(12) if total > 0 else 0.0
        raw[song] = {
            "centroid": f[CENTROID], "bass": f[BASS], "onset": f[ONSET], "beat": f[BEAT],
            "dynamics": f[VARIATION] / f[LOUDNESS], "flatness": flat, "tempo": math.log2(max(f[TEMPO], 1.0)),
            "level": math.log(f[LOUDNESS]),
        }
    unit = {song: {} for song in raw}
    for name in next(iter(raw.values())):
        column = [values[name] for values in raw.values()]
        low, high = percentile(column, 1), percentile(column, 99)
        for song, values in raw.items():
            unit[song][name] = min(1.0, max(0.0, (values[name] - low) / (high - low))) if high > low else 0.0
    for values in unit.values():
        values["beat"] = math.sqrt(values["beat"])
    return unit


class Play:
    def __init__(self, row):
        self.song, self.at, listened, duration, self.end, self.source, self.start = row
        self.quick = self.end == "skipped" and listened < 15_000
        self.enjoyed = listened >= 0.5 * max(duration, 1)
        self.skipped = self.end == "skipped" and not self.enjoyed
        self.burst = False


def load_plays(db):
    rows = db.execute(
        "SELECT song_id, started_at, listened_ms, song_duration_ms, ended_by, source, started_by "
        "FROM play_event ORDER BY started_at, id"
    )
    plays = [Play(row) for row in rows]
    first = 0
    while first < len(plays):
        last = first
        if plays[first].quick:
            while (last + 1 < len(plays) and plays[last + 1].quick
                   and plays[last + 1].at - plays[last].at <= 60_000):
                last += 1
            if last - first >= 2:
                for play in plays[first : last + 1]:
                    play.burst = True
        first = last + 1
    return plays


def share(plays):
    return "%3.0f %% of %d" % (100 * statistics.fmean(p.skipped for p in plays), len(plays)) if plays else "no plays"


def auc(skipped, kept):
    """Chance that a skipped pick has a larger gap than a kept one: 0.5 means the measure says nothing."""
    wins = sum((a > b) + 0.5 * (a == b) for a in skipped for b in kept)
    return wins / (len(skipped) * len(kept)) if skipped and kept else None


def radio_pairs(plays, unit, since):
    pairs, seed, run = [], None, 0
    for play in plays:
        if play.source in ("radio", "search") and play.start == "picked":
            seed, run = play.song, run + 1
        elif play.source == "radio":
            usable = play.end != "stopped" and not play.burst and play.at >= since
            if usable and seed in unit and play.song in unit:
                pairs.append((run, unit[seed], unit[play.song], play))
        elif play.source != "queue":
            seed = None
    return pairs


def by_radio_range(pairs, gap):
    """90 % range of the AUC when whole radios are redrawn, since the picks of one radio are not independent."""
    radios = {}
    for pair in pairs:
        radios.setdefault(pair[0], []).append(pair)
    keys, results = sorted(radios), []
    for _ in range(400):
        drawn = [pair for key in random.choices(keys, k=len(keys)) for pair in radios[key]]
        value = auc([gap(p) for p in drawn if p[3].skipped], [gap(p) for p in drawn if not p[3].skipped])
        if value is not None:
            results.append(value)
    results.sort()
    return (results[int(0.05 * len(results))], results[int(0.95 * len(results))]) if results else (0.0, 1.0)


def report(db, since):
    random.seed(7)
    unit, plays = load_features(db), load_plays(db)
    artist = dict(db.execute("SELECT id, artist_id FROM song"))
    print("%d profiles, %d plays in the log" % (len(unit), len(plays)))

    enjoyed, familiar = {}, {}
    for play in plays:
        key = artist.get(play.song)
        if play.end != "stopped" and not play.burst and play.at >= since:
            count = enjoyed.get(key, 0)
            known = "new artist" if count == 0 else "heard 1-4x" if count < 5 else "heard 5x+"
            familiar.setdefault(play.source, {}).setdefault("all", []).append(play)
            if play.start != "picked":
                familiar[play.source].setdefault(known, []).append(play)
        if play.enjoyed:
            enjoyed[key] = enjoyed.get(key, 0) + 1
    print("\nSkipped, by source and by how often the artist was enjoyed before (picked songs only in the first column)")
    for source, groups in sorted(familiar.items(), key=lambda item: -len(item[1]["all"])):
        if len(groups["all"]) >= 20:
            cells = ["%s: %s" % (k, share(groups.get(k, []))) for k in ("new artist", "heard 1-4x", "heard 5x+")]
            print("  %-15s %-14s | %s" % (source, share(groups["all"]), " | ".join(cells)))

    pairs = radio_pairs(plays, unit, since)
    print("\nRadio picks against their seed: %d picks in %d radios" % (len(pairs), len({p[0] for p in pairs})))
    if len(pairs) < 20:
        print("  too few to say anything")
        return
    gaps = {
        "distance now": lambda p: math.sqrt(sum((w * (p[1][n] - p[2][n])) ** 2 for n, w in WEIGHTS.items())),
        **{n: (lambda name: lambda p: abs(p[1][name] - p[2][name]))(n) for n in ["level", *WEIGHTS]},
    }
    for name, gap in gaps.items():
        value = auc([gap(p) for p in pairs if p[3].skipped], [gap(p) for p in pairs if not p[3].skipped])
        low, high = by_radio_range(pairs, gap)
        if value is not None:
            print("  %-13s AUC %.2f  (90 %% range %.2f to %.2f)%s" % (name, value, low, high, "  *" if low > 0.5 else ""))
    print("\nLoudness band around the seed: skipped inside | outside")
    for tolerance in TOLERANCES:
        inside = [p[3] for p in pairs if gaps["level"](p) <= tolerance]
        outside = [p[3] for p in pairs if gaps["level"](p) > tolerance]
        print("  %.3f  %-14s | %s" % (tolerance, share(inside), share(outside)))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("backup", help="a phone backup .tar or a music.db")
    parser.add_argument("--since", type=datetime.date.fromisoformat, help="count only plays from this day (YYYY-MM-DD)")
    args = parser.parse_args()
    since = 0
    if args.since:
        since = int(datetime.datetime.combine(args.since, datetime.time()).timestamp() * 1000)
    with tempfile.TemporaryDirectory() as folder:
        # Always work on a copy: opening a database with a write-ahead log changes the files next to it.
        path = os.path.join(folder, "music.db")
        if args.backup.endswith(".tar"):
            with tarfile.open(args.backup) as tar:
                for suffix in ("", "-wal"):
                    try:
                        data = tar.extractfile("databases/music.db" + suffix)
                    except KeyError:
                        continue
                    with open(path + suffix, "wb") as out:
                        out.write(data.read())
        else:
            for suffix in ("", "-wal"):
                if os.path.exists(args.backup + suffix):
                    with open(args.backup + suffix, "rb") as source, open(path + suffix, "wb") as out:
                        out.write(source.read())
        db = sqlite3.connect(path)
        try:
            report(db, since)
        finally:
            db.close()


if __name__ == "__main__":
    main()
