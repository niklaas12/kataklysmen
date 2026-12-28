"""Das Winterherz: ein Herz aus dunklem Gletschereis, das sich wie eine Geode in zwei Haelften oeffnet, mit Rippen als Krallen.

    python gen/boss_winterherz.py            schreibt Modell, Texturen, Animationen und Takte, dazu Saeule, Ader und Splitter
    python gen/boss_winterherz.py <ordner>   dazu Filmstreifen zur Kontrolle

Es schwebt: Der Nullpunkt liegt zwei Bloecke ueber dem Boden, die Adern haengen bis hinunter. Phase 1 geschlossen, Phase 2
aufgebrochen, Phase 3 ohne Schale: Rueckgrat, Rippen und der blanke Kern, um den Truemmer kreisen.
"""
import os
import sys

from figur import *

P = {
    "p1": dict(eis="#3f72c2", eis2="#233f88", riss=0.25, hell="#c9f6ff", dunkel="#6fc3ee"),
    "p2": dict(eis="#3763b4", eis2="#1d3377", riss=0.5, hell="#dcfaff", dunkel="#7fd0f5"),
    "p3": dict(eis="#4f86d2", eis2="#2a4a99", riss=0.7, hell="#f0fdff", dunkel="#9fe0fa"),
}


def v(n):
    return lambda d: d[n]


SCHALE = Stoff(v("eis"), unten=v("eis2"), flecken=0.35, kante=0.7, adern=(v("hell"), v("dunkel"), v("riss"), 1.0))
RUECKEN = Stoff("#2b4a93", unten="#1b2f69", flecken=0.4, kante=0.6)
RIPPE = Stoff("#e4f3ff", unten="#a3c8ec", flecken=0.25, kante=0.8)
KRALLE = Stoff("#ffffff", unten="#c9e4fa", flecken=0.15, kante=0.6)
KRISTALL = Stoff("#7fc4f2", unten="#3f7fd0", flecken=0.3, kante=0.9)
SPITZE = Stoff("#f3fbff", unten="#b4defa", flecken=0.2, kante=0.6)
KERN = Stoff("#fff2f8", unten="#cfe9ff", flecken=0.4, kante=0.0, glut=1.0, skala=3)
KERN2 = Stoff("#ffd9ea", unten="#f4f0ff", flecken=0.4, kante=0.0, glut=1.0, skala=3)
GLANZ = Stoff("#ffffff", unten="#e6faff", flecken=0.2, kante=0.0, glut=1.0)
AUGE = Stoff("#e9feff", unten="#8fe9ff", flecken=0.0, kante=0.0, glut=1.0)
HOEHLE = glatt("#0f1a44")
ADER = Stoff("#4a63b8", unten="#2a3a82", flecken=0.3, kante=0.4, adern=("#a8e8ff", "#5fa8e6", 0.8, 0.9))
SCHNEE = Stoff("#f4f8fc", unten="#c8d9ea", flecken=0.4, kante=0.7)
FROST = Stoff("#bcd9f2", unten="#8fb6e0", flecken=0.4, kante=0.8)


def geode(seite):
    """Innenseite einer Haelfte: dunkler Rand, dahinter leuchtende Kristalle."""
    def f(s):
        if s.name != seite:
            return
        n = rauschen(s.w, s.h, 2.5, s.saat + 5)
        for y in range(s.h):
            for x in range(s.w):
                rand = min(x, s.w - 1 - x, y, s.h - 1 - y)
                if rand < 2:
                    s.setze(x, y, "#1b2f69")
                elif rand < 4:
                    s.setze(x, y, "#3f8fdc" if n[y, x] < 0.5 else "#67bdf0", 0.5)
                else:
                    s.setze(x, y, "#ffffff" if n[y, x] > 0.72 else "#bff2ff" if n[y, x] > 0.42 else "#7fd9fb", 1.0)
    return f


def krustig(s):
    """Reif: unten Zapfen aus Pixeln."""
    if s.name in ("vorn", "hinten", "rechts", "links") and s.h > 6:
        for x in range(s.w):
            t = (1, 3, 2, 0, 2, 4, 1, 0)[x % 8]
            if t:
                s.weg(x, s.h - t, x, s.h - 1)


RIPPEN = [("1", 60, 20, -14), ("2", 46, 2, -8), ("3", 32, -18, -14)]          # Name, Hoehe, Neigung nach oben, Schwenk nach vorn


