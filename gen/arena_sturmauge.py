"""Das Wrackfeld im Auge des Sturms: ein losgerissener Hafenplatz, darueber haengen die Truemmer der Stadt in der Luft.

Ebenen (Standhoehe): Unterscholle (-5), Platz und Laderaum (1), Deck des Hecks (7), Steinbruecke und Haengebruecke (9), Achterdeck (11), Bug, Trittscholle,
Dachboden und Balkon des Leuchtturms (15), Baumscholle (18), Muehle (21), Galerie (22). Wege: Treppe um den Leuchtturm, Treppen im Heck, Haengebruecke vom Turm
zur Steinbruecke, Planken von dort auf den Bug, ins Haus und zur Muehle, eine Rah vom Achterdeck zum Balkon, dazu Aufwinde (Orte duese).
Die Wracks sind einzeln gezeichnet und werden mit versetzt() an ihren Platz gerueckt.
In der Mitte ist die Luft frei, dort fliegt das Auge. Orte schutz: unter Dach, wenn das Auge den Himmel stuerzen laesst. In Phase 2 reisst es das Dach weg (Kasten dach), in Phase 3 bricht die Steinbruecke
(Kasten bruecke). Wer auf ein Wrackteil faellt, den traegt der Wind, nur der Sturz ins Leere tut weh (SturmaugeArena).
Keine Blitzableiter verbauen (gehoeren den Spielern) und nur eine Glocke (jede weckt den Boss).
"""
from arenabau import *

STIMMUNG = (0x35525F, 0x5F8489, 0xC4C69F, 0xE6EEE4, 0.80, 175)
PFLASTER = Mix(('stone_bricks', 44), ('cobblestone', 22), ('andesite', 16), ('cracked_stone_bricks', 10), ('mossy_stone_bricks', 8), skala=4, fein=0.25)
KANTE = Mix(('polished_andesite', 70), ('stone_bricks', 30), skala=3)
GRUND = Verlauf(-9, -1, 'tuff', 'stone', 'stone', 'andesite', 'coarse_dirt', 'dirt', streu=0.3)
MAUER = Mix(('stone_bricks', 50), ('tuff_bricks', 26), ('cracked_stone_bricks', 14), ('mossy_stone_bricks', 10), skala=4)
RUMPF = Mix(('dark_oak_planks', 78), ('spruce_planks', 22), skala=3.5, fein=0.15)
DECK = Mix(('spruce_planks', 76), ('stripped_spruce_log[axis=z]', 24), skala=3, fein=0.3)
WEISS = Mix(('smooth_quartz', 50), ('calcite', 50), skala=5, fein=0.1)
ROT = Mix(('red_terracotta', 62), ('red_concrete', 38), skala=5, fein=0.1)
KUPFER = Mix(('waxed_oxidized_cut_copper', 66), ('waxed_weathered_cut_copper', 34), skala=3)
KISTE = Mix(('barrel[facing=up]', 50), ('spruce_planks', 30), ('stripped_spruce_log[axis=y]', 20), skala=1.5)

RAND = 41                                                         # so weit reicht der Kampfplatz nach jeder Seite
PLATZ = [(-12, -40), (13, -40), (20, -35), (18, -30), (25, -27), (22, -17), (27, -11), (27, 10), (22, 16), (20, 23), (12, 25), (10, 40), (-6, 40), (-9, 26), (-19, 25), (-18, 17), (-28, 14), (-24, 4),
         (-31, -2), (-31, -13), (-23, -17), (-27, -28), (-25, -36), (-14, -36)]
ALT = 51                                                          # Rastergroesse, in der die einzelnen Wracks gezeichnet sind (versetzt)
TURM = (0, 20)                                                    # Mitte des Leuchtturms
HECK_X, HECK_N, HECK_S = 18, -8, 13                               # Heck: Mittellinie, abgerissenes Ende im Norden, Spiegel im Sueden
BUG_Z, BUG_W, BUG_O = -19, -17, 6                                 # Bug: Mittellinie, abgerissenes Ende im Westen, Spitze im Osten
DUESEN = [(-28, 1, -8), (24, 1, -2), (29, 7, -6), (-35, 9, 6), (21, -5, 24), (-12, 1, -28), (6, 1, 23), (-21, 1, 10), (31, 11, 12), (-10, 9, 21), (-6, 9, -23)]
# So weit ruecken die Wracks gegenueber ihrer Zeichnung
V_TURM, V_HECK, V_BUG, V_HAUS, V_BRUECKE, V_BAUM = (2, 0, 13), (13, 0, 1), (-4, 0, -13), (13, 0, 1), (-13, 0, 0), (-13, 0, 0)


def um(p, v):
    return tuple(p[i] + v[i] for i in range(3))


def versetzt(b, fkt, v):
    """Zeichnet ein Wrack in seinem eigenen Raster und setzt es um v versetzt in die Arena."""
    t = Bau('teil', ALT, -22, 58, saat=31)
    fkt(t)
    x, y, z = np.nonzero(t.a)
    b.a[x - t.r + b.r + v[0], y + t.unten - b.unten + v[1], z - t.r + b.r + v[2]] = np.array([b.id(s) for s in t.palette])[t.a[x, y, z]]
    for n, k in t.kaesten.items():
        b.kaesten[n] = [um(q[:3], v) + um(q[3:], v) for q in k]


def vieleck(b, punkte, rauh=0.0, saat=0):
    """Maske eines Vielecks (x, z), rauh = so weit wackelt der Rand."""
    X = b.X + (rausch(b.X, 0, b.Z, 3, saat) - 0.5) * 2 * rauh
    Z = b.Z + (rausch(b.X, 7, b.Z, 3, saat + 1) - 0.5) * 2 * rauh
    drin = np.zeros(b.X.shape, bool)
    for (x0, z0), (x1, z1) in zip(punkte, punkte[1:] + punkte[:1]):
        if z0 != z1:
            drin ^= ((z0 > Z) != (z1 > Z)) & (X < x0 + (Z - z0) / (z1 - z0) * (x1 - x0))
    return drin


def strecke(b, p, q):
    """Abstand jeder Zelle zur Strecke p-q (x, z) und Lage darauf (0-1)."""
    d = np.array(q, float) - p
    t = np.clip(((b.X - p[0]) * d[0] + (b.Z - p[1]) * d[1]) / (d @ d), 0, 1)
    return np.hypot(b.X - p[0] - t * d[0], b.Z - p[1] - t * d[1]), t


def scholle(b, maske, y, dick, mat, saat=0):
    """Unterseite eines losgerissenen Stuecks: nach unten immer schmaler, mit Zacken."""
    m = np.pad(maske, 1)
    rand = np.zeros(m.shape)
    for _ in range(dick * 2):
        rand += m
        m = m & np.roll(m, 1, 0) & np.roll(m, -1, 0) & np.roll(m, 1, 1) & np.roll(m, -1, 1)
    rand = rand[1:-1, 1:-1]                                       # Zellen bis zum Rand
    tief = np.minimum(dick, rand * 0.9 + 1) * (0.55 + 0.9 * rausch(b.X, y, b.Z, 4.5, saat))
    b.raum(y - dick - 3, y - 1, lambda h: maske & (y - h <= tief), mat, 'luft')


# ---------------------------------------------------------------------------- der Platz

def platz(b):
    X, Z = b.X, b.Z
    m = vieleck(b, PLATZ, 1.5, 11)
    m |= (np.abs(X) <= 11) & (Z >= -40) & (Z <= -32) | (np.abs(X - 2) <= 7) & (Z >= 24) & (Z <= 40)
    # Risse vom Rand her, dazwischen bleibt der Platz verbunden
    for p, q, w in (((-31, 4), (-9, 1), 1.9), ((-17, -1), (-13, 8), 1.0), ((27, 14), (11, 8), 1.7), ((17, 10.5), (15, 18), 0.9), ((27, -21), (10, -14), 1.6), ((-24, -26), (-13, -17), 1.4), ((-13, 26), (-7, 16), 1.2)):
        d, t = strecke(b, p, q)
        m &= ~(d <= w * (1.15 - 0.75 * t) + 0.7 * (rausch(X, 0, Z, 2.2, 13) - 0.5))
    m &= ~((X >= 26) & (Z >= HECK_N + 2) & (Z <= HECK_S + 3))      # dort steckt das Heck
    b.platz = m
    scholle(b, m, 0, 9, GRUND, 17)
    b.schicht(0, m, PFLASTER)
    # Fahrspuren und Rinnen geben dem Pflaster Richtung
    b.schicht(0, m & (np.abs(X) == 5) & (Z < 24), KANTE)
    b.schicht(0, m & ((Z == -22) | (Z == -6) | (Z == 13)) & (np.abs(X) <= 22), KANTE)
    b.schicht(0, m & (np.abs(X) + np.abs(Z) <= 6), Mix(('polished_andesite', 50), ('tuff_bricks', 50), skala=2))
    innen = m & np.roll(m, 1, 0) & np.roll(m, -1, 0) & np.roll(m, 1, 1) & np.roll(m, -1, 1)
    b.schicht(0, m & ~innen & (rausch(X, 0, Z, 2, 19) > 0.42), Mix(('cobblestone', 50), ('coarse_dirt', 30), ('tuff', 20), skala=2))
    # Kaimauer am Eingang mit Pollern und Ketten
    for y in range(-7, 1):
        b.schicht(y, (np.abs(X) <= 12 - (y < -3)) & (Z >= -41) & (Z <= -40), MAUER if y else KANTE)
    for x in (-11, -6, 6, 11):
        b.block(x, 1, -40, 'polished_blackstone_wall')
        b.block(x, 2, -40, 'polished_blackstone_pressure_plate')
    for x in (-11, 11):
        b.quader(x, -6, -42, x, -1, -42, 'chain[axis=y]')


