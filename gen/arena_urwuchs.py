"""Das verwilderte Palmenhaus: ein Gewaechshaus aus Kupfer und Glas, in dem der Fruehling nicht mehr aufhoert.

Grundriss: lange Halle von Norden nach Sueden, im Westen das Seerosenhaus, im Osten (weiter vorn) das Haus um den Riesenbaum. Ebenen
(Standhoehe): Graben und Becken (-3), Boden (1), Terrasse im Sueden (5), Eisengalerie (9), Pilzhut, Ast, Haengebeet und Baumdeck (14),
Firststeg (19). Wege: Eisentreppe und Wurzelrampe zur Galerie, Pilzstufen um den Baum, Rankenstege und der Firststeg zwischen den oberen
Inseln, vom Haengebeet hinunter auf die Westgalerie, Springpilze (duese).
Der Urwuchs graebt sich durch die Beete (Orte erde). In Phase 2 birst das Glas (Kasten glas, nur Glas), in Phase 3 stuerzen der Laufsteg
ueber dem Eingang und ein Stueck der Ostgalerie (Kasten galerie). Dornen ueberwuchern Zonen (dorn0 ...), ihre Hoehe steht in den Orten dorn.
"""
from arenabau import *
from arena_sturmauge import strecke, vieleck

STIMMUNG = (0x4A97DA, 0xA6D3EC, 0xF1ECB9, 0xFFF6DC, 0.95, 165)
WEG = Mix(('mud_bricks', 46), ('packed_mud', 20), ('bricks', 12), ('mossy_cobblestone', 12), ('terracotta', 10), skala=3.5, fein=0.3)
BEET = Mix(('moss_block', 42), ('grass_block', 30), ('rooted_dirt', 16), ('podzol', 12), skala=4, fein=0.2)
ZIEGEL = Mix(('bricks', 58), ('mud_bricks', 18), ('mossy_cobblestone', 12), ('mossy_stone_bricks', 12), skala=4, fein=0.2)
KUPFER = Mix(('waxed_oxidized_cut_copper', 70), ('waxed_weathered_cut_copper', 30), skala=4, fein=0.1)
GLAS = Mix(('glass', 40), ('green_stained_glass', 26), ('cyan_stained_glass', 18), ('white_stained_glass', 16), skala=3, fein=0.25)
GRUND = Mix(('mud', 34), ('rooted_dirt', 22), ('gravel', 16), ('clay', 12), ('moss_block', 16), skala=3)
UFER = Mix(('mossy_stone_bricks', 40), ('mossy_cobblestone', 30), ('mud', 16), ('stone_bricks', 14), skala=3)
WURZEL = Mix(('mangrove_wood', 50), ('dark_oak_wood', 34), ('oak_wood', 16), skala=3, fein=0.15)
RINDE = Mix(('oak_wood', 56), ('spruce_wood', 26), ('moss_block', 18), skala=4, fein=0.12)
HOLZ = Mix(('oak_planks', 60), ('spruce_planks', 40), skala=2)
STEG = 'waxed_weathered_copper_grate'

HX, N, S = 21, -34, 34                                            # Wandlinien der Halle
WEST, OST = (-40, -11, 19), (40, -24, 13)                         # Fluegel: Aussenwand, Waende im Norden und Sueden
VOR = -40                                                         # Nordwand des Vorraums
FIRST = 24 + 2                                                    # Scheitel des Dachs
TERR = 20                                                         # hier beginnt die Terrasse
BAUM = (31, -6)
PILZ = (-30, 12)
GRABEN = [(-30, 6), (-20, 4), (-9, 5), (1, 8), (12, 5.5), (22, 1), (31, 4), (37, 5)]
KNOTEN = [(-14, -3, 4), (-10, 1, -21), (12, 1, -14), (13, 5, 24), (-19, 9, -12), (7, 14, 27)]
# Hier graebt sich der Urwuchs hoch. Ab Phase 2 ist er groesser und passt nur noch an die Stellen aus GROSS
GROSS = [(-12, 5, 30), (-4, 1, -7), (3, 1, -16), (-3, 1, -25), (13, 1, -1), (-8, -3, 5), (-27, 1, -6), (-9, 1, 13), (16, 5, 28), (25, 1, -17)]
ERDE = [(0, 5, 27), (24, 1, 9)] + GROSS
START = (0, 1, -32)
DUESEN = [(-11, 1, -11), (10, 1, -25), (-28, -3, 1), (9, 5, 21), (-18, 9, 12), (35, 1, -17)]


def raeume(b):
    X, Z = b.X, b.Z
    halle = (np.abs(X) < HX) & (Z > N) & (Z < S)
    west = (X > WEST[0]) & (X <= -HX) & (Z > WEST[1]) & (Z < WEST[2])
    ost = (X >= HX) & (X < OST[0]) & (Z > OST[1]) & (Z < OST[2])
    vor = (np.abs(X) <= 5) & (Z > VOR) & (Z <= N)
    b.halle, b.west, b.ost, b.vor = halle, west, ost, vor
    b.innen = halle | west | ost | vor


def ringsum(m, n=1):
    for _ in range(n):
        p = np.pad(m, 1)
        m = np.logical_or.reduce([np.roll(np.roll(p, i, 0), j, 1) for i in (-1, 0, 1) for j in (-1, 0, 1)])[1:-1, 1:-1]
    return m


def bach(b):
    """Abstand zur Mittellinie des Grabens."""
    return np.minimum.reduce([strecke(b, p, q)[0] for p, q in zip(GRABEN, GRABEN[1:])])


