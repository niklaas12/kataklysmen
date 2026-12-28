"""Die Riesengiesserei des Aschenschmieds (Id glutfuerst): eine geborstene Werkhalle im Lavasee eines Kraters.

Ebenen: Hallenboden aus Platten, zwischen denen offene Lavarinnen laufen (y 0, wird bei Lavaschueben geflutet), Barrenstapel (+1, +2),
zwei Ladebuehnen (+3), der Riesenamboss (+5), Ecktuerme mit Laufstegen und Bogenbruecke (+7), darueber die Kranbahnen mit der
Giesspfanne (+14). Dampfduesen werfen vom Boden auf die Stege und von zwei Tuermen auf die Kranbahn, zu Fuss fuehren Rampen hinauf.
Blickachse vom Tunnel (Norden): Halle, Amboss, dahinter das gluehende Maul der Esse, eingerahmt von der Bogenbruecke.
"""
from arenabau import *

STIMMUNG = (0x1A0A0B, 0x5C1F14, 0xD4642B, 0xFFB892, 0.58, 150)
SEE = 38.0
ZIEGEL = Mix(('polished_blackstone_bricks', 52), ('cracked_polished_blackstone_bricks', 22), ('deepslate_tiles', 14), ('blackstone', 12), skala=4)
SCHLACKE = Mix(('blackstone', 34), ('basalt[axis=y]', 30), ('smooth_basalt', 20), ('deepslate', 16), skala=4)
GLUT = Mix(('magma_block', 50), ('shroomlight', 22), ('orange_stained_glass', 12), ('ochre_froglight', 16), skala=2.5)
KUPFER = Mix(('waxed_oxidized_cut_copper', 55), ('waxed_weathered_cut_copper', 45), skala=3)
ROHR = Mix(('waxed_oxidized_copper', 60), ('waxed_weathered_copper', 40), skala=3)
STEG = Mix(('tuff_bricks', 62), ('polished_tuff', 38), skala=3)
AMBOSS = Mix(('deepslate_tiles', 45), ('polished_deepslate', 35), ('gray_concrete', 20), skala=3)
BAHN = Mix(('waxed_weathered_cut_copper', 45), ('waxed_exposed_cut_copper', 30), ('waxed_oxidized_cut_copper', 25), skala=3)
STAHL = 'light_gray_concrete'
FALL = 'lava[level=8]'

# Platten des Hallenbodens (x0, z0, x1, z1), dazwischen laufen die Rinnen. Jede Platte ist eine Lavazone.
PLATTEN = [(-8, -32, 8, -23), (-23, -31, -11, -22), (11, -30, 23, -22),
           (-28, -19, -16, -12), (-13, -20, -6, -9), (-3, -20, 7, -8), (10, -19, 15, -10), (18, -19, 28, -13),
           (-21, -9, -11, 2), (-8, -6, 2, 4), (5, -5, 12, 5), (15, -7, 21, 3),
           (-22, 5, -14, 14), (-11, 7, -2, 15), (1, 8, 11, 15), (14, 6, 22, 15),
           (-28, 18, -16, 28), (15, 18, 27, 28)]
# Barrenstapel: x0, z0, x1, z1, Hoehe. Wer hier steht, den erreicht ein Lavaschub nicht
BLOECKE = [(13, -28, 16, -26, 1), (19, -26, 21, -24, 2), (-12, -16, -9, -14, 2), (11, -17, 13, -15, 1), (-24, -17, -21, -15, 1), (22, -17, 25, -15, 1),
           (-15, -2, -12, 0, 1), (-7, -1, -5, 1, 2), (6, -4, 8, -2, 1), (17, -5, 19, -3, 2), (-19, 9, -17, 11, 2), (-9, 9, -6, 11, 1),
           (4, 9, 6, 10, 1), (17, 7, 19, 9, 1), (-25, 24, -22, 26, 2), (19, 21, 22, 23, 1), (-4, -18, -2, -16, 1)]
TUERME = [(-25, -19), (25, -19), (-25, 16), (25, 16)]
# Dampfduesen: x, z, so hoch wirft sie (y), Hoehe der Oeffnung
DUESEN = [(-15, -8, 9, 1), (-14, -25, 9, 1), (13, -18, 9, 1), (18, 0, 9, 1), (-16, 12, 9, 1), (16, 13, 9, 1), (-4, 14, 9, 1), (23, 13, 17, 8), (-23, -16, 17, 8)]
OBEN = 14                                                          # Kranbahn
BAHN_X = 20
PFANNE = (9, 9, 4)


def oval(X, Z):
    """Abstand von der Mitte als abgerundetes Rechteck: Der Krater folgt der Halle, statt sie einzukreisen."""
    return 38 * ((np.abs(X) / 38) ** 4 + (np.abs(Z + 1) / 37) ** 4) ** 0.25


def abstand(W, w):
    return (W - w + 180) % 360 - 180


def bogen(x):
    """Hoehe der Bogenbruecke: in der Mitte drei Bloecke hoeher, damit der Blick auf die Esse frei bleibt."""
    return 7 + int(3.7 * max(0.0, 1 - (x / 18.0) ** 2))


