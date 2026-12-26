"""Platzhalter fuer M3 (Ewiger Winter, Das Winterherz). Die echten Assets entstehen separat.

    python gen/placeholders_m3.py

Texturen (passend zur Box-UV der Modelle):
- textures/entity/winterherz_p1..p3, _leuchtet, _panzer, _treffer: 128x128
  (Kern 0,0 64x32; Rippe 64,0 12x47; Ader 80,0 12x33)
- textures/entity/winterherz_saeule(_leuchtet): 128x128 (Saeule 0,0 96x104)
- textures/entity/winterherz_ader(_leuchtet), winterherz_splitter(_leuchtet): 64x64 (0,0)
- textures/particle/schnee.png (8x8 Flocke), atem.png (8x8 weicher Fleck)
- textures/item/waermestein.png, textures/mob_effect/eingefroren.png
GeckoLib-Modelle und Animationen (geo/entity, animations/entity) schreibt das Skript ebenfalls.
Alle Zufallsmuster mit festem Seed, damit die Dateien bei jedem Lauf gleich sind.
"""
import json
import math
import os
import random

from PIL import Image

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")
ROOT = os.path.join(ASSETS, "textures")


def rauschen(img, box, rgb, seed, streu=0.25, alpha=255):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            v = 1.0 + rnd.uniform(-streu, streu)
            px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (alpha,)


def risse(img, box, rgb, seed, n=10):
    """Helle Risslinien (Leuchtflaechen) in einem Bereich."""
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = box
    for _ in range(n):
        x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        for _ in range(rnd.randrange(4, 12)):
            px[x, y] = rgb + (255,)
            x = max(x0, min(x1 - 1, x + rnd.choice((-1, 0, 1))))
            y = max(y0, min(y1 - 1, y + rnd.choice((-1, 1))))


def herz(name, kern, rippe, ader, riss, seed):
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    rauschen(img, (0, 0, 64, 32), kern, seed + "_kern", 0.12)
    rauschen(img, (64, 0, 76, 47), rippe, seed + "_rippe", 0.15)
    rauschen(img, (80, 0, 92, 33), ader, seed + "_ader", 0.15)
    if riss:
        risse(img, (0, 0, 64, 32), riss, seed + "_riss", 14)
        risse(img, (64, 0, 76, 47), riss, seed + "_riss2", 5)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def teil(name, groesse, box, rgb, leucht, seed):
    for suffix, farbe, riss in (("", rgb, None), ("_leuchtet", leucht, (255, 255, 255))):
        img = Image.new("RGBA", groesse, (0, 0, 0, 0))
        rauschen(img, box, farbe, seed + suffix, 0.18)
        if riss:
            risse(img, box, riss, seed + "_riss", 10)
        img.save(os.path.join(ROOT, "entity", name + suffix + ".png"))


def partikel():
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    px = img.load()
    for i in range(1, 7):
        px[i, i] = px[7 - i, i] = (245, 250, 255, 230)
        px[3, i] = px[4, i] = (245, 250, 255, 200)
    img.save(os.path.join(ROOT, "particle", "schnee.png"))
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    px = img.load()
    for y in range(8):
        for x in range(8):
            d = ((x - 3.5) ** 2 + (y - 3.5) ** 2) ** 0.5 / 3.5
            if d < 1:
                px[x, y] = (240, 244, 248, int(220 * (1 - d) ** 1.5))
    img.save(os.path.join(ROOT, "particle", "atem.png"))


def waermestein():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random("waermestein")
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 6.0) ** 2 + ((y - 8.5) / 5.0) ** 2
            if d <= 1:
                glut = 1 - d
                px[x, y] = (int(120 + 135 * glut), int(60 + 90 * glut * glut), int(40 * glut), 255) if rnd.random() > 0.08 else (70, 60, 55, 255)
    img.save(os.path.join(ROOT, "item", "waermestein.png"))


def effekt():
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    px = img.load()
    for i in range(18):
        for c in ((i, 9), (9, i)):
            if 1 <= c[0] <= 16 and 1 <= c[1] <= 16:
                px[c] = (168, 228, 255, 255)
    for i in range(3, 15):
        px[i, i] = px[17 - i, i] = (200, 240, 255, 255)
    img.save(os.path.join(ROOT, "mob_effect", "eingefroren.png"))


# ---------------------------------------------------------------- Modelle

def geo(name, w, h, bones, vb=(4, 7)):
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + name, "texture_width": w, "texture_height": h,
                        "visible_bounds_width": vb[0], "visible_bounds_height": vb[1], "visible_bounds_offset": [0, vb[1] / 2, 0]},
        "bones": bones}]}