def baue():
    f = Figur("winterherz", sicht=(9, 9))
    k, q = f.k, f.q
    k("root")
    k("schweb", "root", (0, 42, 0))
    k("blick", "schweb", (0, 42, 0))
    k("herz", "blick", (0, 42, 0))
    k("puls", "herz", (0, 44, 0))

    # Rueckgrat: haelt Rippen, Adern und Gefaesse, bleibt bis zuletzt
    k("ruecken", "puls", (0, 44, 10))
    q("ruecken", (-9, 24, 7), (18, 42, 8), RUECKEN)
    for y in (28, 39, 50, 61):
        q("ruecken", (-5, y, 13), (10, 5, 5), KRISTALL)
        q("ruecken", (-2, y + 1, 17), (4, 3, 6), SPITZE)

    # Kern
    k("kern", "puls", (0, 46, -1))
    q("kern", (-7, 38, -8), (14, 16, 14), KERN, dreh=(0, 45, 0))
    q("kern", (-5, 34, -6), (10, 24, 10), KERN2)
    q("kern", (-4, 42, -13), (8, 8, 24), KERN2, dreh=(0, 0, 45))
    k("schwach_strahl", "kern", (0, 46, -1))
    for w in (0, 60, 120):
        q("schwach_strahl", (-1, 28, -9), (2, 36, 2), GLANZ, dreh=(0, 0, w), um=(0, 46, -8))
    q("schwach_strahl", (-6, 40, -14), (12, 12, 2), GLANZ, dreh=(0, 0, 45))

    # Zwei Haelften, hinten angeschlagen
    for s, n in ((1, "r"), (-1, "l")):
        b = "bis2_schale_" + n
        k(b, "puls", (3 * s, 44, 12))
        stoff = SCHALE.mit(deko=geode("links" if s > 0 else "rechts"))

        def h(x, y, z, w, hh, d, st=stoff, auf=0.0, dreh=None, bone=b):
            q(bone, (x if s > 0 else -x - w, y, z), (w, hh, d), st, auf, dreh)
        gross = 1 if s > 0 else 0
        h(0, 48, -14, 19 + gross, 21 + gross * 2, 26)
        h(0, 31, -13, 16, 18, 24)
        h(0, 18, -10, 11, 14, 19)
        h(3, 68, -10, 13, 6 + gross * 2, 19, SCHALE)
        h(17, 50, -9, 6, 15, 17, SCHALE)
        h(14, 35, -8, 5, 12, 15, SCHALE)
        # Auge: schraeger Schlitz in dunkler Hoehle
        h(3, 55, -15, 14, 8, 2, HOEHLE, dreh=(0, 0, 16 * s))
        h(4, 57, -16, 11, 3, 2, AUGE, dreh=(0, 0, 16 * s))
        h(2, 62, -17, 16, 4, 5, SCHALE, dreh=(0, 0, 16 * s))
        # Zaehne an der Naht
        for i, y in enumerate((31, 37, 43)):
            y += 3 * (s < 0)
            h(-2, y, -16, 5, 3, 4, KRALLE)
            h(-3, y + 1, -17, 3, 2, 3, SPITZE)
        # Kristallkrone
        for x, y, z, hh, neig in ((4, 72, -8, 13, 8), (10, 70, -1, 17, 18), (4, 73, 4, 10, 6), (16, 64, 1, 11, 38)):
            h(x, y, z, 5, hh, 5, KRISTALL, dreh=(-10 if z < 0 else 12, 0, -neig * s))
            h(x + 1, y + hh - 1, z + 1, 3, 5, 3, SPITZE, dreh=(-10 if z < 0 else 12, 0, -neig * s))
        # Phase 1: glatte Deckschollen, die beim ersten Bruch abfallen
        d = "bis1_scholle_" + n
        k(d, b, (10 * s, 50, -12))
        h(5, 40, -17, 12, 13, 5, SCHALE, bone=d)
        h(15, 44, -13, 7, 18, 8, SCHALE, bone=d)
        h(6, 24, -14, 8, 14, 5, SCHALE, bone=d)
        # Phase 2: zackige Bruchkanten
        z = "p2_bruch_" + n
        k(z, b, (10 * s, 50, -12))
        for x, y, zz, hh, neig in ((8, 42, -15, 9, 30), (13, 36, -13, 8, 50), (6, 26, -12, 8, 25), (18, 58, -8, 9, 60)):
            h(x, y, zz, 3, hh, 3, SPITZE, dreh=(-35, 0, -neig * s), bone=z)

    # Spitze, zugleich der Dorn, mit dem es sich in den Boden rammt
    k("spitze", "herz", (0, 20, 0))
    q("spitze", (-7, 8, -7), (14, 13, 14), SCHALE)
    q("spitze", (-4, 0, -4), (8, 9, 8), KRISTALL)
    q("spitze", (-2, -7, -2), (4, 8, 4), SPITZE)

    # Gefaesse: Aortenbogen und Stumpf, daraus steigt Kaelte
    k("aorta", "herz", (-3, 70, 6))
    q("aorta", (-8, 66, 2), (9, 16, 9), FROST)
    q("aorta", (-8, 80, 3), (9, 8, 16), FROST)
    q("aorta", (-7, 70, 14), (7, 12, 6), FROST)
    q("aorta", (-9, 78, 1), (11, 3, 11), KRISTALL)
    k("vene", "herz", (8, 68, 6), (8, 0, -16))
    q("vene", (5, 66, 3), (7, 17, 7), FROST)
    q("vene", (4, 81, 2), (9, 3, 9), KRISTALL)
    q("vene", (6, 83, 4), (5, 1, 5), HOEHLE)

    # Rippen: Oberteil nach aussen, Unterteil nach vorn, Kralle nach innen
    for s, n in ((1, "r"), (-1, "l")):
        for i, y, neig, vor in RIPPEN:
            o, u, c = "rippe_%s%s" % (n, i), "elle_%s%s" % (n, i), "kralle_%s%s" % (n, i)
            lang = 21 if i != "3" else 17
            x = 8 * s
            k(o, "herz", (x, y, 12), (0, vor * s, neig * s))
            q(o, (x if s > 0 else x - lang, y - 3, 9), (lang, 6, 6), RIPPE)
            q(o, (x + (lang - 4) * s - (0 if s > 0 else 4), y - 4, 8), (4, 8, 8), KRISTALL)
            q(o, (x + (lang * s) - 1.5, y + 2, 11), (3, 9, 3), SPITZE, dreh=(0, 0, -25 * s))
            xe = x + lang * s
            k(u, o, (xe, y, 11), (0, 6 * s, 0))
            q(u, (xe - 2.5, y - 2.5, -13), (5, 5, 24), RIPPE)
            q(u, (xe - 1.5, y + 1, -3), (3, 7, 3), SPITZE, dreh=(-30, 0, -15 * s))
            k(c, u, (xe, y, -12), (0, -38 * s, 0))
            q(c, (xe - 2, y - 2, -24), (4, 4, 13), KRALLE)
            q(c, (xe - 1, y - 1, -33), (2, 2, 10), SPITZE)

    # Adern: haengen unter dem Herzen und schleifen nach
    for i, (x, z, l) in enumerate(((-8, -5, 13), (7, -6, 12), (0, 6, 14), (-9, 7, 11), (9, 6, 11))):
        y = 20
        eltern = "herz"
        for j, b in enumerate((5, 4, 3)):
            n = "ader%d%s" % (i, "abc"[j])
            k(n, eltern, (x, y, z))
            q(n, (x - b / 2, y - l, z - b / 2), (b, l + 1, b), ADER if j < 2 else SPITZE)
            f.feder(n, l, steif=(0.10, 0.05, 0.03)[j], schwere=0.35, bremse=(0.14, 0.12, 0.10)[j], wind=1.2 + 0.4 * j, hoechstens=60)
            eltern, y = n, y - l

    # Eispanzer (Aufgabe Debuffen): Reif ueber Naht, Augen und Seiten
    k("panzer_vorn", "herz", (0, 46, -14))
    q("panzer_vorn", (-15, 34, -20), (30, 22, 7), SCHNEE.mit(deko=krustig))
    q("panzer_vorn", (-18, 53, -21), (36, 14, 8), FROST.mit(deko=krustig))
    q("panzer_vorn", (-9, 22, -17), (18, 14, 6), FROST.mit(deko=krustig))
    k("panzer_seite", "herz", (0, 50, 0))
    q("panzer_seite", (-24, 44, -12), (48, 22, 22), SCHNEE.mit(deko=krustig))
    q("panzer_seite", (-17, 68, -13), (34, 8, 24), FROST)

    # Phase 3: Truemmer kreisen um den Kern
    k("p3_kranz", "herz", (0, 44, 0))
    for i in range(6):
        w = i * 60
        r = 25 + 3 * (i % 2)
        n = "p3_brocken%d" % i
        x, z = r * math.sin(math.radians(w)), -r * math.cos(math.radians(w))
        y = 44 + (-9, 5, 14, -4, 9, -13)[i]
        k(n, "p3_kranz", (x, y, z), (20 * (i % 3), w, 15 * (i % 2)))
        q(n, (x - 3, y - 5, z - 3), (6, 10, 6), SCHALE)
        q(n, (x - 2, y + 4, z - 2), (4, 5, 4), SPITZE)
        q(n, (x - 2, y - 9, z - 2), (4, 5, 4), KRISTALL)

    # Frostlanze (Aufgabe Blocken), waechst zwischen den Krallen
    k("lanze", "herz", (0, 46, -30))
    q("lanze", (-2, 44, -60), (4, 4, 44), KRISTALL)
    q("lanze", (-3, 43, -46), (6, 6, 22), SPITZE)
    q("lanze", (-1, 45, -72), (2, 2, 13), GLANZ)
    return f


