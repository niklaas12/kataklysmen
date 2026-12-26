"""Bewuchs-Texturen fuer die Wucherung (Texturvariante, Abschnitt 10).

    python gen/assets_bewuchs.py

Alle 16x16, hartes Alpha (cutout), unter textures/block/bewuchs/. Pixel-Art im Vanilla-Stil, fest gewuerfelt
(gleicher Seed = gleiches Bild).

Flach (liegen auf einer Blockflaeche):
- moos_decke_1..3   Moospolster auf Oberseiten (wenig, mittel, viel)
- klee              Klee mit kleinen weissen Bluetchen (Oberseite)
- flechte_1..2      Flechten (Stein, Staemme)
- moos_seite_1..2   Moos, das von der Oberkante einer Seite herabhaengt
- moos_sockel       Moos, das von unten an einer Seite hochwaechst
- teppich_<flora>   lose Bluetenblaetter und kleine Blueten (Oberseite)
- ranke_<flora>_1..2 Bluetenranken an Seiten
- laub_<flora>      Bluetenbueschel auf Laub

Pflanzen (zwei gekreuzte Flaechen):
- gras_1..2, farn, pflanze_<flora>, wucherbluete, sporenkapsel
- haengemoos_1..2, haengeranke_<flora> (haengen unter Bloecken, oben = Ansatz)

<flora> = 0..5: rosa Glocken, weisse Sterne, violette Kolben, gelbe Sterne, blaue Glocken, magenta Kolben.
"""
import math
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen",
                   "textures", "block", "bewuchs")

# hell -> dunkel
LAUB = [(126, 186, 62), (98, 158, 48), (74, 128, 38), (54, 98, 30), (38, 72, 24)]
MOOS = [(140, 172, 62), (112, 146, 46), (88, 120, 36), (66, 94, 28), (48, 70, 22)]
FLECHTE = [(206, 214, 160), (176, 190, 132), (146, 162, 110), (118, 132, 92)]
GRAU_MOOS = [(170, 182, 150), (140, 156, 122), (112, 128, 98), (86, 100, 76)]
STIEL = [(84, 132, 40), (62, 104, 32), (46, 80, 26)]

# (Name, Form, [hell, mittel, dunkel], Mitte)
FLORA = [
    ("rosa", "glocke", [(255, 200, 226), (240, 146, 190), (206, 96, 152)], (255, 230, 130)),
    ("weiss", "stern", [(255, 255, 255), (228, 230, 240), (190, 192, 212)], (248, 204, 52)),
    ("violett", "kolben", [(214, 170, 248), (170, 114, 232), (122, 76, 188)], (236, 214, 255)),
    ("gelb", "stern", [(255, 238, 120), (250, 206, 46), (206, 150, 20)], (176, 96, 22)),
    ("blau", "glocke", [(170, 220, 255), (104, 170, 242), (62, 116, 204)], (236, 248, 255)),
    ("magenta", "kolben", [(250, 170, 236), (222, 92, 196), (164, 46, 146)], (255, 226, 246)),
]


