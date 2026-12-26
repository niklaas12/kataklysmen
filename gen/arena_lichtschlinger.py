"""Der Tempel der erloschenen Sonne: eine Stufenpyramide unter schwarzem Himmel, an der der Lichtschlinger seit Naechten frisst.

Blickachse vom Tor (Norden): Hof, Bruecke ueber die Schattengrube, grosse Treppe, oben der bronzene Sonnenring, angebissen. Durch ihn
hindurch sieht man die schwarze Sonne am Himmel. Ebenen (Standhoehe): Grube (-4), Hof und Bruecke (1), erste Stufe (5), Galerie,
Hallendach und zweite Stufe (9), dritte Stufe (13), Gipfel (17). Ueber der Grube spannt sich der Torbalken (Unterkante 18), daran haengt der Boss.
Wege: Treppen, eine umgekippte Dachplatte als Rampe, Stege durch die beiden Tortuerme, Lichtschaechte (duese).
Phase 2: Die Bruecke bricht (Kasten bruecke), die Lampen gehen aus (Orte lampe, licht). Phase 3: Der Rest Licht im Ring erlischt (Orte
sonne), der angebissene Teil stuerzt herab (Kasten ring). Licht nur aus Bloecken, die der Boss nicht frisst (keine Fackeln, keine Laternen).
"""
from arenabau import *
from arena_sturmauge import strecke, versetzt, vieleck
from arena_urwuchs import ringsum

STIMMUNG = (0x0B0718, 0x20153F, 0x4A3478, 0xCDBEF2, 0.58, 185)
SAND = Mix(('smooth_sandstone', 42), ('sandstone', 20), ('cut_sandstone', 24), ('end_stone_bricks', 14), skala=4.5, fein=0.18)
PLATTEN = Mix(('cut_sandstone', 40), ('smooth_sandstone', 38), ('end_stone_bricks', 14), ('chiseled_sandstone', 8), skala=3.5, fein=0.3)
BLAU = Mix(('lapis_block', 44), ('blue_concrete', 36), ('blue_wool', 20), skala=2.4, fein=0.25)
BRONZE = Mix(('waxed_cut_copper', 54), ('waxed_exposed_cut_copper', 46), skala=4, fein=0.2)
SCHWARZ = Mix(('black_concrete', 52), ('sculk', 32), ('crying_obsidian', 16), skala=3, fein=0.25)
GRUND = Mix(('polished_blackstone', 46), ('blackstone', 30), ('gray_concrete', 24), skala=3.5)
DUENE = Mix(('gray_concrete_powder', 46), ('soul_soil', 26), ('black_concrete_powder', 28), skala=9, fein=0.12)
FIGUR = Mix(('smooth_sandstone', 50), ('cut_sandstone', 26), ('end_stone_bricks', 24), skala=2.5)
LAMPE = 'waxed_copper_bulb[lit=true,powered=false]'
TREPPE = 'smooth_sandstone_stairs[facing=%s,half=bottom]'

BR = 3                                                            # halbe Breite der Bruecke
BALKEN = 18                                                       # Unterkante des Torbalkens
RING = (0, 27, 43)
START = (0, 1, -43)
# Die ersten vier gelten bei der Vorgabe altaere = 4: vier Altaere auf vier Ebenen. frass = dort steht der Boss, wenn er ihn frisst
ALTAERE = [(0, 17, 39), (17, -4, -2), (27, 9, -32), (-25, 5, 33), (-32, 9, -20), (-17, 1, -35)]
FRASS = [(0, 17, 35), (13, -4, -2), (27, 9, -28), (-25, 5, 29), (-32, 9, -16), (-17, 1, -31)]
SCHATTEN = FRASS + [(0, 1, -24), (14, 1, -23), (-11, 1, -21), (0, 1, -36), (-13, -4, 2), (-15, 5, 16), (15, 5, 16), (25, 5, 30), (-17, 9, 23), (17, 9, 23), (11, 13, 29), (-11, 13, 29)]
DECKE = [(0, BALKEN, -1), (-15, BALKEN, -1), (15, BALKEN, -1)]
DUESEN = [(-14, -4, 8), (-25, 1, -22), (17, 1, -30), (-20, 5, 14), (27, 5, 26), (9, -4, 8), (17, 9, 31)]


def raeume(b):
    X, Z = b.X, b.Z
    b.hof = (np.abs(X) <= 36) & (Z >= -46) & (Z <= -14)
    b.gang = (np.abs(X) >= 25) & (np.abs(X) <= 36) & (Z >= -14) & (Z <= 11)
    b.grube = (np.abs(X) <= 24) & (Z >= -14) & (Z <= 11)
    b.stufe1 = (np.abs(X) <= 30) & (Z >= 12) & (Z <= 44) | (np.abs(X) <= 36) & (Z >= 12) & (Z <= 19)
    b.stufe2 = (np.abs(X) <= 21) & (Z >= 20) & (Z <= 44)
    b.gipfel = (np.abs(X) <= 14) & (Z >= 27) & (Z <= 44)
    b.spitze = (np.abs(X) <= 9) & (Z >= 33) & (Z <= 44)
    b.innen = b.hof | b.gang | b.grube | b.stufe1


