"""Kreaturen der Kataklysmen, zwei je Kataklysmus: Modelle, Texturen, Animationen (Bauweise siehe figur.py).

    python kreaturen.py                alles schreiben
    python kreaturen.py <ordner>       dazu Filmstreifen zum Ansehen

Jede Figur hat "ruhe" und "gehen" und dazu die Angriffe, die kreatur/<Name>.java kennt. Die Marke "treffer" ist der Tick,
in dem der Server den Angriff wirken laesst.
"""
import os
import sys

from figur import Figur, Stoff, film, glatt

V = {}


def paar(f, bau):
    """bau(Endung, Vorzeichen) fuer die rechte (+x) und linke Seite."""
    for e, s in (("r", 1), ("l", -1)):
        bau(e, s)


def kasten(x, w, s):
    """Linke Ecke eines Quaders der Breite w, dessen innere Kante bei |x| liegt."""
    return x if s > 0 else -x - w


# ============================================================================================== Ewiger Winter

SCHNEE = Stoff("#dcebf2", unten="#a9c8da", flecken=0.22, kante=0.5)
EIS = Stoff("#7fb9d6", unten="#5790b8", flecken=0.25, kante=0.7, adern=("#d9f3fb", "#a5d6ea", 0.8, 0.0))
EISHELL = Stoff("#bfe6f3", unten="#7fbcd8", flecken=0.2, kante=0.8)
FROSTAUGE = glatt("#58e6ff", glut=1.0)
NACHTBLAU = glatt("#1c3350")


def frostling():
    """Kobold mit Zapfenhaube und viel zu grossen Haenden, immer einen Schneeball darin."""
    f = Figur("frostling", sicht=(2, 2), breite=64)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 4, 0))
    q("leib", (-3, 3, -2), (6, 6, 5), SCHNEE)
    q("leib", (-4, 6, -3), (8, 2, 7), EISHELL)
    k("kopf", "leib", (0, 9, 0))
    q("kopf", (-4, 8, -4), (8, 6, 7), SCHNEE)
    q("kopf", (-3, 10, -5), (2, 2, 1), FROSTAUGE)
    q("kopf", (1, 10, -5), (2, 2, 1), FROSTAUGE)
    q("kopf", (-2, 8, -5), (4, 1, 1), NACHTBLAU)
    k("haube", "kopf", (0, 14, 0))
    q("haube", (-3, 13, -3), (6, 3, 6), EIS)
    q("haube", (-2, 16, -1), (4, 3, 4), EIS)
    q("haube", (-1, 19, 1), (2, 3, 2), EISHELL)
    paar(f, lambda e, s: (k("ohr_" + e, "kopf", (4 * s, 11, 0), (0, 20 * s, 0)), q("ohr_" + e, (kasten(4, 4, s), 10, -1), (4, 3, 1), EISHELL)))
    paar(f, lambda e, s: (k("arm_" + e, "leib", (4 * s, 8, 0), (0, 0, 12 * s)), q("arm_" + e, (kasten(3, 2, s), 3, -1), (2, 5, 2), SCHNEE), q("arm_" + e, (kasten(3, 3, s), 1, -2), (3, 3, 4), EIS)))
    paar(f, lambda e, s: (k("bein_" + e, "root", (2 * s, 4, 0)), q("bein_" + e, (kasten(1, 2, s), 0, -1), (2, 4, 2), SCHNEE), q("bein_" + e, (kasten(1, 3, s), 0, -3), (3, 1, 4), EIS)))
    k("ball", "arm_r", (4, 1, -1))
    q("ball", (3, -2, -3), (4, 4, 4), Stoff("#f2f9fc", flecken=0.3, kante=0.4))
    c = f.clip("ruhe", 40, True)
    c.pose(0, arm_r=(-25, 0, 0)).welle("leib", "d", 2, 4).welle("kopf", "d", 1, 14, versatz=0.2).welle("ohr_r", "d", 2, 12, dauer=20).welle("ohr_l", "d", 2, -12, dauer=20)
    c.welle("root", "p", 1, 0.3, dauer=20, mitte=0.3)
    c = f.clip("gehen", 10, True)
    c.pose(0, leib=(12, 0, 0), arm_r=(-40, 0, 0)).welle("bein_r", "d", 0, 50).welle("bein_l", "d", 0, 50, versatz=0.5).welle("root", "p", 1, 1.2, dauer=5, mitte=1.2)
    c.welle("leib", "d", 2, 8, versatz=0.25).welle("arm_l", "d", 0, 45).welle("ohr_r", "d", 2, 20, dauer=5).welle("ohr_l", "d", 2, -20, dauer=5).welle("haube", "d", 0, 8, dauer=5)
    c = f.clip("wurf", 18, marken={"treffer": 10})
    c.pose(0, arm_r=(-25, 0, 0), ball=dict(s=1)).pose(7, "aus", leib=(-14, 22, 0), arm_r=(-215, 0, 10), arm_l=(-60, 0, 0), kopf=(6, -18, 0), root=dict(p=(0, 0, 1)))
    c.pose(10, "ein", leib=(26, -24, 0), arm_r=(-70, 0, 0), arm_l=(30, 0, 0), kopf=(-14, 20, 0), root=dict(p=(0, 0, -2)), ball=dict(s=1)).pose(11, "sprung", ball=dict(s=0.01))
    c.pose(16, "weich", ball=dict(s=0.01)).ruhe(18, nur=("leib", "arm_l", "kopf", "root", "ball")).pose(18, arm_r=(-25, 0, 0))
    return f


