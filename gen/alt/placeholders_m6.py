"""Platzhalter fuer M6 (Ewige Nacht, Der Lichtschlinger). Die echten Assets entstehen separat.

    python gen/placeholders_m6.py

Texturen (passend zur Box-UV der Modelle):
- textures/entity/lichtschlinger_p1..p3, _panzer, _kern, _maul, _treffer: 256x256
  (Schleppe 0,0; Rumpf 40,0; Kopf 92,0; Maul 140,0; Arme 0,64 und 28,64; Kern 60,64)
- textures/entity/altar_an, altar_aus: 128x128 (Sockel 0,0; Saeule 0,28; Schale 40,28; Flamme 0,48)
- textures/entity/schattenhand: 64x64 (Arm 0,0; Hand 24,0; Finger 24,12)
- textures/particle/schatten.png (16x16, weich, weiss: die Farbe kommt aus dem Code)
- textures/misc/nacht_licht.png (64x64, kalter Lichtpunkt des Hinweises, weiss, additiv gezeichnet)
GeckoLib-Modelle und Animationen (geo/entity, animations/entity) schreibt das Skript ebenfalls.
Alle Zufallsmuster mit festem Seed, damit die Dateien bei jedem Lauf gleich sind.
"""
import json
import math
import os
import random

from PIL import Image, ImageFilter

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")
ROOT = os.path.join(ASSETS, "textures")


def box(u, v, w, h, d):
    return (u, v, u + 2 * d + 2 * w, v + d + h)


SCHLEPPE, RUMPF, KOPF, MAUL, ARM, KERN = (10, 30, 8), (14, 40, 10), (12, 12, 10), (8, 4, 2), (6, 56, 6), (6, 6, 6)
BEREICHE = {
    "schleppe": box(0, 0, *SCHLEPPE), "rumpf": box(40, 0, *RUMPF), "kopf": box(92, 0, *KOPF), "maul": box(140, 0, *MAUL),
    "arm_l": box(0, 64, *ARM), "arm_r": box(28, 64, *ARM), "kern": box(60, 64, *KERN),
}
SOCKEL, SAEULE, SCHALE, FLAMME = (16, 10, 16), (8, 8, 8), (12, 4, 12), (6, 8, 6)
ALTAR = {"sockel": box(0, 0, *SOCKEL), "saeule": box(0, 28, *SAEULE), "schale": box(40, 28, *SCHALE), "flamme": box(0, 48, *FLAMME)}
UNTERARM, HAND, FINGER = (6, 20, 6), (10, 6, 4), (2, 8, 2)
HAENDE = {"unterarm": box(0, 0, *UNTERARM), "hand": box(24, 0, *HAND), "finger": box(24, 12, *FINGER)}


def rauschen(img, b, rgb, seed, streu=0.2, alpha=255):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for y in range(y0, min(y1, img.height)):
        for x in range(x0, min(x1, img.width)):
            v = 1.0 + rnd.uniform(-streu, streu)
            px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (alpha,)


def flecken(img, b, rgb, seed, n, groesse=1):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for _ in range(n):
        x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        for dx in range(groesse):
            for dy in range(groesse):
                if x + dx < x1 and y + dy < y1:
                    px[x + dx, y + dy] = rgb + (255,)


def kontur(img, b, rgb):
    """Kalte Kontur am Rand des UV-Bereichs (haelt die Silhouette in der Dunkelheit lesbar)."""
    px = img.load()
    x0, y0, x1, y1 = b
    for x in range(x0, x1):
        px[x, y0] = rgb + (255,)
        px[x, y1 - 1] = rgb + (255,)
    for y in range(y0, y1):
        px[x0, y] = rgb + (255,)
        px[x1 - 1, y] = rgb + (255,)


def risse(img, b, rgb, seed, n):
    """Lichtrisse: kurze, gezackte Linien."""
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for _ in range(n):
        x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        for _ in range(rnd.randrange(3, 9)):
            px[x, y] = rgb + (255,)
            y = min(y1 - 1, y + 1)
            x = max(x0, min(x1 - 1, x + rnd.choice((-1, 0, 1))))