def rippen(vor=0.0, auf=0.0, elle=0.0, kralle=0.0, nur="123", seiten="rl", **mehr):
    """Haltung aller Rippen: vor = Oberteil nach vorn, auf = nach oben, elle = Unterteil nach aussen, kralle = nach aussen."""
    o = {}
    for n in seiten:
        s = 1 if n == "r" else -1
        for i in nur:
            o["rippe_" + n + i] = (0, -vor * s, auf * s)
            o["elle_" + n + i] = (mehr.get("hoch", 0), elle * s, 0)
            o["kralle_" + n + i] = (mehr.get("spitz", 0), kralle * s, 0)
    return o


def schale(w, kipp=0.0):
    """Oeffnungswinkel beider Haelften."""
    return dict(bis2_schale_r=(kipp, w, 0), bis2_schale_l=(kipp, -w, 0))


NULL = dict(schweb=dict(p=(0, 0, 0)), herz=dict(p=(0, 0, 0), d=(0, 0, 0)), spitze=(0, 0, 0), aorta=(0, 0, 0), vene=(0, 0, 0), lanze=dict(s=0.001), root=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0),
            **schale(0), **rippen())


def stand(**kw):
    d = dict(NULL)
    d.update(kw)
    return d


def bewege(f):
    def atmen(c, weit=1.0, lang=60):
        """Leben in Ruhe: auf und ab, Rippen oeffnen und schliessen sich nacheinander."""
        c.welle("schweb", "p", 1, 2.6 * weit, dauer=lang).welle("herz", "d", 0, 2.0 * weit, dauer=lang, versatz=0.2).welle("herz", "d", 2, 1.6 * weit, dauer=lang, versatz=0.45)
        for j, i in enumerate("123"):
            for n, s in (("r", 1), ("l", -1)):
                c.welle("rippe_" + n + i, "d", 1, 5 * s * weit, dauer=lang, versatz=0.12 * j).welle("rippe_" + n + i, "d", 2, 3 * s * weit, dauer=lang, versatz=0.3 + 0.12 * j)
                c.welle("elle_" + n + i, "d", 1, 5 * s * weit, dauer=lang, versatz=0.1 + 0.12 * j).welle("kralle_" + n + i, "d", 1, 9 * s * weit, dauer=lang // 2, versatz=0.15 * j)

    c = f.clip("ruhe", 60, True)
    c.pose(0, **stand(**schale(3)))
    atmen(c)

    # Im Flug lehnt es sich nach vorn, Rippen angelegt, Adern hinterher
    c = f.clip("fliegen", 30, True)
    c.pose(0, **stand(herz=dict(p=(0, 0, 0), d=(24, 0, 0)), **{**schale(0), **rippen(vor=-22, auf=-4, elle=14, kralle=-10)}))
    c.welle("schweb", "p", 1, 2.0, dauer=30).welle("herz", "d", 2, 4, dauer=30, versatz=0.2)
    for j, i in enumerate("123"):
        for n, s in (("r", 1), ("l", -1)):
            c.welle("rippe_" + n + i, "d", 1, 7 * s, dauer=15, versatz=0.2 * j)
            c.welle("elle_" + n + i, "d", 1, 6 * s, dauer=15, versatz=0.2 * j + 0.2)

    # Schwachpunkt offen (Fernkampf): beide Haelften klappen auf, der Kern strahlt
    greift = rippen(vor=-34, auf=52, elle=26, kralle=10, hoch=-34)
    c = f.clip("offen", 40, True)
    c.pose(0, **stand(herz=dict(p=(0, 0, 0), d=(-6, 0, 0)), **{**schale(50), **greift}))
    atmen(c, 0.7, 40)
    c.zittern("bis2_schale_r", 0.8, saat=4).zittern("bis2_schale_l", 0.8, saat=5)

    # Der grosse Angriff dahinter: Die Rippen halten einen wachsenden Kometen ueber sich und schleudern ihn
    c = f.clip("schleudern", 42, marken={"los": 15})
    c.pose(0, **stand(**{**schale(50), **greift}))
    c.pose(10, "aus", **stand(herz=dict(p=(0, -3, 8), d=(-26, 0, 0)), **{**schale(56), **rippen(vor=-44, auf=60, elle=30, kralle=16, hoch=-40)}))
    c.pose(15, "ein", **stand(herz=dict(p=(0, 2, -10), d=(24, 0, 0)), **{**schale(30), **rippen(vor=44, auf=6, elle=0, kralle=16)}))
    c.pose(22, "aus", herz=dict(p=(0, 0, -7), d=(18, 0, 0)), **schale(20)).pose(42, **stand(**schale(3)))

    # Abgebrochen: Er zerspringt ueber ihm, das Herz sackt durch und zuckt
    c = f.clip("abbruch", 56)
    c.pose(0, **stand(**schale(20)))
    c.pose(4, "schnapp", **stand(herz=dict(p=(0, -10, 8), d=(-24, 0, 14)), **{**schale(60), **rippen(vor=-40, auf=-20, elle=50, kralle=44)}))
    c.pose(16, "aus", **stand(herz=dict(p=(0, -16, 2), d=(20, 0, -12)), **{**schale(26), **rippen(vor=-6, auf=-34, elle=10, kralle=0)}))
    c.pose(28, herz=dict(p=(0, -14, 2), d=(16, 0, 10))).pose(40, herz=dict(p=(0, -10, 1), d=(10, 0, -5))).pose(56, **stand(**schale(3)))
    c.zittern("herz", 2.4, 4, 34, saat=81)

    # Verwurzelt (Nahkampf): die Adern stecken im Boden, es haengt fest und zerrt daran
    c = f.clip("wurzel", 40, True)
    fest = stand(herz=dict(p=(0, -6, 0), d=(6, 0, 0)), **{**schale(8), **rippen(vor=10, auf=-16, elle=-6, kralle=-8)})
    c.pose(0, **fest).pose(12, "aus", herz=dict(p=(0, 3, 0), d=(-8, 0, 6))).pose(20, "federnd", herz=dict(p=(0, -6, 0), d=(6, 0, 0))).pose(30, "aus", herz=dict(p=(0, 2, 0), d=(-6, 0, -6)))
    c.pose(40, "federnd", **fest)
    for j, i in enumerate("123"):
        for n, s in (("r", 1), ("l", -1)):
            c.welle("rippe_" + n + i, "d", 2, 9 * s, dauer=20, versatz=0.25 * j)

    # Splittersalve: die Rippen peitschen paarweise nach vorn, jede Kralle schleudert einen Splitter
    kr = lambda n: ("kralle_" + n, None)
    c = f.clip("salve", 52, marken={"los1": 16, "los2": 22, "los3": 28}, orte={})
    c.pose(0, **stand(**schale(3)))
    c.pose(12, "aus", **stand(herz=dict(p=(0, 2, 6), d=(-14, 0, 0)), **{**schale(10), **rippen(vor=-34, auf=22, elle=36, kralle=26)}))
    for j, (i, t) in enumerate((("1", 16), ("2", 22), ("3", 28))):
        c.pose(t - 4, **{**rippen(vor=-38, auf=26, elle=40, kralle=30, nur=i)})
        c.pose(t, "ein", herz=dict(p=(0, 0, -4), d=(6 + 3 * j, (8, -8, 0)[j], 0)), **rippen(vor=44, auf=4, elle=-18, kralle=6, nur=i))
        c.pose(t + 5, "aus", **rippen(vor=34, auf=0, elle=-12, kralle=-4, nur=i))
    c.pose(52, **stand(**schale(3)))

    # Frostatem: Haelften auf, tief einatmen, dann lange ausatmen
    c = f.clip("atem", 72, marken={"saugt": 8, "treffer": 28, "ende": 52}, orte={"treffer": ("herz", (0, 46, -16))})
    c.pose(0, **stand(**schale(3)))
    c.pose(18, "aus", **stand(herz=dict(p=(0, 4, 8), d=(-20, 0, 0)), **{**schale(34, -4), **rippen(vor=-30, auf=16, elle=30, kralle=24)}))
    c.pose(24, herz=dict(p=(0, 5, 10), d=(-24, 0, 0)), **schale(28, -4))
    c.pose(28, "schnapp", **stand(herz=dict(p=(0, 0, -8), d=(16, 0, 0)), **{**schale(56, 6), **rippen(vor=20, auf=14, elle=20, kralle=30)}))
    c.pose(52, herz=dict(p=(0, -2, -8), d=(20, 0, 0)), **schale(50, 6))
    c.pose(72, **stand(**schale(3)))
    c.zittern("herz", 1.6, 28, 52, saat=11).zittern("bis2_schale_r", 3, 28, 52, saat=12).zittern("bis2_schale_l", 3, 28, 52, saat=13)

    # Absturz: steigt auf, faltet sich zum Dorn, rammt sich in den Boden, haengt fest und reisst sich los
    dorn = {**schale(0), **rippen(vor=30, auf=-74, elle=-10, kralle=10)}
    c = f.clip("absturz", 128, marken={"steigt": 4, "oben": 24, "treffer": 36, "zerrt": 60, "frei": 104}, orte={"treffer": ("spitze", (0, -7, 0))})
    c.pose(0, **stand(**schale(3)))
    c.pose(8, "aus", **stand(herz=dict(p=(0, -8, 0), d=(10, 0, 0)), **{**schale(0), **rippen(vor=10, auf=-20, elle=0, kralle=0)}))
    c.pose(20, "aus", **stand(herz=dict(p=(0, 6, 0), d=(0, 180, 0)), **dorn)).pose(24, herz=dict(p=(0, 10, 0), d=(0, 300, 0)))
    c.pose(35, "gerade", herz=dict(p=(0, 0, 0), d=(0, 720, 0)), **dorn).pose(35.5, "sprung", herz=dict(p=(0, 0, 0), d=(0, 0, 0)))
    c.pose(36, "ein", herz=dict(p=(0, -10, 0), d=(0, 0, 0)), **rippen(vor=0, auf=-40, elle=20, kralle=10))
    klemmt = {**schale(24, 0), **rippen(vor=-6, auf=-34, elle=24, kralle=-30)}
    c.pose(39, "federnd", herz=dict(p=(0, -14, 0), d=(12, 0, 8)), **klemmt).pose(48, herz=dict(p=(0, -12, 0), d=(9, 0, 6)))
    for t, x, z in ((60, -10, -8), (68, 12, 7), (77, -9, 9), (86, 13, -7), (95, -12, -4)):
        c.pose(t, "aus", herz=dict(p=(0, -7, 0), d=(x, 0, z)), **rippen(vor=-6, auf=-50, elle=10, kralle=-30))
        c.pose(t + 5, "federnd", herz=dict(p=(0, -14, 0), d=(8, 0, z / 2)), **klemmt)
    c.pose(104, "schnapp", herz=dict(p=(0, 12, 0), d=(-14, 0, 0)), **{**schale(6), **rippen(vor=-20, auf=26, elle=30, kralle=20)})
    c.pose(128, **stand(**schale(3)))

    # Stachelreihe: alle Krallen stossen nach unten
    c = f.clip("stacheln", 48, marken={"treffer": 18})
    c.pose(0, **stand(**schale(3)))
    c.pose(13, "aus", **stand(herz=dict(p=(0, 7, 4), d=(-16, 0, 0)), **{**schale(6), **rippen(vor=6, auf=44, elle=10, kralle=0, hoch=-30)}))
    c.pose(18, "ein", **stand(herz=dict(p=(0, -9, -6), d=(22, 0, 0)), **{**schale(0), **rippen(vor=26, auf=-34, elle=-6, kralle=-10, hoch=34, spitz=30)}))
    c.pose(24, "aus", herz=dict(p=(0, -7, -5), d=(19, 0, 0))).pose(32, herz=dict(p=(0, -8, -5), d=(20, 0, 0)))
    c.pose(48, **stand(**schale(3)))

    # Frostpuls: zieht sich zusammen und reisst auf
    c = f.clip("puls", 46, marken={"treffer": 22})
    c.pose(0, **stand(**schale(3)))
    c.pose(16, "aus", **stand(herz=dict(p=(0, -5, 0), d=(12, 0, 0), s=0.86), **{**schale(0), **rippen(vor=24, auf=-6, elle=-24, kralle=-26)}))
    c.pose(19, herz=dict(p=(0, -6, 0), d=(14, 0, 0), s=0.82))
    c.pose(22, "schnapp", **stand(herz=dict(p=(0, 4, 0), d=(-16, 0, 0), s=1.12), **{**schale(44), **rippen(vor=-30, auf=24, elle=44, kralle=44)}))
    c.pose(30, herz=dict(p=(0, 2, 0), d=(-10, 0, 0), s=1.0)).pose(46, **stand(herz=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **schale(3)))
    c.zittern("herz", 1.8, 8, 21, saat=21)

    # Krallenhiebe: rechts, links, dann beide Seiten zugleich von oben
    c = f.clip("krallen", 78, marken={"eins": 17, "zwei": 35, "drei": 55})
    c.pose(0, **stand(**schale(3)))
    ruhig = lambda n: rippen(vor=-8, auf=-6, elle=8, kralle=0, seiten=n)
    c.pose(12, "aus", **stand(herz=dict(p=(0, 2, 5), d=(-6, 46, 6)), **{**schale(4), **rippen(vor=-44, auf=24, elle=38, kralle=26, seiten="r"), **ruhig("l")}))
    c.pose(17, "ein", herz=dict(p=(0, -2, -9), d=(12, -44, -6)), **rippen(vor=50, auf=-6, elle=8, kralle=20, seiten="r"))
    c.pose(23, "aus", herz=dict(p=(0, -1, -6), d=(8, -52, -4)), **rippen(vor=40, auf=-10, elle=0, kralle=4, seiten="r"))
    c.pose(30, "weich", herz=dict(p=(0, 2, 5), d=(-6, -50, -6)), **{**rippen(vor=-44, auf=24, elle=38, kralle=26, seiten="l"), **ruhig("r")})
    c.pose(35, "ein", herz=dict(p=(0, -2, -9), d=(12, 44, 6)), **rippen(vor=50, auf=-6, elle=8, kralle=20, seiten="l"))
    c.pose(41, "aus", herz=dict(p=(0, -1, -6), d=(8, 52, 4)), **rippen(vor=40, auf=-10, elle=0, kralle=4, seiten="l"))
    c.pose(50, "aus", **stand(herz=dict(p=(0, 9, 9), d=(-30, 0, 0)), **{**schale(22), **rippen(vor=-36, auf=48, elle=30, kralle=20, hoch=-34)}))
    c.pose(55, "ein", **stand(herz=dict(p=(0, -9, -13), d=(30, 0, 0)), **{**schale(0), **rippen(vor=48, auf=-22, elle=4, kralle=10, hoch=26, spitz=20)}))
    c.pose(62, "aus", herz=dict(p=(0, -7, -10), d=(24, 0, 0))).pose(78, **stand(**schale(3)))

    # Eiszapfen: greift nach oben, ruettelt am Gewoelbe und reisst es herunter
    c = f.clip("zapfen", 66, marken={"greift": 14, "reisst": 30})
    c.pose(0, **stand(**schale(3)))
    hoch = rippen(vor=16, auf=64, elle=-10, kralle=-20, hoch=-46)
    c.pose(14, "aus", **stand(herz=dict(p=(0, 9, 2), d=(-24, 0, 0)), **{**schale(16), **hoch})).pose(25, herz=dict(p=(0, 11, 3), d=(-28, 0, 0)))
    c.pose(30, "ein", **stand(herz=dict(p=(0, -7, -3), d=(16, 0, 0)), **{**schale(2), **rippen(vor=10, auf=-30, elle=16, kralle=-10, hoch=20)}))
    c.pose(38, "federnd", herz=dict(p=(0, -4, -2), d=(10, 0, 0))).pose(66, **stand(**schale(3)))
    c.zittern("herz", 2.2, 14, 29, saat=71)

    # Eiskiefer: spreizt alle Krallen weit und klappt sie zusammen
    c = f.clip("kiefer", 68, marken={"spannt": 12, "treffer": 38})
    c.pose(0, **stand(**schale(3)))
    weit = {**schale(40), **rippen(vor=-54, auf=8, elle=56, kralle=34)}
    c.pose(12, "aus", **stand(herz=dict(p=(0, 4, 6), d=(-16, 0, 0)), **weit)).pose(33, herz=dict(p=(0, 6, 9), d=(-22, 0, 0)), **schale(46))
    c.pose(38, "ein", **stand(herz=dict(p=(0, -3, -9), d=(18, 0, 0)), **{**schale(0), **rippen(vor=52, auf=0, elle=-26, kralle=-22)}))
    c.pose(46, "federnd", herz=dict(p=(0, -2, -6), d=(12, 0, 0))).pose(68, **stand(**schale(3)))
    c.zittern("herz", 1.6, 14, 37, saat=72).zittern("bis2_schale_r", 3, 14, 37, saat=73).zittern("bis2_schale_l", 3, 14, 37, saat=74)

    # Splitterkranz: dreht sich, die Rippen weit draussen, dann eng am Leib
    c = f.clip("kranzhieb", 92, marken={"dreht": 10, "aussen": 32, "innen": 58, "aus": 70})
    c.pose(0, **stand(**schale(3)))
    c.pose(10, "aus", **stand(herz=dict(p=(0, -3, 0), d=(8, 0, 0)), **{**schale(0), **rippen(vor=24, auf=-6, elle=-20, kralle=-20)}))
    c.pose(24, "weich", **stand(herz=dict(p=(0, 3, 0), d=(0, 0, 0)), **{**schale(10), **rippen(vor=-20, auf=6, elle=46, kralle=36)}))
    c.pose(38, **rippen(vor=-20, auf=6, elle=46, kralle=36))
    c.pose(50, "weich", herz=dict(p=(0, -2, 0), d=(4, 0, 0)), **rippen(vor=10, auf=-30, elle=-10, kralle=-14))
    c.pose(58, "schnapp", herz=dict(p=(0, 3, 0), d=(-6, 0, 0)), **{**schale(24), **rippen(vor=0, auf=-10, elle=20, kralle=10)})
    c.pose(92, **stand(**schale(3)))
    c.kreisel("schweb", 8, 72, 1440)

    # Grosser Frost: rollt sich ein, das Herz steht still, dann reisst alles auf; danach haengt es erschoepft
    c = f.clip("frost", 172, marken={"hebt": 10, "still": 34, "treffer": 126, "frei": 136})
    c.pose(0, **stand())
    c.pose(12, "aus", **stand(herz=dict(p=(0, 12, 0), d=(-20, 0, 0), s=1.0), **{**schale(30), **rippen(vor=-20, auf=40, elle=30, kralle=20, hoch=-20)}))
    kugel = {**schale(0), **rippen(vor=36, auf=-10, elle=-36, kralle=-34)}
    c.pose(34, "weich", **stand(herz=dict(p=(0, 20, 0), d=(26, 0, 0), s=0.84), **kugel))
    for i, t in enumerate((58, 80, 100)):                   # immer kleiner, jedes Mal ein Ruck
        c.pose(t, "schnapp", herz=dict(p=(0, 20, 0), d=(30 + 3 * i, (10, -12, 8)[i], 0), s=0.80 - 0.05 * i)).pose(t + 12, herz=dict(p=(0, 21, 0), d=(28 + 3 * i, 0, 0), s=0.83 - 0.05 * i))
    c.pose(122, "ein", herz=dict(p=(0, 14, 0), d=(38, 0, 0), s=0.64), **kugel)
    c.pose(127, "schnapp", **stand(herz=dict(p=(0, 24, 0), d=(-28, 0, 0), s=1.2), **{**schale(60), **rippen(vor=-38, auf=34, elle=54, kralle=48)}))
    c.pose(138, herz=dict(p=(0, 14, 0), d=(-16, 0, 0), s=1.0))
    c.pose(148, "ein", **stand(herz=dict(p=(0, -8, 0), d=(22, 0, 6), s=1.0), **{**schale(34), **rippen(vor=0, auf=-52, elle=10, kralle=0)}))
    c.pose(160, herz=dict(p=(0, -7, 0), d=(18, 0, -4), s=1.0)).pose(172, **stand(herz=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0)))
    c.zittern("herz", 1.4, 34, 80, saat=75).zittern("herz", 3.0, 80, 126, saat=76)

    # Frostlanze (Blocken): die Krallen halten den Speer und schleudern ihn
    c = f.clip("lanze", 50, marken={"los": 28}, orte={"los": ("lanze", (0, 46, -60))})
    halt = rippen(vor=20, auf=0, elle=-22, kralle=-14)
    c.pose(0, **stand(**schale(3)))
    c.pose(8, "aus", **stand(herz=dict(p=(0, 0, 0), d=(0, 0, 0)), lanze=dict(s=0.001, p=(0, 0, 0)), **{**schale(6), **halt}))
    c.pose(20, lanze=dict(s=1.0, p=(0, 0, 6)), herz=dict(p=(0, 2, 8), d=(-12, 0, 0)))
    c.pose(25, lanze=dict(s=1.0, p=(0, 0, 14)), herz=dict(p=(0, 2, 11), d=(-14, 0, 0)))
    c.pose(28, "ein", lanze=dict(s=1.0, p=(0, 0, -26)), herz=dict(p=(0, 0, -10), d=(14, 0, 0)), **rippen(vor=42, auf=4, elle=6, kralle=26))
    c.pose(29, "sprung", lanze=dict(s=0.001, p=(0, 0, -26)))
    c.pose(36, "aus", herz=dict(p=(0, 0, -5), d=(8, 0, 0))).pose(50, **stand(lanze=dict(s=0.001, p=(0, 0, 0)), **schale(3)))

    # Panzern (Debuffen): die Haelften schlagen zu, Reif waechst
    c = f.clip("panzer", 44, marken={"hart": 16})
    c.pose(0, **stand(**schale(3)))
    c.pose(10, "aus", **stand(herz=dict(p=(0, 3, 0), d=(-10, 0, 0)), **{**schale(26), **rippen(vor=-20, auf=14, elle=30, kralle=20)}))
    c.pose(16, "ein", **stand(herz=dict(p=(0, -3, 0), d=(10, 0, 0), s=0.93), **{**schale(0), **rippen(vor=26, auf=-4, elle=-28, kralle=-24)}))
    c.pose(20, "federnd", herz=dict(p=(0, -1, 0), d=(6, 0, 0), s=1.0)).pose(32, herz=dict(p=(0, -1, 0), d=(5, 0, 0), s=1.0)).pose(44, **stand(**schale(3)))
    c.zittern("herz", 1.5, 16, 34, saat=31)

    # Phase 3: Splitter loesen sich vom Kern
    c = f.clip("splittern", 48, marken={"los": 20})
    c.pose(0, **stand())
    c.pose(15, "aus", **stand(herz=dict(p=(0, -4, 0), d=(16, 0, 0), s=0.9), **rippen(vor=30, auf=-6, elle=-30, kralle=-30)))
    c.pose(20, "schnapp", **stand(herz=dict(p=(0, 6, 0), d=(-18, 0, 0), s=1.06), **rippen(vor=-34, auf=30, elle=46, kralle=40)))
    c.pose(32, **stand(herz=dict(p=(0, 3, 0), d=(-10, 0, 0), s=1.0), **rippen(vor=-20, auf=18, elle=30, kralle=26))).pose(48, **stand())
    c.zittern("herz", 2.0, 6, 19, saat=41)

    # Auftritt: krallt sich aus der Spalte herauf und reisst sich auf
    c = f.clip("auftritt", 80, marken={"rand": 14, "steht": 44, "bruellt": 52})
    griff = {**schale(0), **rippen(vor=34, auf=34, elle=-10, kralle=-6, hoch=-20)}
    c.pose(0, **stand(root=dict(p=(0, -150, 0), d=(0, 0, 0), s=1.0), herz=dict(p=(0, 0, 0), d=(-20, 0, 0)), **griff))
    c.pose(14, "aus", root=dict(p=(0, -82, 0), d=(0, 0, 0), s=1.0)).pose(18, "federnd", root=dict(p=(0, -86, 0), d=(0, 0, 6), s=1.0))
    c.pose(30, "weich", root=dict(p=(0, -44, 0), d=(0, 0, -6), s=1.0), herz=dict(p=(0, 0, 0), d=(6, 0, 0)), **rippen(vor=26, auf=-20, elle=0, kralle=-20))
    c.pose(44, "aus", root=dict(p=(0, 10, 0), d=(0, 0, 0), s=1.0), herz=dict(p=(0, 0, 0), d=(18, 0, 0)), **{**schale(0), **rippen(vor=16, auf=-10, elle=-16, kralle=-24)})
    schrei = stand(root=dict(p=(0, 6, 0), d=(0, 0, 0), s=1.0), herz=dict(p=(0, 4, 0), d=(-22, 0, 0)), **{**schale(52), **rippen(vor=-34, auf=26, elle=46, kralle=40)})
    c.pose(52, "schnapp", **schrei).pose(70, **schrei).pose(80, **stand(**schale(3)))
    c.zittern("herz", 2.4, 52, 72, saat=51).zittern("bis2_schale_r", 4, 52, 72, saat=52).zittern("bis2_schale_l", 4, 52, 72, saat=53)

    # Phasenwechsel: verkrampft Schlag um Schlag, dann platzt die Schale
    c = f.clip("wechsel", 100, marken={"krampf": 14, "platzt": 58, "bruellt": 62})
    c.pose(0, **stand(**schale(3)))
    enge = {**schale(0), **rippen(vor=30, auf=-12, elle=-30, kralle=-26)}
    for i, t in enumerate((14, 28, 42)):
        c.pose(t, "schnapp", **stand(herz=dict(p=(0, -6 - 4 * i, 0), d=(16 + 4 * i, 0, (8, -10, 6)[i]), s=0.92 - 0.05 * i), **enge))
        c.pose(t + 9, herz=dict(p=(0, -4 - 4 * i, 0), d=(10 + 4 * i, 0, (4, -5, 3)[i]), s=0.97 - 0.05 * i))
    c.pose(56, "ein", herz=dict(p=(0, -18, 0), d=(30, 0, 0), s=0.74))
    c.pose(60, "schnapp", **stand(herz=dict(p=(0, 8, 0), d=(-24, 0, 0), s=1.12), **{**schale(58), **rippen(vor=-36, auf=30, elle=50, kralle=44)}))
    c.pose(84, herz=dict(p=(0, 6, 0), d=(-18, 0, 0), s=1.0), **schale(48)).pose(100, **stand(herz=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **schale(3)))
    c.zittern("herz", 2.2, 40, 58, saat=61).zittern("herz", 2.0, 60, 86, saat=62)

    # Sterben: drei schwaechere Schlaege, die Rippen erschlaffen, es kippt um und schmilzt
    c = f.clip("sterben", 100, marken={"boden": 34, "still": 66})
    c.pose(0, **stand(**schale(3)))
    c.pose(6, "schnapp", **stand(herz=dict(p=(0, 4, 0), d=(-20, 0, 10), s=1.1), **{**schale(40), **rippen(vor=-20, auf=20, elle=30, kralle=30)}))
    c.pose(20, herz=dict(p=(0, 0, 0), d=(8, 0, -8), s=0.96), **rippen(vor=0, auf=-20, elle=0, kralle=0))
    c.pose(34, "ein", **stand(root=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), herz=dict(p=(0, -6, 0), d=(14, 0, 10), s=1.0), **{**schale(16), **rippen(vor=0, auf=-52, elle=10, kralle=0)}))
    c.pose(40, "federnd", herz=dict(p=(0, -10, 0), d=(6, 0, 4), s=1.05)).pose(52, "schnapp", herz=dict(p=(0, -10, 0), d=(6, 0, 4), s=0.97))
    c.pose(60, "federnd", herz=dict(p=(0, -10, 0), d=(8, 0, 6), s=1.02))
    c.pose(74, "ein", root=dict(p=(8, -4, 0), d=(0, 0, -58), s=1.0), **{**schale(30), **rippen(vor=-6, auf=-64, elle=20, kralle=10)})
    c.pose(79, "aus", root=dict(p=(8, -2, 0), d=(0, 0, -53), s=1.0)).pose(83, "ein", root=dict(p=(8, -4, 0), d=(0, 0, -58), s=1.0))
    c.pose(100, "ein", root=dict(p=(8, -10, 0), d=(0, 0, -62), s=(1.05, 0.55, 1.05)))

    # Eigener Regler: ein Herzschlag (doppelt), der Server gibt den Takt vor
    c = f.clip("schlag", 14, marken={}, regler="schlag")
    c.pose(0, puls=dict(s=1.0), kern=dict(s=1.0)).pose(3, "aus", puls=dict(s=1.05), kern=dict(s=1.22)).pose(6, puls=dict(s=0.98), kern=dict(s=0.98))
    c.pose(8, "aus", puls=dict(s=1.03), kern=dict(s=1.13)).pose(14, puls=dict(s=1.0), kern=dict(s=1.0))
    # Eigener Regler: Truemmer kreisen (Phase 3)
    c = f.clip("kranz", 120, True, regler="kranz")
    c.pose(0, "gerade", p3_kranz=(0, 0, 0)).pose(120, "gerade", p3_kranz=(0, 360, 0))
    for i in range(6):
        c.welle("p3_brocken%d" % i, "p", 1, 5, dauer=60, versatz=i / 6).welle("p3_brocken%d" % i, "d", 0, 24, dauer=120, versatz=i / 5)
    return f


