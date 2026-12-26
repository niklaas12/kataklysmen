"""Halle der erloschenen Sonne: ein Sonnentempel, dessen Licht der Lichtschlinger fast ganz gefressen hat.

Blickachse vom Tor (Norden) nach Sueden: die bronzene Sonne in der Apsis, angebissen, nur am Rand glimmt noch ein Rest.
Davor steht der schwarze Boss. Freie Pfeiler tragen das Gewoelbe, dahinter liegt ein dunkler Umgang mit violetten Fenstern
und steinernen Lampentraegern.
Feste Plaetze (LichtschlingerArena): Kampfplatz r = 20, 4 Altaere auf Leitsteinen (8, 8 und gespiegelt), Gong bei z = -18.
Licht nur aus Bloecken, die der Boss nicht frisst: keine Fackeln und Laternen (Tag arena_whitelist/lichtschlinger).
"""
from arenabau import *

STIMMUNG = (0x07060C, 0x0A0812, 0x120D1E, 0xB9A8E8, 0.45, 200)
R = 20.6
PF, AW = 24.5, 33.0                                            # Ring der Pfeiler, Innenseite der Aussenwand
MAUER = Mix(('deepslate_bricks', 48), ('deepslate_tiles', 24), ('cracked_deepslate_bricks', 12), ('tuff_bricks', 16), skala=6, fein=0.2)
GLATT = Mix(('polished_deepslate', 66), ('deepslate_tiles', 34), skala=5, fein=0.2)
BRONZE = Mix(('waxed_cut_copper', 52), ('waxed_exposed_cut_copper', 48), skala=4, fein=0.2)
FIGUR = Mix(('polished_tuff', 44), ('tuff', 28), ('tuff_bricks', 28), skala=2.5)
SCHATTEN = Mix(('sculk', 48), ('black_concrete', 40), ('crying_obsidian', 12), skala=4, fein=0.2)
FENSTER = Mix(('purple_stained_glass', 46), ('blue_stained_glass', 30), ('magenta_stained_glass', 24), skala=1.8, fein=0.3)
ALTAERE = ((8, 8), (-8, 8), (-8, -8), (8, -8))                  # wie LichtschlingerArena.planen
SUED = 14                                                       # halbe Breite der Apsis mit Waenden


def abstand(W, w):
    return (W - w + 180) % 360 - 180


def spitz(s, weite, y0):
    """Hoehe eines Spitzbogens mit halber Breite weite, y0 = Kaempfer."""
    return y0 + np.sqrt(np.maximum(0, (1.45 * weite) ** 2 - (np.abs(s) + 0.45 * weite) ** 2))


def boden(b):
    X, Z, D, W = b.X, b.Z, b.D, b.W
    b.schicht(-1, D <= 38, 'deepslate')
    b.schicht(0, D <= 37, Mix(('deepslate_tiles', 54), ('deepslate_bricks', 30), ('cracked_deepslate_tiles', 16), skala=5, fein=0.25))
    b.schicht(0, D <= R, Mix(('deepslate_tiles', 74), ('cracked_deepslate_tiles', 10), ('polished_deepslate', 16), skala=6, fein=0.2))
    # Sonne im Boden: 8 lange Strahlen (4 davon fuehren zu den Altaeren), dazwischen 8 kurze
    for mitte, a, e, br, mat in ((22.5, 5, 13.5, 1.7, 'polished_tuff'), (0, 5, 18.8, 2.4, BRONZE)):
        w = np.radians((W - mitte + 22.5) % 45 - 22.5)
        l, q = D * np.cos(w), np.abs(D * np.sin(w))
        b.schicht(0, (l > a) & (l < e) & (q <= br * (1 - (l - a) / (e - a)) + 0.35), mat)
    b.schicht(0, (D > 19.4) & (D <= R), 'chiseled_deepslate')
    b.schicht(0, (D > 4.0) & (D <= 5.2), 'waxed_chiseled_copper')
    b.schicht(0, (D > 2.9) & (D <= 4.0), 'gilded_blackstone')
    b.schicht(0, D <= 2.9, 'crying_obsidian')
    # Lampen in den Strahlen. Nach Sueden hin sind sie erloschen
    for i in range(8):
        c, s = math.cos(math.pi / 4 * i), math.sin(math.pi / 4 * i)
        for e in ((7, 9, 15, 17) if i % 2 == 0 else (6, 15, 17)):
            x, z = runde(c * e), runde(s * e)
            an = z < 3 and not (i == 5 and e > 9)
            b.block(x, 0, z, 'waxed_copper_bulb[lit=true,powered=false]' if an else 'waxed_copper_bulb[lit=false,powered=false]')
    # Altaere
    for x, z in ALTAERE:
        d = np.hypot(X - x, Z - z)
        b.schicht(0, d <= 2.6, 'polished_deepslate')
        b.schicht(0, d <= 1.5, 'waxed_chiseled_copper')
        b.block(x, 0, z, 'lodestone')