def draussen(b):
    """Schwarze Duenen, aus denen Obelisken, eine halbe Statue und ferne Stufentempel ragen."""
    X, Z = b.X, b.Z
    m = ~ringsum(b.innen, 2) & (b.D <= 63.5)
    weit = np.maximum(np.maximum(np.abs(X) - 38, 0), np.maximum(np.maximum(Z - 46, -49 - Z), 0))
    welle = np.abs(np.sin((X * 0.8 + Z * 0.5) / 7.5 + 3 * rausch(X, 0, Z, 16, 3)))
    H = -3 + 2.5 * welle + weich(weit, 2, 20) * (5 + 7 * welle)
    b.gelaende(m, H, DUENE, dicke=2)
    x, y, z = b.oben_auf(m, 30)
    hoch = {(int(i), int(j)): int(h) for i, h, j in zip(x, y, z)}
    for x, z, h, schief in ((-47, -19, 21, 3), (48, -6, 24, -2), (-43, 36, 17, -4), (40, 47, 19, 2), (20, -56, 16, 3), (47, -34, 14, 4)):
        y = hoch.get((x, z), 0)
        for i in range(-2, h):
            r = 1.5 if i < h - 3 else 0.6 + (h - 1 - i) * 0.3
            k = (np.abs(X - x - schief * i / h) <= r) & (np.abs(Z - z) <= r)
            b.schicht(y + i, k, 'waxed_cut_copper' if i >= h - 3 else 'lapis_block' if i % 6 == 4 else SAND)
    for x, z, n in ((-53, 8, 6), (52, 24, 7), (34, -53, 5), (-31, -55, 5)):
        y = hoch.get((x, z), 0)
        for i in range(n):
            q = n - i
            b.quader(x - q, y - 1 + 2 * i, z - q, x + q, y + 2 * i, z + q, SAND if i < n - 1 else SCHWARZ)
        b.block(x, y + 2, z - n if z > 0 else z + n, 'ochre_froglight[axis=y]')
    # Ein Kopf, bis zum Kinn versunken, das halbe Gesicht fehlt
    kopf(b, (-47, hoch.get((-47, -40), 0) + 2, -40), 6)


def kopf(b, c, r):
    x, y, z = c
    b.ellipse((x, y, z), (r, r * 1.25, r), FIGUR)
    b.quader(x - r - 1, y + r * 0.7, z - r + 1, x + r + 1, y + r * 0.9, z + r - 1, BLAU)
    b.ellipse((x - 2, y + r, z + 2), (r * 0.8, r * 0.8, r * 0.8), 'air')
    for s in (-1, 1):
        b.quader(x + 4, y + 1, z + s * 2 - 0.5, x + r + 1, y + 1, z + s * 2 + 0.5, 'black_concrete', 'fest')


def hof(b):
    """Pflaster mit eingelassener Sonnenbahn, die zur Bruecke fuehrt."""
    X, Z = b.X, b.Z
    m = b.hof | b.gang
    b.schicht(-2, ringsum(m, 2), 'sandstone')
    b.schicht(-1, ringsum(m, 2), SAND)
    b.schicht(0, m, PLATTEN)
    b.schicht(0, m & ((X % 6 == 3) | (Z % 6 == 3)) & (np.abs(X) > 3), 'smooth_sandstone')
    bahn = b.hof & (np.abs(X) <= 3)
    b.schicht(0, bahn, 'end_stone_bricks')
    b.schicht(0, bahn & (np.abs(X) == 3), BRONZE)
    b.schicht(0, bahn & (np.abs(X) <= 1) & ((Z % 4) != 0), 'lapis_block')
    b.schicht(0, bahn & (X == 0) & ((Z % 4) != 0), 'gold_block')
    for z in range(-42, -14, 4):
        for x in (-2, 2):
            b.block(x, 0, z, LAMPE)
    # Strahlen links und rechts der Bahn
    for s in (-1, 1):
        for w in (18, 42, 66):
            c, q = math.cos(math.radians(w)), -math.sin(math.radians(w))
            for t in np.arange(5, 26, 0.5):
                b.block(s * c * t, 0, -14 + q * t, 'waxed_cut_copper' if t < 20 else 'waxed_exposed_cut_copper', 'fest')
    b.leeren(~ringsum(b.innen, 2) & (b.D < 3), 0, 0)


