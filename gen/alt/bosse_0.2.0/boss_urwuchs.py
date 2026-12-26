"""Der Urwuchs (Boss der Wucherung), Konzept Abschnitt 17: Koloss aus verflochtenen Staemmen, Wurzeln und Moos mit
Pilzen, Arme dornige Ranken, Beine Wurzeln, geschlossene Bluete in der Brust, hellgruene Leuchtadern. Anfangs
bluehend, dann welk und bedrohlich, Phase 3 offene Bluete mit Dornen und leuchtendem Kern.

    python gen/boss_urwuchs.py

Texturen: urwuchs_p1..p3, _panzer (Rindenpanzer), _bluete (Bluete kurz offen), _stock (Wurzelstock offen), _treffer.
"""
import math

from modellbau import Modell, abschnitte, animationen, beben, hell, mische, welle

RINDE = [(118, 88, 58), (94, 68, 44), (72, 52, 34), (52, 37, 25), (36, 26, 18)]
WURZEL = [(150, 118, 82), (124, 94, 64), (98, 74, 50), (72, 54, 36)]
MOOS = [(126, 168, 64), (98, 140, 48), (76, 114, 38), (56, 86, 30)]
MOOS_WELK = [(140, 140, 70), (114, 112, 56), (90, 86, 44), (66, 62, 34)]
ADER = (176, 255, 120)
BLUETE = [(255, 196, 228), (244, 150, 200), (214, 104, 166), (160, 64, 122)]
BLUETE_WELK = [(196, 150, 120), (166, 120, 92), (130, 92, 70), (96, 68, 52)]
KELCH = [(112, 160, 70), (88, 132, 54), (66, 104, 42)]


def stufe(pal, v):
    return pal[min(len(pal) - 1, max(0, int(v * len(pal))))]


def welk(f):
    return f.v.get("welk", 0.0)


def ader(f, c):
    """Leuchtadern als duenne Linien im Rauschen."""
    if not f.v.get("adern", True):
        return None
    if f.seite in ("oben", "unten") or f.w < 6:
        return None
    # zusammenhaengendes Adernetz (Zellkanten), nach unten zu den Wurzeln dichter
    _, kante = f.z(7.0, 3)
    if kante < 0.045 and f.n(9.0, 8) > 0.45:
        return ADER + (255, 1.0)
    if kante < 0.09 and f.n(9.0, 8) > 0.45:
        return (90, 150, 60, 255, 0.35)
    return None


def rinde(f):
    v = f.v
    if v.get("panzer"):
        # dicke, dunkle Rindenplatten mit hellen Fugen
        d, kante = f.z(5.0, 9)
        if kante < 0.08:
            return (150, 110, 70)
        return hell(stufe(RINDE[2:], d * 0.9), 0.85 + 0.2 * f.n(2.0, 4))
    if f.seite in ("oben", "unten"):
        # Jahresringe
        cx, cy = f.w / 2, f.h / 2
        r = math.hypot(f.x + 0.5 - cx, f.y + 0.5 - cy)
        ring = 0.5 + 0.5 * math.sin(r * 1.6 + f.n(3.0) * 2)
        return stufe(RINDE[1:], 0.2 + 0.6 * ring)
    a = ader(f, None)
    if a:
        return a
    # senkrechte Borke
    n = 0.6 * f.n(1.6, 1) + 0.4 * f.n(5.0, 2)
    streifen = 0.5 + 0.5 * math.sin(f.x * 1.9 + f.n(6.0, 5) * 5)
    t = 0.55 * n + 0.45 * streifen
    c = stufe(RINDE, 1 - t)
    # Moosflecken auf der Oberkante
    if f.y < 2 + 3 * f.n(3.0, 6) and f.seite != "unten":
        c = stufe(MOOS if welk(f) < 0.5 else MOOS_WELK, f.n(2.0, 7))
    return c


