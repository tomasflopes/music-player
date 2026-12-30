#!/usr/bin/env python3
"""Does a pretrained audio model (Discogs-EffNet) predict skipped radio picks better than the loudness gap?

Read only. Prints numbers, never song, artist or file names. Picks, skips and ranges come from skip_eval.py.

  python embedding_eval.py list  BACKUP --files FILES.txt        songs needed, as paths to copy from the library
  python embedding_eval.py embed BACKUP --songs DIR --models DIR --cache CACHE.npz
  python embedding_eval.py score BACKUP --models DIR --cache CACHE.npz
  python embedding_eval.py time  BACKUP --songs DIR --models DIR     decode, mel and model time per song

BACKUP is a phone backup .tar or a music.db. DIR holds the copied songs under their library paths.
--skip-eval names the folder of skip_eval.py (default: next to this script). CACHE and FILES.txt describe the
owner's library: keep them in a temporary folder and delete them afterwards.
Models (https://essentia.upf.edu/models/): discogs-effnet-bsdynamic-1.onnx and the *-discogs-effnet-1 heads
with their .json files. Needs essentia, onnxruntime and numpy.
"""
import argparse
import json
import math
import os
import random
import sqlite3
import statistics
import struct
import sys
import tarfile
import tempfile
import time

import numpy as np

SAMPLE_RATE = 16000
FRAME, HOP, BANDS = 512, 256, 96
PATCH, PATCH_HOP = 128, 62  # essentia's defaults for Discogs-EffNet
BATCH = 64
INTRO_END, OUTRO_START = 30, 31  # places in the sound profile (SoundProfile.kt)
BODY = (0.15, 0.85)  # body of a song whose profile has no usable intro and outro
WINDOW_S, WINDOW_AT = 30, (0.25, 0.60)  # sanity check: two offsets of one song
RANDOM_SONGS, ARTIST_PAIRS, TIMED_SONGS, SEED = 80, 40, 20, 7
MOODS = ("aggressive", "happy", "relaxed", "sad")
THEMES = "mtg_jamendo_moodtheme"


def open_db(backup, folder):
    """A copy of the database: opening one with a write-ahead log changes the files next to it."""
    path = os.path.join(folder, "music.db")
    for suffix in ("", "-wal"):
        if backup.endswith(".tar"):
            with tarfile.open(backup) as tar:
                try:
                    data = tar.extractfile("databases/music.db" + suffix).read()
                except KeyError:
                    continue
        elif os.path.exists(backup + suffix):
            with open(backup + suffix, "rb") as source:
                data = source.read()
        else:
            continue
        with open(path + suffix, "wb") as out:
            out.write(data)
    return sqlite3.connect(path)


def mix_picks(db, plays, unit):
    """Mix plays the listener did not choose, each with the seed songs of its mix."""
    seeds = {}
    for mix, song in db.execute("SELECT mix_id, ref_id FROM mix_seed WHERE lower(kind) = 'song'"):
        if song in unit:
            seeds.setdefault(mix, []).append(song)
    ids = [row[0] for row in db.execute("SELECT mix_id FROM play_event ORDER BY started_at, id")]
    return [
        (mix, seeds[mix], play)
        for mix, play in zip(ids, plays)
        if play.source == "mix" and play.start != "picked" and play.end != "stopped" and not play.burst
        and mix in seeds and play.song in unit
    ]


def needed_songs(db, skip_eval):
    """The songs of the radio and mix picks, then random songs and same-artist pairs for the sanity checks."""
    unit, plays = skip_eval.load_features(db), skip_eval.load_plays(db)
    radio, seed = [], None
    for play in plays:  # the seed rule of radio_pairs, kept here to get song ids
        if play.source in ("radio", "search") and play.start == "picked":
            seed = play.song
        elif play.source == "radio":
            if play.end != "stopped" and not play.burst and seed in unit and play.song in unit:
                radio.append((seed, play.song))
        elif play.source != "queue":
            seed = None
    mixes = mix_picks(db, plays, unit)
    picked = {s for pair in radio for s in pair} | {s for _, seeds, p in mixes for s in [p.song, *seeds]}
    library = db.execute("SELECT id, artist_id FROM song WHERE in_library = 1 ORDER BY id").fetchall()
    rng = random.Random(SEED)
    drawn = rng.sample([s for s, _ in library], RANDOM_SONGS)
    artists = {}
    for song, artist in library:
        artists.setdefault(artist, []).append(song)
    pairs = [rng.sample(songs, 2) for songs in rng.sample([v for v in artists.values() if len(v) > 1], ARTIST_PAIRS)]
    return picked, drawn, pairs


