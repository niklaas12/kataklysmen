"""Platzhalter fuer die Talismane Kuehlstein (Aschesommer) und Traumfaenger (Ewige Nacht). Die echten Assets
entstehen separat.

    python gen/placeholders_talisman.py

Schreibt textures/item/kuehlstein.png und traumfaenger.png (16x16), feste Seeds.
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures", "item")


def kuehlstein():
    """Ovaler Stein wie der Waermestein, aber eisblau mit hellem Kern."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    rnd = random.Random("kuehlstein")
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 6.0) ** 2 + ((y - 8.5) / 5.0) ** 2
            if d <= 1:
                k = 1 - d
                px[x, y] = (int(90 + 140 * k * k), int(150 + 95 * k), int(200 + 55 * k), 255) if rnd.random() > 0.08 else (60, 70, 90, 255)
    img.save(os.path.join(ROOT, "kuehlstein.png"))


def traumfaenger():
    """Ring mit Netz in der Mitte und zwei Federn unten."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy, r = 7.5, 6.0, 5.2
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if abs(d - r) < 0.75:
                px[x, y] = (70, 45, 95, 255)
            elif d < r - 0.75 and ((x + y) % 3 == 0 or (x - y) % 3 == 0):
                px[x, y] = (150, 130, 190, 255)
    for fx in (5, 10):
        for y in range(11, 16):
            px[fx, y] = (40, 30, 55, 255) if y < 13 else (200, 200, 220, 255)
    img.save(os.path.join(ROOT, "traumfaenger.png"))


if __name__ == "__main__":
    kuehlstein()
    traumfaenger()