def wurzel(f):
    v = f.v
    if v.get("stock"):
        # Wurzelstock liegt offen: helles Holz mit gluehenden Rissen
        d, kante = f.z(3.0, 2)
        if kante < 0.12:
            return (220, 255, 160, 255, 1.0)
        return stufe(WURZEL, 0.2 + d * 0.5)
    if v.get("panzer"):
        return rinde(f)
    a = ader(f, None)
    if a:
        return a
    n = f.n(2.0)
    c = stufe(WURZEL, n * 0.9 + (0.15 if f.seite in ("unten",) else 0))
    if f.zufall(3) < 0.06:
        c = (70, 58, 44)
    return c


def moos(f):
    v = f.v
    if v.get("panzer"):
        return rinde(f)
    pal = MOOS if welk(f) < 0.5 else MOOS_WELK
    c = stufe(pal, f.n(1.5) * 0.8 + f.zufall() * 0.3)
    # Blueten im Moos (Phase 1 viele, welk braun)
    if f.zufall(5) < v.get("blueten", 0.0):
        bp = BLUETE if welk(f) < 0.5 else BLUETE_WELK
        return bp[int(f.zufall(6) * 3)]
    if f.zufall(8) < 0.02:
        return (236, 236, 200)
    return c


def dorn(f):
    if f.v.get("panzer"):
        return rinde(f)
    t = f.y / max(1, f.h - 1) if f.seite not in ("oben", "unten") else 0.5
    return mische((70, 46, 30), (190, 160, 120), 1 - t) if f.q.param.get("spitze_unten") else mische((190, 160, 120), (60, 40, 26), t)


def ranke(f):
    """Arme: gedrehte dunkelgruene Ranke mit Dornen-Punkten."""
    v = f.v
    if v.get("panzer"):
        return rinde(f)
    a = ader(f, None)
    if a:
        return a
    spirale = 0.5 + 0.5 * math.sin((f.x + f.y * 0.7) * 1.3)
    base = [(92, 120, 50), (72, 98, 40), (54, 76, 32), (40, 56, 26)]
    if welk(f) >= 0.5:
        base = [(110, 104, 56), (88, 82, 44), (66, 62, 34), (48, 44, 26)]
    c = stufe(base, 0.35 * f.n(2.0) + 0.65 * spirale)
    if f.zufall(4) < 0.05:
        return (200, 180, 140)
    return c


def pilz(f):
    if f.v.get("panzer"):
        return rinde(f)
    if f.q.param.get("stiel"):
        return (220, 210, 186) if f.zufall() > 0.2 else (190, 178, 150)
    if f.seite == "unten":
        return (170, 120, 90)
    rot = (196, 60, 48) if welk(f) < 0.5 else (150, 72, 56)
    if f.zufall(2) < 0.12 and f.seite == "oben":
        return (246, 240, 224)
    return hell(rot, 0.85 + 0.25 * f.n(1.5))


def laub(f):
    if f.v.get("panzer"):
        return rinde(f)
    if f.zufall(9) < 0.18:
        return None  # luftiges Laub
    pal = MOOS if welk(f) < 0.5 else MOOS_WELK
    c = stufe(pal, f.n(1.2) * 0.7 + f.zufall() * 0.4)
    if f.zufall(5) < f.v.get("blueten", 0) * 1.6:
        bp = BLUETE if welk(f) < 0.5 else BLUETE_WELK
        return bp[int(f.zufall(6) * 3)]
    return c


