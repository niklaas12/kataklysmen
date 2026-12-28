"""Der Urwuchs: gebeugter Waldriese auf Wurzeln, Holzmaske mit Astgeweih, eine Wurzelfaust, eine Krallenhand, in der Brust die Bluete.

    python gen/boss_urwuchs.py            schreibt Modell, Texturen, Animationen und Takte
    python gen/boss_urwuchs.py <ordner>   dazu Filmstreifen zur Kontrolle

Phase 1 im Saft (gruenes Laub, Knospe zu), Phase 2 welk und voller Dornen (Knospe halb offen), Phase 3 in voller Bluete.
Er geht kaum: Er graebt sich ein (graben, unten) und bricht woanders heraus (auftauchen).
"""
import math
import os
import sys

from figur import *

P = {
    "p1": dict(rinde="#74513a", rinde2="#4d3325", moos="#73a53c", moos2="#4d7d2e", laub="#8ac845", laub2="#5a9534", bluete="#f58fc2", bluete2="#d9589b", kelch="#6f9f3e", riss=0.12, hell="#dcff7e", dunkel="#8fc23a"),
    "p2": dict(rinde="#5b3d33", rinde2="#3a2523", moos="#8a8236", moos2="#5f5826", laub="#b8692e", laub2="#803f24", bluete="#dd5291", bluete2="#a22f6d", kelch="#7c7a35", riss=0.35, hell="#c8ff5a", dunkel="#7fae2a"),
    "p3": dict(rinde="#553448", rinde2="#331f31", moos="#4f9f60", moos2="#2f6e4c", laub="#f27dbb", laub2="#b9498f", bluete="#ff74bb", bluete2="#ffb4de", kelch="#4f9f60", riss=0.5, hell="#ffe68a", dunkel="#ff9ad0"),
}


def v(n):
    return lambda d: d[n]


