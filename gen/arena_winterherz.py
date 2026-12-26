"""Der Gletscherdom des Winterherzens: eine Kreuzkirche, die der Gletscher aufgerissen hat.

Grundriss: Langhaus im Norden, Querhaus in der Mitte, Chor im Sueden, zusammen 72 Bloecke lang und im Querhaus 67 breit.
Ebenen (Standhoehe): Hoehlen, Herzkammer und Krypta (-6), Schiff (1), Chor (3), Emporen, Lettner und Steg im Ostarm (7),
Orgelempore, Laufgang, Turmstube und Radleuchter (12).
Wege: Der Gletscher bricht durch den Westarm und ist die grosse Rampe von der Vierung (1) ueber beide Emporen (7) bis zur Hoehe
des Leuchters (12). Im Ostarm fuehren Schutthang und Treppe zur Turmstube, im Norden Treppen zur Orgel, im Chor eine Treppe zur
Empore, dazu Eisgeysire. Unten haengen Hoehle, Spalte, Herzkammer und Krypta zusammen.
In Phase 2 bricht der Boden ueber Hoehle und Herzkammer ein (Kaesten boden), in Phase 3 bersten die Fenster (fenster) und der
Leuchter stuerzt (leuchter).
Blickachse vom Tor (Norden): Pfeilerreihen, Spalte, Leuchter, Lettner, dahinter die Rosette im Chor.
Keine weiteren Waermequellen verbauen (Tag kataklysmen:waermequelle), sonst waere dort ein Gratis-Waermebecken.
"""
from arenabau import *

STIMMUNG = (0x0A1738, 0x26508C, 0xBCDDEB, 0xCFE4FF, 0.80, 150)
MAUER = Mix(('deepslate_bricks', 42), ('deepslate_tiles', 24), ('cracked_deepslate_bricks', 12), ('tuff_bricks', 17), ('packed_ice', 5), skala=5)
PFEILER = Mix(('polished_deepslate', 55), ('deepslate_bricks', 45), skala=3)
HELL = Mix(('calcite', 60), ('polished_diorite', 40), skala=2.5)
DUNKEL = Mix(('deepslate_tiles', 62), ('polished_deepslate', 38), skala=4)
QUADERWERK = Mix(('tuff_bricks', 60), ('polished_tuff', 40), skala=3)
EIS = Mix(('blue_ice', 32), ('packed_ice', 50), ('snow_block', 12), ('light_blue_stained_glass', 6), skala=4)
TIEFEIS = Verlauf(-10, 1, 'blue_ice', 'blue_ice', 'packed_ice', 'packed_ice', 'packed_ice', 'snow_block', streu=0.35)
ZAPFEN = Mix(('packed_ice', 60), ('blue_ice', 40), skala=3)
SCHUTT = Mix(('deepslate_bricks', 26), ('tuff_bricks', 24), ('cobbled_deepslate', 18), ('snow_block', 22), ('packed_ice', 10), skala=2.5)
FELS = Mix(('snow_block', 52), ('stone', 16), ('andesite', 12), ('tuff', 6), ('packed_ice', 14), skala=9, fein=0.10)
LICHT = 'sea_lantern'

INNEN, EMPORE = 19, 12                      # halbe Breite innen, Innenkante der Emporen
NORD, SUED = -36, 37                        # Innenseiten der Stirnwaende (erste Lage Mauer)
QUER, QN, QS = 33, -3, 11                   # Querhaus: halbe Laenge, erste und letzte Reihe innen
MITTE = 4                                   # z der Vierung
PFEILER_Z = [-29, -23, -17, -11, 19, 25, 31]
BUCHTEN = [-32, -26, -20, -14, -8, 16, 22, 28, 34]
GEWOELBE = 23                               # Hoehe, in der die Rippen ansetzen
BECKEN = [(-7, 1, -30), (8, 1, -22), (-7, -6, -27), (0, -6, 29), (-16, 7, -14), (15, 7, 22), (9, 1, 8), (6, 3, 30), (29, 12, 8), (-7, 7, 13)]
SAEULEN = [(8, -6, -12), (28, 1, 5), (-16, 7, 23), (9, 12, -31)]
GEYSIRE = [(-9, 1, -25), (9, 1, -26), (-1, -6, -25), (15, -6, -9), (0, -6, 4), (15, 7, -14), (5, 7, 13), (-11, 1, 22)]
NUTZLOS = [(-1, -25), (0, 4)]               # wirft erst, wenn in Phase 2 der Boden darueber fehlt
EINBRUCH = [(-5, -1, -28, 3, 0, -22), (-4, -1, 1, 4, 0, 7)]          # Boden ueber der Hoehle und ueber der Herzkammer


def grundriss(X, Z, rand=0):
    """Das Kreuz: Langhaus mit Chor, quer dazu das Querhaus; rand = so viele Bloecke darum herum mit."""
    ax = np.abs(X)
    return (ax <= INNEN + rand) & (Z > NORD - rand) & (Z < SUED + rand) | (ax <= QUER + rand) & (Z >= QN - rand) & (Z <= QS + rand)


def bucht(Z):
    """Abstand zur Mitte der Bucht (Felder zwischen zwei Pfeilern, 6 lang), -3 bis 3."""
    return (Z + 17) % 6 - 3


def spitz(s, w, y0, hoch):
    """Oberkante eines Spitzbogens der halben Breite w, der bei y0 beginnt und hoch aufragt."""
    return y0 + hoch * np.sqrt(np.clip(1 - (np.abs(s) / (w + 0.5)) ** 1.6, 0, 1))


def spalte(X, Z):
    """Abstand von der Mitte der Gletscherspalte: Sie laeuft schraeg durch das Langhaus."""
    return (Z + 15 - 0.35 * X) / 1.06 + (rausch(X, 0, Z, 5, 12) - 0.5) * 1.5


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
    for i in range(h - 1):
        r = 0.6 if i == 0 else 1.0 if i < 3 else (2.3 if i % 2 else 1.4) if i < 7 else (3.1 if i % 2 else 2.0)
        b.schicht(y + h - i, np.hypot(b.X - x, b.Z - z) <= r, 'spruce_leaves[persistent=true,distance=1]', 'luft')
    b.block(x, y + h + 1, z, 'spruce_leaves[persistent=true,distance=1]', 'luft')


# ---------------------------------------------------------------------------------------------- Boden und Unterwelt

