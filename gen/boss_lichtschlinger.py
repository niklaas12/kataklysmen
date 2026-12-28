"""Der Lichtschlinger: hoher, schmaler Schatten mit ueberlangen Armen. Er traegt die goldene Sonnenmaske des Tempels, senkrecht
gespalten: Der Spalt ist sein Maul, die Haelften klappen wie Tueren auf. In der Brust sitzt das gestohlene Licht, zwei kleine Haende
halten es zu. An Guertel und Schultern haengen gestohlene Laternen, sie leuchten auf, je mehr Licht er gefressen hat.

    python gen/boss_lichtschlinger.py            schreibt Modell, Texturen, Animationen und Takte
    python gen/boss_lichtschlinger.py <ordner>   dazu Filmstreifen zur Kontrolle

Er versinkt in einer Schattenpfuetze und taucht woanders auf (versinken, unten, auftauchen) oder quillt aus dem Schatten des Torbalkens und
haengt dort kopfueber (quillt, haengt, spuckt, faellt, landet) und beugt sich zum Fressen ueber die Altaere (saugt, schluckt, verschluckt).
"""
import math
import os
import sys

from figur import *

P = {
    "p1": dict(leib="#241c3c", leib2="#120d20", rand="#7466ff", tuch="#1b1530", tuch2="#0b0814", riss=0.0, hell="#a99cff", dunkel="#5a48d8", gold="#e6b040", gold2="#a96a24", sprung=0),
    "p2": dict(leib="#211636", leib2="#100a1c", rand="#9a5cff", tuch="#1a1029", tuch2="#0a0611", riss=0.22, hell="#c9a6ff", dunkel="#7a3ee0", gold="#d29a34", gold2="#8d5520", sprung=1),
    "p3": dict(leib="#1c1029", leib2="#0b0611", rand="#ff9a4c", tuch="#170c1e", tuch2="#07040b", riss=0.42, hell="#ffe39a", dunkel="#ff8a3a", gold="#b98431", gold2="#74451b", sprung=2),
}


def v(n):
    return lambda d: d[n]


def saum(aussen=0):
    """Kalte Kontur: Vorn und hinten glimmt die aeussere Kante in Stuecken. So bleibt er im Dunkeln lesbar, ohne zu flimmern.
    aussen: 1 = seine Rechte (+x), -1 = seine Linke, 0 = beide Seiten."""
    def deko(s):
        if s.name not in ("vorn", "hinten") or s.w < 3:
            return
        r = 0 if s.name == "vorn" else s.w - 1
        for x in ((r,) if aussen > 0 else (s.w - 1 - r,) if aussen < 0 else (0, s.w - 1)):
            y = int(s.zufall.integers(0, 5))
            while y < s.h:
                n = int(s.zufall.integers(4, 10))
                for i in range(y, min(s.h, y + n)):
                    s.setze(x, i, s.v["rand"], 0.7)
                y += n + int(s.zufall.integers(4, 9))
    return deko


LEIB = Stoff(v("leib"), unten=v("leib2"), flecken=0.18, kante=0.0, adern=(v("hell"), v("dunkel"), v("riss"), 1.0), stufen=0.10)
RAND = LEIB.mit(deko=saum())
ARM = {1: LEIB.mit(deko=saum(1)), -1: LEIB.mit(deko=saum(-1))}
DUNKEL = Stoff(v("leib2"), unten="#07050d", flecken=0.12, kante=0.0, stufen=0.08)
TUCH = Stoff(v("tuch"), unten=v("tuch2"), flecken=0.2, kante=0.0, stufen=0.10)
GOLD = Stoff(v("gold"), unten=v("gold2"), flecken=0.18, kante=0.75, stufen=0.12)
BRONZE = Stoff("#b8693a", unten="#7a3f24", flecken=0.2, kante=0.6)
BLAU = Stoff("#2f4fc4", unten="#1d2f80", flecken=0.2, kante=0.5)
ZAHN = glatt("#efe6ff")
KRALLE = Stoff("#cfc4f2", unten="#7d6fc0", flecken=0.1, kante=0.3)
AUGE = glatt("#f1e8ff", 1.0)
SCHLUND = Stoff("#8a3dff", unten="#3a1090", flecken=0.4, kante=0.0, glut=0.9, skala=3)
KERN = Stoff("#fff4c8", unten="#ffc04e", flecken=0.4, kante=0.0, glut=1.0, skala=3)
GLANZ = Stoff("#ffffff", unten="#ffe28a", flecken=0.3, kante=0.0, glut=1.0, skala=3)
EISEN = Stoff("#4a5166", unten="#2b3040", flecken=0.2, kante=0.6)
FLAMME = glatt("#ffcf6e", 1.0)
SPLITTER = Stoff("#6f4bd0", unten="#2c1a66", flecken=0.35, kante=0.9, stufen=0.18)
PFUETZE = Stoff("#0a0712", unten="#050309", flecken=0.2, kante=0.0)


def fransen(s):
    """Zerfetzter Saum, die Spitzen glimmen."""
    if s.name in ("vorn", "hinten"):
        for x in range(s.w):
            t = (3, 6, 1, 4, 8, 2, 0, 5, 7, 3, 1, 6, 4, 0, 2, 5, 8, 3, 1, 4)[(x + s.w) % 20]
            t = min(t, s.h - 2)
            if t:
                s.weg(x, s.h - t, x, s.h - 1)
            if x % 2 == 0:
                s.setze(x, s.h - 1 - t, s.v["rand"], 0.6)
    elif s.name == "unten":
        s.weg(0, 0, s.w - 1, s.h - 1)


def rund(s):
    """Pfuetze: ausgefranster Rand mit violettem Saum."""
    if s.name not in ("oben", "unten"):
        s.weg(0, 0, s.w - 1, s.h - 1)
        return
    c = (s.w - 1) / 2
    for x in range(s.w):
        for y in range(s.h):
            d = math.hypot(x - c, y - c) / c + 0.10 * math.sin(5 * math.atan2(y - c, x - c)) + 0.05 * math.sin(9 * math.atan2(y - c, x - c) + 1)
            if d > 1.0:
                s.weg(x, y, x, y)
            elif d > 0.90:
                s.setze(x, y, s.v["rand"], 0.8)


def maske(rechts):
    """Vorderseite einer Maskenhaelfte: Brauenbogen, blaues Emaille, ab Phase 2 Spruenge."""
    def deko(s):
        if s.name != "vorn":
            return
        # Bildspalte 0 liegt, vom Betrachter aus, links. Bei der rechten Haelfte (seine rechte) ist aussen links
        aus = lambda i: i if rechts else s.w - 1 - i
        for i in range(1, s.w - 1):
            s.setze(aus(i), 2, "#2f4fc4")
            if i < s.w - 2:
                s.setze(aus(i), 3, "#2f4fc4")
        for i, y in ((1, 7), (2, 6), (3, 6), (4, 6), (5, 7), (6, 8)):
            s.setze(aus(i), y, "#7a4a1c")
        for i, y in ((2, 13), (3, 14), (4, 15), (5, 16)):
            s.setze(aus(i), y, s.v["gold2"])
        if s.v["sprung"] >= 1:
            for i, y in ((6, 4), (5, 5), (5, 11), (4, 12), (4, 13), (3, 14)):
                s.setze(aus(i), y, "#1a1026")
        if s.v["sprung"] >= 2:
            for i, y in ((1, 9), (1, 10), (2, 11), (3, 11), (2, 16), (1, 17), (6, 12), (6, 13)):
                s.setze(aus(i), y, "#ffb04a", 1.0)
    return deko


# Laternen: Aufhaengung (x, y, z), Laenge der Kette
LATERNEN = [(9.5, 37, -5, 5), (-9.5, 37, -5, 9), (6, 34, 6, 7), (-6.5, 34, 6, 4), (12, 63, 6, 6), (-12, 63, 6, 10)]
STREIFEN = [(-5, -5, 16, -14), (5, -5, 20, 14), (-8, 1, 20, -76), (8, 1, 17, 76), (-4.5, 5, 21, -166), (4.5, 5, 18, 166)]


