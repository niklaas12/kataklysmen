"""Das Winterherz (Konzept 17.1): schwebendes Herz aus blauem Gletschereis (~4 Spielerhoehen), blasser pulsierender
Kern, Rippenkaefig aus Eiskristallen, darunter gefrorene Adern wie Eiszapfen bis zum Boden.
Phase 1 geschlossene Eishuelle, Phase 2 Huelle gebrochen (Kern frei), Phase 3 nur Kern und Rippen.

Varianten (WinterherzRenderer): p1..p3, panzer (dicke Reifkruste), leuchtet (Kern und Risse gleissend, Aufgabe
Fernkampf), treffer (Risse leuchten heller, Konzept: "Risse im Eis leuchten bei Treffern heller").
Teile: winterherz_saeule (Frostsaeule), winterherz_ader (Eisader), winterherz_splitter (Kernsplitter), je mit _leuchtet.
Aufruf: python gen/boss_winterherz.py
"""
import math

from modellbau import Modell, abschnitte, animationen, beben, welle, mische

EIS = [(214, 238, 252), (176, 214, 244), (138, 184, 232), (104, 154, 214), (78, 124, 192)]
KRISTALL = [(236, 250, 255), (196, 236, 252), (150, 212, 244), (110, 180, 230)]
REIF = [(246, 250, 252), (226, 236, 244), (204, 218, 232)]
ADER = [(70, 110, 180), (52, 86, 156), (38, 64, 128)]


def stufe(pal, v):
    return pal[min(len(pal) - 1, max(0, int(v * len(pal))))]


def riss_glow(f):
    v = f.v
    if v.get("treffer") or v.get("leuchtet"):
        return 1.0
    return {1: 0.35, 2: 0.55, 3: 0.75}.get(v.get("phase", 1), 0.35)


def eis(f, skala=10.0):
    d, kante = f.z(skala, 2)
    if kante < 0.075 and f.n(7.0, 8) > 0.35:
        g = riss_glow(f)
        c = mische((200, 236, 255), (255, 255, 255), g)
        return c + (255, g)
    c = stufe(EIS, 0.1 + 0.35 * d + 0.55 * f.n(4.0, 4))
    if f.zufall(3) < 0.012:
        c = (240, 250, 255)  # Luftblasen
    if f.v.get("panzer"):
        c = mische(c, stufe(REIF, f.n(2.0, 6)), 0.7)
    return c


def huelle(f):
    v = f.v
    ph = v.get("phase", 1)
    if v.get("panzer"):
        return eis(f)
    if ph >= 3:
        return None
    if ph == 2:
        loch = f.n(5.0, 9)
        if loch > 0.5:
            return None
        if loch > 0.42:
            return (230, 248, 255, 255, riss_glow(f))  # Bruchkante
    return eis(f)


def kern(f):
    v = f.v
    cx, cy = (f.w - 1) / 2, (f.h - 1) / 2
    d = math.hypot((f.x - cx) / max(1, cx), (f.y - cy) / max(1, cy)) / 1.414
    if v.get("matt"):
        c = stufe(KRISTALL[1:], 0.3 + 0.7 * f.n(2.0, 3))
        return mische(c, (90, 130, 180), 0.35)
    hell = 1.0 if v.get("leuchtet") else {1: 0.55, 2: 0.7, 3: 0.85}.get(v.get("phase", 1), 0.6)
    c = mische((250, 253, 255), (150, 200, 240), d * (1.3 - 0.3 * hell))
    _, kante = f.z(4.0, 5)
    if kante < 0.08:
        c = mische(c, (120, 180, 235), 0.5)
    return c + (255, hell * (1 - 0.5 * d))


def kristall(f):
    if f.seite in ("oben", "unten"):
        return KRISTALL[0]
    t = f.x / max(1, f.w - 1)
    streif = (f.x + int(f.n(4.0, 2) * 3)) % 3 == 0
    c = stufe(KRISTALL, 0.25 + 0.55 * t + (0.2 if streif else 0))
    g = 0.25 if f.v.get("phase", 1) >= 3 or f.v.get("leuchtet") else 0
    if f.zufall(4) < 0.05:
        return (255, 255, 255, 255, 0.6)
    return c + (255, g) if g else c