def draussen(b):
    """Huegel mit Wald und Riesenblumen, das Haus steht in einer Senke."""
    X, Z = b.X, b.Z
    m = ~ringsum(b.innen, 1) & (b.D <= 63.5)
    weit = np.maximum(np.maximum(np.abs(X) - 33, 0), np.maximum(np.abs(Z) - 38, 0))
    H = -1 + 2.2 * rausch(X, 0, Z, 7, 5) + weich(weit, 4, 22) * (9 + 6 * rausch(X, 0, Z, 12, 7))
    b.gelaende(m, H, Mix(('grass_block', 56), ('moss_block', 34), ('podzol', 10), skala=6), dicke=2)
    x, y, z = b.oben_auf(m, 20)
    los = b.zufall.random(len(x))
    for a, e, mat in ((0, 0.10, 'short_grass'), (0.10, 0.14, 'fern'), (0.14, 0.17, 'pink_petals[flower_amount=4,facing=north]'), (0.17, 0.18, 'allium'), (0.18, 0.19, 'azalea')):
        k = (los >= a) & (los < e)
        b.fuell(x[k], y[k] + 1, z[k], mat, 'luft')
    r = np.random.default_rng(4)
    hoch = {(int(i), int(j)): int(h) for i, h, j in zip(x, y, z)}
    baeume = [(-36, -20, 'cherry', 13), (-40, 2, 'oak', 15), (-35, 24, 'birch', 14), (-20, 36, 'oak', 15), (24, 36, 'cherry', 12), (37, 18, 'oak', 16), (41, -6, 'birch', 15), (34, -24, 'cherry', 13),
              (18, -36, 'oak', 15), (-14, -38, 'birch', 14), (-28, -33, 'oak', 14), (44, 8, 'oak', 14), (-45, 14, 'cherry', 13), (4, -42, 'cherry', 12)]
    baeume = [(runde(x * 1.33), runde(z * 1.33), art, h + 1) for x, z, art, h in baeume] + [(-54, -18, 'oak', 16), (52, 34, 'cherry', 14), (-44, 42, 'oak', 16), (32, -52, 'birch', 15), (-2, -58, 'oak', 15), (55, -22, 'oak', 16), (-30, -52, 'cherry', 13)]
    for x, z, art, h in baeume:
        y = hoch.get((x, z), 0)
        b.ast([(x, y - 1, z), (x + r.uniform(-1, 1), y + h * 0.6, z + r.uniform(-1, 1)), (x + r.uniform(-2, 2), y + h, z + r.uniform(-2, 2))], [1.5, 1.1, 0.8], art + '_wood')
        laub = {'cherry': 'cherry_leaves', 'oak': 'oak_leaves', 'birch': 'azalea_leaves'}[art] + '[persistent=true,distance=1]'
        for i in range(5):
            w = i * 72 + r.uniform(0, 50)
            b.ellipse((x + 3.6 * math.cos(math.radians(w)), y + h + r.uniform(-1.5, 1.5), z + 3.6 * math.sin(math.radians(w))), (3.4, 2.5, 3.4), laub, 'luft', rauh=0.24, saat=int(w))
        b.ellipse((x, y + h + 2.5, z), (4, 2.6, 4), laub, 'luft', rauh=0.24, saat=x & 63)
    # Riesenblumen: schauen ueber das Dach
    for x, z, h, bl, ke, w in ((-45, -14, 18, 'magenta_wool', 'yellow_wool', 0), (46, 19, 19, 'orange_wool', 'brown_wool', 180), (-29, 30, 21, 'yellow_wool', 'orange_wool', -60), (30, -33, 18, 'pink_wool', 'yellow_wool', 120), (-31, -26, 17, 'light_blue_wool', 'white_wool', 40), (30, 27, 20, 'red_wool', 'yellow_wool', 230)):
        y = hoch.get((x, z), 0)
        blume(b, (x, y, z), h, 4.2, bl, ke, w)


def blume(b, fuss, h, r, blatt, kern, dreh=0):
    """Riesenblume auf langem Stiel, die Bluete nickt in Richtung dreh (Grad)."""
    x, y, z = fuss
    c, s = math.cos(math.radians(dreh)), math.sin(math.radians(dreh))
    p = [(x, y - 1, z), (x - c * 1.5, y + h * 0.5, z - s * 1.5), (x, y + h * 0.9, z), (x + c * 1.6, y + h, z + s * 1.6)]
    b.ast(p, [0.8, 0.6, 0.6, 0.6], 'lime_terracotta')
    m = np.array([x + c * 2.2, y + h, z + s * 2.2])
    v, u = np.array([c * 0.8, 0.6, s * 0.8]), np.array([-s, 0, c])   # Blickrichtung und Quere der Bluete
    o = np.cross(v, u)
    n = 7
    for k in range(n):
        w = 2 * math.pi * k / n
        a = u * math.cos(w) + o * math.sin(w)
        for t in np.arange(1.2, r + 0.01, 0.45):
            breit = 1.25 * math.sin(math.pi * min(1, (t / r) ** 0.8 * 0.92 + 0.06)) + 0.25
            for q in np.arange(-breit, breit + 0.01, 0.45):
                e = m + a * t + np.cross(v, a) * q + v * (0.10 * t * t / r)
                b.block(*e, blatt)
    b.ellipse(m + v * 0.4, 1.5, kern)
    b.ellipse(m + v * 1.1, 0.9, 'shroomlight')
    for t, w in ((0.35, 60), (0.55, -70)):                          # zwei Blaetter am Stiel
        q = np.array([x, y + h * t, z])
        d = np.array([math.cos(math.radians(dreh + w)), 0.35, math.sin(math.radians(dreh + w))])
        for k in np.arange(0, 5, 0.5):
            b.ellipse(q + d * k, (1.1 * math.sin(math.pi * (k + 0.6) / 5.8) + 0.3, 0.5, 1.1 * math.sin(math.pi * (k + 0.6) / 5.8) + 0.3), 'lime_terracotta')


def boden(b):
    X, Z = b.X, b.Z
    d = bach(b)
    b.bach = d
    halb = 3.0 + 0.8 * (rausch(X, 0, Z, 4, 21) - 0.5) + 1.5 * weich(X, -14, -11) * (1 - weich(X, -5, -2))
    becken = (np.abs(X + 31) <= 6.6) & (np.abs(Z - 5) <= 10.6) & (np.abs(X + 31) + np.abs(Z - 5) <= 14.6)
    tief = b.innen & (d <= halb) & (Z < TERR - 1) | becken
    # Flache Boeschungen, ueber die man aus dem Graben kommt
    H = np.zeros(X.shape)
    H[tief] = -4
    for x0, x1, seite in ((-18, -10, -1), (9, 17, 1), (27, 36, 1)):
        k = (X >= x0) & (X <= x1) & b.innen & ~tief & (d <= halb + 4)
        nah = np.ceil(d - halb)
        vor = np.sign(Z - np.interp(X, [p[0] for p in GRABEN], [p[1] for p in GRABEN])) == seite
        H = np.where(k & vor, np.clip(-4 + nah, -4, 0), H)
    b.gelaende(b.innen | ringsum(b.innen), H, UFER, dicke=3, umgebung=H - 1)
    b.schicht(-1, (H == 0) & b.innen, 'rooted_dirt', 'luft')
    b.H = H
    for y in range(-4, 0):
        b.schicht(y, (H == y) & b.innen, GRUND)
    # Rinnsal in der Mitte
    rinne = tief & (d <= 0.9) & (X > -27) | becken & (np.hypot(X + 31, (Z - 5) * 0.7) <= 3.4)
    b.schicht(-5, rinne, 'clay')
    b.schicht(-5, ringsum(rinne) & ~rinne, 'mud', 'luft')
    b.schicht(-4, rinne, 'water[level=0]')
    # Belag: Mittelweg, Querweg zu den Fluegeln, sonst Beete mit Einfassung
    flach = b.innen & (H == 0)
    weg = (np.abs(X) <= 3.1 + 0.8 * (rausch(X, 0, Z, 3, 23) - 0.5)) | (np.abs(Z + 8 + 0.12 * X) <= 2.0) | (np.abs(X) >= 16.5) & b.halle | b.vor | (b.west & ((X >= -23) | (Z <= -8) | (Z >= 17))) | (b.ost & (X <= 23))
    b.schicht(0, flach, BEET)
    b.schicht(0, flach & weg, WEG)
    kante = flach & ~weg & ringsum(weg & flach)
    b.schicht(0, kante & (rausch(X, 0, Z, 2, 25) > 0.35), Mix(('mossy_cobblestone', 60), ('mossy_stone_bricks', 40), skala=2))
    b.schicht(0, flach & ringsum(tief) & ~tief, UFER)
    b.weg, b.tief = weg, tief
    # Niedriger Bewuchs in den Beeten, ohne Kollision
    los = b.zufall.random(X.shape)
    beet = flach & ~weg & ~kante & (Z < TERR)
    for a, e, mat in ((0, 0.07, 'short_grass'), (0.07, 0.10, 'fern'), (0.10, 0.14, 'pink_petals[flower_amount=3,facing=east]')):
        b.schicht(1, beet & (los >= a) & (los < e), mat, 'luft')


