"""Gletscherfestung des Winterherzens: eine runde Thronhalle, die der Gletscher schon halb verschluckt hat.

Blickachse vom Tor (Norden) zum Altarraum (Sueden): Die leuchtende Eisrosette liegt genau hinter dem schwebenden Herzen.
Feste Plaetze (WinterherzArena): 8 Lagerfeuer auf Ring 15, 4 Sockel aus poliertem Diorit auf Ring 18, Gong bei z = -20.
Keine weiteren Waermequellen verbauen (Tag kataklysmen:waermequelle), sonst waere dort ein Gratis-Waermebecken.
"""
from arenabau import *

STIMMUNG = (0x142B55, 0x3F70A8, 0xBCDDEB, 0xCFE4FF, 0.80, 125)
R = 22.6
STEIN = Mix(('deepslate_bricks', 9), ('stone_bricks', 36), ('cracked_stone_bricks', 12), ('tuff_bricks', 20), ('andesite', 10), ('packed_ice', 6), ('snow_block', 4), skala=5)
DUNKEL = Mix(('deepslate_tiles', 48), ('polished_deepslate', 24), ('cracked_deepslate_tiles', 14), ('deepslate_bricks', 14), skala=4)
EIS = Mix(('blue_ice', 34), ('packed_ice', 50), ('snow_block', 8), ('light_blue_stained_glass', 8), skala=4)
ZAPFEN = Mix(('packed_ice', 60), ('blue_ice', 40), skala=3)
FELS = Mix(('snow_block', 52), ('stone', 16), ('andesite', 12), ('tuff', 6), ('packed_ice', 14), skala=9, fein=0.10)


def abstand(W, w):
    return (W - w + 180) % 360 - 180


def zacke(b, fuss, richtung, lang, dick, kern=True):
    """Eiskristall: laeuft spitz zu, die Spitze ist durchsichtig."""
    f, v = np.array(fuss, float), np.array(richtung, float)
    v = v / np.linalg.norm(v)
    b.ast([f, f + v * lang * 0.72], [dick, dick * 0.55], ZAPFEN)
    b.ast([f + v * lang * 0.7, f + v * lang], [dick * 0.45, 0.2], 'light_blue_stained_glass', 'luft')
    if kern and dick >= 1.4:
        b.ast([f, f + v * lang * 0.5], [dick * 0.45, 0.3], 'blue_ice')


def fichte(b, x, y, z, h):
    b.quader(x, y, z, x, y + h - 2, z, 'spruce_log[axis=y]')
    r = 0.0
    for i in range(h):
        yy = y + h - i
        r = 0.6 if i == 0 else 1.0 if i < 3 else (2.3 if i % 2 else 1.4) if i < 7 else (3.1 if i % 2 else 2.0)
        if i > h - 2:
            break
        m = np.hypot(b.X - x, b.Z - z) <= r
        b.schicht(yy, m, 'spruce_leaves[persistent=true,distance=1]', 'luft')
    b.block(x, y + h + 1, z, 'spruce_leaves[persistent=true,distance=1]', 'luft')


