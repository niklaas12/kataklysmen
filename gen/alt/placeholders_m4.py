"""Platzhalter fuer M4 (Aschesommer, Der Glutfuerst). Die echten Assets entstehen separat.

    python gen/placeholders_m4.py

Texturen (passend zur Box-UV des Modells):
- textures/entity/glutfuerst_p1..p3, _panzer, _schlitz, _fuesse, _treffer: 256x256
  (Bein 0,0 und 40,0; Arm 80,0 und 120,0; Stiel 160,0; Hammerkopf 176,0; Rumpf 0,52; Kopf 100,52;
   Kronenzacke 164,52; Schulterplatte 0,104)
- textures/particle/asche.png (8x8), flimmern.png (16x16), dampf.png (8x8)
- textures/misc/tumbleweed.png (32x32), fata_morgana_see/oase/riss.png (128x64, Riss verschwommen)
- textures/item/brackwasser.png, brackwasser_eimer.png
GeckoLib-Modell und Animationen (geo/entity, animations/entity) schreibt das Skript ebenfalls.
Alle Zufallsmuster mit festem Seed, damit die Dateien bei jedem Lauf gleich sind.
"""
import json
import math
import os
import random

from PIL import Image, ImageFilter

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")
ROOT = os.path.join(ASSETS, "textures")

# Box-UV-Bereiche: (u, v, Breite, Hoehe) = (u, v, 2d+2w, d+h)
def box(u, v, w, h, d):
    return (u, v, u + 2 * d + 2 * w, v + d + h)


BEIN, ARM, STIEL, KOPF_H = (10, 40, 10), (10, 36, 10), (4, 40, 4), (16, 12, 12)
RUMPF, KOPF, ZACKE, PLATTE = (32, 32, 18), (16, 14, 16), (3, 6, 3), (12, 6, 14)
BEREICHE = {
    "bein_l": box(0, 0, *BEIN), "bein_r": box(40, 0, *BEIN),
    "arm_l": box(80, 0, *ARM), "arm_r": box(120, 0, *ARM),
    "stiel": box(160, 0, *STIEL), "hammer": box(176, 0, *KOPF_H),
    "rumpf": box(0, 52, *RUMPF), "kopf": box(100, 52, *KOPF),
    "zacke": box(164, 52, *ZACKE), "platte": box(0, 104, *PLATTE),
}


def rauschen(img, b, rgb, seed, streu=0.2):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for y in range(y0, min(y1, img.height)):
        for x in range(x0, min(x1, img.width)):
            v = 1.0 + rnd.uniform(-streu, streu)
            px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (255,)


def fugen(img, b, rgb, seed, n):
    """Gluehende Fugen (Magma in den Rissen)."""
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for _ in range(n):
        x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        for _ in range(rnd.randrange(5, 14)):
            px[x, y] = rgb + (255,)
            x = max(x0, min(x1 - 1, x + rnd.choice((-1, 0, 1))))
            y = max(y0, min(y1 - 1, y + rnd.choice((-1, 1))))