class Models:
    def __init__(self, folder):
        import onnxruntime

        def load(name):
            return onnxruntime.InferenceSession(os.path.join(folder, name), providers=["CPUExecutionProvider"])

        self.effnet = load("discogs-effnet-bsdynamic-1.onnx")
        self.output = next(o.name for o in self.effnet.get_outputs() if o.shape[-1] == 1280)
        self.heads = {}
        for name in (*("mood_" + m for m in MOODS), THEMES):
            path = os.path.join(folder, name + "-discogs-effnet-1.onnx")
            if os.path.exists(path):
                session = load(name + "-discogs-effnet-1.onnx")
                with open(path[:-4] + "json") as meta:
                    classes = json.load(meta)["classes"]
                out = next(o.name for o in session.get_outputs() if o.shape[-1] == len(classes))
                self.heads[name] = (session, out, classes)

    def embed(self, patches):
        name = self.effnet.get_inputs()[0].name
        return np.concatenate([
            self.effnet.run([self.output], {name: patches[i : i + BATCH]})[0]
            for i in range(0, len(patches), BATCH)
        ])

    def scores(self, embeddings):
        """Per patch: the positive class of each mood head, and all tags of the theme head."""
        result = {}
        for name, (session, out, classes) in self.heads.items():
            values = session.run([out], {session.get_inputs()[0].name: embeddings})[0]
            if name != THEMES:
                values = values[:, next(i for i, c in enumerate(classes) if not c.startswith(("non", "not")))]
            result[name] = values
        return result


def decode(path):
    import essentia.standard as es

    return es.MonoLoader(filename=path, sampleRate=SAMPLE_RATE, resampleQuality=4)()


def mel_patches(audio):
    import essentia.standard as es

    bands = es.TensorflowInputMusiCNN()
    mel = np.array([bands(f) for f in es.FrameGenerator(audio, frameSize=FRAME, hopSize=HOP)], dtype=np.float32)
    if len(mel) < PATCH:
        mel = np.pad(mel, ((0, PATCH - len(mel)), (0, 0)))
    return np.stack([mel[i : i + PATCH] for i in range(0, len(mel) - PATCH + 1, PATCH_HOP)])


def inside(count, start, end):
    """Patches that lie fully between two times; all of them when none does."""
    first = np.arange(count) * PATCH_HOP * HOP / SAMPLE_RATE
    mask = (first >= start) & (first + PATCH * HOP / SAMPLE_RATE <= end)
    return mask if mask.any() else np.ones(count, bool)


def paths_and_bodies(db):
    paths = dict(db.execute("SELECT id, path FROM song"))
    bodies = {}
    for song, blob in db.execute("SELECT song_id, features FROM sound_profile WHERE profiler_version = 1"):
        fixed = struct.unpack("<33f", blob[:132])
        bodies[song] = (fixed[INTRO_END], fixed[OUTRO_START])
    return paths, bodies


