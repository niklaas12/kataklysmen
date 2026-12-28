"""Das Sturmauge: ein riesiges Auge in einer Gewitterwolke, mit schweren Lidern, kreisendem Wolkenkranz und einem Trichter als Schweif.

    python gen/boss_sturmauge.py            schreibt Modell, Texturen, Animationen und Takte, dazu den Wolkenarm
    python gen/boss_sturmauge.py <ordner>   dazu Filmstreifen zur Kontrolle

Der Nullpunkt liegt unten an der Trefferflaeche, der Augapfel in 44 Pixeln Hoehe, der Trichter haengt bis unter den Nullpunkt.
Phase 1 mit halb geschlossenen Lidern, Phase 2 weit offen mit kreisenden Truemmern, Phase 3 weissgluehend, Blitze im Kranz.
"""
import os
import sys

from figur import *

P = {
    "p1": dict(wolke="#e6ecea", wolke2="#a3b4ba", lid="#566a7a", lid2="#34434f", iris="#2fb3a2", iris2="#0f5f68", licht="#d9fff2", ader=0.0, hell="#e8fff9", dunkel="#8fdcd6"),
    "p2": dict(wolke="#c4d0d4", wolke2="#7b8e9b", lid="#44566a", lid2="#273442", iris="#ffb733", iris2="#c2601a", licht="#fff3b8", ader=0.35, hell="#fff6c4", dunkel="#ffd35c"),
    "p3": dict(wolke="#93a3b5", wolke2="#4f6075", lid="#33425a", lid2="#1b2536", iris="#fff3a6", iris2="#ffbf3d", licht="#ffffff", ader=0.8, hell="#fffde6", dunkel="#ffe47a"),
}


def v(n):
    return lambda d: d[n]


WOLKE = Stoff(v("wolke"), unten=v("wolke2"), flecken=0.12, kante=0.6, stufen=0.09)
DUNST = Stoff(v("wolke2"), unten=lambda d: mische(d["wolke2"], d["lid"], 0.6), flecken=0.12, kante=0.6, stufen=0.09)
LID = Stoff(v("lid"), unten=v("lid2"), flecken=0.30, kante=0.7, adern=(v("hell"), v("dunkel"), v("ader"), 1.0))
BRAUE = Stoff(v("lid2"), unten="#141b26", flecken=0.25, kante=0.9)
APFEL = Stoff("#f1f1e2", unten="#a9bdbd", flecken=0.20, kante=0.3, adern=("#7ec7d6", "#a9d6da", 0.35, 0.0))
IRISRAND = Stoff(v("iris2"), flecken=0.2, kante=0.3)
PUPILLE = glatt("#0d0f1c")
BLITZ = Stoff("#fffbe0", unten="#ffe98a", flecken=0.0, kante=0.0, glut=1.0)
GLANZ = glatt("#ffffff", 1.0)
HOLZ = Stoff("#8a5a34", unten="#5f3b20", flecken=0.3, kante=0.7)
STEIN = Stoff("#8d8f92", unten="#606468", flecken=0.4, kante=0.7)
KUPFER = Stoff("#5fb394", unten="#3b7d6a", flecken=0.3, kante=0.7)
PANZER = Stoff("#2b3647", unten="#161d29", flecken=0.35, kante=0.9, adern=("#d6f4ff", "#7fb9e6", 0.9, 1.0))


def irisbild(s):
    """Strahlenkranz: aussen dunkel, nach innen hell, wie eine Blende."""
    if s.name != "vorn":
        return
    v = s.v
    cx, cy = (s.w - 1) / 2, (s.h - 1) / 2
    for y in range(s.h):
        for x in range(s.w):
            t = math.hypot(x - cx, y - cy) / 13.5
            w = math.degrees(math.atan2(y - cy, x - cx)) % 30
            if t > 0.86:
                s.setze(x, y, v["iris2"], 0.0)
            elif t > 0.60:
                s.setze(x, y, v["iris"] if 8 < w < 22 else mische(v["iris"], v["iris2"], 0.35), 1.0)
            else:
                s.setze(x, y, mische(v["iris"], v["licht"], 0.85 if t < 0.40 else 0.45), 1.0)


KRANZ = 8