def neu():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def setze(px, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        px[x, y] = tuple(c[:3]) + (255,)


def frei(px, x, y):
    return 0 <= x < 16 and 0 <= y < 16 and px[x, y][3] == 0


def speichern(img, name):
    img.save(os.path.join(OUT, name + ".png"))


def rauschen(rnd, n=16, glatt=2):
    """Glattes Zufallsfeld 16x16 (Wertebereich etwa 0..1), kachelbar."""
    g = [[rnd.random() for _ in range(n)] for _ in range(n)]
    for _ in range(glatt):
        h = [[0.0] * n for _ in range(n)]
        for y in range(n):
            for x in range(n):
                s = 0.0
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        s += g[(y + dy) % n][(x + dx) % n] * (2 if dx == 0 and dy == 0 else 1)
                h[y][x] = s / 10.0
        g = h
    lo = min(min(r) for r in g)
    hi = max(max(r) for r in g)
    return [[(v - lo) / (hi - lo + 1e-9) for v in r] for r in g]


def schattieren(px, pal, rnd, feld=None):
    """Faerbt alle gesetzten Pixel: Rand dunkler, innen nach Rauschen, ein paar Lichter."""
    for y in range(16):
        for x in range(16):
            if px[x, y][3] == 0:
                continue
            rand = sum(1 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if frei(px, x + dx, y + dy))
            v = feld[y][x] if feld else rnd.random()
            i = 1 if v > 0.66 else 2 if v > 0.33 else 3
            if rand >= 2:
                i = min(len(pal) - 1, i + 1)
            if rnd.random() < 0.08:
                i = 0
            px[x, y] = pal[min(i, len(pal) - 1)] + (255,)


# ---------------------------------------------------------------- flach

def moos_decke(stufe):
    rnd = random.Random("moos_decke_%d" % stufe)
    img = neu()
    px = img.load()
    feld = rauschen(rnd, glatt=3)
    schwelle = {1: 0.62, 2: 0.45, 3: 0.25}[stufe]
    for y in range(16):
        for x in range(16):
            if feld[y][x] > schwelle:
                setze(px, x, y, MOOS[2])
    # einzelne Ausreisser am Rand fransen den Polster aus
    for _ in range(10 + 6 * stufe):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if not frei(px, x, y):
            dx, dy = rnd.choice(((1, 0), (-1, 0), (0, 1), (0, -1)))
            setze(px, x + dx, y + dy, MOOS[2])
    schattieren(px, MOOS, rnd, rauschen(rnd, glatt=1))
    # Sporenkoepfchen
    for _ in range(2 + stufe):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if not frei(px, x, y):
            px[x, y] = (196, 150, 70, 255)
    speichern(img, "moos_decke_%d" % stufe)


def klee():
    rnd = random.Random("klee")
    img = neu()
    px = img.load()
    for _ in range(9):
        cx, cy = rnd.randrange(1, 15), rnd.randrange(1, 15)
        for dx, dy in ((0, -1), (-1, 1), (1, 1)):
            setze(px, cx + dx, cy + dy, LAUB[1])
            if rnd.random() < 0.5:
                setze(px, cx + dx + (1 if dx >= 0 else -1), cy + dy, LAUB[2])
        setze(px, cx, cy, LAUB[3])
    for y in range(16):
        for x in range(16):
            if px[x, y][3] and rnd.random() < 0.25:
                px[x, y] = LAUB[0] + (255,)
    for _ in range(3):
        x, y = rnd.randrange(1, 15), rnd.randrange(1, 15)
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            setze(px, x + dx, y + dy, (250, 250, 250) if (dx or dy) else (240, 200, 210))
    speichern(img, "klee")


def flechte(n):
    rnd = random.Random("flechte_%d" % n)
    img = neu()
    px = img.load()
    for _ in range(4 + n):
        cx, cy, r = rnd.randrange(16), rnd.randrange(16), rnd.uniform(1.5, 3.2)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, y - cy)
                if d <= r and rnd.random() < 0.85:
                    pal = FLECHTE if n == 1 else GRAU_MOOS
                    i = 0 if d > r - 1 else (2 if rnd.random() < 0.5 else 1)
                    setze(px, x, y, pal[i])
    speichern(img, "flechte_%d" % n)