def halle(b):
    X, Z = b.X, b.Z
    S = oval(X, Z)
    see = (S <= 47) | ((np.abs(X) <= 25) & (Z > 0) & (Z <= 59))
    b.schicht(-2, see, 'basalt[axis=y]')
    b.schicht(-1, see, SCHLACKE)
    b.schicht(0, see, 'lava')
    boden = Mix(('smooth_basalt', 58), ('polished_blackstone_bricks', 20), ('cracked_polished_blackstone_bricks', 12), ('blackstone', 10), skala=4, fein=0.15, saat=3)
    rand = Mix(('polished_blackstone_bricks', 40), ('cracked_polished_blackstone_bricks', 30), ('gilded_blackstone', 12), ('blackstone', 18), skala=2)
    for i, (x0, z0, x1, z1) in enumerate(PLATTEN):
        m = (X >= x0) & (X <= x1) & (Z >= z0) & (Z <= z1)
        # abgebrochene Ecken und angefressene Kanten
        kante = np.minimum(np.minimum(X - x0, x1 - X), np.minimum(Z - z0, z1 - Z))
        ecke = np.minimum(X - x0, x1 - X) + np.minimum(Z - z0, z1 - Z)
        m &= ~((ecke <= 2) & (rausch(X, i * 9, Z, 2.0, 31) > 0.45)) & ~((kante == 0) & (rausch(X, i * 5, Z, 1.8, 32) > 0.70))
        b.schicht(0, m, boden)
        b.schicht(0, m & (kante == 0), rand)
        b.schicht(0, m & (kante == 2) & ((X + Z) % 2 == 0), 'polished_basalt[axis=y]')
        b.zonen['platte%d' % i] = m
    # In der Mitte jeder grossen Platte eine Gussform: Rille, in der noch Glut steht
    for i in (0, 5, 8, 13, 16, 17):
        x0, z0, x1, z1 = PLATTEN[i]
        cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
        m = (np.maximum(np.abs(X - cx), np.abs(Z - cz)) == 2) & ((X + Z) % 3 != 0)
        b.schicht(0, m & b.zonen['platte%d' % i], 'chiseled_polished_blackstone')
    roste(b)
    for x0, z0, x1, z1, h in BLOECKE:
        b.quader(x0, 1, z0, x1, 1, z1, 'polished_deepslate')
        b.quader(x0, 1, z0, x1, 1, z0, 'chiseled_deepslate')
        if h > 1:                                                  # oben ein zweiter Barren, kuerzer: eine Stufe bleibt frei
            b.quader(x0 + 1, 2, z0, x1, 2, z1, 'polished_deepslate')
            b.quader(x0 + 1, 2, z0 + 1, x1, 2, z0 + 1, 'waxed_cut_copper')


def roste(b):
    """Gitterroste ueber die Rinnen: zwischen je zwei Platten, die sich gegenueberliegen, damit man auch gehen kann."""
    n = 0
    for i, (ax0, az0, ax1, az1) in enumerate(PLATTEN):
        for bx0, bz0, bx1, bz1 in PLATTEN[i + 1:]:
            for quer in (False, True):
                a0, a1, c0, c1 = (az0, az1, bz0, bz1) if quer else (ax0, ax1, bx0, bx1)      # Laengs: Ueberlappung
                p0, p1, q0, q1 = (ax0, ax1, bx0, bx1) if quer else (az0, az1, bz0, bz1)      # quer: Luecke
                lo, hi = max(a0, c0), min(a1, c1)
                von, bis = (p1 + 1, q0 - 1) if q0 > p1 else (q1 + 1, p0 - 1)
                if hi - lo < 4 or not 0 <= bis - von <= 3:
                    continue
                m = (lo + hi) // 2 + (n % 3) - 1
                n += 1
                if quer:
                    b.quader(von - 1, 0, m - 1, bis + 1, 0, m + 1, 'waxed_oxidized_copper_grate')
                else:
                    b.quader(m - 1, 0, von - 1, m + 1, 0, bis + 1, 'waxed_oxidized_copper_grate')


def halden(b):
    """Schlackehalden in zwei Ecken: natuerliche Stufen statt gerader Platten."""
    X, Z = b.X, b.Z
    for cx, cz, r, hoch in ((-21, -30, 7.5, 3.6), (24, 26, 6.5, 3.2)):
        d = np.hypot((X - cx) * 0.9, Z - cz)
        H = hoch * (1 - d / r) + 1.1 * (rausch(X, 0, Z, 3.0, 88) - 0.5) + 0.6
        m = (d < r) & (H >= 1) & (b.a[:, 0 - b.unten, :] != b.id('lava')) & (b.a[:, 1 - b.unten, :] == 0)
        b.gelaende(m, np.where(m, H, 0), Mix(('blackstone', 34), ('basalt[axis=y]', 22), ('smooth_basalt', 22), ('gravel', 14), ('magma_block', 8), skala=2.5), 1, 3, np.where(m, H, 0))


def amboss(b):
    """Der Riesenamboss, begehbar: der Platz des Schmieds fuer die drei Schlaege und den letzten Guss."""
    b.quader(-9, 0, 18, 9, 0, 28, ZIEGEL)
    b.quader(-7, 1, 19, 7, 1, 27, 'polished_blackstone_bricks')
    b.quader(-4, 2, 20, 4, 3, 26, AMBOSS)
    b.quader(-6, 4, 19, 6, 4, 27, AMBOSS)
    b.quader(-9, 5, 18, 9, 5, 28, 'polished_deepslate')
    b.quader(-8, 5, 19, 8, 5, 27, AMBOSS)
    b.quader(-2, 5, 21, 2, 5, 25, 'magma_block')
    for i, w in enumerate((4, 3, 2, 1)):                           # Horn
        b.quader(10 + i, 5, 23 - w, 10 + i, 5, 23 + w, 'polished_deepslate')
        if w > 1:
            b.quader(10 + i, 4, 24 - w, 10 + i, 4, 22 + w, AMBOSS)
    # links Stufen aus Kupfer, vorn rechts ein Haufen aus Barren
    for i in range(5):
        b.quader(-10 - i, 0, 21, -10 - i, 4 - i, 25, 'waxed_oxidized_cut_copper' if i % 2 else 'waxed_weathered_cut_copper')
    for i in range(4):
        b.quader(3, 0, 17 - i, 7, 4 - i, 17 - i, 'polished_deepslate')
        b.quader(4 + i % 2, 4 - i, 17 - i, 5 + i % 2, 4 - i, 17 - i, 'waxed_cut_copper')
    # Foerderbaender von den Tuermen herab, das westliche traegt noch gluehende Barren
    for s in (-1, 1):
        for i in range(10):
            x, y = s * (19 - i), 7 - (i > 3) - (i > 7)
            b.quader(x, y, 22, x, y, 24, STEG if s > 0 else BAHN)
            b.block(x, y - 1, 23, 'waxed_oxidized_copper')
            if s < 0 and i in (2, 6):
                b.block(x, y, 23, 'magma_block')


