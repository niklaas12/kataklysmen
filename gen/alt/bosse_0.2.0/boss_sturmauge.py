"""Das Sturmauge (Konzept 17.3): kein Koerper, ein riesiges Wolkenauge. Wirbelring aus dunkelgruenen Wolken, Iris aus
weiss-blauem Blitz mit senkrechter Pupille, Blitzboegen kreisen wie Wimpern. Phase 1 halb geschlossen und ruhig,
Phase 2 weit offen, Phase 3 gluehend weiss.

Varianten (SturmaugeRenderer): p1..p3, panzer (Lider ganz zu, dichte Wolkendecke), leuchtet (Iris gleissend, Aufgabe
Fernkampf). Wolkenarm: sturmauge_arm.
Die Lider sind eigene Quader, die je Variante deckend oder durchsichtig (Alpha 0) gemalt werden.
Aufruf: python gen/boss_sturmauge.py
"""
import math

from modellbau import Modell, abschnitte, animationen, groesse, welle, mische

WOLKE = [(150, 176, 146), (118, 146, 116), (90, 118, 92), (68, 94, 72), (50, 72, 56)]
BLITZ = [(255, 255, 255), (220, 240, 255), (170, 214, 255), (120, 180, 255)]


def stufe(pal, v):
    return pal[min(len(pal) - 1, max(0, int(v * len(pal))))]


def wolke(f):
    v = f.v
    ph = v.get("phase", 1)
    t = f.y / max(1, f.h - 1) if f.seite not in ("oben", "unten") else (0.0 if f.seite == "oben" else 1.0)
    # Wolkenballen: helle Kuppen, dunkle Taeler
    d, _ = f.z(5.0, 3)
    c = stufe(WOLKE, 0.1 + 0.35 * t + 0.35 * d + 0.25 * f.n(3.0, 2))
    if v.get("panzer") or f.q.param.get("dunst"):
        c = mische(c, (46, 56, 50), 0.45)
    # Wetterleuchten in den Wolken (selten, ab Phase 2 oefter)
    _, kante = f.z(10.0, 4)
    blitz = kante < 0.05 and f.n(8.0, 5) > (0.8 if ph == 1 else 0.7 if ph == 2 else 0.55)
    if blitz:
        return BLITZ[1] + (255, 1.0)
    if ph == 3 and f.rand() == 0:
        return mische(c, (230, 240, 255), 0.7) + (255, 0.7)
    return c


def lid(f):
    """Lid aus Wolke: sichtbar in Phase 1 (oben) bzw. im Panzer (beide)."""
    v = f.v
    welches = f.q.param["lid"]
    if v.get("panzer") or (v.get("phase", 1) == 1 and welches == "oben" and not v.get("leuchtet")):
        if f.seite == "vorn" and ((welches == "oben" and f.y == f.h - 1) or (welches == "unten" and f.y == 0)):
            return (24, 36, 30)  # Lidkante
        return wolke(f)
    return None


def iris(f):
    v = f.v
    ph = v.get("phase", 1)
    cx, cy = (f.w - 1) / 2, (f.h - 1) / 2
    dx, dy = f.x - cx, f.y - cy
    r = math.hypot(dx, dy) / max(1, min(cx, cy))
    a = math.atan2(dy, dx)
    strahl = 0.5 + 0.5 * math.sin(a * 9 + f.n(3.0, 2) * 6)
    t = 0.15 + 0.5 * r + 0.35 * (1 - strahl)
    if ph == 3 or v.get("leuchtet"):
        t *= 0.4
    c = stufe(BLITZ, t)
    if f.seite != "vorn":
        c = BLITZ[3]
    if r > 0.92:
        c = (60, 110, 200)
    return c + (255, 1.0)


def pupille(f):
    if f.seite == "vorn" and f.rand() == 0:
        return (90, 160, 255, 255, 1.0) if f.v.get("leuchtet") else (40, 70, 140)
    if f.v.get("leuchtet"):
        return (200, 230, 255, 255, 0.6)
    return (10, 14, 26)