def eiskoloss():
    """Wandelnder Gletscher: breite Schultern aus Eisbloecken, kleiner Kopf, Faeuste bis zum Boden."""
    f = Figur("eiskoloss", sicht=(4, 4), breite=256)
    k, q = f.k, f.q
    k("root")
    k("becken", "root", (0, 13, 0))
    q("becken", (-7, 11, -5), (14, 6, 10), EIS)
    k("rumpf", "becken", (0, 16, 0))
    q("rumpf", (-9, 16, -6), (18, 8, 12), EIS)
    q("rumpf", (-12, 23, -8), (24, 11, 15), EIS)
    q("rumpf", (-13, 33, -8), (26, 3, 15), SCHNEE)
    q("rumpf", (-3, 25, -9), (6, 6, 2), glatt("#8ff0ff", glut=0.9))
    q("rumpf", (-4, 24, -9), (8, 8, 1), EISHELL)
    k("kopf", "rumpf", (0, 32, -7))
    q("kopf", (-4, 29, -14), (8, 8, 8), EISHELL)
    q("kopf", (-5, 35, -15), (10, 3, 9), SCHNEE)
    q("kopf", (-3, 32, -15), (2, 2, 1), FROSTAUGE)
    q("kopf", (1, 32, -15), (2, 2, 1), FROSTAUGE)
    q("kopf", (-3, 26, -13), (2, 3, 2), EISHELL)
    q("kopf", (0, 25, -13), (2, 4, 2), EISHELL)
    for i, (x, y, z, h, d) in enumerate(((-9, 35, 1, 9, (-16, 0, 18)), (-2, 35, 3, 12, (-24, 0, -4)), (6, 35, 1, 8, (-14, 0, -20)))):
        q("rumpf", (x, y, z), (4, h, 4), EISHELL, dreh=d, um=(x + 2, y, z + 2))

    def arm(e, s):
        k("arm_" + e, "rumpf", (13 * s, 31, 0), (0, 0, 6 * s))
        q("arm_" + e, (kasten(11, 8, s), 25, -5), (8, 10, 10), EIS)
        q("arm_" + e, (kasten(12, 6, s), 16, -3), (6, 10, 6), EIS)
        k("faust_" + e, "arm_" + e, (15 * s, 17, 0))
        q("faust_" + e, (kasten(11, 9, s), 3, -5), (9, 14, 10), EIS)
        q("faust_" + e, (kasten(10, 11, s), 9, -6), (11, 3, 12), SCHNEE)
        q("faust_" + e, (kasten(18, 5, s), 11, -2), (5, 3, 3), EISHELL, dreh=(0, 0, 30 * s))
    paar(f, arm)

    def bein(e, s):
        k("bein_" + e, "root", (5 * s, 12, 0))
        q("bein_" + e, (kasten(2, 7, s), 3, -4), (7, 10, 8), EIS)
        q("bein_" + e, (kasten(1, 9, s), 0, -6), (9, 4, 11), SCHNEE)
    paar(f, bein)
    c = f.clip("ruhe", 60, True)
    c.welle("rumpf", "d", 0, 2, mitte=4).welle("rumpf", "p", 1, 0.5).welle("kopf", "d", 1, 10, versatz=0.2).welle("arm_r", "d", 2, 2, mitte=2).welle("arm_l", "d", 2, 2, mitte=-2, versatz=0.5)
    c = f.clip("gehen", 32, True)
    c.pose(0, rumpf=(10, 0, 0), faust_r=(-14, 0, 0), faust_l=(-14, 0, 0)).welle("bein_r", "d", 0, 26).welle("bein_l", "d", 0, 26, versatz=0.5).welle("arm_r", "d", 0, 24, versatz=0.5).welle("arm_l", "d", 0, 24)
    c.welle("rumpf", "d", 2, 5, versatz=0.25).welle("rumpf", "d", 1, 7).welle("root", "p", 1, 0.9, dauer=16, mitte=0.9).welle("kopf", "d", 2, -4, versatz=0.25)
    c = f.clip("schlag", 40, marken={"treffer": 20})
    c.pose(15, "aus", rumpf=(-24, 0, 0), arm_r=(-172, 0, 12), arm_l=(-172, 0, -12), faust_r=(-24, 0, 0), faust_l=(-24, 0, 0), kopf=(-10, 0, 0), root=dict(p=(0, 0, 2)))
    c.pose(20, "ein", rumpf=(46, 0, 0), arm_r=(-62, 0, -6), arm_l=(-62, 0, 6), faust_r=(-4, 0, 0), faust_l=(-4, 0, 0), kopf=(-30, 0, 0), root=dict(p=(0, -2, -4)))
    c.halten(28).ruhe(40)
    return f


# ============================================================================================== Aschesommer

SCHLACKE = Stoff("#3d3438", unten="#2a2226", flecken=0.3, kante=0.7, adern=("#ff8f2a", "#a83a12", 1.1, 0.9))
SCHLACKE_K = Stoff("#4a3f43", unten="#2f272b", flecken=0.25, kante=0.6)
GLUT = Stoff("#ff9a35", unten="#d9541a", flecken=0.4, kante=0.3, glut=0.95, skala=3)
GLUTAUGE = glatt("#ffe08a", glut=1.0)