def tuerme(b):
    """Vier Ecktuerme auf Beinen, unten begehbar, mit Zahnraedern aus Kupfer. Ihr Fuss gehoert zum Boden: Auch er wird geflutet."""
    X, Z = b.X, b.Z
    for i, (cx, cz) in enumerate(TUERME):
        fuss = (np.abs(X - cx) <= 5) & (np.abs(Z - cz) <= 5) & (b.a[:, 0 - b.unten, :] == b.id('lava'))
        b.schicht(0, fuss, Mix(('polished_blackstone_bricks', 60), ('cracked_polished_blackstone_bricks', 40), skala=3))
        b.zonen['platte%d' % (len(PLATTEN) + i)] = fuss
        for dx in (-4, 4):
            for dz in (-4, 4):
                x0, z0 = cx + dx - (dx > 0), cz + dz - (dz > 0)
                b.quader(x0, -1, z0, x0 + 1, 6, z0 + 1, ZIEGEL)
                b.quader(x0, 5, z0, x0 + 1, 5, z0 + 1, 'waxed_oxidized_cut_copper')
        b.quader(cx - 5, 7, cz - 5, cx + 5, 7, cz + 5, STEG)
        b.quader(cx - 3, 7, cz - 3, cx + 3, 7, cz + 3, 'waxed_cut_copper')
        b.quader(cx - 2, 7, cz - 2, cx + 2, 7, cz + 2, STEG)
        b.quader(cx - 1, 7, cz - 1, cx + 1, 7, cz + 1, 'gilded_blackstone')
        for dx in (-5, 5):
            for dz in (-5, 5):
                b.quader(cx + dx, 6, cz + dz, cx + dx, 6, cz + dz, 'polished_blackstone_brick_stairs[facing=%s,half=top]' % ('west' if dx > 0 else 'east'))
        # Aussen hohe Pfosten mit Feuerschalen, sie rahmen den Blick
        ax, az = (1 if cx > 0 else -1), (1 if cz > 0 else -1)
        if cx * cz > 0:                                            # auf den anderen beiden steht das Obergeschoss
            px, pz = cx + 5 * ax, cz + 5 * az
            b.quader(px, 8, pz, px, 13, pz, 'polished_blackstone_brick_wall')
            b.quader(px - 1, 14, pz - 1, px + 1, 14, pz + 1, 'polished_blackstone_brick_slab[type=top]')
            b.block(px, 14, pz, 'netherrack')
            b.block(px, 15, pz, 'fire')
        zahnrad(b, cx, 3.0, cz - 5 * az, 'z', 2.6)


def zahnrad(b, cx, cy, cz, achse, r):
    """Zahnrad flach an einer Wand: volle Scheibe, heller Ring, Nabe, acht kurze Zaehne."""
    k = int(math.ceil(r + 1.5))
    zahn = {(runde(math.cos(math.radians(w)) * (r + 1.0) + q * -math.sin(math.radians(w))), runde(math.sin(math.radians(w)) * (r + 1.0) + q * math.cos(math.radians(w))))
            for w in range(0, 360, 45) for q in ((0,) if r < 3 else (-0.5, 0.5))}
    for i in range(-k, k + 1):
        for j in range(-k, k + 1):
            d = math.hypot(i, j)
            if d > r + 0.35 and (i, j) not in zahn:
                continue
            m = 'gilded_blackstone' if d < 0.6 else 'waxed_exposed_cut_copper' if d < r * 0.38 else 'waxed_copper_block' if r * 0.55 < d < r * 0.8 else 'waxed_oxidized_copper'
            p = (cx + i, cy + j, cz) if achse == 'z' else (cx, cy + j, cz + i)
            b.block(*p, m, 'luft')