def glutfuerst(name, schlacke, fuge, fugen_n, seed, platten=(60, 55, 58), extra=None):
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    for teil, b in BEREICHE.items():
        farbe = platten if teil in ("platte", "zacke") and teil != "zacke" else schlacke
        if teil == "zacke":
            farbe = (255, 140, 40)
        if teil in ("stiel", "hammer"):
            farbe = tuple(int(c * 0.8) for c in schlacke)
        rauschen(img, b, farbe, seed + teil, 0.18)
        if fuge and teil not in ("zacke",):
            fugen(img, b, fuge, seed + teil + "_f", max(1, fugen_n * (b[2] - b[0]) * (b[3] - b[1]) // 2500))
    if extra:
        teil, rgb = extra
        b = BEREICHE[teil]
        rauschen(img, b, rgb, seed + "_extra", 0.1)
        fugen(img, b, (255, 255, 230), seed + "_extra_f", 12)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def partikel():
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random("asche")
    for y in range(2, 6):
        for x in range(2, 6):
            if rnd.random() > 0.25:
                g = rnd.randrange(90, 160)
                px[x, y] = (g, g, g, 230)
    img.save(os.path.join(ROOT, "particle", "asche.png"))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 / 7.5
            if d < 1:
                welle = 0.5 + 0.5 * math.sin(y * 1.3 + x * 0.3)
                px[x, y] = (255, 245, 230, int(110 * (1 - d) * welle))
    img.save(os.path.join(ROOT, "particle", "flimmern.png"))
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    px = img.load()
    for y in range(8):
        for x in range(8):
            d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5 / 3.5
            if d < 1:
                px[x, y] = (240, 240, 240, int(200 * (1 - d)))
    img.save(os.path.join(ROOT, "particle", "dampf.png"))


def tumbleweed():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random("tumbleweed")
    for _ in range(60):
        a = rnd.uniform(0, math.pi * 2)
        r0, r1 = rnd.uniform(2, 8), rnd.uniform(9, 15)
        for t in range(24):
            r = r0 + (r1 - r0) * t / 23
            x = int(15.5 + math.cos(a + t * 0.12) * r)
            y = int(15.5 + math.sin(a + t * 0.12) * r)
            if 0 <= x < 32 and 0 <= y < 32:
                g = rnd.randrange(-15, 15)
                px[x, y] = (150 + g, 115 + g, 70 + g, 255)
    img.save(os.path.join(ROOT, "misc", "tumbleweed.png"))


def spiegelung(name, wasser, palmen, riss):
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random(name)
    for y in range(64):
        for x in range(128):
            rand = min(x, 127 - x) / 30.0
            hoehe = 1 - abs(y - 40) / 24.0
            a = max(0.0, min(1.0, rand)) * max(0.0, hoehe)
            if a <= 0:
                continue
            if riss:
                d = ((x - 64) / 22.0) ** 2 + ((y - 34) / 26.0) ** 2
                if d < 1:
                    px[x, y] = (int(90 + 80 * (1 - d)), 30, int(140 + 90 * (1 - d)), int(220 * a))
                continue
            if y >= 36:
                w = 0.85 + 0.15 * math.sin(x * 0.4 + y * 1.7)
                px[x, y] = (int(wasser[0] * w), int(wasser[1] * w), int(wasser[2] * w), int(200 * a))
            elif palmen:
                for px0 in (40, 78, 92):
                    if abs(x - px0) <= 1 and y > 16:
                        px[x, y] = (60, 50, 35, int(230 * a))
                    if abs(y - 16) <= 2 and abs(x - px0) <= 9 - abs(y - 16) * 2:
                        px[x, y] = (50, 90, 45, int(230 * a))
    if riss:
        img = img.filter(ImageFilter.GaussianBlur(2.5))
    img.save(os.path.join(ROOT, "misc", name + ".png"))


def items():
    for name, inhalt in (("brackwasser", (95, 105, 70)), ("brackwasser_eimer", (95, 105, 70))):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        px = img.load()
        if name == "brackwasser":
            for y in range(4, 15):
                for x in range(4, 12):
                    rand = x in (4, 11) or y == 14
                    if y < 7 and not (6 <= x <= 9):
                        continue
                    px[x, y] = (200, 220, 230, 255) if rand or y < 7 else inhalt + (255,)
            for x in range(6, 10):
                px[x, 3] = (140, 100, 60, 255)
        else:
            for y in range(4, 15):
                breite = 5 - (y - 4) // 4
                for x in range(8 - breite - 1, 8 + breite + 1):
                    rand = x in (8 - breite - 1, 8 + breite) or y == 14
                    px[x, y] = (170, 170, 175, 255) if rand else (inhalt + (255,) if y < 8 else (150, 150, 155, 255))
            for x in range(3, 13):
                px[x, 2 if 5 < x < 10 else 3] = (120, 120, 125, 255)
        img.save(os.path.join(ROOT, "item", name + ".png"))


# ---------------------------------------------------------------- Modell

def wuerfel(origin, size, uv, pivot=None, rotation=None):
    c = {"origin": origin, "size": size, "uv": uv}
    if pivot:
        c["pivot"] = pivot
    if rotation:
        c["rotation"] = rotation
    return c


def modell():
    def uv(n):
        return [BEREICHE[n][0], BEREICHE[n][1]]
    zacken = [wuerfel([x - 1.5, 86, -1.5 + dz], list(ZACKE), uv("zacke")) for x, dz in ((-6, -6), (0, -7), (6, -6), (-7, 0), (7, 0))]
    bones = [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "bein_l", "parent": "root", "pivot": [-7, 40, 0], "cubes": [wuerfel([-12, 0, -5], list(BEIN), uv("bein_l"))]},
        {"name": "bein_r", "parent": "root", "pivot": [7, 40, 0], "cubes": [wuerfel([2, 0, -5], list(BEIN), uv("bein_r"))]},
        {"name": "rumpf", "parent": "root", "pivot": [0, 40, 0], "cubes": [wuerfel([-16, 40, -9], list(RUMPF), uv("rumpf"))]},
        {"name": "kopf", "parent": "rumpf", "pivot": [0, 72, 0], "cubes": [wuerfel([-8, 72, -8], list(KOPF), uv("kopf"))] + zacken},
        {"name": "schultern", "parent": "rumpf", "pivot": [0, 72, 0], "cubes": [
            wuerfel([-28, 70, -7], list(PLATTE), uv("platte")), wuerfel([16, 70, -7], list(PLATTE), uv("platte"))]},
        {"name": "arm_l", "parent": "rumpf", "pivot": [-21, 70, 0], "cubes": [wuerfel([-26, 34, -5], list(ARM), uv("arm_l"))]},
        {"name": "arm_r", "parent": "rumpf", "pivot": [21, 70, 0], "cubes": [wuerfel([16, 34, -5], list(ARM), uv("arm_r"))]},
        {"name": "hammer", "parent": "arm_r", "pivot": [21, 36, 0], "cubes": [
            wuerfel([19, 10, -2], list(STIEL), uv("stiel")),
            wuerfel([13, 2, -6], list(KOPF_H), uv("hammer"))]},
    ]
    g = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.glutfuerst", "texture_width": 256, "texture_height": 256,
                        "visible_bounds_width": 5, "visible_bounds_height": 7, "visible_bounds_offset": [0, 3.5, 0]},
        "bones": bones}]}
    with open(os.path.join(ASSETS, "geo", "entity", "glutfuerst.geo.json"), "w", encoding="utf-8") as f:
        json.dump(g, f, indent=1)
    anim = {"format_version": "1.8.0", "animations": {
        "animation.glutfuerst.stehen": {"loop": True, "animation_length": 3.0, "bones": {
            "rumpf": {"scale": {"0.0": [1, 1, 1], "1.5": [1.02, 1.03, 1.02], "3.0": [1, 1, 1]}},
            "arm_l": {"rotation": {"0.0": [0, 0, 0], "1.5": [4, 0, -3], "3.0": [0, 0, 0]}},
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "1.5": [-4, 0, 3], "3.0": [0, 0, 0]}}}},
        "animation.glutfuerst.schlag": {"loop": False, "animation_length": 0.75, "bones": {
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "0.35": [-160, 0, 0], "0.55": [20, 0, 0], "0.75": [0, 0, 0]}},
            "rumpf": {"rotation": {"0.0": [0, 0, 0], "0.35": [-8, 0, 0], "0.55": [12, 0, 0], "0.75": [0, 0, 0]}}}}}}
    with open(os.path.join(ASSETS, "animations", "entity", "glutfuerst.animation.json"), "w", encoding="utf-8") as f:
        json.dump(anim, f, indent=1)


