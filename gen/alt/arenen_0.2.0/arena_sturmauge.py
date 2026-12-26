"""Im Auge des Sturms: Wolkeninseln mit den Truemmern einer Wetterwarte, ringsum die kreisende Sturmwand.

Feste Plaetze (SturmaugeArena.planen rechnet genauso): 8 Inseln, die Mitte jeder Insel ist ein gewachster oxidierter Kupferblock
(sonst nirgends verbauen). Auf seiner Hoehe reicht die Insel bis Radius 7 (unterste) oder 4. Truemmer stehen nur aussen, damit
die Sicht zum Auge frei bleibt. Zwischen den Inseln tragen Windstroemungen nach oben, deren Schacht muss leer sein.
Keine Blitzableiter (gehoeren den Spielern) und nur eine Glocke (jede weckt den Boss).
"""
from arenabau import *

STIMMUNG = (0xE6F2F4, 0x8EA7AB, 0x55676A, 0xDCEBF0, 0.80, 135)
WOLKE = Mix(('white_wool', 76), ('snow_block', 24), skala=5, fein=0.1)
PFLASTER = Mix(('calcite', 40), ('smooth_quartz', 26), ('quartz_bricks', 34), skala=4, fein=0.2)
MAUER = Mix(('quartz_bricks', 34), ('calcite', 30), ('smooth_quartz', 24), ('polished_diorite', 12), skala=3)
KUPFER = Mix(('waxed_oxidized_cut_copper', 60), ('waxed_weathered_cut_copper', 40), skala=3)
MARKER = 'waxed_oxidized_copper'


def inseln():
    """Mitte (x, y, z), Radius und Winkel jeder Insel, wie SturmaugeArena.planen."""
    out = [(0, 0, 0, 7, 270)]
    for i in range(1, 8):
        a, r = math.radians(140 + (i - 1) * 47), 16 + i * 0.2
        out.append((runde(math.cos(a) * r), i * 5, runde(math.sin(a) * r), 4, (140 + (i - 1) * 47) % 360))
    return out


def insel(b, x, y, z, r, w):
    X, Z = b.X, b.Z
    d = np.hypot(X - x, Z - z)
    farbe = Verlauf(y - 11, y - 1, 'gray_concrete', 'gray_wool', 'cyan_terracotta', 'clay', 'clay', 'white_wool', 'white_wool', 'white_wool', 'snow_block', streu=0.13, saat=y)
    b.ellipse((x, y - 2.6, z), (r + 1.2, 2.6, r + 1.2), farbe, rauh=0.22, saat=y)
    b.ellipse((x, y - 5.2, z), (r * 0.8 + 0.6, 3.0, r * 0.8 + 0.6), farbe, 'luft', rauh=0.3, saat=y + 1)
    b.ellipse((x, y - 8.0, z), (r * 0.45 + 0.4, 3.2, r * 0.45 + 0.4), farbe, 'luft', rauh=0.4, saat=y + 2)
    # Duenner Saum aus Glas, damit die Kante weich aussieht
    b.ellipse((x, y - 2.8, z), (r + 2.0, 1.5, r + 2.0), 'white_stained_glass', 'luft', rauh=0.35, loch=0.35, saat=y + 5)
    # Wolkenfetzen nach aussen, unterhalb der Lauf-Flaeche
    a = math.radians(w)
    if y:
        b.ellipse((x + math.cos(a) * 5, y - 3.2, z + math.sin(a) * 5), (4.2, 2.0, 4.2), farbe, 'luft', rauh=0.3, saat=y + 3)
        b.ellipse((x + math.cos(a) * 8.5, y - 4.4, z + math.sin(a) * 8.5), (3.0, 1.5, 3.0), farbe, 'luft', rauh=0.35, saat=y + 4)
    # Die Lauf-Flaeche: genau rund, aussen Wolke, innen Pflaster mit Windrose
    b.leeren(d <= r + 6, y, min(y + 9, b.oben))
    b.schicht(y - 1, d <= r + 0.4, 'white_wool')
    b.schicht(y, d <= r + 0.4, WOLKE)
    b.schicht(y, d <= r - 1.0, PFLASTER)
    dx, dz = np.abs(X - x), np.abs(Z - z)
    a, k = np.maximum(dx, dz), np.minimum(dx, dz)
    rose = ((k == 0) & (a <= r - 1)) | ((dx == dz) & (dx <= (r - 1) // 2))
    b.schicht(y, rose, KUPFER)
    if r > 5:
        b.schicht(y, (np.abs(d - 5.2) < 0.5), 'smooth_quartz')
        b.schicht(y, rose, KUPFER)
    b.block(x, y, z, MARKER)


class Ort:
    """Ortsnetz einer Insel: aussen (weg vom Auge), quer (in Drehrichtung), hoch ueber dem Boden."""

    def __init__(self, b, i):
        self.b = b
        self.x, self.y, self.z, self.r, w = i
        a = math.radians(w)
        self.o, self.t = np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])

    def __call__(self, aussen, quer, hoch):
        p = np.array([self.x, self.z]) + self.o * aussen + self.t * quer
        return runde(p[0]), self.y + hoch, runde(p[1])

    def setze(self, aussen, quer, hoch, mat, nur=None):
        self.b.block(*self(aussen, quer, hoch), mat, nur)

    def saeule(self, aussen, quer, h, mat, fuss='chiseled_quartz_block', kopf=None):
        x, y, z = self(aussen, quer, 1)
        self.b.quader(x, y - 2, z, x, y - 1, z, 'white_wool', 'luft')
        self.b.quader(x, y, z, x, y + h - 1, z, mat)
        self.b.block(x, y, z, fuss)
        if kopf:
            self.b.block(x, y + h, z, kopf)


