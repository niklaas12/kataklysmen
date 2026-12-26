"""Der Fruehlingsdom des Urwuchses: eine alte Halle, die ein Fruehling ohne Ende ueberwachsen hat.

Blickachse vom Tor (Norden) nach Sueden: der Mutterbaum mit rosa Krone, in seinem hohlen Stamm eine leuchtende Bluete. Riesige
Staemme tragen ringsum das Laubdach, in der Mitte bleibt der Himmel offen.
Feste Plaetze (UrwuchsArena): Kampfplatz r = 20, 6 Knoten auf schlammigen Mangrovenwurzeln (Ring 12), Gong bei z = -18.
"""
from arenabau import *

STIMMUNG = (0x4A97DA, 0xA6D3EC, 0xF1ECB9, 0xFFF6DC, 0.95, 125)
R = 20.6
RINDE = Mix(('oak_wood', 52), ('jungle_wood', 34), ('moss_block', 14), skala=5, fein=0.12)
MUTTER = Mix(('acacia_wood', 58), ('oak_wood', 26), ('moss_block', 16), skala=5, fein=0.12)
WIESE = Mix(('moss_block', 46), ('grass_block', 46), ('podzol', 8), skala=6, fein=0.12)
RASEN = Mix(('moss_block', 50), ('grass_block', 50), skala=8, fein=0.05)
RUINE = Mix(('mossy_stone_bricks', 46), ('stone_bricks', 24), ('cracked_stone_bricks', 12), ('mossy_cobblestone', 18), skala=3)
L = '[persistent=true,distance=1]'
LAUB = [Mix(('oak_leaves' + L, 62), ('azalea_leaves' + L, 26), ('flowering_azalea_leaves' + L, 12), skala=3),
        Mix(('azalea_leaves' + L, 52), ('flowering_azalea_leaves' + L, 34), ('oak_leaves' + L, 14), skala=3),
        Mix(('oak_leaves' + L, 50), ('jungle_leaves' + L, 50), skala=3)]
ROSA = Mix(('cherry_leaves' + L, 92), ('azalea_leaves' + L, 8), skala=3)
BAEUME = (28, 56, 124, 152, 182, 212, 242, 298, 328, 358)


def boden(b):
    X, Z, D, W = b.X, b.Z, b.D, b.W
    b.schicht(-1, D <= 47, 'dirt')
    b.schicht(0, D <= R, RASEN)
    # Alter Hallenboden: der Weg vom Tor und ein Rund in der Mitte, am Rand ein paar Reste
    weg = (np.abs(X) <= 2 + (rausch(X, 0, Z, 2.5, 22) > 0.6)) & (Z <= -4) & (D <= R)
    b.schicht(0, weg & (rausch(X, 0, Z, 3, 24) > 0.18), RUINE)
    b.schicht(0, (D > 13.5) & (D <= R) & (rausch2(X, 0, Z, 6, 21) > 0.66), RUINE)
    # Wurzelnetz: Straenge von der Mitte ueber die Knoten bis unter die Baeume
    wurzel = Mix(('oak_wood', 88), ('moss_block', 12), skala=2.5, fein=0.2)
    for i in range(6):
        w = 60 * i
        ort = lambda e, v: (math.cos(math.radians(w + v)) * e, 0, math.sin(math.radians(w + v)) * e)
        b.ast([ort(2.5, -30), ort(5.5, -20), ort(9, -7), ort(12, 0)], [1.1, 1.0, 0.95], wurzel, 'fest')
        for dreh in (-1, 1):
            b.ast([ort(12, 0), ort(15, 8 * dreh), ort(18, 17 * dreh), ort(21.6, 24 * dreh)], [0.95, 0.8, 0.75], wurzel, 'fest')
    b.schicht(0, D <= 4.4, RUINE)
    b.schicht(0, (D > 2.6) & (D <= 3.5), 'chiseled_stone_bricks')
    b.schicht(0, D <= 1.5, 'moss_block')
    b.leeren(D <= 24, 1, 1)
    # Knoten
    for i in range(6):
        w = math.pi * 2 * i / 6
        x, z = runde(math.cos(w) * 12), runde(math.sin(w) * 12)
        d = np.hypot(X - x, Z - z)
        b.schicht(0, d <= 2.4, 'oak_wood')
        b.schicht(0, d <= 1.5, 'packed_mud')
        for v in (-1, 1):                                        # zwei Leuchtadern je Knoten
            q = math.pi * 2 * i / 6 + v * math.pi / 2
            b.block(x + math.cos(q) * 2.2, 0, z + math.sin(q) * 2.2, 'shroomlight')
        b.block(x, 0, z, 'muddy_mangrove_roots')
    # Bluetenblaetter und Gras nur zum Rand hin
    n = rausch(X, 0, Z, 3, 23)
    zufall = b.zufall.random(D.shape)
    gruen = np.isin(b.a[:, 0 - b.unten, :], [b.id(s) for s in ('moss_block', 'grass_block')])
    b.schicht(1, gruen & (D > 15) & (D <= R) & (n > 0.60) & (zufall < 0.8), 'pink_petals[flower_amount=4,facing=north]')
    b.schicht(1, gruen & (D > 16.5) & (D <= R) & (n < 0.40) & (zufall < 0.35), 'short_grass')