def ader(f):
    """Gefrorene Ader: dunkles, geronnenes Blau im Inneren, aussen Eiszapfen-Glanz, Laengsstreifen."""
    v = f.v
    if f.seite in ("oben", "unten"):
        return ADER[1]
    streif = (f.x + int(f.n(5.0, 3) * 4)) % 4
    if streif == 0:
        if v.get("leuchtet"):
            return (170, 230, 255, 255, 1.0)
        return ADER[0] + (255, 0.25)
    c = stufe(EIS, 0.35 + 0.4 * f.n(3.0, 1) + 0.25 * (f.y / max(1, f.h)))
    if f.zufall(2) < 0.05:
        c = (240, 250, 255)
    return c


def herz():
    m = Modell("winterherz", 256, bounds=(6, 8, 3.5))
    m.k("root")
    h = m.k("herz", "root", (0, 66, 0))
    k = m.k("kern", "herz", (0, 66, 0))
    k.q((-7, 58, -7), (14, 16, 14), kern)
    k.q((-4, 62, -9), (8, 8, 18), kern)
    hu = m.k("huelle", "herz", (0, 66, 0))
    hu.q((-15, 68, -10), (15, 15, 20), huelle)                     # linke Kammer
    hu.q((0, 69, -10), (15, 14, 20), huelle)                       # rechte Kammer
    hu.q((-13, 52, -11), (26, 18, 22), huelle)                     # Hauptkoerper
    hu.q((-9, 44, -8), (18, 8, 16), huelle)                        # Spitze
    hu.q((-5, 38, -5), (10, 6, 10), huelle)
    hu.q((-2, 34, -2), (4, 4, 4), huelle)
    # Gefaessstuempfe oben (Aorta, Venen) aus Eis
    hu.q((-6, 82, -3), (6, 10, 6), huelle, rotation=[0, 0, 15], pivot=[-3, 82, 0])
    hu.q((2, 82, -1), (5, 8, 5), huelle, rotation=[-10, 0, -20], pivot=[4, 82, 1])
    hu.q((-12, 80, 3), (4, 6, 4), huelle, rotation=[15, 0, 25], pivot=[-10, 80, 5])
    hu.q((-2, 90, -3), (8, 3, 6), huelle, rotation=[0, 0, -30], pivot=[-3, 91, 0])
    r = m.k("rippen", "herz", (0, 66, 0))
    # sechs Rippen, vorn und hinten offen (der Kern bleibt sichtbar), unregelmaessig wie gewachsene Kristalle
    for i in range(6):
        a = i * 60 + 30 + (i % 2) * 8
        r0 = 22 + (i % 3)
        rb = m.k("rippe%d" % i, "rippen", (0, 66, 0), rotation=[0, a, 0])
        rb.q((10, 38 + i % 2 * 2, -1.5), (3, 18, 3), kristall, rotation=[0, 0, -46], pivot=[11.5, 38 + i % 2 * 2, 0])
        rb.q((r0, 50, -1.5), (3, 24 - i % 2 * 3, 3), kristall)
        rb.q((r0, 73 - i % 2 * 3, -1.5), (3, 15, 3), kristall, rotation=[0, 0, 44 - i * 2], pivot=[r0 + 1.5, 73 - i % 2 * 3, 0])
        for j in range(2):
            y = 54 + j * 10 + (i % 3) * 2
            rb.q((r0 + 2, y, -1), (2, 6 + (i + j) % 3 * 2, 2), kristall, rotation=[(j * 30) - 15, 0, -58], pivot=[r0 + 2, y, 0])
    ad = m.k("adern", "root", (0, 40, 0))
    for j, (x, z, neig) in enumerate(((-6, -4, 4), (5, -3, -3), (0, 6, 2), (-8, 6, -5), (7, 5, 6))):
        teile = ((4, 38, 10), (3, 26, 12), (2, 12, 14), (1, 0, 12))
        for (b, y, hh) in teile:
            ad.q((x - b / 2, y, z - b / 2), (b, hh, b), ader, rotation=[neig * 0.5, 0, neig], pivot=[x, 48, z])
    m.bauen({
        "winterherz_p1": {"phase": 1},
        "winterherz_p2": {"phase": 2},
        "winterherz_p3": {"phase": 3},
        "winterherz_panzer": {"phase": 1, "panzer": True},
        "winterherz_leuchtet": {"phase": 2, "leuchtet": True},
        "winterherz_treffer": {"phase": 2, "treffer": True},
    })
    # Herzschlag: doppelter Schlag (lub-dub), Schweben
    animationen("winterherz", {
        "schlag": {"loop": True, "laenge": 1.0, "knochen": {
            "kern": {"scale": {0.0: [1, 1, 1], 0.1: [1.12, 1.12, 1.12], 0.2: [1, 1, 1], 0.3: [1.07, 1.07, 1.07], 0.45: [1, 1, 1], 1.0: [1, 1, 1]}},
            "huelle": {"scale": {0.0: [1, 1, 1], 0.1: [1.03, 1.03, 1.03], 0.2: [1, 1, 1], 0.3: [1.015, 1.015, 1.015], 0.45: [1, 1, 1], 1.0: [1, 1, 1]}},
            "herz": {"position": welle(1.0, 4, lambda p: [0, 1.2 * math.sin(p * 2 * math.pi), 0])},
            "adern": {"rotation": welle(1.0, 4, lambda p: [1.5 * math.sin(p * 2 * math.pi), 0, 1.5 * math.cos(p * 2 * math.pi)])},
        }},
        "splitter": {"loop": True, "laenge": 4.0, "knochen": {
            "rippen": {"rotation": {0.0: [0, 0, 0], 2.0: [0, 180, 0], 4.0: [0, 360, 0]}},
            "kern": {"scale": {0.0: [1, 1, 1], 0.15: [1.15, 1.15, 1.15], 0.3: [1, 1, 1], 0.7: [1.08, 1.08, 1.08], 0.85: [1, 1, 1],
                               2.0: [1, 1, 1], 2.4: [1.12, 1.12, 1.12], 2.6: [1, 1, 1], 4.0: [1, 1, 1]}},
            "herz": {"position": welle(4.0, 8, lambda p: [0, 1.5 * math.sin(p * 4 * math.pi), 0])},
        }},
        **abschnitte(
            # waechst mit jedem Herzschlag ein Stueck aus dem Eis
            auftritt={"scale": {t: [s] * 3 for t, s in ((0.0, 0.03), (0.6, 0.03), (0.75, 0.34), (0.95, 0.28), (1.4, 0.28), (1.55, 0.62),
                                                        (1.75, 0.54), (2.2, 0.54), (2.35, 0.88), (2.55, 0.8), (3.0, 0.8), (3.15, 1.08), (3.4, 1.0), (4.0, 1.0))}},
            # die Huelle reisst: Ruck, Zittern, das Herz faengt sich
            wechsel={"rotation": {0.0: [0, 0, 0], 0.2: [-8, 0, 5], **beben(0.6, 3.2, [0, 0, 0], 2.2), 3.6: [0, 0, 0], 5.0: [0, 0, 0]},
                     "scale": {t: [s] * 3 for t, s in ((0.0, 1.0), (0.15, 1.14), (0.5, 0.92), (3.2, 0.92), (3.4, 1.08), (3.8, 1.0), (5.0, 1.0))}},
            # drei schwaechere Schlaege, dann schmilzt es
            sterben={"scale": {0.0: [1, 1, 1], 0.15: [1.12, 1.12, 1.12], 0.35: [1, 1, 1], 1.1: [1, 1, 1], 1.25: [1.07, 1.07, 1.07], 1.45: [1, 1, 1],
                               2.4: [1, 1, 1], 2.55: [1.03, 1.03, 1.03], 2.75: [1, 1, 1], 3.2: [1, 1, 1], 4.2: [1.12, 0.42, 1.12], 5.0: [1.25, 0.03, 1.25]},
                     "rotation": {0.0: [0, 0, 0], 2.75: [0, 0, 0], 4.2: [0, 0, 5], 5.0: [0, 0, 0]}}),
    })


