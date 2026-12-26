"""Platzhalter fuer die Event-Materialien (Abschnitt 5). Die echten Assets entstehen separat.

    python gen/placeholders_material.py

Schreibt textures/item/sturmglas, frostkristall, glutasche, wuchersporen, schattenstaub (16x16).
Alle Zufallsmuster mit festem Seed, damit die Dateien bei jedem Lauf gleich sind.
"""
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures", "item")


def speichern(name, img):
    img.save(os.path.join(ROOT, name + ".png"))


def kristall(name, kern, rand, seed):
    """Rautenfoermiger Kristall (Sturmglas, Frostkristall)."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(1, 15):
        breite = 7 - abs(y - 8) if y >= 8 else min(6, y - 1)
        for x in range(8 - breite, 8 + breite):
            am_rand = x in (8 - breite, 8 + breite - 1) or y in (1, 14)
            c = rand if am_rand else kern
            v = 1.0 + rnd.uniform(-0.12, 0.12)
            px[x, y] = tuple(max(0, min(255, int(k * v))) for k in c) + (255,)
    for y in range(3, 7):
        px[7, y] = (255, 255, 255, 230)
    speichern(name, img)


def haufen(name, farbe, glut, seed, n=60):
    """Kleiner Haufen aus Koernern (Glutasche, Wuchersporen, Schattenstaub)."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for _ in range(n):
        x = int(8 + rnd.gauss(0, 2.6))
        y = int(11 + rnd.gauss(0, 1.8)) - (1 if abs(x - 8) < 3 else 0)
        if 0 <= x < 16 and 2 <= y < 16:
            v = 1.0 + rnd.uniform(-0.2, 0.2)
            px[x, y] = tuple(max(0, min(255, int(k * v))) for k in farbe) + (255,)
    for _ in range(6):
        x, y = rnd.randint(4, 11), rnd.randint(8, 13)
        px[x, y] = glut + (255,)
    speichern(name, img)


def main():
    os.makedirs(ROOT, exist_ok=True)
    kristall("sturmglas", (120, 200, 170), (60, 110, 100), 1)
    kristall("frostkristall", (190, 230, 255), (110, 160, 210), 2)
    haufen("glutasche", (95, 90, 88), (255, 120, 40), 3)
    haufen("wuchersporen", (150, 190, 70), (240, 230, 120), 4)
    haufen("schattenstaub", (45, 35, 70), (150, 110, 230), 5)
    print("Material-Platzhalter geschrieben nach", os.path.abspath(ROOT))


if __name__ == "__main__":
    main()
