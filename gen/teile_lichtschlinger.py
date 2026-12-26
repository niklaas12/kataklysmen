"""Was zum Lichtschlinger gehoert: der Altar mit seiner kleinen Sonne, die Schattenhand, der Schattenstrang (Zunge) und der Lichtstrang.

    python gen/teile_lichtschlinger.py            schreibt Modelle, Texturen und Animationen
    python gen/teile_lichtschlinger.py <ordner>   dazu Bilder zur Kontrolle
"""
import math
import os
import sys

from boss_lichtschlinger import BLAU, BRONZE, DUNKEL, EISEN, KRALLE, P, PFUETZE, rund, saum, v
from figur import *

V = P["p1"]
AN = dict(V, licht=1)
AUS = dict(V, licht=0, gold="#8a7446", gold2="#5a4527")

SAND = Stoff("#e4d6ae", unten="#c4ae80", flecken=0.25, kante=0.6, stufen=0.10)
SAND2 = Stoff("#cdb98a", unten="#a88f62", flecken=0.25, kante=0.6)
GOLD = Stoff(v("gold"), unten=v("gold2"), flecken=0.18, kante=0.75, stufen=0.12)
SONNE = Stoff("#fff2b4", unten="#ffb63e", flecken=0.4, kante=0.0, glut=1.0, skala=3)
STRAHL = Stoff("#ffd667", unten="#ff9a2e", flecken=0.2, kante=0.0, glut=1.0)
FRASS = Stoff("#1d1530", unten="#0c0816", flecken=0.3, kante=0.0, stufen=0.10)


def relief(s):
    """Halbe Sonne aus Gold auf blauem Grund, wie auf den Mauern des Tempels."""
    if s.name in ("oben", "unten"):
        return
    c = s.w // 2
    s.feld(1, s.h - 6, s.w - 2, s.h - 2, "#2f4fc4")
    for x in range(c - 3, c + 3):
        s.setze(x, s.h - 2, s.v["gold"])
        if c - 2 <= x < c + 2:
            s.setze(x, s.h - 3, s.v["gold"])
    for x, y in ((c - 4, s.h - 5), (c - 1, s.h - 6), (c, s.h - 6), (c + 3, s.h - 5)):
        s.setze(x, y, s.v["gold"])


# ---------------------------------------------------------------------------- Altar

