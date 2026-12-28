"""Der Aschenschmied (Id glutfuerst): Riese mit Schweissermaske, Lederschurz, Ofen im Bauch und Vorschlaghammer.

    python gen/boss_glutfuerst.py            schreibt Modell, Texturen, Animationen und Takte
    python gen/boss_glutfuerst.py <ordner>   dazu Filmstreifen zur Kontrolle

Phase 1 russige Haut mit ein paar Rissen, Phase 2 mehr Glut, Phase 3 ohne Schurz und Schulterplatten, der Koerper glueht.
"""
import os
import sys

from figur import *

P = {
    "p1": dict(haut="#43342f", haut2="#2b2120", riss=0.35, glut=0.0, hell="#ff8a2a", dunkel="#c43d12"),
    "p2": dict(haut="#54382c", haut2="#33221f", riss=1.0, glut=0.0, hell="#ffa336", dunkel="#d64a14"),
    "p3": dict(haut="#c9531c", haut2="#7a2412", riss=1.3, glut=0.55, hell="#ffe08a", dunkel="#ffab3d"),
}


def v(n):
    return lambda d: d[n]


HAUT = Stoff(v("haut"), unten=v("haut2"), flecken=0.35, kante=0.6, glut=v("glut"), adern=(v("hell"), v("dunkel"), v("riss"), 1.0))
HOSE = Stoff("#3a3038", unten="#27212a", flecken=0.3)
EISEN = Stoff("#6b7078", unten="#4c5059", flecken=0.3, kante=0.8)
STAHL = Stoff("#4b4e57", unten="#383a43", flecken=0.25, kante=0.8)
MESSING = Stoff("#c98f3c", unten="#9a6428", flecken=0.2, kante=0.7)
LEDER = Stoff("#8a5530", unten="#5f3820", flecken=0.4, kante=0.5)
HOLZ = Stoff("#6e4a2e", unten="#553722", flecken=0.4)
SCHLACKE = Stoff("#4c4552", unten="#2f2a36", flecken=0.5, kante=0.7, adern=("#ff9a3a", "#b9431a", 0.5, 1.0))
GLUT = Stoff("#ff9a2e", unten="#e8541a", flecken=0.5, kante=0.0, glut=1.0, skala=3)
HEISS = Stoff("#ffe38a", unten="#ffb545", flecken=0.4, kante=0.0, glut=1.0, skala=3)
FLAMME = Stoff("#ffd45a", unten="#ff7a1e", flecken=0.5, kante=0.0, glut=1.0, skala=3)
FLAMME2 = Stoff("#ff9a2e", unten="#ffd45a", flecken=0.4, kante=0.0, glut=1.0, skala=3)
SCHWARZ = glatt("#17131a")


def nieten(farbe="#d8dce2", abstand=5, rand=1):
    def f(s):
        for x in range(rand + 1, s.w - rand, abstand):
            for y in (rand, s.h - 1 - rand):
                s.setze(x, y, farbe)
    return f


def schuerze(s):
    """Lederschurz: Naht am Rand, Brandflecken, unten ausgefranst."""
    if s.name not in ("vorn", "hinten"):
        return
    for y in range(0, s.h, 2):
        s.setze(1, y, "#c98a55")
        s.setze(s.w - 2, y, "#c98a55")
    s.feld(4, 6, 6, 8, "#4a2b1b")
    s.feld(-6, 3, -5, 5, "#4a2b1b")
    s.setze(5, 7, "#2a1a14")


def fransen(s):
    if s.name in ("vorn", "hinten"):
        schuerze(s)
        for x, t in enumerate((1, 3, 2, 0, 1, 4, 3, 1, 0, 2, 3, 1, 0, 2, 4, 2, 1, 3, 2, 0)[:s.w]):
            s.weg(x, s.h - t, x, s.h - 1) if t else None
            s.setze(x, s.h - 1 - t, "#2f1c14")


def ofen(s):
    """Blick in den Ofen: hell in der Mitte, Glutstuecke am Boden."""
    if s.name != "vorn":
        return
    for y in range(s.h):
        for x in range(s.w):
            d = max(abs(x - (s.w - 1) / 2) / s.w * 2, abs(y - (s.h - 1) * 0.6) / s.h * 1.6)
            s.setze(x, y, "#fff0b0" if d < 0.35 else "#ffc34a" if d < 0.62 else "#ff8424" if d < 0.9 else "#c9401a", 1.0)
    for x in (1, 2, 5, 6, 9, 11, 12):
        s.setze(x, s.h - 1, "#7a2212", 0.6)


def maske(s):
    if s.name == "vorn":
        s.feld(1, 3, -2, 5, "#120d12")                       # Sichtschlitz
        s.feld(0, 7, -1, 7, "#3b3e47")
        for x in (3, 5, 7, 8, 10, 12):                       # Atemloecher
            s.setze(x, 9, "#120d12")
        for x in (1, s.w - 2):
            s.setze(x, 1, "#d8dce2")
            s.setze(x, 8, "#d8dce2")


