"""Belag gesperrter Ebenen (client/EbenenBelag): je Boss eine 64x64-Kachel fuer 4x4 Bloecke, an allen Kanten nahtlos."""
import math
import os
import random
import sys

from PIL import Image

N = 64
ZIEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures", "misc")


def rgba(h, a=255):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def risse(saat, zahl):
    """Je Pixel: Abstand zur naechsten Grenze zwischen zwei Schollen, nahtlos."""
    r = random.Random(saat)
    pk = [(r.uniform(0, N), r.uniform(0, N)) for _ in range(zahl)]
    f = []
    for y in range(N):
        for x in range(N):
            d = sorted(math.hypot(min(abs(x - a), N - abs(x - a)), min(abs(y - b), N - abs(y - b))) for a, b in pk)
            f.append(d[1] - d[0])
    return f


def stufen(f, liste, sonst):
    """liste = (Grenze, Farbe) von innen nach aussen."""
    im = Image.new("RGBA", (N, N))
    im.putdata([next((c for g, c in liste if v < g), sonst) for v in f])
    return im


def linie(im, r, farben, lang, knick, breit=1):
    x, y, w = r.uniform(0, N), r.uniform(0, N), r.uniform(0, 2 * math.pi)
    for i in range(lang):
        for a in range(-breit, breit + 1):
            p = (int(x - math.sin(w) * a) % N, int(y + math.cos(w) * a) % N)
            im.putpixel(p, farben[min(abs(a), len(farben) - 1)])
        x, y, w = x + math.cos(w), y + math.sin(w), w + (r.uniform(-knick, knick) if i % 3 == 0 else 0)
        yield int(x) % N, int(y) % N


def glut():
    im = stufen(risse(3, 17), ((0.9, rgba("#fff0a8")), (2.0, rgba("#ffae3b")), (3.4, rgba("#ff6a14", 240)), (5.2, rgba("#d9330a", 205)), (7.5, rgba("#9c1c08", 165))), rgba("#5e1206", 130))
    r = random.Random(4)
    for _ in range(50):
        im.putpixel((r.randrange(N), r.randrange(N)), rgba(r.choice(("#ff8a1e", "#ffcf5c", "#e0440c")), 230))
    return im


def eis():
    im = stufen(risse(11, 15), ((0.9, rgba("#ffffff")), (1.9, rgba("#c9f4ff", 240)), (3.4, rgba("#86d6f7", 210)), (6.0, rgba("#5fb4ea", 175))), rgba("#3d86cf", 140))
    r = random.Random(12)
    for _ in range(26):                                  # Eisblumen
        x, y, l = r.randrange(N), r.randrange(N), r.choice((1, 2, 2, 3))
        for i in range(-l, l + 1):
            for p in ((x + i, y), (x, y + i)):
                im.putpixel((p[0] % N, p[1] % N), rgba("#eafcff", 235))
    return im


def strom():
    im = Image.new("RGBA", (N, N), rgba("#22304a", 105))
    r = random.Random(21)
    for _ in range(9):
        for p in linie(im, r, (rgba("#ffffff"), rgba("#7fe3ff", 220)), 46, 1.5):
            if r.random() < 0.05:
                for _ in linie(im, r, (rgba("#fff3a0"), ), 7, 1.8, 0):
                    pass
    return im


def wucherung():
    im = stufen(risse(31, 26), ((1.5, rgba("#2c4a1c", 200)), ), rgba("#3f6b27", 140))
    r = random.Random(32)
    for _ in range(11):
        for x, y in linie(im, r, (rgba("#6b4a2c"), rgba("#4a321e", 250)), 44, 0.7):
            if r.random() < 0.12:
                im.putpixel(((x + r.choice((-2, 2))) % N, y), rgba("#d8cfa0"))
    for _ in range(16):                                  # Blueten, die Pollen abgeben
        x, y = r.randrange(N), r.randrange(N)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            im.putpixel(((x + dx) % N, (y + dy) % N), rgba("#f07cc4"))
        im.putpixel((x, y), rgba("#ffe36b"))
    return im


def schatten():
    im = stufen(risse(41, 12), ((0.8, rgba("#a45cff", 240)), (1.8, rgba("#5a2aa8", 230)), (3.2, rgba("#2a1452", 225))), rgba("#07050f", 215))
    r = random.Random(42)
    for _ in range(9):                                   # Augen im Dunkeln
        x, y = r.randrange(N), r.randrange(N)
        for dx in (0, 1, 4, 5):
            im.putpixel(((x + dx) % N, y), rgba("#f4e9ff"))
    return im


def nebel():
    """Schwarzer Nebel des Lichtschlingers: weiche Schwaden, nahtlos."""
    r = random.Random(77)
    w = [(r.randint(1, 5), r.randint(-5, 5), r.uniform(0, 6.28), r.uniform(0.4, 1)) for _ in range(14)]
    im = Image.new("RGBA", (N, N))
    for y in range(N):
        for x in range(N):
            v = sum(a / (1 + 0.3 * (abs(i) + abs(k))) * math.sin(2 * math.pi * (i * x + k * y) / N + p) for i, k, p, a in w)
            v = max(0, min(1, 0.5 + v * 0.28))
            v = round(v * 7) / 7                          # Stufen statt Verlauf, wie alles hier
            h = (1 - v) ** 2                              # helle violette Fetzen auf Schwarz
            im.putpixel((x, y), (int(6 + 90 * h), int(4 + 58 * h), int(12 + 128 * h), int(235 - 90 * h)))
    return im


def main():
    nebel().save(os.path.join(ZIEL, "schwarzer_nebel.png"))
    for name, bau in (("glutfuerst", glut), ("winterherz", eis), ("sturmauge", strom), ("urwuchs", wucherung), ("lichtschlinger", schatten)):
        im = bau()
        im.save(os.path.join(ZIEL, "ebene_%s.png" % name))
        if len(sys.argv) > 1:
            v = Image.new("RGBA", (N * 2, N * 2), (120, 120, 120, 255))
            for i in range(4):
                v.alpha_composite(im, (i % 2 * N, i // 2 * N))
            v.resize((512, 512), Image.NEAREST).convert("RGB").save(os.path.join(sys.argv[1], "ebene_%s.png" % name))


if __name__ == "__main__":
    main()