def bruecke(b):
    """Breite Gartenbruecke auf der Achse, daneben zwei Wurzelbruecken."""
    X, Z = b.X, b.Z
    m = (np.abs(X) <= 3) & (Z >= 2) & (Z <= 14) & b.tief
    b.schicht(0, m, HOLZ)
    b.schicht(-1, m & (np.abs(X) == 3), 'stripped_dark_oak_log[axis=z]')
    b.schicht(-1, m & (Z % 3 == 1), 'stripped_dark_oak_log[axis=x]', 'luft')
    for x in (-4, 4):
        for z in (3, 13):
            b.quader(x, 0, z, x, 2, z, 'bricks')
            b.block(x, 3, z, 'lantern')
    for p, q, r in (((-19, 0, -2), (-19, 0, 11), 1.6), ((18, 0, -4), (15, 0, 12), 1.6)):
        k = b.ast([p, ((p[0] + q[0]) / 2, -0.4, (p[2] + q[2]) / 2), q], [r, r * 0.8, r], WURZEL)
        for a in k:
            b.quader(runde(a[0]) - 1, 1, runde(a[2]) - 1, runde(a[0]) + 1, 2, runde(a[2]) + 1, 'air')


def terrasse(b):
    X, Z = b.X, b.Z
    m = b.halle & (Z >= TERR)
    b.turm(1, 3, m & ((Z == TERR) | (Z == S - 1) | (np.abs(X) == HX - 1)), ZIEGEL)
    b.schicht(3, m, 'packed_mud', 'luft')
    b.schicht(4, m, WEG)
    beet = m & (np.hypot(X * 0.7, Z - 27) <= 5.4 + 1.2 * (rausch(X, 0, Z, 3, 27) - 0.5)) | m & (np.abs(X) >= 12) & (Z >= 23) & (np.abs(X) <= 18) & (Z <= 31)
    b.schicht(4, beet, BEET)
    b.schicht(4, m & ~beet & ringsum(beet), UFER)
    b.schicht(4, m & (Z == TERR), 'polished_granite')
    los = b.zufall.random(X.shape)
    b.schicht(5, beet & (los < 0.14), 'pink_petals[flower_amount=4,facing=south]', 'luft')
    b.schicht(5, beet & (los > 0.92), 'short_grass', 'luft')
    # Freitreppe
    for k in range(4):
        b.quader(-3, 1 + k, 16 + k, 3, 1 + k, 16 + k, 'mud_brick_stairs[facing=south,half=bottom]')
        if k:
            b.quader(-3, 1, 16 + k, 3, k, 16 + k, ZIEGEL)
    for x in (-4, 4):
        b.quader(x, 1, 17, x, 4, 19, ZIEGEL)
        b.quader(x, 5, 18, x, 5, 19, 'air')
        b.block(x, 5, 19, 'brick_wall')
        b.block(x, 6, 19, 'lantern')
    # Bruestung mit Luecken
    for x in range(-19, 20):
        if abs(x) >= 5 and abs(x) not in (8, 9, 13, 16):
            b.block(x, 5, TERR, 'brick_wall' if x % 2 else 'bricks')
    # Terrakottatoepfe mit Straeuchern
    for x, z, f in ((-19, 26, 'terracotta'), (19, 21, 'orange_terracotta'), (-19, 32, 'orange_terracotta'), (19, 32, 'terracotta'), (-6, 22, 'orange_terracotta')):
        b.quader(x - (x > 0), 5, z, x + (x < 0), 6, z + 1, f)
        b.ellipse((x - 0.5 * (x > 0) + 0.5 * (x < 0), 8, z + 0.5), (1.5, 1.6, 1.5), 'flowering_azalea_leaves[persistent=true,distance=1]', 'luft', rauh=0.2, saat=z)


def waende(b):
    """Ziegelsockel, Kupferpfosten alle fuenf Bloecke, dazwischen Glas mit Loechern."""
    X, Z = b.X, b.Z
    rand = ringsum(b.innen) & ~b.innen
    b.turm(0, 2, rand, ZIEGEL)
    hoch = np.where(ringsum(b.halle, 1) & (np.abs(Z) <= S), 9, 7)
    lang = np.where(np.abs(np.abs(X) - HX) <= 0, Z, np.where((X == WEST[0]) | (X == OST[0]), Z, X))
    pfosten = rand & (lang % 5 == 0)
    ecke = rand & ((np.abs(X) == HX) & (np.abs(Z) == S) | (X == WEST[0]) & np.isin(Z, WEST[1:]) | (X == OST[0]) & np.isin(Z, OST[1:]) | (np.abs(X) == 6) & (Z == VOR))
    loch = rausch(X * 1.0, 0, Z * 1.0, 3.2, 31)
    for y in range(3, 10):
        k = rand & (y < hoch)
        b.schicht(y, k & (rausch(X, y, Z, 2.6, 33) < 0.66) & (loch < 0.86), GLAS)
        b.schicht(y, k & (pfosten | ecke), KUPFER)
        b.schicht(y, rand & (y == hoch), KUPFER)
        if y == 6:
            b.schicht(y, k & (rausch(X, y, Z, 3, 35) < 0.75), KUPFER)
    b.rand = rand


def dach(b):
    """Halbrunde Kupferbinder ueber der Halle, Firstlaterne, Pfetten. Vom Glas haengen nur noch Felder."""
    X, Z = b.X, b.Z
    bogen = lambda t: (HX * math.cos(t), 9 + (FIRST - 9) * math.sin(t))
    ts = np.linspace(0, math.pi, 170)
    for z in range(N, S + 1):
        rippe = (z - N) % 5 == 0 or z == S
        for t in ts:
            x, y = bogen(t)
            gr = math.degrees(min(t, math.pi - t))
            pf = min(abs(gr - g) for g in (28, 58)) < 1.6
            kaputt = rausch(np.array([x]), np.array([y]), np.array([float(z)]), 5, 37)[0]
            if rippe and not (z in (-14, 6, 21) and 52 < math.degrees(t) < 100):
                b.block(x, y, z, KUPFER, 'luft')
            elif pf and kaputt < 0.72 or abs(gr - 90) < 2.4 and kaputt < 0.8:
                b.block(x, y, z, 'waxed_oxidized_cut_copper', 'luft')
            elif kaputt < (0.62 if gr < 26 else 0.40):
                b.block(x, y, z, GLAS, 'luft')
    for z in range(N, S + 1, 5):                                    # Firstzier
        b.block(0, FIRST + 1, z, 'waxed_oxidized_copper')
        b.block(0, FIRST + 2, z, 'end_rod[facing=up]')
    # Pultdaecher der Fluegel: Viertelbogen nach aussen
    for x0, vz, z0, z1 in ((-HX, -1, WEST[1] + 1, WEST[2] - 1), (HX, 1, OST[1] + 1, OST[2] - 1)):
        for z in range(z0 - 1, z1 + 2):
            for t in np.linspace(0, math.pi / 2, 80):
                x, y = x0 + vz * 19 * math.cos(t), 7 + 5 * math.sin(t)
                kaputt = rausch(np.array([x]), np.array([y]), np.array([float(z)]), 4.5, 39)[0]
                if (z - z0 + 1) % 5 == 0 or z == z1 + 1:
                    b.block(x, y, z, KUPFER, 'luft')
                elif kaputt < 0.44:
                    b.block(x, y, z, GLAS, 'luft')
    # Pfosten in den offenen Seiten zu den Fluegeln
    for x, z0, z1 in ((-HX, WEST[1] + 1, WEST[2] - 1), (HX, OST[1] + 1, OST[2] - 1)):
        for z in range(z0, z1 + 1):
            if z % 5 == 0 and not (x < 0 and z == 5):
                b.quader(x, 1 if b.H[x + b.r, z + b.r] == 0 else -3, z, x, 9, z, KUPFER)
            b.block(x, 9, z, KUPFER)
            b.block(x, 12, z, KUPFER, 'luft')