def ladung(b):
    """Was auf dem Platz steht: Deckung gegen Wind und Strahl."""
    # Ankerdenkmal
    x, z = -17, -14
    b.quader(x - 1, 1, z - 1, x + 1, 1, z + 1, 'polished_andesite')
    b.block(x, 2, z, 'chiseled_stone_bricks')
    b.quader(x, 3, z, x, 7, z, 'waxed_oxidized_copper')
    b.quader(x - 2, 6, z, x + 2, 6, z, 'waxed_oxidized_cut_copper')
    b.quader(x - 1, 3, z, x + 1, 3, z, 'waxed_oxidized_cut_copper')
    for s in (-1, 1):
        b.block(x + 2 * s, 3, z, 'waxed_oxidized_cut_copper')
        b.block(x + 3 * s, 4, z, 'waxed_oxidized_cut_copper')
        b.block(x + 3 * s, 5, z, 'waxed_weathered_cut_copper_slab[type=bottom]')
    b.block(x, 8, z, 'chain[axis=y]')

    def stapel(x, z, form):
        for i, zeile in enumerate(form):
            for j, h in enumerate(zeile):
                if h and b.da(x + j, 0, z + i) != 'air':
                    b.quader(x + j, 1, z + i, x + j, h, z + i, KISTE)
    for x, z, form in ((8, -19, [[2, 3, 1], [0, 2, 1]]), (8, 17, [[1, 2], [3, 1], [1, 0]]), (13, -10, [[1, 2, 0], [2, 1, 1]]), (-21, -21, [[3, 2, 0], [2, 3, 1], [0, 1, 1]]), (19, -25, [[1, 2, 2], [2, 3, 0]]),
                       (-6, 21, [[2, 1, 0], [1, 3, 2]]), (20, 4, [[2, 2], [1, 3]]), (-25, 12, [[1, 2], [2, 2]])):
        stapel(x, z, form)
    for x, y, z in ((9, 4, -19), (8, 4, 18), (-20, 4, -20)):
        if b.da(x, y - 1, z) != 'air':
            b.block(x, y, z, 'lantern')

    def ruine(x0, x1, z0, z1, h):
        """Ecke eines Lagerhauses: zwei Mauern mit Fenster und Rest vom Dach."""
        b.turm(1, h, (b.X >= x0) & (b.X <= x1) & (b.Z == z1) & b.platz, MAUER)
        b.turm(1, h - 1, (b.X == x0) & (b.Z >= z0) & (b.Z <= z1) & b.platz, MAUER)
        b.quader(x0 + 2, 2, z1, x0 + 3, 3, z1, 'air')
        b.block(x1, h, z1, 'air')
        b.block(x0, h - 1, z0, 'air')
        b.quader(x0, h + 1, z1, x0 + 1, h + 1, z1, 'spruce_slab[type=bottom]')
        stapel(x0 + 1, z1 - 2, [[1, 0], [2, 1]])
    ruine(-18, -11, 16, 20, 4)
    ruine(12, 19, -20, -16, 5)
    # Zwei Hafenkraene
    for x, z in ((15, -34), (-17, -25)):
        for i in (-1, 1):
            for k in (-1, 1):
                b.quader(x + i, 1, z + k, x + i, 8, z + k, 'stripped_spruce_log[axis=y]')
        b.quader(x - 1, 5, z - 1, x + 1, 5, z + 1, 'spruce_planks')
        b.quader(x - 2, 9, z - 1, x + 2, 9, z + 1, 'dark_oak_planks')
        b.block(x, 10, z, 'waxed_oxidized_copper')

    def stand(x0, z0, farbe, ware):
        for x in (x0, x0 + 4):
            for z in (z0, z0 + 2):
                if b.da(x, 0, z) != 'air':
                    b.quader(x, 1, z, x, 2, z, 'spruce_fence')
        for i in range(-1, 6):
            for k in range(-1, 4):
                b.block(x0 + i, 3 + (k in (0, 1, 2)), z0 + k, farbe if (i % 2) else 'white_wool')
        for i in range(1, 4):
            b.block(x0 + i, 1, z0 + (2 if ware else 0), 'barrel[facing=up]' if i % 2 else 'spruce_slab[type=top]')
        b.block(x0 + 1, 2, z0 + (2 if ware else 0), 'lantern')
    stand(19, 12, 'yellow_wool', 1)
    stand(-20, -9, 'red_wool', 0)
    stand(8, -29, 'cyan_wool', 1)
    # Diese beiden steigen in Phase 3 mit ihren Schollen auf: das Dach gegen den Himmelssturz
    stand(-4, 11, 'orange_wool', 1)
    stand(3, -14, 'light_blue_wool', 0)
    # Umgestuerzter Mast quer ueber den Platz
    b.ast([(-14, 1.4, 6), (-5, 1.6, 12)], [0.9, 0.8], 'stripped_spruce_wood[axis=x]')
    for x, z in ((-12, -30), (10, -24), (-3, 17), (16, -13), (-17, 6), (-8, -6)):
        if b.da(x, 0, z) != 'air' and b.da(x, 1, z) == 'air':
            b.quader(x, 1, z, x, 3, z, 'polished_blackstone_wall')
            b.block(x, 4, z, 'lantern')


# ---------------------------------------------------------------------------- das Schiff

def rumpf(b, s, q, s0, s1, breit, kiel, deck, riss, saat):
    """Rumpf entlang s (quer dazu q): hohl, am Ende s0 abgerissen. breit(s) = halbe Breite am Deck, kiel(s) = Unterkante."""
    n = b.leer3()
    W, K = breit(s), kiel(s)
    ab = s0 + riss * rausch(s * 0 + q * 1.0, 0, q * 0.0, 1.6, saat)
    for y in range(b.unten, deck + 1):
        w = W * np.clip((y - K + 1) / (deck - K + 1), 0, 1) ** 0.42
        zack = ab + 2.4 * (rausch(q, y, s * 0, 1.8, saat + 3) - 0.5) + 0.22 * (deck - y)
        n[:, y - b.unten, :] = (np.abs(q) <= w) & (y >= K) & (s <= s1) & (s >= zack)
    p = np.pad(n, 1)
    kern = p[2:, 1:-1, 1:-1] & p[:-2, 1:-1, 1:-1] & p[1:-1, 1:-1, 2:] & p[1:-1, 1:-1, :-2] & p[1:-1, :-2, 1:-1]
    # Das abgerissene Ende bleibt offen: Dort zaehlt nur, ob seitlich und unten noch Rumpf ist
    offen = np.repeat((s < s0 + riss + 2.5)[:, None, :], n.shape[1], 1)
    laengs = p[1:-1, 1:-1, 2:] & p[1:-1, 1:-1, :-2] if q is b.Z or (q[1, 0] == q[0, 0]) else p[2:, 1:-1, 1:-1] & p[:-2, 1:-1, 1:-1]
    kern |= n & offen & laengs & p[1:-1, :-2, 1:-1]
    x, y, z = np.nonzero(n & ~kern)
    b.fuell(x - b.r, y + b.unten, z - b.r, RUMPF)
    b.a[n & kern] = 0
    return n, kern


