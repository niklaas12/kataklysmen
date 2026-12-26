"""Der Glutfuerst (Konzept 17.2): Riese in Koenigsgestalt aus erkaltender Schlacke und Basalt, Krone aus Lavazacken,
Schulterplatten aus Obsidian, Magma in den Fugen, Schlackenhammer, sichtbare Panzerplatten.

Varianten (GlutfuerstRenderer): p1..p3 (Fugen heller mit sinkendem Leben, P3 ohne Panzer und weiss-orange gluehend),
panzer (Schlackenpanzer aktiv: Platten dick und kalt), schlitz (Sichtschlitz leuchtet, Aufgabe Fernkampf),
fuesse (Fussplatten offen, Aufgabe Nahkampf), treffer.
Aufruf: python gen/boss_glutfuerst.py
"""
import math

from modellbau import Modell, abschnitte, animationen, beben, welle, mische, treffer

SCHLACKE = [(74, 66, 62), (58, 52, 50), (46, 41, 40), (35, 31, 31), (26, 23, 24)]
OBSIDIAN = [(62, 44, 92), (40, 28, 62), (26, 18, 40), (16, 11, 26)]
GLUT = [(120, 26, 8), (200, 60, 14), (255, 120, 30), (255, 190, 80), (255, 245, 200)]


def stufe(pal, v):
    return pal[min(len(pal) - 1, max(0, int(v * len(pal))))]


def glut(t):
    """0..1 -> Glutfarbe (dunkelrot bis weiss-gelb)."""
    t = max(0.0, min(0.999, t)) * (len(GLUT) - 1)
    i = int(t)
    return mische(GLUT[i], GLUT[i + 1], t - i)


def hitze(f):
    """Gluehstaerke der Fugen je Variante."""
    v = f.v
    if v.get("panzer"):
        return 0.15
    return {1: 0.45, 2: 0.7, 3: 1.0}.get(v.get("phase", 1), 0.45)


def schlacke(f):
    v = f.v
    h = hitze(f)
    if v.get("phase") == 3:
        # Panzer weg, der Koerper glueht weiss-orange, dunkle Krustenreste
        d, kante = f.z(7.0, 2)
        k = f.n(4.0, 5)
        if kante > 0.12 and k < 0.42:
            return stufe(SCHLACKE, 0.45 + f.n(2.0) * 0.4)
        c = glut(0.42 + 0.4 * (1 - min(1, kante * 4)) + 0.08 * f.n(2.0, 3))
        return c + (255, 0.8)
    d, kante = f.z(7.0, 2)
    breite = 0.065 + 0.06 * h
    if kante < breite:
        t = 0.35 + 0.65 * h * (1 - kante / breite)
        return glut(t) + (255, min(1.0, 0.4 + h))
    if kante < breite + 0.05 and f.zufall(3) < 0.5 + h * 0.4:
        return mische(SCHLACKE[1], GLUT[0], 0.5 * h)
    rau = 0.6 * f.n(2.5) + 0.3 * d + 0.12 * f.zufall()
    c = stufe(SCHLACKE, rau)
    if f.zufall(4) < 0.04:
        c = mische(c, (110, 100, 96), 0.6)  # Blasen/Asche
    return c


def platte(f):
    """Panzerplatte aus Schlacke: dicke Kruste mit Nieten aus Obsidian, Rand gluehend. In P3 abgefallen."""
    v = f.v
    if v.get("phase") == 3:
        return None
    h = hitze(f)
    r = f.rand()
    if r == 0:
        return (88, 84, 82) if v.get("panzer") else OBSIDIAN[2]
    if r == 1 and f.x in (1, f.w - 2) and f.y in (1, f.h - 2):
        return OBSIDIAN[0]
    _, kante = f.z(8.0, 6)
    if kante < 0.06 and not v.get("panzer") and f.n(6.0, 7) > 0.5:
        return glut(0.3 + 0.4 * h) + (255, 0.5 + 0.4 * h)
    c = stufe(SCHLACKE, 0.3 + 0.5 * f.n(3.0, 4) + 0.1 * f.zufall())
    if v.get("panzer"):
        # kalt, aschgrau, mit Raureif-Kanten vom Abkuehlen
        c = mische(c, (128, 122, 118), 0.45)
        if f.zufall(8) < 0.03:
            c = (170, 164, 160)
    return c