def schlackenkrabbler():
    """Flacher Krebs unter einem Panzer aus Schlackeplatten. Zerspringt der Panzer, liegt die Glut offen."""
    f = Figur("schlackenkrabbler", sicht=(3, 2), breite=128)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 5, 0))
    q("leib", (-6, 4, -7), (12, 4, 14), SCHLACKE_K)
    q("leib", (-5, 7, -6), (10, 2, 12), GLUT)
    q("leib", (-4, 5, -9), (8, 3, 2), SCHLACKE_K)
    q("leib", (-3, 6, -10), (2, 2, 1), GLUTAUGE)
    q("leib", (1, 6, -10), (2, 2, 1), GLUTAUGE)
    k("panzer", "leib", (0, 8, 0))
    k("platte_v", "panzer", (0, 8, -7))
    q("platte_v", (-7, 7, -8), (14, 3, 6), SCHLACKE)
    k("platte_m", "panzer", (0, 8, 0))
    q("platte_m", (-8, 8, -3), (16, 4, 6), SCHLACKE)
    q("platte_m", (-3, 12, -2), (6, 1, 4), SCHLACKE_K)
    k("platte_h", "panzer", (0, 8, 7))
    q("platte_h", (-7, 7, 2), (14, 4, 6), SCHLACKE)

    def zange(e, s):
        k("zange_" + e, "leib", (6 * s, 6, -6), (0, -18 * s, 0))
        q("zange_" + e, (kasten(5, 3, s), 5, -12), (3, 3, 7), SCHLACKE_K)
        q("zange_" + e, (kasten(4, 5, s), 4, -18), (5, 5, 6), SCHLACKE)
        k("finger_" + e, "zange_" + e, (5 * s, 6, -18))
        q("finger_" + e, (kasten(4, 2, s), 5, -23), (2, 2, 5), SCHLACKE_K)
        q("zange_" + e, (kasten(7, 2, s), 5, -23), (2, 2, 5), SCHLACKE_K)
    paar(f, zange)
    for i, z in enumerate((-5, 0, 5)):
        def bein(e, s, i=i, z=z):
            n = "bein%d_%s" % (i, e)
            k(n, "root", (6 * s, 5, z), (0, (i - 1) * -22 * s, 0))
            q(n, (kasten(6, 6, s), 5, z - 1), (6, 2, 2), SCHLACKE_K, dreh=(0, 0, 14 * s), um=(6 * s, 6, z))
            q(n, (kasten(11, 2, s), 0, z - 1), (2, 7, 2), SCHLACKE_K)
        paar(f, bein)
    H = {}
    c = f.clip("ruhe", 40, True)
    c.welle("leib", "p", 1, 0.4, mitte=-0.4).welle("zange_r", "d", 1, 6).welle("zange_l", "d", 1, 6, versatz=0.5).welle("finger_r", "d", 1, 9, dauer=20, mitte=-6).welle("finger_l", "d", 1, 9, dauer=20, mitte=6, versatz=0.3)
    c = f.clip("gehen", 8, True)
    for i in range(3):
        for e, s in (("r", 1), ("l", -1)):
            v = 0.5 * ((i + (s < 0)) % 2)
            c.welle("bein%d_%s" % (i, e), "d", 1, 24, versatz=v).welle("bein%d_%s" % (i, e), "d", 2, 12, versatz=v + 0.25, mitte=6 * s)
    c.welle("leib", "p", 1, 0.5, dauer=4).welle("leib", "d", 2, 4).welle("zange_r", "d", 1, 5).welle("zange_l", "d", 1, 5)
    c = f.clip("biss", 16, marken={"treffer": 8})
    c.pose(5, "aus", leib=dict(d=(-12, 0, 0), p=(0, 1, 3)), zange_r=(-20, 42, 0), zange_l=(-20, -42, 0), finger_r=(0, -34, 0), finger_l=(0, 34, 0))
    c.pose(8, "ein", leib=dict(d=(8, 0, 0), p=(0, 0, -5)), zange_r=(6, -26, 0), zange_l=(6, 26, 0), finger_r=(0, 10, 0), finger_l=(0, -10, 0)).ruhe(16)
    c = f.clip("platzt", 20, marken={"treffer": 6})
    c.pose(5, "aus", panzer=dict(s=0.94), leib=dict(d=(0, 0, 0), p=(0, -2, 0))).zittern("leib", 3, 0, 6)
    c.pose(9, "aus", panzer=dict(s=1), leib=dict(p=(0, 1, 0)), platte_v=dict(d=(-50, 0, 0), p=(0, 9, -7)), platte_m=dict(d=(0, 0, 40), p=(5, 14, 0)), platte_h=dict(d=(55, 0, 0), p=(-2, 9, 8)))
    c.pose(16, "ein", platte_v=dict(d=(-160, 0, 0), p=(0, -7, -14), s=0.01), platte_m=dict(d=(0, 0, 170), p=(13, -7, 0), s=0.01), platte_h=dict(d=(170, 0, 0), p=(-3, -7, 15), s=0.01)).ruhe(20, nur=("leib",))
    return f


ASCHE = Stoff("#6b6467", unten="#8f8789", flecken=0.35, kante=0.4)
ASCHE_D = Stoff("#3f393d", unten="#5b5356", flecken=0.3, kante=0.4)


def fetzen(s):
    """Unterkante eines Umhangs ausgefranst."""
    if s.name in ("oben", "unten"):
        return
    for x in range(s.w):
        n = (x * 7 + s.saat) % 4
        s.weg(x, s.h - n, x, s.h - 1)
        if n < s.h:
            s.setze(x, s.h - n - 1, "#ff8a2c", 0.8)


