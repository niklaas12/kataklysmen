"""Was zum Urwuchs gehoert: Schlagranke, Wurzelknoten, Fesselwurzel, Dornenbusch, Setzling. Ranke und Dornenbusch gibt es auch im
Event der Wucherung.

    python gen/teile_urwuchs.py            schreibt Modelle, Texturen und Animationen
    python gen/teile_urwuchs.py <ordner>   dazu Bilder zur Kontrolle
"""
import math
import os
import sys

from boss_urwuchs import BLUEMCHEN, DORN, HUT, KERN, LAUB, MARK, MASKE, MOOS, P, RINDE, WURZEL, ZAHN, AUGE, borke, fransen, punkte
from figur import *

V = P["p1"]
SAFT = Stoff("#7f9f3c", unten="#4f6b28", flecken=0.3, kante=0.6)                 # frische, dicke Ranke
SAFT2 = Stoff("#6a8a34", unten="#43602a", flecken=0.3, kante=0.6)
SPITZE = DORN.mit(farbe="#e08a8a")
HERZ = Stoff("#dcff7e", unten="#9fd84a", flecken=0.4, kante=0.0, glut=1.0, skala=3)


def dorn(q, b, x, y, z, seite, l=5):
    """Kurzer Dorn, der nach aussen und leicht nach oben zeigt. seite: Grad um die Hochachse, 0 = vorn."""
    q(b, (x - 1, y, z - 1), (3, l - 2, 3), DORN, dreh=(-62, seite, 0), um=(x + 0.5, y, z + 0.5))
    q(b, (x, y + l - 2, z), (1, 3, 1), SPITZE, dreh=(-62, seite, 0), um=(x + 0.5, y, z + 0.5))


# ---------------------------------------------------------------------------- Schlagranke

GLIEDER = 6