def pfeiler(b, w, hoch=22):
    X, Z = b.X, b.Z
    x, z = math.cos(math.radians(w)) * PF, math.sin(math.radians(w)) * PF
    d = np.hypot(X - x, Z - z)
    k = np.maximum(np.abs(X - runde(x)), np.abs(Z - runde(z)))
    n = rausch(X, 0, Z, 2, int(w))
    b.raum(0, hoch, lambda y: (d <= 1.8) & ((hoch >= 22) | (y <= hoch - 4 * n)), GLATT)
    b.raum(1, hoch, lambda y: (d > 1.3) & (d <= 1.9) & (k <= 1) & ((hoch >= 22) | (y <= hoch - 4 * n)), 'polished_basalt[axis=y]')
    b.turm(1, 2, (d <= 2.7) & (b.D > R + 1.4), MAUER)
    b.schicht(3, (d <= 2.3) & (b.D > R + 1.4), 'chiseled_deepslate')
    for y in (9, 16):
        if y < hoch - 3:
            b.schicht(y, d <= 2.1, BRONZE)
    if hoch >= 22:
        b.schicht(20, d <= 2.3, 'polished_deepslate')
        b.schicht(21, d <= 2.7, 'chiseled_deepslate')
        b.schicht(22, d <= 3.0, BRONZE)