def boden(b):
    X, Z = b.X, b.Z
    ax = np.abs(X)
    b.schicht(-1, grundriss(X, Z, 3), 'deepslate')
    b.schicht(0, grundriss(X, Z, 3), MAUER)
    platz = grundriss(X, Z)
    karo = ((np.floor_divide(X + 60, 2) + np.floor_divide(Z + 60, 2)) % 2) == 0
    b.schicht(0, platz & karo, DUNKEL)
    b.schicht(0, platz & ~karo, Mix(('polished_andesite', 56), ('stone_bricks', 28), ('andesite', 16), skala=4))
    b.schicht(0, platz & (ax == EMPORE) & ((Z < QN) | (Z > QS)), 'polished_tuff')
    # Vierung: ein Rautenmosaik, darin die Strahlen des Kreuzes
    vier = (ax <= 11) & (Z >= QN) & (Z <= QS)
    raute = ax + np.abs(Z - MITTE)
    b.schicht(0, vier & (raute <= 14), Mix(('blue_concrete', 60), ('blue_terracotta', 40), skala=2.5))
    b.schicht(0, vier & (raute % 4 == 2) & (raute <= 14), HELL)
    b.schicht(0, vier & (raute % 4 == 0) & (raute <= 12), 'light_blue_concrete')
    b.schicht(0, vier & ((X == 0) | (Z == MITTE)) & (raute <= 14), 'polished_diorite')
    # Laeufer vom Tor zur Vierung
    lauf = (ax <= 2) & (Z > NORD) & (Z < QN)
    b.schicht(0, lauf, 'blue_wool')
    b.schicht(0, lauf & (ax == 2), 'yellow_terracotta')
    b.schicht(0, lauf & (ax == 0) & (Z % 4 == 0), 'light_blue_wool')
    # Eis und Schnee, wo es hereinschneit
    offen = platz & (ax < EMPORE) & (Z > -26) & (Z < QS) | platz & (X < -8) & (Z >= QN) & (Z <= QS)
    b.schicht(0, offen & (rausch2(X, 0, Z, 6, 21) > 0.72), 'packed_ice')
    b.schicht(0, offen & (rausch2(X, 0, Z, 5, 22) > 0.70), 'snow_block')
    # Chor (+2) mit Stufen, ringsum bleibt der Umgang auf Bodenhoehe
    chor = (ax <= 9) & (Z >= 15) & (Z < SUED)
    b.schicht(1, chor, QUADERWERK)
    b.schicht(1, chor & (Z == 15), HELL)
    oben = chor & (Z >= 16)
    b.schicht(2, oben, DUNKEL)
    b.schicht(2, oben & karo & (ax <= 7) & (Z >= 18), 'polished_andesite')
    b.schicht(2, oben & ((Z == 16) | (ax == 9)), HELL)
    b.schicht(2, oben & (ax <= 1) & (Z >= 17), 'blue_wool')
    for v in (-1, 1):                                       # Stufen vom Chor in den Umgang
        for z in (20, 29):
            b.quader(10 * v, 1, z, 10 * v, 1, z + 1, QUADERWERK)