def knospe(f):
    """Bluete in der Brust: geschlossen = gruene Kelchblaetter mit rosa Rand, offen = Bluetenblaetter, Dornen, Kern."""
    v = f.v
    rolle = f.q.param.get("rolle")
    offen = v.get("offen", False)
    if v.get("panzer"):
        return rinde(f)
    if rolle == "kern":
        if not offen:
            return stufe(KELCH, f.n(1.5))
        d = math.hypot(f.x + 0.5 - f.w / 2, f.y + 0.5 - f.h / 2) / (max(f.w, f.h) / 2)
        if f.seite != "vorn":
            return (120, 60, 90)
        if d < 0.45:
            return mische((255, 255, 210), (200, 255, 140), d / 0.45) + (255, 1.0)
        if (f.x + f.y) % 3 == 0 and d < 0.9:
            return (70, 40, 34)  # Dornen innen
        return mische(BLUETE[2], BLUETE[3], d) + (255, 0.25 if d < 0.7 else 0)
    # Blatt
    pal = BLUETE if welk(f) < 0.5 else BLUETE_WELK
    if offen:
        t = f.y / max(1, f.h - 1)
        if f.seite == "vorn" and abs(f.x + 0.5 - f.w / 2) < 0.7:
            return pal[3]
        return mische(pal[0], pal[2], t * 0.8 + f.n(2.0) * 0.3)
    t = f.y / max(1, f.h - 1)
    if f.rand() == 0 and f.seite == "vorn":
        return pal[1]
    return mische(KELCH[0], KELCH[2], t * 0.6 + f.n(2.0) * 0.4)


