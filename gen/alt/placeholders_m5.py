"""Platzhalter fuer M5 (Wucherung, Der Urwuchs). Die echten Assets entstehen separat.

    python gen/placeholders_m5.py

Texturen (passend zur Box-UV der Modelle):
- textures/entity/urwuchs_p1..p3, _panzer, _bluete, _stock, _treffer: 256x256
  (Wurzelbein 0,0 und 40,0; Rankenarm 80,0 und 112,0; Stamm 0,48; Kopf 100,48; Bluete 160,48; Pilz 200,48; Dorn 216,48)
- textures/entity/ranke, dornen, wurzel (Modell "ranke"), wurzelknoten, setzling: 64x64
- textures/particle/sporen.png, leuchten.png (8x8), pollen.png (16x16), weiss: die Farbe kommt aus dem Code
- textures/misc/bluete_horizont.png (128x128, verschwommen)
- textures/item/pollenmaske.png, raeucherwerk.png; textures/mob_effect/festgehalten.png, raeucherduft.png (18x18)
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


BEIN, ARM, RUMPF, KOPF = (10, 36, 10), (8, 40, 8), (30, 36, 20), (16, 14, 14)
BLUETE, PILZ, DORN = (14, 14, 6), (4, 4, 4), (2, 2, 2)
BEREICHE = {
    "bein_l": box(0, 0, *BEIN), "bein_r": box(40, 0, *BEIN),
    "arm_l": box(80, 0, *ARM), "arm_r": box(112, 0, *ARM),
    "rumpf": box(0, 48, *RUMPF), "kopf": box(100, 48, *KOPF),
    "bluete": box(160, 48, *BLUETE), "pilz": box(200, 48, *PILZ), "dorn": box(216, 48, *DORN),
}


def rauschen(img, b, rgb, seed, streu=0.2):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for y in range(y0, min(y1, img.height)):
        for x in range(x0, min(x1, img.width)):
            v = 1.0 + rnd.uniform(-streu, streu)
            px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (255,)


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


def adern(img, b, rgb, seed, n):
    """Leuchtadern: kurze senkrechte Linien."""
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = b
    for _ in range(n):
        x, y = rnd.randrange(x0, x1), rnd.randrange(y0, y1)
        for _ in range(rnd.randrange(4, 10)):
            px[x, y] = rgb + (255,)
            y = min(y1 - 1, y + 1)
            x = max(x0, min(x1 - 1, x + rnd.choice((-1, 0, 0, 1))))


def urwuchs(name, rinde, moos, bluete, blumen, seed, ader=(150, 255, 110), extra=None):
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    for teil, b in BEREICHE.items():
        if teil == "bluete":
            rauschen(img, b, bluete, seed + teil, 0.12)
        elif teil == "pilz":
            rauschen(img, b, (190, 70, 60), seed + teil, 0.1)
            flecken(img, b, (240, 230, 220), seed + teil + "p", 6)
        elif teil == "dorn":
            rauschen(img, b, (60, 45, 30), seed + teil, 0.1)
        else:
            rauschen(img, b, rinde, seed + teil, 0.2)
            flecken(img, b, moos, seed + teil + "m", (b[2] - b[0]) * (b[3] - b[1]) // 18, 2)
            if blumen:
                flecken(img, b, blumen, seed + teil + "b", (b[2] - b[0]) * (b[3] - b[1]) // 120, 1)
            adern(img, b, ader, seed + teil + "a", max(1, (b[2] - b[0]) * (b[3] - b[1]) // 600))
    if extra:
        teil, rgb = extra
        b = BEREICHE[teil]
        rauschen(img, b, rgb, seed + "_extra", 0.1)
        adern(img, b, (255, 255, 200), seed + "_extra_a", 10)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def klein(name, grund, akzent, seed):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    rauschen(img, (0, 0, 64, 64), grund, seed, 0.2)
    flecken(img, (0, 0, 64, 64), akzent, seed + "a", 120, 1)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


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


def bluete_horizont():
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    px = img.load()
    for y in range(128):
        for x in range(128):
            dx, dy = x - 64, y - 60
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            blatt = 34 + 16 * math.cos(a * 6)
            if r < blatt:
                k = 1 - r / blatt
                px[x, y] = (int(230 - 60 * k), int(120 + 40 * k), int(170 + 50 * k), int(200 * min(1, 0.4 + k)))
            if r < 10:
                px[x, y] = (250, 240, 140, 230)
            if abs(dx) <= 2 and y > 90:
                px[x, y] = (70, 120, 50, 200)
    img = img.filter(ImageFilter.GaussianBlur(2))
    img.save(os.path.join(ROOT, "misc", "bluete_horizont.png"))


def icon(path, groesse, malen):
    img = Image.new("RGBA", (groesse, groesse), (0, 0, 0, 0))
    malen(img.load())
    img.save(os.path.join(ROOT, path))


def maske(px):
    for y in range(6, 12):
        for x in range(3, 13):
            px[x, y] = (225, 225, 210, 255) if (x + y) % 3 else (200, 200, 185, 255)
    for x in range(1, 15):
        px[x, 7] = (120, 90, 60, 255)


def raeucher(px):
    for i, x in enumerate((6, 8, 10)):
        for y in range(5 + i % 2, 14):
            px[x, y] = (130, 80, 50, 255)
        px[x, 4 + i % 2] = (255, 120, 40, 255)
    for x in range(5, 12):
        px[x, 14] = (90, 90, 90, 255)
    for y in range(0, 4):
        px[7 + (y % 2), y] = (200, 200, 200, 180)


def festgehalten(px):
    for y in range(18):
        for x in range(18):
            if abs(math.sin((x + y) * 0.7)) < 0.3 or abs(math.sin((x - y) * 0.7)) < 0.25:
                px[x, y] = (70, 130, 50, 255)


def duft(px):
    for y in range(18):
        for x in range(18):
            d = math.hypot(x - 9 - 2 * math.sin(y * 0.5), y - 9) / 9
            if d < 1:
                px[x, y] = (200, 190, 170, int(220 * (1 - d)))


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
    def uv(n):
        return [BEREICHE[n][0], BEREICHE[n][1]]
    pilze = [wuerfel([x, 86, z], list(PILZ), uv("pilz")) for x, z in ((-8, -4), (4, 2), (-2, 5))]
    dornen_l = [wuerfel([-28, y, -1], list(DORN), uv("dorn")) for y in (40, 52, 64)]
    dornen_r = [wuerfel([26, y, -1], list(DORN), uv("dorn")) for y in (44, 56, 68)]
    geo("urwuchs", 5, 8, 256, 256, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "bein_l", "parent": "root", "pivot": [-7, 36, 0], "cubes": [wuerfel([-12, 0, -5], list(BEIN), uv("bein_l"))]},
        {"name": "bein_r", "parent": "root", "pivot": [7, 36, 0], "cubes": [wuerfel([2, 0, -5], list(BEIN), uv("bein_r"))]},
        {"name": "rumpf", "parent": "root", "pivot": [0, 36, 0], "cubes": [wuerfel([-15, 36, -10], list(RUMPF), uv("rumpf"))]},
        {"name": "bluete", "parent": "rumpf", "pivot": [0, 54, -10], "cubes": [wuerfel([-7, 47, -16], list(BLUETE), uv("bluete"))]},
        {"name": "kopf", "parent": "rumpf", "pivot": [0, 72, 0], "cubes": [wuerfel([-8, 72, -7], list(KOPF), uv("kopf"))] + pilze},
        {"name": "arm_l", "parent": "rumpf", "pivot": [-19, 70, 0], "cubes": [wuerfel([-27, 30, -4], list(ARM), uv("arm_l"))] + dornen_l},
        {"name": "arm_r", "parent": "rumpf", "pivot": [19, 70, 0], "cubes": [wuerfel([19, 30, -4], list(ARM), uv("arm_r"))] + dornen_r},
    ])
    animation("urwuchs", {
        "animation.urwuchs.stehen": {"loop": True, "animation_length": 4.0, "bones": {
            "rumpf": {"rotation": {"0.0": [0, 0, 0], "2.0": [2, 0, 1], "4.0": [0, 0, 0]}},
            "arm_l": {"rotation": {"0.0": [0, 0, 0], "2.0": [6, 0, -4], "4.0": [0, 0, 0]}},
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "2.0": [-6, 0, 4], "4.0": [0, 0, 0]}},
            "bluete": {"scale": {"0.0": [1, 1, 1], "2.0": [1.05, 1.05, 1.05], "4.0": [1, 1, 1]}}}},
        "animation.urwuchs.hieb": {"loop": False, "animation_length": 0.75, "bones": {
            "arm_r": {"rotation": {"0.0": [0, 0, 0], "0.35": [-150, 0, 0], "0.55": [25, 0, 0], "0.75": [0, 0, 0]}},
            "rumpf": {"rotation": {"0.0": [0, 0, 0], "0.35": [-6, 0, 0], "0.55": [10, 0, 0], "0.75": [0, 0, 0]}}}}})

    # Ranke (auch Dornenranke und Wurzel): drei Triebe mit Blaettern; UV Trieb 0,0 (16x32), Blatt 0,32 (20x5)
    triebe = []
    for i, (x, z, rot) in enumerate(((-3, 0, -8), (2, -2, 6), (0, 3, 3))):
        triebe.append({"name": "trieb%d" % i, "parent": "root", "pivot": [x, 0, z], "rotation": [0, 0, rot],
                       "cubes": [wuerfel([x - 2, 0, z - 2], [4, 28, 4], [0, 0]),
                                 wuerfel([x - 3, 14 + i * 4, z - 2], [6, 1, 4], [0, 32])]})
    geo("ranke", 2, 3, 64, 64, [{"name": "root", "pivot": [0, 0, 0]}] + triebe)
    animation("ranke", {"animation.ranke.wiegen": {"loop": True, "animation_length": 3.0, "bones": {
        "root": {"rotation": {"0.0": [0, 0, 0], "1.5": [3, 0, 5], "3.0": [0, 0, 0]}}}}})

    # Wurzelknoten: Knolle mit vier Wurzeln; UV Knolle 0,0 (64x28), Wurzel 0,32 (20x14)
    wurzeln = [wuerfel([x, 0, z], [4, 3, 6], [0, 32]) for x, z in ((-12, -3), (8, -3), (-3, -12), (-3, 8))]
    geo("wurzelknoten", 2, 2, 64, 64, [{"name": "root", "pivot": [0, 0, 0]},
                                       {"name": "knolle", "parent": "root", "pivot": [0, 0, 0],
                                        "cubes": [wuerfel([-8, 0, -8], [16, 12, 16], [0, 0])] + wurzeln}])

    # Setzling: Koerper 0,0 (24x14), Blattkopf 0,16 (32x12), Beine 0,32 (8x6)
    geo("setzling", 1, 1.5, 64, 64, [
        {"name": "root", "pivot": [0, 0, 0]},
        {"name": "koerper", "parent": "root", "pivot": [0, 4, 0], "cubes": [wuerfel([-3, 4, -3], [6, 8, 6], [0, 0])]},
        {"name": "kopf", "parent": "koerper", "pivot": [0, 12, 0], "cubes": [wuerfel([-4, 12, -4], [8, 4, 8], [0, 16])]},
        {"name": "bein_l", "parent": "root", "pivot": [-1.5, 4, 0], "cubes": [wuerfel([-2.5, 0, -1], [2, 4, 2], [0, 32])]},
        {"name": "bein_r", "parent": "root", "pivot": [1.5, 4, 0], "cubes": [wuerfel([0.5, 0, -1], [2, 4, 2], [0, 32])]},
    ])
    animation("setzling", {
        "animation.setzling.stehen": {"loop": True, "animation_length": 2.0, "bones": {
            "kopf": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 0, 6], "2.0": [0, 0, 0]}}}},
        "animation.setzling.laufen": {"loop": True, "animation_length": 0.5, "bones": {
            "bein_l": {"rotation": {"0.0": [25, 0, 0], "0.25": [-25, 0, 0], "0.5": [25, 0, 0]}},
            "bein_r": {"rotation": {"0.0": [-25, 0, 0], "0.25": [25, 0, 0], "0.5": [-25, 0, 0]}}}}})


def main():
    for d in ("entity", "particle", "item", "misc", "mob_effect"):
        os.makedirs(os.path.join(ROOT, d), exist_ok=True)
    for d in ("geo/entity", "animations/entity"):
        os.makedirs(os.path.join(ASSETS, d), exist_ok=True)
    rinde, moos = (95, 70, 45), (70, 140, 55)
    urwuchs("urwuchs_p1", rinde, moos, (90, 160, 70), (240, 150, 200), "p1")
    urwuchs("urwuchs_p2", (75, 55, 38), (95, 110, 50), (110, 120, 60), (150, 110, 90), "p2")
    urwuchs("urwuchs_p3", (70, 50, 35), (90, 100, 45), (235, 90, 160), None, "p3", ader=(200, 255, 140))
    urwuchs("urwuchs_panzer", (120, 110, 95), (100, 110, 80), (90, 140, 70), None, "panzer")
    urwuchs("urwuchs_bluete", rinde, moos, (250, 120, 190), (240, 150, 200), "bluete", extra=("bluete", (255, 200, 230)))
    urwuchs("urwuchs_stock", rinde, moos, (90, 160, 70), (240, 150, 200), "stock", extra=("bein_l", (140, 255, 120)))
    urwuchs("urwuchs_treffer", (140, 110, 80), (120, 180, 90), (150, 200, 120), (255, 200, 230), "treffer")
    klein("ranke", (60, 120, 45), (110, 170, 70), "ranke")
    klein("dornen", (55, 75, 35), (200, 200, 170), "dornen")
    klein("wurzel", (100, 75, 50), (70, 130, 50), "wurzel")
    klein("wurzelknoten", (85, 60, 40), (150, 255, 110), "knoten")
    klein("setzling", (80, 150, 60), (230, 170, 210), "setzling")
    punkt("sporen", 8, 1.5)
    punkt("leuchten", 8, 0.8)
    punkt("pollen", 16, 2.0)
    bluete_horizont()
    icon(os.path.join("item", "pollenmaske.png"), 16, maske)
    icon(os.path.join("item", "raeucherwerk.png"), 16, raeucher)
    icon(os.path.join("mob_effect", "festgehalten.png"), 18, festgehalten)
    icon(os.path.join("mob_effect", "raeucherduft.png"), 18, duft)
    modelle()
    print("M5-Platzhalter geschrieben nach", os.path.abspath(ASSETS))


if __name__ == "__main__":
    main()