def krallen_orte(f):
    """Abwurforte der Salve: Spitzen beider Krallen des Paars. Je Marke ein Ort in der Mitte, die Breite steht in den Werten."""
    c = next(c for c in f.clips if c.name == "salve")
    for i, y, _, _ in RIPPEN:
        lang = 21 if i != "3" else 17
        c.marken["los%sr" % i] = c.marken["los%sl" % i] = c.marken["los" + i]
        c.orte["los%sr" % i] = ("kralle_r" + i, (8 + lang, y, -33))
        c.orte["los%sl" % i] = ("kralle_l" + i, (-8 - lang, y, -33))


# ---------------------------------------------------------------------------------------------- Teile

def saeule():
    """Frostsaeule: Kristallstock mit eingefrorenem Licht, darum schweben Splitter."""
    f = Figur("winterherz_saeule", sicht=(3, 7), breite=128)
    k, q = f.k, f.q
    k("teil")
    q("teil", (-11, 0, -11), (22, 5, 22), FROST)
    q("teil", (-8, 4, -8), (16, 8, 16), SCHALE)
    for x, z, h, b, nx, nz in ((-6, -6, 62, 12, 0, 0), (3, -8, 40, 8, 10, 8), (-11, -3, 34, 8, -14, 0), (-2, 3, 46, 9, 2, -10), (5, 2, 26, 7, 20, -12)):
        q("teil", (x, 8, z), (b, h, b), SCHALE if h > 45 else KRISTALL, dreh=(nz, 0, -nx), um=(x + b / 2, 8, z + b / 2))
        q("teil", (x + 2, 6 + h, z + 2), (b - 4, 9, b - 4), SPITZE, dreh=(nz, 0, -nx), um=(x + b / 2, 8, z + b / 2))
    q("teil", (-7, 30, -8), (14, 14, 3), HOEHLE, dreh=(0, 0, 45))
    q("teil", (-4, 33, -9), (8, 8, 3), AUGE, dreh=(0, 0, 45))
    k("ring", "teil", (0, 38, 0))
    for i in range(5):
        w = math.radians(72 * i)
        x, z = 17 * math.sin(w), -17 * math.cos(w)
        n = "stueck%d" % i
        k(n, "ring", (x, 38, z), (0, 72 * i, 20))
        q(n, (x - 2, 32 + 3 * (i % 2), z - 2), (4, 10, 4), SPITZE)
    c = f.clip("ruhe", 120, True)
    c.pose(0, "gerade", ring=(0, 0, 0)).pose(120, "gerade", ring=(0, 360, 0))
    for i in range(5):
        c.welle("stueck%d" % i, "p", 1, 5, dauer=60, versatz=i / 5)
    c = f.clip("treffer", 10)
    c.pose(0, teil=dict(s=1.0)).pose(3, "aus", teil=dict(s=(1.08, 0.95, 1.08))).pose(10, "federnd", teil=dict(s=1.0))
    return f