def umland(b):
    """Ansteigender Waldboden hinter dem Kampfplatz."""
    X, Z, D, W = b.X, b.Z, b.D, b.W
    H = weich(D, 21, 27) * 2.2 + weich(D, 26, 44) * 5 + 3.2 * (rausch2(X, 0, Z, 8, 31) - 0.45) * weich(D, 21, 28)
    H = np.where((np.abs(X) <= 3) & (Z < 0), np.minimum(H, 0), H)
    m = (D > R) & (D <= 47)
    H = np.maximum(np.floor(H), 0)
    b.gelaende(m, H, WIESE, 0, 1)
    x, z, h = X[m], Z[m], H[m].astype(int)
    n, r = rausch(x, 0, z, 4, 32), b.zufall.random(len(x))
    gras = np.array([b.da(i, k, j) in ('grass_block', 'moss_block') for i, j, k in zip(x, z, h)])
    for lo, hi, s in ((0, .16, 'fern'), (.16, .30, 'short_grass'), (.30, .36, 'azalea'), (.36, .41, 'flowering_azalea'), (.41, .52, 'pink_petals[flower_amount=4,facing=east]'), (.52, .55, 'lily_of_the_valley'), (.55, .58, 'pink_tulip'), (.58, .60, 'allium')):
        k = gras & (r >= lo) & (r < hi) & (D[m] > 21.4)
        b.fuell(x[k], h[k] + 1, z[k], s)
    return H


def ranken(b, x, y, z, lang, beeren=0.3):
    """Hoehlenranken mit Leuchtbeeren. Sie brauchen oben einen festen Block, Laub reicht nicht."""
    x, z = runde(x), runde(z)
    if b.da(x, y, z) == 'air':
        return
    b.block(x, y, z, 'moss_block')
    for i in range(1, lang + 1):
        if b.da(x, y - i, z) != 'air':
            return
        be = str(b.zufall.random() < beeren).lower()
        b.block(x, y - i, z, 'cave_vines_plant[berries=%s]' % be if i < lang else 'cave_vines[age=25,berries=%s]' % be)