def lichtschlinger(name, koerper, kern, seed, kontur_rgb=(110, 90, 255), maul=(40, 10, 50), extra=None, risse_n=0):
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    for teil, b in BEREICHE.items():
        if teil == "kern":
            rauschen(img, b, kern, seed + teil, 0.08)
        elif teil == "maul":
            rauschen(img, b, maul, seed + teil, 0.1)
        else:
            rauschen(img, b, koerper, seed + teil, 0.25)
            flecken(img, b, tuple(min(255, c + 25) for c in koerper), seed + teil + "f", (b[2] - b[0]) * (b[3] - b[1]) // 40, 2)
            kontur(img, b, kontur_rgb)
            if risse_n:
                risse(img, b, kern, seed + teil + "r", risse_n)
    if extra:
        teil, rgb = extra
        rauschen(img, BEREICHE[teil], rgb, seed + "_extra", 0.1)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def altar(name, flamme):
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    rauschen(img, ALTAR["sockel"], (60, 58, 70), name + "s", 0.15)
    flecken(img, ALTAR["sockel"], (95, 90, 110), name + "sf", 80, 1)
    rauschen(img, ALTAR["saeule"], (75, 70, 85), name + "p", 0.15)
    rauschen(img, ALTAR["schale"], (120, 100, 70), name + "b", 0.12)
    if flamme:
        rauschen(img, ALTAR["flamme"], (255, 215, 140), name + "f", 0.1)
        flecken(img, ALTAR["flamme"], (255, 250, 220), name + "ff", 30, 1)
    else:
        # erloschen: nur Asche in der Schale, die Flamme bleibt durchsichtig
        flecken(img, ALTAR["schale"], (50, 50, 50), name + "a", 60, 1)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def schattenhand():
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for teil, b in HAENDE.items():
        rauschen(img, b, (16, 10, 26), "hand" + teil, 0.3)
        kontur(img, b, (110, 90, 255) if teil == "finger" else (60, 45, 130))
    img.save(os.path.join(ROOT, "entity", "schattenhand.png"))


def punkt(name, groesse, haerte):
    img = Image.new("RGBA", (groesse, groesse), (0, 0, 0, 0))
    px = img.load()
    m = (groesse - 1) / 2
    for y in range(groesse):
        for x in range(groesse):
            d = math.hypot(x - m, y - m) / (groesse / 2)
            if d < 1:
                px[x, y] = (255, 255, 255, int(255 * (1 - d) ** haerte))
    img.save(os.path.join(ROOT, "particle", name + ".png"))


def nacht_licht():
    """Kalter Lichtpunkt: heller Kern, weicher Schein, vier feine Strahlen."""
    g = 64
    img = Image.new("RGBA", (g, g), (0, 0, 0, 0))
    px = img.load()
    m = (g - 1) / 2
    for y in range(g):
        for x in range(g):
            dx, dy = x - m, y - m
            d = math.hypot(dx, dy) / (g / 2)
            a = max(0.0, 1 - d) ** 2.2
            strahl = max(0.0, 1 - d) * max(math.exp(-abs(dx) * 0.9), math.exp(-abs(dy) * 0.9)) * 0.6
            kern = 1.0 if d < 0.08 else 0.0
            v = min(1.0, a + strahl + kern)
            if v > 0.004:
                px[x, y] = (255, 255, 255, int(255 * v))
    img = img.filter(ImageFilter.GaussianBlur(0.6))
    img.save(os.path.join(ROOT, "misc", "nacht_licht.png"))


# ---------------------------------------------------------------- Modelle

def wuerfel(origin, size, uv, pivot=None, rotation=None):
    c = {"origin": origin, "size": size, "uv": uv}
    if pivot:
        c["pivot"] = pivot
    if rotation:
        c["rotation"] = rotation
    return c


def geo(name, breite, hoehe, tw, th, bones):
    g = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name, "texture_width": tw, "texture_height": th,
                        "visible_bounds_width": breite, "visible_bounds_height": hoehe, "visible_bounds_offset": [0, hoehe / 2, 0]},
        "bones": bones}]}
    with open(os.path.join(ASSETS, "geo", "entity", name + ".geo.json"), "w", encoding="utf-8") as f:
        json.dump(g, f, indent=1)