def ader():
    """Eisader, die sich in den Boden gebohrt hat: Schlage sie durch (Aufgabe Nahkampf)."""
    f = Figur("winterherz_ader", sicht=(2, 4), breite=128)
    k, q = f.k, f.q
    k("teil")
    q("teil", (-7, 0, -7), (14, 4, 14), KRISTALL)
    for x, z, w in ((5, -2, 28), (-8, 0, -30), (-1, 5, 12), (0, -8, -10)):
        q("teil", (x, 1, z), (4, 11, 4), SPITZE, dreh=(-z * 4, 0, -w), um=(x + 2, 1, z + 2))
    k("unten", "teil", (0, 3, 0))
    q("unten", (-4, 3, -4), (8, 16, 8), ADER)
    q("unten", (-5, 9, -5), (10, 3, 10), AUGE)
    k("mitte", "unten", (0, 18, 0))
    q("mitte", (-3, 17, -3), (6, 16, 6), ADER)
    q("mitte", (-4, 24, -4), (8, 3, 8), AUGE)
    k("oben", "mitte", (0, 32, 0))
    q("oben", (-2, 31, -2), (4, 18, 4), ADER)
    q("oben", (-3, 38, -3), (6, 3, 6), AUGE)
    c = f.clip("ruhe", 40, True)
    c.welle("unten", "d", 2, 5, dauer=40).welle("mitte", "d", 2, 8, dauer=40, versatz=0.2).welle("oben", "d", 2, 10, dauer=40, versatz=0.4).welle("mitte", "d", 0, 6, dauer=20)
    c.welle("unten", "s", 0, 0.08, dauer=20).welle("unten", "s", 2, 0.08, dauer=20)
    c = f.clip("wachsen", 12)
    c.pose(0, teil=dict(s=(0.3, 0.02, 0.3)), unten=dict(s=(0.6, 0.1, 0.6))).pose(6, "ein", teil=dict(s=(1.15, 0.6, 1.15))).pose(12, "schnapp", teil=dict(s=1.0), unten=dict(s=1.0))
    c = f.clip("treffer", 8)
    c.pose(0, unten=(0, 0, 0), mitte=(0, 0, 0)).pose(2, "aus", unten=(16, 0, 10), mitte=(-22, 0, -12)).pose(8, "federnd", unten=(0, 0, 0), mitte=(0, 0, 0))
    return f