def truemmer(b, ins):
    r = b.zufall
    # 0: Vorplatz mit abgebrochenen Saeulen, frei Richtung erster Stroemung
    for w, h in ((205, 5), (235, 3), (305, 6), (335, 2), (20, 4), (170, 7)):
        c = math.radians(w)
        x, z = runde(math.cos(c) * 8.2), runde(math.sin(c) * 8.2)
        b.quader(x, -3, z, x, 0, z, 'white_wool')
        b.quader(x - 1, -2, z - 1, x + 1, -1, z + 1, 'white_wool', 'luft')
        b.quader(x, 1, z, x, h, z, 'quartz_pillar[axis=y]')
        b.block(x, 1, z, 'chiseled_quartz_block')
        if h > 4:
            b.block(x, h + 1, z, 'waxed_oxidized_cut_copper_slab[type=bottom]')
    # 1: Rest eines Torbogens
    o = Ort(b, ins[1])
    o.saeule(4, -3, 7, 'quartz_pillar[axis=y]')
    o.saeule(4, 3, 4, 'quartz_pillar[axis=y]')
    for q, h in ((-3, 8), (-2, 8), (-2, 9), (-1, 9), (0, 9), (0, 10), (-1, 10)):
        o.setze(4, q, h, MAUER)
    for q in (-4, -3, -2):
        o.setze(5, q, 1, MAUER)
    o.setze(5, -4, 2, MAUER)
    # 2: Baum, vom Wind gebeugt und halb entwurzelt
    o = Ort(b, ins[2])
    p = [o(4, -1, 0), o(4.4, -0.6, 3), o(4.8, 1.2, 5), o(5.0, 3.6, 6.4)]
    b.ellipse(np.array(o(4.4, -0.8, -2)), (2.2, 1.6, 2.2), Mix(('dirt', 50), ('rooted_dirt', 30), ('grass_block', 20)), rauh=0.2)
    b.leeren(np.hypot(b.X - o.x, b.Z - o.z) <= 3.4, o.y + 1, o.y + 3)
    b.schicht(o.y, np.hypot(b.X - o.x, b.Z - o.z) <= 3.2, PFLASTER, 'luft')
    b.ast(p, [1.0, 0.7, 0.55, 0.4], 'oak_wood')
    for q, h, g in ((3.4, 7.2, 2.4), (5.6, 7.6, 2.1), (7.6, 7.2, 1.6), (9.2, 6.6, 1.1)):
        b.ellipse(o(5.2, q, h), (g, g * 0.6, g), 'oak_leaves[persistent=true,distance=1]', 'luft', rauh=0.25, loch=0.1, saat=int(q * 10))
    for q in (-2.4, -0.6, 1.2):
        b.ast([o(4.2, q * 0.6, -2), o(5, q, -5), o(5.6, q * 1.7, -7)], [0.6, 0.4, 0.3], 'oak_wood', 'luft')
    # 3: Stueck der Kupferkuppel
    o = Ort(b, ins[3])
    m = np.array(o(1, 0, 1), float)
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            for dy in range(0, 8):
                d = math.sqrt(dx * dx + dy * dy + dz * dz)
                aussen = dx * o.o[0] + dz * o.o[1]
                quer = dx * o.t[0] + dz * o.t[1]
                if 5.0 <= d < 6.0 and aussen > 2.2 and dy < 6.2 - 0.5 * max(0, quer) + 1.4 * rausch([dx], [dy], [dz], 2, 5)[0]:
                    b.block(m[0] + dx, m[1] + dy, m[2] + dz, 'waxed_weathered_copper_grate' if abs(quer) < 0.6 and dy % 3 == 1 else KUPFER)
    # 4: Stube des Wetterwarts
    o = Ort(b, ins[4])
    for q in range(-3, 4):
        for h in range(1, 6 - (q > 1) - (q > 2) * 2):
            o.setze(4, q, h, 'white_stained_glass' if q in (-1, 0) and h in (2, 3) else MAUER)
        o.setze(4, q, 0, 'white_wool')
        o.setze(5, q, -1, 'white_wool')
    for a in (3, 2):
        for h in range(1, 5 - (a < 3) * 2):
            o.setze(a, -4, h, MAUER, 'luft')
    o.setze(3, -3, 1, 'bookshelf')
    o.setze(3, -3, 2, 'bookshelf')
    o.setze(3, -2, 1, 'barrel[facing=up]')
    o.setze(3, -2, 2, 'candle[candles=3,lit=true]')
    o.setze(3, 0, 1, 'cartography_table')
    o.setze(3, 1, 1, 'barrel[facing=up]')
    o.setze(3, 1, 2, 'lantern')
    o.setze(3, 2, 1, 'bookshelf')
    # 5: Windrad mit gebrochenen Fluegeln
    o = Ort(b, ins[5])
    x, y, z = o(4.6, 0, 0)
    b.quader(x - 1, y - 2, z - 1, x + 1, y, z + 1, 'white_wool')
    b.quader(x, y + 1, z, x, y + 8, z, 'stripped_spruce_log[axis=y]')
    b.quader(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, MAUER)
    nabe = np.array(o(3.6, 0, 8), float)
    b.ast([nabe, np.array(o(5.4, 0, 8), float)], [0.5, 0.5], 'stripped_spruce_wood')
    for w, l in ((20, 6), (110, 7), (200, 3), (290, 6)):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        for k in range(1, l + 1):
            q, h = c * k, 8 + s * k
            o.setze(3.4, q, runde(h), 'spruce_planks')
            if k > 1:
                o.setze(3.4, q - s * 1.1, runde(h + c * 1.1), 'white_wool')
    # 6: Saeulenkreis mit Ketten
    o = Ort(b, ins[6])
    for q, h, a in ((-3.6, 7, 2.6), (-1.4, 6, 4.2), (1.4, 8, 4.2), (3.6, 4, 2.6)):
        o.saeule(a, q, h, 'quartz_pillar[axis=y]', kopf='chiseled_quartz_block')
    b.linie(o(4.2, -1.4, 7), o(4.2, 1.4, 7), MAUER)
    b.linie(o(2.6, -3.6, 8), o(4.2, -1.4, 8), KUPFER)
    b.linie(o(4.2, -1.4, 8), o(4.2, 1.4, 8), KUPFER)
    x, y, z = o(4.2, 0, 6)
    for i in range(2):
        b.block(x, y - i, z, 'chain[axis=y]', 'luft')
    b.block(x, y - 2, z, 'lantern[hanging=true]')
    # 7: Das Himmelsrohr, auf das Auge gerichtet
    o = Ort(b, ins[7])
    for q in (-3, 3):
        o.saeule(3.6, q, 5, 'quartz_pillar[axis=y]', kopf='waxed_oxidized_cut_copper')
    b.quader(*o(4, 0, -1), *o(4, 0, 2), MAUER)
    b.ast([o(6.4, 0, 3), o(4, 0, 4.4), o(1.4, 0, 6)], [1.5, 1.35, 1.2], KUPFER)
    b.ast([o(1.8, 0, 6), o(0.6, 0, 6.6)], [1.75, 1.75], 'waxed_exposed_cut_copper')
    b.block(*o(0.2, 0, 6.8), 'light_blue_stained_glass')
    b.ellipse(o(6.8, 0, 2.8), 0.9, 'waxed_exposed_cut_copper')