def modelle():
    # Winterherz: Kern mit Rippenkaefig, darunter haengende Adern (der Kern schwebt ueber dem Boden)
    rippen = []
    for i in range(8):
        a = math.pi * 2 * i / 8
        rippen.append({"origin": [round(math.cos(a) * 14 - 1.5, 2), 42, round(math.sin(a) * 14 - 1.5, 2)], "size": [3, 44, 3],
                       "pivot": [0, 64, 0], "rotation": [0, round(-math.degrees(a), 2), 0], "uv": [64, 0]})
    adern = []
    for i in range(3):
        a = math.pi * 2 * i / 3
        adern.append({"origin": [round(math.cos(a) * 6 - 1.5, 2), 12, round(math.sin(a) * 6 - 1.5, 2)], "size": [3, 30, 3], "uv": [80, 0]})
    herz_geo = geo("winterherz", 128, 128, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "herz", "parent": "root", "pivot": [0, 64, 0]},
        {"name": "kern", "parent": "herz", "pivot": [0, 64, 0], "cubes": [{"origin": [-8, 56, -8], "size": [16, 16, 16], "uv": [0, 0]}]},
        {"name": "rippen", "parent": "herz", "pivot": [0, 64, 0], "cubes": rippen},
        {"name": "adern", "parent": "root", "pivot": [0, 42, 0], "cubes": adern},
    ], (4, 7))
    saeule = geo("winterherz_saeule", 128, 128, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "teil", "parent": "root", "pivot": [0, 0, 0], "cubes": [{"origin": [-12, 0, -12], "size": [24, 80, 24], "uv": [0, 0]}]}], (2, 5))
    ader = geo("winterherz_ader", 64, 64, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "teil", "parent": "root", "pivot": [0, 20, 0], "cubes": [{"origin": [-6, 0, -6], "size": [12, 40, 12], "uv": [0, 0]}]}], (1.5, 3))
    splitter = geo("winterherz_splitter", 64, 64, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "teil", "parent": "root", "pivot": [0, 8, 0], "cubes": [{"origin": [-6, 2, -6], "size": [12, 12, 12], "pivot": [0, 8, 0], "rotation": [45, 0, 45], "uv": [0, 0]}]}], (1.5, 1.5))
    for n, g in (("winterherz", herz_geo), ("winterherz_saeule", saeule), ("winterherz_ader", ader), ("winterherz_splitter", splitter)):
        with open(os.path.join(ASSETS, "geo", "entity", n + ".geo.json"), "w", encoding="utf-8") as f:
            json.dump(g, f, indent=1)

    anim_herz = {"format_version": "1.8.0", "animations": {
        "animation.winterherz.schlag": {"loop": True, "animation_length": 1.0, "bones": {
            "kern": {"scale": {"0.0": [1, 1, 1], "0.15": [1.15, 1.15, 1.15], "0.3": [1, 1, 1], "0.45": [1.08, 1.08, 1.08], "0.6": [1, 1, 1]}},
            "herz": {"position": {"0.0": [0, 0, 0], "0.5": [0, 1, 0], "1.0": [0, 0, 0]}}}},
        "animation.winterherz.splitter": {"loop": True, "animation_length": 2.0, "bones": {
            "rippen": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 180, 0], "2.0": [0, 360, 0]}},
            "kern": {"scale": {"0.0": [0.75, 0.75, 0.75], "1.0": [0.85, 0.85, 0.85], "2.0": [0.75, 0.75, 0.75]}}}}}}
    anim_teil = {"format_version": "1.8.0", "animations": {
        "animation.winterherz_teil.ruhig": {"loop": True, "animation_length": 4.0, "bones": {
            "teil": {"rotation": {"0.0": [0, 0, 0], "2.0": [0, 10, 0], "4.0": [0, 0, 0]}}}},
        "animation.winterherz_teil.leuchten": {"loop": True, "animation_length": 0.8, "bones": {
            "teil": {"scale": {"0.0": [1, 1, 1], "0.4": [1.12, 1.12, 1.12], "0.8": [1, 1, 1]}}}}}}
    for n, a in (("winterherz", anim_herz), ("winterherz_teil", anim_teil)):
        with open(os.path.join(ASSETS, "animations", "entity", n + ".animation.json"), "w", encoding="utf-8") as f:
            json.dump(a, f, indent=1)


def main():
    for d in ("entity", "particle", "item", "mob_effect"):
        os.makedirs(os.path.join(ROOT, d), exist_ok=True)
    for d in ("geo/entity", "animations/entity"):
        os.makedirs(os.path.join(ASSETS, d), exist_ok=True)
    eis, rippe, ader = (120, 175, 225), (175, 215, 240), (140, 190, 230)
    herz("winterherz_p1", (90, 130, 170), (200, 225, 245), ader, None, "p1")
    herz("winterherz_p2", (150, 200, 240), (120, 170, 215), ader, (220, 245, 255), "p2")
    herz("winterherz_p3", (235, 245, 255), (150, 200, 235), ader, (255, 255, 255), "p3")
    herz("winterherz_leuchtet", (255, 250, 210), rippe, ader, (255, 255, 255), "leuchtet")
    herz("winterherz_panzer", (215, 230, 240), (235, 242, 248), (210, 225, 238), None, "panzer")
    herz("winterherz_treffer", eis, rippe, ader, (230, 250, 255), "treffer")
    teil("winterherz_saeule", (128, 128), (0, 0, 96, 104), (110, 160, 210), (255, 170, 110), "saeule")
    teil("winterherz_ader", (64, 64), (0, 0, 48, 52), (120, 175, 225), (140, 255, 140), "ader")
    teil("winterherz_splitter", (64, 64), (0, 0, 48, 24), (190, 225, 250), (255, 255, 200), "splitter")
    partikel()
    waermestein()
    effekt()
    modelle()
    print("M3-Platzhalter geschrieben nach", os.path.abspath(ASSETS))


if __name__ == "__main__":
    main()