def aschengeist():
    """Verbrannter Umhang ohne Beine, darunter glimmt es. Zieht im Sturzflug durch seine Opfer."""
    f = Figur("aschengeist", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 16, 0))
    q("leib", (-5, 14, -3), (10, 11, 6), ASCHE)
    q("leib", (-3, 16, -2), (6, 7, 4), GLUT, auf=0.0)
    q("leib", (-6, 22, -4), (12, 4, 8), ASCHE_D)
    k("kopf", "leib", (0, 26, 0))
    q("kopf", (-4, 25, -4), (8, 8, 8), ASCHE_D)
    q("kopf", (-3, 26, -5), (6, 5, 1), glatt("#1b1517"))
    q("kopf", (-3, 29, -6), (2, 1, 1), GLUTAUGE)
    q("kopf", (1, 29, -6), (2, 1, 1), GLUTAUGE)
    q("kopf", (-1, 26, -6), (2, 2, 1), glatt("#e0641c", glut=0.8))
    q("kopf", (-3, 32, 1), (6, 3, 5), ASCHE_D, dreh=(-24, 0, 0))
    for n, z, w in (("schleier_v", -3, 9), ("schleier_h", 2, 10)):
        k(n, "leib", (0, 15, z + 0.5))
        q(n, (-w // 2, 3, z), (w, 12, 2), ASCHE.mit(deko=fetzen))
    paar(f, lambda e, s: (k("schleier_" + e, "leib", (5 * s, 15, 0)), q("schleier_" + e, (kasten(4, 2, s), 5, -3), (2, 10, 6), ASCHE.mit(deko=fetzen))))

    def arm(e, s):
        k("arm_" + e, "leib", (6 * s, 24, 0), (-20, 0, 14 * s))
        q("arm_" + e, (kasten(5, 4, s), 13, -2), (4, 12, 4), ASCHE.mit(deko=fetzen))
        q("arm_" + e, (kasten(6, 2, s), 9, -1), (2, 6, 2), GLUT)
        q("arm_" + e, (kasten(5, 1, s), 7, -2), (1, 4, 1), ASCHE_D)
        q("arm_" + e, (kasten(8, 1, s), 7, -2), (1, 4, 1), ASCHE_D)
    paar(f, arm)
    for n, l in (("schleier_v", 11), ("schleier_h", 11), ("schleier_r", 9), ("schleier_l", 9)):
        f.feder(n, laenge=l, steif=0.08, wind=1.2, hoechstens=60)
    c = f.clip("ruhe", 50, True)
    c.welle("root", "p", 1, 1.6, mitte=2).welle("leib", "d", 0, 3).welle("kopf", "d", 1, 9, versatz=0.2).welle("arm_r", "d", 0, 8).welle("arm_l", "d", 0, 8, versatz=0.4)
    c = f.clip("gehen", 24, True)
    c.pose(0, leib=(20, 0, 0), kopf=(-14, 0, 0), arm_r=(24, 0, 0), arm_l=(24, 0, 0)).welle("root", "p", 1, 1.4, mitte=2).welle("arm_r", "d", 0, 9).welle("arm_l", "d", 0, 9, versatz=0.5).welle("leib", "d", 2, 4)
    c.weltweg = lambda t: (0, 0, -1.4 * t)
    c = f.clip("sturz", 34, marken={"treffer": 14, "ende": 24})
    c.pose(12, "aus", leib=(-32, 0, 0), kopf=(20, 0, 0), arm_r=(-120, 0, 40), arm_l=(-120, 0, -40), root=dict(p=(0, 6, 4))).zittern("leib", 1.6, 4, 14)
    c.pose(15, "ein", leib=(64, 0, 0), kopf=(-50, 0, 0), arm_r=(-110, 0, -4), arm_l=(-110, 0, 4), root=dict(p=(0, -2, -4))).halten(24).ruhe(34)
    return f


# ============================================================================================== Sturmfront

WOLKE = Stoff("#c9d6de", unten="#7f97a8", flecken=0.3, kante=0.5)
WOLKE_D = Stoff("#6f8798", unten="#4d6475", flecken=0.3, kante=0.5)
BLITZ = glatt("#dff3ff", glut=1.0)
KUPFER = Stoff("#5f9d90", unten="#437a72", flecken=0.35, kante=0.7, adern=("#c98a5a", "#9a6340", 0.8, 0.0))


def boeenwicht():
    """Dicke Backen auf einem Windwirbel: holt Luft und blaest alles fort."""
    f = Figur("boeenwicht", sicht=(2, 2), breite=128)
    k, q = f.k, f.q
    k("root")
    k("kopf", "root", (0, 12, 0))
    q("kopf", (-5, 10, -5), (10, 9, 10), WOLKE)
    q("kopf", (-4, 18, -4), (8, 3, 8), WOLKE)
    q("kopf", (-4, 14, -6), (2, 3, 1), BLITZ)
    q("kopf", (2, 14, -6), (2, 3, 1), BLITZ)
    q("kopf", (-5, 17, -6), (4, 1, 1), WOLKE_D)
    q("kopf", (1, 17, -6), (4, 1, 1), WOLKE_D)
    q("kopf", (-1, 11, -6), (2, 2, 1), glatt("#2c3c4c"))
    k("locke", "kopf", (0, 20, 0))
    q("locke", (-1, 20, -2), (3, 4, 4), WOLKE)
    q("locke", (0, 23, 0), (3, 3, 4), WOLKE)
    paar(f, lambda e, s: (k("backe_" + e, "kopf", (4 * s, 12, -3)), q("backe_" + e, (kasten(3, 4, s), 10, -6), (4, 4, 5), Stoff("#e6d3d8", unten="#b9b2c0", flecken=0.2, kante=0.4))))
    for i, (y, b) in enumerate(((7, 9), (4, 6), (1, 4))):
        k("wirbel%d" % i, "root", (0, y + 1, 0), (0, i * 30, 0))
        q("wirbel%d" % i, (-b / 2, y, -b / 2), (b, 2, b), WOLKE if i % 2 else WOLKE_D)
        q("wirbel%d" % i, (b / 2 - 1, y, -1), (3, 2, 3), WOLKE)
        q("wirbel%d" % i, (-b / 2 - 2, y, -2), (3, 2, 3), WOLKE)
    paar(f, lambda e, s: (k("hand_" + e, "root", (9 * s, 11, -1)), q("hand_" + e, (kasten(7, 4, s), 9, -3), (4, 4, 4), WOLKE), q("hand_" + e, (kasten(6, 2, s), 11, -4), (2, 2, 2), WOLKE)))

    def dreh(c, runden):
        for i in range(3):
            c.kreisel("wirbel%d" % i, 0, c.ticks, 360 * runden * (1 if i % 2 else -1), anlauf=0.0001)
    c = f.clip("ruhe", 40, True)
    dreh(c, 3)
    c.welle("root", "p", 1, 1.0, mitte=1).welle("kopf", "d", 2, 4).welle("locke", "d", 0, 14, dauer=20).welle("hand_r", "p", 1, 1.2, versatz=0.2).welle("hand_l", "p", 1, 1.2, versatz=0.7)
    c = f.clip("gehen", 20, True)
    dreh(c, 3)
    c.pose(0, kopf=(14, 0, 0), hand_r=dict(p=(0, 0, 4)), hand_l=dict(p=(0, 0, 4))).welle("root", "p", 1, 0.8, mitte=1).welle("kopf", "d", 2, 6).welle("locke", "d", 0, 16, mitte=20, dauer=10).welle("wirbel2", "p", 0, 1.5)
    c = f.clip("boee", 32, marken={"treffer": 17})
    dreh(c, 4)
    c.pose(14, "aus", kopf=dict(d=(-22, 0, 0), s=1.18), backe_r=dict(s=1.5, p=(1.5, 0, 0)), backe_l=dict(s=1.5, p=(-1.5, 0, 0)), hand_r=dict(p=(3, 5, 3)), hand_l=dict(p=(-3, 5, 3)))
    c.pose(17, "ein", kopf=dict(d=(20, 0, 0), s=0.92), backe_r=dict(s=0.8, p=(0, 0, 0)), backe_l=dict(s=0.8, p=(0, 0, 0)), hand_r=dict(p=(2, 0, -6)), hand_l=dict(p=(-2, 0, -6))).halten(23, "kopf", "backe_r", "backe_l", "hand_r", "hand_l").ruhe(32)
    return f


FELL = Stoff("#59707f", unten="#3f5361", flecken=0.4, kante=0.5, skala=4)
FELL_H = Stoff("#8fa6b2", unten="#5f7887", flecken=0.4, kante=0.4, skala=3)


def donnerwidder():
    """Schwerer Widder, das Vlies eine Gewitterwolke, die Hoerner aus angelaufenem Kupfer."""
    f = Figur("donnerwidder", sicht=(3, 3), breite=256)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 14, 0))
    q("leib", (-7, 9, -9), (14, 12, 20), FELL)
    q("leib", (-9, 12, -10), (18, 9, 12), FELL_H)
    q("leib", (-8, 13, 3), (16, 8, 9), FELL_H)
    q("leib", (-6, 20, -8), (12, 4, 9), FELL_H)
    q("leib", (-5, 20, 2), (10, 3, 8), FELL_H)
    for x, y, z in ((-9, 16, -4), (8, 15, 5), (3, 23, -5), (-4, 22, 5)):
        q("leib", (x, y, z), (2, 2, 2), BLITZ)
    k("schwanz", "leib", (0, 18, 12))
    q("schwanz", (-2, 14, 11), (4, 5, 3), FELL_H)
    k("hals", "leib", (0, 17, -9))
    q("hals", (-4, 13, -13), (8, 9, 6), FELL)
    k("kopf", "hals", (0, 19, -12))
    q("kopf", (-4, 13, -19), (8, 9, 8), Stoff("#3c4b57", unten="#2c3843", flecken=0.2, kante=0.5))
    q("kopf", (-3, 12, -23), (6, 6, 5), Stoff("#4d5f6c", unten="#36434e", flecken=0.2, kante=0.5))
    q("kopf", (-2, 13, -24), (1, 1, 1), glatt("#1b242c"))
    q("kopf", (1, 13, -24), (1, 1, 1), glatt("#1b242c"))
    q("kopf", (-5, 18, -18), (1, 2, 2), BLITZ)
    q("kopf", (4, 18, -18), (1, 2, 2), BLITZ)

    def horn(e, s):
        k("horn_" + e, "kopf", (4 * s, 21, -14))
        q("horn_" + e, (kasten(1, 4, s), 21, -17), (4, 3, 4), KUPFER)
        q("horn_" + e, (kasten(4, 4, s), 20, -15), (4, 4, 5), KUPFER)
        q("horn_" + e, (kasten(6, 3, s), 14, -11), (3, 8, 4), KUPFER)
        q("horn_" + e, (kasten(6, 3, s), 12, -15), (3, 3, 5), KUPFER)
        q("horn_" + e, (kasten(6, 2, s), 13, -18), (2, 4, 3), KUPFER)
        q("horn_" + e, (kasten(6, 2, s), 16, -16), (2, 2, 2), BLITZ)
    paar(f, horn)
    HUF = Stoff("#3c4b57", unten="#20282f", flecken=0.2, kante=0.4)
    for n, x, z in (("vr", 4, -6), ("vl", -4, -6), ("hr", 4, 8), ("hl", -4, 8)):
        k("bein_" + n, "root", (x, 10, z))
        q("bein_" + n, (x - 2, 0, z - 2), (4, 11, 4), HUF)
        q("bein_" + n, (x - 3, 7, z - 3), (6, 4, 6), FELL)
    c = f.clip("ruhe", 60, True)
    c.welle("leib", "p", 1, 0.3).welle("hals", "d", 0, 4, versatz=0.1).welle("kopf", "d", 1, 9, versatz=0.3).welle("schwanz", "d", 1, 16, dauer=15)

    def lauf(c, weit, galopp):
        for n, v in (("vr", 0), ("vl", 0.12 if galopp else 0.5), ("hr", 0.5), ("hl", 0.62 if galopp else 0.0)):
            c.welle("bein_" + n, "d", 0, weit, versatz=v)
    c = f.clip("gehen", 20, True)
    lauf(c, 28, False)
    c.welle("leib", "p", 1, 0.5, dauer=10, mitte=0.5).welle("hals", "d", 0, 5, dauer=10).welle("leib", "d", 2, 2)
    c = f.clip("scharrt", 24)
    c.pose(4, "aus", hals=(24, 0, 0), kopf=(20, 0, 0), leib=dict(d=(5, 0, 0), p=(0, -1, 2)))
    for t in (4, 12):
        c.pose(t, bein_vr=(0, 0, 0)).pose(t + 3, "aus", bein_vr=(-46, 0, 0)).pose(t + 7, "ein", bein_vr=(34, 0, 0))
    c.pose(24, hals=(30, 0, 0), kopf=(26, 0, 0), leib=dict(d=(6, 0, 0), p=(0, -1.5, 3)), bein_vr=(0, 0, 0))
    c = f.clip("anlauf", 8, True)
    lauf(c, 52, True)
    c.pose(0, hals=(34, 0, 0), kopf=(24, 0, 0)).welle("leib", "d", 0, 7).welle("leib", "p", 1, 1.6, mitte=1.6, versatz=0.2)
    c = f.clip("stoss", 14, marken={"treffer": 5})
    c.pose(3, "aus", hals=(-22, 0, 0), kopf=(10, 0, 0), leib=dict(p=(0, 0, 3))).pose(5, "ein", hals=(40, 0, 0), kopf=(16, 0, 0), leib=dict(p=(0, 0, -4))).ruhe(14)
    c = f.clip("benommen", 40, True)
    c.pose(0, leib=dict(d=(6, 0, 0), p=(0, -3, 0)), hals=(16, 0, 0), bein_vr=(-26, 0, 0), bein_vl=(-26, 0, 0), bein_hr=(20, 0, 0), bein_hl=(20, 0, 0)).welle("kopf", "d", 2, 18, dauer=20).welle("kopf", "d", 0, 9, dauer=20, versatz=0.25).welle("leib", "d", 2, 3)
    return f