def obsidian(f):
    d, kante = f.z(4.0, 7)
    c = stufe(OBSIDIAN, 0.2 + 0.6 * d + 0.25 * f.n(2.0))
    if kante < 0.06:
        c = mische(c, (120, 90, 170), 0.6)
    if f.zufall(5) < 0.025:
        c = (200, 180, 255)
    if f.q.param.get("zacke") and f.seite != "unten":
        # Zackenkante glueht vom Magma darunter
        if f.y >= f.h - 2 and f.seite != "oben":
            return glut(0.4 + 0.4 * hitze(f)) + (255, 0.7)
    return c


def lava(f):
    """Kronenzacke: unten Kruste, zur Spitze heller."""
    t = 1 - f.y / max(1, f.h - 1) if f.seite not in ("oben", "unten") else (1.0 if f.seite == "oben" else 0.0)
    h = hitze(f)
    if t < 0.3 and f.zufall(2) < 0.6:
        return stufe(SCHLACKE, 0.3 + f.zufall() * 0.4)
    return glut(0.35 + 0.55 * t * (0.6 + 0.4 * h) + 0.1 * f.zufall()) + (255, 0.9)


def gesicht(f):
    """Kopf: Helm aus Schlacke, vorn Sichtschlitz und Augen."""
    if f.seite == "vorn":
        x, y, w = f.x, f.y, f.w
        if f.v.get("schlitz"):
            if 4 <= y <= 6 and 1 <= x <= w - 2:
                t = 1 - abs(y - 5) / 2
                return glut(0.75 + 0.25 * t) + (255, 1.0)
        elif y == 5 and x in (3, 4, w - 5, w - 4):
            return glut(0.85) + (255, 1.0)
        elif y == 5 and 2 <= x <= w - 3:
            return (18, 14, 14)
        # Bart aus erstarrten Schlackentropfen
        if y >= 9 and (x + int(f.zufall(9) * 3)) % 3 == 0 and f.zufall(1) < 0.7:
            return stufe(SCHLACKE, 0.75)
    return schlacke(f)


def fuss(f):
    if f.v.get("fuesse") and f.seite in ("oben", "vorn", "links", "rechts") and f.rand() > 0:
        # offene Fussplatte: das weiche, gluehende Innere liegt frei
        return glut(0.75 + 0.25 * f.n(2.0)) + (255, 1.0)
    return platte(f) or schlacke(f)


def griff(f):
    if f.y % 6 == 0 and f.seite not in ("oben", "unten"):
        return OBSIDIAN[1]
    return stufe([(60, 46, 36), (48, 36, 28), (36, 27, 22)], f.n(1.5) * 0.7 + f.zufall() * 0.4)


def hammerkopf(f):
    h = hitze(f)
    d, kante = f.z(4.0, 11)
    if f.rand() == 0:
        return OBSIDIAN[2]
    if kante < 0.05 + 0.04 * h:
        return glut(0.45 + 0.5 * h) + (255, 0.9)
    return stufe(SCHLACKE, 0.2 + 0.5 * d + 0.3 * f.zufall())