def baue():
    f = Figur("glutfuerst", sicht=(8, 9))
    k, q = f.k, f.q
    k("root")
    k("becken", "root", (0, 32, 0))
    q("becken", (-11, 26, -8), (22, 9, 16), HOSE)
    q("becken", (-13, 34, -10), (26, 4, 20), LEDER.mit(deko=nieten("#e0b060", 6, 1)))
    q("becken", (-4, 33, -12), (8, 6, 2), MESSING.mit(deko=lambda s: s.feld(2, 2, -3, -3, "#5a3a1c") if s.name == "vorn" else None))

    k("rumpf", "becken", (0, 37, 0))
    q("rumpf", (-12, 36, -9), (24, 17, 18), HAUT)
    q("rumpf", (-7, 40, -10), (14, 10, 1), glatt("#ff8424").mit(deko=ofen, glut=1.0))
    for x, y, w, h in ((-9, 38, 18, 2), (-9, 50, 18, 2), (-9, 40, 2, 10), (7, 40, 2, 10)):
        q("rumpf", (x, y, -12), (w, h, 3), EISEN)
    k("gitter", "rumpf", (-8, 45, -12))
    for x in (-5, -1, 3):
        q("gitter", (x, 40, -12), (2, 10, 1), STAHL)
    q("gitter", (-7, 44, -13), (14, 2, 1), STAHL)

    k("brust", "rumpf", (0, 52, 0))
    q("brust", (-17, 51, -12), (34, 18, 23), HAUT)
    q("brust", (-13, 62, -4), (26, 11, 18), HAUT)                              # Buckel
    q("brust", (-11, 65, -14), (22, 5, 16), STAHL.mit(deko=nieten()))          # Halsberge
    k("bis2_latz", "brust", (0, 66, -12))
    q("bis2_latz", (-9, 51, -13), (18, 14, 1), LEDER.mit(deko=schuerze))
    for x in (-9, 6):
        q("bis2_latz", (x, 64, -13), (3, 7, 1), LEDER)
        q("bis2_latz", (x, 69, -12), (3, 2, 14), LEDER)
        q("bis2_latz", (x, 62, -14), (3, 3, 1), MESSING)

    # Kopf: Schweissermaske, darunter Kiefer mit Bart aus Glut
    k("blick", "brust", (0, 66, -10))
    k("kopf", "blick", (0, 66, -10))
    q("kopf", (-7, 63, -22), (14, 14, 14), HAUT)
    q("kopf", (-8, 67, -24), (16, 11, 5), EISEN.mit(deko=maske))
    q("kopf", (-9, 76, -25), (18, 3, 6), STAHL)
    q("kopf", (-8, 77, -21), (16, 3, 13), STAHL)
    q("kopf", (-9, 68, -19), (2, 7, 7), MESSING)                               # Gelenke der Maske
    q("kopf", (7, 68, -19), (2, 7, 7), MESSING)
    q("kopf", (-6, 72, -25), (4, 2, 1), HEISS)
    q("kopf", (2, 72, -25), (4, 2, 1), HEISS)
    k("schwach_schlitz", "kopf", (0, 73, -25))
    q("schwach_schlitz", (-7, 71, -26), (14, 4, 1), HEISS)
    q("schwach_schlitz", (-9, 73, -27), (18, 1, 1), HEISS)
    k("haar", "kopf", (0, 79, -14))
    q("haar", (-5, 79, -19), (10, 5, 9), FLAMME2)
    k("haar2", "haar", (0, 83, -14))
    q("haar2", (-3, 83, -17), (6, 6, 6), FLAMME)
    k("kiefer", "kopf", (0, 66, -14))
    q("kiefer", (-6, 60, -23), (12, 5, 13), HAUT)
    for x in (-5, -2, 1, 4):
        q("kiefer", (x, 64, -23), (1, 2, 1), "" or Stoff("#e8d8b8", flecken=0, kante=0))
    k("bart", "kiefer", (0, 62, -23))
    q("bart", (-5, 52, -25), (10, 10, 3), FLAMME2)
    k("bart2", "bart", (0, 53, -24))
    q("bart2", (-3, 46, -25), (6, 7, 2), GLUT)
    for n, x in (("bart_r", 5), ("bart_l", -8)):
        k(n, "kiefer", (x + 1.5, 63, -21))
        q(n, (x, 55, -23), (3, 8, 3), GLUT)

    # Schornsteine auf dem Ruecken
    for n, x, h in (("kamin_r", 8, 20), ("kamin_l", -8, 15)):
        k(n, "brust", (x, 68, 9), (18, 0, 6 if x > 0 else -6))
        q(n, (x - 4, 64, 5), (8, h, 8), STAHL)
        q(n, (x - 5, 62 + h, 4), (10, 4, 10), EISEN.mit(deko=nieten("#d8dce2", 4)))
        q(n, (x - 5, 68, 4), (10, 2, 10), MESSING)
        q(n, (x - 3, 66 + h, 6), (6, 1, 6), GLUT)
        k("flamme" + n[5:], n, (x, 66 + h, 9))
        q("flamme" + n[5:], (x - 3, 66 + h, 6), (6, 6, 6), FLAMME2)
        k("flamme2" + n[5:], "flamme" + n[5:], (x, 71 + h, 9))
        q("flamme2" + n[5:], (x - 2, 71 + h, 7), (4, 6, 4), FLAMME)

    # Rechter Arm mit Hammer
    k("bis2_schulter_r", "brust", (18, 68, 0), (0, 0, -8))
    q("bis2_schulter_r", (15, 62, -9), (15, 8, 18), EISEN.mit(deko=nieten()))
    q("bis2_schulter_r", (17, 69, -7), (10, 4, 14), STAHL)
    q("bis2_schulter_r", (20, 72, -3), (4, 6, 6), MESSING)
    k("arm_r", "brust", (23, 63, 0))
    q("arm_r", (17, 45, -6), (12, 21, 13), HAUT)
    k("unterarm_r", "arm_r", (23, 46, 0))
    q("unterarm_r", (16, 29, -7), (14, 18, 14), HAUT)
    q("unterarm_r", (15, 32, -8), (16, 11, 16), EISEN.mit(deko=nieten()))
    q("unterarm_r", (15, 36, -9), (16, 3, 18), MESSING)
    k("hand_r", "unterarm_r", (23, 28, 0))
    q("hand_r", (17, 19, -7), (12, 10, 13), LEDER)
    k("hammer", "hand_r", (23, 24, 0))
    q("hammer", (21, 22, -44), (4, 4, 60), HOLZ)
    q("hammer", (20, 21, -10), (6, 6, 14), LEDER)
    q("hammer", (20, 21, 13), (6, 6, 4), MESSING)
    q("hammer", (14, 11, -55), (18, 26, 17), STAHL)
    for y in (11, 32):
        q("hammer", (13, y, -56), (20, 5, 19), EISEN.mit(deko=nieten("#d8dce2", 5)))
    q("hammer", (12, 21, -50), (22, 6, 7), GLUT)
    q("hammer", (19, 18, -57), (8, 12, 3), MESSING)

    # Linker Arm: die Hand greift in den Ofen
    k("bis2_schulter_l", "brust", (-18, 68, 0), (0, 0, 10))
    q("bis2_schulter_l", (-28, 63, -8), (13, 6, 16), LEDER.mit(deko=nieten("#e0b060", 5)))
    k("arm_l", "brust", (-23, 63, 0))
    q("arm_l", (-29, 45, -6), (12, 21, 13), HAUT)
    k("unterarm_l", "arm_l", (-23, 46, 0))
    q("unterarm_l", (-30, 29, -7), (14, 18, 14), HAUT)
    q("unterarm_l", (-31, 38, -8), (16, 7, 16), LEDER)
    k("hand_l", "unterarm_l", (-23, 28, 0))
    q("hand_l", (-29, 20, -6), (12, 9, 12), GLUT)
    for i, z in enumerate((-6, -2, 2)):
        q("hand_l", (-30, 14, z), (4, 7, 3), GLUT)
    q("hand_l", (-20, 16, -3), (3, 6, 4), GLUT)
    k("klumpen", "hand_l", (-23, 13, 0))
    q("klumpen", (-29, 7, -6), (12, 12, 12), HEISS)
    q("klumpen", (-28, 8, -7), (10, 10, 14), GLUT)
    q("klumpen", (-30, 9, -4), (14, 8, 8), SCHLACKE)

    # Beine
    for s, n in ((1, "r"), (-1, "l")):
        x = 9 * s
        k("ober_" + n, "becken", (x, 30, 0))
        q("ober_" + n, (x - 6, 16, -7), (12, 16, 14), HOSE)
        k("unter_" + n, "ober_" + n, (x, 17, 0))
        q("unter_" + n, (x - 5, 4, -6), (10, 14, 12), HAUT)
        q("unter_" + n, (x - 6, 6, -8), (12, 10, 4), EISEN.mit(deko=nieten("#d8dce2", 4)))
        k("fuss_" + n, "unter_" + n, (x, 5, 0))
        q("fuss_" + n, (x - 7, 0, -12), (14, 6, 20), LEDER)
        q("fuss_" + n, (x - 8, 0, -15), (16, 5, 7), EISEN)
        k("nah_" + n, "fuss_" + n, (x, 6, -8))
        q("nah_" + n, (x - 6, 4, -14), (12, 3, 18), HEISS)
        f.bein(n, "ober_" + n, "unter_" + n, "fuss_" + n)

    # Schurz, Tuch, Ketten
    k("bis2_schurz", "becken", (0, 34, -10))
    q("bis2_schurz", (-10, 23, -11), (20, 12, 1), LEDER.mit(deko=schuerze))
    k("schurz2", "bis2_schurz", (0, 24, -10))
    q("schurz2", (-10, 11, -11), (20, 13, 1), LEDER.mit(deko=fransen))
    k("tuch", "becken", (0, 34, 9))
    q("tuch", (-8, 16, 9), (16, 18, 1), HOSE)
    for n, x in (("kette_r", 12), ("kette_l", -12)):
        k(n, "becken", (x, 34, -4))
        q(n, (x - 1, 22, -5), (2, 12, 2), EISEN)
        q(n, (x - 2, 17, -6), (4, 6, 4), MESSING)

    # Schlackenpanzer (Aufgabe Debuffen)
    k("panzer_brust", "brust", (0, 60, 0))
    q("panzer_brust", (-18, 53, -15), (36, 13, 6), SCHLACKE)
    q("panzer_brust", (-14, 49, -16), (12, 9, 5), SCHLACKE)
    q("panzer_brust", (4, 57, -17), (13, 11, 5), SCHLACKE)
    q("panzer_brust", (-19, 55, -6), (38, 12, 14), SCHLACKE)
    k("panzer_bauch", "rumpf", (0, 44, 0))
    q("panzer_bauch", (-11, 37, -14), (22, 14, 4), SCHLACKE)
    k("panzer_kopf", "kopf", (0, 70, -16))
    q("panzer_kopf", (-10, 66, -26), (20, 7, 8), SCHLACKE)
    q("panzer_kopf", (-10, 77, -26), (20, 4, 18), SCHLACKE)
    for n, x in (("panzer_arm_r", 16), ("panzer_arm_l", -30)):
        k(n, "arm_" + n[-1], (x + 7, 55, 0))
        q(n, (x, 48, -8), (14, 14, 17), SCHLACKE)

    f.feder("bis2_schurz", 14, steif=0.10, schwere=0.5, hoechstens=55, seite=0.4)
    f.feder("schurz2", 14, steif=0.06, schwere=0.5, bremse=0.12, hoechstens=50, seite=0.3)
    f.feder("tuch", 18, steif=0.06, schwere=0.5, hoechstens=55, seite=0.4)
    f.feder("kette_r", 14, steif=0.02, schwere=0.8, bremse=0.08)
    f.feder("kette_l", 14, steif=0.02, schwere=0.8, bremse=0.08)
    f.feder("bart", 12, steif=0.10, schwere=0.4, wind=1.5, hoechstens=45)
    f.feder("bart2", 9, steif=0.06, schwere=0.4, wind=2.5, bremse=0.10, hoechstens=40)
    f.feder("bart_r", 9, steif=0.10, schwere=0.4, wind=2, hoechstens=40)
    f.feder("bart_l", 9, steif=0.10, schwere=0.4, wind=2, hoechstens=40)
    f.feder("haar", 9, richtung=(0, 1, 0), steif=0.30, schwere=-0.6, wind=3, hoechstens=50)
    f.feder("haar2", 8, richtung=(0, 1, 0), steif=0.20, schwere=-0.6, wind=4, bremse=0.12, hoechstens=50)
    return f