def heck(b):
    X, Z = b.X, b.Z
    s, q = Z.astype(float), (X - HECK_X).astype(float)
    breit = lambda s: 5.3 - 0.9 * np.clip((s - 6) / 7, 0, 1) ** 2
    n, kern = rumpf(b, s, q, HECK_N, HECK_S, breit, lambda s: np.full(s.shape, -5.0) + np.clip((s - 8) / 5, 0, 1) * 3, 6, 3.0, 41)
    lage = lambda y: n[:, y - b.unten, :]
    # Laderaum: Boden auf Hoehe des Platzes, darunter Ballast
    b.schicht(0, lage(0), DECK)
    b.schicht(-1, lage(-1) & kern[:, -1 - b.unten, :], 'gravel')
    # Zierband und Deck
    b.schicht(5, lage(5) & ~kern[:, 5 - b.unten, :], 'warped_planks')
    b.schicht(6, lage(6), DECK)
    b.schicht(6, lage(6) & (np.abs(q) >= 4.4), 'dark_oak_planks')
    # Spanten im Laderaum
    for z in (-3, 2, 7):
        for v in (-1, 1):
            for y in range(1, 6):
                m = lage(y) & (Z == z) & (np.sign(q) == v)
                if m.any():
                    x = X[m][np.argmax(np.abs(q[m]))] - v
                    b.block(x, y, z, 'stripped_dark_oak_log[axis=y]', 'luft')
        b.quader(HECK_X - 4, 5, z, HECK_X + 4, 5, z, 'stripped_dark_oak_log[axis=x]', 'luft')
    # Loch in der Bordwand: Eingang vom Platz
    d = lambda y: (np.abs(Z + 1.5) + 0.8 * np.abs(y - 2) <= 3.6) & (X <= HECK_X - 2) & (X >= HECK_X - 6)
    b.raum(1, 4, lambda y: d(y) & lage(y), 'air')
    b.schicht(0, (X >= 12) & (X <= HECK_X - 2) & (Z >= -5) & (Z <= 2), Mix(('spruce_planks', 60), ('cobblestone', 40), skala=2), 'luft')
    # Treppe an Deck, darueber die Luke
    for k in range(6):
        b.quader(20, 1 + k, 5 - k, 21, 1 + k, 5 - k, 'spruce_stairs[facing=north,half=bottom]')
        b.quader(20, 2 + k, 5 - k, 21, 4 + k, 5 - k, 'air')
        if k:
            b.quader(20, k, 5 - k, 21, k, 5 - k, 'spruce_planks')
    b.quader(20, 6, 1, 21, 6, 3, 'air')
    b.quader(19, 7, 1, 19, 7, 3, 'dark_oak_fence')
    # Ladung
    for x, y, z in ((15, 1, 8), (15, 2, 8), (16, 1, 9), (20, 1, 9), (19, 1, 10), (19, 2, 10), (17, 1, 10)):
        b.block(x, y, z, KISTE, 'luft')
    b.block(18, 4, 6, 'lantern[hanging=true]')
    b.block(18, 4, -2, 'lantern[hanging=true]')
    # Kajuete und Achterdeck
    kaj = (np.abs(q) <= breit(s) - 0.3) & (Z >= 7) & (Z <= HECK_S)
    rand = kaj & ((np.abs(q) > breit(s) - 1.3) | (Z == 7) | (Z == HECK_S))
    b.turm(7, 9, rand, RUMPF)
    b.schicht(9, rand, 'warped_planks')
    b.schicht(10, (np.abs(q) <= breit(s) + 0.4) & (Z >= 6) & (Z <= HECK_S + 1), DECK)
    b.schicht(10, (np.abs(q) <= breit(s) + 0.4) & (np.abs(q) > breit(s) - 0.7) & (Z >= 6) & (Z <= HECK_S + 1), 'dark_oak_planks')
    b.quader(HECK_X, 7, 7, HECK_X, 8, 7, 'air')
    for x in (HECK_X - 2, HECK_X + 2):
        b.block(x, 8, 7, 'yellow_stained_glass')
        b.quader(x, 7, HECK_S, x, 8, HECK_S, 'yellow_stained_glass')
    b.quader(HECK_X, 7, HECK_S, HECK_X, 8, HECK_S, 'yellow_stained_glass')
    b.block(HECK_X - 2, 9, 9, 'lantern[hanging=true]')
    b.block(HECK_X + 2, 9, 11, 'lantern[hanging=true]')
    b.block(HECK_X + 3, 7, 11, 'cartography_table')
    b.block(HECK_X - 3, 7, 11, 'bookshelf')
    b.block(HECK_X - 3, 8, 11, 'bookshelf')
    for x in (14, 15, 21, 22):                                    # Treppen aufs Achterdeck
        for k in range(4):
            b.quader(x, 7, 2 + k, x, 7 + k, 2 + k, 'spruce_planks')
            b.block(x, 7 + k, 2 + k, 'spruce_stairs[facing=south,half=bottom]')
    b.quader(21, 7, 2, 21, 10, 5, 'air')                          # rechts nur eine Bahn, daneben ist die Luke
    # Reling: nach aussen geschlossen, zum Platz hin lueckig
    for z in range(-6, 2):
        if z % 3 != 1:
            x = HECK_X + int(breit(np.array([float(z)]))[0])
            b.block(x, 7, z, 'dark_oak_fence', 'luft')
    for z in range(6, HECK_S + 2):
        for v in (-1, 1):
            x = HECK_X + v * int(breit(np.array([float(z)]))[0] + 0.4)
            if b.da(x, 10, z) != 'air' and not (v < 0 and z in (8, 9, 12, 13)):
                b.block(x, 11, z, 'dark_oak_fence')
    for x in range(HECK_X - 4, HECK_X + 5):
        if b.da(x, 10, HECK_S + 1) != 'air' and x > HECK_X - 2:
            b.block(x, 11, HECK_S + 1, 'dark_oak_fence')
    for x in (HECK_X - 3, HECK_X, HECK_X + 3):
        b.block(x, 9, HECK_S + 1, 'waxed_copper_block' if x == HECK_X else 'dark_oak_planks')
    b.block(HECK_X + 4, 12, HECK_S + 1, 'lantern')
    b.block(HECK_X, 12, HECK_S + 1, 'lantern')
    # Steuerrad und Maststumpf
    b.block(HECK_X, 11, 8, 'dark_oak_fence')
    b.block(HECK_X, 12, 8, 'waxed_copper_trapdoor[facing=north,half=bottom,open=true]')
    b.quader(HECK_X, 7, -2, HECK_X, 14, -2, 'stripped_spruce_log[axis=y]')
    for i, k in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        b.block(HECK_X + i, 7, -2 + k, 'spruce_trapdoor[facing=%s,half=bottom,open=false]' % {(-1, 0): 'west', (1, 0): 'east', (0, -1): 'north', (0, 1): 'south'}[(i, k)])
    b.quader(HECK_X - 3, 12, -2, HECK_X + 3, 12, -2, 'stripped_spruce_log[axis=x]')
    # Segelfetzen
    for x, h in ((15, 8), (16, 9), (17, 10), (19, 10), (20, 9), (21, 10)):
        b.quader(x, h, -2, x, 11, -2, 'white_wool' if x % 2 else 'light_gray_wool')


def bug(b):
    X, Z = b.X, b.Z
    s, q = X.astype(float), (Z - BUG_Z).astype(float)
    breit = lambda s: 5.2 * np.sqrt(np.clip((BUG_O + 0.6 - s) / 11, 0, 1)) ** 1.15
    kiel = lambda s: 5.0 + 5.5 * np.clip((s + 4) / 10, 0, 1) ** 2
    n, kern = rumpf(b, s, q, BUG_W, BUG_O, breit, kiel, 14, 3.5, 57)
    lage = lambda y: n[:, y - b.unten, :]
    b.schicht(13, lage(13) & ~kern[:, 13 - b.unten, :], 'warped_planks')
    b.schicht(14, lage(14), Mix(('spruce_planks', 76), ('stripped_spruce_log[axis=x]', 24), skala=3, fein=0.3))
    b.schicht(14, lage(14) & (np.abs(q) > breit(s) - 1), 'dark_oak_planks')
    # Vorschiff: eine Stufe hoeher
    vorn = lage(14) & (X >= 0)
    b.schicht(15, vorn, RUMPF)
    b.schicht(16, vorn & (X >= 1), DECK)
    b.schicht(16, vorn & (X >= 1) & (np.abs(q) > breit(s) - 1), 'dark_oak_planks')
    for z in (-21, -20, -18, -17):
        b.block(0, 15, z, 'spruce_stairs[facing=east,half=bottom]')
        b.block(-1, 15, z, 'air')
    b.block(1, 16, -19, 'dark_oak_planks')
    # Bugspriet und Galionsfigur: ein Seepferd aus Kupfer
    for i, x in enumerate(range(6, 10)):
        b.block(x, 15, BUG_Z, 'stripped_dark_oak_log[axis=x]')
    b.quader(7, 12, BUG_Z, 7, 14, BUG_Z, 'waxed_cut_copper')
    b.block(8, 14, BUG_Z, 'waxed_copper_block')
    b.block(6, 11, BUG_Z, 'waxed_cut_copper')
    b.block(7, 11, BUG_Z, 'waxed_exposed_cut_copper_slab[type=top]')
    # Reling nach Norden, Laternen
    for x in range(BUG_W + 6, 1):
        w = int(breit(np.array([float(x)]))[0])
        if x % 4 and b.da(x, 14, BUG_Z - w) != 'air':
            b.block(x, 15, BUG_Z - w, 'dark_oak_fence')
    b.quader(-9, 15, BUG_Z, -9, 19, BUG_Z, 'stripped_spruce_log[axis=y]')
    b.block(-9, 20, BUG_Z, 'spruce_slab[type=bottom]')
    b.block(-8, 18, BUG_Z, 'spruce_fence')
    b.block(-8, 17, BUG_Z, 'lantern[hanging=true]')
    # Ankerkette ueber dem Kai
    b.quader(4, 5, BUG_Z - 4, 4, 13, BUG_Z - 4, 'chain[axis=y]', 'luft')
    for x, y in ((4, 4), (4, 3), (3, 3), (5, 3), (2, 4), (6, 4)):
        b.block(x, y, BUG_Z - 4, 'waxed_weathered_cut_copper')
    # Licht unter dem Rumpf, dort kommen die Spieler an
    for x, z in ((-6, -21), (-1, -17), (-11, -18)):
        for y in range(4, 14):
            if b.da(x, y, z) != 'air':
                b.block(x, y - 1, z, 'lantern[hanging=true]')
                break


# ---------------------------------------------------------------------------- Leuchtturm

