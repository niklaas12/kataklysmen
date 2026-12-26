"""Platzhalter-Texturen fuer M2 (Sturmfront, Das Sturmauge). Die echten Assets entstehen separat.

    python gen/placeholders_m2.py

- textures/entity/sturmauge_p1..p3.png, sturmauge_leuchtet.png, sturmauge_panzer.png: 64x64, passend zur
  Box-UV in geo/entity/sturmauge.geo.json (Ring 0,0 44x22; Iris 0,22 44x22; Pupille 44,22 20x20)
- textures/entity/sturmauge_arm.png: 128x128 (Arm 0,0 112x52; Wolkenballen 0,52 40x18)
- textures/particle/regen.png (8x8 Strich), nebel.png (32x32 weicher Fleck)
- textures/item/sturm_amulett.png, textures/mob_effect/ueberladen.png
Alle Zufallsmuster mit festem Seed, damit die Dateien bei jedem Lauf gleich sind.
"""
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures")


def rauschen(img, box, rgb, seed, streu=0.25, alpha=255):
    rnd = random.Random(seed)
    px = img.load()
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            v = 1.0 + rnd.uniform(-streu, streu)
            px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (alpha,)


def auge(name, ring, iris, pupille, seed):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    rauschen(img, (0, 0, 44, 22), ring, seed + "_ring")
    rauschen(img, (0, 22, 44, 44), iris, seed + "_iris", 0.12)
    rauschen(img, (44, 22, 64, 42), pupille, seed + "_pupille", 0.08)
    img.save(os.path.join(ROOT, "entity", name + ".png"))


def arm():
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    rauschen(img, (0, 0, 112, 52), (70, 92, 78), "arm")
    rauschen(img, (0, 52, 40, 70), (95, 118, 100), "ballen")
    img.save(os.path.join(ROOT, "entity", "sturmauge_arm.png"))


def partikel():
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    px = img.load()
    for y in range(8):
        px[3, y] = (200, 215, 235, 170 + y * 10)
        px[4, y] = (180, 200, 225, 90)
    img.save(os.path.join(ROOT, "particle", "regen.png"))
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(32):
        for x in range(32):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5 / 15.5
            if d < 1:
                px[x, y] = (230, 236, 232, int(255 * (1 - d) ** 1.6))
    img.save(os.path.join(ROOT, "particle", "nebel.png"))


def amulett():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for x in range(4, 12):
        px[x, 2] = (150, 150, 160, 255)
    for y in range(2, 6):
        px[4, y] = px[11, y] = (150, 150, 160, 255)
    for y in range(6, 14):
        for x in range(4, 12):
            d = ((x - 7.5) ** 2 + (y - 9.5) ** 2) ** 0.5
            if d <= 3.6:
                px[x, y] = (110, 190, 255, 255) if d < 2.6 else (40, 60, 90, 255)
    px[7, 8] = (255, 255, 255, 255)
    img.save(os.path.join(ROOT, "item", "sturm_amulett.png"))


def effekt():
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    px = img.load()
    blitz = [(10, 1), (9, 2), (8, 3), (7, 4), (6, 5), (5, 6), (6, 7), (7, 7), (8, 7), (9, 7), (10, 7), (9, 8), (8, 9),
             (7, 10), (6, 11), (5, 12), (4, 13), (3, 14)]
    for x, y in blitz:
        for dx in (0, 1):
            px[x + dx, y + 1] = (183, 166, 255, 255)
    img.save(os.path.join(ROOT, "mob_effect", "ueberladen.png"))


def main():
    for d in ("entity", "particle", "item", "mob_effect"):
        os.makedirs(os.path.join(ROOT, d), exist_ok=True)
    gruen = (52, 72, 58)
    auge("sturmauge_p1", gruen, (150, 190, 230), (20, 30, 40), "p1")
    auge("sturmauge_p2", (44, 66, 52), (200, 230, 255), (10, 20, 30), "p2")
    auge("sturmauge_p3", (60, 80, 66), (255, 255, 255), (120, 200, 255), "p3")
    auge("sturmauge_leuchtet", gruen, (255, 255, 200), (255, 240, 120), "leuchtet")
    auge("sturmauge_panzer", (200, 205, 210), (170, 180, 190), (90, 100, 110), "panzer")
    arm()
    partikel()
    amulett()
    effekt()
    print("M2-Platzhalter geschrieben nach", os.path.abspath(ROOT))


if __name__ == "__main__":
    main()