def buehnen(b):
    """Ladebuehnen (+3) im Westen und Osten, von dort Treppen auf die Laufstege."""
    for s, z0, z1, mitte, treppe in ((-1, -10, 8, -2, (6, -1)), (1, -12, 6, 1, (-10, 1))):
        xa, xi = 33 * s, 23 * s
        b.quader(xi, 0, z0, xa, 2, z1, SCHLACKE)
        b.quader(xi, 3, z0, xa, 3, z1, Mix(('polished_blackstone_bricks', 70), ('cracked_polished_blackstone_bricks', 30), skala=3))
        b.quader(xi, 3, z0, xi, 3, z1, 'waxed_weathered_cut_copper')
        # Glut hinter Gittern in der Front
        for z in range(z0 + 1, z1, 3):
            if abs(z - mitte) <= 3:
                continue
            b.quader(xi, 1, z, xi, 2, z, 'iron_bars')
            b.quader(xi + s, 1, z, xi + s, 2, z, 'shroomlight')
        # drei breite Stufen aus der Halle herauf
        for i in range(3):
            b.quader(xi - s * (i + 1), 0, mitte - 2, xi - s * (i + 1), 2 - i, mitte + 2, 'polished_blackstone_bricks' if i != 1 else 'polished_deepslate')
        # vier Stufen zum Laufsteg darueber
        z, weg = treppe
        for i in range(4):
            b.quader(26 * s, 4, z + weg * i, 27 * s, 4 + i, z + weg * i, 'polished_deepslate')
    # Erzhaufen und Barren als Beiwerk auf den Buehnen
    b.quader(-33, 4, 5, -31, 4, 8, 'raw_iron_block')
    b.quader(-33, 5, 6, -32, 5, 8, 'raw_iron_block')
    b.block(-31, 5, 8, 'raw_copper_block')
    b.quader(-25, 4, -10, -23, 4, -9, 'coal_block')
    b.quader(31, 4, -12, 33, 4, -10, 'raw_gold_block')
    b.quader(32, 5, -12, 33, 5, -11, 'raw_copper_block')
    b.quader(24, 4, 5, 26, 4, 6, 'coal_block')
    b.block(25, 5, 6, 'coal_block')


def stege(b):
    """Laufstege (+7) zwischen den Tuermen und die Bogenbruecke quer durch die Halle, die in Phase 3 einstuerzt (der Kran schon in Phase 2)."""
    for s in (-1, 1):
        b.quader(28 * s, 7, -13, 33 * s, 7, 10, STEG)
        b.quader(28 * s, 7, -13, 28 * s, 7, 10, 'waxed_weathered_cut_copper')
        for z in (-8, -1, 6):                                      # Stuetzen aussen, auf der Buehne
            b.quader(32 * s, 4, z, 33 * s, 6, z, ZIEGEL)
    b.quader(-19, 7, -23, -1, 7, -21, STEG)                        # Norden, in der Mitte abgebrochen
    b.quader(2, 7, -23, 19, 7, -21, STEG)
    for x, z in ((-1, -23), (-1, -22), (2, -21), (3, -21), (2, -22)):
        b.block(x, 7, z, 'air')
    for x in range(-27, 28):
        y = bogen(x)
        b.quader(x, y, -6, x, y, -4, 'waxed_oxidized_cut_copper')
        b.block(x, y, -5, 'waxed_oxidized_copper_grate')
        b.block(x, y - 1, -5, 'waxed_weathered_copper')            # Traeger
        if abs(x) <= 18 and x % 4 == 0:
            b.block(x, y + 1, -6 if x % 8 == 0 else -4, 'waxed_oxidized_cut_copper_slab[type=bottom]')
    b.kaesten['bruecke'] = [(-18, 6, -7, 18, 12, -3)]
    # Sperrt der Schmied die Stege, faellt jedes Mal einer davon
    b.kaesten['steg0'] = [(-19, 7, -23, -1, 9, -21)]
    b.kaesten['steg1'] = [(2, 7, -23, 19, 9, -21)]
    b.kaesten['steg2'] = [(-19, 5, 22, -10, 9, 24)]
    b.kaesten['steg3'] = [(10, 5, 22, 19, 9, 24)]
    # Pfeiler unter den Stegen, zugleich Deckung
    for x, z in ((-10, -23), (9, -23)):
        b.quader(x, 0, z, x + 1, 6, z + 1, ZIEGEL)
        b.quader(x, 3, z, x + 1, 3, z + 1, 'waxed_oxidized_cut_copper')