def grube(b):
    """Die Schattengrube: Sitzstufen im Norden und Westen, steile Waende im Osten und Sueden, unten schwarzes Glas."""
    X, Z = b.X, b.Z
    g = b.grube
    b.leeren(g, -8, 0)
    H = np.maximum(np.maximum(-Z - 15, -X - 25), -5)
    H = np.where(g, np.minimum(H, -1), 0)
    b.H = H
    b.gelaende(ringsum(g, 2), np.where(g, H, 0), SAND, dicke=3, umgebung=np.where(g, H, 0) - 1)
    b.schicht(-6, ringsum(g, 1), GRUND)
    b.schicht(-5, g & (H == -5), GRUND)
    for k in range(1, 5):                                          # die Stufen selbst, abwechselnd hell und bronzen gefasst
        st = g & (H == -k)
        nord = st & (-Z - 15 >= -X - 25)
        b.schicht(-k, nord, TREPPE % 'north')
        b.schicht(-k, st & ~nord, TREPPE % 'west')
        b.schicht(-k, st & (-Z - 15 == -X - 25), 'chiseled_sandstone')
    # Spiegel aus schwarzem Glas, darunter glimmt es violett
    sp = g & (np.abs(X) <= 17) & (Z >= -6) & (Z <= 8) & (H == -5)
    b.schicht(-5, sp, 'black_stained_glass')
    b.schicht(-6, sp, Mix(('crying_obsidian', 58), ('black_concrete', 42), skala=2.2))
    b.schicht(-5, sp & ((np.abs(X) == 17) | (Z == -6) | (Z == 8)), BRONZE)
    b.schicht(-5, (np.abs(X) <= 1) & (np.abs(Z - 1) <= 1), 'crying_obsidian')
    # Waende im Osten und Sueden: Fries aus blauen Ziegeln, Nischen mit Lampen
    for y0, y1, x0, z0, x1, z1 in ((-4, 0, 25, -13, 25, 11), (-4, 4, -24, 12, 24, 12)):
        b.quader(x0, y0, z0, x1, y1, z1, SAND)
        b.quader(x0, -2, z0, x1, -2, z1, BLAU)
        b.quader(x0, -1, z0, x1, -1, z1, 'waxed_cut_copper')
    for x in (-20, -14, -8, 8, 14, 20):
        b.quader(x - 1, -4, 12, x + 1, -2, 12, 'black_concrete')
        b.block(x, -4, 12, 'chiseled_sandstone')
        b.block(x, -3, 12, 'candle[candles=4,lit=true]')
    for z in (-9, -1, 7):
        b.block(25, -3, z, LAMPE)
    # Sarkophage auf dem Grund: Deckung vor Speeren und Sog
    for x, z, q in ((19, 5, 0), (6, -6, 1), (-6, 5, 1), (-18, -5, 0), (21, -8, 0)):
        i, k = (1, 2) if not q else (2, 1)
        b.quader(x - i, -4, z - k, x + i, -4, z + k, 'chiseled_sandstone')
        b.quader(x - i, -3, z - k, x + i, -3, z + k, SAND)
        b.quader(x - i, -2, z - k, x + i, -2, z + k, 'lapis_block')
        b.quader(x - (i - 1), -2, z - (k - 1), x + i - 1, -2, z + k - 1, 'gold_block')


def bruecke(b):
    """Der Prozessionsweg ueber die Grube, hinten steigt er zur ersten Stufe an."""
    X, Z = b.X, b.Z
    m = (np.abs(X) <= BR) & (Z >= -14) & (Z <= 11)
    rand = (np.abs(X) == BR + 1) & (Z >= -13) & (Z <= 11)
    H = np.clip(Z - 7, 0, 4)
    for y in range(-1, 5):
        b.schicht(y, (m | rand) & (H == y + (y < 0)), SAND)
        b.schicht(y - 1, (m | rand) & (H == y), SAND, 'luft')
    bogen = lambda y: (m | rand) & (Z >= -10) & (Z <= 9) & (np.abs((Z + 10) % 5 - 2) >= y + 5)
    b.raum(-4, -2, bogen, SAND)
    b.schicht(0, m & (Z <= 7), 'end_stone_bricks')
    b.schicht(0, m & (Z <= 7) & (np.abs(X) == BR), 'cut_sandstone')
    b.schicht(0, m & (Z <= 7) & (X == 0) & (Z % 4 != 0), 'gold_block')
    b.schicht(0, m & (Z <= 7) & (np.abs(X) == 1) & (Z % 4 != 0), 'lapis_block')
    for k in range(1, 5):
        b.schicht(k, m & (Z == 7 + k), TREPPE % 'south')
        b.schicht(k + 1, rand & (Z == 7 + k), 'cut_sandstone')
    b.schicht(1, rand & (Z <= 7), 'smooth_sandstone_slab[type=bottom]')
    for z in (-13, -8, -3, 2, 7):
        for x in (-BR - 1, BR + 1):
            b.block(x, 1, z, 'chiseled_sandstone')
            b.block(x, 2, z, 'candle[candles=3,lit=true]')


def pyramide(b):
    """Vier Stufen mit blauem Fries, grosser Treppe und Nebentreppen am Rand."""
    X, Z = b.X, b.Z
    for m, y0, y1 in ((b.stufe1, -1, 4), (b.stufe2, 5, 8), (b.gipfel, 9, 12), (b.spitze, 13, 16)):
        rand = m & ringsum(~m)
        b.turm(y0, y1 - 1, m & ringsum(~m, 2), SAND)
        b.schicht(y1 - 2, rand, BLAU)
        b.schicht(y1 - 1, rand, 'smooth_sandstone')
        b.schicht(y1 - 1, m & ~rand, SAND, 'luft')
        b.schicht(y1, m, PLATTEN)
        b.schicht(y1, rand, BRONZE)
        b.schicht(y1, m & (ringsum(rand, 1)) & ~rand & ((X + Z) % 2 == 0), 'smooth_sandstone')
        # Goldene Scheiben im Fries
        for x in range(-36, 37, 4):
            zz = Z[rand & (X == x)]
            if len(zz) and np.abs(x) > 6:
                b.block(x, y1 - 2, zz.min(), 'gold_block')
    for halb, z0, y0 in ((6, 17, 5), (5, 24, 9), (4, 30, 13)):                    # die grosse Treppe
        for k in range(4):
            for y in range(y0 - 1, y0 + k):
                b.quader(-halb - 1, y, z0 + k, halb + 1, y, z0 + k, SAND)
            b.quader(-halb, y0 + k, z0 + k, halb, y0 + k, z0 + k, TREPPE % 'south')
            for x in (-halb - 1, halb + 1):
                b.block(x, y0 + k, z0 + k, 'cut_sandstone')
        for x in (-halb - 1, halb + 1):
            b.block(x, y0, z0 - 1, 'chiseled_sandstone')
            b.block(x, y0 + 1, z0 - 1, LAMPE)
        b.quader(0, y0 - 1, z0 - 2, 0, y0 - 1, z0 - 1, 'gold_block')
    for s in (-1, 1):                                               # Nebentreppen von den Gaengen
        for k in range(4):
            b.quader(s * 26, 0, 8 + k, s * 36, k, 8 + k, SAND)
            b.quader(s * 26, k + 1, 8 + k, s * 36, k + 1, 8 + k, TREPPE % 'south')
        b.quader(s * 25, 1, 8, s * 25, 5, 11, SAND)
        b.schicht(4, (X == s * 25) & (Z >= 12) & (Z <= 13), PLATTEN)
    # Gipfel: Sonnenzeichen vor dem Altar
    d = np.hypot(X, Z - 37)
    b.schicht(16, b.spitze & (d < 5.4) & (d > 4.2) & (Z > 33), 'gold_block')