def boden(b):
    X, Z, D, W = b.X, b.Z, b.D, b.W
    b.schicht(0, D <= 28, STEIN)
    b.schicht(0, D <= R, Mix(('polished_andesite', 20), ('stone_bricks', 34), ('andesite', 10), ('cracked_stone_bricks', 12), ('tuff_bricks', 16), ('packed_ice', 8), skala=4, saat=3))
    # Dunkle Scheibe in der Mitte mit einer Schneeflocke aus Eis
    b.schicht(0, D <= 13.4, 'chiseled_tuff_bricks')
    b.schicht(0, D <= 12.5, DUNKEL)
    ax, az = np.abs(X), np.abs(Z)
    a, k = np.maximum(ax, az), np.minimum(ax, az)          # laengs und quer zu den geraden Armen
    diag = np.abs(ax - az)
    gerade = (k == 0) & (a <= 11)
    aeste = np.zeros_like(gerade)
    for ab, n in ((4, 3), (7, 3)):
        aeste |= (k == a - ab) & (k >= 1) & (k <= n)
    schraeg = (ax == az) & (ax <= 7)
    for ab in (3, 5):
        schraeg |= ((ax == ab) & (az >= ab) & (az <= ab + 2)) | ((az == ab) & (ax >= ab) & (ax <= ab + 2))
    b.schicht(0, schraeg, 'packed_ice')
    b.schicht(0, gerade | aeste, 'blue_ice')
    b.schicht(0, D <= 1.5, 'blue_ice')
    for x, z in ((0, 0), (11, 0), (-11, 0), (0, 11), (0, -11), (8, 8), (-8, 8), (8, -8), (-8, -8)):
        b.block(x, 0, z, 'sea_lantern')
    # Weg vom Tor zum Altarraum
    for z0, z1 in ((-23, -14), (14, 23)):
        b.schicht(0, (np.abs(X) <= 2) & (Z >= z0) & (Z <= z1), DUNKEL)
        b.schicht(0, (np.abs(X) == 3) & (Z >= z0) & (Z <= z1), 'polished_tuff')
    # Schneewehen zum Rand hin
    n = rausch2(X, 0, Z, 6, 21)
    b.schicht(0, (D > 15) & (D <= 28) & (n > 0.98 - weich(D, 14, 24) * 0.52), 'snow_block', 'fest')
    b.schicht(1, (D > 18.5) & (D <= R) & (rausch2(X, 0, Z, 4, 22) > 0.55), 'snow[layers=1]')
    # Waermebecken: gepflasterte Feuerstelle
    for i in range(8):
        w = math.pi * 2 * i / 8 + math.pi / 8
        x, z = runde(math.cos(w) * 15), runde(math.sin(w) * 15)
        d = np.maximum(np.abs(X - x), np.abs(Z - z))
        q = np.abs(X - x) + np.abs(Z - z)
        b.schicht(0, (d <= 2) & (q <= 3), 'polished_deepslate')
        b.schicht(0, d <= 1, 'chiseled_deepslate')
        b.schicht(1, d <= 2, 'air')
        b.block(x, 0, z, 'stone_bricks')
        b.block(x, 1, z, 'campfire[lit=true,facing=%s]' % ('north', 'east')[i % 2])
    # Sockel der Frostsaeulen
    for i in range(4):
        w = math.pi / 4 + math.pi / 2 * i
        x, z = runde(math.cos(w) * 18), runde(math.sin(w) * 18)
        d = np.hypot(X - x, Z - z)
        b.schicht(0, d <= 2.3, 'packed_ice')
        b.schicht(0, d <= 1.1, 'blue_ice')
        b.schicht(1, d <= 2.3, 'air')
        b.block(x, 0, z, 'polished_diorite')