def blitzbogen(f):
    if f.zufall(2) < 0.15:
        return BLITZ[2] + (255, 1.0)
    return BLITZ[0] + (255, 1.0)


def auge():
    m = Modell("sturmauge", 256, bounds=(7, 7, 2.5))
    m.k("root")
    ring = m.k("ring", "root", (0, 40, 0))
    # aeusserer und innerer Wolkenring plus auslaufende Spiralarme, alles in der x-y-Ebene (Blick nach Norden)
    for i in range(14):
        a = i / 14 * 2 * math.pi
        r = 31 + (i % 3) * 2
        s = 13 + (i * 5) % 6
        x, y = math.cos(a) * r, 40 + math.sin(a) * r
        ring.q((x - s / 2, y - s / 2, -6 + (i % 2) * 2), (s, s, 10 + (i % 3) * 2), wolke, rotation=[0, 0, math.degrees(a)], pivot=[x, y, 0])
    for i in range(10):
        a = (i + 0.5) / 10 * 2 * math.pi
        x, y = math.cos(a) * 21, 40 + math.sin(a) * 21
        ring.q((x - 5, y - 5, -3), (10, 10, 8), wolke, rotation=[0, 0, math.degrees(a)], pivot=[x, y, 0])
    for j in range(4):
        a0 = j / 4 * 2 * math.pi
        for k in range(3):
            a = a0 + 0.25 + k * 0.2
            r = 38 + k * 5
            s = 10 - k * 3
            x, y = math.cos(a) * r, 40 + math.sin(a) * r
            ring.q((x - s / 2, y - s / 2, -2), (s, s, 6), wolke, rotation=[0, 0, math.degrees(a)], pivot=[x, y, 0])
    dunst = m.k("dunst", "ring", (0, 40, 0))
    dunst.q((-20, 20, 2), (40, 40, 3), wolke, dunst=True)
    ir = m.k("iris", "root", (0, 40, 0))
    ir.q((-12, 31, -2), (24, 18, 3), iris)
    ir.q((-9, 28, -2), (18, 24, 3), iris)
    ir.q((-11, 29, -2.1), (22, 22, 3), iris)
    ir.q((-2, 30, -3.5), (4, 20, 2), pupille)
    lider = m.k("lider", "root", (0, 40, 0))
    lider.q((-17, 40, -6), (34, 15, 4), lid, lid="oben")
    lider.q((-17, 25, -6), (34, 15, 4), lid, lid="unten")
    wi = m.k("wimpern", "ring", (0, 40, 0))
    for i in range(12):
        a = i / 12 * 360 + 15
        rad = math.radians(a)
        x, y = math.cos(rad) * 26, 40 + math.sin(rad) * 26
        # Zickzack: zwei Stuecke mit versetztem Winkel
        wi.q((x - 1, y, -9), (2, 12, 1), blitzbogen, rotation=[0, 0, a - 90 + 28], pivot=[x, y, -8.5])
        x2, y2 = math.cos(rad) * 36, 40 + math.sin(rad) * 36
        wi.q((x2 - 1, y2, -9), (2, 10, 1), blitzbogen, rotation=[0, 0, a - 90 - 28], pivot=[x2, y2, -8.5])
    m.bauen({
        "sturmauge_p1": {"phase": 1},
        "sturmauge_p2": {"phase": 2},
        "sturmauge_p3": {"phase": 3},
        "sturmauge_panzer": {"phase": 1, "panzer": True},
        "sturmauge_leuchtet": {"phase": 2, "leuchtet": True},
    })
    animationen("sturmauge", {
        "ruhig": {"loop": True, "laenge": 6.0, "knochen": {
            "ring": {"rotation": {0.0: [0, 0, 0], 3.0: [0, 0, -180], 6.0: [0, 0, -360]}},
            "wimpern": {"rotation": {0.0: [0, 0, 0], 3.0: [0, 0, 90], 6.0: [0, 0, 180]}},
            "iris": {"scale": welle(6.0, 6, lambda p: [1 + 0.04 * math.sin(p * 2 * math.pi)] * 2 + [1])},
        }},
        "wirbel": {"loop": True, "laenge": 2.0, "knochen": {
            "ring": {"rotation": {0.0: [0, 0, 0], 1.0: [0, 0, -180], 2.0: [0, 0, -360]}},
            "wimpern": {"rotation": {0.0: [0, 0, 0], 1.0: [0, 0, 180], 2.0: [0, 0, 360]}},
            "iris": {"scale": welle(2.0, 8, lambda p: [1 + 0.08 * math.sin(p * 4 * math.pi)] * 2 + [1])},
        }},
        # Drehungen enden immer bei 0: Sonst spulte das Modell sie am Ende des Abschnitts zurueck
        **abschnitte(
            # senkt sich als Wirbel aus den Wolken
            auftritt={"position": {0.0: [0, 220, 0], 1.0: [0, 120, 0], 2.0: [0, 45, 0], 3.0: [0, 0, 0], 4.0: [0, 0, 0]},
                      "rotation": {0.0: [0, -1440, 0], 1.0: [0, -760, 0], 2.0: [0, -260, 0], 3.0: [0, -30, 0], 3.4: [0, 0, 0], 4.0: [0, 0, 0]},
                      "scale": {0.0: [0.2, 0.2, 0.2], 3.0: [1, 1, 1], 3.3: [1.08, 1.08, 1.08], 3.6: [1, 1, 1], 4.0: [1, 1, 1]}},
            # Knall, dann dreht sich der Sturm aus
            wechsel={**groesse(40, {0.0: 1.0, 0.15: 1.2, 0.6: 0.85, 3.0: 0.95, 3.5: 1.06, 3.9: 1.0, 5.0: 1.0}),
                     "rotation": {0.0: [0, -1080, 0], 1.0: [0, -540, 0], 2.0: [0, -200, 0], 3.0: [0, -40, 0], 3.6: [0, 0, 0], 5.0: [0, 0, 0]}},
            # wirbelt immer schneller und faellt in sich zusammen
            sterben={**groesse(40, {0.0: 1.0, 0.2: 1.15, 0.8: 1.0, 3.0: 0.75, 4.4: 0.3, 5.0: 0.02}),
                     "rotation": {0.0: [0, -2160, 0], 1.0: [0, -2040, 0], 2.5: [0, -1500, 0], 4.0: [0, -640, 0], 5.0: [0, 0, 0]}}),
    })