def sturmwand(b):
    """Trichter aus Wolkenbaendern, die sich nach oben winden. Unten dreht sich der dunkle Grund."""
    X, Z, D, W = b.X, b.Z, b.D, b.W
    for y in range(b.unten, b.oben + 1):
        t = (y - b.unten) / (b.oben - b.unten)
        R = 37 + 12 * t ** 1.25
        w = np.radians(W + y * 3.6)                                   # Drall: Alles laeuft mit den Armen mit
        rau = 0.70 * rausch(np.cos(w) * 11, y * 0.75, np.sin(w) * 11, 5.0, 81) + 0.30 * rausch(np.cos(w) * 24, y * 0.9, np.sin(w) * 24, 4.6, 82)
        arm = 0.5 + 0.5 * np.sin(np.radians(W * 3 + y * 10.8 + 90 * (rau - 0.5)))
        dichte = 0.52 * arm + 0.48 * rau
        tief = D - R + 3.4 * (arm - 0.5) - 3.0 * (rau - 0.5)
        m = (tief > 0) & (tief <= 2.4) & (dichte > 0.33 + 0.06 * t) & (D <= b.r)
        hell = 0.24 + 0.42 * t + 0.26 * arm + 0.36 * (rau - 0.5) + 0.05 * (rausch(X, y, Z, 2.2, 85) - 0.5)
        for a, e, mat in ((-9, 0.32, 'gray_concrete'), (0.32, 0.42, 'gray_wool'), (0.42, 0.52, 'cyan_terracotta'), (0.52, 0.60, 'light_gray_wool'), (0.60, 0.70, 'clay'), (0.70, 0.86, 'white_wool'), (0.86, 9, 'snow_block')):
            b.schicht(y, m & (hell >= a) & (hell < e), mat)
        # Wetterleuchten im Inneren der Wand
        b.schicht(y, m & (rausch(X, y, Z, 4.5, 83) > 0.86), 'light_gray_stained_glass')
        b.schicht(y, (tief > 2.2) & (tief <= 3.4) & (D <= b.r) & (rausch(X, y, Z, 4.5, 83) > 0.80), 'sea_lantern')
    for i, y in enumerate(range(b.unten, b.unten + 3)):
        a = W + D * 7.5
        m = (D <= 40) & (D > 3) & (rausch2(X, y * 2, Z, 5, 84) + 0.34 * np.sin(np.radians(a * 3)) > 0.44 + 0.13 * i)
        b.schicht(y, m, (Mix(('gray_concrete', 40), ('black_concrete', 30), ('gray_wool', 30), skala=4), Mix(('gray_wool', 60), ('cyan_terracotta', 40), skala=4), Mix(('clay', 60), ('cyan_terracotta', 40), skala=4))[i])
    b.schicht(b.unten, D <= 3, 'sea_lantern')