def auge(f):
    """Gesicht: Holz mit zwei hohlen, gruen gluehenden Augen und Maulspalt (nur vorn)."""
    if f.seite != "vorn" or f.v.get("panzer"):
        return rinde(f)
    x, y, w = f.x, f.y, f.w
    for ax in (w // 2 - 5, w // 2 + 3):
        if ax <= x <= ax + 2 and 4 <= y <= 6:
            g = 1.0 if f.v.get("augen", 1) else 0.4
            return (210, 255, 150, 255, g) if y == 5 and x == ax + 1 else (120, 220, 90, 255, g * 0.8)
        if ax - 1 <= x <= ax + 3 and 3 <= y <= 7:
            return (30, 22, 16)
    if w // 2 - 4 <= x <= w // 2 + 3 and y in (10, 11) and (x + y) % 2 == 0:
        return (24, 18, 12)
    return rinde(f)


def baue():
    m = Modell("urwuchs", 256, bounds=(5, 8, 4.0))
    m.k("root")
    # Beine: Wurzeln, die sich in den Boden graben
    for seite, s in (("l", -1), ("r", 1)):
        b = m.k("bein_" + seite, "root", (s * 9, 34, 0))
        x0 = -14 if s < 0 else 4
        b.q((x0, 10, -5), (10, 26, 10), rinde)
        b.q((x0 - 1, 22, -6), (12, 6, 12), rinde, inflate=0.25)  # Knoten
        b.q((x0 - 2, 0, -7), (14, 10, 14), wurzel)
        # gespreizte Wurzelausleger
        b.q((x0 + (-8 if s < 0 else 10), 0, -3), (8, 4, 6), wurzel, rotation=[0, 0, s * 18])
        b.q((x0 + 2, 0, -14), (6, 4, 8), wurzel, rotation=[-15, 0, 0])
        b.q((x0 + 3, 0, 6), (5, 3, 8), wurzel, rotation=[12, 0, 0])
        b.q((x0 + 1, 34, -5), (8, 4, 8), moos, inflate=0.3)
    r = m.k("rumpf", "root", (0, 34, 0), rotation=[-8, 0, 0])
    r.q((-14, 32, -9), (28, 10, 18), rinde)                       # Becken
    r.q((-17, 42, -11), (34, 28, 22), rinde)                      # Brust aus Staemmen
    # verflochtene Staemme ueber der Brust
    r.q((-19, 38, -12), (6, 34, 6), rinde, rotation=[0, 0, -12])
    r.q((13, 38, -12), (6, 34, 6), rinde, rotation=[0, 0, 12])
    r.q((-6, 36, 8), (12, 30, 6), rinde, rotation=[0, 0, 8])
    r.q((-18, 40, 6), (8, 28, 7), rinde, rotation=[0, 0, -6])
    # Schultern mit Moosmantel
    r.q((-23, 62, -11), (14, 10, 22), moos, inflate=0.5)
    r.q((9, 62, -11), (14, 10, 22), moos, inflate=0.5)
    r.q((-16, 66, -10), (32, 6, 20), moos, inflate=0.3)
    # Pilze auf Schulter und Ruecken
    for (x, y, z, s_) in ((-20, 72, -4, 6), (14, 72, 2, 5), (-8, 52, 11, 0), (4, 58, 11, 0), (-2, 46, 11, 0)):
        if s_:
            r.q((x + s_ // 2 - 1, y, z + s_ // 2 - 1), (2, 4, 2), pilz, stiel=True)
            r.q((x, y + 4, z), (s_, 2, s_), pilz)
        else:
            r.q((x, y, z), (8, 2, 5), pilz)  # Baumpilz-Konsole
    b = m.k("bluete", "rumpf", (0, 54, -11))
    b.q((-8, 44, -17), (16, 18, 6), knospe, rolle="kern")
    b.q((-12, 42, -16), (6, 22, 6), knospe, rotation=[0, 22, 0])
    b.q((6, 42, -16), (6, 22, 6), knospe, rotation=[0, -22, 0])
    b.q((-7, 60, -16), (14, 7, 5), knospe, rotation=[24, 0, 0])
    b.q((-7, 39, -16), (14, 7, 5), knospe, rotation=[-24, 0, 0])
    k = m.k("kopf", "rumpf", (0, 72, 0), rotation=[12, 0, 0])
    k.q((-8, 72, -8), (16, 13, 14), auge)
    k.q((-9, 82, -9), (18, 4, 16), laub, inflate=0.5)
    k.q((-6, 64, -9), (12, 9, 2), moos)              # Moosbart
    k.q((-4, 60, -9), (8, 4, 2), moos)
    # Geweih aus Aesten mit Laub und Blueten
    for (x, rz, h) in ((-7, 25, 14), (5, -25, 16), (-2, 8, 12)):
        k.q((x, 84, -2), (2, h, 2), rinde, rotation=[0, 0, rz], pivot=[x + 1, 84, -1])
    k.q((-16, 92, -5), (10, 6, 10), laub)
    k.q((7, 94, -6), (11, 6, 10), laub)
    k.q((-4, 94, -4), (8, 5, 8), laub)
    for seite, s in (("l", -1), ("r", 1)):
        a = m.k("arm_" + seite, "rumpf", (s * 21, 68, 0), rotation=[6, 0, s * 10])
        x0 = -27 if s < 0 else 19
        a.q((x0, 44, -4), (8, 24, 8), ranke)
        a.q((x0 - 1, 60, -5), (10, 8, 10), moos, inflate=0.2)
        for i, y in enumerate((48, 56, 64)):
            a.q((x0 + (-2 if s < 0 else 8), y, -1), (2, 1, 2), dorn, rotation=[0, 0, s * 30])
            a.q((x0 + 3, y + 2, -6), (2, 1, 2), dorn, rotation=[30, 0, 0])
        u = m.k("unterarm_" + seite, "arm_" + seite, (s * 23, 44, 0))
        u.q((x0, 22, -4), (8, 22, 8), ranke)
        for y in (26, 34, 40):
            u.q((x0 + (-2 if s < 0 else 8), y, 0), (2, 1, 2), dorn, rotation=[0, 0, s * 30])
            u.q((x0 + 3, y + 1, 4), (2, 1, 2), dorn, rotation=[-30, 0, 0])
        # Klaue aus drei Rankenfingern
        for dz, rx in ((-4, 18), (0, 0), (4, -18)):
            u.q((x0 + 3, 8, -1 + dz), (2, 14, 2), ranke, rotation=[rx, 0, s * -8], pivot=[x0 + 4, 22, dz])
            u.q((x0 + 3, 6, -1 + dz), (2, 3, 2), dorn, rotation=[rx, 0, s * -8], pivot=[x0 + 4, 22, dz], spitze_unten=True)
    return m


def main():
    m = baue()
    p1 = {"blueten": 0.12, "welk": 0.0}
    p2 = {"blueten": 0.04, "welk": 0.7}
    m.bauen({
        "urwuchs_p1": p1,
        "urwuchs_p2": p2,
        "urwuchs_p3": {"blueten": 0.02, "welk": 0.9, "offen": True},
        "urwuchs_panzer": {"panzer": True, "adern": False},
        "urwuchs_bluete": {"blueten": 0.06, "welk": 0.4, "offen": True},
        "urwuchs_stock": {"blueten": 0.04, "welk": 0.7, "stock": True},
        "urwuchs_treffer": {"blueten": 0.04, "welk": 0.7, "augen": 0},
    })
    treffer_einfaerben("urwuchs_treffer")
    animationen("urwuchs", {
        "stehen": {"loop": True, "laenge": 4.0, "knochen": {
            "rumpf": {"rotation": welle(4.0, 8, lambda p: [2 * math.sin(p * 2 * math.pi), 0, 1.5 * math.sin(p * 2 * math.pi + 1)])},
            "kopf": {"rotation": welle(4.0, 8, lambda p: [-3 * math.sin(p * 2 * math.pi + 0.5), 4 * math.sin(p * 2 * math.pi), 0])},
            "arm_l": {"rotation": welle(4.0, 8, lambda p: [4 * math.sin(p * 2 * math.pi), 0, -3 - 2 * math.sin(p * 2 * math.pi)])},
            "arm_r": {"rotation": welle(4.0, 8, lambda p: [-4 * math.sin(p * 2 * math.pi), 0, 3 + 2 * math.sin(p * 2 * math.pi)])},
            "unterarm_l": {"rotation": welle(4.0, 8, lambda p: [-8 - 4 * math.sin(p * 2 * math.pi + 1), 0, 0])},
            "unterarm_r": {"rotation": welle(4.0, 8, lambda p: [-8 + 4 * math.sin(p * 2 * math.pi + 1), 0, 0])},
            "bluete": {"scale": welle(4.0, 8, lambda p: [1 + 0.04 * math.sin(p * 4 * math.pi)] * 3)},
        }},
        "hieb": {"loop": False, "laenge": 0.75, "knochen": {
            "arm_r": {"rotation": {0.0: [0, 0, 0], 0.25: [-150, 0, 20], 0.45: [40, 0, 0], 0.75: [0, 0, 0]}},
            "unterarm_r": {"rotation": {0.0: [0, 0, 0], 0.25: [-40, 0, 0], 0.45: [0, 0, 0], 0.75: [0, 0, 0]}},
            "rumpf": {"rotation": {0.0: [0, 0, 0], 0.25: [-8, 12, 0], 0.45: [12, -10, 0], 0.75: [0, 0, 0]}},
        }},
        **abschnitte(
            # waechst in Schueben aus dem Boden
            auftritt={"scale": {0.0: [0.3, 0.03, 0.3], 0.4: [0.3, 0.03, 0.3], 1.1: [0.5, 0.36, 0.5], 1.4: [0.48, 0.32, 0.48], 2.3: [0.82, 0.78, 0.82],
                                2.6: [0.8, 0.72, 0.8], 3.4: [1.03, 1.08, 1.03], 3.7: [1, 1, 1], 4.0: [1, 1, 1]}},
            # duckt sich knarrend, schiesst wieder auf
            wechsel={"scale": {0.0: [1, 1, 1], 0.4: [1.08, 0.84, 1.08], 3.2: [1.05, 0.88, 1.05], 3.7: [0.96, 1.1, 0.96], 4.2: [1, 1, 1], 5.0: [1, 1, 1]},
                     "rotation": {0.0: [0, 0, 0], 0.2: [-8, 0, 0], **beben(0.6, 3.2, [6, 0, 0], 1.8), 3.7: [-5, 0, 0], 4.2: [0, 0, 0], 5.0: [0, 0, 0]}},
            # welkt: sackt zusammen und legt sich
            sterben={"scale": {0.0: [1, 1, 1], 1.0: [1.03, 0.94, 1.03], 3.0: [1, 0.62, 1], 5.0: [0.85, 0.04, 0.85]},
                     "rotation": {0.0: [0, 0, 0], 0.4: [-8, 0, 0], 1.5: [10, 0, 4], 3.0: [22, 0, 9], 5.0: [36, 0, 14]}}),
    })


def treffer_einfaerben(name):
    """Trefferblitz: alles rotstichig und heller."""
    import os
    from PIL import Image
    from modellbau import ASSETS
    p = os.path.join(ASSETS, "textures", "entity", name + ".png")
    img = Image.open(p).convert("RGBA")
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (min(255, int(r * 0.6 + 120)), int(g * 0.55), int(b * 0.55), a)
    img.save(p)


# ---------------------------------------------------------------- Ranken, Wurzelknoten, Setzling

def trieb(f):
    art = f.v.get("art")
    if art == "wurzel":
        return wurzel(dict_flaeche(f, {}))
    if art == "dornen":
        if f.zufall(4) < 0.12 and f.seite not in ("oben", "unten"):
            return (206, 186, 150)
        spir = 0.5 + 0.5 * math.sin((f.x + f.y * 0.8) * 1.2)
        return stufe([(92, 70, 50), (72, 52, 38), (54, 38, 28), (38, 26, 20)], 0.4 * f.n(2.0) + 0.6 * spir)
    c = ranke(dict_flaeche(f, {}))
    if f.zufall(7) < 0.05 and f.seite not in ("oben", "unten"):
        return BLUETE[int(f.zufall(6) * 3)]
    return c


def blatt(f):
    art = f.v.get("art")
    if art == "dornen":
        t = f.x / max(1, f.w - 1)
        return mische((80, 58, 40), (220, 200, 170), t) if f.seite not in ("oben", "unten") else (70, 50, 36)
    if art == "wurzel":
        return wurzel(dict_flaeche(f, {}))
    return stufe(MOOS, f.n(1.2) * 0.8 + f.zufall() * 0.3)


def dict_flaeche(f, extra):
    """Die Material-Funktionen des Bosses mit Standard-Variante (keine Panzer, Phase 1)."""
    f.v = dict({"blueten": 0.05, "welk": 0.0}, **f.v, **extra)
    return f


def knoten(f):
    f.v.setdefault("adern", True)
    if f.q.param.get("kern"):
        d = math.hypot(f.x + 0.5 - f.w / 2, f.y + 0.5 - f.h / 2) / (max(f.w, f.h) / 2)
        return mische((230, 255, 170), (120, 200, 80), d) + (255, 1.0 - d * 0.6)
    return wurzel(dict_flaeche(f, {}))


def setzling_mat(f):
    rolle = f.q.param.get("rolle")
    f = dict_flaeche(f, {})
    if rolle == "kopf":
        if f.seite == "vorn" and f.y in (4, 5) and f.x in (2, 5):
            return (190, 255, 140, 255, 1.0)
        return laub(f) or stufe(MOOS, 0.5)
    if rolle == "bluete":
        return BLUETE[1] if f.rand() > 0 else BLUETE[2]
    if rolle == "bein":
        return wurzel(f)
    return rinde(f)


def nebenwesen():
    r = Modell("ranke", 64, bounds=(2, 3, 1.0))
    r.k("root")
    for i, (px, pz, h, rz) in enumerate(((-3, 0, 28, -6), (2, -2, 32, 5), (0, 3, 24, 2))):
        b = r.k("trieb%d" % i, "root", (px, 0, pz), rotation=[0, i * 40, rz])
        b.q((px - 2, 0, pz - 2), (4, h, 4), trieb)
        b.q((px - 1, h, pz - 1), (2, 6, 2), trieb)
        for j, y in enumerate(range(6, h, 7)):
            s = 1 if j % 2 else -1
            b.q((px + (2 if s > 0 else -6), y, pz - 1), (4, 1, 3), blatt, rotation=[0, 0, s * -20], pivot=[px, y, pz])
    r.bauen({"ranke": {"art": "ranke"}, "dornen": {"art": "dornen"}, "wurzel": {"art": "wurzel"}})
    animationen("ranke", {"wiegen": {"loop": True, "laenge": 3.0, "knochen": {
        "root": {"rotation": welle(3.0, 6, lambda p: [3 * math.sin(p * 2 * math.pi), 0, 4 * math.sin(p * 2 * math.pi + 1)])},
        "trieb0": {"rotation": welle(3.0, 6, lambda p: [0, 0, 5 * math.sin(p * 2 * math.pi + 0.5)])},
        "trieb1": {"rotation": welle(3.0, 6, lambda p: [5 * math.sin(p * 2 * math.pi + 2), 0, 0])},
        "trieb2": {"rotation": welle(3.0, 6, lambda p: [0, 0, -5 * math.sin(p * 2 * math.pi + 1.3)])},
    }}})

    k = Modell("wurzelknoten", 128, bounds=(2, 2, 0.5))
    b = k.k("root")
    b.q((-8, 0, -8), (16, 10, 16), knoten)
    b.q((-6, 10, -6), (12, 5, 12), knoten)
    b.q((-3, 15, -3), (6, 3, 6), knoten)
    b.q((-3, 4, -9), (6, 6, 1), knoten, kern=True)
    b.q((-3, 4, 8), (6, 6, 1), knoten, kern=True)
    b.q((-9, 4, -3), (1, 6, 6), knoten, kern=True)
    b.q((8, 4, -3), (1, 6, 6), knoten, kern=True)
    for (x, z, ry) in ((-16, -3, 0), (8, -3, 0), (-3, -16, 90), (-3, 8, 90), (-13, -13, 45), (6, 6, 45)):
        b.q((x, 0, z), (8, 3, 6), knoten, rotation=[0, ry, 0])
    k.bauen({"wurzelknoten": {}})

    s = Modell("setzling", 64, bounds=(1, 1.5, 0.5))
    s.k("root")
    kb = s.k("koerper", "root", (0, 4, 0))
    kb.q((-2, 4, -2), (4, 9, 4), setzling_mat)
    kp = s.k("kopf", "koerper", (0, 13, 0))
    kp.q((-4, 13, -4), (8, 5, 8), setzling_mat, rolle="kopf")
    kp.q((-1, 18, -1), (2, 2, 2), setzling_mat, rolle="bluete")
    for seite, x in (("l", -2), ("r", 1)):
        bb = s.k("bein_" + seite, "root", (x + 0.5, 4, 0))
        bb.q((x, 0, -1), (1, 4, 2), setzling_mat, rolle="bein")
        bb.q((x - 1, 0, -2), (3, 1, 4), setzling_mat, rolle="bein")
    s.bauen({"setzling": {}})
    animationen("setzling", {
        "stehen": {"loop": True, "laenge": 2.0, "knochen": {
            "kopf": {"rotation": welle(2.0, 4, lambda p: [4 * math.sin(p * 2 * math.pi), 0, 3 * math.sin(p * 2 * math.pi + 1)])}}},
        "laufen": {"loop": True, "laenge": 0.5, "knochen": {
            "bein_l": {"rotation": {0.0: [25, 0, 0], 0.25: [-25, 0, 0], 0.5: [25, 0, 0]}},
            "bein_r": {"rotation": {0.0: [-25, 0, 0], 0.25: [25, 0, 0], 0.5: [-25, 0, 0]}},
            "koerper": {"rotation": {0.0: [0, 0, 4], 0.25: [0, 0, -4], 0.5: [0, 0, 4]}}}},
    })


if __name__ == "__main__":
    main()
    nebenwesen()