def arm():
    m = Modell("sturmauge_arm", 128, bounds=(3, 2, 0.75))
    m.k("root")
    a = m.k("arm", "root", (0, 6, 0))
    for i, (z, s) in enumerate(((14, 14), (4, 16), (-6, 14), (-14, 11))):
        a.q((-s / 2, 6 - s / 2 + (i % 2), z - s / 2), (s, s - 2, s), wolke)
    for k, x in enumerate((-5, 0, 5)):
        a.q((x - 2, 3, -26), (4, 4, 8), wolke, rotation=[0, (k - 1) * -18, 0], pivot=[x, 5, -18])
        a.q((x - 1, 4, -30), (2, 2, 4), blitzbogen, rotation=[0, (k - 1) * -18, 0], pivot=[x, 5, -18])
    for z in (-10, 0, 10):
        a.q((-0.5, 12, z - 4), (1, 1, 8), blitzbogen, rotation=[0, 30, 0])
    m.bauen({"sturmauge_arm": {"phase": 2}})
    animationen("sturmauge_arm", {
        "schweben": {"loop": True, "laenge": 3.0, "knochen": {
            "arm": {"position": welle(3.0, 6, lambda p: [0, 2 * math.sin(p * 2 * math.pi), 0]),
                    "rotation": welle(3.0, 6, lambda p: [4 * math.sin(p * 2 * math.pi + 1), 0, 3 * math.sin(p * 2 * math.pi)])}}},
        "liegen": {"loop": True, "laenge": 2.0, "knochen": {
            "arm": {"scale": {0.0: [1, 1, 1], 1.0: [1.06, 0.9, 1.06], 2.0: [1, 1, 1]}}}},
    })


if __name__ == "__main__":
    auge()
    arm()