def grotte(b):
    """Unterwelt: Hoehle unter dem Tor, Gletscherspalte quer durch das Langhaus, Herzkammer unter der Vierung, Krypta unter dem Chor."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    s = spalte(X, Z)
    halle = (ax <= INNEN) & (Z > NORD) & (Z < SUED)
    frei = b.leer3()
    b.raum3(frei, -6, 3, lambda y: halle & (np.abs(s) < 3.0 + 0.12 * (y + 6) + 0.7 * (rausch(X, y * 1.2, Z, 3, 13) - 0.5)))
    b.raum3(frei, -6, 3, lambda y: halle & (np.hypot(X + 7, Z + 17.5) < 4.1))     # hier taucht das Herz auf
    oval = lambda y, x, z, rx, rz: ((X - x) / rx) ** 2 + ((Z - z) / rz) ** 2 < 1.0 - 0.07 * (y + 6) + 0.25 * (rausch(X, y, Z, 3, 14) - 0.5)
    b.raum3(frei, -6, -2, lambda y: halle & (Z > NORD + 1) & oval(y, -1, -26, 13, 8))
    b.raum3(frei, -6, -2, lambda y: oval(y, 0, MITTE, 11.5, 7.8))
    b.raum3(frei, -6, -3, lambda y: (np.abs(X - 4.5) < 2.4 + 0.8 * (rausch(X, y, Z, 3, 17) - 0.5)) & (Z >= -14) & (Z <= 0))   # Stollen Spalte - Herzkammer
    gang = (ax <= 1) & (Z >= 10) & (Z <= 19)
    b.raum3(frei, -6, -3, lambda y: gang & ((y < -3) | (X == 0)))
    krypta = (ax <= 9) & (Z >= 19) & (Z <= 32)
    gurt = (Z - 19) % 4 == 0                                # Gurtboegen der Decke
    b.raum3(frei, -6, -3, lambda y: krypta & ((y < -3) | ~gurt & (ax != 5)))
    tuer = (X >= -16) & (X <= -10) & (Z >= 23) & (Z <= 25)
    b.raum3(frei, -6, -4, lambda y: tuer)
    treppe = (X >= -16) & (X <= -14)
    for i in range(7):                                      # Treppe von der Krypta in den Chorumgang
        b.raum3(frei, -6 + i, min(3, -2 + i), lambda y: treppe & (Z == 22 - i))
    b.hohl(frei, TIEFEIS, 2, -1)
    # Boden: gefrorener See mit Licht darunter
    unten = frei[:, -6 - b.unten, :]
    b.schicht(-7, unten, Mix(('packed_ice', 46), ('blue_ice', 34), ('snow_block', 20), skala=4))
    k = unten & (rausch2(X, 0, Z, 4, 15) > 0.66)
    b.schicht(-7, k, 'light_blue_stained_glass')
    b.schicht(-8, k, LICHT)
    b.schicht(-1, frei[:, -2 - b.unten, :] & (ax < 12) & (Z < 12), TIEFEIS, 'fest')          # die Decke der Hoehlen ist Eis, kein Fels
    # leuchtende Adern in den Waenden: Glas, dahinter Licht. In der Herzkammer sind sie dichter und rosa wie der Kern
    x, y, z = np.nonzero(b.a != 0)
    wx, wy, wz = x - b.r, y + b.unten, z - b.r
    unter = (wy >= -6) & (wy <= -2) & (np.abs(wx) <= INNEN + 1)
    ader = unter & (np.abs(rausch(wx, wy * 1.6, wz, 5, 16) - 0.5) < 0.035) & (wz < 12)
    b.fuell(wx[ader], wy[ader], wz[ader], Mix(('light_blue_stained_glass', 60), (LICHT, 40), skala=1.5), 'fest')
    herz = unter & (np.abs(rausch(wx, wy * 1.6, wz, 4, 18) - 0.5) < 0.05) & (np.hypot(wx, wz - MITTE) < 14)
    b.fuell(wx[herz], wy[herz], wz[herz], Mix(('magenta_stained_glass', 45), ('pink_stained_glass', 25), ('pearlescent_froglight[axis=y]', 30), skala=1.5), 'fest')
    # Krypta: gemauert, mit Pfeilern, Saergen und einem Schrein aus Eis
    haut = (ax <= 11) & (Z >= 17) & (Z <= 34) | (X >= -18) & (X <= -9) & (Z >= 14) & (Z <= 27)
    b.raum(-6, -2, lambda y: haut, MAUER, 'fest')
    b.schicht(-7, haut & unten, Mix(('deepslate_tiles', 60), ('cracked_deepslate_tiles', 40), skala=3))
    b.schicht(-7, krypta & (ax <= 1), 'polished_diorite')
    for z in (21, 25, 30):
        for x in (-5, 5):
            b.quader(x, -6, z, x + (1 if x < 0 else -1), -3, z + 1, PFEILER)
            b.quader(x, -4, z, x + (1 if x < 0 else -1), -4, z + 1, HELL)
    for z in (22, 28):
        for v in (-1, 1):
            b.quader(8 * v, -6, z, 9 * v, -6, z + 2, 'smooth_quartz')
            b.quader(8 * v, -5, z, 9 * v, -5, z + 2, 'polished_deepslate')
    for z in (20, 24, 28, 32):
        for x in (-7, 0, 7):
            if b.da(x, -3, z) == 'air' and b.da(x, -2, z) != 'air':
                b.block(x, -3, z, 'soul_lantern[hanging=true]')
    for i in range(7):
        b.quader(-16, -7 + i, 22 - i, -14, -7 + i, 22 - i, HELL if i % 2 else 'polished_deepslate')
    # Eistreppen: im Osten auf die Nordseite, im Westen auf die Suedseite der Spalte
    tritt = Mix(('packed_ice', 70), ('snow_block', 30), skala=2)
    for i in range(7):
        for x, seite in ((11 + i, -3), (-10 - i, 1)):
            z0 = int(math.floor(-15 + 0.35 * x)) + seite
            b.quader(x, -7, z0, x, -6 + i, z0 + 2, tritt)
    # Eisbloecke: Deckung und Tritte
    for x, z, h in ((-3, -14, -4), (-4, -13, -2), (1, -17, -5), (6, -16, -4), (-9, -28, -4), (6, -29, -5), (7, -24, -3), (-8, 6, -5), (7, 1, -4), (-5, 0, -5)):
        b.quader(x, -7, z, x + 1, h, z + 1, ZAPFEN, 'luft')
    # Zapfen an den Decken
    r = b.zufall
    for _ in range(90):
        x, z = int(r.integers(-13, 13)), int(r.integers(-33, 12))
        if b.da(x, -2, z) == 'air' and b.da(x, -1, z) != 'air' and all(math.hypot(x - q[0], z - q[2]) > 2.5 for q in GEYSIRE):
            b.block(x, -2, z, 'packed_ice')


def bruecken(b):
    """Wege ueber die Spalte: gebrochene Steinbruecke, eine umgestuerzte Saeule im Osten, eine Eisbruecke an der Westwand."""
    X, Z = b.X, b.Z
    b.quader(-3, 0, -21, 3, 0, -9, QUADERWERK, 'luft')
    b.quader(-3, -1, -20, 3, -1, -10, 'polished_deepslate', 'luft')
    for z0, z1 in ((-20, -19), (-11, -10)):
        b.quader(-3, -2, z0, 3, -2, z1, MAUER, 'luft')
    b.quader(-3, -2, -16, 3, 0, -15, 'air')
    for x, z in ((-3, -17), (1, -17), (2, -17), (-2, -14), (-1, -14), (3, -14)):
        b.quader(x, -1, z, x, 0, z, 'air')
    b.quader(-1, 0, -21, 1, 0, -18, 'blue_wool', 'fest')
    b.quader(-1, 0, -13, 1, 0, -9, 'blue_wool', 'fest')
    b.ast([(9.4, 0.6, -18), (7.4, 0.9, -6.5)], [0.95, 0.95], PFEILER)
    b.quader(6, 0, -7, 8, 1, -5, HELL, 'luft')
    b.raum(-2, 0, lambda y: (X >= -19) & (X <= -18 + (y == 0)) & (Z >= -27) & (Z <= -17), ZAPFEN, 'luft')


# ---------------------------------------------------------------------------------------------- Bau

FARBEN = [('blue_stained_glass', 'cyan_stained_glass', 'magenta_stained_glass', 'yellow_stained_glass'),
          ('blue_stained_glass', 'light_blue_stained_glass', 'purple_stained_glass', 'pink_stained_glass')]


def oeffnung(b, ort, c, nr, unten=9, hoch=15.5, weit=2):
    """Ein Glasfenster (innen Nische, Glas, dahinter Licht) und darunter eine Nische mit Eis. ort(t, tiefe) liefert x, z."""
    for t in range(-weit, weit + 1):
        o = int(math.floor(spitz(t, weit, hoch, 5.0)))
        x, z = ort(c + t, 0)
        b.quader(x, unten, z, x, o, z, 'air')
        x, z = ort(c + t, 2)
        b.quader(x, unten, z, x, o, z, LICHT)
        x, z = ort(c + t, 1)
        for y in range(unten, o + 1):                       # Rauten: blauer Grund, helle Ringe, ein warmer Fleck in der Mitte
            r = int(abs(t) + abs((y - 13.5) % 5 - 2.5))
            b.block(x, y, z, FARBEN[nr % 2][{0: 3, 1: 2, 2: 1}.get(r, 0)])
    k = [ort(c - weit, 1), ort(c + weit, 2)]
    b.kaesten.setdefault('fenster', []).append((min(k[0][0], k[1][0]), unten, min(k[0][1], k[1][1]), max(k[0][0], k[1][0]), int(hoch + 5), max(k[0][1], k[1][1])))
    if unten > 9:
        return
    for t in (-1, 0, 1):
        for tief, mat in ((0, 'air'), (1, 'light_blue_stained_glass'), (2, LICHT)):
            x, z = ort(c + t, tief)
            b.quader(x, 2, z, x, 4 if t == 0 else 3, z, mat)


def mauern(b):
    """Drei Bloecke starke Mauern um das Kreuz, unten Nischen mit Licht, oben hohe Glasfenster."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    rund = grundriss(X, Z, 3) & ~grundriss(X, Z)
    # Im Westarm hat der Gletscher die Stirnwand weggedrueckt, die Mauern daneben sind abgebrochen
    bruch = np.where(X < -18, weich(9.5 - np.abs(Z - MITTE), 0, 4) * weich(-X, 26, 34), 0)
    hoch = 27.5 + 5 * (rausch(X, 0, Z, 5, 31) - 0.5) - bruch * 26 - 9 * weich(-X, 20, 30) * (np.abs(Z - MITTE) < 12)
    b.raum(1, 32, lambda y: rund & (y <= hoch), MAUER)
    aussen = lambda v: (lambda t, d: ((INNEN + 1 + d) * v, t))
    stirn = lambda v: (lambda t, d: ((QUER + 1 + d) * v, t))
    laengs = lambda z, r: (lambda t, d: (t, z + d * r))
    nr = 0
    for v in (-1, 1):
        for c in BUCHTEN:
            if c != -8 and c != 16 or v > 0:                # neben dem Westarm sind die Mauern zu niedrig fuer Fenster
                oeffnung(b, aussen(v), c, nr)
                nr += 1
    for z, r in ((QN - 1, -1), (QS + 1, 1)):                # Seitenwaende des Ostarms
        oeffnung(b, laengs(z, r), 23, nr, unten=14)
        oeffnung(b, laengs(z, r), 30, nr + 1, unten=14)
        nr += 2
    for c, u in ((-1, 14), (4, 14), (9, 14)):               # Stirnwand des Ostarms
        oeffnung(b, stirn(1), c, nr, unten=u, hoch=20 if c == 4 else 17, weit=1 if c != 4 else 2)
        nr += 1
    # Wandpfeiler und Gesims
    lang = (ax == INNEN) & ((Z < QN - 1) & (Z > NORD) | (Z > QS + 1) & (Z < SUED))
    b.raum(1, 22, lambda y: lang & (np.abs(bucht(Z)) >= 2.5) & (y <= hoch), PFEILER)
    b.raum(8, 8, lambda y: (ax == INNEN + 1) & (y <= hoch) & rund & ((Z < QN) | (Z > QS)), HELL, 'fest')
    return hoch


