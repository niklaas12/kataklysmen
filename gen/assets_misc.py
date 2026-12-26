"""Bilder fuer Himmel und Horizont (textures/misc), weich gezeichnet, weil sie nur in der Ferne erscheinen.

    python gen/assets_misc.py [vorschau.png]

- bluete_horizont (128x128): riesige Wucherbluete am Horizont nahe dem Riss, leicht im Dunst
- fata_morgana_see / _oase / _riss (128x64): Spiegelungen ueber heissem Boden, oben und unten ausgeblendet
- nacht_licht (64x64): kalter Lichtpunkt der Ewigen Nacht mit Strahlen
- tumbleweed (32x32): Steppenroller aus trockenen Zweigen (Pixel-Stil, rollt nah vorbei)
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image

TEX = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures", "misc")


def leer(w, h):
    return np.zeros((h, w, 4), dtype=np.float32)


def male(bild, maske, farbe, deckung=1.0):
    """Mischt Farbe mit Deckung (Maske 0..1) ueber das Bild (vormultipliziert gedacht, einfach ueber)."""
    a = np.clip(maske, 0, 1)[..., None] * deckung
    rgb = np.array(farbe, dtype=np.float32)[None, None, :] / 255.0
    bild[..., :3] = bild[..., :3] * (1 - a) + rgb * a
    bild[..., 3:4] = bild[..., 3:4] * (1 - a) + a


def speichern(bild, name):
    out = np.clip(bild * 255, 0, 255).astype(np.uint8)
    Image.fromarray(out, "RGBA").save(os.path.join(TEX, name + ".png"))


def gitter(w, h):
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    return x + 0.5, y + 0.5


def weich(d, breite=1.2):
    """Kante: 1 innen, 0 aussen, weicher Uebergang ueber 'breite' Pixel. d = Abstand (negativ innen)."""
    return np.clip(0.5 - d / breite, 0, 1)


def bluete_horizont():
    w = h = 128
    b = leer(w, h)
    x, y = gitter(w, h)
    rnd = random.Random("bluete")
    # Stiel: leicht geschwungen
    sx = 64 + 6 * np.sin((y - 60) / 30)
    stiel = weich(np.abs(x - sx) - (2.6 + (y - 60) / 60), 1.5) * (y > 58)
    male(b, stiel, (70, 120, 60))
    # zwei Blaetter
    for seite, hy in ((-1, 96), (1, 84)):
        bx = 64 + seite * 14
        d = np.hypot((x - bx) / 15, (y - hy) / 4.5) - 1
        blatt = weich(d * 6, 1.4) * (np.sign(x - 64) == seite)
        male(b, blatt, (84, 140, 66))
    # Bluetenkopf: 9 Bluetenblaetter in zwei Lagen
    cx, cy = 64, 46
    for lage, (n, r, farbe) in enumerate(((9, 40, (214, 92, 186)), (9, 28, (240, 150, 214)))):
        for k in range(n):
            a = 2 * math.pi * (k + 0.5 * lage) / n + rnd.uniform(-0.08, 0.08)
            px, py = cx + math.cos(a) * r * 0.55, cy + math.sin(a) * r * 0.42
            ux, uy = math.cos(a), math.sin(a)
            lx = (x - px) * ux + (y - py) * uy
            ly = -(x - px) * uy + (y - py) * ux
            d = np.hypot(lx / (r * 0.55), ly / (r * 0.22)) - 1
            m = weich(d * 10, 1.4)
            # Adern: zur Spitze heller
            hell = np.clip(0.55 + 0.45 * lx / (r * 0.55), 0, 1)[..., None]
            col = np.array(farbe, np.float32)
            tmp = leer(w, h)
            tmp[..., :3] = col / 255 * (0.75 + 0.25 * hell)
            a_ = m[..., None]
            b[..., :3] = b[..., :3] * (1 - a_) + tmp[..., :3] * a_
            b[..., 3:4] = b[..., 3:4] * (1 - a_) + a_
    # leuchtende Mitte
    d = np.hypot(x - cx, (y - cy) * 1.15)
    male(b, weich(d - 11, 2), (250, 236, 120))
    male(b, weich(d - 6, 2), (255, 255, 210))
    for _ in range(18):
        a = rnd.uniform(0, 2 * math.pi)
        r = rnd.uniform(4, 10)
        dd = np.hypot(x - (cx + math.cos(a) * r), y - (cy + math.sin(a) * r))
        male(b, weich(dd - 1.2, 1), (180, 210, 90))
    # Dunst: Ferne, nach unten heller und duenner
    dunst = np.clip((y - 70) / 58, 0, 1)
    male(b, b[..., 3] * 0.35, (200, 214, 220))
    b[..., 3] *= 1 - 0.6 * dunst
    speichern(b, "bluete_horizont")


def spiegelung(name, zeichne):
    w, h = 128, 64
    b = leer(w, h)
    x, y = gitter(w, h)
    zeichne(b, x, y)
    # Flimmern: waagerechte Streifen, oben und unten ausblenden, Raender weich
    streifen = 0.8 + 0.2 * np.sin(y * 1.7 + np.sin(x / 9) * 2)
    rand = np.clip(np.minimum(x, w - x) / 22, 0, 1) * np.clip(np.minimum(y, h - y) / 10, 0, 1)
    b[..., 3] *= streifen * rand
    speichern(b, name)


def see(b, x, y):
    # Wasserflaeche (spiegelt den Himmel), Horizontlinie bei 30
    wasser = (y > 30).astype(np.float32)
    male(b, wasser, (150, 196, 236), 0.85)
    male(b, wasser * np.clip((y - 30) / 30, 0, 1), (110, 160, 214), 0.6)
    # ferne Baeume und Gegenbild
    rnd = random.Random("see")
    for _ in range(7):
        bx, bh = rnd.uniform(20, 108), rnd.uniform(5, 10)
        kr = np.hypot((x - bx) / (bh * 0.45), (y - (30 - bh)) / (bh * 0.6)) - 1
        male(b, weich(kr * 6, 1.5) * (y <= 30), (96, 120, 110), 0.7)
        kr2 = np.hypot((x - bx) / (bh * 0.45), (y - (30 + bh)) / (bh * 0.6)) - 1
        male(b, weich(kr2 * 6, 1.5) * (y > 30), (110, 140, 160), 0.35)


def oase(b, x, y):
    see(b, x, y)
    rnd = random.Random("oase")
    for k in range(3):
        px = 40 + k * 20 + rnd.uniform(-4, 4)
        hoch = rnd.uniform(16, 24)
        # Stamm, leicht gebogen
        sx = px + (30 - y) * 0.12
        stamm = weich(np.abs(x - sx) - 0.9, 1) * (y < 30) * (y > 30 - hoch)
        male(b, stamm, (110, 92, 70), 0.85)
        # Wedel: haengende Boegen aus der Krone
        kx, ky = px + hoch * 0.12, 30 - hoch
        maske = np.zeros_like(x)
        for a in (-0.9, -0.45, 0.0, 0.45, 0.9, 2.2, 2.7, 3.14, 3.6, 4.05):
            ux, uy = math.cos(a + math.pi / 2 * 0) , -abs(math.sin(a)) * 0.5 - 0.3
            ux = math.copysign(abs(math.cos(a)) + 0.4, math.cos(a))
            for t in np.linspace(0, 1, 14):
                qx = kx + ux * t * 10
                qy = ky + uy * t * 10 + 7 * t * t
                dick = 1.6 * (1 - t) + 0.5
                maske = np.maximum(maske, weich(np.hypot(x - qx, y - qy) - dick, 1.0))
        male(b, maske * (y < 30), (88, 128, 78), 0.85)
        # Gegenbild der Palme unten
        male(b, weich(np.abs(x - (px + (y - 30) * 0.12)) - 0.9, 1) * (y > 30) * (y < 30 + hoch * 0.7), (100, 120, 130), 0.3)


def riss(b, x, y):
    # Spiegelung des Risses: violetter, senkrechter Spalt mit Lichtschein und Gegenbild
    zick = 64 + 3 * np.sin(y / 3.1) + 2 * np.sin(y / 1.7)
    d = np.abs(x - zick)
    oben = (y < 34).astype(np.float32)
    male(b, np.exp(-d / 16) * oben, (120, 60, 210), 0.9)
    male(b, np.exp(-d / 6) * oben, (190, 120, 255), 0.9)
    male(b, weich(d - 2.2, 1.2) * oben * (y > 3), (250, 230, 255))
    male(b, np.exp(-np.hypot(x - 64, y - 34) / 12), (220, 160, 255), 0.75)
    unten = (y >= 34).astype(np.float32) * np.clip(1 - (y - 34) / 26, 0, 1)
    male(b, np.exp(-d / 12) * unten, (130, 90, 200), 0.45)
    male(b, (y > 34) * 1.0, (180, 150, 210), 0.25)


def nacht_licht():
    w = h = 64
    b = leer(w, h)
    x, y = gitter(w, h)
    d = np.hypot(x - 32, y - 32)
    ang = np.arctan2(y - 32, x - 32)
    strahlen = (np.abs(np.cos(ang * 2)) ** 24) * np.exp(-d / 18) + (np.abs(np.cos(ang * 2 + math.pi / 4)) ** 40) * np.exp(-d / 9) * 0.6
    halo = np.exp(-d / 7) * 0.9 + np.exp(-d / 16) * 0.35
    a = np.clip(halo + strahlen, 0, 1)
    b[..., 0] = 0.78 + 0.22 * np.exp(-d / 5)
    b[..., 1] = 0.86 + 0.14 * np.exp(-d / 5)
    b[..., 2] = 1.0
    b[..., 3] = a
    speichern(b, "nacht_licht")


def tumbleweed():
    rnd = random.Random("tumbleweed")
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    farben = [(196, 164, 110), (160, 128, 80), (122, 94, 58), (92, 70, 44)]
    # verschlungene Zweige: viele kurze Boegen auf einer Kugelschale
    for _ in range(90):
        a0 = rnd.uniform(0, 2 * math.pi)
        r = rnd.uniform(2, 14)
        laenge = rnd.uniform(0.8, 2.2)
        cx, cy = 16 + rnd.uniform(-3, 3), 16 + rnd.uniform(-3, 3)
        for t in np.linspace(0, laenge, 18):
            ang = a0 + t
            xx, yy = int(cx + math.cos(ang) * r), int(cy + math.sin(ang) * r * 0.92)
            if math.hypot(xx - 15.5, yy - 15.5) <= 14.5:
                tief = (xx + yy) / 64 + rnd.uniform(-0.15, 0.15)
                px[xx, yy] = farben[min(3, max(0, int(tief * 4)))] + (255,)
    # ein paar Dornenspitzen nach aussen
    for _ in range(10):
        a = rnd.uniform(0, 2 * math.pi)
        for r in (14, 15):
            xx, yy = int(15.5 + math.cos(a) * r), int(15.5 + math.sin(a) * r)
            if 0 <= xx < 32 and 0 <= yy < 32:
                px[xx, yy] = farben[2] + (255,)
    img.save(os.path.join(TEX, "tumbleweed.png"))


def kachel_rauschen(rnd, n, zellen):
    """Kachelbares Wert-Rauschen n x n (0..1), zellen Stuetzpunkte je Achse."""
    g = [[rnd.random() for _ in range(zellen)] for _ in range(zellen)]
    out = np.zeros((n, n))
    for y in range(n):
        for x in range(n):
            fx, fy = x / n * zellen, y / n * zellen
            x0, y0 = int(fx), int(fy)
            tx, ty = fx - x0, fy - y0
            tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
            a, b = g[y0 % zellen][x0 % zellen], g[y0 % zellen][(x0 + 1) % zellen]
            c, d = g[(y0 + 1) % zellen][x0 % zellen], g[(y0 + 1) % zellen][(x0 + 1) % zellen]
            out[y, x] = (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty
    return out


def asche_overlay():
    """Asche auf Oberseiten im Aschesommer (OverlayModel, cutoutMipped), kachelbar.
    Stufe 1: verwehte Flocken und kleine Haeufchen, Stufe 2: geschlossene Ascheschicht mit Luecken und Holzkohle."""
    grau = [(188, 182, 174), (156, 151, 145), (128, 124, 119), (102, 99, 95), (78, 76, 73)]
    for stufe, schwelle in ((1, 0.58), (2, 0.36)):
        rnd = random.Random("asche_%d" % stufe)
        grob = kachel_rauschen(rnd, 16, 4)
        fein = kachel_rauschen(rnd, 16, 8)
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        for y in range(16):
            for x in range(16):
                v = 0.65 * grob[y, x] + 0.35 * fein[y, x]
                flocke = rnd.random() < (0.05 if stufe == 1 else 0.03)
                if v < schwelle and not flocke:
                    continue
                dicke = min(1.0, (v - schwelle) / (1 - schwelle) * 1.6) if v >= schwelle else 0.2
                i = int((1 - dicke) * 3.2 + rnd.random() * 1.6)
                c = grau[max(0, min(len(grau) - 1, i))]
                if stufe == 2 and rnd.random() < 0.04:
                    c = (46, 43, 42)          # Holzkohle
                if rnd.random() < 0.03:
                    c = (212, 206, 198)       # helle Flocke
                px[x, y] = c + (255,)
        img.save(os.path.join(TEX, "..", "block", "overlay_asche_%d.png" % stufe))


def main():
    asche_overlay()
    bluete_horizont()
    spiegelung("fata_morgana_see", see)
    spiegelung("fata_morgana_oase", oase)
    spiegelung("fata_morgana_riss", riss)
    nacht_licht()
    tumbleweed()


def vorschau(pfad):
    namen = sorted(os.listdir(TEX))
    s = Image.new("RGBA", (len(namen) * 260, 260), (150, 170, 190, 255))
    for i, n in enumerate(namen):
        im = Image.open(os.path.join(TEX, n)).convert("RGBA")
        f = 256 // max(im.width, im.height)
        im = im.resize((im.width * f, im.height * f), Image.NEAREST)
        s.paste(im, (i * 260, 0), im)
    s.save(pfad)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        vorschau(sys.argv[1])