def kranbahn(b):
    """Zwei Schienen (+14) entlang der Halle, dazwischen der Kran mit der Giesspfanne. Rampen von den Laufstegen, zwei Obergeschosse."""
    y = OBEN
    for s in (-1, 1):
        b.quader(19 * s, y, -24, 21 * s, y, 21, BAHN)
        b.quader(20 * s, y, -24, 20 * s, y, 21, 'waxed_oxidized_copper_grate')
        b.quader(20 * s, y - 1, -24, 20 * s, y - 1, 21, 'waxed_weathered_copper')
        # Saeulen der Bahn: Deckung am Boden, oben Traeger
        for z in (-8, 5):
            b.quader(20 * s, 0, z, 21 * s, y - 1, z + 1, ZIEGEL)
            b.quader(20 * s, 1, z, 21 * s, 1, z + 1, 'chiseled_polished_blackstone')
            b.quader(20 * s, y - 2, z - 1, 21 * s, y - 2, z + 2, 'waxed_oxidized_cut_copper')
        for z in (-23, -15, 12, 20):
            b.quader(20 * s, 8, z, 20 * s, y - 1, z, 'polished_blackstone_brick_wall')
    # Obergeschosse: im Suedwesten und im Nordosten, darunter bleiben sechs Bloecke Luft
    for s, z0, z1 in ((-1, 10, 20), (1, -23, -13)):
        b.quader(22 * s, y, z0, 33 * s, y, z1, STEG)
        b.quader(22 * s, y, z0, 33 * s, y, z0, 'waxed_weathered_cut_copper')
        b.quader(22 * s, y, z1, 33 * s, y, z1, 'waxed_weathered_cut_copper')
        b.quader(26 * s, y, (z0 + z1) // 2 - 1, 28 * s, y, (z0 + z1) // 2 + 1, 'gilded_blackstone')
        for z in (z0, z1):
            b.quader(30 * s, 8, z, 30 * s, y - 1, z, 'polished_blackstone_brick_wall')
        z = z1 if s < 0 else z0                                     # Feuerschale aussen
        b.quader(32 * s, y + 1, z, 33 * s, y + 1, z, 'polished_blackstone_bricks')
        b.block(33 * s, y + 2, z, 'netherrack')
        b.block(33 * s, y + 3, z, 'fire')
    # Rampen: je zwei Bloecke weit eine Stufe
    for i in range(14):
        h = 8 + i // 2
        for s, z in ((-1, -4 + i), (1, 1 - i)):
            b.quader(31 * s, h, z, 33 * s, h, z, STEG if i % 2 else 'waxed_weathered_cut_copper')
            b.quader(31 * s, h - 1, z, 33 * s, h - 1, z, 'polished_tuff')
            if i in (5, 10):
                b.quader(33 * s, 8, z, 33 * s, h - 2, z, ZIEGEL)
    # Kran: Traeger, Laufkatze als Tor, Pfanne an Ketten
    px, py, pz = PFANNE
    b.quader(-18, y, 3, 18, y, 5, BAHN)
    b.quader(-18, y - 1, 4, 18, y - 1, 4, 'waxed_oxidized_copper')
    for x in range(-18, 19, 3):
        b.block(x, y + 1, 3 if x % 2 else 5, 'waxed_oxidized_cut_copper_slab[type=bottom]')
        b.block(x, y - 2, 4, 'waxed_weathered_copper')
    for z in (2, 6):
        b.quader(px - 1, y - 1, z, px + 1, y + 3, z, KUPFER)
    b.quader(px - 1, y + 4, 2, px + 1, y + 4, 6, KUPFER)
    b.block(px, y + 5, pz, 'shroomlight')
    pfanne(b, px, py, pz)
    b.kaesten['kran'] = [(-18, y - 2, 2, 18, y + 6, 6), (px - 4, 6, pz - 4, px + 4, y - 1, pz + 4)]
    # Was nach und nach wegbricht, wenn der Schmied die obere Ebene sperrt. Obergeschosse und Rampen bleiben
    b.kaesten['bahn0'] = [(-21, y - 1, -24, -19, y + 2, -10)]
    b.kaesten['bahn1'] = [(19, y - 1, 8, 21, y + 2, 21)]


def pfanne(b, px, py, pz):
    """Giesspfanne: dicker Kessel aus Deepslate mit Kupferreifen, randvoll, an einer Stelle laeuft sie ueber."""
    for y in range(py - 2, py + 3):
        r = {py - 2: 1.9, py - 1: 2.6}.get(y, 3.0)
        for i in range(-3, 4):
            for j in range(-3, 4):
                d = math.hypot(i, j)
                if d > r + 0.35:
                    continue
                rand = d > r - 0.8 or y == py - 2
                b.block(px + i, y, pz + j, ('waxed_exposed_cut_copper' if y in (py, py + 2) else 'polished_deepslate') if rand else ('lava' if y == py + 1 else 'magma_block') if y < py + 2 else 'air')
    for z in (pz - 3, pz + 3):
        b.quader(px, py + 2, z, px, OBEN - 2, z, 'chain[axis=y]')


def saeulen(b):
    """Freie Pfeiler und umgestuerzte Rohre in der Halle: Hinter ihnen kommt keine Druckwelle an."""
    for x, z, h in ((-12, 3, 6), (13, 5, 5), (8, -9, 5), (-14, -11, 6), (0, 6, 4)):
        b.quader(x, 0, z, x + 1, h, z + 1, ZIEGEL)
        b.quader(x, 1, z, x + 1, 1, z + 1, 'chiseled_polished_blackstone')
        b.quader(x, h, z, x + 1, h, z + 1, 'waxed_oxidized_cut_copper')
    b.block(-12, 7, 3, 'polished_blackstone_bricks')
    b.block(9, 6, -9, 'polished_blackstone_bricks')


def rippen(b):
    """Reste des Hallendachs: gebrochene Rippen aus Kupfer hoch ueber den Koepfen."""
    for z, punkte in ((-17, [(-37, 8, -17), (-35, 22, -17), (-27, 31, -17), (-15, 35, -17)]), (-15, [(37, 8, -15), (35, 21, -15), (28, 29, -15)]),
                      (9, [(-37, 8, 9), (-35, 21, 9), (-28, 29, 9)]), (11, [(37, 8, 11), (35, 22, 11), (27, 31, 11), (13, 35, 11)])):
        b.ast(punkte, [1.7, 1.5, 1.2, 0.9], ROHR, 'luft')
        x, y, zz = punkte[-1]
        for i in range(1, 6):
            b.block(x, y - i, zz, 'chain[axis=y]', 'luft')


def duesen(b):
    for x, z, _, y in DUESEN:
        b.quader(x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, 'polished_deepslate')
        b.block(x, y - 1, z, 'waxed_copper_grate')
        b.block(x, y - 2, z, 'magma_block')
        for dx, dz in ((-1, -1), (1, 1), (-1, 1), (1, -1)):
            b.block(x + dx, y - 1, z + dz, 'waxed_copper_block')


def krater(b):
    """Kraterwand aus Basaltsaeulen: jede Saeule eine Zelle, nach aussen immer hoeher."""
    X, Z, W = b.X, b.Z, b.W
    S = oval(X, Z)
    r = b.zufall
    g = np.arange(-67, 68, 3.3)
    kx, kz = np.meshgrid(g, g, indexing='ij')
    kx = (kx + r.uniform(-1.3, 1.3, kx.shape)).ravel()
    kz = (kz + r.uniform(-1.3, 1.3, kz.shape)).ravel()
    nr, naht = naechste(X, Z, kx, kz)
    naht = naht < 0.75
    ks = oval(kx, kz)
    h = np.interp(ks, [SEE, SEE + 2, SEE + 6, SEE + 11, SEE + 17, SEE + 22], [-1.5, 4, 13, 25, 34, 38])
    h = h + 12 * (rausch(kx, 0, kz, 15, 71) - 0.5) + r.uniform(-3, 3, len(h))
    h[ks < SEE + 0.3] = -5
    h[(ks > SEE - 1.5) & (ks < SEE + 1.4) & (r.random(len(h)) < 0.35)] = 1.5
    H = h[nr]
    faelle = (22, 158, 205, 336)
    lang = SEE + 4.6
    bogenlang = lambda w: abstand(W, w) * math.pi / 180 * 42
    for w in faelle:
        s = bogenlang(w)
        H = np.where((np.abs(s) < 6) & (S > lang - 1.2), np.maximum(H, 27 - np.abs(s) * 0.7 + 2 * (rausch(X, 0, Z, 2, 72) - 0.5)), H)
        H = np.where((np.abs(s) < 3.6) & (S <= lang), -1, H)
    esse_ = (np.abs(X) <= 26) & (Z > 0) & (S > SEE - 5)
    tunnel = (np.abs(X) <= 6) & (Z < 0)
    H = np.where(esse_ & (Z < 58), np.where(np.abs(X) <= 21, -1, np.minimum(H, 7)), H)
    H = np.where(tunnel & (Z > -39), -1, H)
    m = (S > SEE) & (np.maximum(np.abs(X), np.abs(Z)) <= 64) & (H >= 0.5)
    H = np.where(m, np.floor(H), -1)
    art = r.random(len(h))[nr]
    for a, e, mat in ((0, 0.34, 'basalt[axis=y]'), (0.34, 0.54, 'polished_basalt[axis=y]'), (0.54, 0.70, 'blackstone'), (0.70, 0.85, 'deepslate[axis=y]'), (0.85, 1.01, 'smooth_basalt')):
        b.gelaende(m & (art >= a) & (art < e), H, mat, 0, 2, H)
    b.turm(0, 0, m & (S < 48), 'basalt[axis=y]')
    for y in range(0, 7):
        k = m & naht & (H >= y) & (rausch(X, y * 1.4, Z, 3.4, 73) > 0.58 + 0.05 * y)
        b.schicht(y, k, 'magma_block', 'fest')
    for w in faelle:
        s = bogenlang(w)
        fall = (np.abs(s) < 2.6) & (S > lang - 0.8) & (S <= lang + 0.6)
        rahmen = (np.abs(s) < 4.6) & (S > lang - 1.8) & (S <= lang + 1.8)
        b.turm(0, 26, rahmen & (S > lang + 0.6), SCHLACKE)
        b.turm(0, 26, rahmen & (np.abs(s) >= 2.6) & (S > lang - 0.8), SCHLACKE)
        b.turm(1, 23, (np.abs(s) < 2.6) & (S <= lang - 0.8) & (S > SEE), 'air')
        b.turm(1, 23, fall, FALL)
        b.schicht(24, fall, 'lava')
        b.turm(25, 26, rahmen, SCHLACKE)
        b.turm(23, 26, rahmen & (np.abs(s) < 4) & (S <= lang - 0.8), 'polished_blackstone_bricks')


def esse(b):
    """Der Ofen: Sockel, Maul mit Lavavorhang, Rauchfang mit Kupferbaendern, Schornstein mit Rauch."""
    x, y, z = (v.ravel() for v in np.meshgrid(np.arange(-23, 24), np.arange(0, 57), np.arange(34, 62), indexing='ij'))
    z0 = z - 1
    ax = np.abs(x)
    stufen = [0, 5, 6, 25, 26, 28, 41, 42, 56]
    breit = np.interp(y, stufen, [20.4, 20.4, 17.4, 17.4, 19, 19, 8, 6, 6])
    vorn = np.interp(y, stufen, [36, 36, 38, 38, 36.5, 36.5, 43.5, 45, 45])
    k = (ax <= breit) & (z0 >= vorn) & (z0 <= np.where(y > 41, 56, 58)) & ((ax > breit - 2.2) | (z0 < vorn + 2.5) | (z0 > 54) & (y > 31))
    b.fuell(x[k], y[k], z[k], ZIEGEL)
    for h in (5, 26, 28, 42, 48, 55):
        q = k & (y == h) & ((z0 < vorn + 1) | (ax > breit - 1))
        b.fuell(x[q], y[q], z[q], KUPFER if h in (26, 42, 48, 55) else 'chiseled_polished_blackstone')
    q = k & (y == 27) & (z0 < vorn + 1) & (x % 3 == 0)
    b.fuell(x[q], y[q], z[q], 'gilded_blackstone')
    for px in (-17, -13, 13, 17):
        b.quader(px, 0, 37, px, 25, 37, 'polished_basalt[axis=y]')
        b.block(px, 26, 36, 'polished_blackstone_brick_stairs[facing=south,half=top]')
    maul = lambda r: (ax <= r) & (y >= 6) & (y <= 13 + np.sqrt(np.maximum(0, r * r - x * x)))

    def setze(m, mat):
        b.fuell(x[m], y[m], z[m], mat)
    setze(maul(12.2) & (z0 >= 47) & (z0 <= 49), ZIEGEL)
    setze(maul(11.5) & ~maul(10.1) & (z0 >= 36) & (z0 <= 39), 'polished_blackstone_bricks')
    setze(maul(11.5) & ~maul(10.1) & (z0 == 36) & ((x + y) % 2 == 0), 'gilded_blackstone')
    setze(maul(10.1) & (z0 >= 34) & (z0 <= 46), 'air')
    setze(maul(9.6) & (z0 == 47), 'air')
    setze(maul(10.8) & (z0 == 48), FALL)
    setze(maul(10.8) & (z0 == 48) & (y == np.floor(13 + np.sqrt(np.maximum(0, 10.8 ** 2 - x * x)))), 'lava')
    b.quader(-12, 4, 37, 12, 4, 50, 'polished_blackstone_bricks')
    b.quader(-12, 5, 38, 12, 5, 50, ZIEGEL)
    b.quader(-11, 5, 41, 11, 5, 49, 'lava')
    r = b.zufall
    for _ in range(110):
        gx, gz = int(r.integers(-10, 11)), int(r.integers(41, 48))
        b.quader(gx, 5, gz, gx, 5 + int(r.integers(0, 4) * (gz > 43)), gz, GLUT)
    for px in (-8, 0, 8):
        b.quader(px - 1, 1, 36, px + 1, 6, 36, 'polished_blackstone_bricks')
        b.quader(px, 1, 36, px, 5, 36, FALL)
        b.quader(px, 5, 37, px, 5, 40, 'lava')
        b.quader(px, 6, 36, px, 6, 37, 'polished_blackstone_brick_slab[type=bottom]')
    for px, l in ((-8, 2), (-6, 3), (-4, 4), (-2, 2), (0, 4), (2, 3), (4, 4), (6, 2), (8, 3)):
        o = int(13 + math.sqrt(10.1 ** 2 - px * px))
        for i in range(l):
            b.block(px, o - i, 38, 'polished_blackstone_bricks' if i < l - 1 else 'polished_blackstone_brick_wall')
    for px in (-8, -4, 0, 4, 8):
        for h in range(31, 36 - (abs(px) > 6)):
            v = int(math.ceil(np.interp(h, [28, 41], [36.5, 43.5]))) + 1
            b.quader(px, h, v, px, h, v + 2, 'air')
            b.block(px, h, v, 'iron_bars')
            b.block(px, h, v + 2, 'shroomlight')
    for px in (-3, 0, 3):
        for pz in (49, 53):
            b.block(px, 55, pz, 'hay_block')
            b.block(px, 56, pz, 'campfire[lit=true,signal_fire=true]')
    # grosse Raeder und Rohre an der Front: Kupfergruen gegen das Orange der Glut
    zahnrad(b, -16, 17, 36, 'z', 4.6)
    zahnrad(b, 16, 11, 36, 'z', 3.2)
    zahnrad(b, 17, 19, 36, 'z', 2.8)
    for px in (-22, 22):
        b.ast([(px, 0, 39), (px, 22, 39), (px * 0.8, 31, 42), (px * 0.45, 35, 43)], [1.9, 1.9, 1.6, 1.6], ROHR)


def werkzeug(b):
    """Hammer und halbfertige Klinge der Riesen im See, daneben zwei Blasebaelge an der Esse."""
    kopf = Mix(('polished_deepslate', 55), ('deepslate_tiles', 45), skala=3)
    b.quader(28, 0, 30, 37, 1, 38, SCHLACKE)
    b.quader(29, 2, 31, 36, 7, 37, kopf)
    b.quader(28, 3, 32, 37, 6, 36, 'polished_deepslate')
    for h in (2, 7):
        b.quader(29, h, 31, 36, h, 31, KUPFER)
        b.quader(29, h, 31, 29, h, 37, KUPFER)
    b.ast([(32.5, 7, 34), (26, 34, 42)], [2.0, 1.7], 'stripped_dark_oak_wood')
    # Klinge: Spitze in der Lava, Breitseite zur Halle
    for y in range(0, 26):
        w = 1 if y < 2 else 2 if y < 6 else 3
        m = GLUT if y < 5 else Mix(('orange_concrete', 60), ('magma_block', 40)) if y < 8 else STAHL
        b.quader(-33 - w, y, 32, -33 + w, y, 33, m)
        if y >= 6:
            b.quader(-33, y, 32, -33, y, 33, 'gray_concrete')
    b.quader(-39, 26, 31, -27, 27, 34, KUPFER)
    b.quader(-39, 26, 31, -38, 27, 34, 'gilded_blackstone')
    b.quader(-28, 26, 31, -27, 27, 34, 'gilded_blackstone')
    b.quader(-34, 28, 32, -32, 34, 33, 'dark_oak_wood')
    b.quader(-35, 35, 31, -31, 37, 34, KUPFER)
    b.quader(-34, 36, 31, -32, 36, 31, 'shroomlight')
    b.ellipse((-33, -0.5, 32.5), (5.4, 1.6, 4.2), SCHLACKE, 'luft')
    # Blasebaelge: Holzbretter mit ledernen Falten, die Duese zeigt zum Ofen
    for s in (-1, 1):
        for i in range(8):
            z = 30 + i
            h = 1 + int(5.4 * (1 - i / 9.0))
            falte = i % 2
            b.quader(s * (13 + falte), 1, z, s * (20 - falte), h, z, 'brown_terracotta' if falte else 'dark_oak_planks')
            b.quader(s * 13, h + 1, z, s * 20, h + 1, z, 'spruce_planks')
            b.quader(s * 13, 0, z, s * 20, 0, z, 'dark_oak_planks')
        b.quader(s * 16, 1, 38, s * 17, 2, 38, 'waxed_copper_block')
        b.ast([(s * 16.5, 7, 30), (s * 16.5, 10, 28.5)], [0.5], 'chain[axis=y]', 'luft')


def eingang(b):
    """Tunnel in der Kraterwand, davor der Kai mit Bannern."""
    X, Z = b.X, b.Z
    b.quader(-9, 0, -50, 9, 16, -39, SCHLACKE)
    bogen_ = 5 + np.sqrt(np.maximum(0, 16.5 - X ** 2))
    b.raum(1, 11, lambda y: (np.abs(X) <= 4) & (Z >= -49) & (Z <= -39) & (y <= bogen_), 'air')
    b.raum(0, 12, lambda y: (Z == -39) & (np.abs(X) <= 6) & ((np.abs(X) > 4) | (y > bogen_)) & (y <= 7 + np.sqrt(np.maximum(0, 37 - X ** 2)) * 0.8), 'polished_blackstone_bricks')
    b.quader(-4, 0, -49, 4, 0, -32, 'polished_blackstone_bricks')
    b.quader(-4, 1, -49, 4, 9, -46, SCHLACKE)
    for x in range(-3, 4):
        b.quader(x, 1, -45, x, 1 + int(b.zufall.integers(0, 4)), -45, SCHLACKE)
    for x in (-6, 6):
        b.quader(x, 0, -32, x, 5, -32, 'polished_blackstone_bricks')
        b.block(x, 6, -32, 'netherrack')
        b.block(x, 7, -32, 'fire')
    for x in (-15, -7, 7, 15):
        b.block(x, 6, -24, 'red_wall_banner[facing=north]')


def baue():
    b = Bau('glutfuerst', 64, -2, 56, saat=23)
    X, Z = b.X, b.Z
    halle(b)
    krater(b)
    esse(b)
    werkzeug(b)
    eingang(b)
    amboss(b)
    tuerme(b)
    buehnen(b)
    stege(b)
    kranbahn(b)
    saeulen(b)
    rippen(b)
    halden(b)
    duesen(b)
    # Alles, was auf Bodenhoehe wieder zu Lava wird: nur, was wirklich noch Platte ist und worauf nichts steht
    boden = [i for i, s in enumerate(b.palette) if s.split('[')[0] in ZONENBODEN]
    lage = np.isin(b.a[:, 0 - b.unten, :], boden) & (b.a[:, 1 - b.unten, :] == 0)
    for k in list(b.zonen):
        b.zonen[k] &= lage
    fest = b.a[:, 0 - b.unten, :] != b.id('lava')
    innen = fest & (oval(X, Z) < SEE - 1) & (Z > -33) & (Z < 29)
    nah = innen.copy()
    for _ in range(2):
        p = np.pad(nah, 1)
        nah = p[1:-1, 1:-1] | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
    b.flaeche = nah | ((np.abs(X) <= 33) & (Z >= -26) & (Z <= 22)) | ((np.abs(X) <= 28) & (Z >= -31) & (Z <= 28))
    b.wand(b.flaeche, 0, 38)
    b.gong(-27, 3)
    b.punkte = {
        'start': [(0, 1, -30)], 'mitte': [(2, 1, -13)], 'amboss': [(0, 6, 23)],
        'boden': [(2, 1, -13), (0, 1, -26), (-14, 1, -26), (18, 1, -28), (-9, 1, -11), (13, 1, -13), (-18, 1, 1), (-2, 1, 1), (9, 1, 1), (17, 1, -1),
                  (-18, 1, 7), (-4, 1, 11), (8, 1, 12), (17, 1, 11), (-18, 1, 20), (17, 1, 20)],
        'turm': [(x, 8, z) for x, z in TUERME] + [(-27, OBEN + 1, 15), (27, OBEN + 1, -18)],
        'duese': [(x, y, z) for x, z, _, y in DUESEN],
        'pfanne': [(PFANNE[0], 1, PFANNE[2])],
    }
    return b


ZONENBODEN = {'smooth_basalt', 'basalt', 'polished_basalt', 'blackstone', 'gilded_blackstone', 'polished_blackstone_bricks', 'cracked_polished_blackstone_bricks', 'chiseled_polished_blackstone'}


def pruefe(b):
    ziele = dict(b.punkte, steg=[(-29, 8, 0), (29, 8, -3), (0, bogen(0) + 1, -5), (-12, 8, -22), (12, 8, -22)], buehne=[(-25, 4, 1), (25, 4, -4)],
                 bahn=[(-20, OBEN + 1, 0), (20, OBEN + 1, 0), (0, OBEN + 1, 4)])
    f = b.pruefe_wege((0, 1, -30), b.flaeche, ziele, [(x, z, h) for x, z, h, _ in DUESEN])
    for k, m in b.zonen.items():
        if m.sum() < 15:
            f.append('%s hat nur %d Zellen' % (k, m.sum()))
    # Platz fuer den Schmied: 3 x 3 x 6 frei
    for name in ('mitte', 'amboss', 'boden', 'turm'):
        for x, y, z in b.punkte[name]:
            zu = [(x + i, y + j, z + k) for i in (-1, 0, 1) for k in (-1, 0, 1) for j in range(6) if b.da(x + i, y + j, z + k) not in ('air',)]
            if zu:
                f.append('%s %s verbaut: %s bei %s' % (name, (x, y, z), b.da(*zu[0]), zu[0]))
            leer = [(x + i, y - 1, z + k) for i in (-1, 0, 1) for k in (-1, 0, 1) if b.da(x + i, y - 1, z + k) in ('air', 'lava')]
            if len(leer) > 2:
                f.append('%s %s steht ueber %d Loechern' % (name, (x, y, z), len(leer)))
    return f


ANSICHTEN = [('eingang', 0, 0, -30, 0, -6), ('halle', -5, 0, -8, -25, -10), ('zurueck', 0, 5, 23, 180, 6), ('steg', -30, 7, -12, -55, 14), ('oben', 0, 44, -34, 0, 48), ('turm', 27, 14, -17, 45, 24)]