def splitter():
    """Kernsplitter: matt oder leuchtend (dran in der Reihenfolge)."""
    f = Figur("winterherz_splitter", sicht=(2, 2), breite=64)
    k, q = f.k, f.q
    k("teil", None, (0, 8, 0))
    m = Stoff(lambda d: "#fff2f8" if d.get("an") else "#7d9fd0", unten=lambda d: "#ffd0e6" if d.get("an") else "#4a68a8", flecken=0.4, kante=0.4, glut=lambda d: 1.0 if d.get("an") else 0.0)
    r = Stoff(lambda d: "#ffffff" if d.get("an") else "#a9c4e8", unten=lambda d: "#ffe6f2" if d.get("an") else "#6f8fc8", flecken=0.3, kante=0.6, glut=lambda d: 1.0 if d.get("an") else 0.0)
    q("teil", (-4, 3, -4), (8, 10, 8), m, dreh=(0, 45, 0))
    q("teil", (-3, 12, -3), (6, 5, 6), r, dreh=(0, 45, 0))
    q("teil", (-1.5, 16, -1.5), (3, 4, 3), r, dreh=(0, 45, 0))
    q("teil", (-3, -1, -3), (6, 5, 6), r, dreh=(0, 45, 0))
    q("teil", (-1.5, -5, -1.5), (3, 4, 3), r, dreh=(0, 45, 0))
    k("neben", "teil", (0, 8, 0))
    for i in range(3):
        w = math.radians(120 * i)
        x, z = 9 * math.sin(w), -9 * math.cos(w)
        q("neben", (x - 1, 5, z - 1), (2, 6, 2), r, dreh=(0, 120 * i, 25))
    c = f.clip("ruhe", 60, True)
    c.pose(0, "gerade", neben=(0, 0, 0)).pose(60, "gerade", neben=(0, 360, 0))
    c.welle("teil", "p", 1, 2, dauer=60).welle("teil", "d", 2, 8, dauer=60)
    c = f.clip("leuchten", 16, True)
    c.pose(0, teil=dict(s=1.0), neben=(0, 0, 0)).pose(6, "aus", teil=dict(s=1.3)).pose(16, teil=dict(s=1.0), neben=(0, 360, 0))
    return f