def halle(b):
    """Zweistoeckige Rundwand aus 16 Feldern, oben abgebrochen."""
    X, Z, D, W = b.X, b.Z, b.D, b.W
    ring = (D > 24.4) & (D <= 28.4)
    weg = ((np.abs(X) <= 13) & (Z > 0)) | ((np.abs(X) <= 9) & (Z < 0))
    bruch = np.maximum(weich(27 - np.abs(abstand(W, 6)), 0, 7), weich(21 - np.abs(abstand(W, 199)), 0, 7))
    feld = (abstand(W, 0) + 11.25) % 22.5 - 11.25
    s = feld * math.pi / 180 * 25.5
    rand = 5.0 - np.abs(s)                                      # Abstand zum Pfeiler zwischen zwei Feldern
    pfeiler = (rand < 1.5) & (D > 23.6) & (D <= 28.4)
    hoch = 17.5 + 5 * (rausch(X, 0, Z, 5, 31) - 0.5) + np.where(rand < 1.5, 3, 0) - bruch * 14 - 6 * (rausch(X, 0, Z, 17, 33) > 0.62)
    b.raum(0, 24, lambda y: ring & ~weg & (y <= hoch), STEIN)
    b.raum(0, 24, lambda y: pfeiler & ~weg & (y <= hoch), Mix(('polished_deepslate', 30), ('deepslate_bricks', 40), ('stone_bricks', 30), skala=4))
    # Unten: Bogennischen mit Eis und Licht dahinter
    nische = lambda y: ring & ~weg & (np.abs(s) < 3.1) & (y <= 5 + np.sqrt(np.maximum(0, 3.2 ** 2 - s ** 2)))
    b.raum(1, 9, lambda y: nische(y) & (D <= 26.4), 'air')
    b.raum(1, 9, lambda y: nische(y) & (D > 26.4) & (D <= 27.4), Mix(('light_blue_stained_glass', 45), ('packed_ice', 40), ('blue_ice', 15), skala=3), 'fest')
    b.raum(2, 7, lambda y: nische(y) & (D > 27.4) & (np.abs(s) < 1.6), 'sea_lantern', 'fest')
    # Gesims und oben schmale Zwillingsfenster
    b.raum(10, 11, lambda y: ring & ~weg & (D <= 25.6) & (y <= hoch), 'polished_deepslate', 'fest')
    b.raum(11, 11, lambda y: (D > 23.5) & (D <= 24.5) & ~weg & (hoch >= 12), Nach('deepslate_tile_stairs[half=top,facing={aus}]'), 'luft')
    b.raum(13, 16, lambda y: ring & ~weg & (np.abs(np.abs(s) - 1.9) < 0.9), 'air')
    # Banner und Laternen an den Pfeilern
    for i in range(16):
        w = math.radians(11.25 + 22.5 * i)
        x, z = runde(math.cos(w) * 23), runde(math.sin(w) * 23)
        if b.da(x + runde(math.cos(w)), 8, z + runde(math.sin(w))) == 'air' or abs(x) < 9:
            continue
        for y in range(4, 10):
            b.block(x, y, z, 'blue_wool' if y > 4 else 'light_blue_wool', 'luft')
        b.block(x, 7, z, 'white_wool')
    # Rippen des eingestuerzten Dachs, mit Eiszapfen
    for i in range(16):
        w = math.radians(11.25 + 22.5 * i)
        c, q = math.cos(w), math.sin(w)
        if b.da(runde(c * 26), 15, runde(q * 26)) == 'air':
            continue
        ende = 21 - 9 * b.zufall.random()
        p = b.ast([(c * 26, 14, q * 26), (c * 24.5, 20, q * 24.5), (c * 21, 24.5, q * 21), (c * ende * 0.8, 27.5, q * ende * 0.8)], [1.3, 1.1, 0.9, 0.6], DUNKEL)
        for x, y, z in p[len(p) // 3::4]:
            if b.zufall.random() < 0.6:
                l = b.zufall.integers(2, 5)
                for j in range(1, l + 2):
                    b.block(x, y - j - 0.5, z, 'packed_ice' if j < l else 'light_blue_stained_glass_pane', 'luft')
    return bruch


def altarraum(b):
    """Rechteckiger Chor hinter dem Boss: Stufen, Eisthron, Rosette, Kranz aus Eiskristallen."""
    X, Z = b.X, b.Z
    chor = (np.abs(X) <= 13) & (Z >= 24) & (Z <= 40)
    stufe = np.clip((Z - 24) // 2 + 1, 0, 5)
    b.raum(0, 5, lambda y: chor & (y <= stufe), Mix(('snow_block', 20), ('polished_andesite', 40), ('stone_bricks', 40), skala=4))
    for i in range(5):
        z = 24 + 2 * i
        b.schicht(i + 1, (np.abs(X) <= 6) & (Z == z), 'deepslate_tile_stairs[facing=south,half=bottom]')
        b.schicht(i + 1, (np.abs(X) <= 6) & (Z == z + 1), DUNKEL)
    b.schicht(5, (np.abs(X) <= 6) & (Z >= 33) & (Z <= 38), DUNKEL)
    # Seitenwaende und Rueckwand mit Giebel
    seite = (np.abs(X) >= 11) & (np.abs(X) <= 13) & (Z >= 24) & (Z <= 40)
    b.raum(0, 20, lambda y: seite & (y <= 14 + (Z - 24) * 0.35 + 3 * rausch(X, 0, Z, 4, 41)), STEIN)
    for z in (28, 33):
        b.raum(6, 13, lambda y: seite & (np.abs(Z - z) <= 1) & (y <= 13 - (np.abs(Z - z) > 0)), 'light_blue_stained_glass')
        b.raum(6, 12, lambda y: (np.abs(X) == 13) & (np.abs(Z - z) <= 1), 'sea_lantern')
    rueck = (np.abs(X) <= 13) & (Z >= 38) & (Z <= 40)
    b.raum(0, 40, lambda y: rueck & (y <= 38 - np.abs(X) * 1.15 + 1.6 * rausch(X, 0, Z, 2.5, 42)), Mix(('deepslate_bricks', 40), ('deepslate_tiles', 26), ('cracked_deepslate_bricks', 14), ('polished_deepslate', 20), skala=4))
    # Rosette: Radius 7,5 um y = 15
    x, y = np.meshgrid(np.arange(-10, 11), np.arange(4, 27), indexing='ij')
    x, y = x.ravel(), y.ravel()
    d = np.hypot(x, y - 15)
    u, v = np.abs(x), np.abs(y - 15)
    a, k = np.maximum(u, v), np.minimum(u, v)
    masswerk = ((k == 0) | (u == v) | (np.abs(d - 4) < 0.5) & (d < 7) | ((k == a - 4) & (k <= 2) & (k > 0))) & (d < 7.4)
    innen = d < 7.4
    rahmen = (d >= 7.4) & (d < 9.3)
    # Tiefblau, damit sich das blasse Herz davor abhebt. Hell sind nur acht Medaillons und die Mitte
    w8 = (np.degrees(np.arctan2(y - 15, x)) + 45) % 45 - 22.5
    medaillon = np.hypot(d * np.cos(np.radians(w8)) - 5.4, d * np.sin(np.radians(w8))) < 1.25
    b.fuell(x[innen], y[innen], 39, 'blue_concrete')
    b.fuell(x[medaillon], y[medaillon], 39, 'sea_lantern')
    b.fuell(x[innen], y[innen], 38, 'blue_stained_glass')
    b.fuell(x[medaillon], y[medaillon], 38, 'light_blue_stained_glass')
    k8 = masswerk & ~medaillon
    b.fuell(x[k8], y[k8], 38, 'polished_deepslate')
    b.fuell(x[d < 1.5], y[d < 1.5], 39, 'sea_lantern')
    b.fuell(x[d < 1.5], y[d < 1.5], 38, 'light_blue_stained_glass')
    b.fuell(x[rahmen], y[rahmen], 37, Mix(('polished_deepslate', 62), ('blue_ice', 22), ('deepslate_tiles', 16), skala=2.5))
    # Zwei schlanke Fenster und ein Stern im Giebel
    for v in (-1, 1):
        b.quader(3 * v, 26, 38, 3 * v, 30, 38, 'blue_stained_glass')
        b.quader(3 * v, 26, 39, 3 * v, 30, 39, 'blue_concrete')
    b.quader(0, 29, 38, 0, 33, 38, 'light_blue_stained_glass')
    b.quader(0, 29, 39, 0, 33, 39, 'sea_lantern')
    # Kristalle brechen hinter dem Giebel hervor
    for x0, y0, w, l, dick in ((0, 35, 90, 7, 1.7), (-6, 29, 112, 9, 1.8), (6, 29, 68, 9, 1.8), (-11, 23, 131, 10, 1.9), (11, 23, 49, 10, 1.9), (-13, 15, 150, 8, 1.6), (13, 15, 30, 8, 1.6)):
        c, q = math.cos(math.radians(w)), math.sin(math.radians(w))
        zacke(b, (x0, y0, 41), (c, q, 0.10), l, dick)
    # Eisthron
    b.quader(-2, 6, 34, 2, 6, 36, 'packed_ice')
    b.quader(-1, 7, 34, 1, 7, 34, 'blue_ice')
    b.quader(-2, 7, 34, -2, 8, 35, 'packed_ice')
    b.quader(2, 7, 34, 2, 8, 35, 'packed_ice')
    b.quader(-2, 7, 36, 2, 9, 36, 'packed_ice')
    for x, h in ((-2, 11), (-1, 10), (0, 12), (1, 10), (2, 11)):
        b.quader(x, 9, 36, x, h, 36, 'blue_ice')
    for x in (-5, 5):
        b.quader(x, 6, 33, x, 8, 33, 'polished_deepslate')
        b.block(x, 9, 33, 'soul_lantern')
    # Gefrorene Wasserfaelle links und rechts
    for v in (-1, 1):
        m = (np.abs(X * v - 17) <= 3.2) & (Z >= 18) & (Z <= 28) & (b.D > 23.4)
        h = 19 - np.abs(X * v - 17) * 0.8 - 2 * rausch(X, 0, Z, 2, 43)
        b.raum(0, 19, lambda y: m & (y <= h) & (b.D > 25.2 - (y < 3) * 1.2 + 0.9 * rausch(X, y / 7, Z, 1.7, 44)), Mix(('blue_ice', 26), ('packed_ice', 44), ('light_blue_stained_glass', 18), ('snow_block', 12), skala=2.2, fein=0.3))


def tor(b):
    """Torhaus im Norden: hier kommen die Spieler an, der Weg nach draussen ist zugeschneit."""
    X, Z = b.X, b.Z
    haus = (np.abs(X) <= 9) & (Z >= -32) & (Z <= -24)
    b.raum(0, 15, lambda y: haus & (y <= 11 + 3 * rausch(X, 0, Z, 3, 51)), STEIN)
    for x, h in ((-7, 21), (7, 15)):
        d = np.hypot(X - x, Z + 27)
        b.raum(0, 24, lambda y: (d <= 3.6) & (y <= h + 2 * rausch(X, 0, Z, 2, 52)), Mix(('stone_bricks', 45), ('cracked_stone_bricks', 20), ('deepslate_bricks', 35), skala=4))
        b.raum(9, 9, lambda y: (d <= 4.4) & (d > 3.6), 'polished_deepslate', 'luft')
        b.quader(x, 12, -24, x, 14, -23, 'air')
        b.block(x, 12, -25, 'soul_lantern')
    b.raum(1, 8, lambda y: haus & (np.abs(X) <= 2.5) & (y <= 5 + np.sqrt(np.maximum(0, 6.3 - X ** 2))), 'air')
    b.raum(1, 8, lambda y: haus & (Z <= -26) & (np.abs(X) <= 2.5) & (y <= 5 + np.sqrt(np.maximum(0, 6.3 - X ** 2))) & (y < (-26 - Z) * 1.6 + rausch(X, 0, Z, 2, 53)), Mix(('snow_block', 85), ('packed_ice', 15)))
    b.raum(5, 8, lambda y: (Z == -25) & (np.abs(X) <= 2) & (y <= 7), 'iron_bars', 'luft')
    for x in (-4, 4):
        b.quader(x, 3, -24, x, 5, -24, 'air')
        b.block(x, 5, -24, 'chain[axis=y]')
        b.block(x, 4, -24, 'lantern[hanging=true]')


def draussen(b, bruch):
    """Gletscher in den Breschen und der Kranz aus Bergen."""
    X, Z, D, W = b.X, b.Z, b.D, b.W
    frei = ~((np.abs(X) <= 14) & (Z > 0) & (Z < 41)) & ~((np.abs(X) <= 10) & (Z < 0) & (Z > -33))
    grat = 1 - np.abs(2 * rausch2(X, 0, Z, 19, 61) - 1)
    H = -2 + weich(D, 28, 39) * (9 + 25 * grat ** 1.6) + 4 * rausch(X, 0, Z, 4, 62) - weich(D, 42, 47.5) * 7
    H = np.where((np.abs(X) <= 17) & (Z > 0), np.minimum(H, 15 + 0.6 * np.abs(X)), H)
    stufe = 3.6
    H = np.where(H > 4, (np.floor(H / stufe + rausch(X, 0, Z, 5, 65) - 0.5) + 0.5) * stufe + 1.4 * rausch(X, 0, Z, 3, 66), H)
    m = (D > 28.4) & (D <= 47) & frei
    b.gelaende(m, np.maximum(H, 0), FELS, -2)
    schnee = m & (H - np.minimum.reduce([np.roll(H, 1, 0), np.roll(H, -1, 0), np.roll(H, 1, 1), np.roll(H, -1, 1)]) < 4.5)
    x, y, z = X[schnee], np.floor(np.maximum(H, 0))[schnee].astype(int), Z[schnee]
    b.fuell(x, y, z, 'snow_block')
    # Gletscherzunge: faellt durch die Bresche bis an den Kampfplatz
    g = (bruch > 0.15) & (D > 23.2) & (D <= 40) & frei
    G = bruch * (0.6 + (D - 23) * 1.25) + 3.5 * (rausch2(X, 0, Z, 5, 63) - 0.4) + np.where(rausch(X * 0.5, 0, Z * 1.6, 3, 64) > 0.68, -3, 0)
    G = np.minimum(G, 21)
    b.gelaende(g & (G >= 1) & (G >= np.minimum(H, 18) - 2), G, Mix(('blue_ice', 26), ('packed_ice', 46), ('snow_block', 22), ('light_blue_stained_glass', 6), skala=4), 0, 3)
    r = b.zufall
    for w, n in ((6, 9), (199, 7)):
        for _ in range(n):
            a, e = math.radians(w + r.uniform(-24, 24)), r.uniform(24.5, 33)
            x, z = math.cos(a) * e, math.sin(a) * e
            oben = max([y for y in range(0, 24) if b.da(runde(x), y, runde(z)) != 'air'] or [0])
            zacke(b, (x, oben - 1, z), (-math.cos(a) * r.uniform(0.1, 0.8), 1, -math.sin(a) * r.uniform(0.1, 0.8)), r.uniform(5, 11), r.uniform(0.9, 1.9))
    # Fichten auf den Haengen
    for _ in range(170):
        a, e = r.uniform(0, 2 * math.pi), r.uniform(30, 43)
        x, z = runde(math.cos(a) * e), runde(math.sin(a) * e)
        if not frei[x + b.r, z + b.r] or bruch[x + b.r, z + b.r] > 0.3:
            continue
        o = max([y for y in range(-2, 34) if b.da(x, y, z) != 'air'] or [-9])
        if o < 3 or o > 23 or b.da(x, o, z) != 'snow_block' or any('spruce' in b.da(x + i, o + 3, z + j) for i in (-2, 0, 2) for j in (-2, 0, 2)):
            continue
        fichte(b, x, o + 1, z, int(r.integers(6, 11)))


def schneefall(b):
    """Schnee auf allem, was oben offen liegt, ausser auf Eis und Licht."""
    x, y, z = b.oben_auf((b.D > R) & ~((np.abs(b.X) <= 7) & (b.Z > 0) & (b.Z < 38)))
    voll = np.array([not any(t in s for t in ('ice', 'glass', 'lantern', 'chain', 'bars', 'stairs', 'wool', 'snow[', 'air', 'pane', 'barrier')) for s in b.palette])
    k = voll[b.a[x + b.r, y - b.unten, z + b.r]]
    n = rausch2(x, 0, z, 5, 71)
    for lage in (1, 2, 3):
        m = k & (n > 0.24 + 0.16 * (lage - 1))
        b.fuell(x[m], y[m] + 1, z[m], 'snow[layers=%d]' % lage)


def baue():
    b = Bau('winterherz', 47, -3, 44, saat=11)
    boden(b)
    bruch = halle(b)
    altarraum(b)
    tor(b)
    draussen(b, bruch)
    schneefall(b)
    b.freiraeumen(23.2, 14)
    b.gong(-20)
    b.barriere(22.6, 24.0, 1, 26)
    return b


def pruefe(b):
    f = b.frei(22.5, 14)
    feuer = [p for p in b.zaehle('campfire', 'soul_campfire') if max(abs(p[0]), abs(p[2])) <= 26 and -2 <= p[1] <= 8]
    sockel = [p for p in b.zaehle('polished_diorite') if max(abs(p[0]), abs(p[2])) <= 26 and -2 <= p[1] <= 8]
    if len(feuer) != 8 or any(p[1] != 1 for p in feuer):
        f.append('%d statt 8 Waermebecken' % len(feuer))
    if len(sockel) != 4 or any(p[1] != 0 for p in sockel):
        f.append('%d statt 4 Saeulensockel' % len(sockel))
    warm = b.zaehle('fire', 'soul_fire', 'lava', 'magma_block', 'furnace', 'blast_furnace', 'smoker', 'lava_cauldron')
    if warm:
        f.append('zusaetzliche Waermequellen: %s' % warm[:3])
    return f


ANSICHTEN = [('eingang', 0, 0, -18, 0, -8), ('mitte', 0, 0, -6, 0, -12), ('zurueck', 0, 0, 14, 180, -8), ('oben', 0, 27, -21, 0, 50), ('gletscher', -14, 0, 0, -90, -8), ('west', 12, 0, -6, 105, -8)]