def baue():
    f = Figur("lichtschlinger", sicht=(9, 10))
    k, q = f.k, f.q
    k("root")
    k("pfuetze", None, (0, 0, 0))                                  # nicht am Koerper: Er zerfliesst in sie hinein
    q("pfuetze", (-15, 0, -15), (30, 1, 30), PFUETZE.mit(deko=rund))

    k("huefte", "root", (0, 36, 0))
    q("huefte", (-6, 30, -5), (12, 10, 10), RAND)
    q("huefte", (-7, 36, -6), (14, 3, 12), BRONZE)                 # Guertel
    q("huefte", (-2, 35, -7), (4, 5, 2), GOLD)
    for i, (x, z, h, w) in enumerate(STREIFEN):
        a, b = "tu%d" % i, "tv%d" % i
        k(a, "huefte", (x, 34, z), (0, w, 0))
        q(a, (x - 4.5, 34 - h, z - 1), (9, h, 2), TUCH)
        k(b, a, (x, 34 - h, z))
        q(b, (x - 4, 34 - h - 12, z - 0.5), (8, 12, 1), TUCH.mit(deko=fransen))

    k("rumpf", "huefte", (0, 39, 0))
    q("rumpf", (-4, 38, -3), (8, 11, 7), RAND)
    for y in (40, 44):                                             # Wirbel und Rippenansatz
        q("rumpf", (-6, y, -4), (12, 2, 9), DUNKEL)

    k("brust", "rumpf", (0, 48, 0))
    q("brust", (-10, 47, 0), (20, 20, 7), RAND)
    q("brust", (-10, 47, -6), (4, 18, 6), ARM[-1])
    q("brust", (6, 47, -6), (4, 18, 6), ARM[1])
    q("brust", (-6, 47, -6), (12, 3, 6), LEIB)
    q("brust", (-6, 61, -6), (12, 5, 6), LEIB)
    q("brust", (-6, 50, -1), (12, 11, 1), Stoff("#ffb04a", unten="#b5541c", flecken=0.5, kante=0.0, glut=0.6, skala=3))
    q("brust", (-15, 63, -5), (30, 7, 11), LEIB)
    q("brust", (-11, 66, -7), (22, 3, 3), GOLD)                    # Kragen
    q("brust", (-3, 64, -8), (6, 6, 2), BLAU)
    for s in (-1, 1):                                              # Mantel aus Schattensplittern
        for x, y, z, h, a, b in ((14, 66, 3, 15, 22, 38), (12, 67, -2, 11, -8, 30), (16, 62, 1, 13, 10, 66), (10, 66, 6, 13, 42, 20)):
            q("brust", (s * x - 2.5, y, z - 1.5), (5, h - 4, 3), ARM[s], dreh=(-a, 0, -s * b), um=(s * x, y, z))
            q("brust", (s * x - 1.5, y + h - 4, z - 1), (3, 5, 2), DUNKEL, dreh=(-a, 0, -s * b), um=(s * x, y, z))
    k("cape", "brust", (0, 66, 7))
    q("cape", (-11, 44, 6), (22, 23, 2), TUCH)
    k("cape2", "cape", (0, 45, 7))
    q("cape2", (-10, 20, 6.5), (20, 25, 1), TUCH.mit(deko=fransen))

    # Das gestohlene Licht, davor die kleinen Haende
    k("kern", "brust", (0, 55, -4))
    q("kern", (-3.5, 51.5, -7), (7, 7, 7), KERN)
    q("kern", (-2, 50, -5), (4, 10, 4), KERN)
    q("kern", (-5, 53, -5), (10, 4, 4), KERN)
    k("schwach_kern", "brust", (0, 55, -5))
    q("schwach_kern", (-4.5, 50.5, -9), (9, 9, 9), GLANZ, dreh=(0, 0, 45), um=(0, 55, -5))
    for i in range(4):
        w = i * 90 + 45
        q("schwach_kern", (-1, 60, -7), (2, 7, 2), GLANZ, dreh=(0, 0, w), um=(0, 55, -6))
    for n, s in (("r", 1), ("l", -1)):
        a, b, h = "ka_" + n, "kb_" + n, "kh_" + n
        k(a, "brust", (8 * s, 61, -6))
        q(a, (8 * s - 1.5, 51, -7.5), (3, 11, 3), LEIB)
        k(b, a, (8 * s, 51, -6))
        q(b, (8 * s - 1, 42, -7), (2, 10, 2), LEIB)
        k(h, b, (8 * s, 42, -6))
        q(h, (8 * s - 2.5, 38, -7), (5, 5, 2), LEIB)
        for j in (-2, 0, 2):
            q(h, (8 * s + j - 0.5, 32, -6.5), (1, 7, 1), KRALLE)

    # Hals und Schaedel, darueber die beiden Maskenhaelften
    k("hals", "brust", (0, 68, -1))
    q("hals", (-3, 66, -4), (6, 9, 6), LEIB)
    k("blick", "hals", (0, 74, -2))
    k("kopf", "blick", (0, 74, -2))
    q("kopf", (-5, 72, -6), (10, 16, 9), DUNKEL)
    q("kopf", (-3, 73, -8), (6, 14, 3), SCHLUND)
    for y in (74, 78, 82):
        q("kopf", (-5, y, -9), (2, 2, 3), ZAHN)
        q("kopf", (3, y + 2, -9), (2, 2, 3), ZAHN)
    for x, y, z, b, h, a, w in ((-3, 85, 0, 6, 13, 46, 0), (-6, 80, 1, 5, 11, 66, 24), (1, 80, 1, 5, 11, 66, -24), (-3, 76, 2, 6, 9, 88, 0)):
        q("kopf", (x, y, z), (b, h - 4, 3), RAND, dreh=(a, 0, w), um=(x + b / 2, y, z + 1.5))
        q("kopf", (x + 1, y + h - 4, z + 0.5), (b - 2, 4, 2), DUNKEL, dreh=(a, 0, w), um=(x + b / 2, y, z + 1.5))
    k("kiefer", "kopf", (0, 74, -4))
    q("kiefer", (-4, 68, -8), (8, 6, 8), DUNKEL)
    for x in (-3, -1, 1):
        q("kiefer", (x, 73, -8), (1, 2, 1), ZAHN)
    for n, s in (("r", 1), ("l", -1)):
        a = "maske_" + n
        k(a, "kopf", (8 * s, 79, 2))
        x0 = 0 if s > 0 else -9
        q(a, (x0, 70, -12), (9, 20, 3), GOLD.mit(deko=maske(s > 0)))
        q(a, (8 if s > 0 else -10, 71, -10), (2, 18, 8), GOLD)
        q(a, (0 if s > 0 else -8, 88, -10), (8, 2, 6), GOLD)
        q(a, (1 if s > 0 else -8, 69, -11), (7, 2, 5), BRONZE)
        # Auge: dunkle Hoehle, darin ein schraeger, heller Spalt
        q(a, (2 if s > 0 else -7, 80, -12.6), (5, 4, 1), DUNKEL)
        q(a, (2.5 if s > 0 else -6.5, 81, -13), (4, 2, 1), AUGE, dreh=(0, 0, -14 * s), um=(4.5 * s, 82, -13))
        # Zaehne an der Naht, von beiden Seiten versetzt
        for y in range(71, 88, 4):
            q(a, (-1 if s > 0 else 0, y + (0 if s > 0 else 2), -11.5), (1, 2, 2), ZAHN)
        # Strahlen: je Haelfte fuenf, wie eine halbe Sonne
        for w, lang, br in ((14, 10, 4), (44, 8, 4), (74, 11, 5), (104, 7, 4), (134, 9, 4)):
            q(a, (-br / 2, 90, -10), (br, lang - 3, 2), GOLD if lang > 8 else BRONZE, dreh=(0, 0, -w * s), um=(0, 80, -9))
            q(a, (-br / 2 + 1, 90 + lang - 3, -10), (br - 2, 3, 2), BRONZE, dreh=(0, 0, -w * s), um=(0, 80, -9))

    # Ueberlange Arme mit Krallen
    for n, s in (("r", 1), ("l", -1)):
        a, b, h, c = "arm_" + n, "unterarm_" + n, "hand_" + n, "krallen_" + n
        k(a, "brust", (15 * s, 66, 0))
        q(a, (15 * s - 3, 44, -3), (6, 24, 6), ARM[s])
        k(b, a, (15 * s, 45, 0))
        q(b, (15 * s - 2.5, 20, -2.5), (5, 26, 5), ARM[s])
        q(b, (15 * s - 3.5, 23, -3.5), (7, 4, 7), GOLD)
        q(b, (15 * s - 3.5, 40, -3.5), (7, 2, 7), BRONZE)
        k(h, b, (15 * s, 20, 0))
        q(h, (15 * s - 3.5, 13, -3.5), (7, 8, 7), ARM[s])
        k(c, h, (15 * s, 14, 0))
        for i, z in enumerate((-3.5, -0.5, 2.5)):
            q(c, (15 * s - 1 + s * 1.5, 5, z - 0.5), (2, 10, 2), LEIB)
            q(c, (15 * s - 0.5 + s * 1.5, -1, z), (1, 7, 1), KRALLE)
        q(c, (15 * s - 1 - s * 3, 7, -1), (2, 8, 2), LEIB)
        q(c, (15 * s - 0.5 - s * 3, 2, -0.5), (1, 6, 1), KRALLE)

    # Gestohlene Laternen
    for i, (x, y, z, l) in enumerate(LATERNEN):
        a = "lat%d" % i
        k(a, "huefte" if i < 4 else "brust", (x, y, z))
        q(a, (x - 0.5, y - l, z - 0.5), (1, l, 1), EISEN)
        q(a, (x - 2, y - l - 2, z - 2), (4, 2, 4), EISEN)
        q(a, (x - 3, y - l - 9, z - 3), (6, 1, 6), EISEN)
        for u in (-3, 2):
            for w in (-3, 2):
                q(a, (x + u, y - l - 8, z + w), (1, 6, 1), EISEN)
        q(a, (x - 2, y - l - 8, z - 2), (4, 6, 4), Stoff("#23202e", unten="#14121c", flecken=0.2))
        k("licht%d" % i, a, (x, y - l - 5, z))
        q("licht%d" % i, (x - 2.4, y - l - 7.6, z - 2.4), (4.8, 5.2, 4.8), FLAMME)

    # Schattenhaut (Aufgabe Debuffen): Splitter wie Amethyst
    k("panzer_brust", "brust", (0, 58, 0))
    for x, y, z, b, h, t, w in ((-12, 48, -10, 10, 18, 6, 8), (2, 46, -11, 11, 19, 6, -9), (-5, 52, -12, 10, 14, 5, 0), (-16, 62, -8, 12, 10, 14, 12), (4, 62, -8, 12, 10, 14, -12)):
        q("panzer_brust", (x, y, z), (b, h, t), SPLITTER, dreh=(0, 0, w))
    k("panzer_kopf", "kopf", (0, 80, 0))
    for x, y, z, b, h, t, w in ((-7, 70, -15, 6, 16, 5, 7), (1, 72, -15, 7, 15, 5, -8), (-4, 84, -14, 8, 11, 8, 3)):
        q("panzer_kopf", (x, y, z), (b, h, t), SPLITTER, dreh=(0, 0, w))
    for n, s in (("r", 1), ("l", -1)):
        k("panzer_arm_" + n, "arm_" + n, (15 * s, 55, 0))
        q("panzer_arm_" + n, (15 * s - 5, 46, -5), (10, 18, 10), SPLITTER, dreh=(0, 0, 6 * s))
        k("panzer_unterarm_" + n, "unterarm_" + n, (15 * s, 33, 0))
        q("panzer_unterarm_" + n, (15 * s - 4.5, 26, -4.5), (9, 14, 9), SPLITTER, dreh=(0, 0, -5 * s))

    # Ab Phase 3 bricht das Licht aus ihm heraus
    k("p3_licht", "brust", (0, 57, 0))
    for x, y, z, h, a, b in ((7, 62, -3, 14, -30, -50), (-7, 60, -3, 12, -26, 58), (4, 50, -6, 11, -70, -30), (-5, 49, -6, 10, -74, 30), (0, 64, 6, 13, 50, 6)):
        q("p3_licht", (x - 1, y, z - 1), (2, h, 2), GLANZ, dreh=(a, 0, b), um=(x, y, z))

    for i in range(len(STREIFEN)):
        f.feder("tu%d" % i, 18, steif=0.14, schwere=0.5, bremse=0.16, wind=1.2, hoechstens=36, seite=0.5)
        f.feder("tv%d" % i, 14, steif=0.07, schwere=0.5, bremse=0.12, wind=2.2, hoechstens=44, seite=0.5)
    f.feder("cape", 22, steif=0.12, schwere=0.5, wind=1.0, hoechstens=30, seite=0.4)
    f.feder("cape2", 24, steif=0.07, schwere=0.5, bremse=0.13, wind=1.8, hoechstens=38, seite=0.4)
    for i in range(len(LATERNEN)):
        f.feder("lat%d" % i, 14, steif=0.02, schwere=0.9, bremse=0.07, wind=0.6, hoechstens=70)
    return f