def leuchtturm(b):
    """Blickpunkt im Sueden: der Leuchtturm der Warte, losgerissen und schief, aber sein Licht brennt noch."""
    X, Z = b.X, b.Z
    weiss = Mix(('calcite', 46), ('smooth_quartz', 30), ('quartz_bricks', 24), skala=4, fein=0.2)
    for y in range(-19, 36):
        cx, cz = -1.5 + 0.17 * y, 33.0 - 0.04 * y
        d, w = np.hypot(X - cx, Z - cz), np.degrees(np.arctan2(Z - cz, X - cx)) % 360
        rad = float(np.interp(y, [-6, 19], [5.4, 3.7]))
        if y < -6:                                               # Felsbrocken, auf dem er stand
            fels = 7.0 * math.sqrt(max(0, 1 - ((-6 - y) / 13.5) ** 1.5))
            b.schicht(y, d + 2.6 * (rausch(X, y, Z, 3, 121) - 0.5) <= fels, Mix(('stone', 44), ('andesite', 26), ('cobblestone', 18), ('grass_block' if y == -7 else 'dirt', 12), skala=3))
        elif y <= 19:
            band = (y + 6) // 5 % 2
            b.schicht(y, (d <= rad) & (d > rad - 1.5), KUPFER if band else weiss)
            b.schicht(y, d <= rad - 1.5, 'air')
            stufe = (w - y * 38) % 360
            b.schicht(y, (d <= rad - 1.5) & (d > 0.8) & (stufe < 46), 'spruce_planks')
            b.schicht(y, d <= 0.8, 'stripped_spruce_log[axis=y]')
            riss = np.abs((w - 232 + 180) % 360 - 180) < 34 - 7.5 * abs(y - 6.5) + 14 * (rausch(X, y, Z, 2.5, 122) - 0.5)
            b.schicht(y, (d <= rad + 0.2) & (d > rad - 1.5) & riss, 'air')
            if y % 5 in (2, 3) and not band:
                b.schicht(y, (d <= rad + 0.2) & (d > rad - 1.5) & (np.abs((w - 285 + 180) % 360 - 180) < 9), 'ochre_froglight[axis=y]')
        elif y == 20:
            b.schicht(y, d <= 5.6, 'smooth_quartz')
        elif y <= 25:
            b.schicht(y, (d <= 3.4) & (d > 2.4), 'white_stained_glass')
            b.schicht(y, (d <= 3.6) & (d > 2.4) & ((w + 9) % 60 < 18), 'waxed_oxidized_cut_copper')
            b.schicht(y, d <= 1.7, Mix(('ochre_froglight[axis=y]', 60), ('shroomlight', 40), skala=2))
            if y == 21:
                b.schicht(y, (d <= 5.6) & (d > 4.7), 'iron_bars')
        else:
            kegel = 4.9 - (y - 26) * 0.95
            b.schicht(y, d <= max(kegel, 0.5 if y < 34 else 0), 'waxed_oxidized_cut_copper' if y % 3 else 'waxed_weathered_cut_copper')