def emporen(b):
    """Pfeiler, Bogengaenge, Emporen und die Dienste, die das zerbrochene Gewoelbe tragen."""
    X, Z = b.X, b.Z
    ax, s = np.abs(X), bucht(Z)
    unten = (ax >= EMPORE) & (ax <= INNEN) & ((Z > NORD) & (Z < QN) | (Z > QS) & (Z < SUED))
    b.schicht(6, unten, QUADERWERK)
    b.schicht(6, unten & (ax == EMPORE), HELL)
    b.schicht(6, unten & ((ax == 15) | (ax == 16)) & (np.abs(s) < 2), DUNKEL)
    b.schicht(5, unten & (ax >= 14) & (np.abs(s) >= 2.5), PFEILER)          # Gurtbogen
    for v, k in ((-1, 'west'), (1, 'east')):                                # Bogen zwischen den Pfeilern
        for c in BUCHTEN:
            for i in (-2, 2):
                b.block(EMPORE * v, 5, c + i, 'polished_deepslate')
                b.block(EMPORE * v, 4, c + i, 'polished_deepslate_stairs[half=top,facing=%s]' % ('north' if i < 0 else 'south'))
            for i in (-1, 0, 1):
                b.block(EMPORE * v, 5, c + i, 'polished_deepslate_stairs[half=top,facing=%s]' % k if i else 'polished_deepslate')

    def pfeiler(x0, x1, z0, z1):
        """Schaft vom tiefsten freien Block bis unter die Empore, mit Sockel und hellem Kapitell."""
        b.quader(x0, -7, z0, x1, 5, z1, PFEILER, 'luft')
        if all(b.da(x, 0, z) != 'air' for x in (x0 - 1, x1 + 1) for z in (z0 - 1, z1 + 1)):
            b.quader(x0 - 1, 1, z0, x1 + 1, 1, z1, QUADERWERK, 'luft')
            b.quader(x0, 1, z0 - 1, x1, 1, z1 + 1, QUADERWERK, 'luft')
        b.quader(x0, 4, z0, x1, 4, z1, HELL)
    for z in PFEILER_Z:
        pfeiler(12, 13, z, z + 1)
        pfeiler(-13, -12, z, z + 1)
    # Die vier starken Pfeiler der Vierung reichen bis zum Gewoelbe
    for v in (-1, 1):
        for z in (-6, 12):
            x0, x1 = (12, 14) if v > 0 else (-14, -12)
            b.quader(x0, -7, z, x1, 5, z + 2, PFEILER, 'luft')
            h = 24 if (v, z) != (-1, -6) else 17                            # einer ist abgebrochen
            b.quader(x0, 1, z, x1, h, z + 2, PFEILER)
            for y in (4, 10, 21):
                if y < h:
                    b.quader(x0, y, z, x1, y, z + 2, HELL)
    # Dienste bis zum Gewoelbe, manche sind abgebrochen
    oben = {(-29, -1): 24, (-29, 1): 24, (-23, -1): 24, (-23, 1): 15, (-17, -1): 13, (-17, 1): 24, (-11, -1): 10, (-11, 1): 24,
            (19, -1): 24, (19, 1): 24, (25, -1): 24, (25, 1): 24, (31, -1): 24, (31, 1): 24}
    for (z, v), h in oben.items():
        b.quader(EMPORE * v, 7, z, EMPORE * v, h, z, 'polished_deepslate')
        b.block(EMPORE * v, 7, z, HELL)
        if h == 24:
            b.quader(EMPORE * v - 1, 21, z - 1, EMPORE * v + 1, 21, z + 1, HELL, 'luft')
            b.ast([(EMPORE * v, 19, z), (16 * v, 22.4, z), (20 * v, 23, z)], [0.5, 0.5, 0.5], PFEILER, 'luft')
    for v in (-1, 1):                                       # Bruestung nur neben den Pfeilern, dazwischen offen
        for z in PFEILER_Z:
            for d in (-1, 1, 2):
                if -27 <= z + d < SUED:
                    b.block(EMPORE * v, 7, z + d, 'polished_tuff_wall', 'luft')
    # Treppe aus dem Chorumgang auf die Ostempore
    b.quader(17, 6, 30, INNEN, 6, 35, 'air')
    b.quader(17, 5, 30, INNEN, 5, 35, 'air')
    for i in range(6):
        b.quader(17, 1, 35 - i, INNEN, 1 + i, 35 - i, QUADERWERK)
        b.quader(17, 1 + i, 35 - i, INNEN, 1 + i, 35 - i, HELL)
    b.quader(16, 7, 31, 16, 7, 36, 'polished_tuff_wall')


def gewoelbe(b):
    """Rippen ueber Schiff und Vierung. Ueber Chor und Orgel ist das Dach noch da, dazwischen steht der Himmel offen."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    r = b.zufall
    bogen = lambda x: GEWOELBE + 13 * (1 - (np.abs(x) / 12.0) ** 1.9)

    def rippe(p, dick=0.95):
        q = b.ast(p, [dick] * (len(p) - 1) + [0.6], PFEILER)
        for x, y, z in q[4::5]:
            if r.random() < 0.7:
                l = int(r.integers(2, 7))
                for j in range(1, l + 1):
                    b.block(x, y - 0.8 - j, z, 'packed_ice' if j < l else 'light_blue_stained_glass', 'luft')
    ganz = {-35: (12, 12), -29: (12, 12), -23: (8.5, 0), -17: (0, 6.5), -11: (0, 4.5), -5: (0, 10), 13: (12, 12), 19: (12, 12), 25: (12, 12), 31: (12, 12)}
    for z, (w, o) in ganz.items():
        for v, weit in ((-1, w), (1, o)):
            if weit:
                rippe([(x * v, bogen(x), z) for x in np.linspace(12, 12 - weit, 16)])
        if w == o == 12:
            b.quader(-1, 35, z - 1, 1, 36, z + 1, HELL)
    # Boegen der Vierung nach Osten und Westen, darueber die Reste des Vierungsturms
    for v, weit in ((1, 8.5), (-1, 3.2)):
        rippe([(13 * v, GEWOELBE + 13 * (1 - (abs(t) / 9.0) ** 1.9), MITTE + t) for t in np.linspace(9, 9 - weit, 12)])
        if v > 0:
            rippe([(13 * v, GEWOELBE + 13 * (1 - (abs(t) / 9.0) ** 1.9), MITTE + t) for t in np.linspace(-9, -9 + 6, 10)])
    dach = (ax <= 12) & ((Z >= 15.5 + 2 * rausch(X, 0, Z, 3, 41)) & (Z <= SUED + 1) | (Z <= -28 - 2 * rausch(X, 0, Z, 3, 42)) & (Z >= NORD - 1))
    h = np.floor(bogen(X) + 1.2)
    b.raum(GEWOELBE, 40, lambda y: dach & (y >= h) & (y <= h + 1 + (ax > 8)), DUNKEL)
    seit = (ax > 12) & (ax <= INNEN + 1) & ((Z >= 16) & (Z <= SUED) | (Z <= -28) & (Z >= NORD))         # Seitendaecher in denselben Jochen
    b.raum(GEWOELBE - 1, 27, lambda y: seit & (y == 26 - np.floor((ax - 12) / 3)), DUNKEL)
    # Dach des Ostarms: noch zur Haelfte da
    ost = (X >= 21 + 3 * rausch(X, 0, Z, 3, 43)) & (X <= QUER + 1) & (Z >= QN - 1) & (Z <= QS + 1)
    first = np.floor(33 - np.abs(Z - MITTE) * 0.85)
    b.raum(24, 34, lambda y: ost & (y >= first) & (y <= first + 1), DUNKEL)


def lettner(b):
    """Steinerne Schranke vor dem Chor (+6): verbindet beide Emporen, in der Mitte ragt eine Kanzel in die Vierung."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    lauf = (ax <= 11) & (Z >= 12) & (Z <= 14)
    kanzel = (ax <= 3) & (Z >= 10) & (Z <= 14)
    b.schicht(6, lauf | kanzel, QUADERWERK)
    b.schicht(6, (lauf & ((Z == 12) | (Z == 14))) & (ax > 3), HELL)
    b.schicht(6, kanzel & (Z == 10), HELL)
    b.schicht(5, lauf & (ax >= 4), PFEILER)
    b.schicht(5, kanzel & (Z >= 11), PFEILER)
    b.schicht(5, lauf & (ax >= 4) & (Z == 13), DUNKEL)
    for v in (-1, 1):                                       # drei Durchgaenge: Mitte breit, seitlich schmal
        for x in (4, 8):
            b.quader(x * v, 1, 12, x * v, 5, 14, PFEILER)
            b.quader(x * v, 4, 12, x * v, 4, 14, HELL)
        for z in (12, 14):
            b.block(3 * v, 5, z, 'polished_deepslate_stairs[half=top,facing=%s]' % ('east' if v > 0 else 'west'))
        for x in (6, 9, 10):
            b.block(x * v, 7, 12 if x != 6 else 14, 'polished_tuff_wall')
    for x in (-3, 3):                                       # Zinnen aus Eis an der Kanzel
        b.quader(x, 7, 10, x, 8, 10, 'packed_ice')
        b.block(x, 9, 10, 'light_blue_stained_glass')