def turm(b, s):
    """Ein Torturm: unten Durchgang, darueber der Steg auf Hoehe der Galerie, Fassade aus blauen Ziegeln mit goldener Sonne."""
    X, Z = b.X, b.Z
    f = lambda y: (X * s >= 17) & (X * s <= 25) & (Z >= -5 + (y > 14)) & (Z <= 3 - (y > 14))
    hoch = 23
    b.raum(-1, hoch, lambda y: f(y) & ringsum(~f(y), 1), SAND)
    b.raum(1, hoch, lambda y: f(y) & ~ringsum(~f(y), 1) & (y > 13), SAND)
    # Blaue Felder vorn und hinten, dazu die Seite zur Grube
    for z in (-5, 3):
        b.quader(s * 18, 6, z, s * 24, 13, z, BLAU, 'fest')
        for x in (18, 24):
            b.quader(s * x, 6, z, s * x, 13, z, 'waxed_cut_copper')
    b.quader(s * 17, 6, -4, s * 17, 13, 2, BLAU, 'fest')
    for z in (-4, 2):
        b.quader(s * 18, 15, z, s * 24, 17, z, BLAU, 'fest')
    b.raum(14, 14, lambda y: f(12) & ringsum(~f(12), 1), 'waxed_cut_copper')
    b.raum(18, 18, lambda y: f(18) & ringsum(~f(18), 1), BRONZE)
    sonne = ('...o...', '.o.o.o.', '..ggg..', 'oogGgoo', '..ggg..', '.o.o.o.', '...o...')
    for z in (-5, 3):
        b.bild(sonne, {'o': 'waxed_copper_block', 'g': 'gold_block', 'G': 'shroomlight'}, lambda j, i: (s * (18 + j), 6.6 + i, z))
    # Durchgaenge: unten im Zug des Seitengangs, oben auf Hoehe 9
    for y0, y1 in ((1, 5), (9, 12)):
        b.quader(s * 20, y0, -6, s * 22, y1 - 1, 4, 'air')
        b.quader(s * 21, y1, -6, s * 21, y1, 4, 'air')
        for z in (-5, 3):
            for x in (19, 23):
                b.quader(s * x, y0, z, s * x, y1, z, 'cut_sandstone')
    b.quader(s * 18, 8, -4, s * 24, 8, 2, PLATTEN)
    b.quader(s * 18, 6, -4, s * 24, 7, 2, SAND, 'luft')
    # Stufenzinnen
    for x in range(17, 26):
        for z in (-4, 2):
            b.quader(s * x, hoch + 1, z, s * x, hoch + 1 + max(0, 2 - abs((x - 17) % 4 - 2)), z, SAND)
    b.block(s * 21, 14, -6, 'chiseled_sandstone')
    b.block(s * 21, 15, -6, 'candle[candles=4,lit=true]')


def balken(b):
    """Der Torbalken ueber der Grube. An seiner Unterseite haengt der Boss, sie bleibt glatt."""
    X, Z = b.X, b.Z
    m = (np.abs(X) <= 28) & (Z >= -3) & (Z <= 1)
    rand = m & ((Z == -3) | (Z == 1))
    b.turm(BALKEN, BALKEN + 3, m, SAND)
    b.schicht(BALKEN, rand, BRONZE)
    b.turm(BALKEN + 1, BALKEN + 2, rand, BLAU)
    b.schicht(BALKEN + 3, rand, 'cut_sandstone')
    for x in range(-25, 26, 5):
        for z in (-3, 1):
            b.quader(x, BALKEN + 1, z, x, BALKEN + 2, z, 'gold_block')
    # Fluegelsonne in der Mitte, sie ragt ueber den Balken
    fluegel = ('.....ooo.....', 'bb..oggGo..bb', 'bbbbogggobbbb', '.bbbbooobbbb.', '...bb...bb...')
    for z in (-4, 2):
        b.bild(fluegel, {'o': 'waxed_copper_block', 'g': 'gold_block', 'G': 'gold_block', 'b': 'waxed_exposed_cut_copper'}, lambda j, i: (j - 6, BALKEN + 1 + i, z))
    for x in (-8, 8, -22, 22):
        b.quader(x, BALKEN - 3, -1, x, BALKEN - 1, -1, 'chain[axis=y]')
        b.block(x, BALKEN - 4, -1, LAMPE)


