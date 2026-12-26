"""Der Lichtschlinger (Konzept 17.5): Wesen aus lichtschluckenden Schatten, hoch und schmal, ueberlange Arme, Maul
statt Gesicht, kalte violett-blaue Kontur, Koerper wie ein Loch in der Szene, im Koerper ein gestohlenes Licht als Kern.

Varianten (LichtschlingerRenderer): p1..p3 (Kontur und Risse nehmen zu), panzer (Schattenhaut geschlossen, Kern
verdeckt), kern (Kern liegt frei und gleisst, Aufgabe Fernkampf), maul (Maul offen, Sog), treffer.
Teile: altar_an / altar_aus (Altar der Halle), schattenhand.
Aufruf: python gen/boss_lichtschlinger.py
"""
import math

from modellbau import Modell, abschnitte, animationen, beben, groesse, welle, mische, treffer

LOCH = [(14, 10, 22), (10, 8, 17), (7, 5, 12), (4, 3, 8)]
KONTUR = (126, 104, 255)
KONTUR_KALT = (96, 140, 255)
LICHT = [(255, 252, 230), (255, 236, 170), (255, 210, 110), (230, 160, 70)]
STEIN = [(92, 92, 104), (74, 74, 86), (58, 58, 70), (44, 44, 54)]


def stufe(pal, v):
    return pal[min(len(pal) - 1, max(0, int(v * len(pal))))]