def baue():
    m = Modell("glutfuerst", 256, bounds=(5, 7, 3.0))
    m.k("root")
    # Beine: Oberschenkel, Knieplatte, Schienbein, Fussplatte
    for s, name in ((-1, "bein_l"), (1, "bein_r")):
        x = s * 8
        b = m.k(name, "root", (x, 40, 0))
        b.q((x - 5, 22, -5), (10, 18, 10), schlacke)
        b.q((x - 5.5, 26, -6.5), (11, 12, 2), platte)
        b.q((x - 4.5, 4, -4.5), (9, 19, 9), schlacke)
        b.q((x - 5, 18, -6.5), (10, 7, 3), platte)
        b.q((x - 5.5, 6, -6), (11, 10, 2), platte)
        b.q((x - 6, 0, -8), (12, 5, 14), fuss)
    r = m.k("rumpf", "root", (0, 40, 0))
    r.q((-14, 38, -9), (28, 10, 18), schlacke)                  # Becken
    r.q((-16, 48, -10), (32, 24, 20), schlacke)                 # Brust
    r.q((-10, 58, -12), (20, 12, 2), platte)                     # Brustplatte oben
    r.q((-9, 48, -11.5), (18, 9, 2), platte)                     # Bauchplatte
    r.q((-14, 52, 9.5), (28, 18, 2), platte)                     # Rueckenplatte
    r.q((-15, 46, -10.5), (30, 3, 21), obsidian)                 # Guertel
    r.q((-5, 26, -10.5), (10, 20, 1), platte)                    # Lendenschurz vorn
    r.q((-13, 30, -10), (7, 16, 2), platte, rotation=[0, 0, -8], pivot=[-9, 46, -9])
    r.q((6, 30, -10), (7, 16, 2), platte, rotation=[0, 0, 8], pivot=[9, 46, -9])
    r.q((-12, 28, 8.5), (24, 18, 1), platte)                     # Schurz hinten
    r.q((-6, 70, -6), (12, 4, 12), schlacke)                     # Hals
    sch = m.k("schultern", "rumpf", (0, 72, 0))
    for s in (-1, 1):
        x0 = -30 if s < 0 else 16
        sch.q((x0, 66, -9), (14, 9, 18), obsidian, zacke=True, rotation=[0, 0, s * 12], pivot=[s * 18, 70, 0])
        sch.q((x0 + 2, 75, -7), (10, 4, 14), obsidian, rotation=[0, 0, s * 12], pivot=[s * 18, 70, 0])
        for i, z in enumerate((-6, -1, 4)):
            sch.q((x0 + 5 + s * 1, 79, z), (3, 6 + 2 * (i % 2), 3), lava, rotation=[0, 0, s * 20], pivot=[s * 22, 79, z])
    k = m.k("kopf", "rumpf", (0, 74, 0))
    k.q((-7, 73, -7), (14, 14, 14), gesicht)
    k.q((-8, 84, -8), (16, 3, 16), obsidian)                     # Kronreif
    for i in range(10):
        a = i / 10 * 2 * math.pi
        x = math.sin(a) * 6.5
        z = -math.cos(a) * 6.5
        hoch = (10 if i == 0 else 7) if i % 2 == 0 else 5
        k.q((x - 1, 87, z - 1), (2, hoch, 2), lava, rotation=[math.cos(a) * -12, 0, math.sin(a) * 12], pivot=[x, 87, z])
    for s, name in ((-1, "arm_l"), (1, "arm_r")):
        x = s * 22
        a = m.k(name, "rumpf", (x, 70, 0))
        a.q((x - 5, 52, -5), (10, 18, 10), schlacke)
        a.q((x - 6, 34, -6), (12, 18, 12), schlacke)
        a.q((x - 6.5, 38, -6.5), (13, 10, 13), platte)           # Armschiene
        a.q((x - 5, 25, -6), (10, 9, 11), schlacke)              # Faust
    hm = m.k("hammer", "arm_r", (22, 29, 0))
    hm.q((20, 12, -2), (4, 36, 4), griff)
    hm.q((13, 1, -7), (18, 12, 14), hammerkopf)
    hm.q((12, 0, -8), (2, 14, 16), obsidian)
    hm.q((29, 0, -8), (2, 14, 16), obsidian)
    return m