def galerie(b):
    """Im Westen die Galerie auf Pfeilern, im Osten das Dach der Saeulenhalle, dazu die Stege hinter den Tuermen zur zweiten Stufe."""
    X, Z = b.X, b.Z
    w = (X >= -36) & (X <= -28) & (Z >= -32) & (Z <= -5)
    o = (X >= 20) & (X <= 36) & (Z >= -41) & (Z <= -13)
    b.galerie, b.dach = w, o
    for m in (w, o):
        rand = m & ringsum(~m)
        b.schicht(8, m, PLATTEN)
        b.schicht(8, rand, 'waxed_cut_copper')
        b.schicht(7, m, SAND)
        b.schicht(7, rand, BLAU)
    b.schicht(6, o & ringsum(~o), 'cut_sandstone')
    for x in (-36, -28):
        for z in (-31, -25, -19, -13, -8):
            pfeiler(b, x, z, 6, 0)
    for x in (21, 28, 35):
        for z in (-40, -32, -23, -14):
            pfeiler(b, x, z, 6, 1)
    # Aufgang zur Galerie an der Westwand
    for k in range(8):
        b.quader(-36, 0, -40 + k, -33, k, -40 + k, SAND)
        b.quader(-36, k + 1, -40 + k, -33, k + 1, -40 + k, TREPPE % 'south')
        b.block(-32, k + 1, -40 + k, 'cut_sandstone')
        b.quader(-32, 0, -40 + k, -32, k, -40 + k, SAND)
    # Verbindung durch die Tuerme und weiter zur zweiten Stufe
    b.quader(30, 8, -13, 34, 8, -5, PLATTEN)
    for s, luecke in ((-1, ()), (1, (12, 13))):
        for z in range(4, 25):
            if z in luecke:
                continue
            b.quader(s * 31, 8, z, s * 34, 8, z, PLATTEN)
            b.quader(s * 31, 7, z, s * 34, 7, z, SAND)
            b.block(s * 34, 8, z, 'waxed_cut_copper')
        b.quader(s * 22, 8, 21, s * 31, 8, 24, PLATTEN)
        b.quader(s * 22, 7, 21, s * 31, 7, 24, SAND)
        for z in (14, 19):
            b.quader(s * 34, 0, z, s * 35, 7, z, SAND)
    # Gelaender mit Luecken
    for m, y in ((w & (X == -28), 9), (o & (X == 20) & ((Z < -38) | (Z > -33)), 9), (o & (Z == -13) & (X < 29), 9)):
        k = m & (rausch(X, 3, Z, 2.5, 17) > 0.42)
        b.schicht(y, k, 'sandstone_wall')


def pfeiler(b, x, z, hoch, dick):
    b.quader(x - dick, 1, z - dick, x + dick, 1, z + dick, 'chiseled_sandstone')
    b.quader(x, 1, z, x, hoch, z, 'cut_sandstone')
    if dick:
        for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            b.quader(x + i, 1, z + j, x + i, hoch, z + j, SAND)
    b.quader(x - dick, hoch, z - dick, x + dick, hoch, z + dick, 'waxed_cut_copper')


def saeulen(b):
    """Zwei Reihen freier Saeulen im Hof. Eine ist gefallen, eine nur noch ein Stumpf: Deckung vor Sog und Speeren."""
    for x, z, h in ((-14, -43, 13), (-10, -30, 13), (14, -43, 13), (9, -18, 4), (-24, -42, 13), (10, -29, 13), (-20, -26, 5), (-28, -44, 3)):
        b.quader(x - 1, 0, z - 1, x + 1, 1, z + 1, 'chiseled_sandstone')
        d = np.hypot(b.X - x, b.Z - z)
        b.turm(2, h, d <= 1.1, 'cut_sandstone')
        b.schicht(5, d <= 1.1, 'waxed_cut_copper')
        if h > 8:
            b.schicht(h - 1, d <= 1.1, 'waxed_cut_copper')
            b.quader(x - 1, h, z - 1, x + 1, h, z + 1, 'lapis_block')
            b.quader(x - 1, h + 1, z - 1, x + 1, h + 1, z + 1, 'smooth_sandstone')
            b.quader(x, h + 2, z, x, h + 2, z, 'waxed_copper_block')
            b.block(x, h + 3, z, 'candle[candles=4,lit=true]')
    # die gefallene liegt quer im Hof
    b.ast([(-25, 1.2, -17), (-16, 1.2, -16)], [1.4, 1.4], 'cut_sandstone', 'luft')
    # umgekippte Dachplatte als Rampe zum Hallendach
    X, Z = b.X, b.Z
    m = (X >= 12) & (X <= 19) & (Z >= -38) & (Z <= -34)
    for y in range(1, 9):
        b.schicht(y, m & (X == 11 + y), PLATTEN)
        b.schicht(y - 1, m & (X == 11 + y), SAND, 'luft')
        b.schicht(y, m & (X == 11 + y) & ((Z == -38) | (Z == -34)), 'waxed_cut_copper')


def mauer(b):
    """Hofmauer mit Stufenzinnen, an drei Stellen weggebissen. Im Norden das Tor."""
    X, Z = b.X, b.Z
    aussen = ringsum(b.innen, 2) & ~b.innen & (Z <= 22)
    zin = np.abs((X + Z) % 6 - 3)
    b.raum(-2, 11, lambda y: aussen & (y <= 7 + np.maximum(0, zin - 1)), SAND)
    b.turm(5, 6, aussen & ringsum(b.innen), BLAU)
    b.schicht(4, aussen & ringsum(b.innen), 'waxed_cut_copper')
    b.schicht(7, aussen & ringsum(b.innen), 'waxed_cut_copper')
    # Tor: blaue Front, geschlossene Bronzefluegel
    b.quader(-9, 0, -49, 9, 14, -47, SAND)
    b.quader(-8, 1, -47, 8, 12, -47, BLAU)
    b.quader(-9, 13, -47, 9, 13, -47, 'waxed_cut_copper')
    t = lambda y: (np.abs(X) <= 3) & (Z == -47) & (y <= 7 - np.maximum(0, np.abs(X) - 1))
    b.raum(1, 8, lambda y: (np.abs(X) <= 4) & (Z == -47) & (y <= 8 - np.maximum(0, np.abs(X) - 2)), 'gold_block')
    b.raum(1, 8, t, BRONZE)
    b.raum(1, 8, lambda y: t(y) & (X == 0), 'polished_blackstone')
    for x in (-6, 6):
        b.quader(x, 3, -47, x, 9, -47, 'yellow_wool')
        b.quader(x, 5, -47, x, 7, -47, 'gold_block')
    for x in range(-9, 10, 3):
        b.quader(x, 15, -49, x, 16, -47, SAND)


