"""Partikel-Texturen mit Varianten (der Code waehlt je Partikel zufaellig eine, pickSprite).

    python gen/assets_partikel.py [vorschau.png]

Hell bzw. grau gezeichnet: Die Farbe setzt der Code (setColor). Schreibt textures/particle/<name>_<n>.png und die
Listen in particles/<name>.json. Alte Einzeltexturen <name>.png werden entfernt.
"""
import json
import math
import os
import random
import sys

from PIL import Image

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")
TEX = os.path.join(ASSETS, "textures", "particle")


def neu(n):
    return Image.new("RGBA", (n, n), (0, 0, 0, 0))


def setze(px, x, y, v, a=255, n=8):
    if 0 <= x < n and 0 <= y < n:
        px[x, y] = (v, v, v, a) if isinstance(v, int) else tuple(v) + (a,)


def wolke(n, seed, dichte=1.0, rand_weich=True, kerne=4):
    """Weiche Wolke aus mehreren Kugeln, Alpha faellt nach aussen ab, leicht gepixelt."""
    rnd = random.Random(seed)
    img = neu(n)
    px = img.load()
    teile = [(n / 2 + rnd.uniform(-n / 6, n / 6), n / 2 + rnd.uniform(-n / 6, n / 6), rnd.uniform(n / 5, n / 3)) for _ in range(kerne)]
    for y in range(n):
        for x in range(n):
            a = 0.0
            for cx, cy, r in teile:
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r
                a = max(a, 1 - d)
            if a <= 0:
                continue
            a = min(1.0, a * 1.6 * dichte) if rand_weich else (1.0 if a > 0.25 else 0)
            # in Stufen, damit es zum Pixel-Stil passt
            a = round(a * 4) / 4
            if a <= 0:
                continue
            v = 255 - int(30 * (1 - a)) - rnd.randrange(12)
            px[x, y] = (v, v, v, int(255 * a))
    return img


def schnee(i):
    img = neu(8)
    px = img.load()
    formen = [
        [(3, 3), (4, 3), (3, 4), (4, 4)],
        [(3, 3), (3, 2), (3, 4), (2, 3), (4, 3)],
        [(3, 3), (4, 4), (2, 2), (4, 2), (2, 4), (3, 1), (3, 5), (1, 3), (5, 3)],
        [(3, 3), (4, 3), (3, 4), (4, 4), (2, 3), (5, 4), (3, 2), (4, 5)],
    ]
    for x, y in formen[i]:
        setze(px, x, y, 255 if (x, y) == (3, 3) else 225)
    return img


def asche(i):
    rnd = random.Random("asche%d" % i)
    img = neu(8)
    px = img.load()
    x, y = 3, 3
    for k in range(3 + i):
        setze(px, x, y, rnd.choice((150, 180, 210)))
        x += rnd.choice((-1, 0, 1))
        y += rnd.choice((0, 1)) if k % 2 else 0
    setze(px, 3, 3, 230)
    return img


def spore(i):
    img = neu(8)
    px = img.load()
    if i == 0:
        setze(px, 3, 3, 255)
    elif i == 1:
        for x, y in ((3, 3), (4, 3), (3, 4), (4, 4)):
            setze(px, x, y, 255 if (x, y) == (3, 3) else 210)
    else:
        for x, y in ((3, 2), (2, 3), (3, 3), (4, 3), (3, 4)):
            setze(px, x, y, 255 if (x, y) == (3, 3) else 190, 255 if (x, y) == (3, 3) else 160)
    return img


def leuchten(i):
    img = neu(8)
    px = img.load()
    r = 2.2 + i * 0.8
    for y in range(8):
        for x in range(8):
            d = math.hypot(x + 0.5 - 4, y + 0.5 - 4)
            if d <= r:
                a = 1 - d / r
                a = round(a * 3) / 3
                if a > 0:
                    px[x, y] = (255, 255, 255, int(255 * min(1, a * 1.5)))
    setze(px, 3, 3, 255)
    setze(px, 4, 4, 255)
    setze(px, 3, 4, 255)
    setze(px, 4, 3, 255)
    return img


def regen(i):
    img = neu(8)
    px = img.load()
    x = 3 + (i % 2)
    for y in range(1 + i, 7):
        setze(px, x, y, 235 if y < 5 else 200, 230 if y < 5 else 170)
    return img


def pollen(i):
    rnd = random.Random("pollen%d" % i)
    img = neu(16)
    px = img.load()
    for _ in range(14 + 4 * i):
        x, y = int(rnd.gauss(7.5, 2.6)), int(rnd.gauss(7.5, 2.6))
        setze(px, x, y, rnd.choice((255, 235, 215)), rnd.choice((150, 200, 255)), 16)
    return img


ARTEN = {
    "schnee": (schnee, 4),
    "asche": (asche, 4),
    "sporen": (spore, 3),
    "leuchten": (leuchten, 3),
    "regen": (regen, 2),
    "pollen": (pollen, 3),
    "atem": (lambda i: wolke(8, "atem%d" % i, 0.8, kerne=3), 3),
    "dampf": (lambda i: wolke(8, "dampf%d" % i, 0.7, kerne=3), 3),
    "nebel": (lambda i: wolke(32, "nebel%d" % i, 0.9, kerne=6), 3),
    "flimmern": (lambda i: wolke(16, "flimmern%d" % i, 0.5, kerne=5), 2),
    "schatten": (lambda i: wolke(16, "schatten%d" % i, 1.0, kerne=5), 3),
}


def main():
    for name, (fn, anzahl) in ARTEN.items():
        alt = os.path.join(TEX, name + ".png")
        if os.path.exists(alt):
            os.remove(alt)
        ids = []
        for i in range(anzahl):
            fn(i).save(os.path.join(TEX, "%s_%d.png" % (name, i)))
            ids.append("kataklysmen:%s_%d" % (name, i))
        with open(os.path.join(ASSETS, "particles", name + ".json"), "w", encoding="utf-8") as f:
            json.dump({"textures": ids}, f, indent=2)
            f.write("\n")


def vorschau(pfad):
    namen = sorted(n for n in os.listdir(TEX) if n.endswith(".png"))
    s = Image.new("RGBA", (len(namen) * 34, 34), (40, 60, 90, 255))
    for k, n in enumerate(namen):
        im = Image.open(os.path.join(TEX, n)).convert("RGBA").resize((32, 32), Image.NEAREST)
        s.paste(im, (k * 34 + 1, 1), im)
    s.resize((s.width * 2, s.height * 2), Image.NEAREST).save(pfad)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        vorschau(sys.argv[1])