def borke(s):
    """Senkrechte Furchen, wenige und klar."""
    if s.name in ("oben", "unten"):
        return
    n = max(1, s.w // 5)
    for i in range(n):
        x = int((i + 0.5) * s.w / n + s.zufall.integers(-1, 2))
        a = int(s.zufall.integers(0, max(1, s.h // 3)))
        e = s.h - 1 - int(s.zufall.integers(0, max(1, s.h // 3)))
        for y in range(a, e):
            if 0 <= x < s.w and (y + i) % 7 != 6:
                r, g, b = s.bild[y, x, :3]
                s.bild[y, x, :3] = (r * 0.74, g * 0.74, b * 0.74)


RINDE = Stoff(v("rinde"), unten=v("rinde2"), flecken=0.25, kante=0.6, adern=(v("hell"), v("dunkel"), v("riss"), 1.0), deko=borke)
WURZEL = Stoff(v("rinde2"), unten="#2c1e1a", flecken=0.3, kante=0.7, deko=borke)
MASKE = Stoff("#b88f60", unten="#8c683f", flecken=0.2, kante=0.7)
MASKE2 = Stoff("#8c683f", unten="#6a4c2e", flecken=0.25, kante=0.6)
MOOS = Stoff(v("moos"), unten=v("moos2"), flecken=0.4, kante=0.4)
LAUB = Stoff(v("laub"), unten=v("laub2"), flecken=0.5, kante=0.4, skala=3)
DORN = Stoff("#a8485a", unten="#6d2536", flecken=0.2, kante=0.5)
KERN = Stoff("#ffe98c", unten="#ffb936", flecken=0.4, kante=0.0, glut=1.0, skala=3)
AUGE = glatt("#ecff8a", 1.0)
MARK = Stoff("#ffd66a", unten="#e89a34", flecken=0.4, kante=0.0, glut=1.0, skala=3)
HUT = Stoff("#cf3d33", unten="#96271f", flecken=0.15, kante=0.6)
STIEL = Stoff("#eadcc0", unten="#c9b694", flecken=0.2, kante=0.4)
PLATTE = Stoff("#9c8a6a", unten="#6f6148", flecken=0.4, kante=0.9, deko=borke)
ZAHN = glatt("#f1e3bd")
BLUEMCHEN = Stoff(v("bluete"), unten=v("bluete2"), flecken=0.2, kante=0.4)


def punkte(s):
    for x, y in ((1, 1), (s.w - 3, 2), (s.w // 2, s.h - 3)):
        if s.w > 4 and s.h > 3:
            s.feld(x, y, x + 1, y + (1 if s.h > 5 else 0), "#f4ead6")


def blatt(s):
    """Bluetenblatt: innen hell mit Mittelader, aussen gruen ueberlaufen."""
    if s.name == "hinten":
        k = np.array(rgb(s.v["kelch"]), float)
        for y in range(s.h):
            t = min(1, max(0, (y / max(1, s.h - 1)) * 1.5 - 0.2))        # unten (am Gelenk) gruen
            s.bild[y, :, :3] = s.bild[y, :, :3] * (1 - t) + k * t
    elif s.name == "vorn":
        for y in range(2, s.h):
            s.setze(s.w // 2, y, s.v["bluete2"])
        for x in range(s.w):
            s.setze(x, s.h - 1, "#ffe07a", 0.7)


def fransen(s):
    if s.name in ("vorn", "hinten"):
        for x in range(s.w):
            t = (2, 5, 3, 0, 4, 7, 2, 1, 5, 3, 0, 6, 4, 1, 3, 5, 0, 2, 6, 3)[x % 20]
            for y in range(t):
                s.weg(x, s.h - 1 - y, x, s.h - 1 - y)


def gesicht(s):
    if s.name == "vorn":
        s.feld(0, 4, s.w - 1, 7, "#3a2a20")                       # dunkle Augenhoehle
        for x in (2, s.w - 3):
            s.setze(x, 9, "#6a4c2e")
            s.setze(x, 11, "#6a4c2e")


WZ = (32, 92, 148, 212, 268, 328)                                 # Richtungen der Wurzeln, 0 = vorn, positiv = rechts
BL = 6


def baue():
    f = Figur("urwuchs", sicht=(9, 10))
    k, q = f.k, f.q
    k("root")
    k("stock", "root", (0, 8, 0))
    q("stock", (-11, 1, -10), (22, 15, 20), WURZEL)
    q("stock", (-9, 12, -8), (18, 8, 16), RINDE)
    k("nah_stock", "stock", (0, 8, 0))
    q("nah_stock", (-12, 4, -11), (24, 8, 22), MARK.mit(deko=lambda s: [s.feld(0, y, s.w - 1, y, "#fff2b8", 1.0) for y in (2, 5)] if s.name not in ("oben", "unten") else None))
    for i, w in enumerate(WZ):
        a, b = "wz%d" % i, "wzb%d" % i
        k(a, "stock", (0, 9, 0), (0, w, 0))
        g = 1 if i % 2 else 0
        q(a, (-4 - g, 3, -21), (8 + 2 * g, 8, 13), WURZEL)
        q(a, (-3, 9, -17), (6, 4, 9), RINDE)
        k(b, a, (0, 7, -20))
        q(b, (-3 - g, 1, -31), (6 + 2 * g, 6, 12), WURZEL)
        q(b, (-2, 0, -39), (4, 4, 9), WURZEL)
        if i % 2 == 0:
            q(b, (-3, 6, -28), (6, 2, 7), MOOS)

    k("becken", "root", (0, 16, 0))
    q("becken", (-9, 15, -8), (18, 14, 16), RINDE)
    q("becken", (-12, 14, -4), (5, 20, 9), WURZEL, dreh=(0, 0, 10))
    q("becken", (7, 14, -6), (5, 20, 9), WURZEL, dreh=(0, 0, -10))
    k("rumpf", "becken", (0, 28, 0))
    q("rumpf", (-10, 27, -9), (20, 17, 18), RINDE)
    q("rumpf", (-11, 30, -10), (9, 5, 20), MOOS)
    q("rumpf", (3, 36, -10), (8, 4, 12), MOOS)
    k("panzer_bauch", "rumpf", (0, 36, 0))
    q("panzer_bauch", (-13, 28, -12), (12, 15, 24), PLATTE)
    q("panzer_bauch", (2, 26, -13), (11, 16, 25), PLATTE)

    k("brust", "rumpf", (0, 43, 0))
    q("brust", (-16, 42, -11), (32, 22, 22), RINDE)
    q("brust", (-13, 60, -5), (26, 11, 19), RINDE)
    q("brust", (-15, 69, -7), (30, 4, 22), MOOS)
    q("brust", (-17, 60, -8), (8, 5, 20), MOOS)
    q("brust", (10, 58, -12), (8, 4, 24), MOOS)
    # Pilze auf der rechten Schulter
    for x, y, z, h, b in ((12, 70, 6, 7, 12), (18, 66, -2, 5, 9), (8, 72, 11, 4, 8)):
        q("brust", (x - 2, y, z - 2), (4, h, 4), STIEL)
        q("brust", (x - b // 2, y + h - 1, z - b // 2), (b, 4, b), HUT.mit(deko=punkte))
        q("brust", (x - b // 2 + 2, y + h + 3, z - b // 2 + 2), (b - 4, 2, b - 4), HUT)
    # Bluete
    k("bluete", "brust", (0, 49, -11), (-8, 0, 0))
    q("bluete", (-9, 40, -14), (18, 18, 4), Stoff(v("kelch"), flecken=0.3, kante=0.5))
    q("bluete", (-6, 43, -16), (12, 12, 3), KERN)
    for i in range(6):
        w = math.radians(i * 60 + 20)
        q("bluete", (round(math.sin(w) * 4) - 1, 48 + round(math.cos(w) * 4), -21), (2, 2, 6), KERN)
    k("schwach_bluete", "bluete", (0, 49, -16))
    q("schwach_bluete", (-7, 42, -18), (14, 14, 3), MARK.mit(farbe="#fff6c4", unten="#ffd45a"))
    q("schwach_bluete", (-3, 46, -24), (6, 6, 7), MARK.mit(farbe="#ffffff", unten="#ffe99a"))
    for i in range(BL):
        k("bs%d" % i, "bluete", (0, 49, -13), (0, 0, i * 360 / BL))
        k("bl%d" % i, "bs%d" % i, (0, 56, -13))
        q("bl%d" % i, (-5, 56, -14 - i % 2), (10, 11, 2), BLUEMCHEN.mit(deko=blatt))
        q("bl%d" % i, (-4, 66, -15 - i % 2), (8, 5, 2), BLUEMCHEN)

    # Kopf: Holzmaske mit Schnauze, darunter der Kiefer, darauf das Geweih
    k("blick", "brust", (0, 67, -10), (0, 0, 0))
    k("kopf", "blick", (0, 67, -10))
    q("brust", (-6, 60, -16), (12, 12, 10), WURZEL)
    q("kopf", (-7, 62, -24), (14, 14, 15), RINDE)
    q("kopf", (-7, 63, -27), (14, 13, 4), MASKE.mit(deko=gesicht))
    q("kopf", (-4, 62, -33), (8, 6, 8), MASKE)
    q("kopf", (-2, 66, -34), (4, 2, 2), MASKE2)
    q("kopf", (-8, 72, -29), (16, 4, 6), RINDE)
    q("kopf", (-9, 74, -26), (18, 4, 16), MOOS)
    for x in (-7, 3):
        q("kopf", (x, 68, -29), (4, 3, 3), AUGE)
    for x in (-10, 7):                                            # Blattohren
        q("kopf", (x, 67, -20), (3, 5, 8), LAUB, dreh=(0, 0, 24 if x < 0 else -24))
    k("kiefer", "kopf", (0, 64, -16))
    q("kiefer", (-5, 57, -31), (10, 5, 17), MASKE2)
    for x in (-5, -2, 1, 4):
        q("kiefer", (x, 61, -31), (1, 3, 1), ZAHN)
    for x in (-3, 2):
        q("kopf", (x, 60, -33), (1, 3, 1), ZAHN)
    k("bart", "kiefer", (0, 58, -28))
    q("bart", (-4, 54, -30), (8, 4, 3), MOOS)
    for n, x in (("bart_r", 5), ("bart_l", -7)):                  # Ranken an den Mundwinkeln, die Bluete bleibt frei
        k(n, "kiefer", (x + 1, 59, -24))
        q(n, (x, 44, -25), (2, 15, 2), LAUB)
    for n, s in (("r", 1), ("l", -1)):
        a = "geweih_" + n
        k(a, "kopf", (6 * s, 76, -17), (-14, 0, -36 * s))
        q(a, (6 * s - 2, 75, -19), (4, 17, 4), WURZEL)
        q(a, (6 * s - 1, 80, -26), (3, 3, 8), WURZEL)             # vordere Sprosse
        q(a, (6 * s - 1, 81, -28), (3, 7, 3), WURZEL)
        k(a + "2", a, (6 * s, 91, -17), (0, 0, 40 * s))
        q(a + "2", (6 * s - 2, 90, -19), (3, 15, 3), WURZEL)
        q(a + "2", (6 * s - 2 + 2 * s, 95, -18), (3, 11, 3), WURZEL, dreh=(0, 0, -48 * s), um=(6 * s, 95, -17))
        for x, y, z, g in ((6 * s, 104, -17, 7), (6 * s + 9 * s, 101, -16, 6)):
            q(a + "2", (x - g // 2, y - 1, z - g // 2), (g, 5, g), LAUB)
        q(a, (6 * s - 3, 87, -30), (6, 4, 6), LAUB)
        q(a + "2", (6 * s - 5, 103, -22), (4, 4, 4), BLUEMCHEN)
        q(a + "2", (6 * s + 9 * s - 1, 104, -20), (4, 3, 4), BLUEMCHEN)
        q(a, (6 * s - 5, 89, -28), (4, 3, 4), BLUEMCHEN)

    # Dornen ab Phase 2, Ruecken und Schultern
    k("p2_dornen", "brust", (0, 64, 6))
    for x, y, z, h, a, b in ((-10, 70, 6, 16, 28, -18), (0, 72, 8, 19, 34, 0), (-16, 66, 0, 13, 6, -46), (15, 62, 8, 12, 30, 44), (-6, 60, 12, 13, 66, -10), (7, 58, 12, 13, 70, 12), (-15, 58, 6, 11, 30, -66)):
        q("p2_dornen", (x - 2, y, z - 2), (4, h // 2, 4), DORN, dreh=(-a, 0, b), um=(x, y, z))
        q("p2_dornen", (x - 1, y + h // 2, z - 1), (2, h - h // 2, 2), DORN.mit(farbe="#e08a8a"), dreh=(-a, 0, b), um=(x, y, z))

    # Umhang aus Laub
    k("umhang", "brust", (0, 68, 14))
    q("umhang", (-13, 46, 13), (26, 23, 2), LAUB)
    q("umhang", (-15, 60, 12), (30, 9, 4), MOOS)
    k("umhang2", "umhang", (0, 47, 14))
    q("umhang2", (-13, 24, 13), (26, 23, 2), LAUB.mit(farbe=v("laub2"), unten=v("moos2"), deko=fransen))

    # Rechter Arm: Wurzelfaust
    k("arm_r", "brust", (19, 60, 0))
    q("arm_r", (13, 37, -7), (13, 26, 14), RINDE)
    q("arm_r", (12, 56, -8), (15, 7, 16), MOOS)
    k("unterarm_r", "arm_r", (20, 39, 0))
    q("unterarm_r", (12, 17, -8), (16, 23, 16), RINDE)
    q("unterarm_r", (11, 28, -9), (18, 4, 18), WURZEL)
    k("faust", "unterarm_r", (20, 17, 0))
    q("faust", (10, 3, -10), (20, 15, 20), WURZEL)
    for z in (-10, -4, 2):
        q("faust", (8, 0, z - 1), (8, 7, 6), WURZEL)
        q("faust", (25, 1, z), (7, 7, 5), RINDE)
    q("faust", (12, 16, -11), (16, 3, 22), MOOS)
    k("p2_faust", "faust", (20, 8, 0))
    for x, y, z, a, b in ((10, 8, -6, 0, 70), (9, 10, 4, 0, 78), (30, 9, 0, 0, -74), (18, 7, -10, 76, 0), (24, 8, 9, -76, 0)):
        q("p2_faust", (x - 1, y, z - 1), (3, 9, 3), DORN, dreh=(a, 0, b), um=(x, y, z))
    k("ranke_r", "unterarm_r", (28, 30, 4))
    q("ranke_r", (27, 14, 3), (3, 17, 2), LAUB.mit(deko=lambda s: None))
    k("panzer_arm_r", "arm_r", (20, 50, 0))
    q("panzer_arm_r", (11, 42, -10), (17, 15, 20), PLATTE)

    # Linker Arm: Krallenhand
    k("arm_l", "brust", (-19, 60, 0))
    q("arm_l", (-25, 38, -5), (11, 25, 11), RINDE)
    q("arm_l", (-27, 57, -7), (14, 6, 14), LAUB)
    k("unterarm_l", "arm_l", (-20, 39, 0))
    q("unterarm_l", (-25, 17, -5), (10, 23, 10), RINDE)
    q("unterarm_l", (-26, 20, -6), (12, 4, 12), MOOS)
    k("hand_l", "unterarm_l", (-20, 17, 0))
    q("hand_l", (-26, 9, -6), (12, 9, 12), WURZEL)
    k("krallen", "hand_l", (-25, 10, 0))
    for z in (-6, -2, 2):
        q("krallen", (-27, 0, z), (4, 11, 3), WURZEL)
        q("krallen", (-26, -5, z), (2, 6, 3), DORN)
    k("daumen", "hand_l", (-15, 11, 0))
    q("daumen", (-17, 2, -3), (4, 10, 4), WURZEL)
    q("daumen", (-16, -2, -2), (2, 5, 3), DORN)
    k("ranke_l", "unterarm_l", (-25, 28, 2))
    q("ranke_l", (-27, 10, 1), (3, 19, 2), LAUB)
    k("saat", "hand_l", (-20, 3, 0))                              # was er wirft: Dornen oder Samenkapsel
    q("saat", (-25, -2, -5), (10, 10, 10), Stoff("#8a5a34", unten="#5c3a22", flecken=0.4, kante=0.6))
    q("saat", (-24, -3, -4), (8, 12, 8), LAUB)

    k("panzer_brust", "brust", (0, 56, 0))
    q("panzer_brust", (-19, 46, -14), (14, 20, 28), PLATTE)
    q("panzer_brust", (5, 44, -15), (14, 20, 29), PLATTE)
    q("panzer_brust", (-14, 58, -17), (28, 9, 8), PLATTE)
    q("panzer_brust", (-15, 41, -16), (30, 6, 8), PLATTE)
    k("panzer_kopf", "kopf", (0, 70, -20))
    q("panzer_kopf", (-9, 71, -30), (18, 6, 20), PLATTE)
    q("panzer_kopf", (-9, 62, -28), (3, 11, 14), PLATTE)
    q("panzer_kopf", (6, 62, -28), (3, 11, 14), PLATTE)

    f.feder("umhang", 22, steif=0.14, schwere=0.6, wind=1.0, hoechstens=22, seite=0.4)
    f.feder("umhang2", 22, steif=0.08, schwere=0.6, bremse=0.14, wind=1.6, hoechstens=26, seite=0.3)
    f.feder("bart", 12, steif=0.10, schwere=0.6, wind=1.5, hoechstens=50)
    f.feder("bart_r", 14, steif=0.06, schwere=0.7, wind=2.5, bremse=0.10, hoechstens=45)
    f.feder("bart_l", 14, steif=0.06, schwere=0.7, wind=2.5, bremse=0.10, hoechstens=45)
    f.feder("ranke_r", 16, steif=0.04, schwere=0.8, bremse=0.08, wind=2.0)
    f.feder("ranke_l", 18, steif=0.04, schwere=0.8, bremse=0.08, wind=2.0)
    return f


# Grundhaltung: gebeugt, auf die Faust gestuetzt, Kopf vorgeschoben
STAND = dict(becken=(3, 0, 0), rumpf=(6, 0, 0), brust=(7, 0, 0), kopf=(-12, 0, 0), kiefer=(6, 0, 0), stock=(0, 0, 0),
             arm_r=(-20, 0, 10), unterarm_r=(-22, 0, -6), faust=(14, 0, 0), arm_l=(-14, 0, -12), unterarm_l=(-44, 0, 6), hand_l=(10, 0, 0),
             krallen=(0, 0, -14), daumen=(0, 0, 14), saat=dict(s=0.001))


def stand(**kw):
    d = dict(STAND)
    d.update(kw)
    return d


def wurzeln(hoch, knick, dreh=0.0):
    """Alle sechs Wurzeln gleich: hoch = Winkel nach oben, knick = zweites Glied."""
    d = {}
    for i in range(len(WZ)):
        d["wz%d" % i] = (-hoch, dreh * (1 if i % 2 else -1), 0)
        d["wzb%d" % i] = (knick, 0, 0)
    return d


FEST = wurzeln(0, 0)


def bewege(f):
    clips = {}

    def clip(name, *a, **kw):
        c = clips[name] = f.clip(name, *a, **kw)
        return c

    def atmen(c, dauer=None):
        c.welle("rumpf", "d", 0, 1.4, dauer=dauer, versatz=0.1).welle("brust", "d", 0, 2.2, dauer=dauer, versatz=0.18).welle("kopf", "d", 0, 2.0, dauer=dauer, versatz=0.4)

    c = clip("ruhe", 64, True)
    c.pose(0, **STAND, **FEST)
    atmen(c)
    c.welle("kopf", "d", 1, 7, dauer=64, versatz=0.1).welle("kopf", "d", 2, 3, dauer=64, versatz=0.35).welle("kiefer", "d", 0, 3, dauer=32, mitte=2)
    c.welle("arm_l", "d", 0, 4, versatz=0.3).welle("unterarm_l", "d", 0, 6, versatz=0.45).welle("krallen", "d", 2, 8, dauer=32, versatz=0.2).welle("arm_r", "d", 0, 1.5, versatz=0.2)
    for i in range(6):
        c.welle("wzb%d" % i, "d", 0, 3, dauer=32, versatz=i * 0.37, mitte=-2).welle("wz%d" % i, "d", 1, 2, dauer=64, versatz=i * 0.29)

    # Kriechen: die Wurzeln ziehen reihum, die Faust stuetzt
    c = clip("gehen", 32, True, marken={"tritt1": 4, "tritt2": 20}, werte={"tempo": round(24 / 16 / 16, 4)})
    c.pose(0, **stand(becken=(10, 0, 0)), **FEST)
    c.welle("root", "p", 1, 1.6, dauer=16, versatz=0.2, mitte=0.6).welle("becken", "d", 2, 5, versatz=0.1).welle("becken", "d", 1, 6, versatz=0.35).welle("brust", "d", 1, 9, versatz=0.6).welle("brust", "d", 2, 4, versatz=0.35)
    c.welle("kopf", "d", 1, 6, versatz=0.1).welle("kopf", "d", 0, 3, dauer=16).welle("arm_r", "d", 0, 26, versatz=0.0, mitte=-8).welle("unterarm_r", "d", 0, 14, versatz=0.2, mitte=-8)
    c.welle("arm_l", "d", 0, 24, versatz=0.5).welle("unterarm_l", "d", 0, 14, versatz=0.7)
    for i, w in enumerate(WZ):
        vorn = math.cos(math.radians(w))                          # vordere ziehen, hintere schieben, reihum versetzt
        c.welle("wz%d" % i, "d", 0, 15, versatz=i * 0.34, mitte=-11).welle("wzb%d" % i, "d", 0, 20, versatz=i * 0.34 + 0.22, mitte=6)
        c.welle("wz%d" % i, "d", 1, 14 * (1 if math.sin(math.radians(w)) > 0 else -1) * (0.4 + 0.6 * abs(vorn)), versatz=i * 0.34 + 0.25)

    # Wurzelhieb: die Faust ueber den Kopf, zuschlagen, sie steckt kurz fest
    c = clip("hieb", 64, marken={"treffer": 27, "frei": 48}, orte={"treffer": ("faust", (20, 1, -2))})
    c.pose(0, **STAND, **FEST)
    c.pose(14, "aus", **stand(becken=(-8, 12, 0), rumpf=(-10, 8, 0), brust=(-14, 12, 0), kopf=(4, -20, 0), kiefer=(22, 0, 0), arm_r=(-150, 0, 14), unterarm_r=(-50, 0, 0), faust=(0, 0, 0), arm_l=(20, 0, -34), unterarm_l=(-60, 0, 0)))
    c.pose(23, **stand(becken=(-11, 16, 0), rumpf=(-13, 8, 0), brust=(-18, 14, 0), kopf=(8, -24, 0), kiefer=(30, 0, 0), arm_r=(-168, 0, 14), unterarm_r=(-44, 0, 0), faust=(-10, 0, 0), arm_l=(28, 0, -38), unterarm_l=(-56, 0, 0)))
    steckt = stand(becken=(16, -4, 0), rumpf=(20, -4, 0), brust=(20, -10, 0), kopf=(-46, 10, 0), kiefer=(20, 0, 0), arm_r=(-86, 0, 0), unterarm_r=(-4, 0, 0), faust=(26, 0, 0), arm_l=(30, 0, -40), unterarm_l=(-30, 0, 0))
    c.pose(27, "ein", **steckt).pose(29, "aus", brust=(15, -10, 0)).pose(32, **steckt)
    c.pose(38, brust=(15, -16, 4), kopf=(-40, 16, 0)).pose(42, brust=(22, -4, -4), kopf=(-48, 4, 0)).pose(47, **steckt)
    c.pose(53, "aus", **stand(becken=(-4, 6, 0), brust=(0, 6, 0), kopf=(-10, 0, 0), arm_r=(-60, 0, 20), unterarm_r=(-50, 0, 0))).pose(64, **STAND)

    # Rundschlag mit beiden Armen
    c = clip("fegen", 54, marken={"treffer": 23}, orte={"treffer": ("faust", (20, 8, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(14, "aus", **stand(becken=(8, 30, 0), rumpf=(12, 26, 0), brust=(10, 34, -8), kopf=(-20, -60, 0), kiefer=(16, 0, 0), arm_r=(-46, 0, 70), unterarm_r=(-24, 0, 0), faust=(0, 0, 0), arm_l=(-60, 0, 10), unterarm_l=(-60, 0, 20)))
    c.pose(19, becken=(8, 34, 0), rumpf=(12, 30, 0), brust=(10, 40, -8))
    c.pose(23, "ein", **stand(becken=(12, -8, 0), rumpf=(14, -8, 0), brust=(16, -12, 4), kopf=(-34, 18, 0), kiefer=(24, 0, 0), arm_r=(-62, 0, 44), unterarm_r=(-8, 0, 0), faust=(8, 0, 0), arm_l=(-30, 0, -50), unterarm_l=(-30, 0, 0)))
    c.pose(28, "aus", **stand(becken=(10, -34, 0), rumpf=(12, -28, 0), brust=(12, -42, 6), kopf=(-24, 60, 0), arm_r=(-66, 0, 24), unterarm_r=(-22, 0, 0), arm_l=(10, 0, -66), unterarm_l=(-24, 0, 0)))
    c.pose(36, "aus", becken=(8, -36, 0), brust=(10, -44, 6), kiefer=(6, 0, 0)).pose(54, **STAND)

    # Wurzelbruch: die Krallenhand faehrt in den Boden und reisst nach oben
    c = clip("wurzelbruch", 60, marken={"greift": 13, "reisst": 32}, orte={"greift": ("krallen", (-25, -4, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(7, "aus", **stand(becken=(0, -10, 0), brust=(4, -16, 0), kopf=(-10, 10, 0), arm_l=(-120, 0, -16), unterarm_l=(-60, 0, 0), krallen=(0, 0, -30)))
    greift = stand(becken=(16, 14, 0), rumpf=(20, 8, 0), brust=(22, 14, 0), kopf=(-44, -20, 0), kiefer=(12, 0, 0), arm_l=(-66, 0, -6), unterarm_l=(-10, 0, 0), hand_l=(20, 0, 0), krallen=(0, 0, 6))
    c.pose(13, "ein", **greift).pose(27, **dict(greift, brust=(26, 16, 0), kiefer=(4, 0, 0)))
    c.pose(32, "ein", **stand(becken=(-6, -6, 0), rumpf=(-6, -4, 0), brust=(-10, -14, 0), kopf=(-6, 8, 0), kiefer=(34, 0, 0), arm_l=(-150, 0, -30), unterarm_l=(-24, 0, 0), hand_l=(-20, 0, 0), krallen=(0, 0, -34), arm_r=(-6, 0, 24)))
    c.pose(40, "aus", brust=(-12, -16, 0), arm_l=(-156, 0, -34)).pose(60, **STAND)
    c.zittern("brust", 1.4, 14, 30, saat=4).zittern("kopf", 1.6, 32, 42, saat=5)

    # Dornenwurf: holt mit der Krallenhand aus und schleudert
    c = clip("dornenwurf", 50, marken={"los": 24}, orte={"los": ("saat", (-20, 3, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(4, saat=dict(s=0.001)).pose(8, "aus", saat=dict(s=0.8))
    c.pose(16, "aus", **stand(becken=(-6, -22, 0), rumpf=(-6, -14, 0), brust=(-8, -26, 0), kopf=(-4, 46, 0), kiefer=(14, 0, 0), arm_l=(-150, 0, -34), unterarm_l=(-64, 0, 0), hand_l=(-24, 0, 0), saat=dict(s=1.0), arm_r=(-40, 0, 20)))
    c.pose(20, brust=(-10, -30, 0), saat=dict(s=1.0))
    c.pose(24, "ein", **stand(becken=(10, 14, 0), rumpf=(12, 10, 0), brust=(18, 22, 0), kopf=(-34, -30, 0), kiefer=(26, 0, 0), arm_l=(-94, 0, -10), unterarm_l=(-6, 0, 0), hand_l=(10, 0, 0), krallen=(0, 0, -30), saat=dict(s=1.0), arm_r=(14, 0, 20)))
    c.pose(25, "sprung", saat=dict(s=0.001))
    c.pose(30, "aus", brust=(22, 30, 0), arm_l=(-36, 0, 12), unterarm_l=(-20, 0, 0)).pose(50, **STAND)

    # Samenkapsel: hebt sie hoch und wirft im Bogen
    c = clip("kapsel", 48, marken={"los": 26}, orte={"los": ("saat", (-20, 3, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(6, saat=dict(s=0.001))
    c.pose(14, "aus", **stand(brust=(18, 0, 0), kopf=(-30, 24, 0), arm_l=(-60, 0, 10), unterarm_l=(-70, 0, 20), hand_l=(-60, 0, 0), saat=dict(s=1.1)))
    c.pose(21, "aus", **stand(becken=(-2, 0, 0), brust=(6, -10, 0), kopf=(-20, 20, 0), arm_l=(-10, 0, -20), unterarm_l=(-40, 0, 0), hand_l=(-40, 0, 0), saat=dict(s=1.2)))
    c.pose(26, "ein", **stand(becken=(-8, 0, 0), brust=(-6, 8, 0), kopf=(-22, 0, 0), kiefer=(20, 0, 0), arm_l=(-164, 0, -10), unterarm_l=(-10, 0, 0), hand_l=(0, 0, 0), saat=dict(s=1.2)))
    c.pose(27, "sprung", saat=dict(s=0.001))
    c.pose(48, **STAND)

    # Pollen: schuettelt Geweih und Laub
    c = clip("pollen", 58, marken={"los": 28})
    c.pose(0, **STAND, **FEST)
    c.pose(14, "aus", **stand(becken=(12, 0, 0), rumpf=(16, 0, 0), brust=(22, 0, 0), kopf=(-6, 0, 0), kiefer=(0, 0, 0), arm_r=(-40, 0, -4), unterarm_r=(-50, 0, -20), arm_l=(-40, 0, 4), unterarm_l=(-70, 0, 30)))
    auf = stand(becken=(-6, 0, 0), rumpf=(-6, 0, 0), brust=(-10, 0, 0), kopf=(-20, 0, 0), kiefer=(32, 0, 0), arm_r=(-60, 0, 60), unterarm_r=(-40, 0, 0), arm_l=(-60, 0, -60), unterarm_l=(-40, 0, 0), krallen=(0, 0, -30))
    c.pose(24, "aus", **auf).pose(46, **auf).pose(58, **STAND)
    c.welle("kopf", "d", 2, 22, dauer=6, von=22, bis=46).welle("brust", "d", 1, 9, dauer=6, versatz=0.3, von=22, bis=46)

    # Sporenstoss: zieht sich zusammen, blaeht sich, platzt
    c = clip("sporenstoss", 56, marken={"treffer": 28})
    c.pose(0, **STAND, **FEST)
    c.pose(12, "aus", **stand(becken=(14, 0, 0), rumpf=(20, 0, 0), brust=(24, 0, 0), kopf=(-20, 0, 0), kiefer=(0, 0, 0), arm_r=(-70, 0, -20), unterarm_r=(-70, 0, -30), arm_l=(-70, 0, 20), unterarm_l=(-80, 0, 30)))
    c.pose(24, **stand(becken=(16, 0, 0), rumpf=dict(d=(22, 0, 0), s=(1.08, 1.0, 1.08)), brust=dict(d=(26, 0, 0), s=(1.10, 1.06, 1.10)), kopf=(-20, 0, 0), arm_r=(-74, 0, -22), unterarm_r=(-74, 0, -32), arm_l=(-74, 0, 22), unterarm_l=(-84, 0, 32)))
    c.pose(28, "schnapp", **stand(becken=(-10, 0, 0), rumpf=(-10, 0, 0), brust=(-18, 0, 0), kopf=(-10, 0, 0), kiefer=(40, 0, 0), arm_r=(-50, 0, 84), unterarm_r=(-16, 0, 0), arm_l=(-50, 0, -84), unterarm_l=(-16, 0, 0), krallen=(0, 0, -36)))
    c.pose(40, "aus", brust=(-14, 0, 0)).pose(56, **STAND)
    c.zittern("brust", 1.8, 12, 27, saat=8)

    # Geweihstoss: scharrt, senkt das Geweih und stuermt los
    c = clip("anlauf", 88, marken={"ab": 28, "an": 52, "frei": 66})
    c.pose(0, **STAND, **FEST)
    tief = stand(becken=(16, 0, 0), rumpf=(18, 0, 0), brust=(16, 0, 0), kopf=(16, 0, 0), kiefer=(4, 0, 0), arm_r=(-60, 0, 16), unterarm_r=(-24, 0, 0), arm_l=(-60, 0, -16), unterarm_l=(-30, 0, 0))
    c.pose(8, "aus", **stand(becken=(-4, 0, 0), rumpf=(-4, 0, 0), brust=(-6, 0, 0), kopf=(-30, 0, 0), kiefer=(30, 0, 0), arm_r=(-10, 0, 30), arm_l=(0, 0, -34)))
    c.pose(16, "ein", **tief).pose(20, arm_r=(-30, 0, 16), kopf=(20, 10, 6)).pose(24, arm_r=(-66, 0, 16), kopf=(18, -8, -6)).pose(28, "ein", **dict(tief, becken=(22, 0, 0), kopf=(22, 0, 0)))
    for i, t in enumerate(range(32, 53, 4)):
        s = 1 if i % 2 else -1
        c.pose(t, **dict(tief, becken=(22, 5 * s, 4 * s), kopf=(22, -4 * s, 0), arm_r=(-60 + 34 * s, 0, 16), arm_l=(-60 - 34 * s, 0, -16)), root=dict(p=(0, 2.5 if i % 2 else 0, 0)))
    c.pose(56, "ein", **dict(tief, becken=(8, 0, 0), brust=(4, 0, 0), kopf=(-34, 0, 0), kiefer=(26, 0, 0)), root=dict(p=(0, 0, 0)))
    c.pose(66, "aus", **stand(kopf=(-16, 14, 8))).pose(74, kopf=(-14, -12, -6)).pose(88, **STAND)
    c.zittern("brust", 1.2, 16, 28, saat=21)
    for i in range(6):
        c.welle("wz%d" % i, "d", 0, 22, dauer=8, versatz=i * 0.34, mitte=-12, von=28, bis=54)

    # Stampfen: beide Faeuste ueber den Kopf und zweimal in die Erde
    c = clip("stampfen", 80, marken={"eins": 24, "zwei": 46})
    c.pose(0, **STAND, **FEST)
    hoch = stand(becken=(-12, 0, 0), rumpf=(-12, 0, 0), brust=(-16, 0, 0), kopf=(6, 0, 0), kiefer=(30, 0, 0), arm_r=(-172, 0, 10), unterarm_r=(-34, 0, 0), faust=(0, 0, 0), arm_l=(-172, 0, -10), unterarm_l=(-34, 0, 0))
    unten = stand(becken=(20, 0, 0), rumpf=(22, 0, 0), brust=(22, 0, 0), kopf=(-52, 0, 0), kiefer=(16, 0, 0), arm_r=(-86, 0, 2), unterarm_r=(-4, 0, 0), faust=(20, 0, 0), arm_l=(-86, 0, -2), unterarm_l=(-4, 0, 0))
    c.pose(14, "aus", **hoch).pose(20, brust=(-20, 0, 0), arm_r=(-180, 0, 12), arm_l=(-180, 0, -12)).pose(24, "ein", **unten).pose(27, "aus", brust=(17, 0, 0)).pose(30, **unten)
    c.pose(39, "aus", **hoch).pose(42, brust=(-20, 0, 0), arm_r=(-180, 0, 12), arm_l=(-180, 0, -12)).pose(46, "ein", **unten).pose(49, "aus", brust=(17, 0, 0)).pose(58, **unten).pose(80, **STAND)

    # Rankenpeitsche: die Krallenhand schnellt zweimal vor
    c = clip("peitsche", 72, marken={"eins": 24, "zwei": 44}, orte={"eins": ("krallen", (-25, -4, 0)), "zwei": ("krallen", (-25, -4, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(12, "aus", **stand(becken=(-4, -26, 0), rumpf=(-4, -18, 0), brust=(-6, -30, 0), kopf=(-6, 52, 0), kiefer=(18, 0, 0), arm_l=(-120, 0, -60), unterarm_l=(-70, 0, 0), hand_l=(-30, 0, 0), arm_r=(-40, 0, 14)))
    c.pose(19, brust=(-8, -36, 0), arm_l=(-130, 0, -70))
    c.pose(24, "schnapp", **stand(becken=(8, 16, 0), rumpf=(10, 12, 0), brust=(14, 24, 0), kopf=(-28, -34, 0), kiefer=(28, 0, 0), arm_l=(-92, 0, 4), unterarm_l=(-4, 0, 0), hand_l=(6, 0, 0), krallen=(0, 0, -30), arm_r=(10, 0, 24)))
    c.pose(30, brust=(16, 28, 0)).pose(38, "aus", **stand(becken=(2, 24, 0), rumpf=(4, 18, 0), brust=(2, 36, 0), kopf=(-14, -48, 0), kiefer=(14, 0, 0), arm_l=(-100, 0, 50), unterarm_l=(-60, 0, 0), hand_l=(-20, 0, 0)))
    c.pose(44, "schnapp", **stand(becken=(8, -10, 0), rumpf=(10, -8, 0), brust=(14, -16, 0), kopf=(-28, 22, 0), kiefer=(28, 0, 0), arm_l=(-92, 0, -14), unterarm_l=(-4, 0, 0), hand_l=(6, 0, 0), krallen=(0, 0, -30), arm_r=(0, 0, 20)))
    c.pose(52, brust=(16, -20, 0)).pose(72, **STAND)

    # Wurzelknaeuel: reisst einen Ballen aus dem Boden und schleudert ihn, er huepft weiter
    c = clip("knaeuel", 64, marken={"greift": 12, "los": 32}, orte={"greift": ("krallen", (-25, -4, 0)), "los": ("saat", (-20, 3, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(12, "ein", **stand(becken=(18, 10, 0), rumpf=(22, 8, 0), brust=(24, 12, 0), kopf=(-50, -16, 0), arm_l=(-74, 0, -4), unterarm_l=(-8, 0, 0), arm_r=(-76, 0, 8), unterarm_r=(-8, 0, 0)))
    c.pose(17, brust=(27, 14, 0), saat=dict(s=0.001))
    c.pose(24, "aus", **stand(becken=(-12, 0, 0), rumpf=(-10, 0, 0), brust=(-16, 0, 0), kopf=(-2, 0, 0), kiefer=(24, 0, 0), arm_l=(-170, 0, 10), unterarm_l=(-40, 0, 0), arm_r=(-170, 0, -10), unterarm_r=(-40, 0, 0), saat=dict(s=2.0)))
    c.pose(28, brust=(-20, 0, 0), saat=dict(s=2.0))
    c.pose(32, "ein", **stand(becken=(12, 0, 0), rumpf=(16, 0, 0), brust=(20, 0, 0), kopf=(-44, 0, 0), kiefer=(34, 0, 0), arm_l=(-96, 0, 0), unterarm_l=(-6, 0, 0), arm_r=(-96, 0, 0), unterarm_r=(-6, 0, 0), saat=dict(s=2.0)))
    c.pose(33, "sprung", saat=dict(s=0.001)).pose(42, "aus", brust=(24, 0, 0)).pose(64, **STAND)

    # Letzter Fruehling: verwurzelt sich, dreimal treibt der ganze Boden aus, danach sackt er zusammen
    c = clip("fruehling", 216, marken={"eins": 58, "zwei": 104, "drei": 150, "frei": 162})
    c.pose(0, **STAND, **FEST)
    ruht = stand(becken=(18, 0, 0), rumpf=(22, 0, 0), brust=(24, 0, 0), kopf=(-20, 0, 0), kiefer=(0, 0, 0), arm_r=(-76, 0, 26), unterarm_r=(-8, 0, 0), arm_l=(-76, 0, -26), unterarm_l=(-8, 0, 0))
    weit = stand(becken=(-10, 0, 0), rumpf=(-10, 0, 0), brust=(-20, 0, 0), kopf=(-6, 0, 0), kiefer=(40, 0, 0), arm_r=(-120, 0, 64), unterarm_r=(-14, 0, 0), arm_l=(-120, 0, -64), unterarm_l=(-14, 0, 0), krallen=(0, 0, -34))
    c.pose(12, "ein", **ruht)
    for i, t in enumerate((58, 104, 150)):
        c.pose(t - 26, **dict(ruht, brust=dict(d=(28, 0, 0), s=(1.08, 1.04, 1.08)), kopf=(-24, 12 * (-1) ** i, 0)), **wurzeln(6, 10))
        c.pose(t - 6, **dict(ruht, brust=dict(d=(30, 0, 0), s=(1.12, 1.08, 1.12))), **wurzeln(10, 16))
        c.pose(t, "schnapp", **dict(weit, brust=dict(d=(-20, 0, 0), s=(1, 1, 1))), **wurzeln(0, 0))
        c.pose(t + 10, "aus", **dict(weit, brust=dict(d=(-16, 0, 0), s=(1, 1, 1))))
        c.zittern("brust", 1.4, t - 26, t - 1, saat=30 + i)
    c.pose(168, "ein", **stand(becken=(16, 0, 0), rumpf=(20, 0, 4), brust=(26, 0, 6), kopf=(14, 10, 0), kiefer=(14, 0, 0), arm_r=(-30, 0, 6), unterarm_r=(-30, 0, 0), arm_l=(-30, 0, -6), unterarm_l=(-30, 0, 0)))
    c.pose(184, brust=(30, 0, 4), kopf=(18, -8, 0)).pose(198, brust=(26, 0, 6), kopf=(14, 8, 0)).pose(216, **STAND)

    # Rankenruf: beide Haende in den Boden, die Ranken wachsen, dann reisst er sie herunter
    c = clip("rankenruf", 72, marken={"greift": 12, "reisst": 44}, orte={"greift": ("krallen", (-25, -4, 0))})
    c.pose(0, **STAND, **FEST)
    c.pose(7, "aus", **stand(becken=(-4, 0, 0), brust=(0, 0, 0), kopf=(-14, 0, 0), arm_l=(-110, 0, -20), unterarm_l=(-50, 0, 0), arm_r=(-110, 0, 20), unterarm_r=(-50, 0, 0)))
    beide = stand(becken=(18, 0, 0), rumpf=(22, 0, 0), brust=(26, 0, 0), kopf=(-54, 0, 0), kiefer=(10, 0, 0), arm_l=(-74, 0, -10), unterarm_l=(-6, 0, 0), hand_l=(16, 0, 0), krallen=(0, 0, 0), arm_r=(-76, 0, 10), unterarm_r=(-6, 0, 0), faust=(16, 0, 0))
    c.pose(12, "ein", **beide).pose(36, **dict(beide, becken=(14, 0, 0), brust=(20, 0, 0), kiefer=(24, 0, 0)))
    c.pose(44, "ein", **dict(beide, becken=(24, 0, 0), brust=(34, 0, 0), kopf=(-60, 0, 0), kiefer=(34, 0, 0))).pose(52, "aus", **beide).pose(72, **STAND)
    c.zittern("brust", 1.2, 14, 36, saat=10)

    # Eingraben: Arme hoch, dann zieht es ihn in den Boden
    c = clip("graben", 36, marken={"weg": 32})
    c.pose(0, root=dict(p=(0, 0, 0)), **STAND, **FEST)
    hoch = stand(becken=(0, 0, 0), rumpf=(2, 0, 0), brust=(4, 0, 0), kopf=(-10, 0, 0), kiefer=(22, 0, 0), arm_r=(-160, 0, 24), unterarm_r=(-30, 0, 0), arm_l=(-160, 0, -24), unterarm_l=(-30, 0, 0))
    c.pose(10, "aus", root=dict(p=(0, 4, 0)), **hoch, **wurzeln(26, 30, 10))
    c.pose(14, root=dict(p=(0, 5, 0)), **hoch, **wurzeln(30, 34, -10))
    c.pose(24, "ein", root=dict(p=(0, -64, 0), d=(0, 60, 0)), **hoch, **wurzeln(66, 20, 14))
    c.pose(32, "gerade", root=dict(p=(0, -150, 0), d=(0, 110, 0)), **hoch, **wurzeln(74, 10, 0))
    c.pose(36, root=dict(p=(0, -150, 0), d=(0, 110, 0)), **hoch, **wurzeln(74, 10, 0))
    c.zittern("brust", 2.0, 8, 30, saat=12)

    c = clip("unten", 20, True)
    c.pose(0, root=dict(p=(0, -150, 0)), **hoch, **wurzeln(74, 10, 0))

    # Auftauchen: bricht mit erhobener Faust heraus, stuetzt sich ab
    c = clip("auftauchen", 48, marken={"bricht": 6, "steht": 34})
    c.pose(0, root=dict(p=(0, -112, 0), d=(0, -70, 0)), **hoch, **wurzeln(70, 10, 0))
    c.pose(6, "gerade", root=dict(p=(0, -40, 0), d=(0, -40, 0)), **hoch, **wurzeln(60, 20, 0))
    c.pose(13, "aus", root=dict(p=(0, 9, 0), d=(0, 0, 0)), **dict(hoch, brust=(-14, 0, 0), kopf=(-20, 0, 0), kiefer=(40, 0, 0)), **wurzeln(20, 40, 8))
    c.pose(18, root=dict(p=(0, 9, 0)), **dict(hoch, brust=(-16, 0, 0), kopf=(-20, 0, 0), kiefer=(40, 0, 0)), **wurzeln(24, 44, -8))
    c.pose(24, "ein", root=dict(p=(0, -3, 0)), **stand(becken=(16, 0, 0), rumpf=(16, 0, 0), brust=(20, 0, 0), kopf=(-44, 0, 0), kiefer=(20, 0, 0), arm_r=(-60, 0, 26), unterarm_r=(-20, 0, 0), arm_l=(-60, 0, -26), unterarm_l=(-24, 0, 0)), **wurzeln(-3, -4))
    c.pose(34, "aus", root=dict(p=(0, 0, 0)), **stand(brust=(18, 0, 0)), **FEST).pose(48, **STAND)

    # Wurzelstoss (Aufgabe Blocken): die Faust in den Boden, die Wurzel laeuft los
    c = clip("stoss", 48, marken={"los": 24}, orte={"los": ("faust", (20, 1, -6))})
    c.pose(0, **STAND, **FEST)
    c.pose(12, "aus", **stand(becken=(-4, 22, 0), rumpf=(0, 16, 0), brust=(-2, 26, 0), kopf=(-10, -50, 0), kiefer=(12, 0, 0), arm_r=(20, 0, 40), unterarm_r=(-90, 0, 0), faust=(0, 0, 0), arm_l=(-60, 0, -20), unterarm_l=(-30, 0, 0)))
    c.pose(20, becken=(-6, 28, 0), brust=(-4, 32, 0), arm_r=(28, 0, 42))
    c.pose(24, "ein", **stand(becken=(18, -10, 0), rumpf=(20, -8, 0), brust=(22, -18, 0), kopf=(-46, 26, 0), kiefer=(30, 0, 0), arm_r=(-78, 0, 4), unterarm_r=(-6, 0, 0), faust=(20, 0, 0), arm_l=(24, 0, -34), unterarm_l=(-40, 0, 0)))
    c.pose(34, "aus", brust=(20, -16, 0)).pose(48, **STAND)

    # Rindenpanzer (Aufgabe Debuffen)
    c = clip("panzer", 52, marken={"hart": 24})
    c.pose(0, **STAND, **FEST)
    kauer = stand(becken=(16, 0, 0), rumpf=(20, 0, 0), brust=(24, 0, 0), kopf=(-30, 0, 0), kiefer=(0, 0, 0), arm_r=(-76, 0, -16), unterarm_r=(-76, 0, -30), faust=(0, 0, 0), arm_l=(-76, 0, 16), unterarm_l=(-90, 0, 40))
    c.pose(14, "aus", **kauer).pose(20, **kauer)
    c.pose(24, "schnapp", **stand(becken=(0, 0, 0), rumpf=(2, 0, 0), brust=(-4, 0, 0), kopf=(-14, 0, 0), kiefer=(30, 0, 0), arm_r=(-30, 0, 44), unterarm_r=(-70, 0, 0), arm_l=(-26, 0, -48), unterarm_l=(-76, 0, 0)))
    c.pose(38, brust=(-2, 0, 0)).pose(52, **STAND)
    c.zittern("brust", 1.6, 14, 34, saat=9)

    # Offener Wurzelstock (Aufgabe Nahkampf): die Faust steckt, er zerrt daran
    c = clip("offen", 40, True)
    c.pose(0, **dict(steckt, becken=(20, -6, 0)), **wurzeln(8, 14))
    c.welle("brust", "d", 1, 7, dauer=20).welle("brust", "d", 0, 4, dauer=10, versatz=0.2).welle("kopf", "d", 1, 10, dauer=20, versatz=0.3).welle("kopf", "d", 2, 6, dauer=40).welle("arm_l", "d", 0, 16, dauer=20, versatz=0.4).welle("kiefer", "d", 0, 8, dauer=10)

    # Geoeffnete Bluete (Aufgabe Fernkampf): Brust heraus, Arme zur Seite
    c = clip("bluehen", 48, True)
    c.pose(0, **stand(becken=(-8, 0, 0), rumpf=(-10, 0, 0), brust=(-16, 0, 0), kopf=(-8, 0, 0), kiefer=(20, 0, 0), arm_r=(-30, 0, 62), unterarm_r=(-40, 0, 0), arm_l=(-30, 0, -62), unterarm_l=(-50, 0, 0), krallen=(0, 0, -30)), **wurzeln(4, 6))
    atmen(c, 24)
    c.welle("arm_r", "d", 2, 6, versatz=0.1).welle("arm_l", "d", 2, -6, versatz=0.1).welle("kopf", "d", 2, 6, versatz=0.4)

    # Der grosse Angriff dahinter: Die Bluete speit die Sporenbombe aus
    c = clip("speien", 44, marken={"los": 16})
    auf = stand(becken=(-8, 0, 0), rumpf=(-10, 0, 0), brust=(-16, 0, 0), kopf=(-8, 0, 0), kiefer=(20, 0, 0), arm_r=(-30, 0, 62), unterarm_r=(-40, 0, 0), arm_l=(-30, 0, -62), unterarm_l=(-50, 0, 0), krallen=(0, 0, -30))
    c.pose(0, **auf, **wurzeln(4, 6))
    c.pose(11, "aus", **stand(becken=(10, 0, 0), rumpf=(16, 0, 0), brust=dict(d=(20, 0, 0), s=(1.08, 1.0, 1.08)), kopf=(-30, 0, 0), kiefer=(4, 0, 0), arm_r=(-60, 0, 20), unterarm_r=(-60, 0, 0), arm_l=(-60, 0, -20), unterarm_l=(-70, 0, 0)), **wurzeln(8, 14))
    c.pose(16, "schnapp", **dict(auf, becken=(-14, 0, 0), rumpf=(-14, 0, 0), brust=dict(d=(-24, 0, 0), s=1.0), kiefer=(42, 0, 0), arm_r=(-20, 0, 86), arm_l=(-20, 0, -86)), **wurzeln(0, 0))
    c.pose(26, brust=dict(d=(-18, 0, 0), s=1.0)).pose(44, **STAND, **FEST)

    # Hinter Nahkampf und Buffen: Er reisst die Wurzeln aus dem Boden hoch
    c = clip("emporreissen", 50, marken={"los": 20})
    c.pose(0, **dict(steckt, becken=(20, -6, 0)), **wurzeln(8, 14))
    c.pose(13, "aus", **dict(steckt, becken=(26, 0, 0), rumpf=(26, 0, 0), brust=(30, 0, 0), arm_r=(-92, 0, 6), arm_l=(-92, 0, -6), unterarm_l=(-6, 0, 0)), **wurzeln(14, 26, 6))
    c.pose(20, "schnapp", **dict(hoch, arm_r=(-160, 0, 34), arm_l=(-160, 0, -34), krallen=(0, 0, -34)), **wurzeln(26, 34, -8))
    c.pose(32, brust=(-12, 0, 0)).pose(50, **STAND, **FEST)
    c.zittern("brust", 1.8, 3, 18, saat=41)

    # Abgebrochen: Es platzt vor ihm, er knickt ein und stuetzt sich auf die Faust
    c = clip("abbruch", 58)
    c.pose(0, **STAND, **FEST)
    c.pose(5, "schnapp", **stand(becken=(-16, 10, 0), rumpf=(-14, 0, 0), brust=(-24, 14, 0), kopf=(-20, -20, 0), kiefer=(40, 0, 0), arm_r=(-60, 0, 70), unterarm_r=(-30, 0, 0), arm_l=(-80, 0, -70), unterarm_l=(-30, 0, 0)), **wurzeln(10, 10, 8))
    c.pose(18, "aus", **stand(becken=(18, -8, 6), rumpf=(22, 0, 0), brust=(26, -10, 0), kopf=(6, 16, 0), kiefer=(24, 0, 0), arm_r=(-80, 0, 6), unterarm_r=(-10, 0, 0), arm_l=(-110, 0, 20), unterarm_l=(-90, 0, 30)), **wurzeln(-2, 2))
    c.pose(30, becken=(16, 8, -5), brust=(28, 8, 0), kopf=(8, -14, 0)).pose(42, becken=(16, 0, 0), brust=(24, 0, 0), kopf=(0, 0, 0)).pose(58, **STAND, **FEST)
    c.zittern("kopf", 2.8, 5, 38, saat=42)

    # Wurzelgriff (Aufgabe Buffen): die Krallenhand schliesst sich langsam
    c = clip("greifen", 40, True)
    c.pose(0, **stand(becken=(2, -8, 0), brust=(8, -12, 0), kopf=(-22, 12, 0), kiefer=(14, 0, 0), arm_l=(-104, 0, -6), unterarm_l=(-26, 0, 0), hand_l=(-70, 0, 0), krallen=(0, 0, -4), daumen=(0, 0, 0)), **FEST)
    atmen(c, 40)
    c.welle("krallen", "d", 2, 18, dauer=20, mitte=8).welle("daumen", "d", 2, 14, dauer=20, versatz=0.5, mitte=-6).welle("unterarm_l", "d", 0, 5, dauer=20, versatz=0.2)

    # Auftritt: erst greift eine Hand aus der Erde, dann der ganze Riese
    c = clip("auftritt", 80, marken={"hand": 8, "steht": 46, "bruellt": 54})
    greif = dict(hoch, arm_l=(-176, 0, -8), unterarm_l=(-4, 0, 0), arm_r=(-120, 0, 20), unterarm_r=(-60, 0, 0))
    c.pose(0, root=dict(p=(0, -150, 0)), **greif, **wurzeln(70, 10))
    c.pose(8, "aus", root=dict(p=(0, -92, 0)), **greif, **wurzeln(70, 10))
    c.pose(22, root=dict(p=(0, -94, 0)), **dict(greif, krallen=(0, 0, 26), hand_l=(50, 0, 0)), **wurzeln(70, 10))
    c.pose(36, "weich", root=dict(p=(0, -20, 0), d=(0, 0, 0)), **dict(hoch, brust=(16, 0, 0), kopf=(-20, 0, 0), arm_r=(-80, 0, 40), arm_l=(-80, 0, -40)), **wurzeln(50, 30, 8))
    c.pose(46, "aus", root=dict(p=(0, 0, 0)), **stand(becken=(16, 0, 0), brust=(26, 0, 0), kopf=(-30, 0, 0)), **wurzeln(4, 8))
    bruell = stand(becken=(-8, 0, 0), rumpf=(-10, 0, 0), brust=(-18, 0, 0), kopf=(-16, 0, 0), kiefer=(46, 0, 0), arm_r=(-60, 0, 74), unterarm_r=(-30, 0, 0), arm_l=(-60, 0, -74), unterarm_l=(-40, 0, 0), krallen=(0, 0, -36))
    c.pose(54, "schnapp", **bruell, **FEST).pose(70, **bruell).pose(80, **STAND, **FEST)
    c.zittern("kopf", 2.4, 54, 72).zittern("brust", 1.4, 54, 72, saat=3)

    # Phasenwechsel: kruemmt sich, dann reisst etwas in ihm auf
    c = clip("wechsel", 100, marken={"kruemmt": 16, "platzt": 58, "bruellt": 62})
    c.pose(0, **STAND, **FEST)
    krumm = stand(becken=(22, 0, 0), rumpf=(28, 0, 0), brust=(32, 0, 0), kopf=(-14, 0, 0), kiefer=(0, 0, 0), arm_r=(-80, 0, -10), unterarm_r=(-60, 0, -26), arm_l=(-80, 0, 10), unterarm_l=(-90, 0, 40))
    c.pose(16, "aus", **krumm, **wurzeln(8, 18)).pose(50, **dict(krumm, brust=(38, 0, 0), kopf=(0, 0, 0)), **wurzeln(14, 26, 6))
    c.pose(57, "ein", **dict(krumm, brust=(42, 0, 0), kopf=(6, 0, 0)), **wurzeln(16, 30, -6))
    c.pose(62, "schnapp", **bruell, **wurzeln(-2, -4)).pose(84, **bruell).pose(100, **STAND, **FEST)
    c.zittern("brust", 1.2, 18, 40, saat=5).zittern("brust", 2.8, 38, 58, saat=6).zittern("kopf", 2.4, 60, 86, saat=7)

    # Sterben: welkt, die Arme fallen, er sinkt in sich zusammen und kippt auf die Faust
    c = clip("sterben", 100, marken={"welkt": 20, "faellt": 66})
    c.pose(0, **STAND, **FEST)
    c.pose(12, "aus", **stand(becken=(-10, 8, -6), rumpf=(-10, 0, 0), brust=(-18, 12, 0), kopf=(10, 20, 0), kiefer=(40, 0, 0), arm_r=(-20, 0, 50), unterarm_r=(-30, 0, 0), arm_l=(-120, 0, -30), unterarm_l=(-30, 0, 0)), **wurzeln(12, 20, 8))
    c.pose(30, **stand(becken=(10, -10, 6), rumpf=(14, 0, 0), brust=(20, -10, 0), kopf=(4, -14, 0), kiefer=(20, 0, 0), arm_r=(-50, 0, 10), unterarm_r=(-20, 0, 0), arm_l=(-60, 0, -10), unterarm_l=(-70, 0, 20)), **wurzeln(0, 4))
    c.pose(52, **stand(becken=(18, 6, -4), rumpf=(24, 0, 0), brust=(30, 0, 0), kopf=(20, 10, 0), kiefer=(8, 0, 0), arm_r=(-76, 0, 6), unterarm_r=(-16, 0, 0), arm_l=(-40, 0, -8), unterarm_l=(-30, 0, 0)), **wurzeln(-3, -2))
    liegt = stand(becken=(34, 10, 8), rumpf=(36, 0, 0), brust=(36, 0, 4), kopf=(16, 24, 0), kiefer=(16, 0, 0), arm_r=(-110, 0, 40), unterarm_r=(-14, 0, 0), arm_l=(-120, 0, -50), unterarm_l=(-10, 0, 0))
    c.pose(66, "ein", root=dict(p=(0, -6, 0)), **liegt, **wurzeln(-6, -8)).pose(69, "aus", root=dict(p=(0, -4, 0)), becken=(31, 10, 8)).pose(72, root=dict(p=(0, -6, 0)), **liegt)
    c.pose(100, root=dict(p=(0, -26, 0)), **liegt, **wurzeln(-6, -8))

    # Eigener Regler: die Bluete. Winkel der Blaetter: 112 = Knospe zu, 10 = flach offen
    for name, w, atem in (("bluete_zu", 110, 1.5), ("bluete_halb", 74, 4), ("bluete_offen", 14, 5)):
        c = f.clip(name, 40, True, regler="bluete")
        c.pose(0, **{"bl%d" % i: (w, 0, 0) for i in range(BL)})
        for i in range(BL):
            c.welle("bl%d" % i, "d", 0, atem, dauer=40, versatz=i * 0.17)
    return f


def main():
    f = bewege(baue()).export({"urwuchs_" + n: d for n, d in P.items()})
    print(f.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        nichts = ("panzer_", "schwach_", "nah_")
        ohne = [n for n in f.folge if n.startswith(nichts)]
        ohne1 = ohne + [n for n in f.folge if n.startswith("p2_")]
        a = dict(px=3.6, breite=130, unten=-8, oben=132)
        ansichten(f, [P["p1"]], os.path.join(o, "urwuchs_stand.png"), ohne=ohne1, neben=("bluete_zu",), **a)
        ansichten(f, [P["p2"]], os.path.join(o, "urwuchs_stand2.png"), ohne=ohne, neben=("bluete_halb",), **a)
        ansichten(f, [P["p3"]], os.path.join(o, "urwuchs_stand3.png"), ohne=ohne, neben=("bluete_offen",), **a)
        if len(sys.argv) > 2:
            b = dict(px=1.05, breite=250, unten=-20, oben=170, ohne=ohne1, neben=("bluete_zu",))
            film(f, P["p1"], ["gehen", "hieb", "fegen", "wurzelbruch", "dornenwurf"], os.path.join(o, "urwuchs_film1.png"), yaw=50, pitch=6, **b)
            film(f, P["p1"], ["kapsel", "pollen", "sporenstoss", "rankenruf", "stoss"], os.path.join(o, "urwuchs_film2.png"), yaw=50, pitch=6, **b)
            film(f, P["p1"], ["graben", "auftauchen", "auftritt", "wechsel", "sterben"], os.path.join(o, "urwuchs_film3.png"), yaw=35, pitch=6, **b)
            film(f, P["p2"], ["anlauf", "stampfen", "peitsche", "knaeuel"], os.path.join(o, "urwuchs_film5.png"), bilder=12, yaw=50, pitch=6, **b)
            film(f, P["p3"], ["fruehling"], os.path.join(o, "urwuchs_film6.png"), bilder=14, yaw=50, pitch=6, **b)
            film(f, P["p1"], ["bluehen", "speien", "offen", "emporreissen", "abbruch"], os.path.join(o, "urwuchs_film7.png"), yaw=50, pitch=6, **b)
            film(f, P["p1"], ["panzer", "offen", "bluehen", "greifen"], os.path.join(o, "urwuchs_film4.png"), yaw=35, pitch=6, **b)


if __name__ == "__main__":
    main()