def main():
    for d in ("entity", "particle", "item", "misc"):
        os.makedirs(os.path.join(ROOT, d), exist_ok=True)
    for d in ("geo/entity", "animations/entity"):
        os.makedirs(os.path.join(ASSETS, d), exist_ok=True)
    schlacke = (70, 55, 50)
    glutfuerst("glutfuerst_p1", schlacke, (230, 90, 20), 6, "p1")
    glutfuerst("glutfuerst_p2", schlacke, (255, 150, 40), 12, "p2")
    glutfuerst("glutfuerst_p3", (220, 120, 50), (255, 240, 200), 20, "p3", platten=(220, 120, 50))
    glutfuerst("glutfuerst_panzer", (95, 90, 92), (180, 70, 20), 3, "panzer", platten=(120, 115, 118))
    glutfuerst("glutfuerst_schlitz", schlacke, (230, 90, 20), 6, "schlitz", extra=("kopf", (255, 230, 120)))
    glutfuerst("glutfuerst_fuesse", schlacke, (230, 90, 20), 6, "fuesse", extra=("bein_l", (120, 255, 120)))
    glutfuerst("glutfuerst_treffer", (120, 90, 80), (255, 200, 120), 14, "treffer")
    partikel()
    tumbleweed()
    spiegelung("fata_morgana_see", (110, 160, 210), False, False)
    spiegelung("fata_morgana_oase", (90, 150, 190), True, False)
    spiegelung("fata_morgana_riss", (0, 0, 0), False, True)
    items()
    modell()
    print("M4-Platzhalter geschrieben nach", os.path.abspath(ASSETS))


if __name__ == "__main__":
    main()