def treibgut(b):
    """Was der Sturm mitgerissen hat: Boot, Dach, Wagen, Baeume, Felsen. Alles ausserhalb der Inseln."""
    r = b.zufall
    # Boot, schraeg in der Luft
    def boot(w, d, y, lang):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        m, v, q = np.array([c * d, y, s * d]), np.array([-s, 0.28, c]), np.array([c, 0, s])
        for k in np.arange(-lang, lang + 0.1, 0.5):
            br = 2.4 * math.sqrt(max(0, 1 - (abs(k) / (lang + 0.6)) ** 2.4))
            for j in np.arange(-br, br + 0.1, 0.5):
                h = -1.2 if abs(j) < br - 0.9 else 0.3 + 0.5 * (abs(k) / lang) ** 2
                p = m + v * k + q * j
                b.block(p[0], p[1] + h, p[2], 'spruce_planks' if h < 0 else 'dark_oak_planks')
                if h > 0:
                    b.block(p[0], p[1] - 0.6, p[2], 'spruce_planks')
        p = m + v * 0.8
        b.ast([p, p + (0.8, 8, 0.6)], [0.45, 0.4], 'stripped_spruce_wood')
        for h in range(3, 8):
            for j in np.arange(-2.4 + (h > 6), 2.6 - (h - 3) * 0.4, 0.8):
                if r.random() < 0.82:
                    b.block(*(p + (0.1 * h, h, 0.08 * h) + v * 0.2 + np.array([-s, 0, c]) * (j + 0.6)), 'white_wool')
    boot(58, 31, 21, 6.5)
    # Dach eines Hauses
    c, s = math.cos(math.radians(205)) * 31, math.sin(math.radians(205)) * 31
    for i in range(-4, 5):
        for k in range(-4, 5):
            h = 3 - abs(k)
            if r.random() < 0.88:
                b.block(c + i, 24 + h + i * 0.35, s + k, 'spruce_planks' if abs(k) < 4 and i not in (-4, 4) else 'stripped_oak_log[axis=x]')
        if i in (-3, 0, 3):
            for k in range(-3, 4):
                b.block(c + i, 24 + i * 0.35 - 0.6, s + k, 'stripped_oak_log[axis=z]', 'luft')
    b.quader(c + 2, 25, s + 1, c + 3, 30, s + 2, Mix(('cobblestone', 60), ('bricks', 40)))
    # Entwurzelte Baeume
    for w, d, y, kipp in ((150, 32, 9, 1), (300, 30, 13, -1), (15, 33, 31, 1), (255, 33, 38, -1)):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        p, v = np.array([c * d, y, s * d]), np.array([-s * kipp, 0.55, c * kipp])
        b.ellipse(p, 1.9, Mix(('dirt', 60), ('rooted_dirt', 40)), rauh=0.3, saat=w)
        b.ast([p, p + v * 7], [0.8, 0.5], 'spruce_wood')
        for k, g in ((3.6, 2.7), (5.4, 2.2), (7.2, 1.6), (8.6, 0.9)):
            b.ellipse(p + v * k, (g, g * 0.8, g), 'spruce_leaves[persistent=true,distance=1]', 'luft', rauh=0.2, saat=w + int(k))
    # Felsbrocken und Zaunstuecke
    for _ in range(34):
        w, d, y = r.uniform(0, 360), r.uniform(26.5, 35), r.uniform(-10, 52)
        c, s = math.cos(math.radians(w)) * d, math.sin(math.radians(w)) * d
        g = r.uniform(0.7, 2.1)
        if any(b.da(runde(c) + i, runde(y) + j, runde(s) + k) != 'air' for i in (-3, 0, 3) for j in (-3, 0, 3) for k in (-3, 0, 3)):
            continue
        b.ellipse((c, y, s), (g, g * 0.75, g), [Mix(('stone', 50), ('andesite', 30), ('cobblestone', 20)), Mix(('dirt', 60), ('coarse_dirt', 40)), WOLKE][int(r.integers(0, 3))], rauh=0.3, saat=int(w))