def schlagranke():
    """Sechs Bloecke hohe Ranke: bricht aus dem Boden, holt aus und schlaegt sich vor sich lang hin."""
    f = Figur("urwuchs_ranke", sicht=(4, 8))
    k, q = f.k, f.q
    k("root")
    k("erde", "root", (0, 0, 0))
    for i in range(6):
        w = math.radians(i * 60 + 15)
        q("erde", (round(math.sin(w) * 8) - 3, -2, round(math.cos(w) * 8) - 3), (6, 4 + i % 3, 6), Stoff("#6f4f36", unten="#513826", flecken=0.5, kante=0.6))
    eltern = "root"
    for i in range(GLIEDER):
        n, b, y = "g%d" % i, 12 - i - (i > 3), i * 15
        k(n, eltern, (0, y, 0))
        q(n, (-(b // 2), y - 1, -(b // 2)), (b, 16, b), SAFT if i % 2 else SAFT2)
        q(n, (-(b // 2) - 1, y + 5, -(b // 2) - 1), (b + 2, 3, b + 2), WURZEL if i < 2 else SAFT)
        for j, w in enumerate((40 + i * 50, 220 + i * 50)):
            r = b / 2
            dorn(q, n, round(math.sin(math.radians(w)) * r), y + 3 + j * 6, -round(math.cos(math.radians(w)) * r), w, 6 if i < 4 else 5)
        if i % 2 == 0:
            q(n, (b // 2 - 1, y + 9, -3), (8, 2, 6), LAUB, dreh=(0, 0, 24))
        else:
            q(n, (-(b // 2) - 7, y + 10, -3), (8, 2, 6), LAUB, dreh=(0, 0, -24))
        eltern = n
    k("spitze", eltern, (0, GLIEDER * 15, 0))
    y = GLIEDER * 15
    q("spitze", (-3, y - 1, -3), (6, 8, 6), BLUEMCHEN)
    q("spitze", (-2, y + 6, -2), (4, 4, 4), BLUEMCHEN)
    for i in range(3):
        n = "kralle%d" % i
        k(n, "spitze", (0, y, 0), (0, i * 120, 0))
        q(n, (-2, y, -6), (4, 9, 2), DORN)
        q(n, (-1, y + 8, -5), (2, 5, 2), SPITZE)

    glieder = ["g%d" % i for i in range(GLIEDER)]

    def bogen(*w, **kw):
        d = {g: (x, 0, 0) for g, x in zip(glieder, w)}
        d["spitze"] = kw.pop("spitze", (0, 0, 0))
        for i in range(3):
            d["kralle%d" % i] = (kw.get("auf", 0), 0, 0)
        return d
    tief = dict(p=(0, -112, 0))
    steht = bogen(-8, -5, 4, 9, 14, 18, spitze=(16, 0, 0))
    c = f.clip("auf", 18)
    c.pose(0, root=tief, erde=dict(s=0.2), **bogen(0, 14, 30, 44, 50, 50))
    c.pose(5, "aus", root=dict(p=(0, -84, 0)), erde=dict(s=1.2), **bogen(0, 10, 26, 40, 48, 50))
    c.pose(18, "aus", root=dict(p=(0, 0, 0)), erde=dict(s=1.0), **steht)
    c = f.clip("wiegen", 32, True)
    c.pose(0, root=dict(p=(0, 0, 0)), erde=dict(s=1.0), **steht)
    for i, g in enumerate(glieder):
        c.welle(g, "d", 2, 3 + i, versatz=-i * 0.11).welle(g, "d", 0, 1.5 + i * 0.6, versatz=0.3 - i * 0.09)
    c = f.clip("schlag", 30, marken={"treffer": 13})
    c.pose(0, root=dict(p=(0, 0, 0)), erde=dict(s=1.0), **steht)
    c.pose(8, "aus", **bogen(-22, -14, -12, -14, -18, -24, spitze=(-20, 0, 0), auf=30))
    c.pose(10, **bogen(-24, -15, -13, -15, -19, -26, spitze=(-22, 0, 0), auf=34))
    c.pose(13, "ein", **bogen(62, 16, 9, 4, 0, -4, spitze=(-4, 0, 0), auf=-10))
    c.pose(15, "aus", **bogen(56, 14, 10, 6, 2, 0, spitze=(4, 0, 0), auf=-10)).pose(18, **bogen(62, 16, 9, 4, 0, -4, spitze=(-4, 0, 0)))
    c.pose(30, **bogen(62, 16, 9, 4, 0, -4, spitze=(-4, 0, 0)))
    c = f.clip("liegen", 20, True)
    c.pose(0, root=dict(p=(0, 0, 0)), erde=dict(s=1.0), **bogen(62, 16, 9, 4, 0, -4, spitze=(-4, 0, 0)))
    for i, g in enumerate(glieder):
        c.welle(g, "d", 1, 1 + i * 0.8, versatz=-i * 0.17)
    c = f.clip("ab", 16)
    c.pose(0, root=dict(p=(0, 0, 0)), erde=dict(s=1.0), **bogen(62, 16, 9, 4, 0, -4, spitze=(-4, 0, 0)))
    c.pose(6, "aus", **bogen(20, 26, 26, 24, 20, 18, spitze=(20, 0, 0)))
    c.pose(16, "ein", root=tief, erde=dict(s=0.2), **bogen(4, 20, 34, 44, 50, 50))
    return f


# ---------------------------------------------------------------------------- Wurzelknoten

def knoten():
    """Gluehende Knolle in einem Kaefig aus Wurzeln, schlaegt wie ein Herz."""
    f = Figur("wurzelknoten", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    k("herz", "root", (0, 11, 0))
    q("herz", (-7, 4, -7), (14, 14, 14), HERZ)
    q("herz", (-5, 2, -5), (10, 18, 10), HERZ.mit(farbe="#f4ffc0"))
    k("kaefig", "root", (0, 0, 0))
    for i in range(6):
        w = i * 60 + 10
        n = "rippe%d" % i
        k(n, "kaefig", (0, 0, 0), (0, w, 0))
        q(n, (-2, -1, -14), (5, 5, 8), WURZEL)
        q(n, (-2, 2, -12), (4, 14, 4), RINDE, dreh=(8, 0, 0), um=(0, 2, -10))
        q(n, (-2, 14, -11), (4, 4, 9), WURZEL, dreh=(-14, 0, 0), um=(0, 15, -8))
        q(n, (-1, -1, -21), (3, 3, 8), WURZEL)
    k("krone", "root", (0, 19, 0))
    q("krone", (-5, 18, -5), (10, 3, 10), MOOS)
    for i, (x, z, w) in enumerate(((3, 0, 30), (-3, 1, -30), (0, -3, 0))):
        q("krone", (x - 2, 20, z - 2), (4, 6, 2), LAUB, dreh=(0 if i < 2 else 24, 0, -w), um=(x, 20, z))
    q("krone", (-1, 20, 0), (3, 3, 3), BLUEMCHEN)
    c = f.clip("ruhe", 28, True)
    c.pose(0, herz=dict(s=1.0), kaefig=dict(s=1.0), krone=(0, 0, 0))
    c.pose(3, "aus", herz=dict(s=1.13), kaefig=dict(s=(1.03, 1.0, 1.03))).pose(7, herz=dict(s=1.0), kaefig=dict(s=1.0)).pose(10, "aus", herz=dict(s=1.09)).pose(16, herz=dict(s=1.0)).pose(28, herz=dict(s=1.0), kaefig=dict(s=1.0), krone=(0, 0, 0))
    c.welle("krone", "d", 0, 6, dauer=28).welle("krone", "d", 2, 6, dauer=28, versatz=0.3)
    c = f.clip("treffer", 10)
    c.pose(0, herz=dict(s=1.0), kaefig=dict(s=1.0), krone=(0, 0, 0))
    c.pose(2, "aus", herz=dict(s=0.82), kaefig=dict(s=(1.08, 0.92, 1.08)), krone=(18, 0, 10)).pose(10, "federnd", herz=dict(s=1.0), kaefig=dict(s=1.0), krone=(0, 0, 0))
    return f


# ---------------------------------------------------------------------------- Fesselwurzel

def fessel():
    """Fuenf Wurzelfinger, die sich um einen Spieler schliessen."""
    f = Figur("wurzel", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    for i in range(5):
        w = i * 72 + 36
        a, b, c0 = "f%d" % i, "m%d" % i, "s%d" % i
        k("d%d" % i, "root", (0, 0, 0), (0, w, 0))
        k(a, "d%d" % i, (0, 0, -14))
        q(a, (-3, -3, -17), (6, 14, 6), WURZEL)
        q(a, (-4, -2, -18), (8, 4, 8), MOOS)
        k(b, a, (0, 10, -14))
        q(b, (-2, 9, -16), (5, 13, 5), RINDE)
        dorn(q, b, 0, 14, -16, 0, 5)
        k(c0, b, (0, 21, -14))
        q(c0, (-2, 20, -16), (4, 10, 4), WURZEL)
        q(c0, (-1, 29, -15), (2, 5, 2), DORN)

    def hand(a, b, c0, y=0.0):
        d = {"root": dict(p=(0, y, 0))}
        for i in range(5):
            d["f%d" % i], d["m%d" % i], d["s%d" % i] = (a, 0, 0), (b, 0, 0), (c0, 0, 0)
        return d
    zu = hand(6, -26, -44)
    c = f.clip("greift", 14)
    c.pose(0, **hand(30, 6, 0, -34)).pose(7, "aus", **hand(34, 10, -4, 0)).pose(14, "schnapp", **zu)
    c = f.clip("ruhe", 24, True)
    c.pose(0, **zu)
    for i in range(5):
        c.welle("m%d" % i, "d", 0, 4, dauer=24, versatz=i * 0.2).welle("s%d" % i, "d", 0, 7, dauer=24, versatz=i * 0.2 + 0.15)
    c = f.clip("treffer", 10)
    c.pose(0, **zu).pose(3, "aus", **hand(14, -8, -20)).pose(10, "federnd", **zu)
    return f


# ---------------------------------------------------------------------------- Dornenbusch

def dornen():
    """Verschlungene Dornenboegen mit ein paar Blueten."""
    f = Figur("dornen", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    k("busch", "root", (0, 0, 0))
    q("busch", (-6, -1, -6), (12, 4, 12), WURZEL)
    for i, (w, h, b) in enumerate(((10, 15, 4), (85, 11, 3), (150, 17, 4), (215, 12, 3), (290, 14, 3))):
        a, c0, d = "r%d" % i, "o%d" % i, "u%d" % i
        k("w%d" % i, "busch", (0, 0, 0), (0, w, 0))
        k(a, "w%d" % i, (0, 0, -3), (26, 0, 0))
        q(a, (-(b // 2), -1, -3 - b // 2), (b, h, b), SAFT2)
        dorn(q, a, 0, h // 2, -4, 0, 5)
        dorn(q, a, 1, h // 3, -3, 100, 5)
        k(c0, a, (0, h - 1, -3), (58, 0, 0))
        q(c0, (-(b // 2), h - 2, -3 - b // 2), (b, 9, b), SAFT)
        dorn(q, c0, 0, h + 3, -4, 0, 5)
        dorn(q, c0, -1, h + 5, -3, 250, 4)
        k(d, c0, (0, h + 6, -3), (52, 0, 0))
        q(d, (-1, h + 5, -4), (3, 9, 3), SAFT2)
        q(d, (-2, h + 1, -7), (5, 2, 4), LAUB)
        if i % 2 == 0:
            q(c0, (-2, h + 1, -6), (4, 4, 3), BLUEMCHEN.mit(farbe="#e0455f", unten="#a92a48"))
            q(c0, (-1, h + 2, -7), (2, 2, 1), KERN)
    aus = {"busch": dict(s=1.0)}
    c = f.clip("auf", 16)
    c.pose(0, busch=dict(s=0.05), root=(0, -80, 0)).pose(16, "schnapp", busch=dict(s=1.0), root=(0, 0, 0))
    c = f.clip("ruhe", 60, True)
    c.pose(0, root=(0, 0, 0), **aus)
    for i in range(5):
        c.welle("r%d" % i, "d", 0, 2.5, dauer=60, versatz=i * 0.23).welle("o%d" % i, "d", 0, 4, dauer=60, versatz=i * 0.23 + 0.12)
    return f


# ---------------------------------------------------------------------------- Ranke des Events

def ranke():
    """Mannshohe Ranke mit Maulbluete, die nach Voruebergehenden greift."""
    f = Figur("ranke", sicht=(3, 4), breite=128)
    k, q = f.k, f.q
    k("root")
    q("root", (-6, -1, -6), (12, 3, 12), WURZEL)
    for x, z, w in ((-9, 0, 90), (3, 2, -90), (-2, -9, 0)):
        q("root", (x, 0, z), (6, 2, 4), LAUB)
    eltern = "root"
    for i in range(4):
        n, b, y = "g%d" % i, 7 - i, i * 7
        k(n, eltern, (0, y, 0))
        q(n, (-(b // 2), y - 1, -(b // 2)), (b, 8, b), SAFT if i % 2 else SAFT2)
        dorn(q, n, round(math.sin(math.radians(i * 100 + 60)) * b / 2), y + 3, -round(math.cos(math.radians(i * 100 + 60)) * b / 2), i * 100 + 60, 4)
        if i in (1, 2):
            s = 1 if i == 1 else -1
            q(n, (b // 2 if s > 0 else -(b // 2) - 6, y + 4, -2), (6, 2, 4), LAUB, dreh=(0, 0, 26 * s))
        eltern = n
    k("maul", eltern, (0, 28, 0))
    q("maul", (-4, 27, -4), (8, 3, 8), Stoff(V["kelch"], flecken=0.3, kante=0.5))
    k("oben", "maul", (0, 30, 3))
    q("oben", (-4, 30, -5), (8, 4, 9), BLUEMCHEN)
    k("unten", "maul", (0, 30, 3))
    q("unten", (-4, 28, -7), (8, 3, 5), BLUEMCHEN.mit(farbe=v2("bluete2")))
    for x in (-3, 0, 2):
        q("oben", (x, 28, -5), (1, 2, 1), ZAHN)
        q("unten", (x, 31, -7), (1, 2, 1), ZAHN)
    haltung = dict(root=dict(p=(0, 0, 0)), g0=(-14, 0, 0), g1=(6, 0, 0), g2=(22, 0, 0), g3=(28, 0, 0), maul=(26, 0, 0), oben=(-16, 0, 0), unten=(8, 0, 0))
    c = f.clip("auf", 14)
    c.pose(0, **dict(haltung, root=dict(p=(0, -36, 0)))).pose(14, "aus", **haltung)
    c = f.clip("ruhe", 48, True)
    c.pose(0, **haltung)
    for i in range(4):
        c.welle("g%d" % i, "d", 2, 4 + i * 2, versatz=-i * 0.13).welle("g%d" % i, "d", 0, 3, dauer=24, versatz=0.2 - i * 0.1)
    c.welle("oben", "d", 0, 9, dauer=24, mitte=-4).welle("maul", "d", 1, 14, versatz=0.4)
    c = f.clip("treffer", 10)
    c.pose(0, **haltung).pose(3, "aus", **dict(haltung, g1=(-14, 0, 0), g2=(-6, 0, 0), maul=(-20, 0, 0), oben=(-50, 0, 0))).pose(10, "federnd", **haltung)
    return f


def v2(n):
    return lambda d: d[n]


# ---------------------------------------------------------------------------- Setzling

def setzling():
    """Kleiner Wurzelwicht: Knollenkopf, zwei Blaetter als Ohren, stapft auf Wurzelfuessen."""
    f = Figur("setzling", sicht=(2, 2), breite=64)
    k, q = f.k, f.q
    k("root")
    k("leib", "root", (0, 5, 0))
    q("leib", (-4, 4, -4), (8, 8, 8), Stoff("#a9794c", unten="#7b5434", flecken=0.2, kante=0.6))
    q("leib", (-5, 10, -5), (10, 3, 10), MOOS)
    q("leib", (-3, 7, -5), (2, 2, 1), AUGE)
    q("leib", (1, 7, -5), (2, 2, 1), AUGE)
    k("mund", "leib", (0, 6, -4))
    q("mund", (-2, 4, -5), (4, 2, 2), Stoff("#5c3a26", flecken=0, kante=0.4))
    q("mund", (-1, 6, -5), (1, 1, 1), ZAHN)
    k("spross", "leib", (0, 13, 0))
    q("spross", (-1, 12, -1), (2, 4, 2), SAFT)
    for n, s in (("ohr_r", 1), ("ohr_l", -1)):
        k(n, "spross", (s, 15, 0), (0, 0, -52 * s))
        q(n, (s - 2 if s > 0 else s - 2, 15, -2), (4, 7, 2), LAUB)
    q("spross", (-2, 15, -2), (4, 3, 4), BLUEMCHEN)
    for n, s in (("arm_r", 1), ("arm_l", -1)):
        k(n, "leib", (4 * s, 9, 0), (0, 0, 14 * s))
        q(n, (4 * s - 1, 3, -1), (2, 6, 2), WURZEL)
        q(n, (4 * s - 1, 2, -2), (2, 2, 3), DORN)
    for n, s in (("bein_r", 1), ("bein_l", -1)):
        k(n, "root", (2 * s, 5, 0))
        q(n, (2 * s - 1, 0, -1), (2, 5, 3), WURZEL)
        q(n, (2 * s - 2 if s > 0 else 2 * s - 1, 0, -3), (3, 2, 5), WURZEL)
    H = dict(root=dict(p=(0, 0, 0)), leib=(0, 0, 0), mund=(0, 0, 0), spross=(0, 0, 0), ohr_r=(0, 0, 0), ohr_l=(0, 0, 0), arm_r=(0, 0, 0), arm_l=(0, 0, 0), bein_r=(0, 0, 0), bein_l=(0, 0, 0))
    c = f.clip("ruhe", 40, True)
    c.pose(0, **H)
    c.welle("leib", "d", 2, 4, dauer=40).welle("spross", "d", 2, 8, dauer=40, versatz=0.2).welle("ohr_r", "d", 2, 8, dauer=20).welle("ohr_l", "d", 2, -8, dauer=20).welle("arm_r", "d", 0, 8, dauer=40).welle("arm_l", "d", 0, 8, dauer=40, versatz=0.5)
    c = f.clip("gehen", 12, True)
    c.pose(0, **dict(H, leib=(10, 0, 0)))
    c.welle("bein_r", "d", 0, 42).welle("bein_l", "d", 0, 42, versatz=0.5).welle("root", "p", 1, 0.8, dauer=6, mitte=0.8).welle("leib", "d", 2, 9, versatz=0.25).welle("arm_r", "d", 0, 40, versatz=0.5, mitte=-20).welle("arm_l", "d", 0, 40, mitte=-20)
    c.welle("ohr_r", "d", 2, 18, dauer=6, versatz=0.3).welle("ohr_l", "d", 2, -18, dauer=6, versatz=0.3).welle("spross", "d", 0, 10, dauer=6, versatz=0.2)
    c = f.clip("beisst", 10)
    c.pose(0, **H).pose(3, "aus", **dict(H, leib=(-24, 0, 0), mund=(40, 0, 0), arm_r=(-120, 0, 0), arm_l=(-120, 0, 0))).pose(5, "ein", **dict(H, leib=(34, 0, 0), mund=(0, 0, 0), arm_r=(-40, 0, 0), arm_l=(-40, 0, 0), root=dict(p=(0, 0, -2)))).pose(10, **H)
    c = f.clip("spriesst", 16)
    c.pose(0, **dict(H, root=dict(p=(0, -20, 0)), arm_r=(-160, 0, 0), arm_l=(-160, 0, 0))).pose(8, "aus", **dict(H, root=dict(p=(0, 3, 0)), arm_r=(-150, 0, 20), arm_l=(-150, 0, -20), ohr_r=(0, 0, 30), ohr_l=(0, 0, -30))).pose(16, "federnd", **H)
    return f


def main():
    alle = {"ranke": schlagranke(), "knoten": knoten(), "fessel": fessel(), "dornen": dornen(), "eventranke": ranke(), "setzling": setzling()}
    for f in alle.values():
        f.export({f.name: V})
        print(f.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        film(alle["ranke"], V, ["auf", "wiegen", "schlag", "liegen", "ab"], os.path.join(o, "teil_ranke.png"), px=1.3, breite=200, unten=-14, oben=118, yaw=60, pitch=6)
        a = dict(px=5, breite=60, unten=-6, oben=44, pitch=12)
        for n, clips in (("knoten", ["ruhe", "treffer"]), ("fessel", ["greift", "ruhe"]), ("dornen", ["auf", "ruhe"]), ("eventranke", ["auf", "ruhe"]), ("setzling", ["ruhe", "gehen", "beisst", "spriesst"])):
            film(alle[n], V, clips, os.path.join(o, "teil_%s.png" % n), bilder=5, yaw=30, **a)


if __name__ == "__main__":
    main()