def animation(name, anims):
    with open(os.path.join(ASSETS, "animations", "entity", name + ".animation.json"), "w", encoding="utf-8") as f:
        json.dump({"format_version": "1.8.0", "animations": anims}, f, indent=1)


def modelle():
    def uv(bereiche, n):
        return [bereiche[n][0], bereiche[n][1]]

    # Lichtschlinger: hoch und schmal (5 Bloecke), ueberlange Arme, Maul statt Gesicht, Kern in der Brust
    L = BEREICHE
    geo("lichtschlinger", 4, 7, 256, 256, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "schleppe", "parent": "root", "pivot": [0, 30, 0], "cubes": [wuerfel([-5, 0, -4], list(SCHLEPPE), uv(L, "schleppe"))]},
        {"name": "rumpf", "parent": "root", "pivot": [0, 30, 0], "cubes": [wuerfel([-7, 30, -5], list(RUMPF), uv(L, "rumpf"))]},
        {"name": "kern", "parent": "rumpf", "pivot": [0, 49, -5], "cubes": [wuerfel([-3, 46, -6.5], list(KERN), uv(L, "kern"))]},
        {"name": "kopf", "parent": "rumpf", "pivot": [0, 70, 0], "cubes": [wuerfel([-6, 70, -5], list(KOPF), uv(L, "kopf"))]},
        {"name": "maul", "parent": "kopf", "pivot": [0, 74, -5], "cubes": [wuerfel([-4, 73, -6], list(MAUL), uv(L, "maul"))]},
        {"name": "arm_l", "parent": "rumpf", "pivot": [-10, 68, 0], "cubes": [wuerfel([-13, 14, -3], list(ARM), uv(L, "arm_l"))]},
        {"name": "arm_r", "parent": "rumpf", "pivot": [10, 68, 0], "cubes": [wuerfel([7, 14, -3], list(ARM), uv(L, "arm_r"))]},
    ])
    animation("lichtschlinger", {
        "animation.lichtschlinger.schweben": {"loop": True, "animation_length": 4.0, "bones": {
            "root": {"position": {"0.0": [0, 0, 0], "2.0": [0, 2, 0], "4.0": [0, 0, 0]}},
            "schleppe": {"rotation": {"0.0": [0, 0, 0], "2.0": [6, 0, 3], "4.0": [0, 0, 0]}},
            "arm_l": {"rotation": {"0.0": [0, 0, 0], "2.0": [5, 0, -3], "4.0": [0, 0, 0]}},
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "2.0": [-5, 0, 3], "4.0": [0, 0, 0]}},
            "kern": {"scale": {"0.0": [1, 1, 1], "2.0": [1.15, 1.15, 1.15], "4.0": [1, 1, 1]}}}},
        "animation.lichtschlinger.maul": {"loop": True, "animation_length": 1.0, "bones": {
            "kopf": {"rotation": {"0.0": [-15, 0, 0], "0.5": [-20, 0, 0], "1.0": [-15, 0, 0]}},
            "maul": {"scale": {"0.0": [1.4, 3, 1], "0.5": [1.6, 3.6, 1], "1.0": [1.4, 3, 1]}},
            "arm_l": {"rotation": {"0.0": [-40, 0, -15], "1.0": [-40, 0, -15]}},
            "arm_r": {"rotation": {"0.0": [-40, 0, 15], "1.0": [-40, 0, 15]}}}},
        "animation.lichtschlinger.fressen": {"loop": False, "animation_length": 1.0, "bones": {
            "kopf": {"rotation": {"0.0": [0, 0, 0], "0.4": [25, 0, 0], "1.0": [0, 0, 0]}},
            "maul": {"scale": {"0.0": [1, 1, 1], "0.3": [1.5, 3, 1], "0.6": [1, 1, 1], "1.0": [1, 1, 1]}},
            "arm_l": {"rotation": {"0.0": [0, 0, 0], "0.4": [-70, 0, 0], "1.0": [0, 0, 0]}},
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "0.4": [-70, 0, 0], "1.0": [0, 0, 0]}}}}})

    # Altar: Sockel, Saeule, Schale, Flamme
    A = ALTAR
    geo("altar", 2, 2.5, 128, 128, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "sockel", "parent": "root", "pivot": [0, 0, 0], "cubes": [wuerfel([-8, 0, -8], list(SOCKEL), uv(A, "sockel"))]},
        {"name": "saeule", "parent": "sockel", "pivot": [0, 10, 0], "cubes": [wuerfel([-4, 10, -4], list(SAEULE), uv(A, "saeule"))]},
        {"name": "schale", "parent": "saeule", "pivot": [0, 18, 0], "cubes": [wuerfel([-6, 18, -6], list(SCHALE), uv(A, "schale"))]},
        {"name": "flamme", "parent": "schale", "pivot": [0, 22, 0], "cubes": [wuerfel([-3, 22, -3], list(FLAMME), uv(A, "flamme"))]},
    ])
    animation("altar", {
        "animation.altar.brennen": {"loop": True, "animation_length": 1.0, "bones": {
            "flamme": {"scale": {"0.0": [1, 1, 1], "0.5": [1.1, 1.25, 1.1], "1.0": [1, 1, 1]},
                       "rotation": {"0.0": [0, 0, 0], "0.5": [0, 20, 0], "1.0": [0, 0, 0]}}}},
        "animation.altar.aus": {"loop": True, "animation_length": 1.0, "bones": {
            "flamme": {"scale": {"0.0": [0, 0, 0], "1.0": [0, 0, 0]}}}}})

    # Schattenhand: Unterarm aus dem Boden, flache Hand, vier Finger
    H = HAENDE
    finger = []
    for i, x in enumerate((-4.5, -1.5, 1.5, 4.5)):
        finger.append({"name": "finger%d" % i, "parent": "hand", "pivot": [x, 26, 0],
                       "cubes": [wuerfel([x - 1, 26, -1], list(FINGER), uv(H, "finger"))]})
    geo("schattenhand", 1.5, 2.5, 64, 64, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "unterarm", "parent": "root", "pivot": [0, 0, 0], "cubes": [wuerfel([-3, 0, -3], list(UNTERARM), uv(H, "unterarm"))]},
        {"name": "hand", "parent": "unterarm", "pivot": [0, 20, 0], "cubes": [wuerfel([-5, 20, -2], list(HAND), uv(H, "hand"))]},
    ] + finger)
    greifen = {"unterarm": {"rotation": {"0.0": [0, 0, 0], "0.6": [8, 0, 4], "1.2": [0, 0, 0]}}}
    for i in range(4):
        greifen["finger%d" % i] = {"rotation": {"0.0": [0, 0, 0], "0.6": [55, 0, 0], "1.2": [0, 0, 0]}}
    animation("schattenhand", {"animation.schattenhand.greifen": {"loop": True, "animation_length": 1.2, "bones": greifen}})