def schacht(b, u, v):
    """Zellen der Windstroemung von Insel u nach v (wie SturmaugeArena.setzen), mit Platz fuer den Spieler."""
    d = np.array([v[0] - u[0], v[2] - u[2]], float)
    d /= np.linalg.norm(d)
    fx, fz = u[0] + d[0] * (u[3] + 1.5), u[2] + d[1] * (u[3] + 1.5)
    return np.hypot(b.X - fx, b.Z - fz) <= 2.2, u[1], v[1] + 6


def baue():
    b = Bau('sturmauge', 51, -22, 58, saat=31)
    ins = inseln()
    sturmwand(b)
    leuchtturm(b)
    treibgut(b)
    b.leeren(b.D <= 25.5, b.unten + 3, b.oben)
    for i in ins:
        insel(b, *i)
    truemmer(b, ins)
    for u, v in zip(ins, ins[1:]):
        m, y0, y1 = schacht(b, u, v)
        k = m & (np.hypot(b.X - u[0], b.Z - u[2]) > u[3] + 0.4)
        b.leeren(k, y0, y1)
    # Begehbar ist auf Hoehe einer Insel nur die runde Flaeche selbst, daraus liest der Mod den Radius
    for x, y, z, r, _ in ins:
        d = np.hypot(b.X - x, b.Z - z)
        i = y - b.unten
        b.a[:, i, :][(d > r + 0.4) & (d <= r + 3) & (b.a[:, i + 1, :] == 0)] = 0
    b.gong(-6)
    return b