def baum(b, w, H, gross=1.0, rosa=False):
    r = b.zufall
    w = w + r.uniform(-2, 2)
    a = math.radians(w)
    o, t = np.array([math.cos(a), 0, math.sin(a)]), np.array([-math.sin(a), 0, math.cos(a)])
    d0, h = 27.5 + r.uniform(-0.6, 1.2), 21 + r.uniform(-1.5, 2.5)
    fuss = o * d0 + (0, 0, 0)
    krumm = r.uniform(-2.2, 2.2)
    oben = o * 22.5 + t * krumm + (0, h, 0)
    b.ast([fuss, o * (d0 + 0.6) + t * krumm * 0.4 + (0, h * 0.4, 0), o * 25.5 + t * krumm * 0.8 + (0, h * 0.75, 0), oben], [3.0 * gross, 2.3 * gross, 1.9 * gross, 1.5 * gross], RINDE)
    # Brettwurzeln
    for v in np.arange(0, 360, 60) + r.uniform(0, 40):
        q = math.radians(v)
        z = fuss + np.array([math.cos(q), 0, math.sin(q)]) * r.uniform(5, 7.5)
        b.ast([fuss + (0, 4.5, 0), (fuss * 0.45 + z * 0.55) + (0, 1.8, 0), z + (0, -0.6, 0)], [1.5, 1.1, 0.6], RINDE)
    # Aeste: nach innen ueber den Kampfplatz, zu den Nachbarn, nach aussen
    enden = []
    for ziel, dick in (((o * r.uniform(12.0, 14.0) + t * r.uniform(-3, 3)) + (0, h + 5.0, 0), 1.2), (o * 21 + t * 7.5 + (0, h + 3, 0), 1.0), (o * 21 - t * 7.5 + (0, h + 3, 0), 1.0), (o * 33 + (0, h + 4, 0), 1.0)):
        ziel = np.array(ziel)
        mitte = (oben + ziel) / 2 + (0, 1.8, 0)
        p = b.ast([oben - (0, 3, 0), mitte, ziel], [1.4, dick, 0.5], RINDE)
        enden.append((ziel, p))
    for i, (z, p) in enumerate(enden):
        mat = ROSA if rosa and i < 3 else LAUB[int(r.integers(0, 3))]
        g = r.uniform(5.2, 6.8)
        b.ellipse(z + (0, 1.2, 0), (g, g * 0.55, g), mat, 'luft', rauh=0.30, schale=1.9, loch=0.06, saat=int(w) + i)
        q = p[len(p) // 2]
        b.ellipse(q + (0, 1.6, 0), (g * 0.8, g * 0.42, g * 0.8), mat, 'luft', rauh=0.30, schale=1.8, loch=0.06, saat=int(w) + i + 9)
    return enden


def mutterbaum(b):
    X, Z = b.X, b.Z
    m = np.array([0, 0, 35.0])
    # Stamm: unten breit, oben schlank, mit Wuelsten
    for y in range(-1, 31):
        rad = np.interp(y, [0, 4, 9, 16, 24, 30], [10.2, 8.8, 7.6, 6.4, 5.2, 4.4])
        w = np.degrees(np.arctan2(Z - m[2], X - m[0]))
        d = np.hypot(X - m[0], Z - m[2]) - 1.1 * np.sin(np.radians(w * 7 + y * 6)) * (1.2 - y / 40) - 1.4 * (rausch(X, y, Z, 5, 41) - 0.5)
        b.schicht(y, (d <= rad) & (d > rad - 2.6) & (b.D <= 47), MUTTER)
    # Hohlraum mit Spitzbogen
    x, y, z = (v.ravel() for v in np.meshgrid(np.arange(-8, 9), np.arange(0, 20), np.arange(22, 42), indexing='ij'))
    bogen = lambda g, s: (np.abs(x) <= g) & (y <= s - (np.abs(x) / g) ** 1.6 * (s * 0.55))
    k = bogen(5.6, 16) & (z <= 38) & (y >= 1)
    b.fuell(x[k], y[k], z[k], 'air')
    rand = bogen(7.2, 18) & ~bogen(5.6, 16) & (z <= 28) & (y >= 1)
    da = np.array([b.da(i, j, q) != 'air' or b.da(i, j, q + 1) != 'air' for i, j, q in zip(x[rand], y[rand], z[rand])])
    b.fuell(x[rand][da], y[rand][da], z[rand][da], Mix(('stripped_cherry_wood', 60), ('cherry_wood', 40), skala=2.5))
    k = (np.abs(x) <= 7) & (z >= 24) & (z <= 39) & (y == 0)
    b.fuell(x[k], y[k], z[k], 'moss_block')
    k = bogen(6.5, 17) & (z == 39) & (y >= 1)
    b.fuell(x[k], y[k], z[k], Mix(('verdant_froglight[axis=y]', 34), ('ochre_froglight[axis=y]', 30), ('shroomlight', 18), ('moss_block', 18), skala=3))
    k = bogen(6.5, 17) & (z == 38) & (y >= 1) & (rausch(x, y, z, 2.6, 42) > 0.44)
    b.fuell(x[k], y[k], z[k], Mix(('oak_leaves' + L, 40), ('flowering_azalea_leaves' + L, 60), skala=2))
    # Die Bluete im Stamm: zwei Kraenze aus Blaettern um ein leuchtendes Herz
    c = np.array([0, 8.4, 27.4])
    b.ast([(0, 0, 34), (0.6, 3, 32), tuple(c + (0, -1.5, 2)), tuple(c + (0, 0, 1))], [1.4, 1.1, 1.1, 1.0], 'moss_block')
    for n, lang, breit, tief, dreh, farben in ((6, 7.2, 2.5, 0.8, 0, ('magenta_concrete', 'pink_concrete', 'pink_concrete', 'pink_wool')), (6, 4.6, 1.5, -0.4, 30, ('purple_concrete', 'magenta_concrete', 'magenta_wool', 'pink_concrete'))):
        for i in range(n):
            q = math.radians(90 + dreh + 360 / n * i)
            for s in np.arange(1.0, lang + 0.01, 0.25):
                br = breit * math.sin(math.pi * min(1, (s + 0.2) / (lang + 0.7))) ** 0.75
                for v in np.arange(-br, br + 0.01, 0.35):
                    px = c + (math.cos(q) * s - math.sin(q) * v, math.sin(q) * s + math.cos(q) * v, tief - 2.0 * (s / lang) ** 2)
                    ader = abs(v) < 0.4 and s < lang * 0.8
                    b.block(*px, farben[max(0, min(3, int(s / lang * 4)) - ader)])
    b.ellipse(c + (0, 0, -1.4), (2.0, 2.0, 1.3), Mix(('shroomlight', 55), ('ochre_froglight[axis=z]', 45), skala=1.5))
    for x, y in ((0, 1), (-5, 4), (5, 4), (0, 13), (-5, 12), (5, 12)):   # Schimmer davor
        b.block(x, y, 23.5, 'light[level=13]', 'luft')
    # Wurzeln, die sich um den Kampfplatz legen
    for s in (-1, 1):
        for w0, w1, e, h in ((62, 20, 22.6, 2.2), (70, 40, 24.5, 4.5), (75, 50, 27, 6.5)):
            p = [(s * 6, 6, 29)] + [(s * math.cos(math.radians(v)) * e, h * (1 - f) + 0.2, math.sin(math.radians(v)) * e) for f, v in ((0, w0), (0.55, (w0 + w1) / 2), (1, w1))]
            b.ast(p, [2.1, 1.6, 1.2, 0.7], MUTTER)
    # Krone in Rosa
    r = b.zufall
    aeste = []
    for w, e, h in ((90, 6, 37), (40, 13, 33), (140, 13, 33), (270, 17, 32), (235, 16, 31), (305, 16, 31), (0, 15, 29), (180, 15, 29)):
        z = m + (math.cos(math.radians(w)) * e, h, math.sin(math.radians(w)) * e)
        b.ast([(0, 24, 35), (m + z) / 2 + (0, h * 0.42, 0), z], [2.4, 1.6, 0.7], MUTTER)
        aeste.append(z)
    for i, z in enumerate(aeste):
        g = r.uniform(6.6, 8.2)
        b.ellipse(z + (0, 0.8, 0), (g, g * 0.52, g), ROSA, 'luft', rauh=0.28, schale=1.9, loch=0.05, saat=300 + i)
    return aeste


def dach(b, enden):
    """Was vom Laubdach haengt: Leuchtbeeren, Sporenblueten, Vorhaenge am Rand."""
    r = b.zufall
    a = b.a[:, 14 - b.unten:, :]
    laub = np.isin(a, [i for i, s in enumerate(b.palette) if 'leaves' in s or 'wood' in s])
    da = laub.any(axis=1)
    y = np.argmax(laub, axis=1) + 14                        # unterster Block des Dachs
    for x, z in zip(b.X[da & (b.D < 34)], b.Z[da & (b.D < 34)]):
        q, h = math.hypot(x, z), int(y[x + b.r, z + b.r])
        if abs(x) <= 9 and z > 12:                               # freie Sicht auf die Bluete
            continue
        p, dicht = r.random(), float(rausch([x], [0], [z], 5, 45)[0])     # in Bueschen, dazwischen freie Sicht
        if p < (0.05 if q < 19 else 0.16) * (dicht > 0.52):
            ranken(b, x, h, z, 2 + int((3 if q < 19 else 9) * dicht * r.random() ** 0.7 * 1.3))
        elif p < 0.062 and q < 18:
            b.block(x, h, z, 'moss_block')
            b.block(x, h - 1, z, 'spore_blossom', 'luft')


def ruinen(b, H):
    """Reste der Halle: Pfeiler am Rand, das Tor im Norden und ein Haus, das der Wald verschluckt hat."""
    X, Z = b.X, b.Z
    r = b.zufall
    for w, h in ((14, 7), (42, 4), (138, 6), (166, 9), (197, 5), (227, 8), (313, 6), (343, 4)):
        a = math.radians(w)
        x, z = runde(math.cos(a) * 22.8), runde(math.sin(a) * 22.8)
        b.quader(x - 1, 0, z - 1, x + 1, 1, z + 1, RUINE)
        b.quader(x, 2, z, x, h, z, RUINE)
        b.quader(x - 1, 2, z, x + 1, h - 2, z, RUINE)
        b.quader(x, 2, z - 1, x, h - 2, z + 1, RUINE)
        b.block(x, h + 1, z, 'mossy_stone_brick_slab[type=bottom]')
        if h > 6:                                                # Efeu kriecht an einer Seite hoch
            q = a + math.pi / 2
            b.ellipse((x + math.cos(q) * 1.2, h - 1.5, z + math.sin(q) * 1.2), (1.5, 3.2, 1.5), LAUB[1], 'luft', rauh=0.35, loch=0.12, saat=w)
    # Tor
    b.quader(-7, 0, -27, 7, 9, -23, RUINE)
    b.raum(1, 8, lambda y: (np.abs(X) <= 2.6) & (Z >= -28) & (Z <= -23) & (y <= 4 + np.sqrt(np.maximum(0, 7.2 - X ** 2))), 'air')
    b.raum(9, 13, lambda y: (Z >= -26) & (Z <= -24) & (np.abs(X) <= 7 - (y - 9) * 1.6 + 1.5 * (rausch(X, y, Z, 2, 51) - 0.5)), RUINE)
    b.quader(-3, 0, -34, 3, 0, -21, RUINE)
    b.ellipse((0, 3, -32), (5.5, 5.5, 3.4), LAUB[0], 'luft', rauh=0.25, saat=52)
    for x in (-5, 5):                                            # Laternen in Nischen
        b.quader(x, 3, -23, x, 5, -23, 'air')
        b.block(x, 5, -23, 'chain[axis=y]')
        b.block(x, 4, -23, 'lantern[hanging=true]')
    for x, y, g in ((-6, 10, 3.2), (5.5, 11.5, 2.8), (-1, 14, 2.6)):
        b.ellipse((x, y, -25), (g, g * 0.6, g), LAUB[1], 'luft', rauh=0.3, loch=0.1, saat=int(x + 60))
    for x in (-6, -4, -1, 1, 4, 6):
        ranken(b, x, 8 if abs(x) > 3 else 6, -22, int(r.integers(2, 6)), 0.5)
    # Haus im Wald, links vom Eingang
    hx, hz, hy = 24, -19, int(H[24 + b.r, -19 + b.r])
    b.leeren((np.abs(X - hx) <= 4) & (np.abs(Z - hz) <= 3), hy + 1, hy + 9)
    b.quader(hx - 3, hy - 1, hz - 2, hx + 3, hy, hz + 2, 'cobblestone')
    b.quader(hx - 3, hy + 1, hz - 2, hx + 3, hy + 4, hz + 2, Mix(('white_terracotta', 60), ('calcite', 25), ('moss_block', 15), skala=2.5))
    b.quader(hx - 2, hy + 1, hz - 1, hx + 2, hy + 4, hz + 1, 'air')
    for x in (-3, 3):
        for z in (-2, 2):
            b.quader(hx + x, hy + 1, hz + z, hx + x, hy + 4, hz + z, 'stripped_oak_log[axis=y]')
    for i in range(4):
        for x in range(-4, 5):
            if r.random() < 0.86:
                b.block(hx + x, hy + 5 + i, hz - 3 + i, 'spruce_stairs[facing=south,half=bottom]')
            if r.random() < 0.86:
                b.block(hx + x, hy + 5 + i, hz + 3 - i, 'spruce_stairs[facing=north,half=bottom]')
        for s in (-3, 3):
            b.quader(hx + s, hy + 5, hz - 2 + i, hx + s, hy + 4 + i, hz + 2 - i, 'stripped_oak_wood', 'luft') if i < 3 else None
    b.quader(hx - 3, hy + 2, hz, hx - 3, hy + 3, hz, 'glass_pane')
    b.quader(hx - 1, hy + 2, hz + 2, hx, hy + 3, hz + 2, 'glass_pane')
    b.quader(hx + 2, hy + 1, hz + 2, hx + 2, hy + 2, hz + 2, 'air')
    b.block(hx - 1, hy + 4, hz, 'lantern[hanging=true]')
    b.block(hx - 1, hy + 5, hz, 'spruce_planks')
    b.ast([(hx + 1, hy, hz), (hx + 1.6, hy + 5, hz - 0.4), (hx + 1, hy + 11, hz - 1)], [1.2, 0.9, 0.6], RINDE)
    b.ellipse((hx + 1, hy + 12, hz - 1), (4.6, 2.8, 4.6), LAUB[0], 'luft', rauh=0.3, schale=1.9, loch=0.05, saat=61)


def wald(b, H):
    """Schlanke Baeume im Dunst dahinter."""
    r = b.zufall
    n = 0
    for _ in range(400):
        w, e = r.uniform(0, 360), r.uniform(35, 45.5)
        x, z = runde(math.cos(math.radians(w)) * e), runde(math.sin(math.radians(w)) * e)
        y = int(H[x + b.r, z + b.r])
        if (abs(x) < 13 and z > 0) or abs(x) < 4 and z < 0 or any(b.da(x + i, y + 4, z + j) != 'air' for i in (-3, 0, 3) for j in (-3, 0, 3)):
            continue
        h = r.uniform(12, 20)
        holz = ('birch_log[axis=y]', 'oak_log[axis=y]', 'spruce_log[axis=y]')[int(r.integers(0, 3))]
        b.quader(x, y, z, x, y + int(h), z, holz)
        laub = LAUB[int(r.integers(0, 3))] if r.random() < 0.85 else ROSA
        b.ellipse((x, y + h, z), (3.4, 2.6, 3.4), laub, 'luft', rauh=0.3, schale=1.8, loch=0.08, saat=n)
        b.ellipse((x + r.uniform(-1.5, 1.5), y + h - 3.6, z + r.uniform(-1.5, 1.5)), (2.8, 1.5, 2.8), laub, 'luft', rauh=0.3, schale=1.6, loch=0.1, saat=n + 1)
        n += 1
        if n >= 34:
            break


def baue():
    b = Bau('urwuchs', 47, -2, 42, saat=41)
    H = umland(b)
    boden(b)
    enden = []
    for i, w in enumerate(BAEUME):
        enden += baum(b, w, H, 0.92 + 0.16 * (i % 3 == 0), rosa=w in (56, 124, 242))
    aeste = mutterbaum(b)
    ruinen(b, H)
    wald(b, H)
    dach(b, enden)
    b.freiraeumen(R + 0.6, 10)
    b.freiraeumen(R + 0.6, 13, ('cave_vines', 'cave_vines_plant', 'spore_blossom'))
    b.gong(-18)
    b.barriere(R + 0.6, 22.6, 1, 26)
    return b


def pruefe(b):
    f = b.frei(20.4, 9)
    knoten = [p for p in b.zaehle('muddy_mangrove_roots')]
    if len(knoten) != 6 or any(p[1] != 0 or abs(math.hypot(p[0], p[2]) - 12) > 1 for p in knoten):
        f.append('Knoten falsch: %s' % knoten)
    return f


ANSICHTEN = [('eingang', 0, 0, -16, 0, -12), ('mitte', 0, 0, -4, 0, -20), ('zurueck', 0, 0, 14, 180, -10), ('oben', 0, 15, -19, 0, 40), ('west', 12, 0, -6, 100, -12), ('ost', -12, 0, 6, -115, -10)]
