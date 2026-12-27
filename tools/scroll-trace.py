"""How far a page moved in every frame the app gave the phone's screen: scroll-trace.py <file of HV_SHOW_TRACE> [x0 x1 y0 y1] [-v]

Start the Mac with HV_SHOW_TRACE=/data/data/<package>/files/show.trace (debug builds), scroll a page whose rows all differ, pull the
file. A frame that comes 16.7 ms after the last and moves as far as the fingers did in that time is smooth; the numbers below are
how many are not. y0 y1: the rows of the page that scroll, as parts of the screen's height."""
import sys
import numpy as np


def frames(path):
    b = open(path, "rb").read()
    i = 0
    while i + 16 <= len(b):
        t, h = np.frombuffer(b, "<u8", 2, i)
        t, h = int(t), int(h)
        if i + 16 + 4 * h > len(b):
            break
        yield t / 1000, np.frombuffer(b, np.uint8, 4 * h, i + 16).reshape(4, h)
        i += 16 + 4 * h


def moved(a, b, reach):
    """Rows by which b's picture is a's moved up; 0 none, None not to be told."""
    if np.array_equal(a, b):
        return 0
    n = a.shape[1]
    q = a[:, reach:n - reach].astype(np.int16)
    e = np.array([np.abs(q - b[:, reach + d:n - reach + d]).mean() for d in range(-reach, reach + 1)])
    k = int(e.argmin())
    return -(k - reach) if e[k] < 0.35 * np.median(e) else None


def main():
    n = [float(x) for x in sys.argv[2:] if x != "-v"]
    y0, y1 = n[-2:] if n else (0.33, 0.74)
    F = list(frames(sys.argv[1]))
    T = [t for t, _ in F]
    P = [c[:, int(y0 * c.shape[1]):int(y1 * c.shape[1])] for _, c in F]
    D = [0] + [moved(a, b, a.shape[1] // 3) if a.shape == b.shape else None for a, b in zip(P, P[1:])]
    # One line for every stretch of movement with nothing for half a second around it.
    runs, last = [], None
    for k, d in enumerate(D):
        if d:
            if last is None or T[k] - last > 500:
                runs.append([])
            runs[-1].append(k)
            last = T[k]
    for r in runs:
        if len(r) < 8:
            continue
        gaps = np.diff([T[k] for k in r])
        s = np.array([abs(D[k]) / 16.7 for k in r[1:]])
        near = np.array([np.median(s[max(0, i - 3):i + 4]) for i in range(len(s))])
        ok = near > 0.15
        off = np.abs(s[ok] - near[ok]) / near[ok] if ok.any() else np.zeros(1)
        still = sum(1 for k in range(r[0], r[-1]) if D[k] == 0)
        print(f"{T[r[-1]] - T[r[0]]:6.0f} ms, {len(r)} moves by {sum(D[k] for k in r)} rows; apart: median {np.median(gaps):.1f} ms, over 25 ms "
              f"{100 * np.mean(gaps > 25):.0f} %, longest {gaps.max():.0f}; {still} frames without a move; a move is off its neighbours' by {100 * off.mean():.0f} %, "
              f"by more than half {100 * np.mean(off > 0.5):.0f} %; not told {sum(D[k] is None for k in range(r[0], r[-1]))}")
        if "-v" in sys.argv:
            print("   ", " ".join(f"{T[k] - T[r[0]]:.0f}:{D[k]}" for k in range(r[0], r[-1] + 1)))


main()