def embed(db, skip_eval, args):
    picked, drawn, pairs = needed_songs(db, skip_eval)
    songs = sorted(picked | set(drawn) | {s for pair in pairs for s in pair})
    paths, bodies = paths_and_bodies(db)
    models, store, missing, failed, fallback = Models(args.models), {}, 0, 0, 0
    for song in songs:
        path = os.path.join(args.songs, paths[song])
        if not os.path.isfile(path):
            missing += 1
            continue
        try:
            audio = decode(path)
        except Exception:  # the message would name the file
            failed += 1
            continue
        length = len(audio) / SAMPLE_RATE
        patches = mel_patches(audio)
        vectors = models.embed(patches)
        start, end = bodies.get(song, (0, 0))
        if not (math.isfinite(start) and math.isfinite(end) and end - start >= WINDOW_S and end <= length + 1):
            start, end, fallback = BODY[0] * length, BODY[1] * length, fallback + 1
        body = inside(len(vectors), start, end)
        store["%d/body" % song] = vectors[body].mean(0)
        store["%d/whole" % song] = vectors.mean(0)
        for i, at in enumerate(WINDOW_AT):
            store["%d/window%d" % (song, i)] = vectors[inside(len(vectors), at * length, at * length + WINDOW_S)].mean(0)
        for name, values in models.scores(vectors[body]).items():
            store["%d/%s" % (song, name)] = values.mean(0)
    np.savez(args.cache, **store)
    print("%d songs wanted, %d not found, %d not decoded, %d used the %d-%d %% body" % (
        len(songs), missing, failed, fallback, BODY[0] * 100, BODY[1] * 100))


def cosine(a, b):
    return 1.0 - float(a @ b / (np.linalg.norm(a) * np.linalg.norm(b)))


def ranks(values):
    ordered = sorted(values)
    return [ordered.index(v) + (ordered.count(v) - 1) / 2 for v in values]


def within(pairs, gap):
    """AUC that only compares a skipped and a kept pick of the same radio, and how many comparisons it has."""
    radios = {}
    for pair in pairs:
        radios.setdefault(pair[0], ([], []))[0 if pair[3].skipped else 1].append(gap(pair))
    wins = sum((a > b) + 0.5 * (a == b) for s, k in radios.values() for a in s for b in k)
    total = sum(len(s) * len(k) for s, k in radios.values())
    return (wins / total if total else None), total


def paired_range(pairs, first, second, measure):
    """90 % range of measure(first) - measure(second), both on the same redrawn radios."""
    radios = {}
    for pair in pairs:
        radios.setdefault(pair[0], []).append(pair)
    keys, rng, results = sorted(radios), random.Random(SEED), []
    for _ in range(4000):
        drawn = []
        for copy, key in enumerate(rng.choices(keys, k=len(keys))):
            drawn += [(copy, *pair[1:]) for pair in radios[key]]  # a radio drawn twice counts as two
        a, b = measure(drawn, first), measure(drawn, second)
        if a is not None and b is not None:
            results.append(a - b)
    results.sort()
    return results[int(0.05 * len(results))], results[int(0.95 * len(results))]