# ---------------------------------------------------------------------------- Haltungen

def maul(w, kiefer=None):
    """Maske auf: w = Winkel jeder Haelfte."""
    return dict(maske_r=(0, w, 0), maske_l=(0, -w, 0), kiefer=(w * 0.55 if kiefer is None else kiefer, 0, 0))


# Leicht vorgebeugt, die Arme haengen fast bis zum Boden, die Krallen gespreizt
STAND = dict(root=dict(p=(0, 2, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.0), huefte=(0, 0, 0), rumpf=(8, 0, 0), brust=(12, 0, 0), hals=(6, 0, 0), kopf=(-20, 0, 0),
             arm_r=(-10, 0, 12), unterarm_r=(-24, 0, -8), hand_r=(8, 0, 0), krallen_r=(0, 0, 10),
             arm_l=(-10, 0, -12), unterarm_l=(-24, 0, 8), hand_l=(8, 0, 0), krallen_l=(0, 0, -10), **maul(4))


def stand(**kw):
    d = dict(STAND)
    d.update(kw)
    return d


def beide(arm=None, unterarm=None, hand=None, krallen=None):
    """Beide Arme spiegelgleich (Werte fuer rechts)."""
    d = {}
    for n, w in (("arm", arm), ("unterarm", unterarm), ("hand", hand), ("krallen", krallen)):
        if w is not None:
            d[n + "_r"], d[n + "_l"] = w, (w[0], -w[1], -w[2])
    return d


# Kopfueber am Balken: Er dreht sich wie ein Korkenzieher, das Gesicht schaut wieder nach vorn, die Pfuetze klebt oben.
# HOCH = so weit haengen die Fuesse dann ueber dem Ort des Bosses
HOCH = 86
WEG = dict(p=(0, 0, 0), s=0.02)                                     # Pfuetze unsichtbar klein
OBEN = dict(p=(0, HOCH, 0), s=0.02)
NICHTS = 0.01                                                      # so klein ist der Koerper, solange er im Schatten steckt
KOPFUEBER = dict(root=dict(p=(0, HOCH, 0), d=(180, 180, 0), s=1.0), pfuetze=dict(p=(0, HOCH, 0), s=1.15))


def platt(breit, hoch, dreh=0.0):
    """Der ganze Koerper zerfliesst: breit und flach."""
    return dict(p=(0, 0, 0), d=(0, dreh, 0), s=(breit, hoch, breit))


def bewege(f):
    def clip(name, *a, **kw):
        return f.clip(name, *a, **kw)

    def atmen(c, dauer=None):
        c.welle("rumpf", "d", 0, 1.6, dauer=dauer, versatz=0.1).welle("brust", "d", 0, 2.4, dauer=dauer, versatz=0.2).welle("kopf", "d", 0, 2.4, dauer=dauer, versatz=0.42)

    c = clip("ruhe", 64, True)
    c.pose(0, **STAND)
    atmen(c)
    c.welle("root", "p", 1, 1.3, dauer=64, mitte=1.0)
    c.welle("kopf", "d", 2, 6, dauer=64, versatz=0.3).welle("kopf", "d", 1, 6, dauer=64).welle("maske_r", "d", 1, 3, dauer=32, mitte=2).welle("maske_l", "d", 1, -3, dauer=32, mitte=-2)
    c.welle("arm_r", "d", 0, 4, versatz=0.2).welle("arm_l", "d", 0, 4, versatz=0.6).welle("unterarm_r", "d", 0, 5, versatz=0.35).welle("unterarm_l", "d", 0, 5, versatz=0.75)
    c.welle("krallen_r", "d", 2, 9, dauer=32, versatz=0.1).welle("krallen_l", "d", 2, -9, dauer=32, versatz=0.45)

    # Gleiten: weit vorgebeugt, ein Arm greift voraus, der andere schleift
    c = clip("gehen", 36, True, werte={"tempo": round(36 / 36 / 16 * 2.6, 4)})
    c.pose(0, **stand(huefte=(12, 0, 0), rumpf=(16, 0, 0), brust=(16, 0, 0), kopf=(-44, 0, 0), arm_r=(-50, 0, 16), arm_l=(-50, 0, -16), unterarm_r=(-30, 0, -6), unterarm_l=(-30, 0, 6)))
    c.welle("arm_r", "d", 0, 38, versatz=0.0).welle("arm_l", "d", 0, 38, versatz=0.5).welle("unterarm_r", "d", 0, 18, versatz=0.22).welle("unterarm_l", "d", 0, 18, versatz=0.72)
    c.welle("hand_r", "d", 0, 22, versatz=0.3).welle("hand_l", "d", 0, 22, versatz=0.8).welle("brust", "d", 1, 12, versatz=0.3).welle("huefte", "d", 1, 7, versatz=0.55).welle("kopf", "d", 1, 9, versatz=0.8).welle("root", "p", 1, 1.4, dauer=18, mitte=1.4)
    c.welle("kopf", "d", 2, 6, versatz=0.1)

    # Krallenhieb: zwei Schwuenge, zwischen beiden setzt er nach
    c = clip("krallen", 62, marken={"treffer1": 17, "setzt": 22, "treffer2": 35}, orte={"treffer1": ("krallen_r", (16, 2, 0)), "treffer2": ("krallen_l", (-16, 2, 0))})
    c.pose(0, **STAND)
    c.pose(12, "aus", **stand(huefte=(-6, 20, 0), rumpf=(-4, 18, 0), brust=(-8, 26, 0), kopf=(-6, -44, 0), arm_r=(-140, 0, 50), unterarm_r=(-40, 0, 0), hand_r=(-20, 0, 0), krallen_r=(0, 0, 26), arm_l=(-40, 0, -14), unterarm_l=(-50, 0, 0), **maul(16)))
    c.pose(17, "ein", **stand(huefte=(10, -14, 0), rumpf=(14, -12, 0), brust=(16, -22, 0), kopf=(-34, 30, 0), arm_r=(-64, 0, -6), unterarm_r=(-6, 0, 0), hand_r=(16, 0, 0), krallen_r=(0, 0, -6), arm_l=(20, 0, -40), unterarm_l=(-30, 0, 0), **maul(24)))
    c.pose(21, "aus", **stand(huefte=(8, -22, 0), rumpf=(12, -18, 0), brust=(14, -30, 0), kopf=(-30, 40, 0), arm_r=(-20, 0, -26), unterarm_r=(-20, 0, 0), arm_l=(-60, 0, -60), unterarm_l=(-50, 0, 0), **maul(12)))
    c.pose(30, "aus", **stand(huefte=(-4, -24, 0), rumpf=(-4, -18, 0), brust=(-8, -28, 0), kopf=(-8, 46, 0), arm_l=(-146, 0, -48), unterarm_l=(-40, 0, 0), hand_l=(-20, 0, 0), krallen_l=(0, 0, -26), arm_r=(10, 0, 24), unterarm_r=(-40, 0, 0), **maul(20)))
    c.pose(35, "ein", **stand(huefte=(16, 14, 0), rumpf=(18, 14, 0), brust=(20, 24, 0), kopf=(-44, -34, 0), arm_l=(-66, 0, 8), unterarm_l=(-4, 0, 0), hand_l=(18, 0, 0), krallen_l=(0, 0, 6), arm_r=(24, 0, 44), unterarm_r=(-24, 0, 0), **maul(34)))
    c.pose(42, "aus", **stand(huefte=(14, 20, 0), rumpf=(16, 16, 0), brust=(16, 30, 0), kopf=(-36, -36, 0), arm_l=(-24, 0, 26), unterarm_l=(-20, 0, 0), arm_r=(16, 0, 36))).pose(62, **STAND)

    # Schattenhaende: beide Arme in die eigene Pfuetze gestossen, dann reisst er sie hoch
    c = clip("haende", 68, marken={"greift": 14, "reisst": 44}, orte={"greift": ("krallen_r", (15, 0, 0))})
    c.pose(0, **STAND)
    c.pose(8, "aus", **stand(huefte=(-6, 0, 0), rumpf=(-6, 0, 0), brust=(-8, 0, 0), kopf=(-10, 0, 0), **beide((-150, 0, 20), (-40, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(20)))
    tief = stand(pfuetze=dict(p=(0, 0, 0), s=1.5), huefte=(30, 0, 0), rumpf=(28, 0, 0), brust=(24, 0, 0), kopf=(-70, 0, 0), **beide((-70, 0, 8), (-4, 0, 0), (12, 0, 0), (0, 0, 0)), **maul(10))
    c.pose(14, "ein", **tief).pose(39, **dict(tief, huefte=(33, 0, 0), brust=(28, 0, 0)))
    c.pose(44, "schnapp", **stand(huefte=(2, 0, 0), rumpf=(0, 0, 0), brust=(-4, 0, 0), kopf=(-20, 0, 0), **beide((-120, 0, 34), (-50, 0, 0), (-30, 0, 0), (0, 0, -8)), **maul(40)))
    c.pose(52, "aus", brust=(-6, 0, 0)).pose(68, **STAND)
    c.zittern("brust", 1.4, 15, 41, saat=4)

    # Verschlingen: Die Maske klappt auf, er zieht alles zu sich und schnappt zu
    c = clip("verschlingen", 92, marken={"sog": 20, "biss": 66}, orte={"sog": ("kopf", (0, 80, -9)), "biss": ("kopf", (0, 78, -14))})
    c.pose(0, **STAND)
    c.pose(12, "aus", **stand(huefte=(-8, 0, 0), rumpf=(-8, 0, 0), brust=(-14, 0, 0), kopf=(4, 0, 0), **beide((-30, 0, 40), (-70, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(6)))
    zieht = stand(huefte=(14, 0, 0), rumpf=(14, 0, 0), brust=(14, 0, 0), hals=(20, 0, 0), kopf=(-54, 0, 0), **beide((-64, 0, 62), (-40, 0, 0), (-20, 0, 0), (0, 0, 28)), **maul(96, 44))
    c.pose(20, "schnapp", **zieht).pose(60, **dict(zieht, huefte=(8, 0, 0), brust=(8, 0, 0), kopf=(-46, 0, 0)))
    c.pose(66, "ein", **stand(huefte=(26, 0, 0), rumpf=(24, 0, 0), brust=(20, 0, 0), hals=(30, 0, 0), kopf=(-64, 0, 0), **beide((-74, 0, -4), (-40, 0, -30), (20, 0, 0), (0, 0, -10)), **maul(0, 0)))
    c.pose(70, "aus", kopf=(-54, 0, 0)).pose(74, kopf=(-60, 8, 0)).pose(78, kopf=(-56, -8, 0)).pose(92, **STAND)
    c.zittern("kopf", 2.6, 20, 62, saat=6).zittern("brust", 1.2, 20, 62, saat=7).welle("krallen_r", "d", 2, 12, dauer=10, von=20, bis=62).welle("krallen_l", "d", 2, -12, dauer=10, von=20, bis=62)

    # Dunkelheitspuls: kruemmt sich um den Kern, dann schlaegt die Dunkelheit heraus
    c = clip("puls", 54, marken={"los": 24})
    c.pose(0, **STAND)
    c.pose(14, "aus", **stand(huefte=(14, 0, 0), rumpf=(26, 0, 0), brust=(30, 0, 0), kopf=(10, 0, 0), **beide((-70, 0, -12), (-96, 0, -30), (-30, 0, 0), (0, 0, 0)), **maul(0, 0)))
    c.pose(20, brust=(34, 0, 0), kopf=(14, 0, 0))
    c.pose(24, "schnapp", **stand(huefte=(-8, 0, 0), rumpf=(-12, 0, 0), brust=(-22, 0, 0), kopf=(-4, 0, 0), **beide((-40, 0, 92), (-20, 0, 0), (0, 0, 0), (0, 0, 30)), **maul(52)))
    c.pose(38, "aus", brust=(-18, 0, 0)).pose(54, **STAND)
    c.zittern("brust", 2.0, 10, 23, saat=8)

    # Versinken: Er streckt sich, faellt in sich zusammen und zerfliesst in seine Pfuetze. unten = nur sie ist noch da und kriecht weiter
    c = clip("versinken", 30, marken={"weg": 26})
    schmal = stand(huefte=(0, 0, 0), rumpf=(0, 0, 0), brust=(0, 0, 0), hals=(0, 0, 0), kopf=(-4, 0, 0), **beide((-168, 0, 16), (-14, 0, 0), (0, 0, 0), (0, 0, 0)), **maul(8))
    c.pose(0, **STAND)
    c.pose(8, "aus", **dict(schmal, root=dict(p=(0, 4, 0), d=(0, 0, 0), s=(0.92, 1.12, 0.92)), pfuetze=dict(p=(0, 0, 0), s=1.3)))
    c.pose(20, "ein", **dict(schmal, root=platt(1.35, 0.10, 120), pfuetze=dict(p=(0, 0, 0), s=1.7)))
    c.pose(24, "aus", **dict(schmal, root=platt(1.3, 0.01, 150), pfuetze=dict(p=(0, 0, 0), s=1.5)))
    c.pose(26, **dict(schmal, root=platt(NICHTS, NICHTS, 160), pfuetze=dict(p=(0, 0, 0), s=1.2))).pose(30, "ein", **dict(schmal, root=platt(NICHTS, NICHTS, 170), pfuetze=dict(p=(0, 0, 0), s=1.2)))
    c = clip("unten", 20, True)
    c.pose(0, **dict(schmal, root=platt(NICHTS, NICHTS), pfuetze=dict(p=(0, 0, 0), s=1.2)))
    c.welle("pfuetze", "d", 1, 26, dauer=20).welle("pfuetze", "s", 0, 0.22, dauer=10, mitte=0.1).welle("pfuetze", "s", 2, 0.22, dauer=10, versatz=0.5, mitte=0.1)

    # Auftauchen: schiesst mit offenem Maul nach oben aus dem Boden
    c = clip("auftauchen", 50, marken={"bricht": 6, "steht": 30})
    c.pose(0, **dict(schmal, root=platt(NICHTS, NICHTS, -120), pfuetze=dict(p=(0, 0, 0), s=1.3)))
    c.pose(4, "gerade", **dict(schmal, root=platt(1.1, 0.10, -90), pfuetze=dict(p=(0, 0, 0), s=1.7), kopf=(-40, 0, 0), **maul(60, 30)))
    c.pose(10, "aus", **dict(schmal, root=dict(p=(0, 14, 0), d=(0, 0, 0), s=(0.86, 1.18, 0.86)), pfuetze=dict(p=(0, 0, 0), s=1.6), kopf=(-76, 0, 0), **maul(96, 46)))
    c.pose(16, **dict(schmal, root=dict(p=(0, 14, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.4), kopf=(-70, 0, 0), **maul(20, 0)))
    c.pose(24, "ein", **stand(huefte=(18, 0, 0), rumpf=(20, 0, 0), brust=(20, 0, 0), kopf=(-50, 0, 0), **beide((-50, 0, 34), (-40, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(10)))
    c.pose(50, **STAND)

    # Am Balken: Er quillt aus dem Schatten an der Unterseite und haengt dann kopfueber
    haengt = dict(stand(huefte=(-6, 0, 0), rumpf=(-10, 0, 0), brust=(-14, 0, 0), hals=(-10, 0, 0), kopf=(-34, 0, 0), **beide((-160, 0, -36), (-20, 0, 14), (0, 0, 0), (0, 0, 20)), **maul(16)), **KOPFUEBER)

    def oben(breit, hoch, dreh=0.0):
        return dict(p=(0, HOCH, 0), d=(180, 180 + dreh, 0), s=(breit, hoch, breit))

    def quillt(c, t, danach):
        """Ab Tick t (dort noch unsichtbar) quillt er in 12 Ticks aus dem Balken und haengt nach 18 in der Haltung danach."""
        c.pose(t, "gerade", **dict(schmal, root=oben(NICHTS, NICHTS, -120), pfuetze=OBEN))
        c.pose(t + 3, "aus", **dict(schmal, root=oben(1.2, 0.02, -100), pfuetze=dict(p=(0, HOCH, 0), s=1.6)))
        c.pose(t + 12, "aus", **dict(schmal, root=oben(0.88, 1.12), pfuetze=dict(p=(0, HOCH, 0), s=1.5), **dict(maul(70, 30), kopf=(-60, 0, 0))))
        c.pose(t + 18, **danach)

    c = clip("quillt", 20, marken={"haengt": 12})
    quillt(c, 0, haengt)

    c = clip("haengt", 56, True, werte={"tief": HOCH / 16})
    c.pose(0, **haengt)
    atmen(c, 56)
    c.welle("huefte", "d", 2, 5, dauer=56).welle("brust", "d", 2, 6, dauer=56, versatz=0.15).welle("kopf", "d", 2, 8, dauer=56, versatz=0.4).welle("arm_r", "d", 0, 10, dauer=56, versatz=0.2).welle("arm_l", "d", 0, 10, dauer=56, versatz=0.6)
    c.welle("krallen_r", "d", 2, 12, dauer=28).welle("krallen_l", "d", 2, -12, dauer=28, versatz=0.4).welle("maske_r", "d", 1, 8, dauer=28, mitte=4).welle("maske_l", "d", 1, -8, dauer=28, mitte=-4)

    # Vom Balken spuckt er Dunkelheit
    c = clip("spuckt", 24, marken={"los": 9}, orte={"los": ("kopf", (0, 80, -12))})
    c.pose(0, **haengt).pose(6, "aus", **dict(haengt, brust=(-30, 0, 0), **maul(30)))
    c.pose(9, "ein", **dict(haengt, brust=(4, 0, 0), kopf=(-50, 0, 0), **maul(84, 40))).pose(24, **haengt)

    # Sturz: laesst los, dreht sich in der Luft und schlaegt mit beiden Klauen auf
    c = clip("faellt", 30, marken={"los": 14})
    c.pose(0, **haengt).pose(10, "aus", **dict(haengt, huefte=(20, 0, 0), rumpf=(20, 0, 0), **maul(60, 30)))
    c.pose(16, "ein", **dict(schmal, root=dict(p=(0, HOCH * 0.6, 0), d=(120, 120, 0), s=(0.85, 1.15, 0.85)), pfuetze=OBEN))
    c.pose(24, "aus", **stand(root=dict(p=(0, 10, 0), d=(16, 0, 0), s=1.0), pfuetze=WEG, huefte=(-10, 0, 0), rumpf=(-14, 0, 0), brust=(-18, 0, 0), kopf=(-20, 0, 0), **beide((-160, 0, 30), (-40, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(70)))
    c.pose(30, brust=(-20, 0, 0))

    c = clip("landet", 64, marken={"treffer": 3, "frei": 44}, orte={"treffer": ("krallen_r", (15, 0, 0))})
    c.pose(0, **stand(root=dict(p=(0, 6, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=0.6), huefte=(-6, 0, 0), rumpf=(-10, 0, 0), brust=(-14, 0, 0), kopf=(-20, 0, 0), **beide((-160, 0, 26), (-30, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(70)))
    unten = stand(root=dict(p=(0, -12, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.7), huefte=(40, 0, 0), rumpf=(34, 0, 0), brust=(22, 0, 0), kopf=(-80, 0, 0), **beide((-58, 0, 58), (-30, 0, -44), (10, 0, 0), (0, 0, 12)), **maul(30))
    c.pose(3, "ein", **unten).pose(6, "aus", huefte=(36, 0, 0)).pose(9, **unten)
    c.pose(20, huefte=(38, 6, 0), kopf=(-74, 10, 0)).pose(32, huefte=(42, -6, 0), kopf=(-82, -10, 0)).pose(44, **unten).pose(64, **STAND)
    c.zittern("brust", 2.0, 12, 42, saat=9)

    # Schattenspeere: zieht sie aus dem eigenen Leib und schleudert sie
    c = clip("speere", 52, marken={"los": 25}, orte={"los": ("krallen_r", (15, 2, 0))})
    c.pose(0, **STAND)
    c.pose(9, "aus", **stand(rumpf=(14, 0, 0), brust=(20, 0, 0), kopf=(-26, 0, 0), arm_r=(-60, 0, -30), unterarm_r=(-90, 0, -30), arm_l=(-30, 0, -20), unterarm_l=(-60, 0, 0), **maul(10)))
    c.pose(19, "aus", **stand(huefte=(-8, 24, 0), rumpf=(-8, 16, 0), brust=(-14, 28, 0), kopf=(0, -48, 0), arm_r=(-172, 0, 40), unterarm_r=(-50, 0, 0), hand_r=(-30, 0, 0), arm_l=(-80, 0, -10), unterarm_l=(-20, 0, 0), **maul(24)))
    c.pose(25, "ein", **stand(huefte=(14, -16, 0), rumpf=(14, -12, 0), brust=(20, -24, 0), kopf=(-44, 34, 0), arm_r=(-82, 0, -4), unterarm_r=(-4, 0, 0), hand_r=(10, 0, 0), krallen_r=(0, 0, 30), arm_l=(30, 0, -36), unterarm_l=(-40, 0, 0), **maul(44)))
    c.pose(32, "aus", brust=(22, -30, 0), arm_r=(-34, 0, -20)).pose(52, **STAND)

    # Schere: beide Arme schnellen gekreuzt vor, dann noch einmal gerade
    c = clip("schere", 68, marken={"eins": 24, "zwei": 42, "r": 24, "l": 24}, orte={"r": ("krallen_r", (16, 2, 0)), "l": ("krallen_l", (-16, 2, 0))})
    c.pose(0, **STAND)
    weit = stand(huefte=(-10, 0, 0), rumpf=(-10, 0, 0), brust=(-18, 0, 0), kopf=(0, 0, 0), **beide((-120, 0, 88), (-50, 0, 0), (-30, 0, 0), (0, 0, 26)), **maul(20))
    zu = stand(huefte=(16, 0, 0), rumpf=(18, 0, 0), brust=(20, 0, 0), kopf=(-46, 0, 0), **beide((-84, 0, -30), (-2, 0, 0), (8, 0, 0), (0, 0, 20)), **maul(44))
    c.pose(14, "aus", **weit).pose(20, brust=(-22, 0, 0)).pose(24, "schnapp", **zu).pose(29, **zu)
    c.pose(37, "aus", **dict(weit, brust=(-12, 0, 0))).pose(39, brust=(-16, 0, 0)).pose(42, "schnapp", **dict(zu, **beide((-90, 0, 8), (-2, 0, 0), (8, 0, 0), (0, 0, 20)))).pose(50, brust=(22, 0, 0)).pose(68, **STAND)

    # Lichtfaecher: speit gestohlenes Licht in Bahnen aus, zweimal versetzt
    c = clip("faecher", 88, marken={"eins": 30, "zwei": 52, "maul": 30}, orte={"maul": ("kopf", (0, 79, -12))})
    c.pose(0, **STAND)
    c.pose(12, "aus", **stand(huefte=(10, 0, 0), rumpf=(18, 0, 0), brust=dict(d=(22, 0, 0), s=1.0), kopf=(-20, 0, 0), **beide((-60, 0, -8), (-90, 0, -20), (0, 0, 0), (0, 0, 0)), **maul(0, 0)))
    c.pose(24, "aus", **stand(huefte=(-10, 0, 0), rumpf=(-12, 0, 0), brust=dict(d=(-18, 0, 0), s=(1.12, 1.05, 1.16)), kopf=(-6, 0, 0), **beide((-10, 0, 50), (-60, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(12)))
    speit = stand(huefte=(16, 0, 0), rumpf=(18, 0, 0), brust=dict(d=(18, 0, 0), s=1.0), hals=(20, 0, 0), kopf=(-52, 0, 0), **beide((20, 0, 50), (-40, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(92, 44))
    c.pose(30, "schnapp", **speit).pose(38, **speit).pose(46, "aus", **dict(speit, brust=dict(d=(0, 0, 0), s=1.08), kopf=(-30, 0, 0), **maul(30, 10))).pose(52, "schnapp", **speit).pose(62, **speit).pose(88, **STAND)
    c.zittern("kopf", 2.4, 30, 38, saat=21).zittern("kopf", 2.4, 52, 62, saat=22)

    # Nachtflut: schiebt die Nacht mit dem ganzen Arm von einer Seite auf die andere
    c = clip("flut", 86, marken={"eins": 32, "zwei": 58})
    c.pose(0, **STAND)
    links = stand(huefte=(0, 28, 0), rumpf=(4, 22, 0), brust=(4, 34, -10), kopf=(-20, -40, 0), arm_r=(-90, 0, -50), unterarm_r=(-20, 0, 0), hand_r=(-20, 0, 0), arm_l=(-100, 0, -70), unterarm_l=(-20, 0, 0), hand_l=(-20, 0, 0), **maul(14))
    rechts = stand(huefte=(0, -28, 0), rumpf=(4, -22, 0), brust=(4, -34, 10), kopf=(-20, 40, 0), arm_l=(-90, 0, 50), unterarm_l=(-20, 0, 0), hand_l=(-20, 0, 0), arm_r=(-100, 0, 70), unterarm_r=(-20, 0, 0), hand_r=(-20, 0, 0), **maul(14))
    c.pose(18, "aus", **rechts).pose(27, brust=(0, -40, 12)).pose(32, "ein", **dict(links, **maul(50))).pose(46, **links).pose(53, brust=(0, 40, -12)).pose(58, "ein", **dict(rechts, **maul(50))).pose(66, **rechts).pose(86, **STAND)

    # Finsternis: wuergt Licht hervor, dann verschluckt er alles uebrige und ist danach uebervoll
    c = clip("finsternis", 196, marken={"speit": 22, "treffer": 134, "frei": 146, "maul": 22}, orte={"maul": ("kopf", (0, 79, -12))})
    c.pose(0, **STAND)
    c.pose(14, "aus", **stand(huefte=(20, 0, 0), rumpf=(24, 0, 0), brust=dict(d=(28, 0, 0), s=1.0), kopf=(6, 0, 0), **beide((-40, 0, 0), (-90, 0, -20), (0, 0, 0), (0, 0, 0)), **maul(0, 0)))
    c.pose(22, "schnapp", **stand(huefte=(-6, 0, 0), rumpf=(-8, 0, 0), brust=dict(d=(-14, 0, 0), s=1.0), kopf=(-30, 0, 0), **beide((0, 0, 60), (-40, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(92, 44)))
    c.pose(40, "aus", **stand(huefte=(-4, 0, 0), rumpf=(-6, 0, 0), brust=dict(d=(-10, 0, 0), s=1.0), kopf=(-34, 0, 0), **beide((-150, 0, 40), (-20, 0, 0), (-10, 0, 0), (0, 0, 24)), **maul(60, 30)))
    c.pose(118, "weich", **stand(root=dict(p=(0, 14, 0), d=(0, 0, 0), s=1.12), huefte=(-10, 0, 0), rumpf=(-12, 0, 0), brust=dict(d=(-22, 0, 0), s=(1.2, 1.1, 1.24)), kopf=(-44, 0, 0), **beide((-168, 0, 60), (-10, 0, 0), (-10, 0, 0), (0, 0, 30)), **maul(96, 46)))
    c.pose(128, brust=dict(d=(-26, 0, 0), s=(1.24, 1.12, 1.28)))
    c.pose(134, "ein", **stand(root=dict(p=(0, -4, 0), d=(0, 0, 0), s=1.0), huefte=(30, 0, 0), rumpf=(28, 0, 0), brust=dict(d=(24, 0, 0), s=1.0), kopf=(-60, 0, 0), **beide((-80, 0, -20), (-40, 0, -30), (10, 0, 0), (0, 0, -10)), **maul(0, 0)))
    voll = stand(huefte=(22, 0, 4), rumpf=(26, 0, 0), brust=dict(d=(28, 0, 6), s=1.06), kopf=(4, 10, 0), **beide((-30, 0, 6), (-50, 0, -10), (0, 0, 0), (0, 0, 0)), **maul(26, 20))
    c.pose(148, "aus", **voll).pose(162, kopf=(8, -10, 0), brust=dict(d=(32, 0, -4), s=1.02)).pose(176, **voll).pose(196, **STAND)
    c.zittern("brust", 1.6, 60, 130, saat=23).zittern("kopf", 2.2, 100, 131, saat=24)

    # Licht saugen: beugt sich vor, die Maske offen, eine Hand schoepft
    c = clip("saugt", 30, True, marken={"maul": 0}, orte={"maul": ("kopf", (0, 79, -12))})
    schoepft = stand(huefte=(24, 0, 0), rumpf=(24, 0, 0), brust=(18, 0, 0), hals=(26, 0, 0), kopf=(-46, 0, 0), arm_r=(-74, 0, 14), unterarm_r=(-44, 0, -14), hand_r=(-40, 0, 0), krallen_r=(0, 0, 10), arm_l=(-74, 0, -14), unterarm_l=(-44, 0, 14), hand_l=(-40, 0, 0), krallen_l=(0, 0, -10), **maul(74, 34))
    c.pose(0, **schoepft)
    c.welle("arm_r", "d", 0, 9, versatz=0.0).welle("arm_l", "d", 0, 9, versatz=0.5).welle("hand_r", "d", 0, 24, versatz=0.15).welle("hand_l", "d", 0, 24, versatz=0.65).welle("kopf", "d", 0, 4, dauer=15).welle("maske_r", "d", 1, 9, dauer=10).welle("maske_l", "d", 1, -9, dauer=10).welle("brust", "d", 0, 3, dauer=15)
    c = clip("schluckt", 40, marken={"weg": 6})
    c.pose(0, **schoepft).pose(6, "ein", **dict(schoepft, **maul(0, 0)))
    c.pose(14, "aus", **stand(huefte=(-10, 0, 0), rumpf=(-14, 0, 0), brust=dict(d=(-20, 0, 0), s=1.0), hals=dict(d=(-10, 0, 0), s=(1.35, 1.0, 1.35)), kopf=(-24, 0, 0), **beide((-20, 0, 40), (-60, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(0, 0)))
    c.pose(21, brust=dict(d=(-18, 0, 0), s=(1.12, 1.05, 1.2)), hals=dict(d=(-8, 0, 0), s=1.0)).pose(28, brust=dict(d=(-6, 0, 0), s=1.0)).pose(40, **STAND)
    # Dabei gestoert: Das Licht faehrt zurueck, er taumelt
    c = clip("verschluckt", 60, marken={"frei": 46})
    c.pose(0, **schoepft)
    c.pose(5, "schnapp", **stand(huefte=(-22, 10, 0), rumpf=(-20, 6, 0), brust=(-26, 10, 0), kopf=(-20, -20, 0), arm_r=(-120, 0, 60), unterarm_r=(-40, 0, 0), arm_l=(-90, 0, -70), unterarm_l=(-30, 0, 0), **maul(60, 20)))
    c.pose(16, "aus", **stand(huefte=(20, -10, 6), rumpf=(24, 0, 0), brust=(26, -8, 0), kopf=(6, 14, 0), arm_r=(-70, 0, 0), unterarm_r=(-80, 0, -30), arm_l=(-20, 0, -30), unterarm_l=(-30, 0, 0), **maul(30, 30)))
    c.pose(28, huefte=(16, 10, -6), brust=(30, 8, 0), kopf=(10, -14, 0)).pose(46, huefte=(18, 0, 0), brust=(26, 0, 0), kopf=(0, 0, 0)).pose(60, **STAND)
    c.zittern("kopf", 3.0, 8, 44, saat=11)

    # Zunge aus Schatten (Aufgabe Blocken): Das Maul oeffnet sich zum Markierten
    c = clip("zunge", 50, marken={"los": 26}, orte={"los": ("kopf", (0, 79, -12))})
    c.pose(0, **STAND)
    c.pose(14, "aus", **stand(huefte=(-10, 0, 0), rumpf=(-12, 0, 0), brust=(-18, 0, 0), hals=(-10, 0, 0), kopf=(0, 0, 0), **beide((10, 0, 44), (-70, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(40, 10)))
    c.pose(22, **stand(huefte=(-12, 0, 0), rumpf=(-14, 0, 0), brust=(-20, 0, 0), hals=(-12, 0, 0), kopf=(2, 0, 0), **beide((14, 0, 48), (-74, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(70, 20)))
    c.pose(26, "ein", **stand(huefte=(16, 0, 0), rumpf=(18, 0, 0), brust=(16, 0, 0), hals=(26, 0, 0), kopf=(-56, 0, 0), **beide((40, 0, 50), (-30, 0, 0), (0, 0, 0), (0, 0, 30)), **maul(100, 50)))
    c.pose(36, "aus", brust=(14, 0, 0)).pose(50, **STAND)
    c.zittern("kopf", 1.8, 14, 25, saat=12)

    # Schattenhaut (Aufgabe Debuffen)
    c = clip("panzer", 52, marken={"hart": 24})
    c.pose(0, **STAND)
    c.pose(14, "aus", **stand(huefte=(16, 0, 0), rumpf=(26, 0, 0), brust=(30, 0, 0), kopf=(6, 0, 0), **beide((-80, 0, -24), (-100, 0, -36), (0, 0, 0), (0, 0, 0)), **maul(0, 0))).pose(20, brust=(33, 0, 0))
    c.pose(24, "schnapp", **stand(huefte=(-4, 0, 0), rumpf=(-6, 0, 0), brust=(-12, 0, 0), kopf=(-12, 0, 0), **beide((-40, 0, 60), (-60, 0, 0), (0, 0, 0), (0, 0, 26)), **maul(28)))
    c.pose(38, brust=(-8, 0, 0)).pose(52, **STAND)
    c.zittern("brust", 1.8, 12, 34, saat=13)

    # Freier Kern (Aufgabe Fernkampf): Brust heraus, Arme weit
    c = clip("offen", 48, True)
    sonne = stand(huefte=(-10, 0, 0), rumpf=(-14, 0, 0), brust=(-22, 0, 0), kopf=(4, 0, 0), **beide((-128, 0, 18), (-16, 0, 0), (-20, 0, 0), (0, 0, 22)), **maul(30))
    c.pose(0, **sonne)
    atmen(c, 24)
    c.welle("arm_r", "d", 2, 5, dauer=24, versatz=0.1).welle("arm_l", "d", 2, -5, dauer=24, versatz=0.1).welle("kopf", "d", 2, 7, versatz=0.4).welle("root", "p", 1, 1.5, dauer=48, mitte=2)

    # Der grosse Angriff dahinter: Die Krallen halten eine schwarze Sonne ueber dem Kopf und schmettern sie herunter
    c = clip("schmettern", 44, marken={"los": 15})
    c.pose(0, **sonne)
    c.pose(10, "aus", **dict(sonne, huefte=(-16, 0, 0), brust=(-28, 0, 0), kopf=(12, 0, 0), **beide((-138, 0, 14), (-20, 0, 0), (-30, 0, 0), (0, 0, 24)), **maul(60)))
    c.pose(15, "ein", **stand(huefte=(18, 0, 0), rumpf=(20, 0, 0), brust=(20, 0, 0), kopf=(-54, 0, 0), **beide((-84, 0, 10), (-6, 0, 0), (20, 0, 0), (0, 0, 10)), **maul(80)))
    c.pose(24, "aus", brust=(24, 0, 0), arm_r=(-60, 0, 20), arm_l=(-60, 0, -20)).pose(44, **STAND)

    # Hinter Nahkampf und Buffen: Er ballt die Klauen zusammen, was sie halten, wird zerdrueckt
    c = clip("zerdruecken", 46, marken={"los": 17})
    c.pose(0, **STAND)
    c.pose(11, "aus", **stand(huefte=(-6, 0, 0), rumpf=(-6, 0, 0), brust=(-12, 0, 0), kopf=(-8, 0, 0), **beide((-96, 0, 62), (-30, 0, 0), (-30, 0, 0), (0, 0, 30)), **maul(24)))
    c.pose(17, "schnapp", **stand(huefte=(12, 0, 0), rumpf=(14, 0, 0), brust=(18, 0, 0), kopf=(-46, 0, 0), **beide((-88, 0, -16), (-40, 0, -14), (10, 0, 0), (0, 0, -14)), **maul(56)))
    c.pose(28, brust=(20, 0, 0)).pose(46, **STAND)
    c.zittern("arm_r", 1.6, 17, 28, saat=51).zittern("arm_l", 1.6, 17, 28, saat=52)

    # Blenden (Aufgabe Buffen): Eine Klaue zeigt auf das Ziel und schliesst sich langsam um dessen Licht
    c = clip("blendet", 40, True, marken={"hand": 0}, orte={"hand": ("krallen_l", (-16, 2, 0))})
    c.pose(0, **stand(huefte=(4, 10, 0), rumpf=(8, 8, 0), brust=(10, 14, 0), kopf=(-20, -26, 0), arm_l=(-104, 0, -10), unterarm_l=(-14, 0, 0), hand_l=(-64, 0, 0), krallen_l=(0, 0, -16), arm_r=(-20, 0, 24), unterarm_r=(-50, 0, 0), **maul(18)))
    atmen(c, 40)
    c.welle("krallen_l", "d", 2, 20, dauer=20, mitte=10).welle("unterarm_l", "d", 0, 6, dauer=20, versatz=0.2).welle("hand_l", "d", 1, 14, dauer=40)

    # Zupacken (Aufgabe Nahkampf): beide Arme stecken in der Pfuetze, seine Haende sind anderswo
    c = clip("greift", 40, True)
    c.pose(0, **dict(tief, huefte=(34, 0, 0)))
    c.welle("brust", "d", 1, 6, dauer=20).welle("brust", "d", 0, 4, dauer=10, versatz=0.2).welle("kopf", "d", 1, 10, dauer=20, versatz=0.3).welle("arm_r", "d", 0, 6, dauer=20, versatz=0.1).welle("arm_l", "d", 0, 6, dauer=20, versatz=0.6).welle("maske_r", "d", 1, 6, dauer=10, mitte=4).welle("maske_l", "d", 1, -6, dauer=10, mitte=-4)

    # Auftritt: Aus dem Schatten des Balkens quillt ein Knaeuel, entfaltet sich, faellt und reisst das Maul auf
    c = clip("auftritt", 80, marken={"quillt": 6, "entfaltet": 28, "los": 40, "landet": 50, "bruellt": 60})
    rolle = dict(haengt, huefte=(30, 0, 0), rumpf=(40, 0, 0), brust=(40, 0, 0), kopf=(30, 0, 0), **beide((-60, 0, -30), (-120, 0, -30), (0, 0, 0), (0, 0, 0)), **maul(0, 0))
    c.pose(0, **dict(rolle, root=oben(NICHTS, NICHTS, -90), pfuetze=OBEN)).pose(6, "aus", **dict(rolle, root=oben(0.9, 0.05, -80), pfuetze=dict(p=(0, HOCH, 0), s=1.7)))
    c.pose(16, "aus", **rolle).pose(20, **rolle).pose(32, "weich", **dict(haengt, **maul(30))).pose(39, **dict(haengt, **maul(50, 24)))
    c.pose(44, "ein", **dict(schmal, root=dict(p=(0, HOCH * 0.55, 0), d=(110, 110, 0), s=(0.85, 1.15, 0.85)), pfuetze=OBEN))
    c.pose(48, "gerade", **stand(root=dict(p=(0, 8, 0), d=(0, 0, 0), s=1.0), pfuetze=WEG, brust=(-14, 0, 0), kopf=(-20, 0, 0), **beide((-160, 0, 26), (-30, 0, 0), (0, 0, 0), (0, 0, 24)), **maul(40)))
    c.pose(51, "ein", **dict(unten, **maul(10))).pose(55, **dict(unten, **maul(10)))
    bruell = stand(huefte=(-8, 0, 0), rumpf=(-10, 0, 0), brust=(-18, 0, 0), hals=(0, 0, 0), kopf=(-14, 0, 0), **beide((-50, 0, 80), (-30, 0, 0), (0, 0, 0), (0, 0, 32)), **maul(104, 50))
    c.pose(60, "schnapp", **bruell).pose(72, **bruell).pose(80, **STAND)
    c.zittern("kopf", 2.6, 60, 74, saat=14).zittern("brust", 1.4, 60, 74, saat=15)

    def versinkt(c):
        """Die ersten 16 Ticks beider Phasenwechsel: Er zerfliesst, wo er gerade ist."""
        c.pose(0, **STAND)
        c.pose(5, "aus", **dict(schmal, root=dict(p=(0, 4, 0), d=(0, 0, 0), s=(0.92, 1.12, 0.92)), pfuetze=dict(p=(0, 0, 0), s=1.3)))
        c.pose(13, "ein", **dict(schmal, root=platt(1.35, 0.03, 120), pfuetze=dict(p=(0, 0, 0), s=1.7)))
        c.pose(16, **dict(schmal, root=platt(NICHTS, NICHTS, 150), pfuetze=dict(p=(0, 0, 0), s=1.2)))

    # Zweite Phase: am Balken wieder heraus, dann durch die Bruecke hinab in die Grube
    c = clip("wechsel2", 100, marken={"weg": 16, "kommt": 22, "haengt": 34, "los": 50, "platzt": 60, "bruellt": 76})
    versinkt(c)
    c.pose(19, "ein", **dict(schmal, root=platt(NICHTS, NICHTS, 180), pfuetze=WEG))
    quillt(c, 22, haengt)
    c.pose(48, **dict(haengt, brust=(-30, 0, 0), **maul(76, 34)))
    c.pose(54, "ein", **dict(schmal, root=dict(p=(0, HOCH * 0.6, 0), d=(140, 140, 0), s=(0.85, 1.15, 0.85)), pfuetze=OBEN))
    c.pose(58, "gerade", **dict(schmal, root=dict(p=(0, 10, 0), d=(0, 0, 0), s=1.0), pfuetze=WEG, **beide((-150, 0, 20), (-20, 0, 0), (0, 0, 0), (0, 0, 20)), **maul(50)))
    c.pose(61, "ein", **unten).pose(69, **unten).pose(76, "schnapp", **bruell).pose(91, **bruell).pose(100, **STAND)
    c.zittern("kopf", 2.6, 76, 93, saat=16).zittern("brust", 1.4, 76, 93, saat=17)

    # Dritte Phase: vor dem Sonnenring wieder heraus, saugt das letzte Licht in sich, bis die Brust aufreisst
    c = clip("wechsel3", 100, marken={"weg": 16, "kommt": 22, "sog": 38, "platzt": 74, "bruellt": 76})
    versinkt(c)
    c.pose(19, "ein", **dict(schmal, root=platt(NICHTS, NICHTS, 170), pfuetze=WEG)).pose(22, "gerade", **dict(schmal, root=platt(NICHTS, NICHTS, -60), pfuetze=WEG))
    c.pose(25, "aus", **dict(schmal, root=platt(1.2, 0.05, -40), pfuetze=dict(p=(0, 0, 0), s=1.7)))
    zieht3 = stand(root=dict(p=(0, 16, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.6), huefte=(-10, 0, 0), rumpf=(-12, 0, 0), brust=(-16, 0, 0), hals=(-6, 0, 0), kopf=(-30, 0, 0), **beide((-70, 0, 86), (-30, 0, 0), (-20, 0, 0), (0, 0, 30)), **maul(100, 50))
    c.pose(38, "aus", **zieht3).pose(64, **dict(zieht3, root=dict(p=(0, 22, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.8)))
    c.pose(71, "ein", **stand(root=dict(p=(0, 14, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.4), huefte=(10, 0, 0), rumpf=(26, 0, 0), brust=(34, 0, 0), kopf=(14, 0, 0), **beide((-80, 0, -20), (-100, 0, -30), (0, 0, 0), (0, 0, 0)), **maul(0, 0)))
    c.pose(76, "schnapp", **dict(bruell, root=dict(p=(0, 6, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.6))).pose(90, **bruell).pose(100, **STAND)
    c.zittern("brust", 1.6, 38, 68, saat=18).zittern("brust", 3.0, 62, 74, saat=19).zittern("kopf", 2.6, 76, 92, saat=20)

    # Sterben: Das Licht bricht heraus, er faellt auf die Knie, die Maske springt ab und er zerrinnt in der Pfuetze
    c = clip("sterben", 100, marken={"bricht": 22, "faellt": 62, "zerrinnt": 80})
    c.pose(0, **STAND)
    c.pose(10, "aus", **stand(huefte=(-20, 0, 0), rumpf=(-20, 0, 0), brust=(-26, 0, 0), kopf=(-20, 0, 0), **beide((-120, 0, 60), (-40, 0, 0), (0, 0, 0), (0, 0, 30)), **maul(90, 44)))
    c.pose(34, **stand(huefte=(-14, 8, 0), rumpf=(-16, 0, 0), brust=(-30, -8, 0), kopf=(-30, 14, 0), **beide((-60, 0, 84), (-20, 0, 0), (0, 0, 0), (0, 0, 32)), **maul(100, 50)))
    c.pose(50, "aus", **stand(huefte=(20, 0, 6), rumpf=(26, 0, 0), brust=(30, 0, 0), kopf=(10, 0, 8), **beide((-60, 0, 10), (-60, 0, -16), (0, 0, 0), (0, 0, 0)), **maul(40, 20)))
    knie = stand(root=dict(p=(0, -22, 0), d=(0, 0, 0), s=1.0), pfuetze=dict(p=(0, 0, 0), s=1.7), huefte=(34, 0, 0), rumpf=(34, 0, 0), brust=(26, 0, 0), kopf=(20, 0, 0), arm_r=(-90, 0, 26), unterarm_r=(-6, 0, 0), arm_l=(-60, 0, -40), unterarm_l=(-20, 0, 0), **maul(60, 40))
    c.pose(62, "ein", **knie).pose(65, "aus", huefte=(31, 0, 0)).pose(68, **knie).pose(78, **dict(knie, **maul(120, 60)))
    c.pose(94, "ein", **dict(knie, root=dict(p=(0, -2, 0), d=(0, 30, 0), s=(1.4, 0.02, 1.4)), pfuetze=dict(p=(0, 0, 0), s=2.0))).pose(100, "ein", root=dict(p=(0, 0, 0), d=(0, 40, 0), s=(0.6, 0.01, 0.6)), pfuetze=WEG)
    c.zittern("brust", 2.4, 8, 48, saat=21).zittern("kopf", 3.0, 8, 48, saat=22)

    # Eigener Regler: der Kern und die kleinen Haende. zu = sie verdecken ihn, halb = lassen ihn durchscheinen, frei = weit offen
    for name, a, b, h, gross, schlag in (("kern_zu", (-34, 0, -26), (-104, 0, -18), (-30, 0, 0), 0.86, 0.05), ("kern_halb", (-30, 0, 4), (-96, 0, -6), (-24, 0, 0), 1.0, 0.07),
                                         ("kern_frei", (-40, 0, 62), (-60, 0, 20), (10, 0, 0), 1.22, 0.10)):
        c = f.clip(name, 40, True, regler="kern")
        c.pose(0, kern=dict(s=gross), ka_r=a, kb_r=b, kh_r=h, ka_l=(a[0], -a[1], -a[2]), kb_l=(b[0], -b[1], -b[2]), kh_l=(h[0], -h[1], -h[2]))
        c.welle("kb_r", "d", 0, 5, dauer=40).welle("kb_l", "d", 0, 5, dauer=40, versatz=0.5).welle("kh_r", "d", 0, 8, dauer=20).welle("kh_l", "d", 0, 8, dauer=20, versatz=0.4)
        for i in range(3):
            c.welle("kern", "s", i, schlag, dauer=20)
    return f


def main():
    f = bewege(baue()).export({"lichtschlinger_" + n: d for n, d in P.items()})
    print(f.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        nichts = ("panzer_", "schwach_")
        ohne = [n for n in f.folge if n.startswith(nichts)]
        ohne1 = ohne + [n for n in f.folge if n.startswith(("p2_", "p3_"))] + ["licht%d" % i for i in range(2, 6)]
        a = dict(px=3.6, breite=130, unten=-8, oben=124, hintergrund=rgb("#4a4163"), boden=rgb("#b9a988"))
        ansichten(f, [P["p1"]], os.path.join(o, "lichtschlinger_stand.png"), ohne=ohne1, neben=("kern_zu",), **a)
        ansichten(f, [P["p2"]], os.path.join(o, "lichtschlinger_stand2.png"), ohne=ohne1, neben=("kern_halb",), **a)
        ansichten(f, [P["p3"]], os.path.join(o, "lichtschlinger_stand3.png"), ohne=ohne, neben=("kern_frei",), **a)
        if len(sys.argv) > 2:
            b = dict(px=1.05, breite=230, unten=-24, oben=150, ohne=ohne1, neben=("kern_zu",), hintergrund=rgb("#4a4163"), boden=rgb("#b9a988"))
            film(f, P["p1"], ["gehen", "krallen", "haende", "verschlingen", "puls"], os.path.join(o, "lichtschlinger_film1.png"), yaw=40, pitch=6, **b)
            film(f, P["p1"], ["versinken", "auftauchen", "quillt", "haengt", "spuckt"], os.path.join(o, "lichtschlinger_film2.png"), yaw=40, pitch=6, **b)
            film(f, P["p1"], ["faellt", "landet", "speere", "saugt", "schluckt"], os.path.join(o, "lichtschlinger_film3.png"), yaw=40, pitch=6, **b)
            film(f, P["p1"], ["verschluckt", "zunge", "panzer", "offen", "blendet", "greift"], os.path.join(o, "lichtschlinger_film4.png"), yaw=40, pitch=6, **b)
            film(f, P["p2"], ["schere", "faecher", "flut", "finsternis"], os.path.join(o, "lichtschlinger_film6.png"), bilder=12, yaw=40, pitch=6, **b)
            film(f, P["p1"], ["auftritt", "wechsel2", "wechsel3", "sterben"], os.path.join(o, "lichtschlinger_film5.png"), yaw=30, pitch=6, **b)
            film(f, P["p1"], ["offen", "schmettern", "greift", "zerdruecken", "verschluckt"], os.path.join(o, "lichtschlinger_film7.png"), yaw=40, pitch=6, **b)


if __name__ == "__main__":
    main()