def moos_seite(n):
    rnd = random.Random("moos_seite_%d" % n)
    img = neu()
    px = img.load()
    x = 0
    while x < 16:
        breite = rnd.choice((1, 1, 2, 2, 3))
        laenge = rnd.choice((1, 2, 2, 3, 4, 5, 7, 9)) + (n - 1) * 2
        for dx in range(breite):
            l = max(1, laenge - abs(dx - breite // 2) * 2 + rnd.randint(-1, 1))
            for y in range(l):
                setze(px, x + dx, y, MOOS[2])
        x += breite
    schattieren(px, MOOS, rnd, rauschen(rnd, glatt=1))
    # Spitzen dunkel, Oberkante hell
    for x in range(16):
        for y in range(15, -1, -1):
            if px[x, y][3]:
                px[x, y] = MOOS[4] + (255,)
                break
        if px[x, 0][3] and rnd.random() < 0.6:
            px[x, 0] = MOOS[0] + (255,)
    speichern(img, "moos_seite_%d" % n)


def moos_sockel():
    rnd = random.Random("moos_sockel")
    img = neu()
    px = img.load()
    for x in range(16):
        h = max(0, int(3 + 3 * math.sin(x * 0.7 + 1.3) + rnd.randint(-1, 2)))
        for y in range(16 - h, 16):
            setze(px, x, y, MOOS[2])
    for _ in range(5):
        x, y = rnd.randrange(16), rnd.randrange(8, 13)
        setze(px, x, y, MOOS[2])
    schattieren(px, MOOS, rnd, rauschen(rnd, glatt=1))
    speichern(img, "moos_sockel")


def bluete_klein(px, x, y, farbe, rnd, gross=False):
    pal, mitte = farbe[2], farbe[3]
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        setze(px, x + dx, y + dy, pal[0] if rnd.random() < 0.5 else pal[1])
    if gross:
        for dx, dy in ((1, 1), (-1, -1), (1, -1), (-1, 1)):
            setze(px, x + dx, y + dy, pal[2])
    setze(px, x, y, mitte)


def teppich(i):
    f = FLORA[i]
    rnd = random.Random("teppich_%d" % i)
    img = neu()
    px = img.load()
    plaetze = []
    for _ in range(40):
        x, y = rnd.randrange(1, 15), rnd.randrange(1, 15)
        if all(abs(x - a) + abs(y - b) > 4 for a, b in plaetze):
            plaetze.append((x, y))
        if len(plaetze) >= 6:
            break
    for x, y in plaetze:
        # zwei Blaetter neben der Bluete
        dx, dy = rnd.choice(((2, 1), (-2, 1), (1, 2), (-1, -2)))
        setze(px, x + dx, y + dy, LAUB[2])
        setze(px, x + dx + (1 if dx > 0 else -1), y + dy, LAUB[3])
        bluete_klein(px, x, y, f, rnd, gross=rnd.random() < 0.3)
    # lose Bluetenblaetter
    for _ in range(9):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if frei(px, x, y):
            setze(px, x, y, f[2][rnd.randrange(3)])
    speichern(img, "teppich_%d" % i)


def ranke(i, n):
    f = FLORA[i]
    rnd = random.Random("ranke_%d_%d" % (i, n))
    img = neu()
    px = img.load()
    staemme = [rnd.randrange(2, 6), rnd.randrange(9, 14)] if n == 1 else [rnd.randrange(5, 11)]
    knospen = []
    for sx in staemme:
        x = sx
        for y in range(16):
            setze(px, x, y, STIEL[1])
            if rnd.random() < 0.35:
                x = max(1, min(14, x + rnd.choice((-1, 1))))
                setze(px, x, y, STIEL[2])
            if y % 3 == rnd.randrange(3):
                s = rnd.choice((-1, 1))
                setze(px, x + s, y, LAUB[1])
                setze(px, x + 2 * s, y, LAUB[2])
                setze(px, x + s, y - 1, LAUB[0])
                setze(px, x + 2 * s, y + 1, LAUB[3])
            if rnd.random() < 0.16:
                knospen.append((x + rnd.choice((-1, 1)), y))
    # Seitentriebe
    for _ in range(2):
        y, x = rnd.randrange(16), rnd.randrange(16)
        for k in range(rnd.randrange(2, 5)):
            setze(px, x + k, y + (k // 2), STIEL[0])
    for x, y in knospen[:4]:
        bluete_klein(px, x, y, f, rnd, gross=rnd.random() < 0.25)
    if len(knospen) < 2:
        bluete_klein(px, staemme[0], 7, f, rnd)
    speichern(img, "ranke_%d_%d" % (i, n))


def laub(i):
    f = FLORA[i]
    rnd = random.Random("laub_%d" % i)
    img = neu()
    px = img.load()
    for _ in range(5):
        x, y = rnd.randrange(1, 15), rnd.randrange(1, 15)
        bluete_klein(px, x, y, f, rnd, gross=rnd.random() < 0.4)
    for _ in range(5):
        x, y = rnd.randrange(16), rnd.randrange(16)
        if frei(px, x, y):
            setze(px, x, y, f[2][2])
    speichern(img, "laub_%d" % i)


# ---------------------------------------------------------------- Pflanzen

def halm(px, x0, hoehe, neigung, rnd, pal=LAUB):
    """Ein Grashalm von unten (y = 15) nach oben, dunkel am Fuss, hell an der Spitze."""
    x = float(x0)
    for k in range(hoehe):
        y = 15 - k
        t = k / max(1, hoehe - 1)
        i = 3 if t < 0.25 else 2 if t < 0.55 else 1 if t < 0.85 else 0
        setze(px, int(round(x)), y, pal[i])
        x += neigung * (0.3 + t)


def gras(n):
    rnd = random.Random("gras_%d" % n)
    img = neu()
    px = img.load()
    for _ in range(9 if n == 1 else 12):
        x0 = rnd.randrange(2, 14)
        halm(px, x0, rnd.randrange(5, 15 if n == 1 else 13), rnd.uniform(-0.35, 0.35), rnd)
    speichern(img, "gras_%d" % n)


def farn():
    rnd = random.Random("farn")
    img = neu()
    px = img.load()
    for wedel in range(3):
        x = 8.0 + (wedel - 1) * 0.5
        neig = (wedel - 1) * 0.45
        hoehe = 14 if wedel == 1 else 11
        for k in range(hoehe):
            y = 15 - k
            xi = int(round(x))
            setze(px, xi, y, STIEL[1])
            if k > 2 and k % 2 == 0:
                l = max(1, (hoehe - k) // 3 + 1)
                for s in range(1, l + 1):
                    setze(px, xi - s, y - (1 if s == l else 0), LAUB[2 if s < l else 1])
                    setze(px, xi + s, y - (1 if s == l else 0), LAUB[2 if s < l else 1])
            x += neig * (k / hoehe)
    schattieren_blatt(px, rnd)
    speichern(img, "farn")


def schattieren_blatt(px, rnd):
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            if c[3] and c[:3] in (LAUB[2],) and rnd.random() < 0.3:
                px[x, y] = LAUB[1] + (255,)


def pflanze(i):
    name, form, pal, mitte = FLORA[i]
    rnd = random.Random("pflanze_%d" % i)
    img = neu()
    px = img.load()
    # ein paar Blaetter am Boden
    for x0, ne in ((5, -0.3), (10, 0.3), (8, 0.05)):
        halm(px, x0, rnd.randrange(3, 6), ne, rnd)
    if form == "stern":
        for sx, h in ((5, 11), (11, 9), (8, 13)):
            for y in range(16 - h, 16):
                setze(px, sx, y, STIEL[1])
            setze(px, sx + 1, 16 - h // 2, LAUB[1])
            top = 15 - h
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, -2), (1, 1), (-1, -1), (1, -1), (-1, 1)):
                setze(px, sx + dx, top + dy, pal[0] if abs(dx) + abs(dy) == 1 else pal[1] if abs(dx) + abs(dy) == 2 and (dx == 0 or dy == 0) else pal[2])
            setze(px, sx, top, mitte)
    elif form == "glocke":
        for sx, h, s in ((6, 13, 1), (10, 11, -1)):
            x = sx
            for y in range(16 - h, 16):
                setze(px, x, y, STIEL[1])
            # Bogen oben und haengende Gloeckchen
            for k in range(1, 4):
                bx, by = sx + s * k, 16 - h + (k // 2)
                setze(px, bx, by, STIEL[0])
                if k >= 2:
                    setze(px, bx, by + 1, pal[1])
                    setze(px, bx - 1, by + 2, pal[2])
                    setze(px, bx, by + 2, pal[0])
                    setze(px, bx + 1, by + 2, pal[2])
                    setze(px, bx, by + 3, mitte)
            setze(px, sx, 15 - h, pal[1])
            setze(px, sx - 1, 16 - h, pal[2])
            setze(px, sx + 1, 16 - h, pal[2])
            setze(px, sx, 17 - h, mitte)
    else:  # kolben
        for sx, h in ((5, 12), (10, 14), (13, 9)):
            for y in range(16 - h, 16):
                setze(px, sx, y, STIEL[1])
            for k in range(0, h // 2 + 1):
                y = 16 - h + k
                c = pal[0] if k < 2 else pal[1] if k % 2 == 0 else pal[2]
                setze(px, sx, y, c)
                if 1 <= k < h // 2:
                    setze(px, sx - 1, y, pal[2] if k % 2 else pal[1])
                    setze(px, sx + 1, y, pal[1] if k % 2 else pal[2])
            setze(px, sx, 15 - h, mitte)
    speichern(img, "pflanze_%d" % i)


def wucherbluete():
    rnd = random.Random("wucherbluete")
    img = neu()
    px = img.load()
    for y in range(7, 16):
        setze(px, 7 + (1 if y > 12 else 0), y, STIEL[1])
        setze(px, 8 + (1 if y > 12 else 0), y, STIEL[2])
    for x0, ne in ((4, -0.5), (12, 0.5)):
        halm(px, x0, 6, ne, rnd)
    pal = [(255, 170, 230), (226, 96, 196), (170, 50, 150), (110, 24, 100)]
    cx, cy = 7.5, 4.5
    for y in range(0, 9):
        for x in range(16):
            dx, dy = (x - cx) / 6.5, (y - cy) / 4.2
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            r = 1.0 - 0.22 * (0.5 + 0.5 * math.cos(ang * 6))
            if d <= r:
                i = 0 if d > r - 0.18 else 1 if d > 0.45 else 2
                setze(px, x, y, pal[i])
    for x, y in ((7, 4), (8, 4), (7, 5), (8, 5)):
        setze(px, x, y, (255, 236, 110))
    for x, y in ((6, 3), (9, 6), (9, 3), (6, 6)):
        setze(px, x, y, pal[3])
    speichern(img, "wucherbluete")


def sporenkapsel():
    rnd = random.Random("sporenkapsel")
    img = neu()
    px = img.load()
    kopf = [(232, 232, 150), (200, 206, 110), (156, 168, 78), (112, 124, 56)]
    for sx, h, r in ((5, 10, 2), (10, 13, 2), (12, 7, 1)):
        for y in range(16 - h, 16):
            setze(px, sx, y, STIEL[1] if y % 3 else STIEL[2])
        cy = 15 - h
        for dy in range(-r - 1, r + 1):
            for dx in range(-r, r + 1):
                if dx * dx + (dy + 0.5) ** 2 <= (r + 0.6) ** 2:
                    i = 0 if dy < -r + 1 and dx <= 0 else 1 if dx <= 0 else 2
                    setze(px, sx + dx, cy + dy, kopf[i])
        setze(px, sx, cy - r - 1, (250, 255, 200))
        setze(px, sx + r, cy, kopf[3])
    for x0, ne in ((3, -0.4), (8, 0.0), (14, 0.4)):
        halm(px, x0, 4, ne, rnd)
    speichern(img, "sporenkapsel")


def haengemoos(n):
    rnd = random.Random("haengemoos_%d" % n)
    img = neu()
    px = img.load()
    for x in range(16):
        if rnd.random() < 0.75:
            l = rnd.randrange(3, 16 if n == 1 else 11)
            xx = x
            for y in range(l):
                setze(px, xx, y, GRAU_MOOS[1] if y < l - 2 else GRAU_MOOS[2])
                if rnd.random() < 0.12:
                    xx = max(0, min(15, xx + rnd.choice((-1, 1))))
    for x in range(16):
        setze(px, x, 0, GRAU_MOOS[3] if rnd.random() < 0.5 else GRAU_MOOS[2])
    for y in range(16):
        for x in range(16):
            if px[x, y][3] and rnd.random() < 0.15:
                px[x, y] = GRAU_MOOS[0] + (255,)
    speichern(img, "haengemoos_%d" % n)


def haengeranke(i):
    f = FLORA[i]
    rnd = random.Random("haengeranke_%d" % i)
    img = neu()
    px = img.load()
    for sx, l in ((3, 14), (8, 10), (12, 15)):
        x = sx
        for y in range(l):
            setze(px, x, y, STIEL[1])
            if y % 3 == 1:
                s = 1 if (y // 3) % 2 else -1
                setze(px, x + s, y, LAUB[1])
                setze(px, x + s, y + 1, LAUB[2])
            if rnd.random() < 0.15:
                x = max(1, min(14, x + rnd.choice((-1, 1))))
        bluete_klein(px, x, l, f, rnd)
        if l > 11:
            bluete_klein(px, x + 1, l - 6, f, rnd)
    speichern(img, "haengeranke_%d" % i)


def vorschau():
    """Uebersicht aller Bewuchs-Texturen (nur zum Ansehen, nicht im Mod)."""
    namen = sorted(n[:-4] for n in os.listdir(OUT) if n.endswith(".png"))
    spalten = 13
    zeilen = (len(namen) + spalten - 1) // spalten
    s = Image.new("RGBA", (spalten * 18, zeilen * 18), (70, 60, 50, 255))
    for k, n in enumerate(namen):
        im = Image.open(os.path.join(OUT, n + ".png"))
        s.paste(im, ((k % spalten) * 18 + 1, (k // spalten) * 18 + 1), im)
    return s.resize((s.width * 5, s.height * 5), Image.NEAREST), namen


def main():
    os.makedirs(OUT, exist_ok=True)
    for s in (1, 2, 3):
        moos_decke(s)
    klee()
    for n in (1, 2):
        flechte(n)
        moos_seite(n)
        gras(n)
        haengemoos(n)
    moos_sockel()
    farn()
    wucherbluete()
    sporenkapsel()
    for i in range(len(FLORA)):
        teppich(i)
        ranke(i, 1)
        ranke(i, 2)
        laub(i)
        pflanze(i)
        haengeranke(i)


if __name__ == "__main__":
    main()
    import sys
    if len(sys.argv) > 1:
        bild, namen = vorschau()
        bild.save(sys.argv[1])
        print(" ".join(namen))
