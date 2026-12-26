"""Bilder fuer den bewegten Himmel der Arenen (client/Himmelsbilder.java).

    python himmel.py [vorschau.png]

Grobe Pixel und wenige Stufen, wie Wolken, Sonne und Mond in Minecraft. Hell gezeichnet: Die Farbe setzt der Code.
Wolken, Rauch und Glut sind kachelbar. Schreibt textures/environment/<name>.png.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

ZIEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'mod', 'src', 'main', 'resources', 'assets', 'kataklysmen', 'textures', 'environment')


def rauschen(n, felder, saat):
    """Kachelbares weiches Rauschen, gleichmaessig auf 0-1 verteilt. felder: Wellen (quer, laengs) von grob nach fein."""
    r = np.random.default_rng(saat)
    o, staerke = np.zeros((n, n)), 1.0
    for fx, fy in felder:
        z = r.random((fy, fx))
        x, y = np.arange(n) / n * fx, np.arange(n) / n * fy
        x0, y0 = np.floor(x).astype(int), np.floor(y).astype(int)
        tx, ty = x - x0, y - y0
        tx, ty = tx * tx * (3 - 2 * tx), (ty * ty * (3 - 2 * ty))[:, None]
        x1, y1 = (x0 + 1) % fx, (y0 + 1) % fy
        o += staerke * ((z[np.ix_(y0, x0)] * (1 - tx) + z[np.ix_(y0, x1)] * tx) * (1 - ty) + (z[np.ix_(y1, x0)] * (1 - tx) + z[np.ix_(y1, x1)] * tx) * ty)
        staerke *= 0.55
    rang = np.empty(n * n)
    rang[np.argsort(o, axis=None)] = np.arange(n * n)
    return (rang / (n * n)).reshape(n, n)


def stufen(a, werte):
    """Teilt 0-1 in gleich breite Stufen mit diesen Werten."""
    return np.array(werte, float)[np.clip((np.asarray(a) * len(werte)).astype(int), 0, len(werte) - 1)]


def speichern(name, hell, alpha):
    hell, alpha = np.broadcast_arrays(np.asarray(hell, float), np.asarray(alpha, float))
    h = np.clip(hell, 0, 255).astype(np.uint8)
    im = Image.fromarray(np.dstack([h, h, h, np.clip(alpha, 0, 255).astype(np.uint8)]), 'RGBA')
    os.makedirs(ZIEL, exist_ok=True)
    im.save(os.path.join(ZIEL, name + '.png'))
    return name, im


def kreis(n):
    """Abstand von der Mitte (1 = Rand) und Winkel."""
    y, x = np.mgrid[0:n, 0:n]
    x, y = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
    return np.hypot(x, y), np.arctan2(y, x)


def wolken():
    """Einzelne Wolken, wenige helle Bloecke wie in Vanilla."""
    n = rauschen(128, [(13, 16), (27, 31), (53, 61)], 4)
    return speichern('wolken', np.where(n > 0.80, 255, 238), np.where(n > 0.80, 235, np.where(n > 0.76, 150, 0)))


def rauch():
    """Dichte, laengs gezogene Schwaden."""
    n = rauschen(128, [(4, 7), (9, 15), (19, 31), (41, 53)], 11)
    return speichern('rauch', 175 + 80 * n, stufen(n, [0, 0, 40, 90, 140, 185, 215, 235, 245]))


def glut():
    """Nur die Raender der Schwaden aus rauch(): Dort leuchtet das Feuer von unten durch."""
    n = rauschen(128, [(4, 7), (9, 15), (19, 31), (41, 53)], 11)
    f = rauschen(128, [(17, 17), (43, 43)], 12)
    a = np.clip(1 - np.abs(n - 0.36) / 0.13, 0, 1) * (0.35 + 0.65 * f)
    return speichern('glut', 255, stufen(a, [0, 45, 90, 140, 190, 240]))


def wirbel():
    """Wolkenspirale mit freiem Auge in der Mitte."""
    n = 160
    r, w = kreis(n)
    dreh = 2.4 * np.log(np.maximum(r, 0.03))
    g = rauschen(256, [(12, 5), (24, 11), (48, 23)], 23)
    # Rauschen in Polarkoordinaten: quer der Winkel (dreimal herum), laengs der Abstand
    u = ((w + dreh) / (2 * math.pi) * 256).astype(int) % 256
    v = (np.clip(r, 0, 1) * 200).astype(int) % 256
    arme = 0.5 + 0.5 * np.sin(3 * (w + dreh))
    a = np.clip(0.55 * arme + 0.65 * g[v, u] - 0.12, 0, 1)
    a *= np.clip((r - 0.10) / 0.08, 0, 1) * np.clip((1 - r) / 0.35, 0, 1)
    return speichern('wirbel', 150 + 105 * arme * g[v, u] ** 0.5, stufen(a, [0, 40, 85, 130, 175, 210, 235, 245]))


def polarlicht():
    """Senkrechte Strahlen, unten hell mit fester Kante, nach oben verlaufend. Quer kachelbar."""
    b, h = 128, 32
    s = rauschen(128, [(9, 1), (21, 1), (47, 1)], 31)[0]
    v = 1 - (np.arange(h) + 0.5)[:, None] / h                       # 0 unten, 1 oben
    a = np.clip(1 - v / (0.55 + 0.45 * s), 0, 1) ** 1.1 * (0.45 + 0.55 * s)
    a = np.where(v < 0.07, a * 0.45, a)
    return speichern('polarlicht', 255, stufen(a, [0, 25, 55, 90, 130, 170, 210, 245]))


def schwarze_sonne():
    """Schwarze Scheibe, darum ein schmaler heller Rand."""
    r, w = kreis(64)
    rand = 0.60 + 0.025 * np.sin(5 * w + 1) + 0.02 * np.sin(11 * w)
    ring = np.clip(1 - (r - rand) / 0.13, 0, 1)
    return speichern('schwarze_sonne', np.where(r < rand, 0, 255), np.where(r < rand, 255, stufen(ring, [0, 0, 70, 130, 200, 255])))


def korona():
    """Ungleiche Strahlen um die schwarze Sonne."""
    r, w = kreis(96)
    z = np.random.default_rng(41)
    lang = np.zeros_like(r)
    for i in range(17):
        m, l, b = i * 2 * math.pi / 17 + z.uniform(-0.12, 0.12), z.uniform(0.62, 1.0), z.uniform(0.05, 0.12)
        d = np.abs((w - m + math.pi) % (2 * math.pi) - math.pi)
        lang = np.maximum(lang, l * np.clip(1 - d / (b * (1.6 - r)), 0, 1) ** 0.5)
    a = np.clip((np.maximum(lang, 0.55) - r) / 0.45, 0, 1) * (r > 0.32)
    return speichern('korona', 255, stufen(a, [0, 30, 65, 105, 150, 200]))


def schein():
    """Runder Lichtschein in Stufen."""
    r, _ = kreis(64)
    return speichern('schein', 255, stufen(np.clip(1 - r, 0, 1) ** 1.4, [0, 10, 21, 33, 47, 62, 79, 97, 117, 138, 160, 184, 210, 250]))


if __name__ == '__main__':
    alle = [wolken(), rauch(), glut(), wirbel(), polarlicht(), schwarze_sonne(), korona(), schein()]
    for name, im in alle:
        print(f'{name:16} {im.width} x {im.height}')
    if len(sys.argv) > 1:
        o = Image.new('RGB', (4 * 330, 2 * 330), (58, 42, 96))
        for i, (_, im) in enumerate(alle):
            k = 320 // im.width
            g = im.resize((im.width * k, im.height * k), Image.NEAREST)
            o.paste(g, (i % 4 * 330 + 5, i // 4 * 330 + 5), g)
        o.save(sys.argv[1])