def teile():
    s = Modell("winterherz_saeule", 128, bounds=(3, 6, 2.5))
    t = s.k("teil", None, (0, 0, 0))
    t.q((-8, 0, -8), (16, 70, 16), eis)
    t.q((-11, 0, -11), (22, 6, 22), eis)                            # Sockel
    t.q((-5, 70, -5), (10, 8, 10), kristall)                       # Spitze
    t.q((-2, 78, -2), (4, 6, 4), kristall)
    for i, (x, z, rz, rx, h, y) in enumerate(((7, -2, -20, 0, 26, 10), (-11, -1, 22, 0, 22, 24), (-2, 6, 0, 22, 30, 32), (-1, -11, 0, -20, 18, 46))):
        t.q((x, y, z), (4, h, 4), kristall, rotation=[rx, 0, rz], pivot=[x + 2, y, z + 2])
    s.bauen({"winterherz_saeule": {"phase": 1}, "winterherz_saeule_leuchtet": {"phase": 3, "leuchtet": True}})

    a = Modell("winterherz_ader", 64, bounds=(2, 3, 1.25))
    t = a.k("teil", None, (0, 40, 0))
    t.q((-5, 28, -5), (10, 12, 10), ader)
    t.q((-4, 16, -4), (8, 12, 8), ader, rotation=[0, 0, 4], pivot=[0, 28, 0])
    t.q((-3, 6, -3), (6, 10, 6), ader, rotation=[0, 0, -3], pivot=[0, 16, 0])
    t.q((-1.5, 0, -1.5), (3, 6, 3), ader)
    for (x, z, y) in ((4, -1, 24), (-6, 1, 18), (0, 3, 10)):
        t.q((x, y - 8, z), (2, 8, 2), kristall)                     # Seitenzapfen
    a.bauen({"winterherz_ader": {}, "winterherz_ader_leuchtet": {"leuchtet": True}})

    sp = Modell("winterherz_splitter", 64, bounds=(1.5, 1.5, 0.5))
    t = sp.k("teil", None, (0, 8, 0))
    t.q((-4, 4, -4), (8, 8, 8), kern, rotation=[45, 0, 45], pivot=[0, 8, 0])
    t.q((-2, 6, -2), (4, 4, 4), kristall, rotation=[0, 45, 0], pivot=[0, 8, 0])
    t.q((-1.5, -2, -1.5), (3, 20, 3), kristall, rotation=[20, 0, 15], pivot=[0, 8, 0])
    t.q((-1, 2, -6), (2, 12, 2), kristall, rotation=[-50, 0, -30], pivot=[0, 8, -5])
    t.q((-6, 6, -1), (12, 2, 2), kristall, rotation=[0, 30, 25], pivot=[0, 7, 0])
    sp.bauen({"winterherz_splitter": {"phase": 3, "matt": True}, "winterherz_splitter_leuchtet": {"phase": 3, "leuchtet": True}})

    animationen("winterherz_teil", {
        "ruhig": {"loop": True, "laenge": 4.0, "knochen": {
            "teil": {"rotation": welle(4.0, 8, lambda p: [0, 6 * math.sin(p * 2 * math.pi), 0])}}},
        "leuchten": {"loop": True, "laenge": 0.8, "knochen": {
            "teil": {"scale": {0.0: [1, 1, 1], 0.4: [1.12, 1.12, 1.12], 0.8: [1, 1, 1]}}}},
    })


if __name__ == "__main__":
    herz()
    teile()