# ============================================================================================== Wucherung

LAUB = Stoff("#5f8f3a", unten="#3f6a2c", flecken=0.45, kante=0.4, skala=3)
LAUB_H = Stoff("#86b04a", unten="#5f8a34", flecken=0.4, kante=0.4, skala=3)
WURZEL = Stoff("#8d6742", unten="#6a4a2e", flecken=0.25, kante=0.5)
DORN = Stoff("#c9b48a", flecken=0.2, kante=0.4)
BLUETE = Stoff("#ee6f9d", unten="#c84a7c", flecken=0.2, kante=0.6)
RACHEN = glatt("#7c1f3e")
POLLEN = Stoff("#ffe27a", unten="#f2b84a", flecken=0.3, kante=0.4, glut=0.7)


def dornenlauerer():
    """Sieht aus wie ein Bluetenstrauch, bis man daneben steht: dann klappt er auf und springt."""
    f = Figur("dornenlauerer", sicht=(3, 2), breite=128)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 4, 1))
    q("leib", (-6, 3, -5), (12, 5, 11), LAUB)
    q("leib", (-5, 4, -6), (10, 3, 1), RACHEN)
    for x in (-5, -2, 1, 4):
        q("leib", (x, 7, -6), (1, 2, 1), DORN)
    k("deckel", "leib", (0, 8, 5))
    q("deckel", (-6, 8, -5), (12, 5, 11), LAUB)
    q("deckel", (-5, 12, -3), (9, 4, 8), LAUB_H)
    q("deckel", (-5, 7, -5), (10, 1, 9), RACHEN)
    for x in (-4, -1, 2):
        q("deckel", (x, 5, -6), (1, 3, 1), DORN)
    q("deckel", (-4, 9, -6), (2, 2, 1), glatt("#ffe27a", glut=1.0))
    q("deckel", (2, 9, -6), (2, 2, 1), glatt("#ffe27a", glut=1.0))
    k("blume1", "deckel", (-3, 16, 1))
    q("blume1", (-5, 15, -1), (4, 2, 4), BLUETE)
    q("blume1", (-4, 17, 0), (2, 1, 2), POLLEN)
    k("blume2", "deckel", (3, 13, 3))
    q("blume2", (3, 13, 1), (4, 2, 4), BLUETE)
    q("blume2", (4, 15, 2), (2, 1, 2), POLLEN)
    k("maske", "leib", (0, 3, -6))
    q("maske", (-6, 3, -8), (12, 10, 2), LAUB)
    q("maske", (-4, 6, -9), (3, 3, 1), BLUETE)
    q("maske", (2, 9, -9), (3, 3, 1), BLUETE)
    q("maske", (-3, 7, -10), (1, 1, 1), POLLEN)
    q("maske", (3, 10, -10), (1, 1, 1), POLLEN)
    for n, x, z in (("vr", 5, -3), ("vl", -5, -3), ("hr", 5, 5), ("hl", -5, 5)):
        s = 1 if x > 0 else -1
        k("bein_" + n, "root", (x, 5, z))
        q("bein_" + n, (x - 1 if s > 0 else x - 2, 0, z - 1), (3, 6, 3), WURZEL)
        q("bein_" + n, (x if s > 0 else x - 3, 0, z - 2), (3, 2, 4), WURZEL)
    OFFEN = dict(maske=dict(p=(0, -4, 2), s=0.01))
    BUSCH = dict(maske=dict(s=1), leib=dict(p=(0, -3, 0)), deckel=(2, 0, 0), bein_vr=dict(p=(-3, -5, 0)), bein_vl=dict(p=(3, -5, 0)), bein_hr=dict(p=(-3, -5, 0)), bein_hl=dict(p=(3, -5, 0)))
    c = f.clip("busch", 60, True)
    c.pose(0, **BUSCH).welle("blume1", "d", 2, 5).welle("blume2", "d", 2, 5, versatz=0.4)
    c = f.clip("ruhe", 30, True)
    c.pose(0, **OFFEN).welle("leib", "p", 1, 0.5, mitte=0.5).welle("deckel", "d", 0, 5, mitte=-7).welle("blume1", "d", 2, 9).welle("blume2", "d", 2, 9, versatz=0.4)
    c = f.clip("gehen", 10, True)
    for n, v in (("vr", 0), ("hl", 0), ("vl", 0.5), ("hr", 0.5)):
        c.welle("bein_" + n, "d", 0, 40, versatz=v)
    c.pose(0, **OFFEN).welle("leib", "p", 1, 1.0, dauer=5, mitte=1).welle("leib", "d", 2, 6).welle("deckel", "d", 0, 9, dauer=5, mitte=-12).welle("blume1", "d", 0, 12, dauer=5).welle("blume2", "d", 0, 12, dauer=5)
    c = f.clip("sprung", 22, marken={"treffer": 7, "biss": 13})
    c.pose(0, **OFFEN)
    c.pose(5, "aus", leib=dict(d=(-6, 0, 0), p=(0, -3, 2)), deckel=(-16, 0, 0), bein_vr=(30, 0, 0), bein_vl=(30, 0, 0), bein_hr=(-30, 0, 0), bein_hl=(-30, 0, 0))
    c.pose(8, "aus", leib=dict(d=(-26, 0, 0), p=(0, 2, 0)), deckel=(-78, 0, 0), bein_vr=(-70, 0, 0), bein_vl=(-70, 0, 0), bein_hr=(50, 0, 0), bein_hl=(50, 0, 0))
    c.pose(13, "ein", leib=dict(d=(14, 0, 0), p=(0, 0, -2)), deckel=(6, 0, 0), bein_vr=(-20, 0, 0), bein_vl=(-20, 0, 0), bein_hr=(20, 0, 0), bein_hl=(20, 0, 0)).ruhe(22).pose(22, **OFFEN)
    return f