def ostarm(b):
    """Ostarm: ein Steg (+6) verbindet die Emporen, ein Schutthang fuehrt hinauf, eine Treppe weiter in die Turmstube (+11) mit der Glocke."""
    X, Z = b.X, b.Z
    arm = (Z >= QN) & (Z <= QS)
    steg = (X >= 16) & (X <= INNEN) & arm
    b.schicht(6, steg, QUADERWERK)
    b.schicht(6, steg & ((X == 16) | (X == INNEN)), HELL)
    b.schicht(5, steg & (X >= 17) & (X <= 18), PFEILER)
    b.quader(16, 5, 6, INNEN, 6, 7, 'air')                  # in der Mitte gebrochen
    b.block(16, 6, 7, HELL)
    for z in (2, 10):
        b.quader(17, 1, z, 18, 5, z, PFEILER)
        b.quader(17, 4, z, 18, 4, z, HELL)
    # Schutthang an der Nordwand
    H = 1.2 + (32.4 - X) * 0.53 + 0.9 * (rausch(X, 0, Z, 2.5, 52) - 0.5) - np.maximum(Z, 0) * 1.6
    m = (X >= 20) & (X <= 32) & (Z >= QN) & (Z <= 1) & (H >= 1)
    H = np.minimum(np.floor(H), 7)
    b.raum(1, 7, lambda y: m & (y <= H), SCHUTT)
    # Turmstube und der Gang zu ihr
    stube = (X >= 24) & (X <= QUER) & arm | (X >= 18) & (X <= QUER) & (Z >= QN) & (Z <= QN + 1)
    b.schicht(11, stube, QUADERWERK)
    b.schicht(11, stube & ((X == 24) & (Z > QN + 1) | (X < 24) & (Z == QN + 1)), HELL)
    b.schicht(11, stube & (X >= 26) & (X <= 32) & (Z >= 1) & (Z <= 7) & ((X + Z) % 2 == 0), DUNKEL)
    b.schicht(10, stube & (X >= 24) & ((X == 24) | (Z % 5 == 4)), PFEILER)
    for z in (-3, 11):
        b.quader(25, 1, z, 25, 10, z, PFEILER, 'luft')
    # Treppe an der Suedwand: vom Steg (7) in die Stube (12)
    for i in range(4):
        b.quader(20 + i, 6 + i, 9, 20 + i, 7 + i, QS, QUADERWERK)
        b.quader(20 + i, 7 + i, 9, 20 + i, 7 + i, QS, HELL)
    b.quader(22, 1, QS, 22, 8, QS, PFEILER, 'luft')
    # Glocke im Turm
    gx, gy, gz = 29, 19, MITTE
    b.quader(24, 25, gz, QUER, 25, gz, 'dark_oak_log[axis=x]')
    b.quader(gx, 23, gz, gx, 24, gz, 'chain[axis=y]')
    for y, w in ((22, 1), (21, 1), (20, 2), (19, 2), (18, 2), (17, 3)):
        for x in range(-w, w + 1):
            for z in range(-w, w + 1):
                if max(abs(x), abs(z)) == w and abs(x) + abs(z) < 2 * w or y == 22:
                    b.block(gx + x, y, gz + z, 'waxed_weathered_cut_copper' if y in (17, 20) else 'waxed_exposed_copper')
    b.quader(gx, 16, gz, gx, 19, gz, 'polished_blackstone')
    # Taufstein mit gefrorenem Wasser
    b.quader(30, 1, 8, 32, 1, 10, 'polished_diorite')
    b.quader(30, 2, 8, 32, 2, 10, 'calcite')
    b.block(31, 2, 9, 'light_blue_stained_glass')
    b.block(31, 1, 9, LICHT)


