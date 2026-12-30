#!/usr/bin/env python3
"""Offline experiment: does a tempo+phase fit over the whole song beat the stored beat grid?

  beat_grid_eval.py SAMPLE_CSV PROFILES_JSONL MUSIC_ROOT

Needs numpy and ffmpeg. Read only on its inputs. Output names songs by sample row number only.
All parameters are constants below, fixed before the first run on real songs; nothing is tuned per song.

There are no labelled beat times, so beat error is measured against a local reference taken from the
song's own onsets (finer framing than the fit uses). This is weaker than hand-labelled beats.
"""
import csv, json, subprocess, sys, time
import numpy as np

SR = 22050
FFT, HOP = 1024, 512          # as HandBuiltProfilerV1: what "today" and the fits see
REF_FFT, REF_HOP = 512, 128   # reference: 5.8 ms per frame
SPAN = 0.01                   # fits search stored tempo +- 1 %
STEP_BPM = 0.01               # Fourier fit step (then parabolic refine)
COMB_STEP_BPM = 0.005
COMB_STEP_S = 0.005
COMB_SIGMA_S = 0.020
REF_HALF_S = 8.0              # reference window: checkpoint +- 8 s
REF_SPAN = 0.02               # local tempo search +- 2 %
ANCHOR_S = 30.0               # outro anchor window: the 30 s before the outro
OUTRO_BACK_S = 15.0           # "near outro" checkpoint: middle of the click-check window
LIMIT_MS = 40.0


def decode(path):
    cmd = ["ffmpeg", "-v", "error", "-nostdin", "-i", path, "-map", "0:a:0", "-ac", "1",
           "-ar", str(SR), "-f", "f32le", "-"]
    return np.frombuffer(subprocess.run(cmd, check=True, stdout=subprocess.PIPE).stdout, np.float32)


def flux(x, fft, hop):
    """Log-magnitude spectral flux, one value per frame."""
    win = 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(fft) / fft)
    n = 1 + (len(x) - fft) // hop
    out = np.zeros(n)
    prev = None
    for a in range(0, n, 2000):
        idx = np.arange(a, min(n, a + 2000))[:, None] * hop + np.arange(fft)
        mag = np.log1p(10 * np.abs(np.fft.rfft(x[idx] * win, axis=1)))
        mag[:, 0] = 0
        full = np.vstack([mag[:1] if prev is None else prev, mag])
        out[a:a + len(mag)] = np.maximum(np.diff(full, axis=0), 0).sum(axis=1)
        prev = mag[-1:]
    return out


def detrend(y, fps):
    half = int(round(fps)) // 2
    pre = np.concatenate([[0], np.cumsum(y)])
    i = np.arange(len(y))
    lo, hi = np.maximum(0, i - half), np.minimum(len(y), i + half + 1)
    return np.maximum(0, y - (pre[hi] - pre[lo]) / (hi - lo))


def times(n, fft, hop):
    return (np.arange(n) * hop + fft) / SR   # frame ends, the app's convention


def fourier(y, t, bpms):
    out = np.empty(len(bpms), complex)
    for a in range(0, len(bpms), 32):
        out[a:a + 32] = np.exp(-2j * np.pi * np.outer(bpms[a:a + 32] / 60, t)) @ y
    return out


def fourier_fit(y, t, bpm0):
    """Variant A: tempo maximising |F(tempo)| + 0.5 |F(2 tempo)|, phase of the fundamental."""
    bpms = np.arange(bpm0 * (1 - SPAN), bpm0 * (1 + SPAN) + STEP_BPM, STEP_BPM)
    score = np.abs(fourier(y, t, bpms)) + 0.5 * np.abs(fourier(y, t, 2 * bpms))
    k = int(score.argmax())
    bpm = bpms[k]
    if 0 < k < len(bpms) - 1:
        l, m, r = score[k - 1:k + 2]
        if l - 2 * m + r < 0:
            bpm += STEP_BPM * 0.5 * (l - r) / (l - 2 * m + r)
    c = fourier(y, t, np.array([bpm]))[0]
    period = 60 / bpm
    return bpm, (-np.angle(c) / (2 * np.pi) % 1) * period