def main():
    for d in ("entity", "particle", "misc"):
        os.makedirs(os.path.join(ROOT, d), exist_ok=True)
    for d in ("geo/entity", "animations/entity"):
        os.makedirs(os.path.join(ASSETS, d), exist_ok=True)
    schwarz = (14, 9, 24)
    lichtschlinger("lichtschlinger_p1", schwarz, (150, 160, 210), "p1")
    lichtschlinger("lichtschlinger_p2", (9, 6, 16), (200, 205, 240), "p2")
    lichtschlinger("lichtschlinger_p3", (6, 4, 12), (255, 250, 220), "p3", risse_n=4)
    lichtschlinger("lichtschlinger_panzer", (70, 60, 95), (150, 160, 210), "panzer", kontur_rgb=(170, 160, 220))
    lichtschlinger("lichtschlinger_kern", schwarz, (255, 255, 240), "kern", risse_n=8, extra=("rumpf", (40, 30, 70)))
    lichtschlinger("lichtschlinger_maul", schwarz, (150, 160, 210), "maul", maul=(170, 50, 140))
    lichtschlinger("lichtschlinger_treffer", (80, 60, 120), (220, 220, 255), "treffer", kontur_rgb=(200, 190, 255))
    altar("altar_an", True)
    altar("altar_aus", False)
    schattenhand()
    punkt("schatten", 16, 1.2)
    nacht_licht()
    modelle()
    print("M6-Platzhalter geschrieben nach", os.path.abspath(ASSETS))


if __name__ == "__main__":
    main()