def orgel(b):
    """Orgelempore ueber dem Tor (+11), dahinter Pfeifen aus Eis mit goldenen Labien. Der Laufgang fuehrt von hier zur Turmstube."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    empore = (ax <= INNEN) & (Z > NORD) & (Z <= -28)
    b.schicht(11, empore, QUADERWERK)
    b.schicht(11, empore & (Z == -28), HELL)
    b.schicht(10, (ax <= 11) & ((Z == -28) | (Z == -29)), PFEILER)
    for x in (-11, -10, 10, 11):
        b.block(x, 9, -28, 'polished_deepslate')
    for x in range(-16, 17):
        if abs(x) not in (0, 1, 2, 7, 8, 13, 14):
            b.block(x, 12, -28, 'polished_tuff_wall')
    for v in (-1, 1):                                       # Treppen von den Emporen herauf
        for i in range(5):
            b.quader(16 * v, 7, -24 - i, 17 * v, 7 + i, -24 - i, QUADERWERK)
            b.quader(16 * v, 7 + i, -24 - i, 17 * v, 7 + i, -24 - i, HELL)
        b.quader(16 * v, 12, -28, 17 * v, 14, -28, 'air')
    # Laufgang an der Ostwand vor den Fenstern
    gang = (X >= 18) & (X <= INNEN) & (Z > -28) & (Z < QN)
    b.schicht(11, gang, QUADERWERK)
    b.schicht(11, gang & (X == 18), HELL)
    for z in PFEILER_Z[1:4]:
        b.quader(18, 10, z, INNEN, 10, z + 1, PFEILER)
        b.block(INNEN, 9, z, PFEILER)
    b.quader(18, 11, -9, 18, 11, -8, 'air')                 # ein Stueck ist weggebrochen
    # Nordwand mit Tor
    wand = (ax <= INNEN + 3) & (Z >= NORD - 2) & (Z <= NORD)
    b.raum(0, 44, lambda y: wand & (y <= 42 - ax * 0.75), MAUER)
    tor = lambda y: (ax <= 4) & (y >= 1) & (y <= spitz(X, 4, 4, 5))
    b.raum(1, 9, lambda y: tor(y) & (Z >= NORD - 1) & (Z <= NORD), 'air')
    b.raum(1, 9, lambda y: (ax <= 5) & ~tor(y) & (y <= spitz(X, 5, 4.6, 5.6)) & (Z == NORD), HELL)
    b.raum(1, 9, lambda y: tor(y) & (Z == NORD - 2), Mix(('snow_block', 60), ('packed_ice', 40), skala=3))
    b.raum(1, 3, lambda y: tor(y) & (Z == NORD - 1) & (y <= 1.5 + 2 * rausch(X, 0, Z, 2, 43)), 'snow_block')
    for x in (-7, 7):
        b.quader(x, 9, -32, x, 10, -32, 'chain[axis=y]')
        b.block(x, 8, -32, 'lantern[hanging=true]')
        b.block(x * 2, 5, -33, 'soul_lantern[hanging=true]')
    # Pfeifen
    prospekt = [35, 34, 32, 29, 26, 24, 25, 27, 29, 31, 32, 30]
    for x in range(-11, 12):
        h = prospekt[abs(x)]
        b.quader(x, 14, NORD + 1, x, h, NORD + 1, 'packed_ice' if x % 2 else 'light_blue_concrete')
        b.block(x, 15 + abs(x) % 3, NORD + 1, 'black_concrete')
        b.block(x, 16 + abs(x) % 3, NORD + 1, 'gold_block')
        b.block(x, h + 1, NORD + 1, 'light_blue_stained_glass')
    b.quader(-12, 12, NORD + 1, 12, 13, NORD + 1, 'dark_oak_planks')
    b.quader(-3, 12, NORD + 2, 3, 12, NORD + 2, 'dark_oak_planks')
    b.quader(-2, 13, NORD + 2, 2, 13, NORD + 2, 'smooth_quartz_slab[type=bottom]')
    for x in (-12, 12):
        b.quader(x, 12, NORD + 1, x, 33, NORD + 1, 'stripped_dark_oak_log[axis=y]')


def chorwand(b):
    """Suedwand mit der grossen Rosette, davor der Eisthron, in dem das Herz geschlagen hat."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    wand = (ax <= INNEN + 3) & (Z >= SUED) & (Z <= SUED + 2)
    b.raum(0, 45, lambda y: wand & (y <= 44 - ax * 0.75), MAUER)
    x, y = np.meshgrid(np.arange(-13, 14), np.arange(6, 36), indexing='ij')
    x, y = x.ravel(), y.ravel()
    d = np.hypot(x, y - 21)
    w = np.degrees(np.arctan2(y - 21, x)) % 45 - 22.5                # acht Blaetter
    blatt = np.hypot(d * np.cos(np.radians(w)) - 6.4, d * np.sin(np.radians(w)))
    innen, rahmen = d < 10.4, (d >= 10.4) & (d < 12.2)
    z = SUED
    setze = lambda k, tief, mat: b.fuell(x[k], y[k], z + tief, mat)
    setze(innen, 0, 'air')
    setze(innen, 1, 'blue_stained_glass')
    setze(innen, 2, LICHT)
    setze(innen & (blatt < 2.7), 1, 'magenta_stained_glass')
    setze(innen & (blatt < 1.5), 1, 'pink_stained_glass')
    setze(innen & (d < 3.2), 1, 'yellow_stained_glass')
    setze(innen & (d < 1.5), 1, 'white_stained_glass')
    setze(innen & (np.abs(d - 3.9) < 0.6), 1, 'polished_deepslate')
    setze(innen & (d > 4) & (np.abs(np.abs(w) - 22.5) * d < 32), 1, 'polished_deepslate')
    setze(rahmen, 0, HELL)
    setze((d >= 12.2) & (d < 13.1), 0, 'blue_ice')
    for v in (-1, 1):                                       # schlanke Fenster im Umgang, darueber eines auf der Empore
        for m, u, h in ((15, 2, 4), (15, 9, 18)):
            for i in range(-1, 2):
                o = int(h - abs(i) * 1.5)
                b.quader(m * v + i, u, SUED, m * v + i, o, SUED, 'air')
                b.quader(m * v + i, u, SUED + 1, m * v + i, o, SUED + 1, 'cyan_stained_glass' if i else 'yellow_stained_glass')
                b.quader(m * v + i, u, SUED + 2, m * v + i, o, SUED + 2, LICHT)
    # Thron: gesprengtes Eis, hier hing das Herz
    for x0, h, d0 in ((-4, 12, 1.4), (4, 11, 1.3), (-7, 8, 1.1), (7, 8.5, 1.1), (-2, 6, 0.9), (2, 6, 0.9), (-9, 5, 0.8), (9, 5, 0.8)):
        zacke(b, (x0, 2, SUED - 1.5), (x0 * 0.09, 1, 0.05), h, d0)
    b.quader(-3, 3, SUED - 1, 3, 3, SUED - 1, 'blue_ice')
    b.quader(-1, 3, SUED - 2, 1, 3, SUED - 2, 'packed_ice')


def leuchter(b):
    """Der Radleuchter: ein eiserner Rahmen (+11) an Ketten ueber der Vierung, von beiden Armen fuehrt eine gestuerzte Rippe zu ihm."""
    X, Z = b.X, b.Z
    ax, az = np.abs(X), np.abs(Z - MITTE)
    ring = (ax <= 7) & (az <= 6) & ((ax >= 6) | (az >= 5))
    b.schicht(11, ring, Mix(('polished_blackstone_bricks', 70), ('cracked_polished_blackstone_bricks', 30), skala=2))
    b.schicht(11, ring & ((ax == 7) & (Z % 3 == 1) | (az == 6) & (X % 3 == 0)), 'gold_block')
    for x in (-7, 7):
        for z in (MITTE - 5, MITTE, MITTE + 5):
            if z != MITTE:
                b.block(x, 10, z, 'soul_lantern[hanging=true]')
    for x in (-5, 0, 5):
        for z in (MITTE - 6, MITTE + 6):
            b.block(x, 10, z, 'soul_lantern[hanging=true]')
    for z in (MITTE - 5, MITTE + 5):                        # Balken des Vierungsturms, daran die Ketten
        b.quader(-13, 31, z, 13, 32, z, 'dark_oak_log[axis=x]')
        for x in (-6, 6):
            b.quader(x, 12, z, x, 30, z, 'chain[axis=y]')
    # Stege aus gestuerzten Rippen: im Osten zur Turmstube, im Westen bis aufs Eis
    for x0, x1, luecken in ((8, 23, (14, 15)), (-29, -8, (-17, -16))):
        for x in range(x0, x1 + 1):
            if x in luecken:
                continue
            b.quader(x, 11, MITTE - 1, x, 11, MITTE + 1, PFEILER, 'luft')
            if x % 4 == 0:
                b.quader(x, 10, MITTE - 1, x, 10, MITTE + 1, HELL, 'luft')
            elif b.zufall.random() < 0.45:
                b.block(x, 10, MITTE + int(b.zufall.integers(-1, 2)), 'packed_ice', 'luft')
    b.kaesten['leuchter'] = [(-7, 10, MITTE - 6, 7, 11, MITTE + 6)]


def eishoehe(X, Z):
    """Oberkante des Gletschers innen: Im Westarm liegt er von Wand zu Wand, in der Vierung laeuft er als Zunge aus."""
    breit = np.interp(X, [-15, -7], [9.5, 3.4])
    q = np.where(X <= -15, 1.0, np.sqrt(np.clip(1 - (np.abs(Z - MITTE) / breit) ** 2.4, 0, 1)))
    return (0.6 + (-6.5 - X) * 0.475) * q + 0.7 * (rausch(X, 0, Z, 4, 51) - 0.5)