def score(db, skip_eval, args):
    cache = np.load(args.cache)
    unit, plays = skip_eval.load_features(db), skip_eval.load_plays(db)
    picked, drawn, artist_pairs = needed_songs(db, skip_eval)
    have = {int(k.split("/")[0]) for k in cache.files}

    print("## Sanity checks (cosine distance)")
    rng = random.Random(SEED)
    others = [(a, b) for a, b in (rng.sample([s for s in drawn if s in have], 2) for _ in range(2000))]
    same = [cosine(cache["%d/window0" % s], cache["%d/window1" % s]) for s in sorted(have)]
    far = [cosine(cache["%d/window0" % a], cache["%d/window1" % b]) for a, b in others]
    wins = skip_eval.auc(far, same)
    print("same song, two 30 s windows: median %.3f, mean %.3f (%d songs)" % (
        statistics.median(same), statistics.fmean(same), len(same)))
    print("two random songs, same windows: median %.3f, mean %.3f" % (statistics.median(far), statistics.fmean(far)))
    print("a random pair is farther than a same-song pair in %.0f %% of comparisons" % (100 * wins))
    artist = [cosine(cache["%d/body" % a], cache["%d/body" % b]) for a, b in artist_pairs if a in have and b in have]
    body = [cosine(cache["%d/body" % a], cache["%d/body" % b]) for a, b in others]
    print("same artist, body: median %.3f, mean %.3f (%d pairs); random pairs: median %.3f, mean %.3f" % (
        statistics.median(artist), statistics.fmean(artist), len(artist),
        statistics.median(body), statistics.fmean(body)))
    print("a random pair is farther than a same-artist pair in %.0f %% of comparisons" % (
        100 * skip_eval.auc(body, artist)))

    moods = [n for n in ("mood_" + m for m in MOODS) if "%d/%s" % (min(have), n) in cache.files]
    print("\n## Mood head scores, mean over the body (percentiles 5, 25, 50, 75, 95; share above 0.5)")
    for label, songs in (("random library songs", [s for s in drawn if s in have]), ("all embedded", sorted(have))):
        for name in moods:
            v = [float(cache["%d/%s" % (s, name)]) for s in songs]
            print("%-20s %-16s n=%d  %s  %.0f %%" % (
                label, name, len(v), " ".join("%.2f" % skip_eval.percentile(v, p) for p in (5, 25, 50, 75, 95)),
                100 * statistics.fmean(x > 0.5 for x in v)))

    # Radio pairs as skip_eval builds them, carrying the song id next to its features.
    tagged = {song: {**values, "id": song} for song, values in unit.items()}
    pairs = skip_eval.radio_pairs(plays, tagged, 0)

    def now(a, b):
        return math.sqrt(sum((w * (a[n] - b[n])) ** 2 for n, w in skip_eval.WEIGHTS.items()))

    def model(key, distance):
        return lambda a, b: distance(cache["%d/%s" % (a["id"], key)], cache["%d/%s" % (b["id"], key)])

    gaps = {"loudness gap": lambda a, b: abs(a["level"] - b["level"]), "today's distance": now}
    print("\n## Radio")
    print("all picks with profiles: %d in %d radios" % (len(pairs), len({p[0] for p in pairs})))
    for name, gap in gaps.items():
        report(skip_eval, pairs, name, lambda p, g=gap: g(p[1], p[2]))

    gaps["embedding, body"] = model("body", cosine)
    gaps["embedding, whole song"] = model("whole", cosine)
    for name in moods:
        gaps[name + " gap"] = model(name, lambda a, b: abs(float(a) - float(b)))
    if "%d/%s" % (min(have), THEMES) in cache.files:
        gaps["moodtheme distance"] = model(THEMES, cosine)
    pairs = [p for p in pairs if p[1]["id"] in have and p[2]["id"] in have]
    skipped = sum(p[3].skipped for p in pairs)
    print("\npicks with every measure: %d in %d radios, %d skipped" % (len(pairs), len({p[0] for p in pairs}), skipped))
    measures = {name: (lambda p, g=gap: g(p[1], p[2])) for name, gap in gaps.items()}
    both = [ranks([measures[n](p) for p in pairs]) for n in ("loudness gap", "embedding, body")]
    averaged = {id(p[3]): (a + b) / 2 for p, a, b in zip(pairs, *both)}
    measures["rank average loudness+embedding"] = lambda p: averaged[id(p[3])]
    measures = {name: stored(pairs, gap) for name, gap in measures.items()}  # the redraws ask millions of times
    for name, gap in measures.items():
        report(skip_eval, pairs, name, gap)
    print("measures tried on radio: %d" % len(measures))

    def pooled(sample, gap):
        return skip_eval.auc([gap(p) for p in sample if p[3].skipped], [gap(p) for p in sample if not p[3].skipped])

    def same_radio(sample, gap):
        return within(sample, gap)[0]

    loud = measures["loudness gap"]
    print("\nPaired differences against the loudness gap (90 % range, whole radios redrawn)")
    for name in ("embedding, body", "embedding, whole song", "rank average loudness+embedding", "today's distance"):
        for label, measure in (("all picks", pooled), ("same radio", same_radio)):
            gap = measures[name]
            print("  %-32s %-10s %+.2f  (%+.2f to %+.2f)" % (
                name, label, measure(pairs, gap) - measure(pairs, loud), *paired_range(pairs, gap, loud, measure)))
    a = [loud(p) for p in pairs]
    b = [measures["embedding, body"](p) for p in pairs]
    print("\nloudness gap against embedding distance: Pearson %.2f, Spearman %.2f" % (
        np.corrcoef(a, b)[0, 1], np.corrcoef(ranks(a), ranks(b))[0, 1]))

    print("\n## Mixes")
    mixes = mix_picks(db, plays, tagged)
    day = 86_400_000
    mixed = [
        ((mix, play.at // day), [tagged[s] for s in seeds], tagged[play.song], play)
        for mix, seeds, play in mixes if play.song in have and all(s in have for s in seeds)
    ]
    keys = {k: i for i, k in enumerate(sorted({p[0] for p in mixed}))}
    mixed = [(keys[p[0]], *p[1:]) for p in mixed]
    skipped = sum(p[3].skipped for p in mixed)
    print("%d picks not chosen by hand, %d skipped, %d kept, in %d mix-days" % (
        len(mixed), skipped, len(mixed) - skipped, len(keys)))
    if len(mixed) >= 20 and 5 <= skipped <= len(mixed) - 5:
        for name, gap in gaps.items():
            report(skip_eval, mixed, name, lambda p, g=gap: statistics.fmean(g(seed, p[2]) for seed in p[1]))


def stored(pairs, gap):
    """The gap of each pick computed once, looked up by its play."""
    values = {id(p[3]): gap(p) for p in pairs}
    return lambda p: values[id(p[3])]


def report(skip_eval, pairs, name, gap):
    value = skip_eval.auc([gap(p) for p in pairs if p[3].skipped], [gap(p) for p in pairs if not p[3].skipped])
    random.seed(SEED)  # the same redrawn radios for every measure
    low, high = skip_eval.by_radio_range(pairs, gap)
    same, count = within(pairs, gap)
    print("  %-32s AUC %.2f (%.2f to %.2f) | same radio %s (%d comparisons)" % (
        name, value, low, high, "%.2f" % same if same is not None else "-", count))


def timing(db, skip_eval, args):
    picked, _, _ = needed_songs(db, skip_eval)
    paths, _ = paths_and_bodies(db)
    found = [p for p in (os.path.join(args.songs, paths[s]) for s in sorted(picked)) if os.path.isfile(p)]
    models = Models(args.models)
    models.embed(mel_patches(decode(found[0])))  # warm-up
    rows = []
    for path in random.Random(SEED).sample(found, TIMED_SONGS):
        t0 = time.perf_counter()
        audio = decode(path)
        t1 = time.perf_counter()
        patches = mel_patches(audio)
        t2 = time.perf_counter()
        models.scores(models.embed(patches))
        t3 = time.perf_counter()
        rows.append((t1 - t0, t2 - t1, t3 - t2, t3 - t0, len(audio) / SAMPLE_RATE))
    medians = [statistics.median(column) for column in zip(*rows)]
    print("median of %d songs (%.0f s of audio): decode %.2f s, mel %.2f s, model and heads %.2f s, total %.2f s" % (
        len(rows), medians[4], *medians[:4]))
    songs = db.execute("SELECT count(*) FROM song WHERE in_library = 1").fetchone()[0]
    print("%d songs at the median total: %.1f h in one process on this machine" % (songs, songs * medians[3] / 3600))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("command", choices=("list", "embed", "score", "time"))
    parser.add_argument("backup", help="a phone backup .tar or a music.db")
    parser.add_argument("--files", help="list: where to write the paths")
    parser.add_argument("--songs", help="folder with the copied songs")
    parser.add_argument("--models", help="folder with the models")
    parser.add_argument("--cache", help="embeddings file (.npz)")
    parser.add_argument("--skip-eval", default=os.path.dirname(os.path.abspath(__file__)))
    args = parser.parse_args()
    sys.dont_write_bytecode = True
    sys.path.append(args.skip_eval)
    import skip_eval

    if args.command in ("embed", "time"):
        import essentia

        essentia.log.infoActive = essentia.log.warningActive = False
    with tempfile.TemporaryDirectory() as folder:
        db = open_db(args.backup, folder)
        try:
            if args.command == "list":
                picked, drawn, pairs = needed_songs(db, skip_eval)
                songs = picked | set(drawn) | {s for pair in pairs for s in pair}
                paths = dict(db.execute("SELECT id, path FROM song"))
                with open(args.files, "w") as out:
                    out.writelines(paths[s] + "\n" for s in sorted(songs))
                print("%d songs listed" % len(songs))
            else:
                {"embed": embed, "score": score, "time": timing}[args.command](db, skip_eval, args)
        finally:
            db.close()


if __name__ == "__main__":
    main()