def smooth(y, fps, sigma):
    r = int(3 * sigma * fps) + 1
    k = np.exp(-0.5 * (np.arange(-r, r + 1) / (sigma * fps)) ** 2)
    return np.convolve(y, k / k.sum(), mode="same")


def comb_scores(s, t, period, phases):
    """Mean smoothed envelope at the beat times of each phase."""
    beats = np.arange(int(np.floor(t[0] / period)) - 1, int(t[-1] / period) + 1) * period
    at = phases[:, None] + beats[None, :]
    inside = (at >= t[0]) & (at <= t[-1])
    v = np.interp(at, t, s) * inside
    return v.sum(axis=1) / np.maximum(1, inside.sum(axis=1))


def comb_best(s, t, bpms):
    best = (-1.0, 0.0, 0.0)
    for bpm in bpms:
        period = 60 / bpm
        phases = np.arange(0, period, COMB_STEP_S)
        sc = comb_scores(s, t, period, phases)
        k = int(sc.argmax())
        if sc[k] > best[0]:
            best = (sc[k], bpm, phases[k])
    return best


def comb_fit(y, t, fps, bpm0):
    """Variant B: tempo and phase maximising the mean onset strength on the beats."""
    s = smooth(y, fps, COMB_SIGMA_S)
    bpms = np.arange(bpm0 * (1 - SPAN), bpm0 * (1 + SPAN) + COMB_STEP_BPM, COMB_STEP_BPM)
    _, bpm, phase = comb_best(s, t, bpms)
    return bpm, phase


def nearest_beat(first, period, at):
    return first + np.round((at - first) / period) * period


def wrap(d, period):
    return (d + period / 2) % period - period / 2


def anchored(y, t, fps, bpm, first, outro):
    """Variant C: B's grid near 0:30, plus a second anchor in the 30 s before the outro."""
    s = smooth(y, fps, COMB_SIGMA_S)
    m = (t >= outro - ANCHOR_S) & (t <= outro)
    period = 60 / bpm
    phases = np.arange(0, period, COMB_STEP_S)
    ph = phases[int(comb_scores(s[m], t[m], period, phases).argmax())]
    a1 = nearest_beat(first, period, 30.0)
    a2 = nearest_beat(ph, period, outro - ANCHOR_S / 2)
    k = round((a2 - a1) / period)
    if k <= 0:
        return bpm, first
    return 60 * k / (a2 - a1), a1


def reference(ry, rt, at, bpm0, lag):
    """Local beat grid from the onsets in at +- 8 s: (a beat time, period, contrast)."""
    m = (rt >= at - REF_HALF_S) & (rt <= at + REF_HALF_S)
    s = smooth(ry, SR / REF_HOP, COMB_SIGMA_S)[m]
    bpms = np.arange(bpm0 * (1 - REF_SPAN), bpm0 * (1 + REF_SPAN) + 0.05, 0.05)
    score, bpm, phase = comb_best(s, rt[m], bpms)
    return phase - lag, 60 / bpm, score / max(1e-12, s.mean())


def click_lag(fft=REF_FFT, hop=REF_HOP):
    """Constant delay of an envelope behind a true onset, measured on synthetic noise bursts."""
    x = np.zeros(SR * 20, np.float32)
    rng = np.random.default_rng(1)
    onsets = np.arange(1.0, 19.0, 0.4137)
    n = int(SR * 0.05)
    for o in onsets:
        a = int(round(o * SR))
        x[a:a + n] += (0.5 * rng.standard_normal(n) * np.exp(-np.arange(n) / SR * 90)).astype(np.float32)
    y = flux(x, fft, hop)
    t = times(len(y), fft, hop)
    d = []
    for o in onsets:
        m = (t > o - 0.1) & (t < o + 0.1)
        d.append(t[m][y[m].argmax()] - o)
    return float(np.median(d))