def schatten(f):
    """Fast schwarz, die Kanten jedes Quaders tragen die leuchtende Kontur."""
    v = f.v
    ph = v.get("phase", 1)
    # Kontur nur an den senkrechten Kanten (Silhouette), unterbrochen, nach oben ausfransend wie Rauch
    if f.seite not in ("oben", "unten") and f.x in (0, f.w - 1) and f.n(3.0, 9) > 0.3:
        c = KONTUR if f.n(6.0, 10) > 0.5 else KONTUR_KALT
        return c + (255, 0.9)
    if f.seite not in ("oben", "unten") and f.x in (1, f.w - 2) and f.n(3.0, 9) > 0.75:
        return mische(KONTUR, LOCH[0], 0.5) + (255, 0.5)
    _, kante = f.z(8.0, 3)
    risse = {1: 0.0, 2: 0.035, 3: 0.06}.get(ph, 0)
    if v.get("panzer"):
        risse = 0
    if kante < risse and f.n(5.0, 6) > 0.45:
        return mische(KONTUR, (40, 20, 80), 0.4) + (255, 0.6)
    c = stufe(LOCH, 0.3 + 0.5 * f.n(4.0, 2) + 0.2 * f.zufall())
    if v.get("panzer"):
        # Schattenhaut: glatte, schuppige Schicht mit mattem Glanz
        if (f.x // 2 + f.y // 3) % 3 == 0:
            c = (30, 24, 48)
    return c


def kern(f):
    v = f.v
    if v.get("panzer"):
        return (20, 14, 34) if f.rand() else KONTUR + (255, 0.5)
    hell = 1.0 if v.get("kern") else {1: 0.55, 2: 0.7, 3: 0.85}.get(v.get("phase", 1), 0.6)
    cx, cy = (f.w - 1) / 2, (f.h - 1) / 2
    d = math.hypot(f.x - cx, f.y - cy) / max(1, cx)
    c = stufe(LICHT, d * (1.1 - 0.4 * hell))
    return c + (255, hell)


def maul(f):
    v = f.v
    if f.seite != "vorn":
        return schatten(f)
    offen = v.get("maul")
    x, y, w, h = f.x, f.y, f.w, f.h
    # Zahnreihen links und rechts des senkrechten Spalts
    if x in (0, w - 1):
        return (196, 186, 230) if y % 2 == 0 else (60, 50, 90)
    if offen:
        t = abs(x - (w - 1) / 2) / max(1, (w - 1) / 2)
        return mische((240, 220, 255), (110, 70, 220), t) + (255, 1.0)
    return (2, 1, 4)


def arm(f):
    if f.q.param.get("kralle") and f.y >= f.h - 2:
        return (150, 140, 220, 255, 0.5)
    return schatten(f)


def lichtschlinger():
    m = Modell("lichtschlinger", 128, bounds=(3, 6, 2.5))
    rt = m.k("root")
    sl = m.k("schleppe", "root", (0, 30, 0))
    sl.q((-6, 20, -4), (12, 10, 8), schatten)
    sl.q((-4.5, 10, -3), (9, 10, 6), schatten, rotation=[6, 0, 0], pivot=[0, 20, 0])
    sl.q((-3, 0, -2), (6, 10, 4), schatten, rotation=[12, 0, 0], pivot=[0, 20, 0])
    for i, (x, z, h, rx, rz) in enumerate(((-6, -4, 16, -8, -10), (4, -4, 14, -6, 12), (-5, 3, 18, 14, -6), (3, 3, 15, 16, 8), (-1, -5, 12, -14, 0))):
        sl.q((x, 24 - h, z), (2, h, 1), schatten, rotation=[rx, 0, rz], pivot=[x + 1, 24, z])
    r = m.k("rumpf", "root", (0, 30, 0))
    r.q((-6, 30, -4), (12, 10, 8), schatten)
    r.q((-5, 40, -4), (10, 20, 8), schatten)
    r.q((-7, 58, -4.5), (14, 10, 9), schatten)
    r.q((-11, 65, -4), (22, 4, 8), schatten)
    # Rippen der Hoehle, in der der Kern sitzt
    for y in (47, 51, 55):
        r.q((-6, y, -5), (3, 1, 2), schatten)
        r.q((3, y, -5), (3, 1, 2), schatten)
    k = m.k("kern", "rumpf", (0, 51, -4))
    k.q((-2.5, 48.5, -6.5), (5, 5, 5), kern, rotation=[0, 0, 45], pivot=[0, 51, -4])
    kp = m.k("kopf", "rumpf", (0, 69, 0), rotation=[10, 0, 0])
    kp.q((-5, 69, -5), (10, 15, 9), schatten)
    kp.q((-4, 84, -3), (8, 4, 7), schatten)
    kp.q((-4, 82, 1), (2, 12, 2), schatten, rotation=[-35, 0, 10], pivot=[-3, 84, 2])
    kp.q((2, 82, 1), (2, 12, 2), schatten, rotation=[-35, 0, -10], pivot=[3, 84, 2])
    mb = m.k("maul", "kopf", (0, 77, -5))
    mb.q((-3, 71, -5.5), (6, 12, 1), maul)
    for s, name in ((-1, "arm_l"), (1, "arm_r")):
        x = s * 11
        a = m.k(name, "rumpf", (x, 68, 0), rotation=[0, 0, s * 4])
        a.q((x - 2, 44, -2), (4, 24, 4), arm)
        a.q((x - 1.5, 18, -1.5), (3, 27, 3), arm)
        a.q((x - 2.5, 13, -2), (5, 5, 4), arm)
        for j, dz in enumerate((-1.5, 0, 1.5)):
            a.q((x - 0.5 + (j - 1) * 1.6, 0, dz - 0.5), (1, 14, 1), arm, kralle=True,
                rotation=[(j - 1) * 6, 0, s * -(j - 1) * 4], pivot=[x, 14, dz])
    m.bauen({
        "lichtschlinger_p1": {"phase": 1},
        "lichtschlinger_p2": {"phase": 2},
        "lichtschlinger_p3": {"phase": 3},
        "lichtschlinger_panzer": {"phase": 2, "panzer": True},
        "lichtschlinger_kern": {"phase": 2, "kern": True},
        "lichtschlinger_maul": {"phase": 2, "maul": True},
    })
    treffer("lichtschlinger_treffer", "lichtschlinger_p2")
    animationen("lichtschlinger", {
        "schweben": {"loop": True, "laenge": 4.0, "knochen": {
            "root": {"position": welle(4.0, 8, lambda p: [0, 1.5 * math.sin(p * 2 * math.pi), 0])},
            "schleppe": {"rotation": welle(4.0, 8, lambda p: [6 * math.sin(p * 2 * math.pi + 1), 0, 4 * math.sin(p * 2 * math.pi)])},
            "arm_l": {"rotation": welle(4.0, 8, lambda p: [5 * math.sin(p * 2 * math.pi), 0, -4 - 3 * math.sin(p * 2 * math.pi + 0.5)])},
            "arm_r": {"rotation": welle(4.0, 8, lambda p: [-5 * math.sin(p * 2 * math.pi), 0, 4 + 3 * math.sin(p * 2 * math.pi + 0.5)])},
            "kopf": {"rotation": welle(4.0, 8, lambda p: [10 + 3 * math.sin(p * 2 * math.pi), 6 * math.sin(p * 2 * math.pi + 2), 0])},
            "kern": {"scale": welle(4.0, 8, lambda p: [1 + 0.1 * max(0, math.sin(p * 4 * math.pi))] * 3)},
        }},
        "maul": {"loop": True, "laenge": 1.0, "knochen": {
            "kopf": {"rotation": {0.0: [-15, 0, 0], 0.5: [-20, 0, 0], 1.0: [-15, 0, 0]}},
            "maul": {"scale": {0.0: [1.8, 1.15, 1], 0.5: [2.1, 1.25, 1], 1.0: [1.8, 1.15, 1]}},
            "arm_l": {"rotation": {0.0: [-60, 0, -25], 0.5: [-65, 0, -28], 1.0: [-60, 0, -25]}},
            "arm_r": {"rotation": {0.0: [-60, 0, 25], 0.5: [-65, 0, 28], 1.0: [-60, 0, 25]}},
        }},
        "fressen": {"loop": False, "laenge": 1.0, "knochen": {
            "kopf": {"rotation": {0.0: [-20, 0, 0], 0.4: [35, 0, 0], 1.0: [10, 0, 0]}},
            "maul": {"scale": {0.0: [2.1, 1.25, 1], 0.4: [0.6, 1, 1], 0.6: [1.3, 1.1, 1], 1.0: [1, 1, 1]}},
            "arm_l": {"rotation": {0.0: [-65, 0, -28], 0.4: [-10, 0, 20], 1.0: [0, 0, 0]}},
            "arm_r": {"rotation": {0.0: [-65, 0, 28], 0.4: [-10, 0, -20], 1.0: [0, 0, 0]}},
        }},
        # Drehungen enden immer bei 0: Sonst spulte das Modell sie am Ende des Abschnitts zurueck
        **abschnitte(
            # ein Spalt aus Dunkelheit schiesst auf und oeffnet sich
            auftritt={"scale": {0.0: [0.04, 0.02, 0.04], 0.4: [0.04, 0.02, 0.04], 0.9: [0.04, 1.12, 0.04], 2.2: [0.08, 1.1, 0.08],
                                3.1: [1.12, 1, 1.12], 3.5: [1, 1, 1], 4.0: [1, 1, 1]}},
            # blaeht sich auf, zittert, zieht sich zusammen
            wechsel={**groesse(45, {0.0: 1.0, 0.2: 1.22, 0.7: 0.88, 3.2: 0.92, 3.6: 1.1, 4.1: 1.0, 5.0: 1.0}),
                     "rotation": {0.0: [0, 0, 0], **beben(0.6, 3.2, [0, 0, 0], 2.0), 3.6: [0, 0, 0], 5.0: [0, 0, 0]}},
            # sein eigenes Licht verschlingt ihn
            sterben={**groesse(45, {0.0: 1.0, 0.3: 1.25, 1.0: 1.02, 2.6: 0.85, 4.2: 0.35, 5.0: 0.02}),
                     "rotation": {0.0: [0, -1080, 0], 1.0: [0, -1040, 0], 2.6: [0, -760, 0], 4.2: [0, -260, 0], 5.0: [0, 0, 0]}}),
    })


def stein(f):
    v = f.v
    d, kante = f.z(5.0, 2)
    if f.q.param.get("runen") and f.seite in ("vorn", "hinten", "links", "rechts"):
        # eingeritzte Runen: kurze Striche in einem Band
        if 2 <= f.y <= f.h - 3 and (f.x % 4 == 1) and f.zufall(f.x // 4) < 0.8 and (f.y + f.x // 4) % 3 != 0:
            return (LICHT[2] + (255, 0.9)) if v.get("an") else (70, 60, 100)
    c = stufe(STEIN, 0.2 + 0.4 * d + 0.4 * f.n(3.0, 4))
    if kante < 0.05:
        c = STEIN[3]
    return c


def flamme(f):
    v = f.v
    if not v.get("an"):
        return None
    t = f.y / max(1, f.h - 1) if f.seite not in ("oben", "unten") else 0.0
    c = stufe(LICHT, 0.1 + 0.8 * t + 0.2 * f.n(2.0, 3))
    return c + (255, 1.0)


def glut(f):
    if f.v.get("an"):
        return stufe(LICHT[1:], f.zufall()) + (255, 1.0)
    if f.zufall(2) < 0.15:
        return (120, 40, 20, 255, 0.4)
    return (40, 36, 40)


def altar():
    m = Modell("altar", 64, bounds=(2, 2.5, 0.7))
    m.k("root")
    so = m.k("sockel", "root", (0, 0, 0))
    so.q((-8, 0, -8), (16, 4, 16), stein)
    so.q((-6, 4, -6), (12, 4, 12), stein, runen=True)
    sa = m.k("saeule", "sockel", (0, 8, 0))
    sa.q((-3.5, 8, -3.5), (7, 10, 7), stein, runen=True)
    sc = m.k("schale", "saeule", (0, 18, 0))
    sc.q((-7, 18, -7), (14, 3, 14), stein)
    for (x, z, w, d) in ((-7, -7, 14, 1), (-7, 6, 14, 1), (-7, -6, 1, 12), (6, -6, 1, 12)):
        sc.q((x, 21, z), (w, 2, d), stein)
    sc.q((-6, 21, -6), (12, 1, 12), glut)
    fl = m.k("flamme", "schale", (0, 22, 0))
    fl.q((-3, 22, -3), (6, 7, 6), flamme)
    fl.q((-2, 27, -1), (3, 6, 3), flamme, rotation=[0, 20, 8])
    fl.q((-0.5, 31, -1.5), (2, 4, 2), flamme, rotation=[0, -15, -10])
    m.bauen({"altar_an": {"an": True}, "altar_aus": {}})
    animationen("altar", {
        "brennen": {"loop": True, "laenge": 1.0, "knochen": {
            "flamme": {"scale": {0.0: [1, 1, 1], 0.25: [1.1, 1.2, 1.1], 0.5: [0.95, 0.9, 0.95], 0.75: [1.05, 1.15, 1.05], 1.0: [1, 1, 1]},
                       "rotation": {0.0: [0, 0, 0], 0.5: [0, 45, 0], 1.0: [0, 90, 0]}}}},
        "aus": {"loop": True, "laenge": 1.0, "knochen": {
            "flamme": {"scale": {0.0: [0.01, 0.01, 0.01], 1.0: [0.01, 0.01, 0.01]}}}},
    })


def hand():
    m = Modell("schattenhand", 64, bounds=(2, 3, 1.0))
    m.k("root")
    u = m.k("unterarm", "root", (0, 0, 0))
    u.q((-3, 0, -3), (6, 20, 6), schatten)
    u.q((-4, 0, -4), (8, 3, 8), schatten)                     # Schattenlache am Boden
    hd = m.k("hand", "unterarm", (0, 20, 0))
    hd.q((-5, 20, -2), (10, 6, 4), schatten)
    hd.q((4, 19, -1.5), (2, 6, 3), arm, rotation=[0, 0, -30], pivot=[5, 20, 0])  # Daumen
    for i, x in enumerate((-4.5, -1.5, 1.5, 4.5)):
        fb = m.k("finger%d" % i, "hand", (x, 26, 0))
        fb.q((x - 1, 26, -1), (2, 8, 2), schatten)
        fb.q((x - 0.5, 33, -0.5), (1, 6, 1), arm, kralle=True, rotation=[-25, 0, 0], pivot=[x, 34, 0])
    m.bauen({"schattenhand": {"phase": 2}})
    animationen("schattenhand", {
        "greifen": {"loop": True, "laenge": 1.2, "knochen": {
            "unterarm": {"rotation": {0.0: [0, 0, 0], 0.4: [-12, 0, 5], 0.8: [8, 0, -4], 1.2: [0, 0, 0]}},
            **{"finger%d" % i: {"rotation": {0.0: [0, 0, 0], 0.4: [-50 - 5 * i, 0, 0], 0.8: [-10, 0, 0], 1.2: [0, 0, 0]}} for i in range(4)},
        }},
    })


if __name__ == "__main__":
    lichtschlinger()
    altar()
    hand()