def altar():
    """Sandsteinsockel mit goldener Schale. Brennt er, schwebt darin eine kleine Sonne; gefressen bleibt eine Bissspur."""
    f = Figur("altar", sicht=(2, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    q("root", (-8, 0, -8), (16, 3, 16), SAND2)
    q("root", (-6, 3, -6), (12, 9, 12), SAND.mit(deko=relief))
    k("an_schale", "root", (0, 12, 0))
    q("an_schale", (-8, 12, -8), (16, 3, 16), SAND)
    for x in (-8, 5):
        for z in (-8, 5):
            q("an_schale", (x, 15, z), (3, 2, 3), BRONZE)
    q("an_schale", (-5, 15, -5), (10, 2, 10), GOLD)
    for x, z, a, b in ((-6, -6, 12, 2), (-6, 4, 12, 2), (-6, -4, 2, 8), (4, -4, 2, 8)):
        q("an_schale", (x, 17, z), (a, 3, b), GOLD)
    q("an_schale", (-4, 17, -4), (8, 1, 8), SONNE)
    # Gefressen: Vorn links ist ein Stueck der Platte und der Schale herausgebissen, die Bissflaeche ist schwarz
    k("aus_schale", "root", (0, 12, 0))
    q("aus_schale", (-8, 12, -2), (16, 3, 10), SAND)
    q("aus_schale", (-8, 12, -8), (8, 3, 6), SAND)
    q("aus_schale", (0, 12, -3), (8, 3, 1), FRASS)
    q("aus_schale", (-1, 12, -8), (1, 3, 5), FRASS, auf=0.05)
    q("aus_schale", (0, 12, -5), (3, 2, 2), FRASS)
    for x, z in ((-8, -8), (-8, 5), (5, 5)):
        q("aus_schale", (x, 15, z), (3, 2, 3), BRONZE)
    q("aus_schale", (-5, 15, -1), (10, 2, 6), GOLD)
    q("aus_schale", (-5, 15, -5), (5, 2, 4), GOLD)
    q("aus_schale", (0, 15, -2), (5, 2, 1), FRASS)
    q("aus_schale", (-6, 17, 4), (12, 3, 2), GOLD)
    q("aus_schale", (-6, 17, -4), (2, 3, 8), GOLD)
    q("aus_schale", (4, 17, 0), (2, 2, 4), GOLD)
    q("aus_schale", (4, 17, -1), (2, 1, 1), FRASS)
    q("aus_schale", (-6, 17, -6), (5, 2, 2), GOLD)
    q("aus_schale", (-4, 17, 0), (8, 1, 4), Stoff("#1a1424", unten="#0c0816"))
    k("an_sonne", "root", (0, 27, 0))
    q("an_sonne", (-4, 23, -4), (8, 8, 8), SONNE)
    q("an_sonne", (-3, 24, -3), (6, 6, 6), SONNE, dreh=(45, 45, 0), auf=0.5)
    k("an_strahlen", "root", (0, 27, 0))
    for i in range(8):
        w = i * 45
        q("an_strahlen", (-1, 33, -1), (2, 4 if i % 2 else 6, 2), STRAHL, dreh=(0, 0, w), um=(0, 27, 0))
    k("an_ring", "root", (0, 27, 0), (20, 0, 0))
    for i in range(4):
        w = math.radians(i * 90)
        q("an_ring", (round(math.sin(w) * 9) - 1, 26, round(math.cos(w) * 9) - 1), (2, 2, 2), GOLD)
    k("aus_rauch", "root", (0, 18, 1))
    q("aus_rauch", (-1, 18, 0), (2, 6, 2), FRASS.mit(deko=saum()))

    c = f.clip("brennen", 60, True, regler="altar")
    c.pose(0, an_sonne=dict(d=(0, 0, 0), p=(0, 0, 0), s=1.0), an_strahlen=dict(d=(0, 0, 0), s=1.0), an_ring=dict(d=(0, 0, 0)), aus_rauch=dict(s=1.0))
    c.pose(60, "gerade", an_sonne=dict(d=(0, 360, 0)), an_strahlen=dict(d=(0, 180, 0)), an_ring=dict(d=(0, -360, 0)))
    c.welle("an_sonne", "p", 1, 1.0, dauer=60).welle("an_strahlen", "p", 1, 1.0, dauer=60).welle("an_ring", "p", 1, 1.0, dauer=60, versatz=0.2)
    for i in range(3):
        c.welle("an_sonne", "s", i, 0.06, dauer=20).welle("an_strahlen", "s", i, 0.10, dauer=20, versatz=0.4)

    # Er saugt daran: Die Sonne flackert, wird kleiner und hebt sich aus der Schale
    c = f.clip("gesaugt", 20, True, regler="altar")
    c.pose(0, an_sonne=dict(d=(0, 0, 0), p=(0, 5, 0), s=0.78), an_strahlen=dict(d=(0, 0, 0), p=(0, 5, 0), s=0.66), an_ring=dict(d=(0, 0, 0), p=(0, 3, 0)), aus_rauch=dict(s=1.0))
    c.pose(20, "gerade", an_sonne=dict(d=(0, 360, 0), p=(0, 5, 0), s=0.78), an_strahlen=dict(d=(0, 180, 0), p=(0, 5, 0), s=0.66), an_ring=dict(d=(0, -360, 0), p=(0, 3, 0)))
    c.zittern("an_sonne", 0.9, 0, 20, art="p", saat=3).zittern("an_strahlen", 0.9, 0, 20, art="p", saat=3)
    for i in range(3):
        c.welle("an_sonne", "s", i, 0.14, dauer=5).welle("an_strahlen", "s", i, 0.2, dauer=5, versatz=0.5)

    c = f.clip("aus", 60, True, regler="altar")
    c.pose(0, aus_rauch=dict(d=(0, 0, 0), s=1.0), an_sonne=dict(s=1.0), an_strahlen=dict(s=1.0))
    c.welle("aus_rauch", "d", 2, 14, dauer=60).welle("aus_rauch", "d", 0, 14, dauer=60, versatz=0.25).welle("aus_rauch", "s", 1, 0.3, dauer=30)

    c = f.clip("entzuendet", 24, regler="altar")
    c.pose(0, an_sonne=dict(d=(0, -180, 0), p=(0, -8, 0), s=0.05), an_strahlen=dict(d=(0, -180, 0), p=(0, -8, 0), s=0.05), an_ring=dict(d=(0, 180, 0), p=(0, -8, 0)))
    c.pose(8, "schnapp", an_sonne=dict(d=(0, -60, 0), p=(0, 4, 0), s=1.5), an_strahlen=dict(d=(0, -60, 0), p=(0, 4, 0), s=1.9), an_ring=dict(d=(0, 60, 0), p=(0, 4, 0)))
    c.pose(24, an_sonne=dict(d=(0, 0, 0), p=(0, 0, 0), s=1.0), an_strahlen=dict(d=(0, 0, 0), p=(0, 0, 0), s=1.0), an_ring=dict(d=(0, 0, 0), p=(0, 0, 0)))
    return f


# ---------------------------------------------------------------------------- Schattenhand

FINGER = 5
SCHATTEN = Stoff("#2a2146", unten="#130e22", flecken=0.18, kante=0.0, stufen=0.10)


def hand():
    """Fuenf lange Finger wachsen rund um das Opfer aus einer Pfuetze und schliessen sich ueber ihm. Glieder: f = unten, m = Mitte, s = Spitze."""
    f = Figur("schattenhand", sicht=(3, 4), breite=128)
    k, q = f.k, f.q
    k("root")
    k("pfuetze", None, (0, 0, 0))
    q("pfuetze", (-13, 0, -13), (26, 1, 26), PFUETZE.mit(deko=rund))
    q("root", (-6, -4, -6), (12, 5, 12), SCHATTEN)
    for i in range(FINGER):
        w = i * 360 / FINGER + 36                                 # vorn bleibt frei, damit der Gehaltene hinaussieht
        dick = 5 if i != 2 else 6
        k("w%d" % i, "root", (0, 0, 0), (0, w, 0))
        a, b, c = "f%d" % i, "m%d" % i, "s%d" % i
        k(a, "w%d" % i, (0, 0, -10))
        q(a, (-dick / 2, -2, -10 - dick / 2), (dick, 14, dick), SCHATTEN.mit(deko=saum()))
        k(b, a, (0, 12, -10))
        q(b, (-2, 11, -12), (4, 13, 4), SCHATTEN.mit(deko=saum()))
        q(b, (-2.5, 10, -12.5), (5, 3, 5), SCHATTEN)              # Knoechel
        k(c, b, (0, 24, -10))
        q(c, (-1.5, 23, -11.5), (3, 9, 3), SCHATTEN)
        q(c, (-2, 22, -12), (4, 3, 4), SCHATTEN)
        q(c, (-1, 32, -11), (2, 6, 2), KRALLE)

    # Winkel je Glied: positiv = nach aussen, negativ = ueber das Opfer gekruemmt
    def finger(unten, mitte, spitze):
        d = {}
        for i in range(FINGER):
            d["f%d" % i], d["m%d" % i], d["s%d" % i] = (unten, 0, 0), (mitte, 0, 0), (spitze, 0, 0)
        return d

    offen, zu = finger(34, -24, -30), finger(8, -42, -58)
    tief, da = dict(p=(0, -44, 0)), dict(p=(0, 0, 0))

    # Fessel: waechst, greift zu und haelt
    c = f.clip("waechst", 16, regler="hand")
    c.pose(0, root=tief, pfuetze=dict(s=0.3), **finger(2, -4, -4)).pose(6, "aus", root=da, pfuetze=dict(s=1.1), **offen).pose(9, root=da, pfuetze=dict(s=1.1), **offen).pose(14, "ein", root=da, pfuetze=dict(s=1.0), **zu).pose(16, root=da, pfuetze=dict(s=1.0), **zu)
    c = f.clip("haelt", 40, True, regler="hand")
    c.pose(0, root=da, pfuetze=dict(s=1.0), **zu)
    for i in range(FINGER):
        c.welle("f%d" % i, "d", 0, 4, dauer=40, versatz=i * 0.2).welle("m%d" % i, "d", 0, 7, dauer=20, versatz=i * 0.23).welle("s%d" % i, "d", 0, 12, dauer=20, versatz=i * 0.31)

    # Zugriff (Basisangriff): schnellt hoch, schnappt zu und versinkt
    c = f.clip("schnappt", 30, regler="hand")
    c.pose(0, root=tief, pfuetze=dict(s=0.9), **finger(2, -4, -4)).pose(4, "aus", root=da, pfuetze=dict(s=1.2), **offen).pose(8, "ein", root=da, pfuetze=dict(s=1.1), **finger(2, -52, -66))
    c.pose(18, root=da, pfuetze=dict(s=1.1), **finger(4, -48, -62)).pose(28, "ein", root=tief, pfuetze=dict(s=0.8), **finger(2, -40, -50)).pose(30, root=tief, pfuetze=dict(s=0.05), **finger(2, -40, -50))
    # Lauern: nur die Pfuetze, Fingerspitzen tasten (die Warnzeit des Zugriffs)
    c = f.clip("lauert", 20, True, regler="hand")
    c.pose(0, root=dict(p=(0, -30, 0)), pfuetze=dict(s=0.9), **finger(6, -8, -8))
    for i in range(FINGER):
        c.welle("f%d" % i, "d", 0, 9, dauer=20, versatz=i * 0.2).welle("s%d" % i, "d", 0, 16, dauer=10, versatz=i * 0.3)
    for i in (0, 2):
        c.welle("pfuetze", "s", i, 0.1, dauer=10)
    # Losgelassen (zerschlagen oder Ende)
    c = f.clip("weg", 12, regler="hand")
    c.pose(0, root=da, pfuetze=dict(s=1.0), **zu).pose(4, "schnapp", root=da, pfuetze=dict(s=1.1), **finger(44, -10, -10)).pose(12, "ein", root=tief, pfuetze=dict(s=0.05), **finger(50, 0, 0))
    return f


# ---------------------------------------------------------------------------- Schattenstrang

GLIEDER = 8


def strang(licht=False):
    """Schattenstrang: die Zunge (Aufgabe Blocken), schiesst aus dem Maul auf das Ziel zu. Lichtstrang: was er aus Altaeren und Lampen saugt.
    16 Pixel je Glied nach vorn (-z), der Renderer streckt ihn bis zum Ziel."""
    f = Figur("lichtstrang" if licht else "schattenstrang", sicht=(3, 3), breite=128)
    k, q = f.k, f.q
    k("root")
    eltern = "root"
    for i in range(GLIEDER):
        n, d = "g%d" % i, 7 - i * 5 // GLIEDER
        k(n, eltern, (0, 0, -16 * i))
        if licht:
            q(n, (-d / 2, -d / 2, -16 * i - 16), (d, d, 17), SONNE if i % 2 else STRAHL)
            x, y = ((d / 2 + 1, 0), (0, d / 2 + 1), (-d / 2 - 3, -1), (-1, -d / 2 - 3))[i % 4]
            q(n, (x, y, -16 * i - 11), (2, 2, 6), STRAHL)
        else:
            q(n, (-d / 2, -d / 2, -16 * i - 16), (d, d, 17), SCHATTEN.mit(farbe="#3a2a66" if i % 2 else "#2a2146"))
            if i % 2:
                q(n, (-1, d / 2 - 0.5, -16 * i - 12), (2, 3, 5), KRALLE)
                q(n, (-1, -d / 2 - 2.5, -16 * i - 6), (2, 3, 5), KRALLE)
        eltern = n
    k("spitze", eltern, (0, 0, -16 * GLIEDER))
    for w in (0, 90, 180, 270):
        if licht:
            q("spitze", (-1, 0.5, -16 * GLIEDER - 7), (2, 2, 8), SONNE, dreh=(0, 0, w), um=(0, 0, -16 * GLIEDER))
        else:
            q("spitze", (-1.5, 1, -16 * GLIEDER - 9), (3, 3, 10), KRALLE, dreh=(0, 0, w), um=(0, 0, -16 * GLIEDER))
    c = f.clip("windet", 12, True, regler="strang")
    c.pose(0, **{"g%d" % i: (0, 0, 0) for i in range(GLIEDER)})
    for i in range(1, GLIEDER):
        c.welle("g%d" % i, "d", 1, 9, dauer=12, versatz=i * 0.22).welle("g%d" % i, "d", 0, 7, dauer=12, versatz=i * 0.22 + 0.25)
    c.welle("spitze", "d", 2, 30, dauer=12)
    return f


def main():
    a = altar().export({"altar_an": AN, "altar_aus": AUS})
    h = hand().export({"schattenhand": V})
    s = strang().export({"schattenstrang": V})
    t = strang(True).export({"lichtstrang": V})
    for f in (a, h, s, t):
        print(f.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        b = dict(px=5, breite=60, unten=-6, oben=48, hintergrund=rgb("#4a4163"), boden=rgb("#b9a988"))
        for name, variante, clip, ohne in (("altar_an", AN, "brennen", "aus_"), ("altar_aus", AUS, "aus", "an_")):
            film(a, variante, [clip], os.path.join(o, name + ".png"), bilder=5, yaw=30, pitch=14, ohne=[n for n in a.folge if n.startswith(ohne)], **b)
        film(h, V, ["waechst", "haelt", "schnappt", "lauert", "weg"], os.path.join(o, "schattenhand.png"), bilder=8, yaw=20, pitch=16, px=3.4, breite=70, unten=-14, oben=52, hintergrund=rgb("#4a4163"), boden=rgb("#b9a988"))
        film(s, V, ["windet"], os.path.join(o, "strang.png"), bilder=4, yaw=70, pitch=10, px=1.6, breite=300, unten=-30, oben=30, hintergrund=rgb("#4a4163"), boden=rgb("#4a4163"))
        film(t, V, ["windet"], os.path.join(o, "lichtstrang.png"), bilder=4, yaw=70, pitch=10, px=1.6, breite=300, unten=-30, oben=30, hintergrund=rgb("#4a4163"), boden=rgb("#4a4163"))


if __name__ == "__main__":
    main()