def koloss(b, x, z, ganz):
    """Steinerner Lampentraeger, schaut nach Norden. Der im Westen ist angefressen."""
    y = 4
    b.quader(x - 2, y + 1, z - 2, x + 2, y + 1, z + 2, 'chiseled_sandstone')
    b.quader(x - 2, y + 2, z - 1, x + 2, y + 6, z + 1, FIGUR)
    b.quader(x - 2, y + 4, z - 2, x + 2, y + 4, z - 2, BRONZE)       # Schurz
    b.quader(x - 1, y + 2, z - 2, x + 1, y + 3, z - 2, BLAU)
    b.quader(x - 2, y + 7, z - 1, x + 2, y + 10, z + 1, FIGUR)
    b.quader(x - 3, y + 9, z - 1, x + 3, y + 10, z + 1, FIGUR)
    b.quader(x - 2, y + 10, z - 2, x + 2, y + 10, z - 2, 'gold_block')  # Kragen
    b.quader(x - 1, y + 11, z - 1, x + 1, y + 13, z + 1, FIGUR)
    for i in range(3):                                              # Kopftuch
        b.quader(x - 2, y + 11 + i, z, x - 2, y + 11 + i, z + 1, BLAU)
        b.quader(x + 2, y + 11 + i, z, x + 2, y + 11 + i, z + 1, BLAU)
    b.quader(x - 2, y + 14, z - 1, x + 2, y + 14, z + 1, BLAU)
    b.quader(x - 1, y + 15, z - 1, x + 1, y + 15, z + 1, BRONZE)
    for q in (-1, 1):
        b.block(x + q, y + 12, z - 1, 'black_concrete')
        b.quader(x + 3 * q, y + 7, z - 1, x + 3 * q, y + 8, z - 1, FIGUR)
        b.quader(x + 3 * q, y + 6, z - 2, x + 3 * q, y + 7, z - 2, FIGUR)
        b.quader(x + 2 * q, y + 6, z - 3, x + 3 * q, y + 6, z - 3, FIGUR)
    b.quader(x - 1, y + 6, z - 4, x + 1, y + 6, z - 3, 'waxed_exposed_cut_copper')
    if ganz:
        for i, j in ((0, -4), (0, -3), (1, -4), (-1, -3)):
            b.block(x + i, y + 7, z + j, 'candle[candles=4,lit=true]')
    else:
        b.ellipse((x + 2.6, y + 13, z), (3.2, 4.2, 3.4), 'air')


SONNE_BISS = ((7.4, 7.4, 5.6), (11.6, 3.4, 4.2), (2.6, 10.8, 3.6))