def halle(b):
    X, Z, D, W = b.X, b.Z, b.D, b.W
    suedlich = (np.abs(X) <= SUED) & (Z > 0)
    feld = (W + 11.25) % 22.5 - 11.25
    s = feld * math.pi / 180 * PF
    # Aussenwand mit Fenstern
    wand = (D > AW) & (D <= 36.4) & ~suedlich
    b.raum(0, 21, lambda y: wand, MAUER)
    b.raum(0, 21, lambda y: (D > AW - 1.3) & (D <= AW) & (np.abs(np.abs(feld) - 11.25) < 2.4) & ~suedlich, GLATT)
    s2 = feld * math.pi / 180 * AW
    nr = np.floor((W + 11.25) / 22.5).astype(int) % 16
    hell = ~np.isin(nr, (9, 13)) & (Z < 24)
    offen = ~np.isin(nr, (12,)) & wand                          # im Norden liegt das Tor
    oben = spitz(s2, 2.7, 13)
    f = lambda y: offen & (np.abs(s2) < 2.7) & (y >= 4) & (y <= oben)
    b.raum(4, 18, lambda y: f(y) & (D <= 34.2), 'air')
    b.raum(4, 18, lambda y: f(y) & (D > 34.2) & (D <= 35.2) & hell, FENSTER)
    b.raum(4, 18, lambda y: f(y) & (D > 35.2) & hell, 'pearlescent_froglight[axis=y]')
    b.raum(4, 18, lambda y: f(y) & (D > 34.2) & (D <= 35.2) & ~hell, Mix(('tinted_glass', 40), ('purple_stained_glass', 40), ('black_stained_glass', 20), skala=2))
    b.raum(4, 18, lambda y: f(y) & (D > 35.2) & ~hell, 'black_concrete')
    b.raum(4, 18, lambda y: f(y) & (D > 34.0) & (D <= 35.2) & ((np.abs(s2) < 0.5) | (y == 10)), 'polished_deepslate')
    b.raum(4, 19, lambda y: offen & (D <= AW + 1.0) & (np.abs(s2) < 3.6) & ~f(y) & (y <= spitz(s2, 3.6, 13)), GLATT)
    # Pfeiler, zwei davon gebrochen
    for i in range(16):
        w = 11.25 + 22.5 * i
        if w in (78.75, 101.25):
            continue
        pfeiler(b, w, {191.25: 13, 213.75: 7}.get(w, 22))
    # Spitzboegen dazwischen und das Gesims
    kaputt = np.abs(abstand(W, 203)) < 23
    ring = (D > PF - 0.9) & (D <= PF + 0.9) & ~suedlich
    bogen = spitz(s, 3.5, 13.5)
    b.raum(13, 21, lambda y: ring & ~kaputt & (y > bogen) & (np.abs(s) < 4.0), MAUER)
    b.raum(13, 21, lambda y: ring & ~kaputt & (y > bogen) & (y <= bogen + 1.2) & (np.abs(s) < 3.6), 'polished_deepslate')
    b.turm(22, 24, (D > PF - 0.9) & (D <= PF + 1.4) & ~kaputt, MAUER)
    b.schicht(23, (D > PF - 1.6) & (D <= PF - 0.7) & ~kaputt, BRONZE)
    # Dach ueber dem Umgang
    b.raum(17, 23, lambda y: (D > PF + 0.9) & (D <= 34) & ~suedlich & ~kaputt & (np.abs(23 - (D - PF) * 0.42 - y) < 0.6), 'deepslate_tiles')
    # Gewoelbe mit Rippen und offenem Auge, im Westen eingestuerzt
    loch = (np.abs(abstand(W, 203)) < 27 + 10 * (rausch(X, 0, Z, 4, 71) - 0.5)) | (rausch(X, 0, Z, 6.5, 72) > 0.80)
    schale = lambda y: ((np.maximum(D, 9.5) - 9.5) / 15.6) ** 2 + (max(0, y - 24.5) / 12.5) ** 2
    b.raum(25, 38, lambda y: (D >= 9.5) & (schale(y) >= 1.0) & (schale(y) < 1.17) & ~loch, Mix(('deepslate_tiles', 70), ('cracked_deepslate_tiles', 18), ('deepslate_bricks', 12), skala=5))
    for i in range(16):
        w = 11.25 + 22.5 * i
        if w in (191.25, 213.75):
            continue
        c, q = math.cos(math.radians(w)), math.sin(math.radians(w))
        p = [(c * (9.5 + 15.0 * math.cos(math.radians(v))), 24.0 + 12.4 * math.sin(math.radians(v)), q * (9.5 + 15.0 * math.cos(math.radians(v)))) for v in range(0, 91, 15)]
        ende = 4 if w in (168.75, 236.25) else 7                  # neben dem Loch abgebrochen
        b.ast(p[:ende], [1.0, 0.8, 0.8], 'polished_deepslate')
    b.raum(36, 37, lambda y: (D > 8.6) & (D <= 10.4) & ~(np.abs(abstand(W, 203)) < 24), BRONZE)