def giebel(b):
    """Suedgiebel als grosses Rosenfenster, dahinter der Mutterbaum mit rosa Krone."""
    X, Z = b.X, b.Z
    for x in range(-HX, HX + 1):
        for y in range(5, FIRST + 1):
            u, v = x / HX, (y - 9) / (FIRST - 9)
            if y > 9 and u * u + v * v > 1.02:
                continue
            r, w = math.hypot(x, (y - 7) * 1.0), math.degrees(math.atan2(y - 7, x))
            stab = any(abs(r - q) < 0.55 for q in (6, 12.5, 18)) or r > 6 and min(abs(w - g) for g in (0, 30, 60, 90, 120, 150, 180)) * r / 57 < 0.55 or y == 5
            loch = rausch(np.array([float(x)]), np.array([float(y)]), np.array([3.0]), 4, 41)[0] > 0.60 or math.hypot(x - 7, y - 16) < 4.2
            if stab and not math.hypot(x - 7, y - 16) < 3.0:
                b.block(x, y, S, KUPFER)
            elif not loch:
                b.block(x, y, S, 'pink_stained_glass' if r < 6 else 'yellow_stained_glass' if r < 12.5 and int((w + 15) // 30) % 2 else 'lime_stained_glass' if r < 12.5 else 'pink_stained_glass' if r < 18 and int(w // 30) % 2 else GLAS)
            else:
                b.block(x, y, S, 'air')
    # Mutterbaum: Stamm hinter dem Haus, ein Ast bricht durch das Fenster
    b.ast([(8, -2, 48), (7, 8, 47), (10, 18, 48), (8, 29, 47)], [5.4, 4.2, 3.4, 2.3], RINDE)
    for w, l in ((200, 9), (150, 8), (270, 7), (330, 9), (20, 9), (90, 8)):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        b.ast([(8, 25, 47), (8 + c * l * 0.6, 30, 47 + s * l * 0.6), (8 + c * l * 1.2, 32, 47 + s * l * 1.2)], [1.8, 1.3, 0.8], RINDE)
    for x, y, z, g in ((-6, 33, 45, 7), (3, 37, 38, 7.5), (18, 35, 41, 7), (20, 33, 51, 6.5), (8, 39, 48, 8), (-4, 34, 54, 6.5), (9, 33, 57, 6)):
        b.ellipse((x, y, z), (g, g * 0.62, g), Mix(('cherry_leaves[persistent=true,distance=1]', 84), ('flowering_azalea_leaves[persistent=true,distance=1]', 16), skala=3), 'luft', rauh=0.22, saat=int(x + 9))
    b.ast([(9, 17, 45), (8, 16.5, 37), (7, 13.6, 31), (6, 12.6, 27), (-3, 12.6, 26)], [2.8, 2.4, 2.0, 1.7, 0.9], RINDE)


def galerie(b):
    """Eisengalerie auf Hoehe 8 (Stand 9): Westseite ganz, Ostseite mit Luecke, vorn ein Laufsteg ueber dem Eingang."""
    X, Z = b.X, b.Z
    west = (X >= -20) & (X <= -17) & (Z >= -33) & (Z <= 18)
    ost = (X >= 17) & (X <= 20) & (Z >= -33) & (Z <= 18) & ~((Z >= -5) & (Z <= 3))
    vorn = (np.abs(X) <= 16) & (Z >= -32) & (Z <= -29)
    for m, innen in ((west, X == -17), (ost, X == 17)):
        b.schicht(8, m, STEG)
        b.schicht(8, m & (innen | (Z % 5 == 0)), KUPFER)
        b.schicht(9, m & innen & (rausch(X, 0, Z, 3, 43) < 0.62), 'iron_bars')
        for z in range(-31, 19, 5):
            x = -17 if m is west else 17
            if b.da(x, 8, z) != 'air' and b.H[x + b.r, z + b.r] == 0:
                b.quader(x, 1, z, x, 7, z, 'waxed_oxidized_cut_copper')
                b.block(x - (1 if x > 0 else -1), 7, z, 'waxed_oxidized_cut_copper_stairs[facing=%s,half=top]' % ('east' if x > 0 else 'west'), 'luft')
    b.schicht(8, vorn, STEG)
    b.schicht(8, vorn & ((Z == -29) | (Z == -32) | (X % 5 == 0)), KUPFER)
    b.schicht(9, vorn & (Z == -29) & (np.abs(X) % 4 != 0), 'iron_bars')
    b.schicht(9, vorn & (Z == -32) & (np.abs(X) % 6 != 0), 'iron_bars')
    # Abgerissene Kante
    b.raum(8, 9, lambda y: ost & ((Z == -6) | (Z == 4)) & (rausch(X, y, Z, 1.6, 45) > 0.5), 'air')
    # Treppen hinunter zur Terrasse
    for x0, x1 in ((-20, -18), (18, 20)):
        for k in range(4):
            b.quader(x0, 8 - k, 19 + k, x1, 8 - k, 19 + k, 'waxed_oxidized_cut_copper_stairs[facing=north,half=bottom]')
            b.quader(x0, 9 - k, 19 + k, x1, 11, 19 + k, 'air')
            for y in range(5, 8 - k):
                b.quader(x0, y, 19 + k, x1, y, 19 + k, 'air')
    # Eisentreppe vom Boden zur Westgalerie
    for k in range(8):
        z = -8 - k
        b.quader(-16, 1 + k, z, -15, 1 + k, z, 'waxed_weathered_cut_copper_stairs[facing=north,half=bottom]')
        b.quader(-16, k, z, -15, k, z, 'waxed_weathered_cut_copper_stairs[facing=south,half=top]', 'luft')
        b.quader(-16, 2 + k, z, -15, 4 + k, z, 'air')
        if k % 2:
            b.block(-14, 1 + k, z, 'waxed_oxidized_cut_copper')
            b.block(-14, 2 + k, z, 'iron_bars')
    b.quader(-16, 8, -18, -14, 8, -16, STEG)
    b.quader(-14, 9, -18, -14, 9, -16, 'iron_bars')
    b.quader(-17, 9, -18, -17, 9, -16, 'air')
    b.kaesten['galerie'] = [(-16, 8, -32, 16, 9, -29), (17, 8, -28, 20, 9, -15)]


def rampe(b, p, q, breit, mat):
    """Schraeger Steg aus vollen Bloecken von p nach q (x, y des Belags, z), hoechstens 45 Grad."""
    d, t = strecke(b, (p[0], p[2]), (q[0], q[2]))
    y = np.round(p[1] + (q[1] - p[1]) * t).astype(int)
    m = (d <= breit) & b.innen
    for h in range(min(p[1], q[1]), max(p[1], q[1]) + 1):
        b.schicht(h, m & (y == h), mat)
        b.schicht(h - 1, m & (y == h) & (d <= breit - 0.7), mat, 'luft')
        for k in (1, 2, 3):
            b.schicht(h + k, m & (y == h), 'air')
    return m


def baum(b):
    """Riesenbaum im Osthaus: Pilzstufen ringsum, oben ein Deck."""
    cx, cz = BAUM
    b.ast([(cx, -2, cz), (cx - 0.5, 8, cz + 0.4), (cx + 0.4, 18, cz), (cx, 27, cz - 1)], [3.4, 2.5, 2.2, 1.7], RINDE)
    for w in (15, 80, 150, 215, 290, 340):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        b.ast([(cx + c * 2, 2.5, cz + s * 2), (cx + c * 4, 0.8, cz + s * 4), (cx + c * 5.4, -0.6, cz + s * 5.4)], [1.3, 0.9, 0.6], RINDE)
    for x, y, z, g in ((cx - 5, 28, cz - 3, 5), (cx + 4, 29, cz + 4, 5.5), (cx, 32, cz - 1, 5.5), (cx + 5, 27, cz - 5, 4.5), (cx - 4, 27, cz + 5, 4.5)):
        b.ellipse((x, y, z), (g, g * 0.6, g), Mix(('oak_leaves[persistent=true,distance=1]', 70), ('azalea_leaves[persistent=true,distance=1]', 30), skala=3), 'luft', rauh=0.24, saat=x)
    # Pilzstufen: beginnen im Sueden und drehen ueber Westen, Norden, Osten
    for i in range(13):
        w = math.radians(100 + i * 33)
        x, z = cx + math.cos(w) * 4.6, cz + math.sin(w) * 4.6
        y = 1 + i
        k = (np.hypot(b.X - x, b.Z - z) <= 1.75) & (np.hypot(b.X - cx, b.Z - cz) > 2.0)
        b.schicht(y, k, ('red_mushroom_block', 'brown_mushroom_block', 'shroomlight')[0 if i % 3 else 1])
        for h in (1, 2, 3):
            b.schicht(y + h, k, 'air')
        b.block(x, y - 1, z, 'mushroom_stem', 'luft')
    deck = (np.abs(b.X - cx) <= 5) & (b.Z - cz >= 1) & (b.Z - cz <= 8) & ~((b.X - cx < -3) & (b.Z - cz > 6)) | (np.hypot(b.X - cx, b.Z - cz) <= 4.6) & (b.X >= cx)
    stamm = np.hypot(b.X - cx, b.Z - cz) <= 2.4
    b.schicht(13, deck & ~stamm, HOLZ)
    b.schicht(13, deck & ~stamm & ~(deck & np.roll(deck, 1, 0) & np.roll(deck, -1, 0) & np.roll(deck, 1, 1) & np.roll(deck, -1, 1)), 'stripped_dark_oak_wood[axis=y]')
    for x, z in ((cx - 4, cz + 2), (cx + 4, cz + 2), (cx + 4, cz + 7), (cx - 2, cz + 7)):
        b.quader(x, 14, z, x, 15, z, 'dark_oak_fence')
        b.block(x, 16, z, 'lantern')
        for k in range(1, 4):
            b.block(x + (cx - x) * k * 0.2, 13 - k, z + (cz - z) * k * 0.2, 'dark_oak_wood', 'luft')
    for h in (14, 15, 16):
        b.schicht(h, deck & ~stamm & (np.hypot(b.X - cx, b.Z - cz) < 5) & (b.Z < cz + 2) & (b.X < cx + 3), 'air')


def pilz(b):
    """Riesenpilz im Seerosenhaus, sein Hut ist die Insel im Westen."""
    cx, cz = PILZ
    b.ast([(cx - 1, -4, cz + 1), (cx - 1.4, 4, cz), (cx, 12, cz)], [2.6, 2.0, 2.2], 'mushroom_stem')
    d = np.hypot(b.X - cx, b.Z - cz) + 0.6 * (rausch(b.X, 0, b.Z, 2.6, 51) - 0.5)
    flecken = rausch(b.X, 0, b.Z, 2.1, 52) > 0.70
    b.schicht(13, d <= 5.8, 'red_mushroom_block')
    b.schicht(13, (d <= 5.0) & flecken, 'white_wool')
    b.schicht(12, (d <= 7.0) & (d > 4.8), 'red_mushroom_block')
    b.schicht(12, (d <= 6.8) & (d > 5.8) & flecken, 'white_wool')
    b.schicht(12, d <= 4.8, 'shroomlight')
    b.schicht(11, (d <= 7.2) & (d > 6.2), 'red_mushroom_block')
    for x, z, h, g, f in ((-36, -7, 4, 2.3, 'brown_mushroom_block'), (-37, 16, 5, 2.4, 'red_mushroom_block'), (-23, 16, 3, 1.8, 'brown_mushroom_block'), (-33, -9, 2, 1.4, 'red_mushroom_block')):
        b.quader(x, 1, z, x, h, z, 'mushroom_stem')
        b.schicht(h + 1, (np.hypot(b.X - x, b.Z - z) <= g) & b.innen, f)


def seerosen(b):
    """Blaetter wie Trittsteine ueber dem Becken, auf einem eine Bluete."""
    for i, (x, z, r, w) in enumerate(((-32, -3.5, 2.6, 200), (-25.5, 2.5, 2.2, 80), (-32.5, 2, 2.6, 330), (-26, 8, 2.4, 140), (-34.5, 7, 2.7, 20), (-28.5, 5.5, 1.9, 260))):
        d = np.hypot(b.X - x, b.Z - z)
        kerbe = (np.abs((np.degrees(np.arctan2(b.Z - z, b.X - x)) - w + 180) % 360 - 180) < 24) & (d > 0.8)
        m = (d <= r) & ~kerbe & b.innen
        b.schicht(0, m, 'lime_terracotta')
        b.schicht(0, m & (d <= r - 1), 'moss_block')
        b.quader(runde(x), -4, runde(z), runde(x), -1, runde(z), 'mangrove_wood')
    b.ellipse((-35, 1.2, 7), (1.5, 0.6, 1.5), 'pink_wool')
    b.ellipse((-35, 2, 7), (0.8, 0.9, 0.8), 'pearlescent_froglight[axis=y]')
    for x, z in ((-37, 6), (-33, 8), (-36, 9), (-34, 5)):
        b.block(x, 1, z, 'pink_wool', 'luft')


def stege(b):
    """Rankenstege zwischen den oberen Inseln."""
    for p, q in (((-25, 13, 15), (-5, 13, 26)), ((10, 13, 25), (28, 13, 1))):
        d, t = strecke(b, (p[0], p[2]), (q[0], q[2]))
        m = (d <= 1.3) & (t > 0) & (t < 1)
        b.schicht(13, m, Mix(('oak_planks', 50), ('moss_block', 30), ('stripped_oak_wood[axis=y]', 20), skala=1.3, fein=0.5), 'luft')
        rand = (d > 1.3) & (d <= 2.05) & (t > 0.06) & (t < 0.94)
        b.schicht(13, rand, 'oak_wood[axis=y]', 'luft')
        b.schicht(14, rand & ((b.X + b.Z) % 3 != 0), 'oak_fence', 'luft')
        for h in (14, 15, 16):
            b.schicht(h, m, 'air')
    ast = (np.hypot((b.X - 3) * 0.52, b.Z - 27) <= 4.2) & (b.Z <= 31)
    b.schicht(13, ast, Mix(('moss_block', 50), ('oak_wood', 50), skala=2.5, fein=0.1))
    b.schicht(12, ast & (np.hypot((b.X - 3) * 0.52, b.Z - 27) <= 3.0), RINDE, 'luft')
    for h in (14, 15, 16):
        b.schicht(h, ast & (b.Z <= 30), 'air')


def firststeg(b):
    """Unter dem First haengt ein Laufsteg an Ketten (Standhoehe 19), an seinem Nordende ein grosses Haengebeet (14)."""
    X, Z = b.X, b.Z
    m = (np.abs(X) <= 1) & (Z >= -24) & (Z <= 14)
    b.schicht(18, m, STEG)
    b.schicht(18, m & ((np.abs(X) == 1) | (Z % 5 == 0)), KUPFER)
    b.raum(19, 21, lambda y: m, 'air')
    for z in range(-24, 15, 5):
        for x in (-2, 2):
            b.block(x, 18, z, KUPFER)
            b.block(x, 19, z, 'waxed_oxidized_cut_copper_slab[type=bottom]')
            oben = next((y for y in range(20, FIRST + 2) if b.da(x, y, z) != 'air'), FIRST)
            b.quader(x, 20, z, x, oben - 1, z, 'chain[axis=y]', 'luft')
            b.block(x, oben, z, KUPFER, 'luft')
    # Haengebeet: flache Schale aus Kupfer, voller Erde, an vier Ketten
    cx, cz = -8, -23
    d = np.hypot(X - cx, Z - cz)
    b.schicht(11, d <= 2.6, KUPFER)
    b.schicht(12, d <= 4.2, KUPFER)
    b.schicht(13, d <= 5.2, KUPFER)
    b.schicht(13, d <= 4.3, BEET)
    b.raum(14, 17, lambda y: d <= 5.2, 'air')
    for i, k in ((-4, -3), (4, 3), (-3, 4), (3, -4)):
        x, z = cx + i, cz + k
        oben = next((y for y in range(15, FIRST + 2) if b.da(x, y, z) != 'air'), FIRST)
        b.quader(x, 14, z, x, oben - 1, z, 'chain[axis=y]', 'luft')
    b.ellipse((cx - 1, 15, cz - 3), (1.6, 1.5, 1.3), 'flowering_azalea_leaves[persistent=true,distance=1]', 'luft', rauh=0.2, saat=3)
    latten = Mix(('oak_planks', 60), ('moss_block', 25), ('spruce_planks', 15), skala=1.3, fein=0.5)
    rampe(b, (0, 18, 13), (0, 13, 24), 1.4, latten)               # hinunter auf den Ast
    rampe(b, (0, 18, -15), (-7, 13, -20), 1.4, latten)            # hinunter ins Haengebeet
    rampe(b, (-11, 13, -24), (-18, 8, -26), 1.4, latten)          # weiter auf die Westgalerie
    rampe(b, (1, 18, -4), (27, 13, -3), 1.3, latten)              # hinueber zum Baumdeck


def wurzeln(b):
    """Dicke Wurzeln druecken durch Boden und Waende, daran sitzen die Knoten."""
    for p, r in (([(20, -1, 13), (17, 1.8, 14.5), (12, 1.2, 16.5), (7, -1, 18)], (1.2, 1.1, 0.9, 0.7)), ([(-20, 7, 2), (-20.5, 3, 0), (-19, 0.6, -4), (-14, -1, -5)], (0.8, 1.0, 1.0, 0.8)),
                 ([(-21, 12, -22), (-19.6, 8, -26), (-19.4, 3, -28), (-17, -1, -29)], (0.7, 0.9, 1.1, 1.1)), ([(20, 14, -26), (20.4, 9.5, -29), (19.4, 4, -30.5), (16, -1, -31)], (0.7, 0.9, 1.1, 1.1)),
                 ([(-20, 16, 31), (-19.6, 10, 32.6), (-17.6, 4, 32.4)], (0.8, 1.0, 1.1))):
        b.ast(p, r, WURZEL, 'luft')
    rampe(b, (5, 1, -4), (17, 8, -11), 1.6, WURZEL)                # Wurzelrampe zur Ostgalerie
    for x, y, z in KNOTEN:
        b.schicht(y - 1, (np.hypot(b.X - x, b.Z - z) <= 1.5), Mix(('muddy_mangrove_roots[axis=y]', 60), ('rooted_dirt', 40), skala=1.5))


def ranken(b):
    """Haengendes: Leuchtbeeren, Bluetenteppiche, Laternen. Alles ohne Kollision oder hoch oben."""
    r = np.random.default_rng(11)
    for _ in range(190):
        x, z = int(r.integers(-20, 21)), int(r.integers(-33, 34))
        for y in range(FIRST + 1, 13, -1):
            if b.da(x, y, z) != 'air':
                if b.da(x, y - 1, z) == 'air' and 'glass' not in b.da(x, y, z):
                    n = int(r.integers(2, 6))
                    for k in range(1, n):
                        b.block(x, y - k, z, 'cave_vines_plant[berries=%s]' % ('true' if r.random() < 0.4 else 'false'), 'luft')
                    b.block(x, y - n, z, 'cave_vines[berries=true,age=25]', 'luft')
                break
    for x, z in ((-8, -27), (8, -27), (12, -12), (-9, -2), (9, 2), (-10, 9), (12, 11), (-9, 31), (15, 32), (-30, 0), (30, 7), (28, -19)):   # Laternen an Ketten
        if any(math.hypot(x - i[0], z - i[2]) <= i[3] + 0.5 for i in INSELN):
            continue                                              # haenge sonst mitten im Weg
        oben = next((y for y in range(FIRST + 1, 8, -1) if b.da(x, y, z) != 'air'), FIRST - 2)
        unten = 13 if abs(x) < HX else 8
        if b.da(x, oben, z) == 'air':
            b.block(x, oben, z, 'waxed_oxidized_cut_copper')
        b.quader(x, unten + 1, z, x, oben - 1, z, 'chain[axis=y]', 'luft')
        b.block(x, unten, z, 'lantern[hanging=true]', 'luft')


def blickfang(b):
    """Dinge auf dem Boden, die Deckung geben: Brunnen, Pflanztische, umgestuerzte Saeule, Riesenblumen in der Halle."""
    # Umgestuerzter Kuebel mit Erde
    b.ellipse((11, 1.6, -20), (1.8, 1.8, 2.2), 'orange_terracotta')
    b.ellipse((11, 1.8, -19), (1.2, 1.2, 1.6), 'rooted_dirt')
    b.quader(9, -3, -22, 13, 0, -17, 'rooted_dirt', 'luft')
    # Pflanztisch am Eingang, zweiter im Osthaus
    for x, z, q in ((-7, -30, 1), (24, -21, 0), (-15, 14, 1), (6, -21, 0), (33, 9, 0), (-8, 24, 0)):
        for k in range(4):
            b.block(x + (0 if q else k), 1, z + (k if q else 0), 'oak_slab[type=top]' if k % 3 else 'oak_planks')
        b.block(x, 2, z, 'potted_red_tulip')
        b.block(x + (0 if q else 2), 2, z + (2 if q else 0), 'potted_fern')
    # Riesentulpen als Deckung in den Beeten
    for x, z, h, f in ((-6, -17, 6, 'red_wool'), (8, -12, 7, 'yellow_wool'), (-9, -15, 4, 'magenta_wool'), (-13, -27, 6, 'orange_wool'), (13, -28, 5, 'magenta_wool'), (-14, 11, 5, 'yellow_wool'), (6, 14, 4, 'red_wool'), (24, -11, 5, 'red_wool')):
        b.quader(x, 1, z, x, h, z, 'lime_terracotta')
        for k, w in ((1, 1.0), (2, 1.5), (3, 1.6), (4, 1.3)):
            ring = (np.hypot(b.X - x, b.Z - z) <= w) & ((np.hypot(b.X - x, b.Z - z) > w - 1.1) | (k == 1))
            b.schicht(h + k, ring, f)
        b.block(x, h + 2, z, 'shroomlight')
        for i, j in ((1, 0), (0, -1)):
            b.block(x + i, 2, z + j, 'lime_terracotta')
            b.block(x + 2 * i, 3, z + 2 * j, 'lime_terracotta')
    # Schild und Laternen am Eingang
    for x in (-5, 5):
        b.quader(x, 1, -33, x, 3, -33, 'bricks')
        b.block(x, 4, -33, 'lantern')
    # Hochbeete aus Ziegel mit Straeuchern: mannshohe Deckung laengs der Wege
    for x0, z0, x1, z1 in ((5, -30, 7, -28), (-15, -23, -13, -20), (14, -24, 15, -20), (-7, -12, -5, -11), (4, 15, 6, 17), (-7, 16, -5, 18), (26, 10, 29, 11), (24, -6, 24, -4)):
        b.quader(x0, 1, z0, x1, 1, z1, ZIEGEL)
        b.quader(x0, 2, z0, x1, 2 + (x0 + z0) % 2, z1, 'flowering_azalea_leaves[persistent=true,distance=1]', 'luft')


# Inseln, die in Halle und Fluegeln verteilt sind (Mitte x, Standhoehe, z, Radius, Art): Sperrt der Urwuchs den Boden, landet man nicht
# immer bei ihm auf der Terrasse. Die Orte lassen seine Beete, die Sprungfelder und die Pfeiler aus Phase 3 frei.
INSELN = [(-12, 8, -2, 3.5, 'blatt'), (12, 9, 6, 3.4, 'pilz'), (12, 8, -17, 3.5, 'blatt'), (-12, 9, -21, 3.4, 'pilz'), (-13, 9, 6, 3.4, 'blatt'), (12, 8, 15, 3.4, 'blatt'),
          (-34, 8, 1, 3.4, 'blatt'), (-24, 8, 1, 3.3, 'pilz'), (34, 8, 7, 3.4, 'pilz'), (31, 8, -15, 3.0, 'blatt'),
          (-6, 14, 1, 3.4, 'beet'), (6, 14, 2, 3.4, 'beet'), (7, 17, -19, 3.4, 'beet'), (12, 13, -10, 3.4, 'beet'), (-12, 12, 15, 3.4, 'beet')]
FELD_WINKEL = (180, 0, 0, 200, 180, 0, 180, 90, 0, 270, 180, 0, 0, 270, 180)   # hier liegt auf der Insel ihr Sprungfeld, meist aussen
PFEILER = [(0, -8), (0, 10), (2, -24)]                            # hier sollen in Phase 3 die Pfeiler stehen


def inselfelder():
    return [(x + 2 * runde(math.cos(math.radians(w))), y, z + 2 * runde(math.sin(math.radians(w)))) for (x, y, z, _, _), w in zip(INSELN, FELD_WINKEL)]


def inseln(b):
    X, Z = b.X, b.Z
    for n, (cx, y, cz, r, art) in enumerate(INSELN):
        d = np.hypot(X - cx, Z - cz)
        m = (d <= r) & b.innen
        b.raum(y, y + 3, lambda h: m, 'air')
        if art == 'beet':                                         # wie das Haengebeet: Schale aus Kupfer an drei Ketten
            b.schicht(y - 1, m, KUPFER)
            b.schicht(y - 1, d <= r - 0.9, BEET)
            b.schicht(y - 2, d <= r - 1.1, KUPFER, 'luft')
            for w in (30, 150, 270):
                x, z = runde(cx + (r - 0.5) * math.cos(math.radians(w + n * 40))), runde(cz + (r - 0.5) * math.sin(math.radians(w + n * 40)))
                oben = next((h for h in range(y + 3, FIRST + 2) if b.da(x, h, z) != 'air'), None)
                if oben is None:
                    continue
                b.quader(x, y, z, x, oben - 1, z, 'chain[axis=y]', 'luft')
            continue
        unten = int(b.H[runde(cx) + b.r, runde(cz) + b.r]) - 1
        s = 1 if n % 2 else -1
        if art == 'pilz':
            b.ast([(cx + s, unten, cz), (cx + s * 1.3, y * 0.5, cz + 0.4), (cx, y - 2, cz)], [1.3, 0.9, 1.1], 'mushroom_stem', 'luft')
            hut, tupfen = ('red_mushroom_block', 'white_wool') if n % 4 == 1 else ('brown_mushroom_block', 'mushroom_stem')
            b.schicht(y - 1, m, hut)
            b.schicht(y - 1, m & (rausch(X, 0, Z, 1.9, 80 + n) > 0.7), tupfen)
            b.schicht(y - 2, (d <= r + 0.9) & (d > r - 0.6) & b.innen, hut, 'luft')
            b.schicht(y - 2, d <= r - 0.6, 'shroomlight', 'luft')
        else:                                                     # Riesenblatt auf geschwungenem Stiel, mit Mittelrippe und Spitze
            w = math.radians(35 + 77 * n)
            c, t = math.cos(w), math.sin(w)
            laengs, quer = (X - cx) * c + (Z - cz) * t, -(X - cx) * t + (Z - cz) * c
            b.ast([(cx - c * 1.5, unten, cz - t * 1.5), (cx - c * 2.4, y * 0.55, cz - t * 2.4), (cx - c * 0.8, y - 2, cz - t * 0.8)], [0.9, 0.7, 0.7], 'lime_terracotta', 'luft')
            blatt = m | (np.abs(quer) <= 1.1 - 0.5 * (laengs - r)) & (laengs > 0) & (laengs <= r + 1.4) & b.innen
            b.schicht(y - 1, blatt, 'lime_terracotta')
            b.schicht(y - 1, m & (d <= r - 0.9), 'moss_block')
            b.schicht(y - 1, blatt & (np.abs(quer) <= 0.5), 'green_terracotta')
            b.schicht(y - 2, (d <= r - 1) & (np.abs(quer) <= 1.2), 'lime_terracotta', 'luft')
    for x, y, z in inselfelder():
        for i in (-1, 0, 1):
            for k in (-1, 0, 1):
                b.block(x + i, y - 1, z + k, 'red_mushroom_block' if (i + k) % 2 or (i == k == 0) else 'white_wool')
        b.block(x, y - 1, z, 'slime_block')


def aufgewuehlt(b):
    """Lockere Erde an allen Stellen, an denen der Urwuchs auftauchen kann: So sieht man vorher, wo es gefaehrlich wird."""
    for x, y, z in ERDE:
        d = np.hypot(b.X - x, b.Z - z) + 0.9 * (rausch(b.X, 0, b.Z, 1.8, 71) - 0.5)
        k = (d <= 2.7) & b.innen & ((b.a[:, y - 1 - b.unten, :] != 0) | (d <= 1.8))
        b.schicht(y - 1, k, Mix(('rooted_dirt', 44), ('coarse_dirt', 30), ('mud', 26), skala=1.6, fein=0.5))
        for h in range(0, 9):
            b.schicht(y + h, (np.abs(b.X - x) <= 1) & (np.abs(b.Z - z) <= 1) if h else d <= 2.3, 'air')


def knotenplatz(b):
    for x, y, z in KNOTEN:
        b.quader(x - 1, y, z - 1, x + 1, y + 1, z + 1, 'air')


def springpilze(b):
    for x, y, z in DUESEN:
        for i in (-1, 0, 1):
            for k in (-1, 0, 1):
                b.block(x + i, y - 1, z + k, 'red_mushroom_block' if (i + k) % 2 or (i == k == 0) else 'white_wool')
                b.quader(x + i, y, z + k, x + i, y + 3, z + k, 'air')
        b.block(x, y - 1, z, 'slime_block')


def zonen(b):
    """Dornen: Zelle fuer Zelle der Belag, ueber dem nichts steht."""
    X, Z = b.X, b.Z
    frei = lambda m, y: m & (b.a[:, y - 1 - b.unten, :] != 0) & (b.a[:, y + 1 - b.unten, :] == 0)
    feld = [((-13, -3, 5), b.tief & (X >= -20) & (X <= -6)), ((13, -3, 5), b.tief & (X >= 6) & (X <= 22)), ((-9, 1, -19), (X >= -15) & (X <= -4) & (Z >= -25) & (Z <= -13)),
            ((9, 1, -16), (X >= 4) & (X <= 15) & (Z >= -24) & (Z <= -10)), ((30, 1, 8), b.ost & (Z >= 2)), ((-11, 5, 27), b.halle & (X <= -5) & (Z >= 22)), ((11, 5, 27), b.halle & (X >= 5) & (Z >= 22)),
            ((-19, 9, -12), (X >= -20) & (X <= -18) & (Z >= -24) & (Z <= 0)), ((19, 9, -22), (X >= 18) & (X <= 20) & (Z >= -32) & (Z <= -12)), ((-30, 1, -7), b.west & (Z <= -4)), ((-10, 1, 13), b.halle & (X <= -4) & (Z >= 9) & (Z <= 19)),
            ((30, 1, -18), b.ost & (Z <= -13))]
    nah = np.logical_or.reduce([np.hypot(X - x, Z - z) <= 2 for x, _, z in DUESEN])
    b.punkte['dorn'] = [p for p, _ in feld]
    for i, ((_, y, _), m) in enumerate(feld):
        b.zonen['dorn%d' % i] = frei(m & ~nah & (rausch(X, 0, Z, 2.4, 61 + i) < 0.80), y)


def baue():
    b = Bau('urwuchs', 64, -8, 50, saat=23)
    raeume(b)
    draussen(b)
    giebel(b)
    b.leeren(ringsum(b.innen), -8, 33)
    boden(b)
    bruecke(b)
    waende(b)
    giebel(b)
    b.leeren(b.innen & (b.Z < S) & (b.Z > TERR + 1), 5, 11)
    terrasse(b)
    dach(b)
    pilz(b)
    baum(b)
    seerosen(b)
    galerie(b)
    stege(b)
    firststeg(b)
    wurzeln(b)
    blickfang(b)
    inseln(b)
    ranken(b)
    aufgewuehlt(b)
    knotenplatz(b)
    springpilze(b)
    b.gong(-30, 3)
    b.flaeche = b.innen
    b.leeren(b.innen & (np.abs(b.X) <= 1) & (b.Z >= -34) & (b.Z <= -30), 1, 6)
    b.fallen_fuellen(START, b.flaeche, [(x, z, y + 9) for x, y, z in DUESEN], 'moss_block', 24)
    b.wand(b.innen, -7, 38)
    b.punkte = {
        'start': [START], 'mitte': [(0, 1, -7)], 'auftritt': [(0, 5, 27)],
        'erde': ERDE,
        'knoten': KNOTEN, 'duese': DUESEN, 'ruhefeld': inselfelder(), 'insel': [p[:3] for p in INSELN],
    }
    zonen(b)
    b.kaesten['glas'] = [(-40, 3, -40, 40, 27, 34)]
    b.pfeiler_zuerst = PFEILER
    # Auf jeder Insel landet man gegenueber von ihrem Sprungfeld
    b.landung_zuerst = [(x + (x > fx) - (x < fx), y, z + (z > fz) - (z < fz)) for (x, y, z, _, _), (fx, _, fz) in zip(INSELN, inselfelder())]
    return b


def pruefe(b):
    ziele = {k: b.punkte[k] for k in ('erde', 'knoten', 'duese')}
    ziele.update(pilzhut=[(-30, 14, 9)], baumdeck=[(31, 14, 0)], ast=[(2, 14, 27)], westgalerie=[(-19, 9, 14)], ostgalerie=[(19, 9, 14), (19, 9, -22)], laufsteg=[(0, 9, -30)], becken=[(-31, -3, 9)], first=[(0, 19, -8), (0, 19, -22)], haengebeet=[(-8, 14, -23)], insel=[(x, y, z) for x, y, z, _, _ in INSELN])
    f = b.pruefe_wege(START, b.flaeche, ziele, [(x, z, y + 9) for x, y, z in DUESEN], fall=24)
    for x, y, z in b.punkte['erde']:
        zu = [(x + i, y + j, z + k) for i in (-1, 0, 1) for k in (-1, 0, 1) for j in range(0, 7) if b.da(x + i, y + j, z + k).split('[')[0] not in FLACH | {'air', 'water'}]
        if zu:
            f.append('erde %s verbaut: %s bei %s' % ((x, y, z), b.da(*zu[0]), zu[0]))
        if b.da(x, y - 1, z) == 'air':
            f.append('erde %s ohne Boden' % ((x, y, z),))
    for x, y, z in GROSS:
        zu = [(x + i, y + j, z + k) for i in range(-2, 3) for k in range(-2, 3) for j in range(0, 9) if b.da(x + i, y + j, z + k).split('[')[0] not in FLACH | {'air', 'water'}]
        if zu:
            f.append('erde %s zu eng fuer den gewachsenen Boss: %s bei %s' % ((x, y, z), b.da(*zu[0]), zu[0]))
    for i, (x, y, z) in enumerate(b.punkte['dorn']):
        n = int(b.zonen['dorn%d' % i].sum())
        if n < 18:
            f.append('Zone dorn%d hat nur %d Zellen' % (i, n))
    for x, y, z in b.landung_zuerst:
        if any((x + i, y, z + k) not in b.gut for i in (-1, 0, 1) for k in (-1, 0, 1)):
            f.append('kein Landeplatz auf der Insel bei %s' % ((x, y, z),))
    if len(b.zaehle('bell')) != 1:
        f.append('nicht genau eine Glocke')
    return f


ANSICHTEN = [('eingang', 0, 0, -32, 0, -8), ('halle', -3, 0, -16, -14, -16), ('zurueck', 0, 4, 22, 180, 2), ('west', -16, 4, -4, 62, 12), ('ost', 10, 2, -2, -78, -12), ('oben', 0, 54, -42, 0, 54),
             ('terrasse', -12, 4, 21, -60, -16), ('galerie', -19, 8, -26, -28, 6), ('hoch', 31, 13, 1, 96, 16), ('first', 0, 18, -20, 0, 22), ('haengebeet', -12, 13, -20, -120, 14), ('becken', -23, 0, -8, 40, 14)]