def gletscher(b):
    """Der Gletscher bricht durch die Stirnwand des Westarms und laeuft als Rampe bis in die Vierung."""
    X, Z = b.X, b.Z
    H = eishoehe(X, Z)
    m = (X <= -7) & (X >= -37) & (Z >= QN) & (Z <= QS) & (H >= 0.8)
    grund = np.maximum(1, np.floor(H).astype(int) - 5)
    x, z, h, g = X[m], Z[m], np.floor(H[m]).astype(int), grund[m]
    n = h - g + 1
    ys = np.concatenate([np.arange(a, e + 1) for a, e in zip(g, h)])
    b.fuell(np.repeat(x, n), ys, np.repeat(z, n), EIS)
    k = x > -36
    for i in range(1, 6):                                   # ueber der Rampe ist Platz
        b.fuell(x[k], h[k] + i, z[k], 'air')
    b.fuell(x, h, z, Mix(('snow_block', 58), ('packed_ice', 42), skala=3))
    for x0, y0, z0, v, l, d in ((-31, 12, -2, (0.5, 1, 0.3), 9, 1.6), (-32, 12, 10, (0.4, 1, -0.3), 11, 1.8), (-24, 9, 10, (0.2, 1, -0.2), 6, 1.2),
                                (-23, 8, -2, (0.3, 1, 0.3), 5, 1.1), (-12, 2, 9, (0.4, 1, 0.2), 5, 1.0), (-11, 2, -1, (0.5, 1, -0.2), 4, 0.9)):
        zacke(b, (x0, y0, z0), v, l, d)


def draussen(b):
    """Gletscher und Berge rund um den Dom, mit Fichten."""
    X, Z = b.X, b.Z
    ax = np.abs(X)
    S = np.minimum(np.maximum(ax - INNEN - 4, np.maximum(NORD - 3 - Z, Z - SUED - 3)), np.maximum(ax - QUER - 4, np.maximum(QN - 4 - Z, Z - QS - 4)))   # Abstand vom Bau
    rand = np.maximum(ax, np.abs(Z))
    grat = 1 - np.abs(2 * rausch2(X, 0, Z, 21, 61) - 1)
    H = 1 + weich(S, 1, 18) * (8 + 29 * grat ** 1.6) + 4 * rausch(X, 0, Z, 4, 62) - weich(rand, b.r - 4, b.r + 1) * 6
    H = np.where(S < 3, np.minimum(H, 5 + 2 * S), H)
    stufe = 3.6
    H = np.where(H > 5, (np.floor(H / stufe + rausch(X, 0, Z, 5, 65) - 0.5) + 0.5) * stufe + 1.4 * rausch(X, 0, Z, 3, 66), H)
    # Der Gletscher kommt von Westen aus einem Tal
    tal = weich(10.5 - np.abs(Z - MITTE - (X + 33) * 0.2), 0, 7) * (X < -QUER - 1)
    H = np.where(tal > 0, H * (1 - tal) + tal * (13.4 + (-QUER - X) * 0.42), H)
    m = (S > 0) & (rand <= b.r)
    b.gelaende(m & (tal <= 0.5), H, FELS, 0)
    b.gelaende(m & (tal > 0.5), H, EIS, 0)
    x, y, z = X[m], np.floor(H)[m].astype(int), Z[m]
    nb = np.minimum.reduce([np.roll(H, 1, 0), np.roll(H, -1, 0), np.roll(H, 1, 1), np.roll(H, -1, 1)])
    flach = (H - nb < 4.5)[m]
    b.fuell(x[flach], y[flach], z[flach], 'snow_block')
    r = b.zufall
    for _ in range(330):
        x, z = int(r.integers(3 - b.r, b.r - 2)), int(r.integers(3 - b.r, b.r - 2))
        i = (x + b.r, z + b.r)
        if S[i] < 3 or tal[i] > 0.2:
            continue
        o = int(math.floor(H[i]))
        if o < 4 or o > 25 or b.da(x, o, z) != 'snow_block' or any('spruce' in b.da(x + p, o + 3, z + q) for p in (-2, 0, 2) for q in (-2, 0, 2)):
            continue
        fichte(b, x, o + 1, z, int(r.integers(6, 12)))
    for x0, z0, l, d in ((-42, -4, 13, 2.2), (-44, 14, 14, 2.4), (-27, 20, 10, 1.8), (-28, -14, 11, 1.8), (27, -16, 13, 2.1), (29, 20, 11, 1.9), (0, 43, 15, 2.5), (-11, 43, 12, 2.1), (12, 43, 13, 2.1), (43, 4, 13, 2.2)):
        i = (x0 + b.r, z0 + b.r)
        zacke(b, (x0, H[i] - 1, z0), (r.uniform(-0.4, 0.4), 1, r.uniform(-0.3, 0.3)), l, d)


def einrichtung(b):
    """Baenke, Banner, Statuen, Saerge, Truemmer und Laternen: zugleich Deckung."""
    def bank(x0, x1, z, art='dark_oak_stairs'):
        for x in range(x0, x1 + 1):
            if b.da(x, 0, z) != 'air' and b.da(x, 1, z) == 'air':
                b.block(x, 1, z, '%s[facing=north,half=bottom]' % art)
    for z in (-27, -24):
        bank(-7, -4, z)
        bank(4, 6, z)
    bank(-9, -5, -8)
    bank(4, 6, -4)
    bank(-10, -6, -5)
    # Truemmer: Saeulentrommeln und Quader des Gewoelbes, dazu Hochgraeber im Umgang
    for x0, z0, w, t, h, mat in ((-10, -11, 2, 2, 2, PFEILER), (9, -4, 2, 2, 1, HELL), (-5, 10, 2, 1, 1, PFEILER), (6, -1, 1, 2, 1, HELL), (10, -17, 1, 2, 2, PFEILER), (-10, -33, 2, 1, 2, PFEILER),
                                 (13, 28, 1, 3, 1, 'smooth_quartz'), (-14, 29, 1, 3, 1, 'smooth_quartz'), (22, 7, 2, 1, 2, SCHUTT), (-4, 20, 1, 2, 1, 'smooth_quartz'), (4, 22, 1, 2, 1, 'smooth_quartz')):
        y = 1 if abs(x0) > 9 or z0 < 16 else 3
        for i in range(w):
            for k in range(t):
                if b.da(x0 + i, y - 1, z0 + k) != 'air':
                    b.quader(x0 + i, y, z0 + k, x0 + i, y + h - 1, z0 + k, mat, 'luft')
        if mat == 'smooth_quartz':
            b.quader(x0, y + 1, z0, x0 + w - 1, y + 1, z0 + t - 1, 'polished_deepslate_slab[type=bottom]', 'luft')
    # Deckung auf Emporen und Orgel
    for x, y, z, h in ((-15, 7, -28, 1), (14, 7, -20, 1), (15, 7, -9, 2), (-14, 7, 17, 1), (14, 7, 16, 1), (-15, 7, 32, 2), (-13, 12, -32, 1), (3, 12, -31, 1)):
        b.quader(x, y, z, x + 1, y + h - 1, z + 1, PFEILER, 'luft')
    for z in (-29, 25):                                     # Banner an den Pfeilern
        for v in (-1, 1):
            b.block(11 * v, 4, z, 'blue_wall_banner[facing=%s]' % ('west' if v > 0 else 'east'))
            b.block(11 * v, 4, z + 1, 'light_blue_wall_banner[facing=%s]' % ('west' if v > 0 else 'east'))
    for x, z, y in ((-18, 35, 1), (12, 35, 1), (18, -34, 1), (-18, -34, 1), (18, -9, 1), (-18, 13, 1), (18, 14, 1)):      # Statuen
        if b.da(x, y - 1, z) == 'air':
            continue
        b.block(x, y, z, 'chiseled_deepslate')
        b.quader(x, y + 1, z, x, y + 2, z, 'polished_diorite')
        b.block(x, y + 3, z, 'calcite')
        b.block(x, y + 4, z, 'light_blue_stained_glass')
    for z in (-32, -26, -20, -14, -8, 16, 22, 28):           # Licht unter den Emporen und in den Hoehlen
        for v in (-1, 1):
            if b.da(16 * v, 6, z) != 'air' and b.da(16 * v, 5, z) == 'air':
                b.block(16 * v, 5, z, 'soul_lantern[hanging=true]')
    for x, z in ((-9, -26), (4, -30), (8, -26), (-3, -21), (-7, 3), (7, 6), (-2, 8), (3, -1)):
        if b.da(x, -1, z) != 'air':
            b.block(x, -1, z, LICHT)
    for z in (2, 8):
        if b.da(21, 5, z) == 'air' and b.da(18, 6, z) != 'air':
            b.block(18, 5, z, 'soul_lantern[hanging=true]')


