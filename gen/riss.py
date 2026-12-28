"""Innenwelten der Risse: je Kataklysmus drei Ebenen (hinten, Mitte, vorn), 128 x 128 Pixel, 16 Pixel = 1 Block.

    python riss.py [vorschau.png]

Form und Rand des Risses rechnet client/RissZeichner, hier entsteht nur, was man durch ihn hindurch sieht. Die hintere Ebene ist
deckend und waagrecht nahtlos, die beiden anderen haben Loecher und sind rundum nahtlos.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

HIER = os.path.dirname(os.path.abspath(__file__))
ZIEL = os.path.join(HIER, "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures", "entity", "riss")
N = 128
Y, X = np.mgrid[0:N, 0:N]


def rgb(c):
    c = c.lstrip("#")
    return [int(c[i:i + 2], 16) for i in (0, 2, 4)]


def rauschen(sx, sy, saat):
    """Weiches Rauschen, rundum nahtlos; sx, sy = Groesse der Flecken in Pixeln (Teiler von 128)."""
    nx, ny = N // sx, N // sy
    g = np.random.default_rng(saat).random((ny, nx))
    u, v = X / sx, Y / sy
    i, j = u.astype(int), v.astype(int)
    a, b = u - i, v - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    f = lambda q, p: g[p % ny, q % nx]
    return (f(i, j) * (1 - a) + f(i + 1, j) * a) * (1 - b) + (f(i, j + 1) * (1 - a) + f(i + 1, j + 1) * a) * b


def wolken(s, saat):
    return rauschen(s, s, saat) * 0.55 + rauschen(s // 2, s // 2, saat + 1) * 0.3 + rauschen(s // 4, s // 4, saat + 2) * 0.15


def stufen(v, farben):
    """Werte 0 bis 1 auf wenige Toene."""
    f = np.array([rgb(c) for c in farben], np.uint8)
    return f[np.clip((v * len(farben)).astype(int), 0, len(farben) - 1)]


def voll(farbe):
    return np.dstack([farbe, np.full((N, N), 255, np.uint8)]).astype(np.uint8)


def leer():
    return np.zeros((N, N, 4), np.uint8)


def male(b, maske, farbe):
    b[maske] = rgb(farbe) + [255] if isinstance(farbe, str) else np.dstack([farbe, np.full((N, N), 255, np.uint8)])[maske]
    return b


def bergkette(b, hoehe, weit, saat, farbe, zackig=6):
    r = np.random.default_rng(saat)
    ph = r.random(4) * 6.28
    x = np.arange(N) * 2 * math.pi / N
    h = hoehe - weit * (np.abs(np.sin(x * 1.5 + ph[0])) * 0.6 + np.abs(np.sin(x * 4 + ph[1])) * 0.3 + np.abs(np.sin(x * zackig + ph[2])) * 0.2)
    m = Y > np.round(h)[None, :]
    return male(b, m, farbe), np.round(h).astype(int)


def punkte(b, zahl, saat, formen, farben):
    r = np.random.default_rng(saat)
    for i in range(zahl):
        x, y = r.integers(0, N, 2)
        for dx, dy in formen[i % len(formen)]:
            b[(y + dy) % N, (x + dx) % N] = rgb(farben[i % len(farben)]) + [255]
    return b


P1, P2, PLUS = [(0, 0)], [(0, 0), (1, 0), (0, 1), (1, 1)], [(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]


def ewiger_winter():
    """Polarlicht ueber einer Eiswueste, davor treibt der Schnee."""
    v = np.clip((Y - 20) / 95 + (wolken(32, 3) - 0.5) * 0.25, 0, 0.999)
    a = voll(stufen(v, ("#071a2c", "#0b2740", "#123a58", "#1f5a7c", "#4a90ae")))
    for i, (h, c1, c2) in enumerate(((44, "#2fd6b0", "#9cf5dc"), (58, "#3aa8d8", "#a5e6f7"))):
        m = h + 7 * np.sin(X * 2 * math.pi / N + i * 2) + 3 * np.sin(X * 6 * math.pi / N + i)
        faeden = rauschen(4, 32, 20 + i)
        d = m - Y
        male(a, (d > 0) & (d < 5 + faeden * 20) & (faeden > 0.32), c1)
        male(a, (d > 0) & (d < 2 + faeden * 5), c2)
    punkte(a[:40], 0, 1, [P1], ["#ffffff"])
    r = np.random.default_rng(4)
    for _ in range(40):
        a[r.integers(0, 50), r.integers(0, N), :3] = rgb("#d8f0ff")
    _, h = bergkette(a, 92, 22, 5, "#6fa9c4")
    male(a, (Y > h[None, :]) & (Y < h[None, :] + 4 + (X * 7 % 5)), "#e6f7fc")
    _, h = bergkette(a, 108, 14, 9, "#b7dbea", 9)
    male(a, (Y > h[None, :]) & (Y < h[None, :] + 2), "#ffffff")
    n = wolken(32, 7)
    b = leer()
    male(b, rauschen(32, 4, 8) > 0.8, "#cfeaf4")
    c = punkte(leer(), 90, 10, [P2, P1, PLUS, P1], ["#ffffff", "#dff5fc"])
    return a, b, c


def aschesommer():
    """Glutrote Schmiede unter Rauch, Funken steigen auf."""
    v = np.clip(1 - (Y - 8) / 118 + (wolken(32, 13) - 0.5) * 0.4, 0, 0.999)[::1]
    a = voll(stufen(1 - v, ("#1c0a0a", "#38100c", "#6a1c0c", "#a8360e", "#e2661a", "#ffa63a", "#ffd978")))
    r = np.random.default_rng(15)
    for x, w, h, c in ((8, 12, 58, "#2a0d0c"), (30, 8, 74, "#3d120d"), (52, 16, 50, "#1f0a0b"), (78, 9, 68, "#3d120d"), (98, 14, 56, "#2a0d0c")):
        o = N - h + 10
        male(a, (X >= x) & (X < x + w) & (Y > o + ((X - x) * 5 % 7)), c)
        for _ in range(4):
            fx, fy = x + 2 + int(r.integers(0, max(1, w - 5))), o + 12 + int(r.integers(0, 40))
            a[fy:fy + 4, fx:fx + 2, :3] = rgb("#ffb347")
    n = wolken(64, 17)
    b = leer()
    male(b, n > 0.56, "#2b1514")
    male(b, n > 0.63, "#1a0c0d")
    c = punkte(leer(), 110, 18, [P1, P1, P2, [(0, 0), (0, 1)]], ["#ffd25c", "#ff8a24", "#fff0b0"])
    return a, b, c


def wirbel(arme, dreh, saat, stoer=0.35):
    dx, dy = X - 63.5, Y - 63.5
    r = np.hypot(dx, dy)
    w = np.arctan2(dy, dx)
    return 0.5 + 0.5 * np.sin(arme * w + dreh * np.log(r + 3) + (wolken(32, saat) - 0.5) * 6 * stoer), r


def sturmfront():
    """Blick von oben ins Auge: Wolkenarme drehen sich um einen hellen Punkt. Alle Ebenen kreisen um die Bildmitte."""
    s, r = wirbel(3, 7.0, 23)
    v = np.clip(s * 0.62 + (1 - r / 64) * 0.35, 0, 0.999)
    a = voll(stufen(v, ("#0b1420", "#15263a", "#223c56", "#365a78", "#5784a2", "#8fb6cc")))
    male(a, r < 7, "#dff3ff")
    male(a, r < 4, "#ffffff")
    s2, _ = wirbel(3, 7.0, 27, 0.5)
    b = leer()
    male(b, (s2 > 0.9) & (r > 9), "#a9c9da")
    male(b, (s2 > 0.965) & (r > 9), "#dcebf2")
    c = leer()
    z = np.random.default_rng(29)
    for i in range(4):
        w, x, y = i * math.pi / 2 + 0.5, 63.5, 63.5
        x += math.cos(w) * 8
        y += math.sin(w) * 8
        for k in range(26):
            w += z.uniform(-0.75, 0.75)
            for _ in range(3):
                x += math.cos(w)
                y += math.sin(w)
                if 0 <= int(x) < N and 0 <= int(y) < N:
                    c[int(y), int(x)] = [255, 255, 255, 255]
                    if 0 <= int(x) + 1 < N:
                        c[int(y), int(x) + 1] = rgb("#93d8ff") + [255]
            w += (i * math.pi / 2 + 0.5 - w) * 0.4
    return a, b, c


def wucherung():
    """Warmes Licht hinter Riesenstaengeln, Pollen schweben."""
    d = np.hypot((X - 63.5) * 0.9, Y - 56)
    v = np.clip(1 - d / 78 + (wolken(32, 33) - 0.5) * 0.22, 0, 0.999)
    a = voll(stufen(v, ("#10301c", "#1c4a22", "#35702a", "#6c9a2e", "#b4c94a", "#f2e27a", "#fff6c0")))
    r = np.random.default_rng(35)
    for x, b, c in ((14, 4, "#1c4a22"), (34, 3, "#2a5c26"), (88, 5, "#1c4a22"), (110, 3, "#2a5c26")):
        m = x + 4 * np.sin(Y / 17 + x)
        male(a, np.abs(X - m) < b / 2 + Y / 60, c)
        for y in range(20, N, 22):
            s = 1 if (y // 22) % 2 else -1
            bx = x + 4 * math.sin(y / 17 + x) + s * 7
            male(a, ((X - bx) / 8) ** 2 + ((Y - y - s * (X - bx) * 0.3) / 3) ** 2 < 1, c)
    b = leer()
    for i, x in enumerate((6, 27, 49, 70, 95, 117)):
        m = x + 2.5 * np.sin(Y * 2 * math.pi / N * 2 + i)
        male(b, np.abs(X - m) < 1.1, "#24521f")
        for y in range(i * 5 % 16, N, 16):
            s = 1 if (y // 16 + i) % 2 else -1
            for dx, dy in ((1, 0), (2, 0), (3, -1), (2, 1), (3, 0), (4, -1), (4, 0)):
                b[(y + dy) % N, int(x + 2.5 * math.sin(y * 4 * math.pi / N + i) + s * dx) % N] = rgb("#4f8a2c") + [255]
            if (y // 16 + i) % 4 == 0:
                for dx, dy in PLUS:
                    b[(y + 4 + dy) % N, int(x + dx + s * 2) % N] = rgb("#ee6f9d" if dx or dy else "#ffe27a") + [255]
    c = punkte(leer(), 80, 37, [P1, P2, P1], ["#fff6c0", "#ffe27a", "#d8f08a"])
    return a, b, c


def ewige_nacht():
    """Fast nichts: Ringe, die nach innen fallen, wenige Sterne und ein Auge, das sich oeffnet (vordere Ebene)."""
    d = np.hypot(X - 63.5, Y - 63.5) + (wolken(32, 43) - 0.5) * 9
    v = np.clip(0.1 + 0.30 * (np.sin(d * 0.42) > 0.72) + d / 170, 0, 0.999)
    a = voll(stufen(v, ("#030208", "#080512", "#100a20", "#1b1236", "#2b1c52")))
    b = punkte(leer(), 46, 45, [P1, P1, P1, PLUS], ["#7d5cc4", "#c9a6ff", "#4a3580"])
    c = leer()
    # Ein einziges grosses Auge mit Schlitz, dazu weit weg ein paar kleine Paare
    dx, dy = np.abs(X - 63.5), np.abs(Y - 60.5)
    lid = 8.5 * (1 - (dx / 13) ** 1.5)
    for rand, farbe in ((0, "#5b2f96"), (1.6, "#a567e0"), (3.4, "#f1d8ff")):
        male(c, (dx < 13) & (dy < lid - rand), farbe)
    male(c, (dx < 13) & (dy < lid - 1.6) & (dx < 2.6 - dy * 0.28), "#0b0418")
    for x, y in ((30, 34), (100, 88), (62, 98), (92, 26)):
        for s in (-2, 2):
            c[y:y + 2, x + s:x + s + 2] = rgb("#c9a6ff") + [255]
    return a, b, c


def main():
    os.makedirs(ZIEL, exist_ok=True)
    reihe = []
    for f in (ewiger_winter, aschesommer, sturmfront, wucherung, ewige_nacht):
        e = f()
        misch = e[0].copy()
        for i, b in enumerate(e):
            Image.fromarray(b, "RGBA").save(os.path.join(ZIEL, "%s_%d.png" % (f.__name__, i)))
            m = b[..., 3] > 0
            if f.__name__ != "sturmfront" or i < 2:
                misch[m] = b[m]
        reihe.append(np.hstack([e[0], misch]))
    Image.fromarray(np.full((4, 4, 4), 255, np.uint8), "RGBA").save(os.path.join(ZIEL, "weiss.png"))
    if len(sys.argv) > 1:
        b = Image.fromarray(np.vstack(reihe), "RGBA").convert("RGB")
        b.resize((b.width * 3, b.height * 3), 0).save(sys.argv[1])


if __name__ == "__main__":
    main()