def pruefe(b):
    f, ins = [], inseln()
    if sorted(b.zaehle(MARKER)) != sorted((x, y, z) for x, y, z, _, _ in ins):
        f.append('Inselmarker falsch: %s' % b.zaehle(MARKER))
    for x, y, z, r, _ in ins:
        # Radius wie SturmaugeArena.inselRadius
        offen, gesehen, weit = [(x, z)], {(x, z)}, 0
        while offen:
            cx, cz = offen.pop()
            weit = max(weit, math.hypot(cx - x, cz - z))
            for n in ((cx + 1, cz), (cx - 1, cz), (cx, cz + 1), (cx, cz - 1)):
                if n not in gesehen and math.hypot(n[0] - x, n[1] - z) <= 12 and b.da(n[0], y, n[1]) != 'air' and b.da(n[0], y + 1, n[1]) == 'air':
                    gesehen.add(n)
                    offen.append(n)
        if runde(weit) != r:
            f.append('Insel auf Hoehe %d hat Radius %.1f statt %d' % (y, weit, r))
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                if dx * dx + dz * dz <= 6.3:
                    if b.da(x + dx, y, z + dz) == 'air':
                        f.append('Loch in Insel %d' % y)
                    for h in (1, 2, 3):
                        if b.da(x + dx, y + h, z + dz).split('[')[0] not in FLACH | {'air'}:
                            f.append('%s steht im Weg auf Insel %d' % (b.da(x + dx, y + h, z + dz), y))
    for u, v in zip(ins, ins[1:]):
        m, y0, y1 = schacht(b, u, v)
        k = m & (np.hypot(b.X - u[0], b.Z - u[2]) > u[3] + 0.4) & (np.hypot(b.X - v[0], b.Z - v[2]) > v[3] + 0.4)
        zu = b.a[:, y0 - b.unten:y1 - b.unten + 1, :][np.repeat(k[:, None, :], y1 - y0 + 1, axis=1)]
        if (zu != 0).any():
            f.append('Windstroemung %d nach %d verbaut' % (u[1], v[1]))
        d = math.hypot(v[0] - u[0], v[2] - u[2]) - (u[3] + 1.5)
        if d < v[3] + 0.4 + 1.6 + 0.3:
            f.append('Windstroemung %d endet unter der Insel (%.1f)' % (u[1], d))
    if b.zaehle('lightning_rod'):
        f.append('Blitzableiter in der Kulisse')
    if len(b.zaehle('bell')) != 1:
        f.append('mehr als eine Glocke')
    return f


ANSICHTEN = [('eingang', 0, 0, 2, 0, -14), ('zurueck', 0, 0, 5, 180, -10), ('insel2', -16, 10, -2, -75, 8), ('oben', 0, 47, -18, 0, 58), ('insel4', 3, 20, -18, 8, 14), ('hoch', 0, 0, 0, 90, -45)]