def plaetze(b):
    """Waermebecken, Sockel der Frostsaeulen und Geysire."""
    for x, y, z in BECKEN:
        for i in (-1, 0, 1):
            for k in (-1, 0, 1):
                if b.da(x + i, y - 1, z + k) != 'air':
                    b.block(x + i, y - 1, z + k, 'chiseled_deepslate' if i and k else 'polished_deepslate')
                b.quader(x + i, y, z + k, x + i, y + 3, z + k, 'air')
        b.block(x, y - 1, z, 'stone_bricks')
        b.block(x, y, z, 'campfire[lit=true,facing=north]')
    for x, y, z in SAEULEN:
        b.quader(x - 1, y - 1, z - 1, x + 1, y - 1, z + 1, 'packed_ice')
        b.quader(x - 1, y, z - 1, x + 1, y + 5, z + 1, 'air')
        b.block(x, y - 1, z, 'polished_diorite')
    for x, y, z in GEYSIRE:
        for i in (-1, 0, 1):
            for k in (-1, 0, 1):
                b.block(x + i, y - 1, z + k, 'packed_ice' if i and k else 'blue_ice')
                b.quader(x + i, y, z + k, x + i, y + 3, z + k, 'air')
        b.block(x, y - 1, z, 'light_blue_stained_glass')
        b.block(x, y - 2, z, LICHT)


def schneefall(b):
    """Schnee auf allem, was oben offen liegt, ausser auf Eis und Licht. Im Kampfplatz nur duenn und selten."""
    x, y, z = b.oben_auf(np.maximum(np.abs(b.X), np.abs(b.Z)) <= b.r)
    voll = np.array([not any(t in s for t in ('ice', 'glass', 'lantern', 'chain', 'bars', 'stairs', 'wool', 'snow[', 'air', 'pane', 'barrier', 'wall', 'campfire', 'slab', 'bell', 'froglight', 'gold')) for s in b.palette])
    k = voll[b.a[x + b.r, y - b.unten, z + b.r]]
    innen = grundriss(x, z) & (y < 13)
    n = rausch2(x, 0, z, 5, 71)
    for lage in (1, 2, 3):
        m = k & ~innen & (n > 0.24 + 0.16 * (lage - 1))
        b.fuell(x[m], y[m] + 1, z[m], 'snow[layers=%d]' % lage)
    m = k & innen & (n > 0.60)
    b.fuell(x[m], y[m] + 1, z[m], 'snow[layers=1]')


SCHWEBE = [(0, 1, -28), (1, 1, -8), (0, 1, MITTE), (-7, -6, -17), (25, 1, MITTE), (0, 3, 26), (-6, 7, -22), (6, 7, -13), (6, 7, 22), (-6, 7, 29), (0, 12, -20), (0, 12, MITTE), (-20, 12, MITTE), (17, 12, 0)]


def baue():
    b = Bau('winterherz', 58, -10, 48, saat=11)
    X, Z = b.X, b.Z
    boden(b)
    grotte(b)
    mauern(b)
    emporen(b)
    bruecken(b)
    draussen(b)
    gletscher(b)
    lettner(b)
    ostarm(b)
    orgel(b)
    chorwand(b)
    gewoelbe(b)
    leuchter(b)
    einrichtung(b)
    plaetze(b)
    schneefall(b)
    b.flaeche = grundriss(X, Z)
    b.wand(b.flaeche, -9, 33)
    b.gong(-31, 4)
    b.fallen_fuellen((0, 1, -33), b.flaeche, [(x, z, y + 9) for x, y, z in GEYSIRE], 'packed_ice')
    b.kaesten['boden'] = EINBRUCH
    b.punkte = {'start': [(0, 1, -33)], 'mitte': [(0, 1, MITTE)], 'auftritt': [(-7, 1, -17)], 'schwebe': SCHWEBE, 'becken': BECKEN, 'saeule': SAEULEN, 'duese': GEYSIRE}
    return b


def pruefe(b):
    ziele = {k: b.punkte[k] for k in ('becken', 'saeule', 'duese')}
    ziele.update(empore=[(-16, 7, -8), (16, 7, -6), (16, 7, 25), (-16, 7, 34)], lettner=[(8, 7, 13), (0, 7, 11)], orgel=[(0, 12, -32)], chor=[(0, 3, 20)], hoehle=[(2, -6, -29)], herzkammer=[(-6, -6, 4)],
                 krypta=[(-7, -6, 27)], stube=[(30, 12, 0)], leuchter=[(0, 12, -2), (-7, 12, 4), (7, 12, 6)], gletscher=[(-30, 12, 4)], laufgang=[(19, 12, -18)], taufe=[(28, 1, 9)])
    f = b.pruefe_wege((0, 1, -33), b.flaeche, ziele, [(x, z, y + 9) for x, y, z in GEYSIRE], nutzlos=NUTZLOS)
    # Platz fuer das Herz: 5 x 5 x 8 frei, es schwebt zwei Bloecke ueber dem Ort
    for x, y, z in b.punkte['schwebe'] + b.punkte['auftritt']:
        zu = [(x + i, y + j, z + k) for i in range(-2, 3) for k in range(-2, 3) for j in range(2, 9) if b.da(x + i, y + j, z + k) not in ('air',)]
        if zu:
            f.append('schwebe %s verbaut: %s bei %s' % ((x, y, z), b.da(*zu[0]), zu[0]))
    feuer = b.zaehle('campfire', 'soul_campfire')
    if sorted(feuer) != sorted(BECKEN):
        f.append('%d statt %d Waermebecken' % (len(feuer), len(BECKEN)))
    warm = b.zaehle('fire', 'soul_fire', 'lava', 'magma_block', 'furnace', 'blast_furnace', 'smoker', 'lava_cauldron')
    if warm:
        f.append('zusaetzliche Waermequellen: %s' % warm[:3])
    return f


ANSICHTEN = [('eingang', 0, 0, -32, 0, 2), ('schiff', -4, 0, -22, -12, -8), ('vierung', 9, 0, -6, 40, -12), ('gletscher', 7, 0, 6, 92, -8), ('leuchter', 24, 11, 5, 82, 8), ('orgel', 0, 11, -30, 0, 14), ('grotte', 8, -7, -26, 60, -4),
             ('herzkammer', 7, -7, 8, 120, -6), ('krypta', 0, -7, 20, 0, -2), ('chor', 0, 2, 18, 0, -14), ('zurueck', 0, 3, 30, 180, -10), ('ostarm', 14, 0, 6, -90, -14), ('empore', -14, 6, -30, -14, 8)]