def main():
    m = baue()
    m.bauen({
        "glutfuerst_p1": {"phase": 1},
        "glutfuerst_p2": {"phase": 2},
        "glutfuerst_p3": {"phase": 3},
        "glutfuerst_panzer": {"phase": 1, "panzer": True},
        "glutfuerst_schlitz": {"phase": 2, "schlitz": True},
        "glutfuerst_fuesse": {"phase": 2, "fuesse": True},
    })
    treffer("glutfuerst_treffer", "glutfuerst_p2")
    animationen("glutfuerst", {
        "stehen": {"loop": True, "laenge": 3.0, "knochen": {
            "rumpf": {"rotation": welle(3.0, 6, lambda p: [1.5 * math.sin(p * 2 * math.pi), 0, 0]),
                      "position": welle(3.0, 6, lambda p: [0, -0.6 + 0.6 * math.cos(p * 2 * math.pi), 0])},
            "kopf": {"rotation": welle(3.0, 6, lambda p: [-1.5 * math.sin(p * 2 * math.pi), 3 * math.sin(p * 2 * math.pi + 1), 0])},
            "arm_l": {"rotation": welle(3.0, 6, lambda p: [3 * math.sin(p * 2 * math.pi), 0, -2 - 2 * math.sin(p * 2 * math.pi)])},
            "arm_r": {"rotation": welle(3.0, 6, lambda p: [-2 * math.sin(p * 2 * math.pi), 0, 2 + 1.5 * math.sin(p * 2 * math.pi)])},
        }},
        "schlag": {"loop": False, "laenge": 1.2, "knochen": {
            "arm_r": {"rotation": {0.0: [0, 0, 0], 0.5: [-170, 0, -10], 0.7: [-20, 0, -5], 0.95: [-15, 0, -5], 1.2: [0, 0, 0]}},
            "hammer": {"rotation": {0.0: [0, 0, 0], 0.5: [-30, 0, 0], 0.7: [10, 0, 0], 1.2: [0, 0, 0]}},
            "rumpf": {"rotation": {0.0: [0, 0, 0], 0.5: [-10, -15, 0], 0.7: [18, 10, 0], 0.95: [15, 8, 0], 1.2: [0, 0, 0]}},
            "kopf": {"rotation": {0.0: [0, 0, 0], 0.5: [8, 0, 0], 0.7: [-12, 0, 0], 1.2: [0, 0, 0]}},
            "arm_l": {"rotation": {0.0: [0, 0, 0], 0.5: [-20, 0, -25], 0.7: [10, 0, -10], 1.2: [0, 0, 0]}},
        }},
        **abschnitte(
            # steigt bebend aus der Glut und stampft auf
            auftritt={"position": {0.0: [0, -100, 0], 3.0: [0, -4, 0], 3.2: [0, 6, 0], 3.4: [0, 0, 0], 4.0: [0, 0, 0]},
                      "rotation": {**beben(0.0, 3.0, [0, 0, 0], 1.2), 3.2: [-6, 0, 0], 3.4: [8, 0, 0], 3.8: [0, 0, 0], 4.0: [0, 0, 0]}},
            # taumelt nach vorn, baeumt sich auf
            wechsel={"rotation": {0.0: [0, 0, 0], 0.25: [-14, 0, 0], **beben(0.8, 3.4, [16, 0, 0], 1.2), 3.9: [-12, 0, 0], 4.2: [6, 0, 0], 4.6: [0, 0, 0], 5.0: [0, 0, 0]},
                     "scale": {0.0: [1, 1, 1], 3.4: [1, 1, 1], 3.9: [1.08, 1.08, 1.08], 4.6: [1, 1, 1], 5.0: [1, 1, 1]}},
            # bricht zusammen und versinkt
            sterben={"rotation": {0.0: [0, 0, 0], 0.4: [-10, 0, 0], **beben(1.2, 2.4, [16, 0, 0], 1.5), 5.0: [26, 0, 6]},
                     "position": {0.0: [0, 0, 0], 1.2: [0, 0, 0], 2.4: [0, -8, 0], 5.0: [0, -104, 0]}}),
    })


if __name__ == "__main__":
    main()
