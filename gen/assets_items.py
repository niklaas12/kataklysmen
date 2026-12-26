"""Item-Texturen (16x16) und Effekt-Icons (18x18) im Vanilla-Stil.

    python gen/assets_items.py [vorschau.png]

Ersetzt die Platzhalter aus placeholders*.py. Fest gewuerfelt (gleiches Bild bei jedem Lauf).
- Omen: Familie aus Bronze-Medaillons mit Kern in der Event-Farbe und Zeichen
  (Winter Schneeflocke, Sommer Sonne, Herbst Blitz, Fruehling Knospe, Nacht Finsternis).
- Materialien: Frostkristall, Glutasche, Sturmglas, Wuchersporen, Schattenstaub.
- Ausruestung: Sturm-Amulett, Waermestein, Kuehlstein, Traumfaenger, Pollenmaske, Raeucherwerk.
- Brackwasser (Flasche, Eimer).
- Effekte: Eingefroren, Festgehalten, Raeucherduft, Ueberladen.
"""
import math
import os
import random
import sys

from PIL import Image

TEX = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen", "textures")


def neu(n=16):
    return Image.new("RGBA", (n, n), (0, 0, 0, 0))


def raster(zeilen, farben, n=16):
    """Pixelbild aus Textzeilen, '.' = durchsichtig."""
    img = neu(n)
    px = img.load()
    for y, z in enumerate(zeilen):
        assert len(z) == n, (len(z), z)
        for x, ch in enumerate(z):
            if ch != ".":
                px[x, y] = tuple(farben[ch]) + (255,)
    return img


def setze(px, x, y, c, n=16):
    if 0 <= x < n and 0 <= y < n:
        px[x, y] = tuple(c[:3]) + (255,)


def kugel(px, cx, cy, r, pal, rand=None, n=16):
    """Schattierte Kugel, Licht von links oben. pal = hell..dunkel."""
    for y in range(n):
        for x in range(n):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            if d <= r:
                if rand is not None and d > r - 1:
                    setze(px, x, y, rand, n)
                    continue
                licht = -(dx + dy) / (r * 1.6) + 0.35 - d / r * 0.5
                i = 0 if licht > 0.45 else 1 if licht > 0.1 else 2 if licht > -0.25 else 3
                setze(px, x, y, pal[min(i, len(pal) - 1)], n)


def umranden(img, farbe, n=16):
    """Dunkler Rand um alle gesetzten Pixel (aussen)."""
    px = img.load()
    voll = {(x, y) for y in range(n) for x in range(n) if px[x, y][3]}
    for x, y in voll:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y + dy)
            if 0 <= q[0] < n and 0 <= q[1] < n and q not in voll:
                px[q] = tuple(farbe) + (255,)


def speichern(img, pfad):
    img.save(os.path.join(TEX, pfad + ".png"))


# ------------------------------------------------------------------ Omen

BRONZE = [(214, 170, 96), (170, 124, 64), (122, 84, 42), (78, 52, 28)]
OMEN = {
    # Kern hell..dunkel, Zeichenfarbe, Zeichen (5x5)
    "winter_omen": ([(226, 246, 255), (160, 214, 248), (96, 158, 220), (52, 96, 170)], (255, 255, 255),
                    ["x.x.x", ".xxx.", "xxxxx", ".xxx.", "x.x.x"]),
    "sommer_omen": ([(255, 214, 120), (250, 150, 50), (214, 86, 30), (140, 40, 20)], (255, 246, 190),
                    ["x.x.x", ".xxx.", "xx.xx", ".xxx.", "x.x.x"]),
    "herbst_omen": ([(214, 196, 255), (150, 120, 236), (100, 74, 190), (58, 40, 120)], (255, 248, 170),
                    ["..xx.", ".xx..", "xxxx.", "..xx.", ".xx.."]),
    "fruehlings_omen": ([(206, 246, 150), (130, 206, 80), (72, 150, 46), (36, 94, 30)], (255, 190, 226),
                        [".x.x.", "xxxxx", ".xxx.", "..x..", ".xx.."]),
    "nacht_omen": ([(120, 96, 170), (74, 52, 122), (44, 28, 80), (22, 14, 42)], (226, 214, 255),
                   [".xxx.", "xx...", "x....", "xx...", ".xxx."]),
}