def main(sample, jsonl, root):
    stored = {}
    with open(jsonl) as f:
        f.readline()
        for line in f:
            d = json.loads(line)
            if len(d["fixed"]) == 33:
                stored[d["path"]] = d["fixed"]
    with open(sample) as f:
        rows = list(csv.DictReader(f))
    lag = click_lag()
    methods = ["today", "A fourier", "B comb", "C comb+anchor"]
    res = []
    for n, r in enumerate(rows, 1):
        fx = stored[r["path"]]
        bpm0, first0 = float(fx[9]), float(fx[8])
        x = decode(f"{root}/{r['path']}")
        dur = len(x) / SR
        outro = min(float(fx[31]) or dur, float(fx[32]) or dur)

        clock = time.perf_counter()
        y = detrend(flux(x, FFT, HOP), SR / HOP)
        t = times(len(y), FFT, HOP)
        t_env = time.perf_counter() - clock
        grids, secs = {"today": (bpm0, first0)}, {"today": 0.0}
        for name, fit in (("A fourier", lambda: fourier_fit(y, t, bpm0)),
                          ("B comb", lambda: comb_fit(y, t, SR / HOP, bpm0))):
            clock = time.perf_counter()
            grids[name] = fit()
            secs[name] = t_env + time.perf_counter() - clock
        clock = time.perf_counter()
        grids["C comb+anchor"] = anchored(y, t, SR / HOP, *grids["B comb"], outro)
        secs["C comb+anchor"] = secs["B comb"] + time.perf_counter() - clock

        # replication check: the app's 0.1 BPM scan on this envelope, next to the stored tempo
        near = np.arange(round(bpm0 * 10) - 20, round(bpm0 * 10) + 21) / 10
        own = near[(np.abs(fourier(y, t, near)) + 0.5 * np.abs(fourier(y, t, 2 * near))).argmax()]

        ry = detrend(flux(x, REF_FFT, REF_HOP), SR / REF_HOP)
        rt = times(len(ry), REF_FFT, REF_HOP)
        points = [30.0, dur / 2, outro - OUTRO_BACK_S]
        refs = [reference(ry, rt, p, bpm0, lag) for p in points]
        err = {}
        for name, (bpm, first) in grids.items():
            period = 60 / bpm
            err[name] = []
            for p, (rb, rp, _) in zip(points, refs):
                beat = nearest_beat(first, period, p)
                err[name].append(1000 * wrap(beat - nearest_beat(rb, rp, beat), rp))
        res.append(dict(n=n, bpm0=bpm0, own=own, dur=dur, grids=grids, secs=secs, err=err,
                        contrast=[c for _, _, c in refs], true=float(r["true_bpm"]),
                        ok=r["tempo_ok"], beat_ok=r["beat_ok"]))
        print(f"song {n:2d} {dur:4.0f}s bpm {bpm0:6.1f} | " + " | ".join(
            f"{m[0]} {grids[m][0]:8.3f} " + "/".join(f"{e:+4.0f}" for e in err[m]) for m in methods)
            + " | contrast " + "/".join(f"{c:.1f}" for _, _, c in refs), flush=True)
    report(res, methods, lag)
    post_hoc(res, methods)


def post_hoc(res, methods):
    """Added after the first run. B minus the fit framing's own delay (from synthetic bursts, not from songs), and
    the error between two songs (outgoing at its outro, incoming at 0:30), where any constant delay cancels."""
    late = click_lag(FFT, HOP)
    print(f"\n== post hoc ==\nfit framing delay on synthetic bursts {1000 * late:.1f} ms")
    e = np.array([r["err"]["B comb"] for r in res])
    e = np.array([[wrap(v - 1000 * late, 60000 / r["grids"]["B comb"][0]) for v in row] for r, row in zip(res, e)])
    a = np.abs(e)
    print("B delay removed: " + "; ".join(f"{w} {q(a[:, i])} <40: {int((a[:, i] < LIMIT_MS).sum())}"
          for i, w in enumerate(["0:30", "middle", "outro"])) + f"; all three <40: {int((a < LIMIT_MS).all(axis=1).sum())}")
    for i, w in enumerate(["0:30", "middle", "outro"]):
        d = a[:, i] - np.abs([r["err"]["today"][i] for r in res])
        print(f"  paired - today @{w}: median {np.median(d):+.0f} [{d.min():+.0f}..{d.max():+.0f}], "
              f"better>10ms {int((d < -10).sum())}, worse>10ms {int((d > 10).sum())}")
    for m in methods:
        out = np.array([r["err"][m][2] for r in res])
        inc = np.array([r["err"][m][0] for r in res])
        d = np.abs(out[:, None] - inc[None, :])[~np.eye(len(res), dtype=bool)]
        print(f"pair error {m:14s} median {np.median(d):.0f} ms, p75 {np.percentile(d, 75):.0f}, "
              f"<40 ms: {100 * np.mean(d < LIMIT_MS):.0f} %")
    drift = [210000 * abs(r["grids"]["B comb"][0] - r["bpm0"]) / r["bpm0"] for r in res]
    print(f"drift by 3:30 implied by stored vs B tempo: median {np.median(drift):.0f} ms, max {max(drift):.0f}, "
          f"over 40 ms: {sum(v > 40 for v in drift)}")