def apsis(b):
    X, Z, D = b.X, b.Z, b.D
    t = spitz(X, 12, 9)                                         # Tonne: Scheitel bei 25,5
    innen = np.abs(X) <= 12
    tief = (Z >= 22) & (Z <= 40)
    b.leeren(innen & tief & (D > R + 1), 1, 24)
    b.raum(0, 27, lambda y: (np.abs(X) > 12) & (np.abs(X) <= SUED) & tief & (D > R + 1.4), MAUER)
    b.raum(9, 28, lambda y: innen & (Z >= 23) & (Z <= 40) & (y > t) & (y <= t + 1.7), MAUER)
    for z in (27, 31, 35):
        b.raum(0, 27, lambda y: (np.abs(X) > 11) & (np.abs(X) <= 12) & (np.abs(Z - z) < 1), GLATT)
        b.raum(9, 27, lambda y: innen & (np.abs(Z - z) < 1) & (y <= t) & (y > t - 1.3), GLATT)
    # Triumphbogen
    b.raum(9, 27, lambda y: innen & (Z >= 22) & (Z <= 24) & (y > t) & (y <= 26), MAUER)
    b.raum(9, 27, lambda y: innen & (Z >= 21) & (Z <= 23) & (D > R + 1.2) & (y > t) & (y <= t + 1.6), BRONZE)
    b.raum(0, 9, lambda y: (np.abs(X) > 11.4) & (np.abs(X) <= 13) & (Z >= 21) & (Z <= 23) & (D > R + 1.4), Mix(('polished_tuff', 60), ('chiseled_tuff', 40), skala=2))
    # Rueckwand
    b.raum(0, 27, lambda y: (np.abs(X) <= SUED) & (Z >= 38) & (Z <= 40) & (y <= t + 1.7), MAUER)
    # Stufen
    stufe = np.clip((Z - 23) // 2, 0, 4)
    for y in range(1, 5):
        b.schicht(y, innen & (Z >= 24) & (Z < 38) & (y <= stufe), MAUER)
    for i in range(4):
        b.schicht(i + 1, (np.abs(X) <= 7) & (Z == 25 + 2 * i), 'polished_deepslate_stairs[facing=south,half=bottom]')
        b.schicht(i + 1, (np.abs(X) <= 7) & (Z == 26 + 2 * i), GLATT)
    b.schicht(4, (np.abs(X) <= 7) & (Z >= 33) & (Z < 38), GLATT)


SONNE = np.array([0, 14.5])
GESICHT = {'brown_terracotta': ((-6, 2), (-5, 1), (-4, 1), (-3, 1), (-2, 2), (2, 2), (3, 1), (4, 1), (5, 1), (6, 2),    # geschlossene Augen
                                (0, 1), (0, 0), (0, -1), (-1, -2), (0, -2),                                          # Nase
                                (-3, -6), (-2, -5), (-1, -5), (0, -5), (1, -5), (2, -5), (3, -6)),                   # Mund
           'waxed_exposed_copper': ((-5, 4), (-4, 5), (-3, 5), (-2, 4), (2, 4), (3, 5), (4, 5), (5, 4))}             # Brauen


def sonne(b):
    """Die bronzene Sonne mit schlafendem Gesicht, oben rechts angebissen, unten links der letzte Rest Licht."""
    x, y = (v.ravel() for v in np.meshgrid(np.arange(-12, 13), np.arange(1, 29), indexing='ij'))
    u, v = -x, y - math.floor(SONNE[1])                          # u nach rechts, vom Eingang gesehen
    d, w = np.hypot(u, v), np.degrees(np.arctan2(v, u)) % 360
    biss = np.zeros(len(x), bool)
    for bu, bv, br in ((9.6, 6.4, 5.0), (4.8, 10.8, 4.2), (12.0, 0.6, 3.8), (6.4, 6.2, 3.2)):
        biss |= np.hypot(u - bu, v - bv) < br
    # Strahlen: lang und kurz im Wechsel
    fw = (w + 11.25) % 22.5 - 11.25
    lang = np.where(np.floor((w + 11.25) / 22.5) % 2 == 0, 14.6, 12.8)
    q = np.abs(d * np.sin(np.radians(fw)))
    strahl = (d >= 10.0) & (d < lang) & (q <= 1.8 * (lang - d) / (lang - 10.0) + 0.3) & ~(biss & (rausch(x, y, 0, 2, 81) > 0.2))
    b.fuell(x[strahl], y[strahl], 37, Mix(('waxed_exposed_cut_copper', 60), ('waxed_cut_copper', 40), skala=3))
    s = d < 10.4
    b.fuell(x[s], y[s], 37, Mix(('black_concrete', 60), ('sculk', 40), skala=3))
    k = s & ~biss
    b.fuell(x[k], y[k], 36, BRONZE)
    j = k & (d < 7.4)
    b.fuell(x[j], y[j], 35, 'waxed_copper_block')
    j = k & (d >= 7.4) & (d < 8.5)
    b.fuell(x[j], y[j], 35, 'gold_block')
    j = k & (d >= 9.4)
    b.fuell(x[j], y[j], 36, 'waxed_chiseled_copper')
    j = s & biss
    b.fuell(x[j], y[j], 35, 'air')
    for mat, punkte in GESICHT.items():
        for px, py in punkte:
            i = (u == px) & (v == py) & k
            b.fuell(x[i], y[i], 35, mat)
    # Der letzte Rest Licht: eine Sichel unten links
    g = k & (d >= 8.5) & (d < 10.4) & (w > 160) & (w < 300)
    b.fuell(x[g], y[g], 36, Mix(('ochre_froglight[axis=z]', 60), ('shroomlight', 40), skala=2.4, fein=0.2))
    g = k & (d >= 7.4) & (d < 8.5) & (w > 185) & (w < 275)
    b.fuell(x[g], y[g], 35, 'shroomlight')
    # Kruemel, die zum Boss hin schweben
    r = b.zufall
    for i in range(16):
        t = r.uniform(0.05, 1)
        px, py, pz = -8 + 6 * t + r.uniform(-2.6, 2.6), 20.5 + 1.0 * t + r.uniform(-2.4, 2.4), 35 - 13 * t
        b.block(px, py, pz, ('waxed_cut_copper', 'gold_block', 'waxed_copper_block', 'ochre_froglight[axis=y]')[i % 4], 'luft')
        if t < 0.4:
            b.block(px + 1, py, pz, 'waxed_cut_copper', 'luft')


def schatten(b):
    """Vom Biss aus kriecht der Schatten ueber Waende, Stufen und Boden."""
    f = b.a != 0
    y = np.arange(b.unten, b.oben + 1)[None, :, None]
    X, Z = b.X[:, None, :], b.Z[:, None, :]
    weg = np.sqrt((X + 10) ** 2 + ((y - 15) * 0.9) ** 2 + (Z - 38) ** 2)
    n = rausch2(X, y, Z, 5.5, 91)
    m = f & (n < 0.80 - weg / 34) & (b.D[:, None, :] > 17.5) & (np.abs(X + 9) < 30)
    schon = np.isin(b.a, [i for i, s in enumerate(b.palette) if any(t in s for t in ('copper', 'gold', 'froglight', 'shroomlight', 'glass'))])
    x, yy, z = np.nonzero(m & ~schon)
    b.fuell(x - b.r, yy + b.unten, z - b.r, SCHATTEN)


def traeger(b, w, wie):
    """Steinerner Lampentraeger zwischen den Pfeilern. wie: 'an', 'aus' oder 'bruch'."""
    a = math.radians(w)
    o, t = np.array([math.cos(a), 0, math.sin(a)]), np.array([-math.sin(a), 0, math.cos(a)])
    m = o * 27.6
    p = lambda ein, quer, hoch: tuple(m - o * ein + t * quer + (0, hoch, 0))
    d = np.hypot(b.X - m[0], b.Z - m[2])
    b.turm(1, 1, d <= 2.7, GLATT)
    b.schicht(2, d <= 2.2, BRONZE)
    bis = 6 if wie == 'bruch' else 9
    b.ast([p(0, 0, 3), p(0.1, 0, 6), p(0, 0, bis)], [2.05, 1.6, 1.35], FIGUR)
    if wie == 'bruch':
        for q in (-1, 0, 1):
            b.block(*p(0, q, 7 + (q == 0)), 'tuff')
        b.ellipse(p(-0.5, 4.0, 1.4), (1.3, 1.3, 1.3), FIGUR, 'luft')
        return
    b.ast([p(-0.1, -1.7, 9), p(-0.1, 1.7, 9)], [1.05, 1.05], FIGUR)
    b.ellipse(p(-0.2, 0, 11.4), (1.45, 1.75, 1.45), FIGUR)
    b.block(*p(-0.6, 0, 13.4), 'polished_tuff')
    for h in (10.9, 11.8):
        b.block(*p(1.0, 0, h), 'black_concrete')
    for q in (-1, 1):
        b.ast([p(0, 1.9 * q, 8.6), p(1.4, 2.0 * q, 7.0), p(2.9, 0.9 * q, 6.8)], [0.8, 0.65, 0.5], FIGUR)
    sch = p(3.4, 0, 7)
    e = np.hypot(b.X - sch[0], b.Z - sch[2])
    b.schicht(7, e <= 1.5, 'waxed_exposed_cut_copper')
    b.schicht(6, e <= 0.8, 'waxed_exposed_cut_copper')
    if wie == 'an':
        for x, z in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            b.block(runde(sch[0]) + x, 8, runde(sch[2]) + z, 'candle[candles=%d,lit=true]' % (4 if x == z else 2 + (x + z > 0)))


def tor(b):
    """Der Eingang im Norden: ein Bronzeportal, hinter den Spielern zugefallen."""
    X, Z = b.X, b.Z
    b.raum(0, 21, lambda y: (np.abs(X) <= 7) & (Z <= -32) & (Z >= -36), MAUER)
    t = spitz(X, 4.2, 6)
    b.raum(1, 13, lambda y: (np.abs(X) <= 4) & (Z >= -33) & (Z <= -32) & (y <= t), 'air')
    b.raum(1, 14, lambda y: (np.abs(X) <= 6) & (Z == -32) & (y > t) & (y <= spitz(X, 5.8, 6)) & (y <= 14), BRONZE)
    tuer = lambda y: (np.abs(X) <= 4) & (Z == -34) & (y <= t)
    b.raum(1, 13, tuer, Mix(('waxed_exposed_cut_copper', 70), ('waxed_exposed_copper', 30), skala=2.5))
    b.raum(1, 13, lambda y: tuer(y) & (X == 0), 'polished_deepslate')
    # Sonnenzeichen auf dem Tor
    x, y = (v.ravel() for v in np.meshgrid(np.arange(-4, 5), np.arange(2, 12), indexing='ij'))
    d = np.hypot(x, y - 7)
    k = (d < 2.4) | ((d < 4.2) & ((x == 0) | (y == 7) | (np.abs(x) == np.abs(y - 7))))
    b.fuell(x[k], y[k], -34, 'waxed_copper_block')
    b.fuell(x[d < 1.3], y[d < 1.3], -34, 'gold_block')
    for v in (-6, 6):
        b.quader(v, 1, -30, v, 3, -30, 'polished_deepslate')
        b.block(v, 4, -30, 'waxed_exposed_cut_copper')
        b.block(v, 5, -30, 'candle[candles=4,lit=true]')
    b.schicht(0, (np.abs(X) <= 2) & (Z < -R) & (Z > -33), BRONZE)


def leuchter(b):
    """Radleuchter ueber der Mitte, an acht Ketten vom Auge des Gewoelbes."""
    X, Z, D = b.X, b.Z, b.D
    b.schicht(19, (D > 8.9) & (D <= 10.1), BRONZE)
    b.schicht(18, (D > 9.3) & (D <= 9.8), 'waxed_exposed_cut_copper')
    for i in range(16):
        a = math.radians(22.5 * i)
        x, z = runde(math.cos(a) * 9.5), runde(math.sin(a) * 9.5)
        b.block(x, 19, z, 'waxed_chiseled_copper')
        if i % 2:
            b.quader(x, 20, z, x, 35, z, 'chain[axis=y]')
        elif i not in (6, 8):
            b.block(x, 20, z, 'candle[candles=%d,lit=true]' % (4 if i % 4 == 0 else 3))
        else:
            b.block(x, 20, z, 'candle[candles=3,lit=false]')
    for i in range(1, 9):
        for x, z, k in ((i, 0, 'x'), (-i, 0, 'x'), (0, i, 'z'), (0, -i, 'z')):
            b.block(x, 19, z, 'chain[axis=%s]' % k)
    b.block(0, 19, 0, 'waxed_copper_block')
    b.block(0, 20, 0, 'candle[candles=4,lit=true]')
    b.block(0, 18, 0, 'waxed_cut_copper')


def kleinkram(b):
    """Kerzen an den Pfeilern und auf den Stufen, Schutt unter dem Loch."""
    r = b.zufall
    luft = lambda x, y, z: b.da(x, y, z) == 'air' and b.da(x, y - 1, z) not in ('air',) and not any(t in b.da(x, y - 1, z) for t in ('stairs', 'candle', 'chain', 'slab', 'light'))
    for w in np.arange(11.25, 360, 22.5):
        if w in (78.75, 101.25, 191.25, 213.75):
            continue
        for _ in range(9):
            a, e = math.radians(w + r.uniform(-7, 7)), r.uniform(22.0, 27.5)
            x, z = runde(math.cos(a) * e), runde(math.sin(a) * e)
            if math.hypot(x, z) > R + 1 and luft(x, 1, z):
                b.block(x, 1, z, 'candle[candles=%d,lit=%s]' % (int(r.integers(1, 5)), str(r.random() < 0.6).lower()))
    for v in (-1, 1):
        for i in range(4):
            for x in (8, 9, 10, 11):
                y, z = 1 + min(4, max(0, (25 + 2 * i - 23) // 2)), 25 + 2 * i
                if r.random() < 0.55 and luft(v * x, y, z):
                    b.block(v * x, y, z, 'candle[candles=%d,lit=%s]' % (int(r.integers(1, 5)), str(v > 0 or r.random() < 0.3).lower()))
    for _ in range(26):
        a, e, g = math.radians(203 + r.uniform(-24, 24)), r.uniform(22.6, 32), r.uniform(0.6, 1.9)
        b.ellipse((math.cos(a) * e, g * 0.3, math.sin(a) * e), (g, g * 0.8, g), MAUER, 'luft', rauh=0.3, saat=int(a * 99))
    a = math.radians(196)
    b.ast([(math.cos(a) * 24, 1.8, math.sin(a) * 24), (math.cos(a) * 24 + 1.5, 2.2, math.sin(a) * 24 - 9)], [1.5, 1.5], GLATT, 'luft')


def licht(b):
    """Unsichtbares Licht: der Kampfplatz bleibt lesbar, die Sonne schimmert, das Gewoelbe ist zu ahnen."""
    for e, n, y, l in ((0, 1, 6, 11), (8.5, 6, 5, 11), (16.5, 12, 5, 11), (28.5, 16, 6, 10)):
        for i in range(n):
            a = 2 * math.pi * i / n + 0.3
            b.block(math.cos(a) * e, y, math.sin(a) * e, 'light[level=%d]' % l, 'luft')
    for x, y in ((0, 14), (-7, 9), (7, 9), (7, 18), (0, 21), (3, 6), (-4, 16)):
        b.block(x, y, 33, 'light[level=14]', 'luft')
    for i in range(12):                                          # Bogen und Gewoelbe
        a = math.radians(30 * i)
        b.block(math.cos(a) * 21, 17, math.sin(a) * 21, 'light[level=12]', 'luft')
        b.block(math.cos(a) * 15, 28, math.sin(a) * 15, 'light[level=14]', 'luft')


def baue():
    b = Bau('lichtschlinger', 42, -1, 40, saat=53)
    boden(b)
    halle(b)
    apsis(b)
    tor(b)
    for w, wie in ((0, 'an'), (45, 'an'), (135, 'aus'), (180, 'an'), (225, 'bruch'), (315, 'an')):
        traeger(b, w, wie)
    schatten(b)
    sonne(b)
    leuchter(b)
    b.freiraeumen(R + 0.6, 14)
    kleinkram(b)
    licht(b)
    b.gong(-18)
    b.barriere(R + 0.6, 22.6, 1, 22)
    return b


def pruefe(b):
    f = b.frei(20.4, 12)
    altar = [p for p in b.zaehle('lodestone')]
    if sorted(altar) != sorted((x, 0, z) for x, z in ALTAERE):
        f.append('Altaere falsch: %s' % altar)
    frisst = b.zaehle('torch', 'wall_torch', 'soul_torch', 'soul_wall_torch', 'lantern', 'soul_lantern')
    if frisst:
        f.append('Der Boss wuerde die Kulisse fressen: %s' % frisst[:3])
    return f


ANSICHTEN = [('eingang', 0, 0, -16, 0, -12), ('mitte', 0, 0, -4, 0, -20), ('zurueck', 0, 0, 14, 180, -12), ('oben', 0, 15, -19, 0, 36), ('west', 12, 0, -6, 100, -14), ('ost', -12, 0, 6, -110, -14)]