def sporenspeier():
    """Bauchige Pflanze auf Wurzelfuessen: Der Sack blaeht sich, dann spuckt der Bluetenkelch."""
    f = Figur("sporenspeier", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    for i, (x, z) in enumerate(((5, -4), (-5, -4), (5, 4), (-5, 4))):
        s = 1 if x > 0 else -1
        k("fuss%d" % i, "root", (x, 4, z))
        q("fuss%d" % i, (x - 1, 0, z - 2), (3, 5, 4), WURZEL)
        q("fuss%d" % i, (x if s > 0 else x - 3, 0, z - 1), (4, 2, 3), WURZEL)
    k("sack", "root", (0, 4, 0))
    q("sack", (-6, 3, -6), (12, 10, 12), Stoff("#a9b84a", unten="#6f8a34", flecken=0.35, kante=0.4))
    q("sack", (-5, 5, -7), (10, 6, 14), Stoff("#d8c95a", unten="#a9a03e", flecken=0.4, kante=0.3, glut=0.35))
    q("sack", (-7, 12, -7), (14, 2, 14), LAUB)
    k("hals", "sack", (0, 13, 0))
    q("hals", (-2, 13, -2), (4, 7, 4), LAUB_H)
    k("kelch", "hals", (0, 20, 0), (30, 0, 0))
    q("kelch", (-3, 19, -3), (6, 4, 6), LAUB)
    q("kelch", (-4, 22, -4), (8, 4, 8), BLUETE)
    q("kelch", (-2, 25, -2), (4, 2, 4), RACHEN)
    for n, x, z, d in (("v", 0, -4, (38, 0, 0)), ("h", 0, 4, (-38, 0, 0)), ("r", 4, 0, (0, 0, -38)), ("l", -4, 0, (0, 0, 38))):
        k("blatt_" + n, "kelch", (x, 26, z), d)
        q("blatt_" + n, (x - 3 if x == 0 else (x - 1), 26, z - 1 if x == 0 else -3), (6, 6, 1) if x == 0 else (1, 6, 6), BLUETE)
    paar(f, lambda e, s: (k("ranke_" + e, "sack", (6 * s, 12, 0), (0, 0, 40 * s)), q("ranke_" + e, (kasten(5, 2, s), 4, -1), (2, 8, 2), LAUB_H), q("ranke_" + e, (kasten(4, 5, s), 3, 0), (5, 3, 1), LAUB)))
    c = f.clip("ruhe", 40, True)
    c.welle("sack", "s", 0, 0.03).welle("sack", "s", 2, 0.03).welle("sack", "s", 1, -0.03).welle("hals", "d", 2, 6).welle("kelch", "d", 0, 6, versatz=0.2)
    for n, a, s in (("v", 0, 1), ("h", 0, -1), ("r", 2, -1), ("l", 2, 1)):
        c.welle("blatt_" + n, "d", a, 6, mitte=6 * s, versatz=0.1)
    c.welle("ranke_r", "d", 2, 8).welle("ranke_l", "d", 2, 8, versatz=0.5)
    c = f.clip("gehen", 24, True)
    for i, v in enumerate((0, 0.5, 0.5, 0)):
        c.welle("fuss%d" % i, "d", 0, 30, versatz=v)
    c.welle("sack", "d", 2, 6).welle("sack", "p", 1, 0.7, dauer=12, mitte=0.7).welle("hals", "d", 2, -9).welle("kelch", "d", 0, 8, dauer=12).welle("ranke_r", "d", 2, 14, dauer=12).welle("ranke_l", "d", 2, 14, dauer=12)
    c = f.clip("speien", 36, marken={"treffer": 20})
    c.pose(16, "weich", sack=dict(s=(1.22, 1.1, 1.22)), hals=(-24, 0, 0), kelch=(-34, 0, 0), blatt_v=(-34, 0, 0), blatt_h=(34, 0, 0), blatt_r=(0, 0, 30), blatt_l=(0, 0, -30)).zittern("sack", 1.5, 8, 18)
    c.pose(20, "ein", sack=dict(s=(0.86, 0.84, 0.86)), hals=(30, 0, 0), kelch=(6, 0, 0), blatt_v=(34, 0, 0), blatt_h=(-34, 0, 0), blatt_r=(0, 0, -34), blatt_l=(0, 0, 34)).halten(25).ruhe(36, "federnd")
    return f


# ============================================================================================== Ewige Nacht

SCHATTEN = Stoff("#2a2140", unten="#171126", flecken=0.3, kante=0.6)
SCHATTEN_H = Stoff("#4a3870", unten="#2f2450", flecken=0.3, kante=0.6)
VIOLETT = glatt("#c99bff", glut=1.0)


def auge_fluegel(s):
    """Nachtfalterfluegel: heller Rand, in der Mitte ein leuchtendes Auge."""
    if s.name not in ("oben", "unten"):
        return
    s.feld(0, 0, s.w - 1, 0, "#6a53a0")
    s.feld(0, -1, s.w - 1, -1, "#6a53a0")
    mx, my = s.w // 2, s.h // 2
    s.feld(mx - 2, my - 2, mx + 1, my + 1, "#8f66d6", 0.6)
    s.feld(mx - 1, my - 1, mx, my, "#ffe9a8", 1.0)


def lichtfresser():
    """Nachtfalter, gross wie eine Eule. Fliegt zum Licht und laesst Dunkelheit zurueck."""
    f = Figur("lichtfresser", sicht=(3, 2), breite=128)
    k, q = f.k, f.q
    k("root", None, (0, 7, 0))
    k("leib", "root", (0, 7, 0))
    q("leib", (-2, 5, -3), (4, 4, 5), Stoff("#5b4a80", unten="#3a2d58", flecken=0.5, kante=0.3, skala=2))
    k("kopf", "leib", (0, 8, -3))
    q("kopf", (-2, 6, -6), (4, 4, 3), SCHATTEN_H)
    q("kopf", (-3, 7, -6), (2, 2, 2), VIOLETT)
    q("kopf", (1, 7, -6), (2, 2, 2), VIOLETT)
    paar(f, lambda e, s: (k("fuehler_" + e, "kopf", (s, 10, -5), (30, 0, -24 * s)), q("fuehler_" + e, (kasten(0, 1, s), 10, -5), (1, 6, 1), SCHATTEN_H), q("fuehler_" + e, (kasten(1, 2, s), 12, -5), (2, 3, 1), SCHATTEN_H)))
    k("hinterleib", "leib", (0, 7, 2))
    q("hinterleib", (-2, 5, 2), (4, 3, 4), SCHATTEN)
    q("hinterleib", (-1, 5, 6), (2, 2, 3), SCHATTEN_H)

    def fluegel(e, s):
        k("fluegel_" + e, "leib", (2 * s, 8, -1))
        q("fluegel_" + e, (kasten(2, 12, s), 8, -6), (12, 1, 8), SCHATTEN_H.mit(deko=auge_fluegel))
        k("spitze_" + e, "fluegel_" + e, (4 * s, 8, 2))
        q("spitze_" + e, (kasten(2, 8, s), 8, 2), (8, 1, 7), SCHATTEN_H.mit(deko=auge_fluegel))
        q("spitze_" + e, (kasten(3, 2, s), 8, 9), (2, 1, 4), SCHATTEN)
    paar(f, fluegel)

    def schlag(c, d, weit):
        for e, s in (("r", 1), ("l", -1)):
            c.welle("fluegel_" + e, "d", 2, weit * s, dauer=d, mitte=8 * s).welle("spitze_" + e, "d", 2, weit * 0.35 * s, dauer=d, versatz=-0.15)
        c.welle("root", "p", 1, 1.2, dauer=d, versatz=0.5, mitte=0)
    c = f.clip("ruhe", 24, True)
    schlag(c, 6, 42)
    c.pose(0, root=(-18, 0, 0)).welle("hinterleib", "d", 0, 8, mitte=-14, dauer=12).welle("fuehler_r", "d", 0, 7, dauer=12).welle("fuehler_l", "d", 0, 7, dauer=12, versatz=0.3)
    c = f.clip("gehen", 20, True)
    schlag(c, 5, 50)
    c.pose(0, root=(12, 0, 0)).welle("hinterleib", "d", 0, 10, mitte=-8, dauer=10).welle("root", "d", 2, 8)
    c = f.clip("stauben", 24, marken={"treffer": 11})
    c.pose(8, "aus", root=(-52, 0, 0), fluegel_r=(0, 0, 66), fluegel_l=(0, 0, -66), hinterleib=(-30, 0, 0)).pose(11, "ein", root=(20, 0, 0), fluegel_r=(0, 24, -40), fluegel_l=(0, -24, 40), hinterleib=(26, 0, 0))
    c.pose(15, fluegel_r=(0, 0, 46), fluegel_l=(0, 0, -46)).pose(19, fluegel_r=(0, 0, -30), fluegel_l=(0, 0, 30)).ruhe(24)
    return f


def finsterling():
    """Lang, schmal, gebueckt: ein Schatten, der aufgestanden ist. Im Licht wird er langsam."""
    f = Figur("finsterling", sicht=(3, 4), breite=128)
    k, q = f.k, f.q
    k("root")
    k("huefte", "root", (0, 22, 0))
    q("huefte", (-4, 20, -2), (8, 5, 5), SCHATTEN)
    k("brust", "huefte", (0, 25, 0), (12, 0, 0))
    q("brust", (-3, 24, -2), (6, 6, 4), SCHATTEN)
    q("brust", (-6, 29, -4), (12, 9, 7), SCHATTEN)
    q("brust", (-7, 36, -4), (14, 3, 7), SCHATTEN_H)
    for y in (31, 33, 35):
        q("brust", (-3, y, -5), (6, 1, 1), SCHATTEN_H)
    k("kopf", "brust", (0, 38, -2), (-8, 0, 0))
    q("kopf", (-3, 37, -6), (6, 9, 6), SCHATTEN)
    q("kopf", (-2, 41, -7), (1, 3, 1), VIOLETT)
    q("kopf", (1, 41, -7), (1, 3, 1), VIOLETT)
    paar(f, lambda e, s: (k("horn_" + e, "kopf", (2 * s, 46, -3), (-14, 0, -16 * s)), q("horn_" + e, (kasten(1, 2, s), 45, -4), (2, 6, 2), SCHATTEN_H), q("horn_" + e, (kasten(2, 1, s), 51, -3), (1, 4, 1), SCHATTEN_H)))
    k("umhang", "brust", (0, 37, 3))
    q("umhang", (-6, 18, 3), (12, 19, 1), SCHATTEN_H.mit(deko=lambda s: [s.weg(x, s.h - (x * 5 + 3) % 6, x, s.h - 1) for x in range(s.w)] if s.name in ("vorn", "hinten") else None))
    f.feder("umhang", laenge=18, steif=0.09, wind=0.8, hoechstens=55, seite=0.4)

    def arm(e, s):
        k("arm_" + e, "brust", (7 * s, 37, -1), (-14, 0, 4 * s))
        q("arm_" + e, (kasten(6, 3, s), 25, -2), (3, 13, 3), SCHATTEN)
        k("hand_" + e, "arm_" + e, (7.5 * s, 25, -1), (-16, 0, 0))
        q("hand_" + e, (kasten(6, 3, s), 14, -2), (3, 12, 3), SCHATTEN)
        for i, x in enumerate((5, 7, 9)):
            q("hand_" + e, (kasten(x, 1, s), 7 + (i == 1) * -1, -2), (1, 8, 2), SCHATTEN_H)
    paar(f, arm)

    def bein(e, s):
        k("ober_" + e, "root", (3 * s, 21, 0), (-14, 0, 0))
        q("ober_" + e, (kasten(1, 3, s), 11, -1), (3, 11, 3), SCHATTEN)
        k("unter_" + e, "ober_" + e, (2.5 * s, 11, 1), (28, 0, 0))
        q("unter_" + e, (kasten(1, 3, s), 1, -1), (3, 11, 3), SCHATTEN)
        k("fuss_" + e, "unter_" + e, (2.5 * s, 2, 1), (-14, 0, 0))
        q("fuss_" + e, (kasten(1, 3, s), 0, -4), (3, 2, 6), SCHATTEN_H)
    paar(f, bein)

    def schritt(c, weit, d=None):
        for e, v in (("r", 0), ("l", 0.5)):
            c.welle("ober_" + e, "d", 0, weit, dauer=d, versatz=v).welle("unter_" + e, "d", 0, weit * 0.8, dauer=d, versatz=v - 0.25, mitte=weit * 0.4).welle("fuss_" + e, "d", 0, weit * 0.4, dauer=d, versatz=v + 0.4)
    c = f.clip("ruhe", 60, True)
    c.welle("brust", "d", 0, 2.5).welle("kopf", "d", 2, 7, versatz=0.2).welle("arm_r", "d", 0, 4).welle("arm_l", "d", 0, 4, versatz=0.4).welle("hand_r", "d", 0, 5, versatz=0.2).welle("hand_l", "d", 0, 5, versatz=0.6)
    c = f.clip("gehen", 24, True)
    schritt(c, 28)
    c.pose(0, brust=(10, 0, 0), kopf=(-10, 0, 0)).welle("arm_r", "d", 0, 22, versatz=0.5).welle("arm_l", "d", 0, 22).welle("huefte", "p", 1, 0.8, dauer=12).welle("brust", "d", 1, 6).welle("kopf", "d", 2, 5, versatz=0.3)
    c.weltweg = lambda t: (0, 0, -1.6 * t)
    c = f.clip("griff", 24, marken={"treffer": 12})
    c.pose(9, "aus", brust=(-16, 26, 0), arm_r=(-150, 0, 26), hand_r=(-40, 0, 0), arm_l=(20, 0, -20), kopf=(4, -20, 0)).pose(12, "ein", brust=(30, -34, 0), arm_r=(-60, 0, -18), hand_r=(-6, 0, 0), arm_l=(36, 0, -10), kopf=(-20, 26, 0), root=dict(p=(0, -1, -4)))
    c.halten(16).ruhe(24)
    c = f.clip("geblendet", 20, True)
    c.pose(0, brust=(24, 0, 0), kopf=(18, 0, 0), arm_r=(-128, 0, -26), arm_l=(-128, 0, 26), hand_r=(-50, 0, 0), hand_l=(-50, 0, 0), root=dict(p=(0, -2, 1)), ober_r=(-16, 0, 0), ober_l=(-16, 0, 0), unter_r=(22, 0, 0), unter_l=(22, 0, 0)).zittern("brust", 1.4, 0, 20)
    return f


ALLE = (frostling, eiskoloss, schlackenkrabbler, aschengeist, boeenwicht, donnerwidder, dornenlauerer, sporenspeier, lichtfresser, finsterling)


def main():
    for bau in ALLE:
        f = bau()
        f.export({f.name: V})
        print(f.zahlen())
        if len(sys.argv) > 1:
            hoch = f.sicht[1] * 16
            film(f, V, [c.name for c in f.clips], os.path.join(sys.argv[1], "kreatur_%s.png" % f.name), bilder=6, yaw=32, pitch=12, px=3 if hoch <= 48 else 2.4, breite=f.sicht[0] * 16 + 14, unten=-8, oben=hoch)


if __name__ == "__main__":
    main()