def omen(name, kern, zeichenfarbe, zeichen):
    img = neu()
    px = img.load()
    # Bronzefassung
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d <= 7.4:
                licht = -((x - 7.5) + (y - 7.5)) / 10
                i = 0 if licht > 0.35 else 1 if licht > -0.1 else 2
                setze(px, x, y, BRONZE[i] if d > 5.6 else (0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 7.4 >= d > 6.6:
                setze(px, x, y, BRONZE[3])
    # Nieten oben, unten, links, rechts
    for x, y in ((7, 1), (8, 14), (1, 8), (14, 7)):
        setze(px, x, y, BRONZE[0])
    # Kern
    kugel(px, 8, 8, 5.4, kern, rand=BRONZE[3])
    # Zeichen
    for j, z in enumerate(zeichen):
        for i, ch in enumerate(z):
            if ch == "x":
                setze(px, 6 + i, 6 + j, zeichenfarbe)
    # Glanzpunkt
    setze(px, 5, 4, (255, 255, 255))
    speichern(img, "item/" + name)


# ------------------------------------------------------------------ Materialien

def frostkristall():
    f = {"o": (36, 64, 124), "d": (78, 138, 206), "m": (140, 200, 242), "l": (206, 240, 255), "w": (255, 255, 255)}
    speichern(raster([
        "................",
        ".......o........",
        "......olo.......",
        "......owo.......",
        "......olmo...o..",
        "..o...olmo..olo.",
        ".olo..olmo..owo.",
        ".owmo.olmd.olmo.",
        ".olmo.owmdoolmo.",
        "..omdoolmdolmdo.",
        "..omddolmdomdo..",
        "...omdolmdmdo...",
        "...oomdddddoo...",
        "....oodddddo....",
        "......ooooo.....",
        "................",
    ], f), "item/frostkristall")


def staubhaufen(name, pal, funken, seed, glitzer=None):
    """Haeufchen aus Koernern (wie Vanilla-Staub), pal = hell..dunkel."""
    rnd = random.Random(seed)
    img = neu()
    px = img.load()
    for _ in range(120):
        x = rnd.gauss(7.5, 2.6)
        y = rnd.gauss(10.5, 1.8)
        if abs(y - 11) > 3.8 or abs(x - 7.5) > 6 + (y - 11) * 0.3:
            continue
        xi, yi = int(x), int(y)
        t = (yi - 7) / 7 + rnd.uniform(-0.3, 0.3)
        i = 0 if t < 0.2 else 1 if t < 0.55 else 2
        setze(px, xi, yi, pal[min(i, len(pal) - 1)])
    umranden(img, pal[-1])
    for _ in range(funken[0]):
        x, y = rnd.randrange(3, 13), rnd.randrange(8, 14)
        if px[x, y][3]:
            setze(px, x, y, funken[1] if rnd.random() < 0.5 else funken[2])
    if glitzer:
        for x, y in glitzer:
            setze(px, x, y, funken[1])
    speichern(img, "item/" + name)


def sturmglas():
    f = {"o": (44, 34, 84), "d": (104, 86, 170), "m": (156, 138, 222), "l": (206, 198, 250), "w": (255, 255, 255),
         "y": (255, 238, 130)}
    speichern(raster([
        "................",
        "...........oo...",
        "..........olwo..",
        ".........olmlo..",
        "........olmwdo..",
        ".......olmydo...",
        "......olmyldo...",
        ".....olmlydo....",
        "....olmylddo....",
        "...olmylddo.....",
        "..olmyddo.......",
        "..omlydo........",
        "..odmddo........",
        "...oddo.........",
        "....oo..........",
        "................",
    ], f), "item/sturmglas")


def wuchersporen():
    img = neu()
    px = img.load()
    pal = [(214, 232, 120), (164, 196, 74), (112, 150, 48), (70, 104, 34)]
    kugel(px, 5.5, 10.5, 3.6, pal, rand=(44, 66, 24))
    kugel(px, 10.5, 9.5, 3.1, pal, rand=(44, 66, 24))
    kugel(px, 8.5, 5.5, 2.6, pal, rand=(44, 66, 24))
    for x, y in ((4, 9), (6, 11), (10, 8), (11, 10), (8, 5)):
        setze(px, x, y, (240, 246, 190))
    for x, y in ((2, 3), (13, 3), (12, 1), (4, 5), (14, 13), (1, 14)):
        setze(px, x, y, (226, 240, 140))
    speichern(img, "item/wuchersporen")


# ------------------------------------------------------------------ Ausruestung

def sturm_amulett():
    f = {"k": (150, 150, 162), "K": (96, 96, 110), "o": (40, 40, 56), "s": (206, 210, 222), "S": (140, 146, 164),
         "b": (90, 70, 170), "y": (255, 236, 110), "Y": (240, 190, 40)}
    speichern(raster([
        "....kKkKkKkK....",
        "...K........k...",
        "..k..........K..",
        "..K..........k..",
        "...k........K...",
        "....K......k....",
        ".....kK..Kk.....",
        "......oSSo......",
        ".....osssSo.....",
        "....osbyybSo....",
        "....osbybbSo....",
        "....osbyybSo....",
        "....oSbbybSo....",
        ".....oSbySo.....",
        "......oSSo......",
        ".......oo.......",
    ], f), "item/sturm_amulett")


def stein(name, pal, akzent, muster, seed):
    """Glatter Flussstein mit Muster (Risse oder Reif)."""
    rnd = random.Random(seed)
    img = neu()
    px = img.load()
    for y in range(16):
        for x in range(16):
            dx, dy = (x + 0.5 - 8) / 6.4, (y + 0.5 - 9) / 4.8
            d = math.hypot(dx, dy)
            if d <= 1:
                licht = -(dx * 0.7 + dy) * 0.6 + 0.2 - d * 0.4
                i = 0 if licht > 0.35 else 1 if licht > 0.0 else 2 if licht > -0.35 else 3
                setze(px, x, y, pal[i])
    umranden(img, pal[4])
    for x, y in muster:
        if px[x, y][3] and px[x, y][:3] != tuple(pal[4]):
            setze(px, x, y, akzent[0] if rnd.random() < 0.6 else akzent[1])
    speichern(img, "item/" + name)


def traumfaenger():
    f = {"h": (150, 104, 60), "H": (98, 64, 34), "o": (54, 36, 20), "w": (230, 226, 214), "W": (176, 170, 160),
         "p": (200, 160, 240), "f": (240, 240, 240), "F": (190, 196, 210), "s": (90, 70, 140)}
    speichern(raster([
        ".....oHHHHo.....",
        "....Hhh..hhH....",
        "...Hh.w..w.hH...",
        "..Hh..WwwW..hH..",
        "..h.wW.pp.Ww.h..",
        "..h..w.ps.w..H..",
        "..Hh..WwwW..hH..",
        "...Hh.w..w.hH...",
        "....HhhhhhhH....",
        ".....oH..Ho.....",
        "....s..s..s.....",
        "....f..s..f.....",
        "...fF.fF.fF.....",
        "...fF.fF.fF.....",
        "...F..fF..F.....",
        "......F.........",
    ], f), "item/traumfaenger")


def pollenmaske():
    f = {"o": (60, 48, 34), "c": (236, 222, 188), "C": (204, 186, 146), "d": (164, 144, 104), "g": (132, 176, 70),
         "G": (88, 130, 44), "s": (110, 84, 52)}
    speichern(raster([
        "................",
        "................",
        "................",
        "................",
        "s..............s",
        ".s...oooooo...s.",
        "..s.occcccCo.s..",
        "...occcCCcCCo...",
        "...ocgGgGgGCo...",
        "...ocGgGgGgdo...",
        "...occgGgGCdo...",
        "....occCCCdo....",
        ".....ocCCdo.....",
        "......oooo......",
        "................",
        "................",
    ], f), "item/pollenmaske")


def raeucherwerk():
    f = {"o": (52, 34, 22), "b": (140, 96, 56), "B": (100, 66, 36), "g": (110, 150, 60), "G": (72, 108, 40),
         "e": (255, 150, 50), "E": (220, 80, 30), "r": (200, 200, 206), "R": (150, 150, 160), "t": (214, 190, 130)}
    speichern(raster([
        "......r....R....",
        ".......r..R.....",
        "......R..r......",
        ".....r....R.....",
        "......R..r......",
        ".....eE.Ee......",
        "....ob.bB.o.....",
        "....oBbgbBo.....",
        "....ogGbGgo.....",
        "....ottttto.....",
        "....oBbGbBo.....",
        "....obGbgbo.....",
        "....oBbBbBo.....",
        "....ottttto.....",
        ".....oBbBo......",
        "......ooo.......",
    ], f), "item/raeucherwerk")


def brackwasser():
    f = {"o": (40, 40, 46), "g": (214, 226, 232), "G": (160, 176, 186), "k": (122, 92, 60), "K": (84, 60, 38),
         "w": (126, 132, 74), "W": (96, 104, 54), "v": (70, 78, 40), "l": (180, 186, 120)}
    speichern(raster([
        "................",
        "......oooo......",
        "......okKo......",
        "......okKo......",
        ".......gG.......",
        ".......gG.......",
        "......gwlG......",
        ".....gwlwWG.....",
        "....gwlwwWvG....",
        "....glwwWWvG....",
        "....gwwWWvvG....",
        "....gwWWvvvG....",
        "....GwWvvvvG....",
        ".....GWvvvG.....",
        "......GGGG......",
        "................",
    ], f), "item/brackwasser")


def brackwasser_eimer():
    f = {"o": (40, 40, 46), "e": (216, 216, 222), "E": (160, 160, 170), "d": (110, 110, 120), "w": (126, 132, 74),
         "W": (96, 104, 54), "l": (176, 180, 118), "h": (150, 150, 160)}
    speichern(raster([
        "................",
        "................",
        "................",
        "....hhhhhhhh....",
        "...h........h...",
        "..h..........h..",
        "..oeEEEEEEEEdo..",
        "..owlwWwlwWwWo..",
        "..oeWwWWwWWWdo..",
        "...oeEEEEEEdo...",
        "...oeEEEEEEdo...",
        "...oeEEEEEEdo...",
        "....oeEEEEdo....",
        "....oeEEEEdo....",
        ".....oooooo.....",
        "................",
    ], f), "item/brackwasser_eimer")


# ------------------------------------------------------------------ Effekte (18x18)

def effekt(name, zeilen, farben):
    speichern(raster(zeilen, farben, 18), "mob_effect/" + name)


def effekte():
    effekt("eingefroren", [
        "..................",
        "........ww........",
        "......w.ll.w......",
        ".......wllw.......",
        "..w.....ll.....w..",
        "...ww...ll...ww...",
        "....lwwmllmwwl....",
        "......mmllmm......",
        ".wllllllwwllllllw.",
        ".wllllllwwllllllw.",
        "......mmllmm......",
        "....lwwmllmwwl....",
        "...ww...ll...ww...",
        "..w.....ll.....w..",
        ".......wllw.......",
        "......w.ll.w......",
        "........ww........",
        "..................",
    ], {"w": (255, 255, 255), "l": (170, 220, 250), "m": (96, 160, 220)})
    effekt("festgehalten", [
        "..................",
        "....gG......Gg....",
        "...gGl......lGg...",
        "...G.lG....Gl.G...",
        "......lGggGl......",
        ".......GllG.......",
        "...gGGGlddlGGGg...",
        "..gl..GdssdG..lg..",
        "..G...GdssdG...G..",
        "......GdssdG......",
        ".....gGdddGGg.....",
        "....gl.GllG.lg....",
        "....G..G..G..G....",
        "......gG..Gg......",
        ".....gl....lg.....",
        ".....G......G.....",
        "..................",
        "..................",
    ], {"g": (120, 176, 60), "G": (70, 120, 40), "l": (170, 214, 100), "d": (90, 66, 40), "s": (130, 100, 64)})
    effekt("raeucherduft", [
        "..................",
        "........ll........",
        ".......lwwl..l....",
        "......lw..wl.wl...",
        "......l...lwwl....",
        ".......l...ll.....",
        "........llwl......",
        ".......lw.........",
        "......lw..ll......",
        "......lw.lwwl.....",
        ".......lwwl.l.....",
        "........ll........",
        "........ee........",
        ".......eEEe.......",
        ".......obbo.......",
        "......obBBbo......",
        "......oooooo......",
        "..................",
    ], {"l": (180, 186, 196), "w": (236, 238, 244), "e": (255, 170, 60), "E": (230, 90, 30), "o": (60, 40, 24),
        "b": (150, 106, 60), "B": (110, 76, 40)})
    effekt("ueberladen", [
        "..................",
        "..........oyyo....",
        ".........oyyyo....",
        "........oyywo.....",
        ".......oyywo......",
        "......oyywo.......",
        ".....oyywooooo....",
        "....oyyyyyyyyo....",
        "....oooooyywo.....",
        ".......oyywo......",
        "......oyywo.......",
        ".....oyywo........",
        "....oyywo...p.....",
        "....oywo...p.p....",
        "....oyo.....p.....",
        "....oo..p.........",
        ".......p.p........",
        "........p.........",
    ], {"o": (90, 60, 160), "y": (255, 236, 110), "w": (255, 255, 230), "p": (190, 170, 255)})


def main():
    for n, (kern, zf, z) in OMEN.items():
        omen(n, kern, zf, z)
    frostkristall()
    staubhaufen("glutasche", [(150, 144, 138), (112, 106, 100), (82, 76, 72), (44, 40, 38)],
                (7, (255, 150, 40), (255, 214, 96)), "glutasche")
    staubhaufen("schattenstaub", [(120, 92, 170), (78, 56, 124), (48, 32, 84), (22, 14, 40)],
                (5, (214, 196, 255), (160, 120, 240)), "schattenstaub", glitzer=[(3, 5), (12, 4), (8, 3)])
    sturmglas()
    wuchersporen()
    sturm_amulett()
    stein("waermestein", [(150, 120, 104), (118, 92, 80), (90, 70, 62), (64, 50, 46), (36, 28, 26)],
          [(255, 160, 50), (255, 220, 110)],
          [(4, 8), (5, 8), (6, 9), (7, 9), (8, 8), (9, 8), (10, 9), (11, 10), (7, 10), (7, 11), (9, 7), (10, 6)], "waerme")
    stein("kuehlstein", [(160, 186, 196), (122, 148, 162), (92, 114, 130), (66, 84, 100), (34, 44, 58)],
          [(226, 248, 255), (150, 220, 250)],
          [(3, 7), (4, 6), (5, 6), (6, 5), (7, 5), (9, 5), (10, 5), (11, 6), (12, 7), (5, 9), (8, 8), (10, 10), (6, 12), (11, 12)], "kuehl")
    traumfaenger()
    pollenmaske()
    raeucherwerk()
    brackwasser()
    brackwasser_eimer()
    effekte()


def vorschau(pfad):
    namen = ["item/" + n[:-4] for n in sorted(os.listdir(os.path.join(TEX, "item")))] + \
            ["mob_effect/" + n[:-4] for n in sorted(os.listdir(os.path.join(TEX, "mob_effect")))]
    s = Image.new("RGBA", (len(namen) * 20, 20), (58, 58, 66, 255))
    for k, n in enumerate(namen):
        im = Image.open(os.path.join(TEX, n + ".png")).convert("RGBA")
        s.paste(im, (k * 20 + 1, 1), im)
    s.resize((s.width * 5, s.height * 5), Image.NEAREST).save(pfad)


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:
        vorschau(sys.argv[1])