# Grundhaltung: Hammer geschultert, Kopf vorgeschoben, linke Hand offen
STAND = dict(becken=dict(p=(0, -2, 0), d=(0, 0, 0)), rumpf=(6, 0, 0), brust=(9, 0, 0), kopf=(-13, 0, 0), kiefer=(4, 0, 0), gitter=(0, 0, 0),
             arm_r=(-28, 0, 8), unterarm_r=(-112, 0, -6), hand_r=(-4, 0, 0), hammer=(0, 0, 0),
             arm_l=(-6, 0, -12), unterarm_l=(-34, 0, 0), hand_l=(-6, 0, 0), klumpen=dict(s=0.001))


def stand(**kw):
    d = dict(STAND)
    d.update(kw)
    return d


def bewege(f):
    c = f.clip("ruhe", 64, True)
    c.pose(0, **STAND)
    c.welle("becken", "p", 1, 0.8, versatz=0.0).welle("rumpf", "d", 0, 1.6, versatz=0.1).welle("brust", "d", 0, 2.4, versatz=0.18)
    c.welle("kopf", "d", 0, 2.0, versatz=0.4).welle("kopf", "d", 1, 5, dauer=64).welle("arm_l", "d", 0, 4, versatz=0.3).welle("unterarm_l", "d", 0, 5, versatz=0.45)
    c.welle("arm_r", "d", 0, 2, versatz=0.25).welle("kiefer", "d", 0, 3, dauer=32, mitte=2)

    c = f.clip("gehen", 28, True, marken={"tritt1": 0, "tritt2": 14}, werte={"tempo": round(34 / 14 / 16, 4)})
    c.pose(0, **stand(becken=dict(p=(0, -4, 0), d=(4, 0, 0))))
    c.fuss("r", {0: (0, 0, -17), 14: (0, 0, 17), 17: (0, 5, 14, 22), 23: (0, 9, -10, -14), 28: (0, 0, -17)})
    c.fuss("l", {0: (0, 0, 17), 3: (0, 5, 14, 22), 9: (0, 9, -10, -14), 14: (0, 0, -17), 28: (0, 0, 17)})
    c.welle("becken", "p", 1, 1.8, dauer=14, versatz=0.6).welle("becken", "d", 2, 3.5, versatz=0.5).welle("becken", "d", 1, 7, versatz=0.75)
    c.welle("brust", "d", 1, 10, versatz=0.25).welle("brust", "d", 2, 3, versatz=0.0).welle("kopf", "d", 1, 5, versatz=0.75).welle("kopf", "d", 0, 2, dauer=14)
    c.welle("arm_l", "d", 0, 24, versatz=0.25).welle("unterarm_l", "d", 0, 9, versatz=0.15).welle("arm_r", "d", 0, 5, dauer=14, versatz=0.2).welle("hand_r", "d", 0, 4, dauer=14)

    # Hammerschlag: weit ausholen, zuschlagen, der Hammer steckt kurz fest
    kopf = ("hammer", (23, 11, -47))
    c = f.clip("hammer", 66, marken={"treffer": 26, "frei": 46}, orte={"treffer": kopf})
    c.pose(0, **STAND)
    c.pose(15, "aus", becken=dict(p=(0, -1, 5), d=(-8, 14, 0)), rumpf=(-10, 8, 0), brust=(-20, 10, 0), kopf=(16, -14, 0), kiefer=(16, 0, 0),
           arm_r=(-132, 0, 10), unterarm_r=(-22, 0, 0), hand_r=(48, 0, 0), arm_l=(-132, 0, 18), unterarm_l=(-52, 0, 0))
    c.pose(22, becken=dict(p=(0, 0, 7), d=(-12, 16, 0)), rumpf=(-13, 8, 0), brust=(-24, 12, 0), kopf=(20, -16, 0), kiefer=(22, 0, 0),
           arm_r=(-140, 0, 10), unterarm_r=(-26, 0, 0), hand_r=(44, 0, 0), arm_l=(-142, 0, 18), unterarm_l=(-50, 0, 0))
    schlag = dict(becken=dict(p=(0, -9, -8), d=(16, 0, 0)), rumpf=(16, 0, 0), brust=(20, -6, 0), kopf=(-34, 6, 0), kiefer=(26, 0, 0),
                  arm_r=(-85, 0, 10), unterarm_r=(-8, 0, 0), hand_r=(42, 0, 0), arm_l=(-84, 0, 24), unterarm_l=(-20, 0, 0))
    c.pose(26, "ein", **schlag)
    c.pose(28, "aus", becken=dict(p=(0, -7, -7), d=(13, 0, 0)), brust=(15, -6, 0), kopf=(-27, 6, 0))
    c.pose(31, **schlag)
    c.pose(36, brust=(16, -10, 0), arm_l=(-70, 0, 24)).pose(40, brust=(22, 2, 0), arm_l=(-88, 0, 20)).pose(44, brust=(16, -10, 0), arm_l=(-70, 0, 24))
    c.pose(47, **schlag)
    c.pose(54, "aus", **stand(becken=dict(p=(0, -3, 2), d=(-4, 8, 0)), arm_r=(-70, 0, 14), unterarm_r=(-96, 0, 0)))
    c.pose(66, **STAND)

    # Schwung: waagrecht von rechts nach links
    c = f.clip("schwung", 48, marken={"treffer": 19}, orte={"treffer": kopf})
    c.pose(0, **STAND)
    c.pose(13, "aus", becken=dict(p=(0, -5, 2), d=(4, 26, 0)), rumpf=(8, 22, 0), brust=(6, 34, -6), kopf=(-8, -62, 0), arm_r=(-52, 34, 48), unterarm_r=(-22, 0, 0), hand_r=(8, 0, 0),
           arm_l=(-60, 0, 20), unterarm_l=(-60, 0, 0), kiefer=(14, 0, 0))
    c.pose(16, becken=dict(p=(0, -6, 3), d=(4, 30, 0)), rumpf=(8, 25, 0), brust=(6, 38, -6))
    c.pose(19, "ein", becken=dict(p=(0, -8, -4), d=(10, -4, 0)), rumpf=(12, -6, 0), brust=(16, -14, 4), kopf=(-28, 20, 0), arm_r=(-66, 2, 30), unterarm_r=(-6, 0, 0), hand_r=(24, 0, 0),
           arm_l=(-20, 0, -40), unterarm_l=(-40, 0, 0))
    c.pose(23, "aus", becken=dict(p=(0, -7, -4), d=(8, -28, 0)), rumpf=(10, -26, 0), brust=(14, -44, 6), kopf=(-22, 60, 0), arm_r=(-70, -26, 18), unterarm_r=(-24, 0, 0), hand_r=(16, 0, 0),
           arm_l=(20, 0, -46), unterarm_l=(-30, 0, 0))
    c.pose(30, "aus", becken=dict(p=(0, -6, -3), d=(6, -30, 0)), brust=(12, -46, 6), kiefer=(6, 0, 0)).pose(48, **STAND)
    c.fuss("l", {0: (0, 0, 0), 12: (0, 0, 0), 15: (0, 5, -6), 18: (0, 0, -11), 38: (0, 0, -11), 42: (0, 4, -5), 46: (0, 0, 0)})

    # Magmawelle: Fuss heben und stampfen
    c = f.clip("welle", 46, marken={"treffer": 20}, orte={"treffer": ("fuss_l", (-9, 0, -4))})
    c.pose(0, **STAND)
    c.pose(14, "aus", becken=dict(p=(5, 1, 3), d=(-12, -8, -8)), rumpf=(-4, 0, 0), brust=(-10, -10, 0), kopf=(8, 8, 0), kiefer=(18, 0, 0), arm_l=(-60, 0, -44), unterarm_l=(-50, 0, 0), arm_r=(-20, 0, 26))
    c.pose(17, becken=dict(p=(5, 2, 4), d=(-14, -8, -9)))
    c.pose(20, "ein", becken=dict(p=(-3, -10, -6), d=(18, 4, 4)), rumpf=(14, 0, 0), brust=(16, 6, 0), kopf=(-34, 0, 0), kiefer=(24, 0, 0), arm_l=(10, 0, -34), unterarm_l=(-16, 0, 0), arm_r=(-34, 0, 14))
    c.pose(24, "aus", becken=dict(p=(-3, -7, -5), d=(14, 4, 4))).pose(29, becken=dict(p=(-3, -9, -6), d=(16, 4, 4)))
    c.pose(46, **STAND)
    c.fuss("l", {0: (0, 0, 0), 5: (0, 3, -2, 8), 14: (0, 17, -13, -18), 17: (0, 18, -14, -18), 20: (0, 0, -12, 0), 36: (0, 0, -12, 0), 40: (0, 4, -6, 0), 44: (0, 0, 0, 0)})

    # Lavawurf: die linke Hand holt Glut aus dem Ofen
    c = f.clip("wurf", 48, marken={"los": 27}, orte={"los": ("klumpen", (-23, 13, 0))})
    c.pose(0, **STAND)
    c.pose(8, "aus", rumpf=(10, 0, 0), brust=(16, 10, 0), kopf=(10, 6, 0), arm_l=(-24, 0, 16), unterarm_l=(-86, 0, 44), hand_l=(-10, 0, 0), gitter=(0, -95, 0))
    c.pose(12, rumpf=(12, 0, 0), brust=(18, 14, 0), arm_l=(-16, 0, 20), unterarm_l=(-90, 0, 52), klumpen=dict(s=0.001))
    c.pose(15, klumpen=dict(s=0.9), gitter=(0, -95, 0))
    c.pose(22, "aus", becken=dict(p=(0, -2, 5), d=(-6, -16, 0)), rumpf=(-4, -10, 0), brust=(-9, -26, 0), kopf=(2, 34, 0), kiefer=(18, 0, 0), arm_l=(-150, 0, -30), unterarm_l=(-62, 0, 0), hand_l=(-20, 0, 0), klumpen=dict(s=1.1),
           gitter=(0, 0, 0))
    c.pose(27, "ein", becken=dict(p=(0, -5, -6), d=(10, 12, 0)), rumpf=(12, 8, 0), brust=(18, 22, 0), kopf=(-28, -24, 0), arm_l=(-96, 0, -14), unterarm_l=(-8, 0, 0), hand_l=(10, 0, 0), klumpen=dict(s=1.1))
    c.pose(28, "sprung", klumpen=dict(s=0.001))
    c.pose(32, "aus", brust=(24, 30, 0), arm_l=(-40, 0, 6), unterarm_l=(-20, 0, 0), kiefer=(8, 0, 0)).pose(48, **STAND)

    # Hieb nach oben, gegen Leute auf den Laufstegen
    c = f.clip("hoch", 50, marken={"treffer": 22}, orte={"treffer": ("hammer", (23, 24, -56))})
    c.pose(0, **STAND)
    c.pose(14, "aus", becken=dict(p=(0, -11, 2), d=(20, 18, 0)), rumpf=(18, 8, 0), brust=(18, 16, 0), kopf=(-58, -20, 0), arm_r=(24, 0, 16), unterarm_r=(-14, 0, 0), hand_r=(70, 0, 0), arm_l=(-50, 0, -30), unterarm_l=(-50, 0, 0), kiefer=(20, 0, 0))
    c.pose(18, becken=dict(p=(0, -12, 2), d=(22, 20, 0)))
    c.pose(22, "ein", becken=dict(p=(0, 3, 0), d=(-10, -8, 0)), rumpf=(-10, 0, 0), brust=(-18, -8, 0), kopf=(-20, 6, 0), arm_r=(-110, 0, 4), unterarm_r=(-4, 0, 0), hand_r=(70, 0, 0), arm_l=(20, 0, -40), unterarm_l=(-10, 0, 0))
    c.pose(26, "aus", becken=dict(p=(0, 3, 2), d=(-14, -10, 0)), brust=(-22, -10, 0), arm_r=(-124, 0, 4)).pose(32, arm_r=(-120, 0, 4)).pose(50, **STAND)

    # Sprung mit Einschlag
    c = f.clip("sprung", 62, marken={"ab": 13, "auf": 35}, orte={"auf": kopf})
    c.pose(0, **STAND)
    c.pose(10, "aus", becken=dict(p=(0, -13, 2), d=(22, 0, 0)), rumpf=(16, 0, 0), brust=(16, 0, 0), kopf=(-48, 0, 0), arm_r=(20, 0, 20), unterarm_r=(-60, 0, 0), arm_l=(38, 0, -26), unterarm_l=(-20, 0, 0), kiefer=(4, 0, 0))
    c.pose(13, "ein", becken=dict(p=(0, 2, 0), d=(-6, 0, 0)), rumpf=(-6, 0, 0), brust=(-10, 0, 0), kopf=(-6, 0, 0), arm_r=(-120, 0, 16), unterarm_r=(-50, 0, 0), arm_l=(-120, 0, -20), unterarm_l=(-40, 0, 0))
    c.pose(20, "aus", becken=dict(p=(0, 2, 0), d=(-16, 0, 0)), rumpf=(-12, 0, 0), brust=(-22, 0, 0), kopf=(16, 0, 0), kiefer=(24, 0, 0), arm_r=(-136, 0, 12), unterarm_r=(-26, 0, 0), hand_r=(44, 0, 0), arm_l=(-138, 0, 14), unterarm_l=(-46, 0, 0))
    c.pose(30, becken=dict(p=(0, 2, 0), d=(-10, 0, 0)))
    c.pose(35, "ein", **schlag)
    c.pose(37, "aus", becken=dict(p=(0, -12, -8), d=(18, 0, 0))).pose(41, **schlag).pose(46, **schlag)
    c.pose(62, **STAND)
    luft = {0: (0, 0, 0, 0), 13: (0, 0, 0, 24), 17: (0, 6, 10, 34), 27: (0, 10, 4, 10), 33: (0, 4, -10, -10), 35: (0, 0, -6, 0), 48: (0, 0, -6, 0), 54: (0, 3, -3, 0), 60: (0, 0, 0, 0)}
    c.fuss("l", luft)
    c.fuss("r", {0: (0, 0, 0, 0), 13: (0, 0, 0, 24), 17: (0, 3, 14, 40), 27: (0, 12, 12, 30), 33: (0, 4, 8, 14), 35: (0, 0, 7, 0), 48: (0, 0, 7, 0), 54: (0, 3, 3, 0), 60: (0, 0, 0, 0)})

    # Drei Schlaege im Takt
    c = f.clip("amboss", 92, marken={"eins": 22, "zwei": 42, "drei": 64}, orte={"eins": kopf, "zwei": kopf, "drei": kopf})
    c.pose(0, **STAND)
    hoch = dict(becken=dict(p=(0, 0, 5), d=(-8, 10, 0)), rumpf=(-10, 6, 0), brust=(-18, 8, 0), kopf=(14, -10, 0), kiefer=(18, 0, 0), arm_r=(-134, 0, 10), unterarm_r=(-24, 0, 0), hand_r=(46, 0, 0),
                arm_l=(-30, 0, -30), unterarm_l=(-60, 0, 0))
    runter = dict(schlag, arm_l=(-30, 0, -30), unterarm_l=(-50, 0, 0))
    for a, t in ((14, 22), (34, 42), (54, 64)):
        c.pose(a, "aus", **hoch).pose(t - 4, **hoch).pose(t, "ein", **runter).pose(t + 3, **runter)
    c.pose(76, **runter).pose(92, **STAND)

    # Schlackenbolzen: ein flacher Schlag gegen einen Klumpen aus der eigenen Hand (Aufgabe Blocken)
    c = f.clip("bolzen", 46, marken={"los": 24}, orte={"los": ("hammer", (23, 24, -56))})
    c.pose(0, **STAND)
    c.pose(8, "aus", rumpf=(8, 0, 0), brust=(12, 6, 0), arm_l=(-74, 0, 14), unterarm_l=(-30, 0, 0), hand_l=(-70, 0, 0), klumpen=dict(s=0.8), kiefer=(10, 0, 0))
    c.pose(17, "aus", becken=dict(p=(0, -4, 4), d=(-2, 26, 0)), rumpf=(2, 18, 0), brust=(0, 26, 0), kopf=(-4, -46, 0), arm_r=(-10, 0, 58), unterarm_r=(-66, 0, 0), hand_r=(10, 0, 0), klumpen=dict(s=0.9))
    c.pose(21, becken=dict(p=(0, -5, 4), d=(-2, 30, 0)), brust=(0, 30, 0), klumpen=dict(s=0.9))
    c.pose(24, "ein", becken=dict(p=(0, -7, -6), d=(10, -6, 0)), rumpf=(10, -6, 0), brust=(14, -12, 0), kopf=(-28, 14, 0), arm_r=(-78, 0, 16), unterarm_r=(-8, 0, 0), hand_r=(14, 0, 0), arm_l=(-60, 0, -20), klumpen=dict(s=0.9))
    c.pose(25, "sprung", klumpen=dict(s=0.001))
    c.pose(29, "aus", brust=(16, -34, 0), kopf=(-28, 40, 0), arm_r=(-84, -26, 10), arm_l=(-6, 0, -40)).pose(46, **STAND)

    # Panzern: kauert sich zusammen, spannt sich an (Aufgaben Debuffen und Nahkampf)
    c = f.clip("panzer", 50, marken={"hart": 24})
    c.pose(0, **STAND)
    kauer = stand(becken=dict(p=(0, -9, 1), d=(12, 0, 0)), rumpf=(14, 0, 0), brust=(18, 0, 0), kopf=(-26, 0, 0), kiefer=(0, 0, 0), arm_r=(-66, 0, -6), unterarm_r=(-84, 0, -30), hand_r=(20, 0, 0),
                  arm_l=(-66, 0, 10), unterarm_l=(-84, 0, 40))
    c.pose(14, "aus", **kauer).pose(20, **kauer)
    c.pose(24, "schnapp", **stand(becken=dict(p=(0, -7, 0), d=(0, 0, 0)), rumpf=(2, 0, 0), brust=(-4, 0, 0), kopf=(-10, 0, 0), kiefer=(26, 0, 0), arm_r=(-34, 0, 34), unterarm_r=(-88, 0, 0), arm_l=(-20, 0, -46), unterarm_l=(-66, 0, 0)))
    c.pose(36, brust=(-2, 0, 0)).pose(50, **STAND)
    c.zittern("brust", 1.4, 14, 34, saat=9)

    # Grosser Angriff hinter der Aufgabe Fernkampf: beide Arme stemmen einen wachsenden Feuerball ueber den Kopf, dann schleudert er ihn
    traegt = stand(becken=dict(p=(0, -3, 3), d=(-6, 0, 0)), rumpf=(-6, 0, 0), brust=(-14, 0, 0), kopf=(-16, 0, 0), kiefer=(22, 0, 0), gitter=(0, -80, 0),
                   arm_r=(-134, 0, 14), unterarm_r=(-14, 0, 0), hand_r=(64, 0, 0), arm_l=(-134, 0, -14), unterarm_l=(-14, 0, 0), hand_l=(-30, 0, 0))
    c = f.clip("laden", 32, True)
    c.pose(0, **traegt)
    c.welle("becken", "p", 1, 1.4, dauer=16, mitte=-1).welle("brust", "d", 0, 3, dauer=16, versatz=0.2).welle("arm_r", "d", 0, 4, dauer=16, versatz=0.3).welle("arm_l", "d", 0, 4, dauer=16, versatz=0.35).welle("kopf", "d", 1, 6, dauer=32)
    c.zittern("brust", 1.2, saat=71).zittern("arm_r", 1.0, saat=72).zittern("arm_l", 1.0, saat=73)
    c = f.clip("werfen", 40, marken={"los": 14})
    c.pose(0, **traegt)
    c.pose(9, "aus", **dict(traegt, becken=dict(p=(0, -5, 7), d=(-14, 0, 0)), brust=(-26, 0, 0), kopf=(0, 0, 0), kiefer=(34, 0, 0), arm_r=(-150, 0, 14), arm_l=(-150, 0, -14)))
    c.pose(14, "ein", **dict(traegt, becken=dict(p=(0, -6, -8), d=(14, 0, 0)), rumpf=(14, 0, 0), brust=(20, 0, 0), kopf=(-36, 0, 0), kiefer=(40, 0, 0), arm_r=(-92, 0, -4), unterarm_r=(-8, 0, 0), arm_l=(-92, 0, 4), unterarm_l=(-8, 0, 0)))
    c.pose(20, "aus", arm_r=(-66, 0, 6), arm_l=(-60, 0, -10), brust=(24, 0, 0)).pose(40, **STAND)

    # Hinter der Aufgabe Nahkampf: Er stemmt sich in den Boden und pumpt Glut hinein, dann reisst er sie hoch
    presst = stand(becken=dict(p=(0, -12, -3), d=(20, 0, 0)), rumpf=(20, 0, 0), brust=(22, 0, 0), kopf=(-48, 0, 0), kiefer=(20, 0, 0), gitter=(0, -60, 0),
                   arm_r=(-82, 0, 20), unterarm_r=(-14, 0, 0), hand_r=(14, 0, 0), arm_l=(-82, 0, -20), unterarm_l=(-14, 0, 0), hand_l=(-40, 0, 0))
    c = f.clip("stemmen", 24, True)
    c.pose(0, **presst).pose(8, "ein", becken=dict(p=(0, -15, -3), d=(24, 0, 0)), brust=(28, 0, 0)).pose(24, "weich", **presst)
    c.welle("kopf", "d", 1, 7, dauer=24).zittern("brust", 1.4, saat=74).zittern("arm_l", 1.4, saat=75)
    c = f.clip("eruption", 46, marken={"los": 18})
    c.pose(0, **presst)
    c.pose(12, "aus", **dict(presst, becken=dict(p=(0, -17, -2), d=(26, 0, 0)), brust=(32, 0, 0), kopf=(-30, 0, 0)))
    c.pose(18, "schnapp", **stand(becken=dict(p=(0, 2, 0), d=(-10, 0, 0)), rumpf=(-10, 0, 0), brust=(-22, 0, 0), kopf=(2, 0, 0), kiefer=(42, 0, 0), gitter=(0, -95, 0), arm_r=(-150, 0, 40), unterarm_r=(-20, 0, 0), arm_l=(-150, 0, -40), unterarm_l=(-20, 0, 0)))
    c.pose(30, brust=(-18, 0, 0)).pose(46, **STAND)
    c.zittern("brust", 2.0, 4, 16, saat=76)

    # Abgebrochen: Es platzt ihm in den Haenden, er taumelt und faengt sich
    c = f.clip("abbruch", 56, marken={"faengt": 40})
    c.pose(0, **STAND)
    c.pose(4, "schnapp", **stand(becken=dict(p=(0, -2, 8), d=(-18, 10, 0)), rumpf=(-16, 0, 0), brust=(-28, 12, 0), kopf=(-20, -20, 0), kiefer=(40, 0, 0), arm_r=(-70, 0, 60), unterarm_r=(-40, 0, 0), arm_l=(-90, 0, -70), unterarm_l=(-30, 0, 0)))
    c.pose(16, "aus", **stand(becken=dict(p=(0, -14, 2), d=(20, -10, 6)), rumpf=(20, 0, 0), brust=(26, -8, 0), kopf=(4, 14, 0), kiefer=(20, 0, 0), arm_r=(-70, 0, 16), unterarm_r=(-24, 0, 0), arm_l=(-100, 0, 30), unterarm_l=(-90, 0, 20)))
    c.pose(28, becken=dict(p=(0, -12, 2), d=(16, 8, -5)), brust=(28, 8, 0), kopf=(8, -14, 0)).pose(40, becken=dict(p=(0, -13, 1), d=(18, 0, 0)), brust=(24, 0, 0), kopf=(0, 0, 0)).pose(56, **STAND)
    c.zittern("kopf", 2.6, 4, 36, saat=77)

    # Auftritt: zieht sich aus der Lava, bruellt
    c = f.clip("auftritt", 80, marken={"rand": 14, "steht": 44, "bruellt": 52})
    griff = stand(becken=dict(p=(0, -8, 0), d=(18, 0, 0)), rumpf=(12, 0, 0), brust=(14, 0, 0), kopf=(-52, 0, 0), arm_r=(-150, 0, 20), unterarm_r=(-20, 0, 0), hand_r=(-30, 0, 0), arm_l=(-150, 0, -20), unterarm_l=(-20, 0, 0), hand_l=(-40, 0, 0))
    c.pose(0, root=dict(p=(0, -104, 0)), **griff)
    c.pose(14, "aus", root=dict(p=(0, -66, 0)), **griff)
    c.pose(20, root=dict(p=(0, -68, 0)), kopf=(-60, 0, 0))
    c.pose(32, "weich", root=dict(p=(0, -26, 0)), **dict(griff, arm_r=(-96, 0, 24), arm_l=(-92, 0, -24), rumpf=(20, 0, 0), brust=(24, 0, 0)))
    c.pose(44, "aus", root=dict(p=(0, 0, 0)), **stand(becken=dict(p=(0, -12, 0), d=(24, 0, 0)), rumpf=(18, 0, 0), brust=(20, 0, 0), kopf=(-20, 0, 0), arm_r=(-60, 0, 20), unterarm_r=(-70, 0, 0), arm_l=(-30, 0, -16), unterarm_l=(-20, 0, 0)))
    bruell = stand(becken=dict(p=(0, 0, 3), d=(-10, 0, 0)), rumpf=(-10, 0, 0), brust=(-20, 0, 0), kopf=(-14, 0, 0), kiefer=(42, 0, 0), gitter=(0, -80, 0), arm_r=(-138, 0, 34), unterarm_r=(-14, 0, 0), hand_r=(62, 0, 0), arm_l=(-30, 0, -66), unterarm_l=(-50, 0, 0), hand_l=(-20, 0, 0))
    c.pose(52, "schnapp", **bruell).pose(68, **bruell).pose(80, **STAND)
    c.zittern("kopf", 2.2, 52, 70).zittern("brust", 1.2, 52, 70, saat=3)

    # Phasenwechsel: bricht auf ein Knie, glueht auf, der Panzer platzt ab
    c = f.clip("wechsel", 100, marken={"knie": 14, "platzt": 58, "bruellt": 62})
    c.pose(0, **STAND)
    knie = stand(becken=dict(p=(0, -15, 2), d=(20, 0, 0)), rumpf=(22, 0, 0), brust=(26, 0, 0), kopf=(-6, 0, 0), kiefer=(0, 0, 0), arm_r=(-88, 0, 14), unterarm_r=(-60, 0, 0), hand_r=(78, 0, 0), arm_l=(-50, 0, -10), unterarm_l=(-74, 0, 30))
    c.pose(14, "aus", **knie).pose(50, **dict(knie, becken=dict(p=(0, -17, 2), d=(24, 0, 0)), brust=(34, 0, 0)))
    c.pose(56, "ein", **dict(knie, becken=dict(p=(0, -18, 2), d=(28, 0, 0)), brust=(38, 0, 0)))
    c.pose(62, "schnapp", **bruell).pose(84, **bruell).pose(100, **STAND)
    c.zittern("brust", 1.0, 16, 40, saat=5).zittern("brust", 2.4, 38, 58, saat=6).zittern("kopf", 2.0, 60, 86, saat=7)
    c.fuss("r", {0: (0, 0, 0), 6: (0, 3, 4), 12: (0, 0, 10, 20), 56: (0, 0, 10, 20), 61: (0, 0, 0)})

    # Sterben: taumelt, laesst den Hammer sinken, faellt auf die Knie und erlischt vornueber
    c = f.clip("sterben", 100, marken={"knie": 38, "faellt": 74})
    c.pose(0, **STAND)
    c.pose(10, "aus", becken=dict(p=(4, -3, 8), d=(-10, 10, -6)), rumpf=(-8, 0, 0), brust=(-18, 12, 0), kopf=(24, 14, 0), kiefer=(30, 0, 0), arm_r=(-20, 0, 40), unterarm_r=(-40, 0, 0), hand_r=(30, 0, 0), arm_l=(-10, 0, -50))
    c.pose(24, becken=dict(p=(-3, -6, 2), d=(8, -10, 5)), rumpf=(10, 0, 0), brust=(16, -10, 0), kopf=(20, -10, 0), arm_r=(-40, 0, 16), unterarm_r=(-34, 0, 0), hand_r=(40, 0, 0), arm_l=(-60, 0, 10), unterarm_l=(-70, 0, 30))
    fall = stand(becken=dict(p=(0, -17, 4), d=(8, 0, 0)), rumpf=(16, 0, 0), brust=(24, 0, 0), kopf=(26, 0, 0), kiefer=(8, 0, 0), arm_r=(-76, 0, 14), unterarm_r=(-46, 0, 0), hand_r=(62, 0, 0), arm_l=(-10, 0, -14), unterarm_l=(-12, 0, 0))
    c.pose(38, "ein", **fall).pose(41, "aus", becken=dict(p=(0, -15, 4), d=(6, 0, 0))).pose(45, **fall)
    c.pose(62, **dict(fall, kopf=(34, 0, 0), brust=(30, 0, 0)))
    c.pose(74, "ein", root=dict(p=(0, -2, -10), d=(62, 0, 0)), **dict(fall, kopf=(-20, 20, 0), brust=(18, 0, 0), arm_r=(-120, 0, 30), unterarm_r=(-20, 0, 0), hand_r=(24, 0, 0), arm_l=(-130, 0, -30)))
    c.pose(77, "aus", root=dict(p=(0, 0, -10), d=(58, 0, 0))).pose(80, root=dict(p=(0, -2, -10), d=(62, 0, 0)))
    c.pose(100, root=dict(p=(0, -14, -10), d=(64, 0, 0)))
    c.fuss("r", {0: (0, 0, 0), 24: (0, 0, 0), 32: (0, 2, 8, 30), 38: (0, 0, 13, 50)})
    c.fuss("l", {0: (0, 0, 0), 5: (0, 4, 5), 10: (0, 0, 9), 28: (0, 0, 9), 38: (0, 0, 13, 50)})

    # Sturmlauf: scharrt wie ein Stier, rennt mit der Schulter voran, der Hammer schleift hinterher, dann bremst er
    c = f.clip("lauf", 92, marken={"ab": 28, "an": 58, "frei": 76})
    c.pose(0, **STAND)
    ducken = dict(becken=dict(p=(0, -10, 5), d=(18, 10, 0)), rumpf=(14, 8, 0), brust=(16, 22, 0), kopf=(-46, -36, 0), kiefer=(12, 0, 0), gitter=(0, -40, 0),
                  arm_r=(30, 0, 26), unterarm_r=(-26, 0, 0), hand_r=(62, 0, 0), arm_l=(-64, 0, 22), unterarm_l=(-88, 0, 34), hand_l=(-10, 0, 0))
    c.pose(9, "aus", **ducken).pose(24, **dict(ducken, becken=dict(p=(0, -12, 7), d=(20, 12, 0)), kiefer=(26, 0, 0)))
    rennen = dict(ducken, becken=dict(p=(0, -7, -4), d=(30, 10, 0)), rumpf=(12, 8, 0), brust=(12, 24, 0), kopf=(-52, -38, 0), kiefer=(30, 0, 0), gitter=(0, -80, 0), arm_r=(48, 0, 30), unterarm_r=(-18, 0, 0))
    c.pose(29, "ein", **rennen).pose(56, **rennen)
    c.pose(62, "aus", **stand(becken=dict(p=(0, -13, 9), d=(-8, -6, 0)), rumpf=(4, 0, 0), brust=(8, -8, 0), kopf=(-6, 8, 0), kiefer=(18, 0, 0), arm_r=(-40, 0, 40), unterarm_r=(-60, 0, 0), arm_l=(-30, 0, -46), unterarm_l=(-50, 0, 0)))
    c.pose(72, becken=dict(p=(0, -9, 5), d=(6, -4, 0)), brust=(14, -6, 0), kopf=(-18, 6, 0)).pose(92, **STAND)
    c.welle("becken", "p", 1, 2.6, dauer=5, von=28, bis=58).welle("brust", "d", 1, 8, dauer=10, von=28, bis=58).welle("becken", "d", 2, 5, dauer=10, von=28, bis=58)
    c.welle("arm_l", "d", 0, 10, dauer=10, versatz=0.3, von=28, bis=58).welle("arm_r", "d", 0, 7, dauer=5, von=28, bis=58)
    rechts, links = {0: (0, 0, 0), 7: (0, 0, 0), 10: (0, 4, -12, -10), 13: (0, 0, 14, 12), 16: (0, 4, -12, -10), 19: (0, 0, 14, 12), 26: (0, 0, 12, 10)}, {0: (0, 0, 0), 5: (0, 2, -4), 8: (0, 0, -8), 26: (0, 0, -8)}
    for k in range(3):
        a = 28 + 10 * k
        rechts.update({a + 2.5: (0, 15, -8, -20), a + 5: (0, 1, -26, -8), a + 10: (0, 1, 26, 40)})
        links.update({a: (0, 1, -24, -8), a + 5: (0, 1, 26, 40), a + 7.5: (0, 15, -8, -20)})
    rechts.update({60: (0, 0, 14, 8), 78: (0, 0, 14, 0), 83: (0, 4, 7, 0), 88: (0, 0, 0)})
    links.update({59: (0, 0, -22, -14), 66: (0, 0, -20, 0), 78: (0, 0, -20, 0), 84: (0, 4, -10, 0), 90: (0, 0, 0)})
    c.fuss("r", rechts)
    c.fuss("l", links)

    # Kettenhaken: laesst die Kette ueber dem Kopf kreisen, wirft und reisst sie zurueck
    c = f.clip("haken", 66, marken={"los": 26, "zieht": 40}, orte={"los": ("klumpen", (-23, 13, 0)), "zieht": ("klumpen", (-23, 13, 0))})
    c.pose(0, **STAND)
    c.pose(7, "aus", becken=dict(p=(0, -5, 0), d=(8, 8, 0)), rumpf=(8, 6, 0), brust=(14, 14, 0), kopf=(-20, -16, 0), arm_l=(14, 0, 14), unterarm_l=(-62, 0, 44), hand_l=(-20, 0, 0))
    c.pose(14, "aus", becken=dict(p=(0, -3, 3), d=(-4, -8, 0)), rumpf=(-2, -8, 0), brust=(-4, -18, 0), kopf=(-8, 22, 0), kiefer=(14, 0, 0), arm_l=(-158, 0, -22), unterarm_l=(-34, 0, 0), hand_l=(-30, 0, 0), arm_r=(-22, 0, 22))
    c.pose(22, becken=dict(p=(0, -3, 5), d=(-8, -14, 0)), brust=(-10, -26, 0), kopf=(-4, 34, 0), arm_l=(-164, 0, -26))
    c.pose(26, "ein", becken=dict(p=(0, -7, -7), d=(14, 12, 0)), rumpf=(12, 10, 0), brust=(18, 26, 0), kopf=(-34, -30, 0), kiefer=(22, 0, 0), arm_l=(-130, 0, -8), unterarm_l=(-6, 0, 0), hand_l=(10, 0, 0))
    c.pose(35, brust=(20, 30, 0), arm_l=(-126, 0, -10))
    c.pose(40, "ein", becken=dict(p=(0, -9, 9), d=(-10, -14, 0)), rumpf=(-6, -12, 0), brust=(-10, -34, 0), kopf=(-2, 44, 0), kiefer=(30, 0, 0), arm_l=(12, 0, -24), unterarm_l=(-112, 0, 0), hand_l=(-20, 0, 0))
    c.pose(50, "aus", becken=dict(p=(0, -8, 8), d=(-6, -12, 0))).pose(66, **STAND)
    c.welle("arm_l", "d", 0, 16, dauer=6, von=12, bis=24).welle("arm_l", "d", 2, 16, dauer=6, versatz=0.25, von=12, bis=24).welle("hand_l", "d", 2, 20, dauer=6, versatz=0.4, von=12, bis=24)
    c.fuss("l", {0: (0, 0, 0), 22: (0, 0, 0), 24: (0, 5, -8), 26: (0, 0, -13), 36: (0, 0, -13), 39: (0, 4, 0), 42: (0, 0, 10), 56: (0, 0, 10), 62: (0, 0, 0)})

    # Wirbel: drei Drehungen mit ausgestrecktem Hammer, danach torkelt er
    c = f.clip("wirbel", 88, marken={"eins": 28, "zwei": 42, "drei": 56, "aus": 64}, orte={"eins": kopf})
    c.pose(0, **STAND)
    c.pose(12, "aus", becken=dict(p=(0, -8, 2), d=(8, 30, 0)), rumpf=(8, 24, 0), brust=(4, 36, -8), kopf=(-12, -66, 0), kiefer=(16, 0, 0), arm_r=(-40, 30, 60), unterarm_r=(-14, 0, 0), hand_r=(8, 0, 0), arm_l=(-60, 0, 20), unterarm_l=(-60, 0, 0))
    c.pose(17, becken=dict(p=(0, -10, 3), d=(8, 34, 0)), brust=(4, 40, -8))
    dreh = dict(becken=dict(p=(0, -9, 0), d=(6, 0, -6)), rumpf=(6, -8, -4), brust=(8, -14, -8), kopf=(-10, 14, 6), kiefer=(28, 0, 0), gitter=(0, -70, 0), arm_r=(-80, 0, 78), unterarm_r=(-4, 0, 0), hand_r=(16, 0, 0), arm_l=(-30, 0, -78), unterarm_l=(-14, 0, 0))
    c.pose(24, "ein", **dreh).pose(60, **dreh)
    c.pose(68, "aus", **stand(becken=dict(p=(6, -9, 4), d=(4, -10, 9)), rumpf=(10, -6, 4), brust=(16, -10, 6), kopf=(4, 20, 8), arm_r=(-50, 0, 24), unterarm_r=(-60, 0, 0), arm_l=(-20, 0, -44), unterarm_l=(-40, 0, 0)))
    c.pose(76, becken=dict(p=(-4, -7, 2), d=(6, 6, -6)), brust=(14, 8, -4), kopf=(2, -12, -6)).pose(88, **STAND)
    c.kreisel("root", 18, 64, -1080)
    c.fuesse_an = "root"
    c.fuss("r", {0: (0, 0, 0), 8: (4, 0, 6), 18: (4, 0, 6), 24: (5, 0, 0), 60: (5, 0, 0), 66: (6, 0, -8), 74: (6, 0, -8), 80: (3, 4, -4), 86: (0, 0, 0)})
    c.fuss("l", {0: (0, 0, 0), 8: (-4, 0, -6), 18: (-4, 0, -6), 24: (-6, 2, 0), 60: (-6, 2, 0), 64: (-8, 0, 4), 70: (-4, 5, 0), 76: (0, 0, 6), 84: (0, 0, 0)})

    # Schlackenregen: Druck staut sich im Ofen, dann schiesst die Schlacke aus den Schornsteinen
    c = f.clip("regen", 80, marken={"los": 34, "links": 34, "schluss": 58}, orte={"los": ("kamin_r", (8, 86, 9)), "links": ("kamin_l", (-8, 81, 9))})
    c.pose(0, **STAND)
    stau = stand(becken=dict(p=(0, -12, 2), d=(18, 0, 0)), rumpf=(20, 0, 0), brust=(24, 0, 0), kopf=(-34, 0, 0), kiefer=(0, 0, 0), gitter=(0, -20, 0), arm_r=(-52, 0, 26), unterarm_r=(-74, 0, 0), hand_r=(20, 0, 0),
                 arm_l=(-56, 0, 8), unterarm_l=(-96, 0, 44))
    c.pose(12, "aus", **stau).pose(29, **dict(stau, becken=dict(p=(0, -16, 2), d=(24, 0, 0)), brust=(32, 0, 0), kopf=(-44, 0, 0)))
    berg = stand(becken=dict(p=(0, -3, 4), d=(-14, 0, 0)), rumpf=(-10, 0, 0), brust=(-22, 0, 0), kopf=(-22, 0, 0), kiefer=(44, 0, 0), gitter=(0, -95, 0), arm_r=(-10, 0, 62), unterarm_r=(-40, 0, 0), hand_r=(10, 0, 0),
                 arm_l=(-6, 0, -70), unterarm_l=(-40, 0, 0), hand_l=(-20, 0, 0))
    c.pose(34, "schnapp", **berg).pose(58, **berg).pose(80, **STAND)
    c.zittern("brust", 1.6, 12, 32, saat=21).zittern("brust", 2.0, 34, 58, saat=22).zittern("kopf", 2.2, 34, 58, saat=23).welle("becken", "p", 1, 1.6, dauer=4, von=34, bis=58)

    # Letzter Guss: holt weit aus, haelt lange, dann ein einziger Schlag auf den Amboss
    c = f.clip("guss", 126, marken={"hebt": 18, "schlag": 74, "frei": 104}, orte={"schlag": kopf})
    c.pose(0, **STAND)
    weit = dict(becken=dict(p=(0, 0, 6), d=(-12, 0, 0)), rumpf=(-12, 0, 0), brust=(-22, 0, 0), kopf=(12, 0, 0), kiefer=(20, 0, 0), gitter=(0, -60, 0), arm_r=(-140, 0, 10), unterarm_r=(-22, 0, 0), hand_r=(46, 0, 0), arm_l=(-142, 0, 18), unterarm_l=(-50, 0, 0))
    c.pose(8, "aus", becken=dict(p=(0, -8, 0), d=(16, 0, 0)), rumpf=(14, 0, 0), brust=(18, 0, 0), kopf=(-20, 0, 0), arm_r=(-60, 0, 10), unterarm_r=(-60, 0, 0), arm_l=(-60, 0, 20), unterarm_l=(-70, 0, 0))
    c.pose(18, "aus", **weit)
    c.pose(66, **dict(weit, becken=dict(p=(0, 2, 9), d=(-18, 0, 0)), brust=(-30, 0, 0), kopf=(22, 0, 0), kiefer=(40, 0, 0), gitter=(0, -95, 0), arm_r=(-150, 0, 10), unterarm_r=(-34, 0, 0), arm_l=(-152, 0, 18), unterarm_l=(-60, 0, 0)))
    tief = dict(schlag, becken=dict(p=(0, -13, -9), d=(22, 0, 0)), brust=(24, 0, 0), kopf=(-40, 0, 0), kiefer=(40, 0, 0), gitter=(0, -95, 0), arm_r=(-97, 0, 10), hand_r=(44, 0, 0))
    c.pose(74, "ein", **tief).pose(76, "aus", becken=dict(p=(0, -9, -8), d=(17, 0, 0)), brust=(17, 0, 0)).pose(80, **tief).pose(104, **tief).pose(126, **STAND)
    c.zittern("brust", 1.8, 40, 70, saat=31).zittern("kopf", 1.6, 40, 70, saat=32).zittern("arm_r", 1.2, 40, 70, saat=33).zittern("brust", 1.4, 78, 102, saat=34)

    # Eigener Regler: Flammen aus den Schornsteinen
    c = f.clip("flammen", 24, True, regler="flammen")
    for i, n in enumerate(("flamme_r", "flamme_l", "flamme2_r", "flamme2_l")):
        c.welle(n, "s", 1, 0.22, dauer=12, versatz=i * 0.3).welle(n, "s", 1, 0.12, dauer=8, versatz=i * 0.17).welle(n, "s", 0, 0.10, dauer=12, versatz=0.5 + i * 0.3)
        c.welle(n, "s", 2, 0.10, dauer=8, versatz=i * 0.21).welle(n, "d", 0, 9, dauer=24, versatz=i * 0.37, mitte=8).welle(n, "d", 2, 8, dauer=24, versatz=i * 0.23)
    return f