def leuchtturm(b):
    X, Z = b.X, b.Z
    cx, cz = TURM
    dx, dz = np.abs(X - cx), np.abs(Z - cz)
    a, k = np.maximum(dx, dz), np.minimum(dx, dz)
    turm = (a <= 3) & (dx + dz <= 5)
    haut = turm & ((a == 3) | (dx + dz == 5))
    b.turm(1, 3, turm & haut, MAUER)
    for y in range(4, 27):
        b.schicht(y, haut, ROT if (y - 4) // 4 % 2 == 0 else WEISS)
    b.schicht(3, (a <= 3) & (dx + dz <= 5), MAUER)
    ring = (a <= 5) & ~turm
    # Auflager unter den Absaetzen
    def konsole(y, m):
        b.schicht(y - 1, m & (a == 4), 'stripped_dark_oak_log[axis=y]', 'luft')
    # Lauf 1 im Osten nach Sueden (1 auf 8), Absatz im Sueden, Lauf 2 im Westen nach Norden (8 auf 15), Lauf 3 wieder im Osten (15 auf 22)
    def lauf(xs, y0, vor, richtung):
        for i in range(7):
            y, z = y0 + i, (cz - 3 + i) if vor > 0 else (cz + 3 - i)
            for x in xs:
                b.block(x, y, z, 'spruce_stairs[facing=%s,half=bottom]' % richtung)
                b.block(x, y - 1, z, 'spruce_stairs[facing=%s,half=top]' % ('north' if vor > 0 else 'south'), 'luft')
            aussen = max(xs, key=abs)
            aussen += 1 if aussen > 0 else -1
            b.block(aussen, y, z, 'dark_oak_planks')
            if i not in (2, 5):
                b.block(aussen, y + 1, z, 'spruce_fence')
    lauf((cx + 4, cx + 5), 1, 1, 'south')
    s = ring & (Z >= cz + 4)
    b.schicht(7, s | (np.abs(X - cx) == 6) & (Z >= cz + 4) & (Z <= cz + 5), 'spruce_planks')
    konsole(7, s)
    lauf((cx - 4, cx - 5), 8, -1, 'north')
    balkon = (np.abs(X - cx) <= 6) & (Z >= cz - 7) & (Z <= cz - 4)
    b.schicht(14, balkon, 'spruce_planks')
    b.schicht(14, balkon & ((np.abs(X - cx) == 6) | (Z == cz - 7)), 'dark_oak_planks')
    for x in (-5, -1, 3):
        for i in range(4):
            b.block(cx + x + 1, 13 - i, cz - 6 + i, 'stripped_dark_oak_log[axis=y]', 'luft')
    for x in range(-6, 7):
        if x % 4 == 2:
            b.block(cx + x, 15, cz - 7, 'dark_oak_fence')
    b.block(cx - 6, 15, cz - 5, 'lantern')
    lauf((cx + 4, cx + 5), 15, 1, 'south')
    gal = (a <= 5) & ~turm
    b.schicht(21, gal | haut, 'smooth_stone')
    b.schicht(21, (a == 6) & (k <= 4), 'waxed_oxidized_cut_copper')
    b.schicht(20, (a == 5) & (k <= 4), 'stone_brick_stairs[facing=north,half=top]', 'luft')
    b.quader(cx + 4, 21, cz, cx + 5, 21, cz + 2, 'air')
    b.quader(cx + 4, 22, cz, cx + 5, 24, cz + 2, 'air')
    for i in range(7):
        b.quader(cx + 4, 16 + i, cz - 3 + i, cx + 5, 18 + i, cz - 3 + i, 'air')
        b.quader(cx + 4, 2 + i, cz - 3 + i, cx + 5, 4 + i, cz - 3 + i, 'air')
        b.quader(cx - 5, 9 + i, cz + 3 - i, cx - 4, 11 + i, cz + 3 - i, 'air')
    b.quader(cx + 4, 21, cz + 3, cx + 5, 21, cz + 3, 'spruce_stairs[facing=south,half=bottom]')
    zaun = (a == 6) & (k <= 4) & ((X + Z) % 5 != 0)
    b.schicht(22, zaun, 'iron_bars')
    # Laternenhaus
    b.turm(22, 26, (a <= 2) & (k <= 2), 'air')
    b.turm(22, 26, haut, 'air')
    b.turm(22, 25, (a == 2) & (k < 2), 'white_stained_glass')
    b.turm(22, 25, (a == 2) & (k == 2), 'waxed_oxidized_cut_copper')
    b.turm(22, 25, a <= 1, Mix(('ochre_froglight[axis=y]', 70), ('shroomlight', 30), skala=2))
    for i, w in enumerate((4, 3, 2, 1, 0)):
        b.schicht(26 + i, (a <= w) & (dx + dz <= w + max(1, w - 1)), KUPFER)
    b.block(cx, 31, cz, 'end_rod[facing=up]')
    # Tuer und Fenster
    b.quader(cx, 1, cz - 3, cx, 2, cz - 3, 'spruce_planks')
    b.block(cx, 3, cz - 3, 'lantern[hanging=true]') if b.da(cx, 4, cz - 3) == 'air' else None
    b.quader(cx, 15, cz - 3, cx, 16, cz - 3, 'spruce_planks')
    for y in (6, 11, 18):
        for x, z in ((cx - 3, cz), (cx, cz + 3), (cx + 3, cz)):
            b.block(x, y, z, 'yellow_stained_glass')
            b.block(x + (cx > x) - (cx < x), y, z + (cz > z) - (cz < z), 'ochre_froglight[axis=y]')


# ---------------------------------------------------------------------------- Bruecken

def steinbruecke(b):
    X, Z = b.X, b.Z
    x0, x1, z0, z1 = -25, -19, -21, 17
    breit = (X >= x0) & (X <= x1)
    pfeiler = (-14, -2, 10)
    for z in range(z0, z1 + 1):
        d = min(abs(z - p) for p in pfeiler)                       # 0 am Pfeiler, 6 in der Mitte des Bogens
        unter = 7 - max(0, (5.2 - d)) * 1.15 if d > 1 else -7 + abs((z * 7) % 5 - 2)
        b.turm(int(math.ceil(unter)), 8, breit & (Z == z), MAUER)
        if d > 1:
            b.schicht(int(math.ceil(unter)), breit & (Z == z) & ((X == x0) | (X == x1)), 'polished_andesite')
    weg = breit & (X > x0) & (X < x1) & (Z >= z0) & (Z <= z1)
    b.schicht(8, weg, PFLASTER)
    b.schicht(8, weg & (X == -22), KANTE)
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            offen = x == x1 and (-11 <= z <= -6 or 3 <= z <= 4 or 9 <= z <= 12)    # Landestellen fuer die Aufwinde
            if not offen:
                b.block(x, 9, z, 'stone_brick_wall' if (z + 1) % 4 else 'chiseled_stone_bricks')
    for x, z in ((x0, -11), (x0, 1), (x1, 9), (x1, -3)):
        b.block(x, 9, z, 'chiseled_stone_bricks')
        b.quader(x, 10, z, x, 11, z, 'polished_blackstone_wall')
        b.block(x, 12, z, 'lantern')
    # Abgerissene Enden
    b.raum(2, 9, lambda y: breit & (Z == z1) & (rausch(X, y, Z, 1.7, 63) > 0.52), 'air')
    b.raum(2, 9, lambda y: breit & (Z == z0) & (rausch(X, y, Z, 1.7, 64) > 0.60), 'air')
    b.kaesten['bruecke'] = [(x0, 2, -9, x1, 12, -6)]


def haengebruecke(b):
    """Vom unteren Absatz des Leuchtturms zur Steinbruecke, durchhaengend."""
    p, q = np.array([-4.0, 37.0]), np.array([-33.0, 10.5])
    d, t = strecke(b, p, q)
    y = np.round(7 + 1.0 * t - 3.0 * 4 * t * (1 - t)).astype(int)
    n = (q - p) / np.linalg.norm(q - p)
    quer = (b.X - p[0]) * -n[1] + (b.Z - p[1]) * n[0]
    m = (np.abs(quer) <= 1.6) & (d <= 1.7) & (b.X <= -4)
    for h in range(4, 9):
        b.schicht(h, m & (y == h) & (np.abs(quer) <= 1.25), Mix(('spruce_planks', 70), ('stripped_spruce_wood[axis=y]', 30), skala=1.2, fein=0.6), 'luft')
    rand = (np.abs(quer) > 1.25) & (np.abs(quer) <= 2.1) & (d <= 2.2) & (b.X <= -5) & (b.X >= -31)
    for h in range(4, 9):
        b.schicht(h, rand & (y == h), 'dark_oak_planks', 'luft')
        b.schicht(h + 1, rand & (y == h) & ((b.X + b.Z) % 3 != 0), 'spruce_fence', 'luft')


def planken(b, p, q, breit, mat):
    """Gerader Steg aus Planken von p nach q (x, y des Belags, z), steigt in ganzen Stufen."""
    d, t = strecke(b, (p[0], p[2]), (q[0], q[2]))
    y = np.round(p[1] + (q[1] - p[1]) * t).astype(int)
    m = d <= breit
    for h in range(min(p[1], q[1]), max(p[1], q[1]) + 1):
        b.schicht(h, m & (y == h), mat, 'luft')
        for k in (1, 2, 3):                                       # Kopffreiheit
            weg = m & (y == h) & (d <= breit - 0.4)
            b.schicht(h + k, weg, 'air')
    return m


# ---------------------------------------------------------------------------- Haus und Scholle

def haus(b):
    """Dachstuhl eines Hauses. Der Boden bleibt, das Dach fliegt in Phase 2 davon."""
    X, Z = b.X, b.Z
    x0, x1, z0, z1, y = 9, 21, -24, -11, 14
    m = (X >= x0) & (X <= x1) & (Z >= z0) & (Z <= z1)
    zacke = rausch(X, 0, Z, 2.2, 71)
    boden = m & ~((X <= x0 + 1) & (Z >= -14) & (zacke > 0.45)) & ~((X >= x1 - 1) & (Z >= -13))
    b.schicht(y, boden, Mix(('oak_planks', 60), ('spruce_planks', 40), skala=3, fein=0.2))
    b.schicht(y - 1, boden & ((X - x0) % 4 == 0), 'stripped_oak_log[axis=z]')
    # Rest der Mauern des unteren Stocks haengt noch daran
    wand = m & ((X == x0) | (X == x1) | (Z == z0) | (Z == z1)) & boden
    b.raum(9, y - 1, lambda h: wand & (rausch(X, h, Z, 3.2, 72) > 0.24 + 0.09 * (y - h)), Mix(('white_terracotta', 60), ('calcite', 40), skala=4))
    b.raum(9, y - 1, lambda h: wand & (((X - x0) % 6 == 0) & ((Z == z0) | (Z == z1)) | ((Z - z0) % 6 == 0) & ((X == x0) | (X == x1))) & (b.a[:, h - b.unten, :] != 0), 'stripped_dark_oak_log[axis=y]')
    b.schicht(y, wand, 'dark_oak_planks')
    # Giebel im Osten und Westen, Dach aus Kupfer
    first = (z0 + z1) / 2
    dach = lambda h: np.abs(Z - first) - (6.6 - (h - y - 1))      # 0 = auf der Dachflaeche
    gross = (X >= x0 - 1) & (X <= x1 + 1)
    for h in range(y + 1, y + 9):
        fl = gross & (dach(h) >= 0) & (dach(h) < 1)
        riss = (Z > first) & (X < 17) & (zacke > 0.12) | (Z > first) & (X >= 17) & (rausch(X, h, Z, 2.3, 74) > 0.62)
        b.schicht(h, fl & ~riss & (Z < first), 'waxed_oxidized_cut_copper_stairs[facing=south,half=bottom]')
        b.schicht(h, fl & ~riss & (Z > first), 'waxed_oxidized_cut_copper_stairs[facing=north,half=bottom]')
        b.schicht(h, fl & riss & ((X - x0) % 4 == 0), 'stripped_oak_log[axis=z]')
        g = (dach(h) < 0) & ((X == x0) | (X == x1)) & m
        b.schicht(h, g & (X == x1), 'white_terracotta')
        b.schicht(h, g & (X == x0) & (Z < first - 1), 'white_terracotta')
    b.schicht(y + 8, gross & (np.abs(Z - first) < 0.6), 'waxed_oxidized_cut_copper')
    b.quader(x1, y + 2, -19, x1, y + 3, -16, 'yellow_stained_glass')
    # Schornstein
    b.quader(18, y + 1, -22, 19, y + 9, -21, 'bricks')
    b.quader(18, y - 5, -22, 19, y - 1, -21, 'bricks')
    b.block(18, y + 10, -22, 'brick_wall')
    # Moebel
    b.block(12, y + 1, -21, 'chest[facing=south]')
    b.block(13, y + 1, -21, 'barrel[facing=up]')
    b.block(13, y + 2, -21, 'lantern')
    b.block(20, y + 1, -14, 'hay_block[axis=y]')
    b.block(20, y + 1, -15, 'hay_block[axis=x]')
    b.block(20, y + 2, -15, 'hay_block[axis=y]')
    b.kaesten['dach'] = [(x0 - 1, y + 2, z0 - 1, x1 + 1, y + 11, z1 + 1), (x0 - 1, y + 1, z0 - 1, x1 + 1, y + 1, z0 - 1), (x0 - 1, y + 1, z1 + 1, x1 + 1, y + 1, z1 + 1)]


def baumscholle(b):
    X, Z = b.X, b.Z
    y = 17
    m = vieleck(b, [(-19, 7), (-15, 4), (-10, 5), (-8, 9), (-7, 13), (-10, 16), (-15, 17), (-19, 13)], 0.9, 81)
    scholle(b, m, y, 6, Mix(('dirt', 46), ('coarse_dirt', 24), ('rooted_dirt', 16), ('stone', 14), skala=2.5), 82)
    b.schicht(y, m, Mix(('grass_block', 82), ('coarse_dirt', 18), skala=3, fein=0.15))
    # Wurzeln haengen heraus
    for x, z in ((-16, 8), (-11, 13), (-13, 15), (-17, 12), (-10, 8)):
        for k in range(1, 12):
            if b.da(x, y - k, z) == 'air':
                b.quader(x, y - k - 2, z, x, y - k, z, 'hanging_roots' if (x + z) % 2 else 'mangrove_roots')
                break
    # Vom Wind gebeugter Baum, die Krone weht nach Osten
    fuss = np.array([-16.0, 18, 13])
    b.ast([fuss, fuss + (0.4, 3, -0.4), fuss + (2.4, 5.4, -1.4), fuss + (6, 7.2, -2.2)], [1.1, 0.8, 0.65, 0.45], 'oak_wood')
    for i, k in ((-1, 0), (1, 0), (0, 1), (0, -1)):
        b.block(fuss[0] + i, 18, fuss[2] + k, 'oak_wood', 'luft')
    for p, r in (((3.4, 7.4, -1.6), (2.4, 1.3, 2.2)), ((6.4, 8.2, -2.4), (2.6, 1.4, 2.3)), ((9.2, 8.6, -2.8), (2.0, 1.0, 1.8)), ((11.4, 8.4, -3.2), (1.2, 0.7, 1.0))):
        b.ellipse(fuss + p, r, 'oak_leaves[persistent=true,distance=1]', 'luft', rauh=0.22, saat=int(p[0] * 10))
    for x, z in ((-12, 7), (-10, 11), (-14, 9), (-12, 14), (-9, 13)):
        if b.da(x, y, z) == 'grass_block':
            b.block(x, y + 1, z, 'short_grass', 'luft')


def muehle(b):
    """Eine Windmuehle auf ihrem Huegel, hoch ueber dem Platz: Sie steht still, das Tuch ist zerfetzt."""
    X, Z = b.X, b.Z
    cx, cz, y = -22, -9, 20
    m = vieleck(b, [(-28, -13), (-22, -16), (-15, -14), (-13, -8), (-16, -3), (-22, -2), (-28, -5)], 0.9, 84)
    scholle(b, m, y, 7, Mix(('dirt', 46), ('coarse_dirt', 24), ('rooted_dirt', 16), ('stone', 14), skala=2.5), 85)
    b.schicht(y, m, Mix(('grass_block', 82), ('coarse_dirt', 18), skala=3, fein=0.15))
    b.schicht(y, m & (np.abs(Z + 9) <= 1) & (X > cx), 'dirt_path')
    ax, az = np.abs(X - cx), np.abs(Z - cz)
    for i in range(10):                                           # achteckig, nach oben schmaler
        w = 3 if i < 5 else 2
        haut = (np.maximum(ax, az) == w) & (ax + az <= w + w - 1)
        b.schicht(y + 1 + i, haut, Mix(('white_terracotta', 60), ('calcite', 40), skala=4) if i % 5 else 'stripped_dark_oak_log[axis=y]')
        b.schicht(y + 1 + i, (np.maximum(ax, az) < w), 'air')
    b.schicht(y + 6, np.maximum(ax, az) <= 2, 'spruce_planks')
    b.quader(cx + 3, y + 1, cz, cx + 3, y + 2, cz, 'air')
    for i, w in enumerate((3, 2, 2, 1, 0)):
        b.schicht(y + 11 + i, (np.maximum(ax, az) <= w) & (ax + az <= 2 * w - (w > 1)), KUPFER)
    b.block(cx, y + 3, cz, 'lantern')
    b.quader(cx, y + 4, cz, cx, y + 5, cz, 'chain[axis=y]')
    # Fluegel nach Osten, schraeg stehen geblieben
    nx, ny = cx + 4, y + 9
    b.quader(cx + 2, ny, cz, nx, ny, cz, 'stripped_dark_oak_log[axis=x]')
    for w in (25, 115, 205, 295):
        dy, dz = math.sin(math.radians(w)), math.cos(math.radians(w))
        b.linie((nx, ny, cz), (nx, ny + dy * 9, cz + dz * 9), 'stripped_spruce_wood[axis=y]')
        for k in range(3, 10):
            for q in (1, 2):
                if (k * 7 + q * 3 + w) % 5:
                    b.block(nx, ny + dy * k + dz * q, cz + dz * k - dy * q, 'white_wool' if (k + q) % 3 else 'light_gray_wool', 'luft')


def unterscholle(b):
    """Ein Stueck Kai, das tiefer haengt (Standhoehe -5): Steg, Faesser und ein gestrandetes Boot."""
    X, Z = b.X, b.Z
    y = -6
    m = vieleck(b, [(14, 26), (18, 21), (25, 20), (31, 24), (30, 31), (24, 35), (17, 33)], 1.0, 87)
    scholle(b, m, y, 5, GRUND, 88)
    b.schicht(y, m, PFLASTER)
    b.schicht(y, m & (np.abs(X - 24) <= 1), 'spruce_planks')
    for x, z in ((17, 28), (29, 26), (24, 33)):
        b.quader(x, y + 1, z, x, y + 3, z, 'stripped_spruce_log[axis=y]')
        b.block(x, y + 4, z, 'lantern')
    for x, z, h in ((27, 28, 2), (28, 28, 1), (27, 29, 1), (19, 31, 1), (20, 31, 2)):
        b.quader(x, y + 1, z, x, y + h, z, KISTE)


def trittscholle(b):
    """Zwischen Bug und Haus haengt ein Rest Kaimauer mit einer Laterne."""
    m = vieleck(b, [(9, -31), (14, -32), (17, -28), (15, -24), (10, -25)], 0.7, 89)
    scholle(b, m, 14, 4, GRUND, 90)
    b.schicht(14, m, PFLASTER)
    b.quader(15, 15, -29, 15, 17, -29, 'polished_blackstone_wall')
    b.block(15, 18, -29, 'lantern')
    b.quader(11, 15, -30, 12, 16, -30, MAUER)


# Breite Bruchstuecke auf halber Hoehe und oben (Vieleck, Standhoehe): Dort wird gekaempft, wenn das Auge die Ebene wechselt.
# Zwischen ihnen und den Wracks bleibt je eine Luecke, in die das Auge passt: Man erreicht es von beiden Seiten.
STUECKE = {'speicher': ([(-14, -22), (-9, -25), (2, -24.5), (2, -18), (-4, -15), (-13, -15)], 9),
           'pfeiler': ([(-27, -5), (-17, -4), (-16, 2), (-18, 6), (-24, 6), (-27, 3)], 9),
           'anleger': ([(-13, 18), (-4, 17.5), (3, 18), (3, 23), (-3, 25), (-12, 24)], 9),
           'heuboden': ([(17, 0), (22, -2.6), (29, -2), (31, 4), (28, 9), (19, 9.4)], 18),
           'garten': ([(-22, 25), (-17, 22.5), (-11.6, 25), (-11.6, 32), (-16, 34), (-21, 32)], 16)}


def bruchstuecke(b):
    X, Z = b.X, b.Z
    erde = Mix(('dirt', 46), ('coarse_dirt', 24), ('rooted_dirt', 16), ('stone', 14), skala=2.5)
    b.stuecke = {}
    for i, (n, (p, stand)) in enumerate(STUECKE.items()):
        m = vieleck(b, p, 0.7, 101 + 2 * i)
        b.stuecke[n] = m
        gruen = stand > 12
        scholle(b, m, stand - 1, 3, erde if gruen else GRUND, 120 + i)
        b.schicht(stand - 1, m, Mix(('grass_block', 80), ('coarse_dirt', 20), skala=3, fein=0.15) if gruen else PFLASTER)

    def steht(x, y, z, *stapel):
        """Setzt Bloecke uebereinander, wenn darunter Boden ist."""
        if b.da(x, y - 1, z) != 'air':
            for k, s in enumerate(stapel):
                b.block(x, y + k, z, s)

    def dach(x0, x1, z0, z1, y, mat):
        """Pultdach auf vier Pfosten."""
        for x in (x0, x1):
            for z in (z0, z1):
                steht(x, y, z, 'stripped_spruce_log[axis=y]', 'stripped_spruce_log[axis=y]', 'stripped_spruce_log[axis=y]')
        b.quader(x0 - 1, y + 3, z0 - 1, x1 + 1, y + 3, z1 + 1, mat)
        b.quader(x0, y + 4, z0, x1, y + 4, z0 + 1, mat)
    # Speicher: Ecke eines Lagerhauses mit Kisten
    b.schicht(8, b.stuecke['speicher'] & (X <= -9) & (Z >= -19), 'spruce_planks')
    for x in range(-13, -8):
        steht(x, 9, -16, *['tuff_bricks'] * (4 if x < -11 else 2 if x < -9 else 1))
    for z in range(-19, -16):
        steht(-13, 9, z, *['tuff_bricks'] * (3 if z > -18 else 1))
    for x, z, h in ((-11, -17, 2), (-10, -17, 1), (-12, -18, 1), (-3, -17, 1)):
        steht(x, 9, z, *['barrel[facing=up]'] * h)
    steht(-8, 9, -24, 'polished_blackstone_wall', 'polished_blackstone_wall', 'lantern')
    # Pfeiler: ein Stueck der Steinbruecke mit Resten der Bruestung
    b.schicht(8, b.stuecke['pfeiler'] & (np.abs(Z - 1) <= 1), KANTE)
    for x, z, h in ((-24, 5, 2), (-23, 5, 1), (-20, 5, 1), (-19, 5, 3), (-20, -4, 1), (-19, -4, 2), (-24, -4, 1)):
        steht(x, 9, z, *['stone_bricks'] * h)
    steht(-19, 12, 5, 'lantern')
    # Anleger: Bohlen, Poller und Netzgestell
    b.schicht(8, b.stuecke['anleger'] & (np.abs(Z - 21) <= 1), Mix(('spruce_planks', 70), ('oak_planks', 30), skala=2))
    for x, z in ((-8, 18), (0, 18)):
        steht(x, 9, z, 'stripped_spruce_log[axis=y]', 'lantern')
    for x, z, h in ((1, 22, 2), (0, 22, 1), (1, 21, 1), (-3, 24, 1)):
        steht(x, 9, z, *['barrel[facing=up]'] * h)
    # Heuboden: Heuballen und ein Unterstand
    dach(25, 28, 5, 7, 18, 'waxed_oxidized_cut_copper')
    for x, z, h in ((26, 7, 1), (27, 7, 2), (19, 7, 2), (20, 7, 1), (19, 6, 1), (28, 0, 1)):
        steht(x, 18, z, *['hay_block[axis=y]'] * h)
    for x in (18, 19, 21):
        steht(x, 18, 0, 'spruce_fence')
    steht(24, 18, 8, 'spruce_fence', 'spruce_fence', 'lantern')
    # Garten: Laube und Beete
    dach(-20, -18, 29, 31, 16, 'spruce_planks')
    steht(-19, 16, 31, 'barrel[facing=up]', 'lantern')
    for x, z, s in ((-18, 24, 'azalea'), (-13, 32, 'flowering_azalea'), (-14, 32, 'azalea'), (-15, 25, 'short_grass'), (-16, 30, 'short_grass'), (-13, 27, 'short_grass'), (-15, 29, 'fern'), (20, 3, 'short_grass'), (23, 6, 'short_grass'), (22, 0, 'fern')):
        if b.da(x, 15 if x < 0 else 17, z) == 'grass_block':
            b.block(x, 16 if x < 0 else 18, z, s)


# ---------------------------------------------------------------------------- Kulisse

WOLKE = [('cyan_terracotta', -9, 0.16), ('light_gray_concrete', 0.16, 0.34), ('light_gray_wool', 0.34, 0.50), ('clay', 0.50, 0.62), ('white_wool', 0.62, 0.86), ('snow_block', 0.86, 9)]


def wolke(b, c, r, hoch, saat):
    """Haufenwolke aus weich verschmolzenen Ballen, unten dunkel und flach, oben und zum Licht hin hell. Nur eine Haut."""
    zufall = np.random.default_rng(saat)
    c = np.array(c, float)
    lo = [max(-b.r, int(c[0] - r * 2)), max(b.unten, int(c[1])), max(-b.r, int(c[2] - r * 2))]
    hi = [min(b.r, int(c[0] + r * 2)), min(b.oben, int(c[1] + hoch * 1.25)), min(b.r, int(c[2] + r * 2))]
    if any(l >= h for l, h in zip(lo, hi)):
        return
    x, y, z = np.meshgrid(*(np.arange(l, h + 1) for l, h in zip(lo, hi)), indexing='ij')
    f = np.zeros(x.shape)
    n = max(4, int(hoch / r * 2.6))
    for i in range(n):
        t = i / max(1, n - 1)
        w = zufall.uniform(0, 2 * math.pi)
        q = r * (1.25 - 0.55 * t) * zufall.uniform(0.85, 1.15)
        d = r * (0.70 - 0.35 * t) * zufall.uniform(0.2, 1)
        m = c + (math.cos(w) * d, hoch * t * 0.85 + q * 0.25, math.sin(w) * d)
        f += np.clip(1 - ((x - m[0]) ** 2 + ((y - m[1]) * 1.25) ** 2 + (z - m[2]) ** 2) / q ** 2, 0, None) ** 2
    f += 0.20 * (rausch(x, y, z, 5.5, saat) - 0.5) * (f > 0)
    g = f > 0.24
    gx, gy, gz = np.gradient(f)
    laenge = np.sqrt(gx ** 2 + gy ** 2 + gz ** 2) + 1e-6
    # Licht von oben und ein wenig von Norden: grosse ruhige Flaechen statt Punkte
    licht = (-gy * 0.82 + gz * 0.30 + gx * 0.18) / laenge
    k = np.pad(g, 1)
    haut = g & ~(k[2:, 1:-1, 1:-1] & k[:-2, 1:-1, 1:-1] & k[1:-1, 2:, 1:-1] & k[1:-1, :-2, 1:-1] & k[1:-1, 1:-1, 2:] & k[1:-1, 1:-1, :-2])
    # Was vom Kampfplatz weg zeigt, sieht niemand
    aus = np.array([c[0], c[2]]) / math.hypot(c[0], c[2])
    haut &= (gx * aus[0] + gz * aus[1]) / laenge > -0.45
    X, Y, Z = x[haut], y[haut], z[haut]
    h = 0.16 + 0.42 * (Y - c[1]) / hoch + 0.40 * licht[haut] + 0.10 * (rausch(X, Y, Z, 7, saat + 3) - 0.5)
    for mat, u, o in WOLKE:
        q = (h >= u) & (h < o)
        b.fuell(X[q], Y[q], Z[q], mat, 'luft')
    # Wetterleuchten in jeder dritten Wolke
    if saat % 3 == 0:
        l = (rausch(X, Y, Z, 6, saat + 5) > 0.82) & (h < 0.6)
        b.fuell(X[l], Y[l], Z[l], 'light_gray_stained_glass')
        b.fuell(X[l] + np.round(aus[0] * 1.4).astype(int), Y[l], Z[l] + np.round(aus[1] * 1.4).astype(int), 'sea_lantern')


def himmelsrand(b):
    X, Z = b.X, b.Z
    # Wolkenmeer tief unten
    for i, y in enumerate(range(b.unten, b.unten + 4)):
        n = rausch2(X, y * 1.5, Z, 9, 91) + 0.10 * np.sin((X * 0.8 + Z) * 0.16)
        m = n > 0.30 + 0.12 * i
        b.schicht(y, m, [Mix(('gray_concrete', 60), ('black_concrete', 40), skala=6, fein=0.1), Mix(('gray_wool', 60), ('gray_concrete', 40), skala=6, fein=0.1),
                         Mix(('cyan_terracotta', 64), ('gray_wool', 36), skala=6, fein=0.1), Mix(('light_gray_wool', 60), ('clay', 40), skala=6, fein=0.1)][i])
        if i == 0:
            b.schicht(y, ~m, 'black_concrete')
    b.schicht(b.unten + 1, rausch(X, 0, Z, 6, 93) > 0.86, 'sea_lantern')
    # Wolkenbaenke in verschiedenen Abstaenden, dazwischen sieht man hinaus
    for i, (x, y, z, r, h) in enumerate(((-45, -16, -34, 13, 40), (-46, -14, 6, 12, 26), (-42, -18, 40, 14, 58), (-10, -15, 48, 11, 30), (19, -18, 47, 13, 54), (47, -14, 33, 12, 34), (48, -18, -8, 13, 62),
                                          (42, -15, -42, 14, 44), (8, -16, -48, 11, 26), (-20, -16, -48, 12, 38), (-47, 30, -8, 9, 14), (36, 36, 44, 10, 14), (-4, 40, -48, 10, 12), (47, 38, -34, 9, 12))):
        wolke(b, (x * 1.32, y, z * 1.32), r * 1.15, h, 100 + i)


def windhose(b):
    """Ein Wasserschlauch im Suedosten: vom Wolkenmeer bis in den Himmel, in sich gedreht."""
    X, Z = b.X, b.Z
    for y in range(b.unten + 2, b.oben + 1):
        t = (y - b.unten) / (b.oben - b.unten)
        cx, cz = 52 + 4 * math.sin(t * 5), 17 + 4 * math.cos(t * 4)
        R = 1.8 + 7.5 * t ** 2.2 + 2.5 * max(0, 0.16 - t) * 6
        d, w = np.hypot(X - cx, Z - cz), np.degrees(np.arctan2(Z - cz, X - cx))
        band = np.sin(np.radians(w * 2 + y * 26)) + 0.8 * (rausch(X, y, Z, 3, 95) - 0.5)
        m = (d <= R) & (d > R - 1.5) & (band > -0.55)
        b.schicht(y, m & (band > 0.45), 'light_gray_wool' if t < 0.6 else 'white_wool', 'luft')
        b.schicht(y, m & (band <= 0.45), 'cyan_terracotta' if t < 0.5 else 'clay', 'luft')


def treibgut(b):
    """Was der Sturm sonst noch mitgerissen hat, ausserhalb des Kampfplatzes."""
    r = b.zufall
    for x, y, z, w, kipp in ((-33, 22, -14, 40, 1), (30, 27, -24, 200, -1), (-30, 2, 24, 110, 1), (31, 3, -20, 300, -1)):
        p, v = np.array([x * 1.5, y, z * 1.5], float), np.array([math.cos(math.radians(w)), 0.5 * kipp, math.sin(math.radians(w))])
        v /= np.linalg.norm(v)
        b.ellipse(p, 1.8, Mix(('dirt', 60), ('rooted_dirt', 40)), rauh=0.3, saat=w)
        b.ast([p, p + v * 7], [0.8, 0.5], 'spruce_wood')
        for k, g in ((3.4, 2.6), (5.2, 2.1), (7.0, 1.5), (8.4, 0.9)):
            b.ellipse(p + v * k, (g, g * 0.8, g), 'spruce_leaves[persistent=true,distance=1]', 'luft', rauh=0.2, saat=w + int(k))
    # Ein Ruderboot und Brocken
    p = np.array([-47.0, 14, 6])
    for k in np.arange(-3.4, 3.5, 0.5):
        br = 1.6 * math.sqrt(max(0, 1 - (abs(k) / 3.8) ** 2.4))
        for j in np.arange(-br, br + 0.1, 0.5):
            q = p + np.array([0.35, 0.2, 0.92]) * k + np.array([0.92, 0.1, -0.35]) * j
            b.block(q[0], q[1] - (abs(j) < br - 0.7), q[2], 'spruce_planks' if abs(j) < br - 0.7 else 'dark_oak_planks')
    for _ in range(60):
        x, z, y = r.uniform(-54, 54), r.uniform(-54, 54), r.uniform(-9, 40)
        if max(abs(x), abs(z)) < 44:
            continue
        g = r.uniform(0.7, 1.9)
        if any(b.da(runde(x) + i, runde(y) + j, runde(z) + k) != 'air' for i in (-3, 0, 3) for j in (-3, 0, 3) for k in (-3, 0, 3)):
            continue
        b.ellipse((x, y, z), (g, g * 0.75, g), [Mix(('stone', 50), ('andesite', 30), ('cobblestone', 20)), Mix(('dirt', 60), ('coarse_dirt', 40)), Mix(('spruce_planks', 60), ('dark_oak_planks', 40))][int(r.integers(0, 3))],
                  rauh=0.3, saat=int(abs(x) * 7))


def aufwinde(b):
    for x, y, z in DUESEN:
        for i in (-1, 0, 1):
            for k in (-1, 0, 1):
                b.block(x + i, y - 1, z + k, 'waxed_oxidized_cut_copper' if i and k else 'waxed_weathered_copper_grate')
                b.quader(x + i, y, z + k, x + i, y + 3, z + k, 'air')
        b.block(x, y - 1, z, 'white_stained_glass')
        b.block(x, y - 2, z, 'sea_lantern')


# In Phase 3 bricht die Mitte des Platzes weg. Vier Schollen (Vieleck, Standhoehe danach) steigen auf und stehen versetzt um einen
# Schacht, in dem das Auge auf und ab steigt; der Rest faellt ins Leere. Aussen bleibt ein Rand mit dem Eingang und den Aufwinden.
KRATER = [(-19, -22), (-8, -25), (9, -24), (20, -18), (20, -5), (22, 4), (18, 13), (10, 20), (-4, 20), (-14, 16), (-13, 8), (-21, -1), (-20, -12)]
INSELN = [([(-9, 4), (-4, 3), (3.4, 3), (3.4, 12), (0, 16), (-7, 15), (-10, 10)], 7),
          ([(-14, -6), (-11, -10), (-2.6, -9), (-2.6, 2.6), (-12, 3), (-14, 0)], 10),
          ([(-3, -12), (1, -16), (8, -15), (10, -9), (9, -2.6), (-2.4, -2.6)], 14),
          ([(2.6, -2.4), (12, -2.6), (16, 1), (15, 8), (9, 10), (3.6, 9)], 18)]
STAPEL = 8                                                        # so hoch steht etwas auf dem Platz, das mitsteigt oder mitfaellt
# Hier haelt das Auge neben einem Wrack: Vom Rand aus reicht das Schwert
ANLEGEN = {'anlege_unten': [(0, 6, 0), (-9, 7, 7), (10, 7, -8), (-10, 8, -4), (9, 7, 10), (0, 2, 0), (13, 3, 7), (5, 3, -23)],
           'anlege_mitte': [(-31, 11, 1), (5, 10, -21), (-5, 10, 14), (-31, 11, -9), (24, 8, 2)],
           'anlege_oben': [(-8, 16, 29), (24, 17, -6), (-4, 17, -28), (-24, 20, 5), (19, 17, -25)],
           'anlege3_mitte': [(0, 7, 0), (0, 9, 0), (5, 10, -21), (-31, 11, 1)],
           'anlege3_oben': [(0, 13, 0), (0, 16, 0), (-8, 16, 29), (24, 17, -6), (-4, 17, -28)]}
# Orte, die es erst nach dem Aufstieg gibt: Landeplaetze, Plaetze fuer einen Arm und Aufwinde (jeder wirft auf die naechste Insel)
NEU = {'landung3': [(-3, 7, 6), (-9, 10, -3), (3, 14, -7), (10, 18, 3)], 'arm3': [(-3, 7, 6), (-9, 10, -2), (3, 14, -7), (9, 18, 3)],
       'duese3': [(1, 7, 8), (-10, 10, 0), (0, 14, -10)], 'schutz3': [(-2, 7, 12), (5, 14, -13)]}


def schollen(b):
    """Masken der Schollen und des Kraters (alles, was wegbricht, samt den Schollen)."""
    k = vieleck(b, KRATER, 1.4, 91) & b.platz
    for m in b.stuecke.values():                                  # unter einem Bruchstueck bleibt der Platz stehen
        k &= ~m
    inseln, vergeben = [], ~k
    for i, (p, _) in enumerate(INSELN):                           # jedes Feld gehoert nur zu einer Scholle
        m = vieleck(b, p, 0.8, 92 + i) & ~vergeben
        inseln.append(m)
        vergeben = vergeben | m
    return k, inseln


def nach_phase3(b):
    """Die Arena, wie sie in Phase 3 aussieht (derselbe Umbau wie in SturmaugeArena): eine Kopie der Bloecke."""
    a = b.a.copy()
    k, inseln = schollen(b)
    u, hoch = -b.unten, slice(-16 - b.unten, STAPEL - b.unten + 1)
    teile = []
    for m, (_, stand) in zip(inseln, INSELN):
        teile.append((m, stand - 1, b.a[:, -4 + u:STAPEL + u + 1, :].copy()))
    a[:, hoch, :][np.repeat(k[:, None, :], STAPEL + 17, 1)] = 0
    for m, dy, t in teile:
        q = np.repeat(m[:, None, :], t.shape[1], 1)
        ziel = a[:, -4 + dy + u:STAPEL + dy + u + 1, :]
        ziel[q & (t != 0)] = t[q & (t != 0)]
    for n in ('bruecke', 'dach'):
        for x0, y0, z0, x1, y1, z1 in b.kaesten[n]:
            a[x0 + b.r:x1 + b.r + 1, y0 + u:y1 + u + 1, z0 + b.r:z1 + b.r + 1] = 0
    return a


def baue():
    b = Bau('sturmauge', 66, -22, 58, saat=31)
    himmelsrand(b)
    windhose(b)
    treibgut(b)
    b.leeren((np.abs(b.X) <= RAND + 1) & (np.abs(b.Z) <= RAND + 1), b.unten + 6, b.oben)
    platz(b)
    unterscholle(b)
    trittscholle(b)
    muehle(b)
    for fkt, v in ((heck, V_HECK), (bug, V_BUG), (leuchtturm, V_TURM), (steinbruecke, V_BRUECKE), (haus, V_HAUS), (baumscholle, V_BAUM)):
        versetzt(b, fkt, v)
    bruchstuecke(b)
    haengebruecke(b)
    ladung(b)
    holz = Mix(('spruce_planks', 70), ('oak_planks', 30), skala=2)
    planken(b, (-34, 9, -20), (-19, 14, -31), 1.3, holz)          # Steinbruecke auf den Bug
    planken(b, (1, 15, -32), (10, 14, -29), 1.2, holz)            # Bug auf die Trittscholle
    planken(b, (15, 14, -26), (23, 14, -19), 1.2, holz)           # weiter ins Haus
    planken(b, (27, 10, 13), (8, 14, 27), 1.2, 'stripped_spruce_wood[axis=y]')   # Rah vom Achterdeck zum Balkon
    planken(b, (-26, 17, 6), (-23, 20, -3), 1.3, holz)            # Baumscholle zur Muehle
    planken(b, (-19, 20, -14), (-11, 14, -30), 1.2, holz)         # Muehle hinunter auf den Bug
    planken(b, (-22, 17, 14), (-19, 15, 25), 1.2, holz)           # Baumscholle in den Garten
    aufwinde(b)
    b.flaeche = (np.abs(b.X) <= RAND) & (np.abs(b.Z) <= RAND)
    b.gong(-34, 5)
    b.fallen_fuellen(START, b.flaeche, [(x, z, y + 9) for x, y, z in DUESEN], 'dark_oak_planks', 24)
    b.punkte = {
        'start': [START], 'mitte': [(0, 3, 0)], 'auftritt': [(0, 36, 0)],
        'schwebe': [(0, 2, 0), (-9, 5, 9), (10, 6, -8), (-10, 8, -4), (9, 9, 10), (0, 13, -14), (-4, 15, 11), (4, 20, 4), (13, 4, 7), (6, 4, -22), (12, 14, -6), (-2, 21, -12), (18, 2, 20), (-12, 10, 1)],
        'landung': [(-4, 1, -10), (-4, 1, 4), (4, 1, 7), (4, 1, -21), (15, 1, -4), (3, 1, -28), (-6, 9, -20), (-21, 9, 0), (-5, 9, 21), (21, 18, 3), (-14, 16, 27)] + [um((17, 7, -6), V_HECK), um((18, 11, 11), V_HECK), um((-22, 9, 2), V_BRUECKE), um((-22, 9, -10), V_BRUECKE),
                    um((-12, 15, -19), V_BUG), um((3, 17, -19), V_BUG), um((-15, 18, 8), V_BAUM), (-15, 21, -9), (22, -5, 28)],
        'arm': [(0, 1, -14), (-10, 1, 5), (8, 1, 11), (14, 1, -7), (5, 1, -20), (3, 1, -27), (-6, 9, -20), (-21, 9, 1), (-5, 9, 21), (23, 18, 3), (-15, 16, 28), um((17, 7, -5), V_HECK), um((-22, 9, -3), V_BRUECKE), um((-5, 15, -18), V_BUG), um((14, 15, -13), V_HAUS), um((0, 15, 14), V_TURM),
                um((-11, 18, 9), V_BAUM), (-17, 21, -8), (22, -5, 27)],
        'duese': DUESEN, 'schutz': SCHUTZ, **ANLEGEN, **NEU, 'insel': [(round(sum(q[0] for q in p) / len(p)), y, round(sum(q[1] for q in p) / len(p))) for p, y in INSELN],
    }
    k, inseln = schollen(b)
    b.zonen = {'krater': k, **{'insel%d' % i: m for i, m in enumerate(inseln)}}
    return b


START = (0, 1, -36)
# Unter Dach, wenn der Himmel stuerzt (erst in Phase 3, das Dach des Hauses ist da schon weg): Laderaum, Kajuete, Turmfuss und Turmtreppe, unter Bug, Bruecke und Staenden
SCHUTZ = [um((17, 1, 3), V_HECK), um((18, 7, 10), V_HECK), (-8, 1, -31), (20, 1, 13), (-18, 1, -8), (10, 1, -28), (-22, 21, -9), um((0, 8, 25), V_TURM), (26, 18, 6), (-18, 16, 30), (-6, 1, -19), (-6, 1, 20)]


def pruefe(b):
    ziele = {k: b.punkte[k] for k in ('landung', 'arm', 'duese', 'schutz')}
    ziele.update(laderaum=[um((17, 1, 3), V_HECK)], achterdeck=[um((18, 11, 10), V_HECK)], turm=[um(p, V_TURM) for p in ((-2, 8, 24), (3, 15, 14), (0, 22, 15))], vorschiff=[um((3, 17, -19), V_BUG)],
                 haus=[um((16, 15, -17), V_HAUS)], muehle=[(-16, 21, -8)], unterscholle=[(24, -5, 28)], tritt=[(13, 15, -28)])
    f = b.pruefe_wege(START, b.flaeche, ziele, [(x, z, y + 9) for x, y, z in DUESEN], fall=24)
    # Platz fuer das Auge: 5 x 5 x 5 frei, wo es schwebt und wo es landet
    for n, u in (('schwebe', 0), ('landung', 0)):
        for x, y, z in b.punkte[n]:
            zu = [(x + i, y + j, z + k) for i in range(-2, 3) for k in range(-2, 3) for j in range(u, 6) if b.da(x + i, y + j, z + k).split('[')[0] not in FLACH | {'air'}]
            if zu:
                f.append('%s %s verbaut: %s bei %s' % (n, (x, y, z), b.da(*zu[0]), zu[0]))
    for x, y, z in SCHUTZ:
        if all(b.da(x, j, z) == 'air' for j in range(y + 2, y + 21)):
            f.append('kein Dach ueber %s' % ((x, y, z),))
        if b.da(x, y - 1, z).split('[')[0] in FLACH | {'air'}:
            f.append('kein Boden unter %s' % ((x, y, z),))
    f += pruefe_phase3(b)
    if b.zaehle('lightning_rod'):
        f.append('Blitzableiter in der Kulisse')
    if len(b.zaehle('bell')) != 1:
        f.append('nicht genau eine Glocke')
    return f


def pruefe_phase3(b):
    """Ist nach dem Umbau alles frei, erreicht man die Anlegeplaetze mit dem Schwert und bleibt der Rand begehbar?"""
    f = []
    k, inseln = schollen(b)
    fest = np.array([bool(i) and s.split('[')[0] not in FLACH for i, s in enumerate(b.palette)])
    alt, neu = b.a, nach_phase3(b)
    # Was ueber dem Krater haengt, darf nicht mitgenommen werden; was aufsteigt, braucht freie Bahn
    for i, (m, (_, stand)) in enumerate(zip(inseln, INSELN)):
        if m.sum() < 75:
            f.append('Scholle %d hat nur %d Felder' % (i, m.sum()))
        weg = fest[alt[:, STAPEL + 1 - b.unten:stand + 8 - b.unten, :]] & m[:, None, :]
        if weg.any():
            x, y, z = [int(v[0]) for v in np.nonzero(weg)]
            f.append('Scholle %d stoesst an %s bei %s' % (i, alt[x, y + STAPEL + 1 - b.unten, z] and b.palette[alt[x, y + STAPEL + 1 - b.unten, z]], (x - b.r, y + STAPEL + 1, z - b.r)))
    quer = fest[alt[:, STAPEL - b.unten:STAPEL + 2 - b.unten, :]].all(1) & k
    if quer.any():
        f.append('%d Saeulen im Krater sind hoeher als %d' % (quer.sum(), STAPEL))
    for a, namen in ((alt, ('anlege_unten', 'anlege_mitte', 'anlege_oben')), (neu, ('anlege3_mitte', 'anlege3_oben', 'landung3', 'arm3', 'duese3', 'schutz3'))):
        b.a = a
        gut, _ = b.begehbar(START, b.flaeche, [(x, z, y + 9) for x, y, z in DUESEN], 24)
        stellen = np.array([(x, y, z) for x, y, z in gut if y > -7])
        if a is neu:
            # Auf die Inseln kommt man mit dem Wind aus dem Krater
            for m, (_, stand) in zip(inseln, INSELN):
                xs, zs = np.nonzero(m)
                oben = [(x - b.r, stand, z - b.r) for x, z in zip(xs, zs) if not fest[a[x, stand - b.unten, z]] and not fest[a[x, stand + 1 - b.unten, z]] and fest[a[x, stand - 1 - b.unten, z]]]
                stellen = np.vstack([stellen, oben])
        for n in namen:
            for x, y, z in b.punkte[n]:
                gross = n.startswith(('anlege', 'landung'))
                zu = [(x + i, y + j, z + q) for i in range(-2, 3) for q in range(-2, 3) for j in range(0, 6)] if gross else [(x, y, z), (x, y + 1, z)]
                zu = [p for p in zu if fest[a[p[0] + b.r, p[1] - b.unten, p[2] + b.r]]]
                if zu:
                    f.append('%s %s verbaut: %s bei %s' % (n, (x, y, z), b.da(*zu[0]), zu[0]))
                if n.startswith('anlege'):
                    d = np.hypot(stellen[:, 0] - x, stellen[:, 2] - z)
                    nah = ((d <= 5.6) & (stellen[:, 1] - y >= -2) & (stellen[:, 1] - y <= 3)).sum()
                    if nah < 9 and not (n == 'anlege_unten' and y > 4):
                        f.append('%s %s: nur %d Stellen in Reichweite' % (n, (x, y, z), nah))
                elif n == 'schutz3' and not fest[a[x + b.r, y + 2 - b.unten:y + 20 - b.unten, z + b.r]].any():
                    f.append('In Phase 3 kein Dach ueber %s' % ((x, y, z),))
                elif not fest[a[x + b.r, y - 1 - b.unten, z + b.r]]:
                    f.append('%s %s: kein Boden' % (n, (x, y, z)))
        if a is neu:
            for x, y, z in DUESEN + [START]:
                if (x, y, z) not in gut:
                    f.append('In Phase 3 nicht mehr erreichbar: %s' % ((x, y, z),))
        print('Ebenen %s: begehbar unten %d, mitte %d, oben %d (mit Inseln)' % ('in Phase 3' if a is neu else 'vorher', *[((stellen[:, 1] >= u) & (stellen[:, 1] < o)).sum() for u, o in ((-6, 6), (6, 13), (13, 30))]))
    b.a = alt
    return f


ANSICHTEN = [('eingang', 0, 0, -36, 0, -6), ('platz', -3, 0, -20, 8, -12), ('zurueck', 2, 14, 27, 180, 6), ('west', 14, 6, 0, 85, -8), ('ost', -12, 8, -4, -85, 2), ('oben', 0, 52, -34, 0, 56),
             ('turm', 5, 0, 12, 10, -28), ('galerie', 7, 21, 29, 160, 20), ('bruecke', -35, 8, -20, -20, 2), ('muehle', -14, 14, -30, 30, -14), ('unten', 17, -6, 32, -150, -8)]
