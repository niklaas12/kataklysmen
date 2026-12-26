"""Erzeugt Platzhalter-Texturen fuer Kataklysmen (die echten Assets entstehen separat).

    python gen/placeholders.py

- textures/item/<omen>.png: 16x16, Kreis in der Farbe des Events mit dunklem Rand
- textures/block/overlay_asche_<stufe>.png: 16x16, Muster mit hartem Alpha (cutout), Stufe 1 = leicht, 2 = voll
  (Wucherung nutzt die Vanilla-Rankentextur, Ewiger Winter hat keine Texturvariante)
"""
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures")

OMEN = {
    "winter_omen": (150, 210, 255),
    "sommer_omen": (255, 120, 40),
    "herbst_omen": (140, 120, 255),
    "fruehlings_omen": (120, 220, 90),
    "nacht_omen": (70, 40, 120),
}

OVERLAY = {
    "asche": (110, 108, 104),
}


def omen(name, rgb):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d <= 6.5:
                shade = 1.0 - 0.35 * (d / 6.5)
                px[x, y] = tuple(int(c * shade) for c in rgb) + (255,)
            elif d <= 7.5:
                px[x, y] = (20, 16, 28, 255)
    px[6, 5] = (255, 255, 255, 220)
    img.save(os.path.join(ROOT, "item", name + ".png"))


def overlay(name, rgb, stage):
    rnd = random.Random("%s_%d" % (name, stage))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    density = 0.18 if stage == 1 else 0.45
    for y in range(16):
        for x in range(16):
            if rnd.random() < density:
                v = rnd.uniform(0.8, 1.15)
                px[x, y] = tuple(max(0, min(255, int(c * v))) for c in rgb) + (255,)
    img.save(os.path.join(ROOT, "block", "overlay_%s_%d.png" % (name, stage)))


def main():
    os.makedirs(os.path.join(ROOT, "item"), exist_ok=True)
    os.makedirs(os.path.join(ROOT, "block"), exist_ok=True)
    for n, c in OMEN.items():
        omen(n, c)
    for n, c in OVERLAY.items():
        for s in (1, 2):
            overlay(n, c, s)
    print("Platzhalter geschrieben nach", os.path.abspath(ROOT))


if __name__ == "__main__":
    main()