def main():
    f = bewege(baue())
    krallen_orte(f)
    f.export({"winterherz_" + n: d for n, d in P.items()})
    print(f.zahlen())
    teile = [(saeule(), {"winterherz_saeule": P["p2"]}), (ader(), {"winterherz_ader": P["p2"]}), (splitter(), {"winterherz_splitter": {}, "winterherz_splitter_leuchtet": {"an": True}})]
    for t, var in teile:
        t.export(var)
        print(t.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        ohne = lambda *p: [n for n in f.folge if n.startswith(p)]
        zu = ohne("panzer_", "schwach_", "p2_", "p3_")
        offen = ohne("panzer_", "bis1_", "p3_")
        nackt = ohne("panzer_", "schwach_", "bis1_", "bis2_", "p2_")
        a = dict(px=2.6, breite=130, unten=-36, oben=100, neben=("schlag", "kranz"))
        ansichten(f, [P["p1"]], os.path.join(o, "herz_stand.png"), ohne=zu, **a)
        ansichten(f, [P["p3"]], os.path.join(o, "herz_stand3.png"), ohne=nackt, **a)
        ansichten(f, [P["p2"]], os.path.join(o, "herz_panzer.png"), ohne=ohne("p2_", "p3_", "schwach_"), **a)
        b = dict(px=1.3, breite=170, unten=-60, oben=125, neben=("schlag", "kranz"))
        film(f, P["p1"], ["ruhe", "fliegen", "salve", "atem", "stacheln"], os.path.join(o, "herz_film1.png"), yaw=40, pitch=6, ohne=zu, **b)
        film(f, P["p2"], ["offen", "wurzel", "puls", "lanze", "panzer"], os.path.join(o, "herz_film2.png"), yaw=40, pitch=6, ohne=offen, **b)
        film(f, P["p1"], ["absturz", "auftritt", "wechsel", "sterben"], os.path.join(o, "herz_film3.png"), bilder=12, yaw=30, pitch=6, ohne=zu, **b)
        film(f, P["p1"], ["krallen", "zapfen", "kiefer", "kranzhieb"], os.path.join(o, "herz_film4.png"), bilder=12, yaw=30, pitch=6, ohne=zu, **b)
        film(f, P["p2"], ["offen", "schleudern", "wurzel", "puls", "abbruch"], os.path.join(o, "herz_film6.png"), yaw=40, pitch=6, ohne=offen, **b)
        film(f, P["p3"], ["frost"], os.path.join(o, "herz_film5.png"), bilder=14, yaw=30, pitch=6, ohne=nackt, **b)
        for t, var in teile:
            ansichten(t, list(var.values()), os.path.join(o, t.name + ".png"), px=3, breite=60, unten=-8, oben=84 if "saeule" in t.name else 56)


if __name__ == "__main__":
    main()