def main():
    f = bewege(baue()).export({"glutfuerst_" + n: d for n, d in P.items()})
    print(f.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        nichts = ("panzer_", "schwach_", "nah_")
        ohne = [n for n in f.folge if n.startswith(nichts)]
        ohne3 = ohne + [n for n in f.folge if n.startswith("bis2_") or n == "schurz2"]
        a = dict(px=2.6, breite=130, unten=-8, oben=112, neben=("flammen",))
        ansichten(f, [P["p1"]], os.path.join(o, "schmied_stand.png"), ohne=ohne, **a)
        ansichten(f, [P["p3"]], os.path.join(o, "schmied_stand3.png"), ohne=ohne3, **a)
        ansichten(f, [P["p2"]], os.path.join(o, "schmied_panzer.png"), **a)
        b = dict(px=1.15, breite=230, unten=-20, oben=165, neben=("flammen",), ohne=ohne)
        film(f, P["p1"], ["gehen", "hammer", "schwung", "welle", "wurf"], os.path.join(o, "schmied_film1.png"), yaw=55, pitch=6, **b)
        film(f, P["p1"], ["hoch", "sprung", "amboss", "bolzen"], os.path.join(o, "schmied_film2.png"), yaw=55, pitch=6, **b)
        film(f, P["p1"], ["lauf", "haken", "wirbel"], os.path.join(o, "schmied_film4.png"), bilder=12, yaw=55, pitch=6, **b)
        film(f, P["p1"], ["regen", "guss"], os.path.join(o, "schmied_film5.png"), yaw=55, pitch=6, **b)
        film(f, P["p1"], ["laden", "werfen", "stemmen", "eruption", "abbruch"], os.path.join(o, "schmied_film6.png"), yaw=55, pitch=6, **b)
        film(f, P["p1"], ["auftritt", "wechsel", "sterben"], os.path.join(o, "schmied_film3.png"), yaw=35, pitch=6, **b)


if __name__ == "__main__":
    main()