def baue():
    f = Figur("sturmauge", sicht=(12, 10))
    k, q = f.k, f.q
    k("root")
    k("schweb", "root", (0, 44, 0))
    k("blick", "schweb", (0, 44, 0))
    k("auge", "blick", (0, 44, 0))

    # Augapfel
    k("ball", "auge", (0, 44, 0))
    q("ball", (-20, 24, -17), (40, 40, 32), APFEL)
    q("ball", (-16, 20, -13), (32, 48, 26), APFEL)
    q("ball", (-24, 28, -13), (48, 32, 26), APFEL)
    q("ball", (-15, 29, -20), (30, 30, 4), APFEL)
    k("iris", "ball", (0, 44, -8))
    for w, h, z in ((26, 14, -23.0), (22, 20, -23.1), (14, 26, -23.0)):
        q("iris", (-w / 2, 44 - h / 2, z), (w, h, 4), IRISRAND.mit(deko=irisbild))
    k("pupille", "iris", (0, 44, -23))
    q("pupille", (-2, 34, -23.7), (4, 20, 2), PUPILLE)
    q("pupille", (-3, 37, -23.8), (6, 14, 2), PUPILLE)
    k("funkeln", "iris", (5, 50, -24))
    q("funkeln", (4, 49, -23.8), (4, 4, 1), GLANZ)
    q("funkeln", (-7, 39, -23.8), (2, 2, 1), GLANZ)
    k("schwach_stern", "iris", (0, 44, -26))
    for w in (0, 45, 90, 135):
        q("schwach_stern", (-1.5, 24 if w % 90 == 0 else 30, -27), (3, 40 if w % 90 == 0 else 28, 1), GLANZ, dreh=(0, 0, w), um=(0, 44, -26.5))

    # Lider: Rand so gebaut, dass 0 Grad weit offen ist und +-34 geschlossen
    k("lid_o", "auge", (0, 44, 3))
    q("lid_o", (-24, 59, -21), (48, 9, 24), LID)
    q("lid_o", (-20, 66, -16), (40, 7, 36), LID)
    q("lid_o", (-27, 53, -13), (54, 13, 30), LID)
    q("lid_o", (-22, 50, 12), (44, 18, 9), LID)
    for s, n in ((1, "r"), (-1, "l")):
        k("braue_" + n, "lid_o", (2 * s, 58, -20))
        q("braue_" + n, (-1 if s > 0 else -27, 57, -28), (28, 7, 10), BRAUE, dreh=(0, 0, 11 * s), um=(0, 58, -22))
        q("braue_" + n, (14 if s > 0 else -30, 63, -25), (16, 5, 8), LID, dreh=(0, 0, 15 * s), um=(0, 58, -22))
        q("braue_" + n, (23 if s > 0 else -29, 66, -22), (6, 11, 6), BRAUE, dreh=(14, 0, -24 * s), um=(26 * s, 66, -20))
    k("lid_u", "auge", (0, 44, 3))
    q("lid_u", (-23, 20, -20), (46, 9, 22), LID)
    q("lid_u", (-17, 15, -14), (34, 7, 32), LID)
    q("lid_u", (-26, 23, -12), (52, 11, 28), LID)
    q("lid_u", (-19, 25, -24), (38, 5, 9), BRAUE)

    # Wolkenkranz: dreht sich um die Blickachse, der Kragen gibt ihm Atem
    k("kragen", "auge", (0, 44, 8))
    k("maehne", "kragen", (0, 44, 8))
    q("maehne", (-18, 26, 10), (36, 36, 13), WOLKE)
    q("maehne", (-13, 21, 12), (26, 46, 8), DUNST)
    q("maehne", (-12, 32, 21), (24, 24, 6), DUNST)
    for i in range(KRANZ):
        w = i * 360 / KRANZ
        a = math.radians(w)
        x, y = 30 * math.cos(a), 44 + 30 * math.sin(a)
        n = "wulst%d" % i
        k(n, "maehne", (x, y, 8), (0, 0, w))
        gr = i % 2
        q(n, (x - 8, y - 11, 0), (15 + 2 * gr, 22, 16), WOLKE)
        q(n, (x + 2, y - 7, -4), (9 + gr, 13, 12), WOLKE)
        q(n, (x - 6, y - 8, 14), (12, 17, 7), DUNST)
        # Schweife legen sich in Drehrichtung wie die Arme eines Wirbels
        m = "schweif%d" % i
        k(m, n, (x + 7, y + 2, 9), (0, 0, 38))
        q(m, (x + 3, y, 3), (9, 19, 11), DUNST)
        q(m, (x + 5, y + 17, 5), (6, 13, 7), WOLKE)
        q(m, (x + 6.5, y + 28, 7), (3, 9, 4), WOLKE)
    # Phase 3: Blitze stehen aus dem Kranz
    k("p3_blitze", "maehne", (0, 44, 8))
    for i in range(4):
        w = i * 90 + 22
        a = math.radians(w)
        for r, dreh, l in ((37, 30, 12), (46, -26, 12), (55, 24, 11)):
            x, y = r * math.cos(a), 44 + r * math.sin(a)
            q("p3_blitze", (x - l / 2, y - 1.5, 4), (l, 3, 3), BLITZ, dreh=(0, 0, w + dreh))

    # Trichter: haengt unter dem Auge, schwingt nach und dreht sich in sich
    eltern, y = "schweb", 22
    for i, (b, l) in enumerate(((26, 9), (21, 10), (15, 10), (10, 11), (6, 11))):
        n, d = "trichter%d" % i, "dreh%d" % i
        k(n, eltern, (0, y, 4))
        k(d, n, (0, y - l / 2, 4))
        st = (WOLKE, DUNST, DUNST, LID, LID)[i]
        q(d, (-b / 2, y - l, 4 - b / 2), (b, l + 2, b), st)
        q(d, (-b / 2 + 1, y - l + 2, 5 - b / 2), (b - 2, l - 3, b - 2), WOLKE if i % 2 else DUNST, dreh=(0, 45, 0), auf=0.6)
        q(d, (b / 2 - 2, y - l + 3, -b / 4 + 4), (5, 4, max(3, b // 2)), WOLKE)
        q(d, (-b / 2 - 3, y - l + 5, 4 - b / 4), (5, 3, max(3, b // 2)), DUNST)
        f.feder(n, l, steif=(0.16, 0.09, 0.06, 0.04, 0.03)[i], schwere=0.35, bremse=0.13, wind=0.8 + 0.5 * i, hoechstens=55)
        eltern, y = n, y - l

    # Phase 2: Truemmer des Hafens kreisen um den Trichter
    k("p2_kranz", "schweb", (0, 18, 4))
    for i, (r, h, st, g) in enumerate(((27, 16, HOLZ, (4, 4, 17)), (31, 5, STEIN, (9, 7, 8)), (25, 24, KUPFER, (12, 2, 9)), (33, 11, HOLZ, (8, 10, 8)), (24, 1, STEIN, (6, 6, 6)), (30, 20, HOLZ, (3, 3, 14)))):
        w = math.radians(60 * i)
        x, z = r * math.sin(w), 4 - r * math.cos(w)
        n = "p2_teil%d" % i
        k(n, "p2_kranz", (x, h, z), (18 * (i % 3), 60 * i, 25 * (i % 2)))
        q(n, (x - g[0] / 2, h - g[1] / 2, z - g[2] / 2), g, st)

    # Gewitterpanzer (Aufgabe Debuffen): eine schwarze Wolkenwand vor dem Auge
    k("panzer_vorn", "auge", (0, 44, -18))
    q("panzer_vorn", (-22, 30, -31), (44, 28, 8), PANZER)
    q("panzer_vorn", (-16, 24, -29), (32, 40, 6), PANZER)
    q("panzer_vorn", (-29, 35, -27), (58, 18, 10), PANZER)
    q("panzer_vorn", (-9, 38, -34), (18, 13, 4), PANZER)
    k("panzer_ring", "auge", (0, 44, 0))
    q("panzer_ring", (-30, 28, -16), (60, 32, 22), PANZER)
    q("panzer_ring", (-20, 66, -14), (40, 8, 24), PANZER)

    # Blitzlanze (Blocken), sammelt sich vor der Pupille
    k("lanze", "auge", (0, 44, -34))
    for i, (x, y, z, l) in enumerate(((-2, 44, -46, 18), (2, 46, -60, 16), (-1, 43, -73, 15))):
        q("lanze", (x - 2, y - 2, z), (4, 4, l), BLITZ, dreh=((8, -10, 6)[i], (-9, 10, -6)[i], 0))
    q("lanze", (-4, 40, -40), (8, 8, 8), GLANZ, dreh=(45, 0, 45))
    # Strahl (Phase 3): ein Block lang, der Clip streckt ihn
    k("strahl", "auge", (0, 44, -26))
    q("strahl", (-3, 41, -42), (6, 6, 16), GLANZ)
    q("strahl", (-5, 42.5, -42), (10, 3, 16), BLITZ)
    q("strahl", (-1.5, 39, -42), (3, 10, 16), BLITZ)
    k("glut", "auge", (0, 44, -30))
    q("glut", (-6, 38, -36), (12, 12, 12), GLANZ, dreh=(45, 45, 0))
    q("glut", (-7, 37, -37), (14, 14, 14), BLITZ, dreh=(0, 45, 45))
    return f


# ---------------------------------------------------------------------------------------------- Bewegung

def lider(oben, unten=None, braue=0.0):
    """Lider: 0 = weit offen, 34 = zu. braue = Innenseite tiefer (boese) oder hoeher (erschrocken)."""
    unten = oben * 0.8 if unten is None else unten
    return dict(lid_o=(oben, 0, 0), lid_u=(-unten, 0, 0), braue_r=(0, 0, braue), braue_l=(0, 0, -braue))


NULL = dict(root=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), schweb=dict(p=(0, 0, 0), d=(0, 0, 0)), auge=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), ball=dict(d=(0, 0, 0)), iris=dict(d=(0, 0, 0), s=1.0),
            pupille=dict(s=1.0), kragen=dict(s=1.0, d=(0, 0, 0)), lanze=dict(s=0.001, p=(0, 0, 0)), strahl=dict(s=0.001), glut=dict(s=0.001, d=(0, 0, 0)), **lider(17, 9))
WEG = 0.001


def stand(**kw):
    d = dict(NULL)
    d.update(kw)
    return d


def au(x=0.0, y=0.0, z=0.0, oben=0.0, vor=0.0, s=1.0):
    """Haltung des ganzen Auges: Neigung (x nach vorn), Verschiebung nach oben und nach vorn, Groesse."""
    return dict(d=(x, y, z), p=(0, oben, -vor), s=s)


def bewege(f):
    def treiben(c, weit=1.0, lang=60):
        c.welle("schweb", "p", 1, 3.0 * weit, dauer=lang).welle("auge", "d", 2, 2.4 * weit, dauer=lang, versatz=0.3).welle("auge", "d", 0, 1.8 * weit, dauer=lang, versatz=0.1)
        for i in range(3):
            c.welle("kragen", "s", i, 0.035 * weit, dauer=lang // 2)

    # Ruhe: halb offene Lider, der Blick wandert, einmal blinzelt es
    c = f.clip("ruhe", 80, True)
    c.pose(0, **stand())
    c.pose(20, iris=dict(d=(0, 7, 0), s=1.0)).pose(34, iris=dict(d=(-3, 7, 0), s=1.0)).pose(40, "aus", iris=dict(d=(3, -7, 0), s=1.0)).pose(58, iris=dict(d=(2, -7, 0), s=1.0))
    c.pose(60, **lider(17, 9)).pose(63, "ein", **lider(34)).pose(65, **lider(34)).pose(70, "aus", **lider(17, 9)).pose(66, iris=dict(d=(0, 0, 0), s=1.0))
    c.pose(80, **stand())
    treiben(c, 1.0, 80)

    # Flug: kneift gegen den Wind, Kranz nach hinten gezogen
    c = f.clip("fliegen", 40, True)
    c.pose(0, **stand(auge=au(12, 0, 0, 0, 3), kragen=dict(s=(0.94, 0.94, 1.25), d=(0, 0, 0)), **lider(21, 15, -6)))
    treiben(c, 0.8, 40)
    c.welle("auge", "d", 2, 4, dauer=40, versatz=0.5)

    # Schwachpunkt offen (Fernkampf): weit aufgerissen, die Pupille pumpt
    c = f.clip("offen", 40, True)
    c.pose(0, **stand(auge=au(-6), iris=dict(d=(0, 0, 0), s=1.12), pupille=dict(s=(1.7, 1.15, 1)), **lider(-6, -6, 10)))
    c.pose(10, "aus", pupille=dict(s=(2.1, 1.3, 1))).pose(20, pupille=dict(s=(1.6, 1.1, 1))).pose(30, "aus", pupille=dict(s=(2.1, 1.3, 1)))
    c.pose(40, pupille=dict(s=(1.7, 1.15, 1)))
    treiben(c, 0.7, 40)
    c.zittern("iris", 1.6, saat=4)

    # Der grosse Angriff dahinter: Das Auge holt aus und stoesst die Ladung von sich
    c = f.clip("schiessen", 40, marken={"los": 14})
    c.pose(0, **stand(auge=au(-6), pupille=dict(s=(1.7, 1.15, 1)), **lider(-6, -6, 10)))
    c.pose(9, "aus", **stand(auge=au(-14, 0, 0, 3, -13, 1.08), kragen=dict(s=(0.76, 0.76, 1.35), d=(0, 0, -50)), pupille=dict(s=(2.4, 1.5, 1)), **lider(4, 2, -14)))
    c.pose(14, "ein", **stand(auge=au(12, 0, 0, 0, 13, 0.96), kragen=dict(s=(1.35, 1.35, 0.75), d=(0, 0, 20)), pupille=dict(s=(0.3, 0.8, 1)), **lider(-12, -12, 16)))
    c.pose(22, "aus", auge=au(8, 0, 0, 0, 8)).pose(40, **stand())
    c.zittern("auge", 1.8, 2, 12, saat=101)

    # Abgebrochen: Die Ladung platzt ihm vor der Pupille, es kneift zu und trudelt
    c = f.clip("abbruch", 56)
    c.pose(0, **stand())
    c.pose(4, "schnapp", **stand(auge=au(-34, 0, 18, 4, -14, 0.94), kragen=dict(s=(1.3, 1.3, 0.8), d=(0, 0, 40)), **lider(35, 33, 14)))
    c.pose(16, "aus", **stand(auge=au(18, 10, -26, -9, -5), kragen=dict(s=0.92, d=(0, 0, 0)), **lider(33, 30, 16)))
    c.pose(28, auge=au(10, -10, 18, -8, -3), **lider(20, 12, 14)).pose(34, "ein", **lider(34)).pose(38, "aus", **lider(16, 9, 12)).pose(42, auge=au(4, 0, -8, -4)).pose(56, **stand())
    c.zittern("auge", 2.2, 4, 26, saat=102).zittern("iris", 3, 16, 44, saat=103)

    # Blitzkreise: blickt in den Himmel, ruft die Blitze und reisst den Blick nach unten
    c = f.clip("blitz", 46, marken={"los": 26})
    c.pose(0, **stand())
    c.pose(14, "aus", **stand(auge=au(-34, 0, 0, 4), kragen=dict(s=0.9, d=(0, 0, -20)), pupille=dict(s=(0.6, 1.1, 1)), **lider(-4, 0, 12)))
    c.pose(22, auge=au(-38, 0, 0, 7), kragen=dict(s=0.84, d=(0, 0, -30)))
    c.pose(26, "ein", **stand(auge=au(20, 0, 0, -5, 4), kragen=dict(s=1.2, d=(0, 0, 16)), pupille=dict(s=(0.35, 0.8, 1)), **lider(14, 8, -16)))
    c.pose(34, "federnd", auge=au(12, 0, 0, -2, 2), kragen=dict(s=1.0, d=(0, 0, 0))).pose(46, **stand())
    c.zittern("auge", 1.6, 12, 25, saat=11)

    # Windstoss: saugt Luft ein, die Lider pressen sich zu, dann reisst es sie auf
    c = f.clip("stoss", 66, marken={"saugt": 6, "los": 32, "ende": 50})
    c.pose(0, **stand())
    c.pose(18, "aus", **stand(auge=au(-10, 0, 0, 3, -6, 1.06), kragen=dict(s=(0.8, 0.8, 1.2), d=(0, 0, -40)), **lider(30, 26, -10)))
    c.pose(29, auge=au(-14, 0, 0, 4, -9, 1.1), kragen=dict(s=(0.72, 0.72, 1.3), d=(0, 0, -64)), **lider(34, 30, -14))
    c.pose(32, "schnapp", **stand(auge=au(9, 0, 0, 0, 9, 0.96), kragen=dict(s=(1.28, 1.28, 0.8), d=(0, 0, 30)), iris=dict(d=(0, 0, 0), s=1.15), **lider(-8, -8, 14)))
    c.pose(50, auge=au(11, 0, 0, 0, 7, 0.96), kragen=dict(s=(1.2, 1.2, 0.85), d=(0, 0, 60)), **lider(-6, -6, 14))
    c.pose(66, **stand(kragen=dict(s=1.0, d=(0, 0, 0))))
    c.zittern("auge", 1.2, 14, 30, saat=21).zittern("auge", 2.0, 32, 52, saat=22).zittern("lid_o", 3, 32, 52, saat=23).zittern("lid_u", 3, 32, 52, saat=24)

    # Sturzflug: steigt auf, schliesst sich, schlaegt ein, liegt benommen da und rappelt sich auf
    c = f.clip("sturz", 124, marken={"steigt": 4, "oben": 24, "treffer": 36, "liegt": 44, "frei": 100}, orte={"treffer": ("ball", (0, 20, 0))})
    zu = lider(35, 33, -12)
    c.pose(0, **stand())
    c.pose(8, "aus", **stand(auge=au(14, 0, 0, -7), **lider(26, 20, -12)))
    c.pose(22, "aus", **stand(auge=au(-24, 0, 0, 6), kragen=dict(s=(0.8, 0.8, 1.2), d=(0, 0, -90)), **zu))
    c.pose(28, auge=au(44, 0, 0, 4), kragen=dict(s=(0.74, 0.74, 1.35), d=(0, 0, 0)))
    c.pose(35, "gerade", auge=au(58, 0, 0, 0), kragen=dict(s=(0.74, 0.74, 1.35), d=(0, 0, 330)), **zu).pose(35.5, "sprung", kragen=dict(s=(0.74, 0.74, 1.35), d=(0, 0, -30)))
    c.pose(37, "ein", auge=dict(d=(24, 0, 0), p=(0, -19, 0), s=(1.22, 0.74, 1.22)), kragen=dict(s=(1.3, 1.3, 0.7), d=(0, 0, -20)))
    liegt = lambda z, x=-8: dict(d=(x, 0, z), p=(0, -13, 0), s=1.0)
    c.pose(44, "federnd", auge=liegt(12), kragen=dict(s=1.06, d=(0, 0, 0)), pupille=dict(s=(1.7, 1.0, 1)), **lider(8, 4, 14))
    # Der Blick kreist: benommen
    for i, t in enumerate(range(46, 98, 6)):
        a = i * 1.3
        c.pose(t, iris=dict(d=(13 * math.sin(a), 15 * math.cos(a), 0), s=1.0))
    c.pose(58, auge=liegt(-10, -4)).pose(66, **lider(22, 12, 12)).pose(72, auge=liegt(9, -10), **lider(6, 4, 14)).pose(86, auge=liegt(-6, -5), **lider(24, 16, 6))
    c.pose(94, "aus", auge=dict(d=(10, 0, 0), p=(0, -16, 0), s=(1.06, 0.92, 1.06)), iris=dict(d=(0, 0, 0), s=1.0), **lider(34))
    c.pose(102, "schnapp", auge=au(-16, 0, 0, 10), kragen=dict(s=1.15, d=(0, 0, 0)), pupille=dict(s=1.0), **lider(0, 0, -14)).pose(124, **stand())
    c.federn_ruhen = set()
    c.weltweg = None

    # Blitzkette: holt seitlich aus und peitscht den Blitz ueber den Boden
    c = f.clip("kette", 50, marken={"los": 22})
    c.pose(0, **stand())
    c.pose(16, "aus", **stand(auge=au(-14, 34, 16, 5, -5), kragen=dict(s=0.88, d=(0, 0, -30)), **lider(24, 18, -16)))
    c.pose(22, "ein", **stand(auge=au(14, -12, -12, -2, 9), kragen=dict(s=1.16, d=(0, 0, 40)), pupille=dict(s=(0.5, 1, 1)), **lider(2, 2, -10)))
    c.pose(32, auge=au(8, -6, -6, 0, 5), kragen=dict(s=1.0, d=(0, 0, 40))).pose(50, **stand(kragen=dict(s=1.0, d=(0, 0, 0))))
    c.zittern("auge", 1.4, 8, 20, saat=31)

    # Strahl: sammelt Licht vor der Pupille und schwenkt dann, der Rueckstoss drueckt es nach hinten
    c = f.clip("strahl", 112, marken={"laedt": 4, "los": 40, "ende": 92})
    c.pose(0, **stand())
    c.pose(20, "aus", **stand(auge=au(-6, 0, 0, 2, -4), kragen=dict(s=0.86, d=(0, 0, -60)), glut=dict(s=0.5, d=(0, 0, 90)), pupille=dict(s=(0.5, 0.9, 1)), **lider(20, 16, -16)))
    c.pose(37, auge=au(-8, 0, 0, 3, -7), kragen=dict(s=0.78, d=(0, 0, -110)), glut=dict(s=1.25, d=(0, 0, 220)), **lider(12, 10, -18))
    c.pose(39, strahl=dict(s=0.001))
    an = dict(s=(1.0, 1.0, 28.0))
    c.pose(41, "aus", **stand(auge=au(0, 0, 0, 0, 4), kragen=dict(s=(1.24, 1.24, 0.9), d=(0, 0, 0)), glut=dict(s=1.0, d=(0, 0, 260)), strahl=an, pupille=dict(s=(0.3, 0.6, 1)), **lider(2, 0, -14)))
    for i, t in enumerate(range(46, 92, 5)):
        c.pose(t, strahl=dict(s=(1.25 if i % 2 else 0.95, 1.25 if i % 2 else 0.95, 28.0)))
    c.pose(92, auge=au(0, 0, 0, 0, -3), kragen=dict(s=(1.2, 1.2, 0.9), d=(0, 0, 240)), glut=dict(s=1.0, d=(0, 0, 620)), strahl=an)
    c.pose(95, "ein", strahl=dict(s=(0.05, 0.05, 28.0)), glut=dict(s=0.001, d=(0, 0, 640))).pose(96, "sprung", strahl=dict(s=0.001))
    c.pose(100, "aus", auge=au(12, 0, 0, -4), kragen=dict(s=0.95, d=(0, 0, 340)), **lider(28, 20, 0)).pose(112, **stand(kragen=dict(s=1.0, d=(0, 0, 360)), glut=dict(s=0.001, d=(0, 0, 640))))
    c.zittern("auge", 1.4, 20, 39, saat=41).zittern("auge", 1.8, 41, 92, saat=42)

    # Befehl an einen Arm: ein scharfer Blick, Lider zucken
    c = f.clip("befehl", 34, marken={"los": 12})
    c.pose(0, **stand())
    c.pose(7, "aus", **stand(auge=au(-14, 0, 0, 3), **lider(4, 4, 10)))
    c.pose(12, "ein", **stand(auge=au(18, 0, 0, -3, 5), kragen=dict(s=1.1, d=(0, 0, 14)), **lider(20, 12, -18)))
    c.pose(20, auge=au(12, 0, 0, -2, 3)).pose(34, **stand())

    # Windhosen: der ganze Koerper kreiselt und schleudert Wirbel von sich
    c = f.clip("windhose", 78, marken={"los": 26, "aus": 50})
    c.pose(0, **stand())
    c.pose(12, "aus", **stand(auge=au(10, 0, 0, -6, 0, 0.94), kragen=dict(s=(0.8, 0.8, 1.2), d=(0, 0, 0)), **lider(30, 26, -10)))
    c.pose(26, "ein", **stand(auge=au(-8, 0, 0, 5, 0, 1.06), kragen=dict(s=(1.35, 1.35, 0.8), d=(0, 0, 0)), **lider(6, 4, -12)))
    c.pose(50, auge=au(-4, 0, 0, 3), kragen=dict(s=(1.2, 1.2, 0.9), d=(0, 0, 0)), **lider(10, 8, -8)).pose(78, **stand())
    c.kreisel("schweb", 8, 56, 1080)

    # Trommelschlag: weist erst nach aussen, dann senkrecht nach unten
    c = f.clip("trommel", 72, marken={"los": 10, "mitte": 48})
    c.pose(0, **stand())
    c.pose(6, "aus", **stand(auge=au(-16, 0, 0, 4), **lider(2, 2, 12))).pose(10, "ein", **stand(auge=au(16, 0, 0, -3, 5), kragen=dict(s=1.14, d=(0, 0, 16)), **lider(18, 12, -18)))
    c.pose(24, "weich", **stand(auge=au(-30, 0, 0, 5), kragen=dict(s=0.9, d=(0, 0, -20)), **lider(4, 2, -10))).pose(43, auge=au(-36, 0, 0, 8), kragen=dict(s=0.82, d=(0, 0, -36)))
    c.pose(48, "ein", **stand(auge=au(24, 0, 0, -6, 6), kragen=dict(s=1.25, d=(0, 0, 20)), pupille=dict(s=(0.35, 0.8, 1)), **lider(12, 8, -18)))
    c.pose(56, "federnd", auge=au(12, 0, 0, -2, 2), kragen=dict(s=1.0, d=(0, 0, 0))).pose(72, **stand())

    # Truemmerwurf: ruckt fuenfmal mit dem Kopf, jeder Ruck schleudert ein Wrackteil
    c = f.clip("truemmer", 92, marken={"eins": 20, "zwei": 30, "drei": 40, "vier": 50, "fuenf": 60})
    c.pose(0, **stand())
    for i, t in enumerate((20, 30, 40, 50, 60)):
        s = 1 if i % 2 else -1
        c.pose(t - 5, "aus", **stand(auge=au(-14, 26 * s, 14 * s, 4, -6), kragen=dict(s=0.9, d=(0, 0, -20 * s)), **lider(16, 12, -14)))
        c.pose(t, "ein", **stand(auge=au(14, -18 * s, -10 * s, -1, 8), kragen=dict(s=1.16, d=(0, 0, 16 * s)), pupille=dict(s=(0.5, 1, 1)), **lider(6, 4, -16)))
    c.pose(70, "aus", auge=au(6, 0, 0, 0, 2), kragen=dict(s=1.0, d=(0, 0, 0))).pose(92, **stand())

    # Sog: der Kranz wird zum Trichter, das Auge zieht alles an und platzt dann auf
    c = f.clip("sog", 100, marken={"zieht": 14, "treffer": 66})
    c.pose(0, **stand())
    c.pose(14, "aus", **stand(auge=au(-6, 0, 0, 2, 6, 1.1), kragen=dict(s=(1.3, 1.3, 1.2), d=(0, 0, 0)), pupille=dict(s=(2.2, 1.4, 1)), **lider(-8, -8, 10)))
    c.pose(56, "weich", auge=au(-4, 0, 0, 2, -4, 0.92), kragen=dict(s=(0.8, 0.8, 1.5), d=(0, 0, -340)), pupille=dict(s=(2.6, 1.6, 1)))
    c.pose(62, "ein", auge=au(6, 0, 0, -3, -8, 0.82), kragen=dict(s=(0.66, 0.66, 1.5), d=(0, 0, -358)), **lider(34, 32, -14))
    c.pose(66, "schnapp", **stand(auge=au(-10, 0, 0, 3, 8, 1.2), kragen=dict(s=(1.5, 1.5, 0.7), d=(0, 0, -360)), pupille=dict(s=(0.3, 0.7, 1)), **lider(-12, -12, 16)))
    c.pose(78, auge=au(4, 0, 0, 0, 2, 1.0), kragen=dict(s=1.1, d=(0, 0, -360)), **lider(10, 6, 0)).pose(100, **stand(kragen=dict(s=1.0, d=(0, 0, -360))))
    c.zittern("auge", 1.8, 16, 63, saat=95)

    # Himmelssturz: starrt in den Himmel, bis alle Wolken geladen sind, reisst ihn herunter und haengt danach benommen da
    c = f.clip("himmel", 176, marken={"steigt": 8, "treffer": 124, "frei": 136})
    c.pose(0, **stand())
    c.pose(8, "aus", **stand(auge=au(14, 0, 0, -8), **lider(24, 18, -12)))
    c.pose(30, "weich", **stand(auge=au(-58, 0, 0, 22), kragen=dict(s=1.1, d=(0, 0, 0)), glut=dict(s=0.3, d=(0, 0, 60)), **lider(0, 0, -10)))
    for i, t in enumerate((52, 74, 96)):
        c.pose(t, "schnapp", auge=au(-64, 0, (8, -8, 6)[i], 26 + 3 * i, 0, 1.04 + 0.04 * i), kragen=dict(s=1.2 + 0.08 * i, d=(0, 0, 60 * (i + 1))), glut=dict(s=0.6 + 0.3 * i, d=(0, 0, 60 + 90 * (i + 1))))
        c.pose(t + 10, auge=au(-60, 0, 0, 25 + 3 * i, 0, 1.0 + 0.04 * i))
    c.pose(118, auge=au(-70, 0, 0, 36, 0, 1.14), kragen=dict(s=0.8, d=(0, 0, 240)), glut=dict(s=1.6, d=(0, 0, 420)))
    c.pose(124, "ein", **stand(auge=au(40, 0, 0, 6, 8, 1.0), kragen=dict(s=1.5, d=(0, 0, 300)), glut=dict(s=0.001, d=(0, 0, 420)), pupille=dict(s=(0.3, 0.7, 1)), **lider(-8, -8, 16)))
    c.pose(138, "federnd", auge=au(16, 0, 14, -10), kragen=dict(s=0.95, d=(0, 0, 340)), pupille=dict(s=(1.7, 1.0, 1)), **lider(18, 12, 14))
    c.pose(150, auge=au(12, 0, -12, -9)).pose(162, auge=au(14, 0, 9, -9), **lider(24, 16, 10)).pose(176, **stand(kragen=dict(s=1.0, d=(0, 0, 360)), glut=dict(s=0.001, d=(0, 0, 420))))
    c.zittern("auge", 1.2, 30, 80, saat=96).zittern("auge", 2.6, 80, 122, saat=97)

    # Blitzlanze (Blocken)
    c = f.clip("lanze", 50, marken={"los": 28}, orte={"los": ("lanze", (0, 44, -60))})
    c.pose(0, **stand())
    c.pose(8, "aus", **stand(auge=au(-6), lanze=dict(s=WEG, p=(0, 0, 0)), **lider(8, 6, -10)))
    c.pose(20, auge=au(-14, 0, 0, 3, -8), lanze=dict(s=1.0, p=(0, 0, 4)), pupille=dict(s=(0.5, 0.9, 1)), kragen=dict(s=0.88, d=(0, 0, -24)))
    c.pose(25, auge=au(-16, 0, 0, 3, -11), lanze=dict(s=1.1, p=(0, 0, 10)))
    c.pose(28, "ein", auge=au(14, 0, 0, 0, 10), lanze=dict(s=1.0, p=(0, 0, -30)), kragen=dict(s=1.14, d=(0, 0, 12)))
    c.pose(29, "sprung", lanze=dict(s=WEG, p=(0, 0, -30)))
    c.pose(36, "aus", auge=au(8, 0, 0, 0, 4)).pose(50, **stand())
    c.zittern("lanze", 5, 14, 27, saat=51)

    # Ueberladung (Buffen): die Pupille weitet sich, Funken springen ueber
    c = f.clip("ladung", 44, marken={"los": 20})
    c.pose(0, **stand())
    c.pose(12, "aus", **stand(auge=au(-10, 0, 0, 3), glut=dict(s=0.7, d=(0, 0, 60)), pupille=dict(s=(1.6, 1.2, 1)), **lider(0, 0, 10)))
    c.pose(20, "ein", auge=au(10, 0, 0, 0, 6), glut=dict(s=1.5, d=(0, 0, 120)), pupille=dict(s=(0.5, 0.8, 1)), **lider(6, 4, -10)).pose(23, "aus", glut=dict(s=WEG, d=(0, 0, 140)))
    c.pose(44, **stand(glut=dict(s=WEG, d=(0, 0, 140))))

    # Panzern (Debuffen): Lider schlagen zu, der Kranz zieht sich zusammen
    c = f.clip("panzer", 44, marken={"hart": 16})
    c.pose(0, **stand())
    c.pose(10, "aus", **stand(auge=au(-10, 0, 0, 4, 0, 1.05), kragen=dict(s=1.2, d=(0, 0, -30)), **lider(-6, -6, 10)))
    c.pose(16, "ein", **stand(auge=au(10, 0, 0, -3, 0, 0.93), kragen=dict(s=0.84, d=(0, 0, 40)), **lider(35, 33, -12)))
    c.pose(21, "federnd", auge=au(6, 0, 0, -1), kragen=dict(s=0.94, d=(0, 0, 40))).pose(32, **lider(33, 30, -10)).pose(44, **stand(kragen=dict(s=1.0, d=(0, 0, 0))))
    c.zittern("auge", 1.6, 16, 32, saat=61)

    # Auftritt: steigt aus dem Wolkenmeer, die Lider heben sich langsam, dann reisst es das Auge auf
    c = f.clip("auftritt", 80, marken={"oben": 40, "bruellt": 54})
    c.pose(0, **stand(root=dict(p=(0, -210, 0), d=(0, 0, 0), s=0.7), auge=au(24), kragen=dict(s=0.7, d=(0, 0, -300)), **lider(35, 33)))
    c.pose(40, "aus", **stand(root=dict(p=(0, 8, 0), d=(0, 0, 0), s=1.0), auge=au(16), kragen=dict(s=0.9, d=(0, 0, -60)), **lider(34, 32)))
    c.pose(48, **stand(auge=au(10, 0, 0, -4), kragen=dict(s=0.84, d=(0, 0, -50)), **lider(24, 20, -8)))
    schrei = stand(auge=au(-16, 0, 0, 5, 6, 1.08), kragen=dict(s=1.3, d=(0, 0, 0)), iris=dict(d=(0, 0, 0), s=1.2), pupille=dict(s=(0.3, 0.9, 1)), **lider(-10, -10, 16))
    c.pose(54, "schnapp", **schrei).pose(70, **schrei).pose(80, **stand())
    c.zittern("auge", 2.6, 54, 72, saat=71).zittern("lid_o", 3, 54, 72, saat=72)

    # Phasenwechsel: die Lider kaempfen gegen das Licht dahinter, bis es sie aufreisst
    c = f.clip("wechsel", 100, marken={"krampf": 14, "platzt": 58, "bruellt": 62})
    c.pose(0, **stand())
    for i, t in enumerate((14, 28, 42)):
        c.pose(t - 5, "aus", **stand(auge=au(-8, 0, (6, -8, 5)[i], 2), kragen=dict(s=1.06, d=(0, 0, 40 * i)), **lider(6 - 2 * i, 4, 8)))
        c.pose(t, "ein", **stand(auge=au(12 + 4 * i, 0, (-8, 10, -6)[i], -4 - 3 * i, 0, 0.96 - 0.04 * i), kragen=dict(s=0.88 - 0.05 * i, d=(0, 0, 40 * i + 20)), glut=dict(s=WEG, d=(0, 0, 0)), **lider(35, 33, -14)))
    c.pose(56, "ein", auge=au(28, 0, 0, -16, 0, 0.78), kragen=dict(s=0.66, d=(0, 0, 200)))
    c.pose(60, "schnapp", **stand(auge=au(-20, 0, 0, 7, 8, 1.14), kragen=dict(s=1.4, d=(0, 0, 260)), iris=dict(d=(0, 0, 0), s=1.25), pupille=dict(s=(0.25, 0.8, 1)), **lider(-12, -12, 16)))
    c.pose(84, auge=au(-14, 0, 0, 5, 4, 1.0), kragen=dict(s=1.2, d=(0, 0, 350)), **lider(-8, -8, 14)).pose(100, **stand(kragen=dict(s=1.0, d=(0, 0, 360))))
    c.zittern("auge", 2.4, 40, 58, saat=81).zittern("auge", 2.2, 60, 86, saat=82).zittern("lid_o", 4, 60, 86, saat=83)

    # Sterben: taumelt, stuerzt, der Blick bricht, der Kranz verweht
    c = f.clip("sterben", 100, marken={"boden": 34, "still": 66})
    c.pose(0, **stand())
    c.pose(6, "schnapp", **stand(auge=au(-24, 0, 14, 5, 0, 1.08), kragen=dict(s=1.3, d=(0, 0, 60)), pupille=dict(s=(0.3, 0.7, 1)), **lider(-10, -10, 16)))
    c.pose(20, auge=au(18, 20, -22, 0), iris=dict(d=(-12, 10, 0), s=1.0), kragen=dict(s=0.9, d=(0, 0, 20)), **lider(10, 6, 14))
    c.pose(34, "ein", auge=dict(d=(20, 0, 14), p=(0, -19, 0), s=(1.2, 0.76, 1.2)), iris=dict(d=(-18, -12, 0), s=1.0), kragen=dict(s=(1.3, 1.3, 0.6), d=(0, 0, 0)))
    c.pose(42, "federnd", auge=dict(d=(-6, 0, 10), p=(0, -13, 0), s=1.0), kragen=dict(s=1.0, d=(0, 0, 0)), pupille=dict(s=(2.0, 1.2, 1)), **lider(4, 2, 14))
    c.pose(56, iris=dict(d=(-20, 4, 0), s=1.0), **lider(20, 12, 10)).pose(62, "aus", **lider(8, 6, 14)).pose(76, "weich", auge=dict(d=(4, 0, 16), p=(0, -15, 0), s=(1.04, 0.94, 1.04)), kragen=dict(s=0.6, d=(0, 0, -30)), **lider(35, 33, 0))
    c.pose(100, "ein", root=dict(p=(0, -8, 0), d=(0, 0, 0), s=(1.05, 0.5, 1.05)), kragen=dict(s=0.15, d=(0, 0, -50)))
    c.zittern("auge", 1.6, 6, 30, saat=91)

    # Eigene Regler: der Kranz und der Trichter drehen sich immer, die Truemmer kreisen ab Phase 2
    c = f.clip("wirbel", 160, True, regler="wirbel")
    c.pose(0, "gerade", maehne=(0, 0, 0)).pose(160, "gerade", maehne=(0, 0, 360))
    for i in range(5):
        c.pose(0, "gerade", **{"dreh%d" % i: (0, 0, 0)}).pose(160, "gerade", **{"dreh%d" % i: (0, -360 * (2 + i // 2), 0)})
    for i in range(KRANZ):
        c.welle("wulst%d" % i, "p", 2, 2.5, dauer=80, versatz=i / KRANZ).welle("schweif%d" % i, "d", 2, 9, dauer=80, versatz=i / KRANZ + 0.2)
    c = f.clip("kranz", 90, True, regler="kranz")
    c.pose(0, "gerade", p2_kranz=(0, 0, 0)).pose(90, "gerade", p2_kranz=(0, 360, 0))
    for i in range(6):
        c.welle("p2_teil%d" % i, "p", 1, 5, dauer=45, versatz=i / 6).welle("p2_teil%d" % i, "d", 0, 40, dauer=90, versatz=i / 5)
    return f


# ---------------------------------------------------------------------------------------------- Wolkenarm

ARM = P["p2"]
A_WOLKE = Stoff("#d8e1e1", unten="#93a5ad", flecken=0.12, kante=0.7, stufen=0.09)
A_DUNKEL = Stoff("#566a7a", unten="#34434f", flecken=0.30, kante=0.7)
A_KRALLE = Stoff("#fff4c2", unten="#ffd35c", flecken=0.1, kante=0.3, glut=1.0)
FINGER = (("a", -8, 18), ("b", -3, 7), ("c", 3, -7), ("d", 8, -18))


def arm():
    """Wolkenarm: offene Hand mit vier Fingern und Daumen, der Unterarm verweht nach hinten. Die Handflaeche liegt auf dem Nullpunkt."""
    f = Figur("sturmauge_arm", sicht=(5, 5), breite=128)
    k, q = f.k, f.q
    k("teil")
    k("hand", "teil", (0, 7, 10))
    q("hand", (-10, 2, -9), (20, 9, 19), A_WOLKE)
    q("hand", (-8, 10, -7), (16, 4, 15), A_DUNKEL)
    q("hand", (-11, 5, -2), (22, 7, 10), A_WOLKE)
    for n, x, w in FINGER:
        o, u = "finger_" + n, "glied_" + n
        k(o, "hand", (x, 7, -8), (0, w * -0.5, 0))
        q(o, (x - 2.5, 4, -18), (5, 6, 11), A_WOLKE)
        k(u, o, (x, 7, -17))
        q(u, (x - 2, 4, -26), (4, 5, 10), A_DUNKEL)
        q(u, (x - 1.5, 3.5, -32), (3, 3, 7), A_KRALLE)
    k("daumen", "hand", (9, 6, 2), (0, -58, 0))
    q("daumen", (6.5, 3, -9), (5, 6, 12), A_WOLKE)
    q("daumen", (7.5, 3, -15), (3, 3, 7), A_KRALLE)
    k("gelenk", "hand", (0, 8, 9))
    q("gelenk", (-7, 2, 8), (14, 12, 10), A_DUNKEL)
    q("gelenk", (-9, 4, 11), (18, 9, 5), A_KRALLE.mit(farbe="#ffe99a"))
    k("elle", "gelenk", (0, 8, 17))
    q("elle", (-8, 1, 16), (16, 14, 14), A_WOLKE)
    q("elle", (-6, 3, 29), (12, 11, 8), A_DUNKEL)
    k("fahne", "elle", (0, 8, 36))
    q("fahne", (-5, 4, 35), (10, 9, 13), A_WOLKE)
    k("spitze", "fahne", (0, 8, 47))
    q("spitze", (-3, 5, 46), (6, 6, 12), A_WOLKE)
    q("spitze", (-1.5, 6.5, 57), (3, 3, 7), A_WOLKE)
    # Riss im Handruecken, nur wenn der Arm liegt: dorthin schlagen
    k("schwach_riss", "hand", (0, 14, 0))
    for x, z, l, w in ((-1, -5, 8, 20), (0, 1, 8, -25), (-3, 5, 6, 40)):
        q("schwach_riss", (x - 1, 13, z), (2, 2, l), GLANZ, dreh=(0, w, 0))
    f.feder("fahne", 12, (0, 0, 1), steif=0.2, schwere=0.05, bremse=0.2, wind=1.0, hoechstens=24)
    f.feder("spitze", 12, (0, 0, 1), steif=0.15, schwere=0.05, bremse=0.18, wind=1.6, hoechstens=30)

    def finger(ober, unter, daumen=0.0, spreiz=1.0):
        o = {"daumen": (0, daumen, 0)}
        for n, x, w in FINGER:
            o["finger_" + n] = (ober, -w * (spreiz - 1) * 0.5, 0)
            o["glied_" + n] = (unter, 0, 0)
        return o
    offen = finger(-14, 34)
    null = dict(teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), hand=dict(d=(0, 0, 0), p=(0, 0, 0)), gelenk=(0, 0, 0), elle=(0, 0, 0))
    c = f.clip("schweben", 60, True)
    c.pose(0, teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), hand=dict(d=(28, 0, 0), p=(0, 4, 0)), gelenk=(-26, 0, 0), elle=(-10, 0, 0), **offen)
    c.welle("teil", "p", 1, 3, dauer=60).welle("hand", "d", 0, 7, dauer=60, versatz=0.2).welle("hand", "d", 2, 6, dauer=60, versatz=0.4)
    for i, (n, _, _) in enumerate(FINGER):
        c.welle("finger_" + n, "d", 0, 12, dauer=30, versatz=0.12 * i).welle("glied_" + n, "d", 0, 14, dauer=30, versatz=0.12 * i + 0.15)
    # Holt aus: Hand steigt, ballt sich zur Faust und bebt
    faust = finger(48, 84, 40, 0.4)
    c = f.clip("ausholen", 24)
    c.pose(0, hand=dict(d=(28, 0, 0), p=(0, 4, 0)), gelenk=(-26, 0, 0), elle=(-10, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **offen)
    c.pose(10, "aus", hand=dict(d=(-34, 0, 0), p=(0, 10, 0)), gelenk=(20, 0, 0), elle=(16, 0, 0), **finger(-30, 10, -10, 1.6))
    c.pose(18, hand=dict(d=(-20, 0, 0), p=(0, 14, 0)), gelenk=(10, 0, 0), elle=(6, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.12), **faust).pose(24, hand=dict(d=(-24, 0, 0), p=(0, 16, 0)), **faust)
    c.zittern("hand", 3.0, 12, 24, saat=5)
    # Schlag: die Faust faellt, prallt auf und liegt offen da
    c = f.clip("schlag", 14)
    c.pose(0, hand=dict(d=(-24, 0, 0), p=(0, 16, 0)), gelenk=(10, 0, 0), elle=(6, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.12), **faust)
    c.pose(3, "ein", hand=dict(d=(6, 0, 0), p=(0, 0, 0)), gelenk=(-24, 0, 0), elle=(-14, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=(1.3, 0.75, 1.3)), **faust)
    c.pose(14, "federnd", hand=dict(d=(0, 0, 0), p=(0, 0, 0)), gelenk=(-6, 0, 0), elle=(-6, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **finger(2, 12, 0, 1.4))
    # Liegt: krallt sich fest und kommt nicht hoch
    c = f.clip("liegen", 40, True)
    c.pose(0, hand=dict(d=(0, 0, 0), p=(0, 0, 0)), gelenk=(-6, 0, 0), elle=(-6, 0, 0), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **finger(2, 12, 0, 1.4))
    c.pose(12, "aus", hand=dict(d=(-9, 0, 5), p=(0, 3, 0)), gelenk=(-16, 0, 0), elle=(-14, 0, 0), **finger(-14, 46, 14, 1.2)).pose(20, "federnd", hand=dict(d=(0, 0, 0), p=(0, 0, 0)), gelenk=(-6, 0, 0), elle=(-6, 0, 0), **finger(2, 12, 0, 1.4))
    c.pose(31, "aus", hand=dict(d=(-7, 0, -6), p=(0, 2, 0)), **finger(-10, 40, 10, 1.2)).pose(40, "federnd", hand=dict(d=(0, 0, 0), p=(0, 0, 0)), **finger(2, 12, 0, 1.4))
    c = f.clip("treffer", 10)
    c.pose(0, hand=dict(d=(0, 0, 0), p=(0, 0, 0)), **finger(2, 12, 0, 1.4)).pose(2, "aus", hand=dict(d=(4, 0, 7), p=(0, -1, 0)), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=(1.08, 0.9, 1.08)), **finger(-40, -10, -20, 1.8))
    c.pose(10, "federnd", hand=dict(d=(0, 0, 0), p=(0, 0, 0)), teil=dict(p=(0, 0, 0), d=(0, 0, 0), s=1.0), **finger(2, 12, 0, 1.4))
    return f


def main():
    f = bewege(baue())
    f.export({"sturmauge_" + n: d for n, d in P.items()})
    print(f.zahlen())
    a = arm()
    a.export({"sturmauge_arm": ARM})
    print(a.zahlen())
    if len(sys.argv) > 1:
        o = sys.argv[1]
        ohne = lambda *p: [n for n in f.folge if n.startswith(p)]
        zu = ohne("panzer_", "schwach_", "p2_", "p3_")
        zwei = ohne("panzer_", "schwach_", "p3_")
        g = dict(px=2.2, breite=150, unten=-40, oben=108, neben=("wirbel", "kranz"))
        ansichten(f, [P["p1"]], os.path.join(o, "auge_stand.png"), ohne=zu, **g)
        ansichten(f, [P["p3"]], os.path.join(o, "auge_stand3.png"), ohne=ohne("panzer_", "schwach_"), **g)
        ansichten(f, [P["p2"]], os.path.join(o, "auge_panzer.png"), ohne=ohne("schwach_", "p3_"), **g)
        b = dict(px=1.25, breite=180, unten=-60, oben=125, neben=("wirbel", "kranz"))
        film(f, P["p1"], ["ruhe", "fliegen", "blitz", "stoss", "sturz"], os.path.join(o, "auge_film1.png"), yaw=35, pitch=6, ohne=zu, **b)
        film(f, P["p2"], ["offen", "kette", "befehl", "lanze", "ladung", "panzer"], os.path.join(o, "auge_film2.png"), yaw=35, pitch=6, ohne=zwei, **b)
        film(f, P["p1"], ["auftritt", "wechsel", "sterben"], os.path.join(o, "auge_film3.png"), bilder=12, yaw=30, pitch=6, ohne=zu, **b)
        film(f, P["p2"], ["offen", "schiessen", "abbruch"], os.path.join(o, "auge_film7.png"), yaw=35, pitch=6, ohne=zu, **b)
        film(f, P["p3"], ["strahl"], os.path.join(o, "auge_film4.png"), bilder=12, yaw=60, pitch=6, ohne=ohne("panzer_", "schwach_"), **b)
        film(f, P["p2"], ["windhose", "trommel", "truemmer", "sog"], os.path.join(o, "auge_film5.png"), bilder=12, yaw=35, pitch=6, ohne=zwei, **b)
        film(f, P["p3"], ["himmel"], os.path.join(o, "auge_film6.png"), bilder=14, yaw=35, pitch=6, ohne=ohne("panzer_", "schwach_"), **b)
        ansichten(a, [ARM], os.path.join(o, "arm_stand.png"), px=3, breite=80, unten=-8, oben=48)
        film(a, ARM, ["schweben", "ausholen", "schlag", "liegen", "treffer"], os.path.join(o, "arm_film.png"), yaw=40, pitch=14, px=2, breite=90, unten=-12, oben=60)


if __name__ == "__main__":
    main()