def ring(b):
    """Der Sonnenring auf dem Gipfel: Bronze mit goldenem Innenrand, oben rechts fehlt ein Stueck, unten links glimmt der letzte Rest."""
    cx, cy, cz = RING
    x, y = (v.ravel() for v in np.meshgrid(np.arange(-16, 17), np.arange(cy - 16, cy + 17), indexing='ij'))
    u, v = -(x - cx), y - cy                                        # u nach rechts, vom Hof aus gesehen
    d, w = np.hypot(u, v), np.degrees(np.arctan2(v, u)) % 360
    biss = np.logical_or.reduce([np.hypot(u - i, v - j) < r + 0.8 * (rausch(x, y, 0, 2, 81) - 0.5) for i, j, r in SONNE_BISS])
    fw = (w + 11.25) % 22.5 - 11.25
    lang = np.where(np.floor((w + 11.25) / 22.5) % 2 == 0, 15.6, 13.4)
    q = np.abs(d * np.sin(np.radians(fw)))
    strahl = (d >= 10.2) & (d < lang) & (q <= 1.9 * (lang - d) / (lang - 10.2) + 0.35) & ~biss & (y > 16)
    b.fuell(x[strahl], y[strahl], cz, Mix(('waxed_exposed_cut_copper', 60), ('waxed_cut_copper', 40), skala=3))
    k = (d >= 6.3) & (d < 10.6) & ~biss
    for z in (cz - 1, cz, cz + 1):
        b.fuell(x[k], y[k], z, BRONZE)
    j = k & (d < 7.5)
    b.fuell(x[j], y[j], cz - 2, 'gold_block')
    j = k & (d >= 9.6)
    b.fuell(x[j], y[j], cz - 2, 'waxed_copper_block')
    j = k & (d >= 7.5) & (d < 9.6) & (np.abs(fw) > 7)
    b.fuell(x[j], y[j], cz - 1, 'lapis_block')
    g = k & (d >= 7.5) & (d < 9.6) & (w > 150) & (w < 312)
    b.fuell(x[g], y[g], cz - 1, Mix(('ochre_froglight[axis=z]', 62), ('shroomlight', 38), skala=2.4, fein=0.2))
    # Der Biss ist innen schwarz, und Kruemel schweben davor
    rand = k & np.logical_or.reduce([np.hypot(u - i, v - j) < r + 1.5 for i, j, r in SONNE_BISS])
    for z in (cz - 1, cz, cz + 1):
        b.fuell(x[rand], y[rand], z, SCHWARZ)
    r = b.zufall
    for i in range(18):
        t = r.uniform(0, 1)
        b.block(-6 - 5 * t + r.uniform(-2.5, 2.5), cy + 7 + 3 * t + r.uniform(-3, 3), cz - 2 - 7 * t, ('waxed_cut_copper', 'gold_block', 'waxed_copper_block')[i % 3], 'luft')
    # Stuetzen
    for s in (-1, 1):
        for i in range(5):
            b.quader(s * (6 + i // 2), 17, cz - 1, s * (9 - i // 2), 17 + i, cz + 1, SAND, 'luft')


def steht(b, x, y, z, dx=0, dz=0):
    """Platz fuer einen Altar: bronzener Rahmen im Boden, vier Pfosten mit Kerzen."""
    b.quader(x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, 'waxed_chiseled_copper')
    b.block(x, y - 1, z, 'lodestone')
    for i in (-2, 2):
        for j in (-2, 2):
            b.block(x + i, y - 1, z + j, 'gold_block', 'fest')


def schaechte(b):
    """Lichtschaechte: ein Rahmen aus Kupfer um eine leuchtende Platte. Darueber ist alles frei."""
    for x, y, z in DUESEN:
        b.quader(x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, 'waxed_chiseled_copper')
        b.block(x, y - 1, z, 'pearlescent_froglight[axis=y]')
        b.quader(x - 1, y, z - 1, x + 1, y + 1, z + 1, 'air')


def schatten(b):
    """Wo er gefressen hat, ist der Stein schwarz: runde Bisse an Kanten und Waenden, ausfransende Flecken am Boden."""
    f = b.a != 0
    y = np.arange(b.unten, b.oben + 1)[None, :, None]
    X, Z = b.X[:, None, :], b.Z[:, None, :]
    n = rausch2(X, y, Z, 4.5, 91)
    m = np.zeros(f.shape, bool)
    for (x, h, z), r in (((-8, 2, -14), 9), ((-25, 5, 13), 9), ((-35, 14, -1), 9), ((21, 9, 20), 8), ((-8, 26, 43), 7), ((36, 8, -36), 9), ((3, 16, 44), 6), ((-34, 6, -42), 8), ((14, -4, -9), 7), ((-14, 13, 28), 6)):
        m |= np.sqrt((X - x) ** 2 + ((y - h) * 1.1) ** 2 + (Z - z) ** 2) < r * (0.45 + 0.9 * n)
    schon = np.isin(b.a, [i for i, s in enumerate(b.palette) if any(t in s for t in ('copper', 'gold', 'light', 'glass', 'candle', 'chain', 'stairs', 'slab', 'wall', 'lodestone', 'powder', 'soul'))])
    x, yy, z = np.nonzero(m & f & ~schon)
    b.fuell(x - b.r, yy + b.unten, z - b.r, SCHWARZ)
    # richtige Bisse aus Mauer und Turm
    for c, r in (((-37, 9, -22), 4.6), ((-36, 22, -4), 5.0), ((36, 10, -3), 3.4), ((38, 7, -43), 5.0), ((-38, 6, -38), 3.6)):
        b.ellipse(c, r + 1.0, SCHWARZ, 'fest')
        b.ellipse(c, r, 'air')


def kleinkram(b):
    """Kerzen, Kruege, Kristalle und Truemmer am Rand der Wege."""
    r = b.zufall
    frei = lambda x, y, z: b.da(x, y, z) == 'air' and b.da(x, y - 1, z) != 'air' and not any(t in b.da(x, y - 1, z) for t in ('stairs', 'candle', 'chain', 'slab', 'wall', 'froglight', 'chiseled_copper', 'cluster', 'pot', 'lodestone'))
    ecken = [(-23, 1, -10), (23, 1, -10), (-20, 1, -21), (22, 1, -26), (14, 1, -21), (19, 1, -13), (-22, 9, -18), (22, 9, -23), (14, 9, -10), (-19, 5, 29), (19, 5, 29), (-12, 9, 30), (12, 9, 30),
             (-7, 13, 21), (7, 13, 21), (6, 13, 27), (-6, 13, 27), (-15, 5, 15), (18, 5, 15), (14, -4, 5), (15, -4, -5), (-10, -4, 6), (-4, 1, -27), (4, 1, -27), (22, 5, 12), (-22, 5, 12)]
    lang = lambda z: 1.5 * z if -10 < z < 8 else -14 + (z + 9) * 1.65 if z < 0 else 12 + (z - 8) * 1.4
    ecken = [(runde(x * 1.5), y, runde(lang(z))) for x, y, z in ecken] + [(-8, 17, 36), (8, 17, 36), (-34, 1, -35), (31, 1, -44), (-20, -4, 3), (28, 5, 40), (-28, 5, 40)]
    for x, y, z in ecken:
        for i in range(9):
            p = (runde(x + r.normal(0, 1.3)), y, runde(z + r.normal(0, 1.3)))
            if frei(*p) and all(math.hypot(p[0] - q[0], p[2] - q[2]) > 2.2 or p[1] != q[1] for q in SCHATTEN + DUESEN + ALTAERE):
                b.block(*p, 'decorated_pot[facing=north]' if i == 0 else 'candle[candles=%d,lit=true]' % int(r.integers(1, 5)))
    # Kristalle auf dem Schwarzen
    for x, y, z in b.zaehle('sculk', 'crying_obsidian'):
        if y > -5 and r.random() < 0.05 and b.da(x, y + 1, z) == 'air' and not any(p[1] == y + 1 and math.hypot(x - p[0], z - p[2]) < 3.2 for p in SCHATTEN + DUESEN + ALTAERE):
            b.block(x, y + 1, z, 'amethyst_cluster[facing=up]')


def licht(b):
    """Unsichtbares Licht neben den Lampen: warme Inseln. Es geht mit ihnen aus."""
    for x, y, z in b.zaehle('waxed_copper_bulb'):
        if y < 14:
            b.block(x, y + 2, z, 'light[level=9]', 'luft')
    for x, y, z in ((0, 20, 40), (-4, 20, 40), (4, 20, 40), (6, 24, 41), (0, 18, 34)):
        b.block(x, y, z, 'light[level=12]', 'luft')


def baue():
    b = Bau('lichtschlinger', 64, -8, 48, saat=53)
    raeume(b)
    draussen(b)
    b.leeren(ringsum(b.innen, 1), -8, 48)
    hof(b)
    mauer(b)
    pyramide(b)
    grube(b)
    bruecke(b)
    galerie(b)
    saeulen(b)
    for s in (-1, 1):
        versetzt(b, lambda t: turm(t, s), (11 * s, 0, 0))
    balken(b)
    koloss(b, -27, 15, False)
    koloss(b, 27, 15, True)
    ring(b)
    schatten(b)
    for p in ALTAERE:
        steht(b, *p)
    schaechte(b)
    kleinkram(b)
    licht(b)
    b.gong(-41, 5)
    b.duesen = [(x, z, y + 9) for x, y, z in DUESEN]
    b.fallen_fuellen(START, b.innen, b.duesen, 'cut_sandstone', 24)
    b.wand(b.innen, -7, 42)
    an = lambda *n: [p for p in b.zaehle(*n) if 'lit=false' not in b.da(*p)]
    b.punkte = {
        'start': [START], 'mitte': [(0, 1, -24)], 'auftritt': [(0, 1, -22)], 'kern': [(0, -4, 1)], 'gipfel': [(0, 17, 35)], 'ring': [(RING[0], RING[1], RING[2] - 2)],
        'altar': ALTAERE, 'frass': FRASS, 'schatten': SCHATTEN, 'decke': DECKE, 'duese': DUESEN,
        'lampe': an('waxed_copper_bulb', 'candle'), 'licht': b.zaehle('light'), 'sonne': b.zaehle('ochre_froglight', 'shroomlight'),
    }
    b.punkte['sonne'] = [p for p in b.punkte['sonne'] if p[2] > 35 and p[1] > 16]
    b.kaesten['bruecke'] = [(-4, -4, -12, 4, 5, 7)]
    b.kaesten['ring'] = [(-16, 28, 41, 2, 44, 44)]
    b.zonen['halle'] = b.innen
    return b


def pruefe(b):
    ziele = {k: b.punkte[k] for k in ('altar', 'frass', 'schatten', 'duese')}
    ziele.update(turmwest=[(-32, 9, -1)], turmost=[(32, 9, -1)], steg=[(-32, 9, 14), (32, 9, 17)], spitze=[(0, 17, 36)])
    f = b.pruefe_wege(START, b.innen, ziele, b.duesen, fall=24)
    for x, y, z in SCHATTEN:
        zu = [(x + i, y + j, z + k) for i in (-1, 0, 1) for k in (-1, 0, 1) for j in range(0, 8) if b.da(x + i, y + j, z + k).split('[')[0] not in FLACH | {'air', 'water', 'candle'}]
        if zu:
            f.append('schatten %s zu eng: %s bei %s' % ((x, y, z), b.da(*zu[0]), zu[0]))
        if b.da(x, y - 1, z) == 'air':
            f.append('schatten %s ohne Boden' % ((x, y, z),))
    for x, y, z in DECKE:
        zu = [(x + i, y - j, z + k) for i in range(-3, 4) for k in (-1, 0, 1) for j in range(1, 9) if b.da(x + i, y - j, z + k) not in ('air',) and 'light[' not in b.da(x + i, y - j, z + k)]
        if zu or b.da(x, y, z) == 'air':
            f.append('decke %s: %s' % ((x, y, z), zu[:1]))
    frisst = b.zaehle('torch', 'wall_torch', 'soul_torch', 'soul_wall_torch', 'lantern', 'soul_lantern')
    if frisst:
        f.append('Der Boss wuerde die Kulisse fressen: %s' % frisst[:3])
    if sorted(b.zaehle('lodestone')) != sorted((x, y - 1, z) for x, y, z in ALTAERE):
        f.append('Altaere falsch: %s' % b.zaehle('lodestone'))
    if len(b.zaehle('bell')) != 1:
        f.append('nicht genau eine Glocke')
    return f


ANSICHTEN = [('eingang', 0, 0, -43, 0, -12), ('hof', -4, 0, -30, -16, -12), ('zurueck', 0, 16, 34, 180, 14), ('oben', 0, 56, -50, 0, 48), ('west', 6, 0, -22, 72, -10), ('ost', -6, 0, -20, -70, -12),
             ('grube', -20, -3, -11, -50, 4), ('gipfel', 0, 12, 28, 0, -20), ('galerie', -31, 8, -29, -38, 8), ('stufe', -20, 4, 14, -120, -6), ('treppe', 0, 0, -13, 0, -10), ('dach', 24, 8, -36, 30, 4)]