def q(a):
    a = np.asarray(a, float)
    return f"{np.median(a):.0f} [{np.percentile(a, 25):.0f}-{np.percentile(a, 75):.0f}, max {a.max():.0f}]"


def report(res, methods, lag):
    where = ["0:30", "middle", "outro"]
    print(f"\nreference lag removed {1000 * lag:.1f} ms; songs {len(res)}")
    print("own 0.1 BPM scan equals stored tempo:", sum(abs(r["own"] - r["bpm0"]) < 0.05 for r in res),
          "; within 0.1:", sum(abs(r["own"] - r["bpm0"]) < 0.15 for r in res))
    contrast = np.array([min(r["contrast"]) for r in res])
    subsets = [("all", res), ("strong onsets (min contrast >= median)",
                              [r for r, c in zip(res, contrast) if c >= np.median(contrast)]),
               ("owner heard today's grid on beat", [r for r in res if r["beat_ok"] == "y"]),
               ("owner heard it off beat", [r for r in res if r["beat_ok"] == "n"])]
    for title, sub in subsets:
        print(f"\n== {title}: {len(sub)} songs ==")
        for m in methods:
            e = np.abs([r["err"][m] for r in sub])
            signed = np.array([r["err"][m] for r in sub])
            print(f"{m:14s} " + "; ".join(
                f"{w} {q(e[:, i])} <40: {int((e[:, i] < LIMIT_MS).sum())}" for i, w in enumerate(where))
                + f"; all three <40: {int((e < LIMIT_MS).all(axis=1).sum())}"
                + f"; signed median {np.median(signed):+.0f}")
        for m in methods[1:]:
            for i, w in enumerate(where):
                d = np.array([abs(r["err"][m][i]) - abs(r["err"]["today"][i]) for r in sub])
                print(f"  paired {m} - today @{w}: median {np.median(d):+.0f} [{d.min():+.0f}..{d.max():+.0f}],"
                      f" better>10ms {int((d < -10).sum())}, worse>10ms {int((d > 10).sum())}")
        # drift: change of the signed error from 0:30, free of any constant offset
        for m in methods:
            for i in (1, 2):
                period = [60000 / r["grids"][m][0] for r in sub]
                dr = [abs(wrap(r["err"][m][i] - r["err"][m][0], p)) for r, p in zip(sub, period)]
                print(f"  drift {m} 0:30->{where[i]}: {q(dr)} <40: {sum(v < 40 for v in dr)}")
    lab = [r for r in res if r["ok"] != "n"]
    print(f"\ntempo error vs tapped label (half/double folded), {len(lab)} songs, BPM")
    for m in methods:
        e = [min(abs(r["grids"][m][0] * k - r["true"]) for k in (0.5, 1, 2)) for r in lab]
        print(f"{m:14s} median {np.median(e):.3f} max {max(e):.2f} <=0.2: {sum(v <= 0.2 for v in e)}")
    move = [abs(r["grids"]["B comb"][0] - r["bpm0"]) for r in res]
    print("B tempo minus stored, BPM: median %.3f max %.3f; within 0.05: %d" %
          (np.median(move), max(move), sum(v <= 0.05 for v in move)))
    ab = [abs(r["grids"]["A fourier"][0] - r["grids"]["B comb"][0]) for r in res]
    print("A vs B tempo, BPM: median %.3f; within 0.05: %d" % (np.median(ab), sum(v <= 0.05 for v in ab)))
    for m in methods[1:]:
        s = [r["secs"][m] for r in res]
        print(f"seconds per song {m}: median {np.median(s):.2f} max {max(s):.2f}")


if __name__ == "__main__":
    main(*sys.argv[1:4])
