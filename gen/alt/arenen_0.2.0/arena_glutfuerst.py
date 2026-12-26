"""Die Riesenesse des Aschenschmieds (Id glutfuerst): eine Basaltscheibe im Lavasee eines Kraters.

Blickachse vom Tunnel (Norden) nach Sueden: Amboss im See, dahinter das gluehende Maul der Esse, vor dem der dunkle Boss steht.
Feste Plaetze (GlutfuerstArena): Scheibe r = 15 aus Bloecken des Tags kataklysmen:lavaboden (wird bei Lavaschueben zu Lava),
6 Inseln aus poliertem Schwarzstein auf Ring 9, Gong bei z = -13. Glatter Basalt und polierter Schwarzstein sind auf Bodenhoehe
bis +-22 sonst verboten, sonst hielte der Mod sie fuer Zonen und Inseln.
"""
from arenabau import *

STIMMUNG = (0x1A0A0B, 0x5C1F14, 0xD4642B, 0xFFB892, 0.52, 115)
R, SEE = 15.5, 22.6
ZIEGEL = Mix(('polished_blackstone_bricks', 52), ('cracked_polished_blackstone_bricks', 22), ('deepslate_tiles', 14), ('blackstone', 12), skala=4)
SCHLACKE = Mix(('blackstone', 34), ('basalt[axis=y]', 30), ('smooth_basalt', 20), ('deepslate', 16), skala=4)
GLUT = Mix(('magma_block', 50), ('shroomlight', 22), ('orange_stained_glass', 12), ('ochre_froglight', 16), skala=2.5)
STAHL = 'light_gray_concrete'
HOHLKEHLE = 'gray_concrete'
FALL = 'lava[level=8]'


def abstand(W, w):
    return (W - w + 180) % 360 - 180


def scheibe(b):
    X, Z, D, W = b.X, b.Z, b.D, b.W
    b.schicht(-1, D <= 47, 'basalt[axis=y]')
    b.schicht(0, D <= 47, 'lava')
    b.schicht(0, D <= R, Mix(('smooth_basalt', 84), ('blackstone', 16), skala=5, fein=0.12, saat=3))
    b.schicht(0, (D > 13.6) & (D <= R), Mix(('cracked_polished_blackstone_bricks', 45), ('polished_blackstone_bricks', 30), ('blackstone', 25), skala=3))
    b.schicht(0, (D > 12.4) & (D <= 13.6), Nach('polished_basalt[axis={quer}]'))
    # Grenzen der sechs Lava-Zonen, damit man am Boden sieht, welcher Teil gleich brennt
    for i in range(6):
        w = math.radians(60 * i)
        c, q = math.cos(w), math.sin(w)
        laengs, quer = X * c + Z * q, np.abs(-X * q + Z * c)
        b.schicht(0, (laengs > 3.4) & (laengs < 12.6) & (quer < 0.62), 'polished_basalt[axis=%s]' % ('x' if abs(c) > abs(q) else 'z'))
        b.schicht(0, (np.abs(laengs - 12.9) < 0.9) & (quer < 1.0), 'gilded_blackstone')
    b.schicht(0, D <= 3.5, 'polished_blackstone_bricks')
    b.schicht(0, D <= 2.3, 'gilded_blackstone')
    b.schicht(0, D <= 1.1, 'polished_blackstone_bricks')
    for i in range(6):
        w = math.pi * 2 * i / 6 + math.pi / 6
        x, z = runde(math.cos(w) * 9), runde(math.sin(w) * 9)
        d = (X - x) ** 2 + (Z - z) ** 2
        b.schicht(0, d <= 5, 'polished_blackstone')


def krater(b):
    """Kraterwand aus Basaltsaeulen: jede Saeule eine Zelle, nach aussen immer hoeher."""
    X, Z, D, W = b.X, b.Z, b.D, b.W
    r = b.zufall
    g = np.arange(-48, 49, 3.1)
    kx, kz = np.meshgrid(g, g, indexing='ij')
    kx = (kx + r.uniform(-1.25, 1.25, kx.shape)).ravel()
    kz = (kz + r.uniform(-1.25, 1.25, kz.shape)).ravel()
    ab = np.hypot(X[..., None] - kx, Z[..., None] - kz)
    folge = np.argpartition(ab, 1, axis=2)[..., :2]
    d2 = np.sort(np.take_along_axis(ab, folge, 2), 2)
    nr = np.argmin(ab, axis=2)
    naht = d2[..., 1] - d2[..., 0] < 0.75
    kd, kw = np.hypot(kx, kz), np.degrees(np.arctan2(kz, kx)) % 360
    h = np.interp(kd, [22.6, 24.5, 28, 33, 39, 45], [-1.5, 2.5, 8.5, 17, 24, 27])
    h = h + 9 * (rausch(kx, 0, kz, 13, 71) - 0.5) + r.uniform(-2.6, 2.6, len(h))
    h[kd < 22.9] = -5
    h[(kd > 21.5) & (kd < 24) & (r.random(len(h)) < 0.35)] = 1.5
    H = h[nr]
    # Lavafaelle: Schlitz in der Wand, oben ein Sturz, darunter die fallende Lava
    faelle = (24, 150, 212, 331)
    for w in faelle:
        s = abstand(W, w) * math.pi / 180 * 27
        H = np.where((np.abs(s) < 5) & (D > 25.6), np.maximum(H, 18.5 - np.abs(s) * 0.7 + 2 * (rausch(X, 0, Z, 2, 72) - 0.5)), H)
        H = np.where((np.abs(s) < 2.6) & (D <= 27.2), -1, H)
    esse = (np.abs(X) <= 19) & (Z > 0) & (D > SEE)
    tunnel = (np.abs(X) <= 5) & (Z < 0)
    platz = ((np.abs(X - 20.5) <= 5.5) & (Z > 15) & (Z < 27)) | ((X < -20) & (X > -27) & (np.abs(Z - 8) < 7))   # Hammer und Klinge
    H = np.where(platz, np.minimum(H, -1), H)
    H = np.where(esse & (Z < 40), np.where((np.abs(X) <= 15.5), -1, np.minimum(H, 5)), H)
    H = np.where(tunnel & (Z > -26), -1, H)
    m = (D > SEE) & (D <= 47) & (H >= 0.5)
    H = np.where(m, np.floor(H), -1)
    art = r.random(len(h))[nr]
    for a, e, mat in ((0, 0.34, 'basalt[axis=y]'), (0.34, 0.54, 'polished_basalt[axis=y]'), (0.54, 0.70, 'blackstone'), (0.70, 0.85, 'deepslate[axis=y]'), (0.85, 1.01, 'smooth_basalt')):
        k = m & (art >= a) & (art < e)
        b.gelaende(k, H, mat, 0, 2, H)
    # Unter hohen Saeulen fehlt sonst der Rest: bis zum See auffuellen, wo ein Nachbar niedriger ist
    b.turm(0, 0, m, 'basalt[axis=y]')
    # Glut in den Fugen knapp ueber der Lava
    for y in range(0, 5):
        k = m & naht & (H >= y) & (rausch(X, y * 1.4, Z, 3.4, 73) > 0.60 + 0.055 * y)
        b.schicht(y, k, 'magma_block', 'fest')
    for w in faelle:
        s = abstand(W, w) * math.pi / 180 * 27
        fall = (np.abs(s) < 1.6) & (D > 26.2) & (D <= 27.4)
        rahmen = (np.abs(s) < 3.6) & (D > 25.2) & (D <= 28.6)
        b.turm(0, 17, rahmen & (D > 27.4), SCHLACKE)
        b.turm(0, 17, rahmen & (np.abs(s) >= 1.6) & (D > 26.2), SCHLACKE)
        b.turm(1, 14, (np.abs(s) < 1.6) & (D <= 26.2) & (D > SEE), 'air')
        b.turm(1, 14, fall, FALL)
        b.schicht(15, fall, 'lava')
        b.turm(16, 17, rahmen, SCHLACKE)
        b.turm(14, 17, rahmen & (np.abs(s) < 3) & (D <= 26.2), 'polished_blackstone_bricks')


def esse(b):
    """Der Ofen: Sockel, Maul mit Lavavorhang, Rauchfang mit Bronzebaendern, Schornstein mit Rauch."""
    x, y, z = (v.ravel() for v in np.meshgrid(np.arange(-18, 19), np.arange(0, 45), np.arange(23, 43), indexing='ij'))
    ax = np.abs(x)
    stufen = [0, 4, 5, 19, 20, 22, 32, 33, 44]
    breit = np.interp(y, stufen, [15.4, 15.4, 13, 13, 14.4, 14.4, 6, 4.4, 4.4])
    vorn = np.interp(y, stufen, [25, 25, 26.5, 26.5, 25.5, 25.5, 30.5, 32, 32])
    k = (ax <= breit) & (z >= vorn) & (z <= np.where(y > 32, 41, 42)) & ((ax > breit - 2.2) | (z < vorn + 2.5) | (z > 39) & (y > 24))
    b.fuell(x[k], y[k], z[k], ZIEGEL)
    for h in (4, 20, 22, 33, 38, 43):
        q = k & (y == h) & ((z < vorn + 1) | (ax > breit - 1))
        b.fuell(x[q], y[q], z[q], 'waxed_cut_copper' if h in (20, 33, 38, 43) else 'chiseled_polished_blackstone')
    q = k & (y == 21) & (z < vorn + 1) & (x % 3 == 0)
    b.fuell(x[q], y[q], z[q], 'gilded_blackstone')
    # Strebepfeiler
    for px in (-13, -10, 10, 13):
        b.quader(px, 0, 25, px, 19, 25, 'polished_basalt[axis=y]')
        b.block(px, 20, 24, 'polished_blackstone_brick_stairs[facing=south,half=top]')
    # Maul: Bogen um y = 10, dahinter ein Vorhang aus Lava
    maul = lambda r: (ax <= r) & (y >= 5) & (y <= 10 + np.sqrt(np.maximum(0, r * r - x * x)))

    def setze(m, mat):
        b.fuell(x[m], y[m], z[m], mat)
    setze(maul(9.2) & (z >= 34) & (z <= 36), ZIEGEL)
    setze(maul(8.6) & ~maul(7.4) & (z >= 25) & (z <= 27), 'polished_blackstone_bricks')
    setze(maul(8.6) & ~maul(7.4) & (z == 25) & ((x + y) % 2 == 0), 'gilded_blackstone')
    setze(maul(7.4) & (z >= 23) & (z <= 33), 'air')
    setze(maul(6.9) & (z == 34), 'air')
    setze(maul(8.0) & (z == 35), FALL)
    setze(maul(8.0) & (z == 35) & (y == np.floor(10 + np.sqrt(np.maximum(0, 64 - x * x)))), 'lava')
    # Glutbett mit drei Rinnen, aus denen die Lava in den See laeuft
    b.quader(-9, 3, 25, 9, 3, 36, 'polished_blackstone_bricks')
    b.quader(-9, 4, 26, 9, 4, 36, ZIEGEL)
    b.quader(-8, 4, 28, 8, 4, 35, 'lava')
    r = b.zufall
    for _ in range(60):
        gx, gz = int(r.integers(-7, 8)), int(r.integers(28, 34))
        b.quader(gx, 4, gz, gx, 4 + int(r.integers(0, 3) * (gz > 30)), gz, GLUT)
    for px in (-6, 0, 6):
        b.quader(px - 1, 1, 24, px + 1, 5, 24, 'polished_blackstone_bricks')
        b.quader(px, 1, 24, px, 4, 24, FALL)
        b.quader(px, 4, 25, px, 4, 27, 'lava')
        b.quader(px, 5, 24, px, 5, 25, 'polished_blackstone_brick_slab[type=bottom]')
    # Zaehne im Maul und Laternen an Ketten
    for px, l in ((-6, 2), (-4, 3), (-2, 2), (0, 3), (2, 2), (4, 3), (6, 2)):
        o = int(10 + math.sqrt(7.4 ** 2 - px * px))
        for i in range(l):
            b.block(px, o - i, 26, 'polished_blackstone_bricks' if i < l - 1 else 'polished_blackstone_brick_wall')
    for px in (-11.5, 11.5):
        for i in range(6):
            b.block(px, 18 - i, 24, 'chain[axis=y]')
        b.block(px, 19, 24, 'polished_blackstone_bricks')
        b.block(px, 12, 24, 'lantern[hanging=true]')
    # Glutschlitze im Rauchfang
    for px in (-6, -3, 0, 3, 6):
        for h in range(24, 28 - (abs(px) > 5)):
            v = int(math.ceil(np.interp(h, [22, 32], [25.5, 30.5])))
            b.quader(px, h, v, px, h, v + 2, 'air')
            b.block(px, h, v, 'iron_bars')
            b.block(px, h, v + 2, 'shroomlight')
    # Rauch
    for px in (-2, 0, 2):
        for pz in (35, 38):
            b.block(px, 43, pz, 'hay_block')
            b.block(px, 44, pz, 'campfire[lit=true,signal_fire=true]')


def amboss(b):
    """Amboss im See: ein Schattenriss vor der Glut, darauf ein gluehendes Werkstueck."""
    dunkel = Mix(('deepslate_tiles', 45), ('polished_deepslate', 35), ('gray_concrete', 20), skala=3)
    b.quader(-5, 0, 18, 5, 0, 23, SCHLACKE)
    b.quader(-4, 1, 18, 4, 1, 23, 'polished_blackstone_bricks')
    b.quader(-2, 2, 19, 2, 2, 22, dunkel)
    b.quader(-3, 3, 19, 3, 3, 22, dunkel)
    b.quader(-6, 4, 18, 5, 5, 23, dunkel)
    b.quader(-6, 5, 18, 5, 5, 23, 'polished_deepslate')
    b.quader(6, 5, 19, 7, 5, 22, 'polished_deepslate')      # Horn
    b.quader(6, 4, 19, 6, 4, 22, dunkel)
    b.quader(8, 5, 20, 9, 5, 21, 'polished_deepslate')
    b.quader(-8, 5, 19, -7, 5, 22, 'polished_deepslate')
    b.quader(-3, 6, 20, 3, 6, 21, 'magma_block')
    b.quader(-1, 6, 20, 2, 6, 21, 'shroomlight')


def werkzeug(b):
    """Hammer, der am Ofen lehnt, und eine halbfertige Riesenklinge im See."""
    kopf = Mix(('polished_deepslate', 55), ('deepslate_tiles', 45), skala=3)
    b.quader(17, 0, 18, 24, 1, 25, SCHLACKE)
    b.quader(18, 2, 19, 23, 6, 24, kopf)
    b.quader(17, 3, 20, 24, 5, 23, 'polished_deepslate')
    for h in (2, 6):
        b.quader(18, h, 19, 23, h, 19, 'waxed_exposed_cut_copper')
        b.quader(18, h, 19, 18, h, 24, 'waxed_exposed_cut_copper')
    b.ast([(20.5, 6, 21.5), (16, 26, 27.5)], [1.7, 1.5], 'stripped_dark_oak_wood')
    for t in (0.5, 0.95):
        p = np.array([20.5, 6, 21.5]) * (1 - t) + np.array([16, 26, 27.5]) * t
        b.ellipse(p, 1.6, 'waxed_exposed_copper')
    # Klinge: Spitze in der Lava, Breitseite zur Mitte
    for y in range(0, 19):
        w = 1 if y < 2 else 2
        m = GLUT if y < 4 else Mix(('orange_concrete', 60), ('magma_block', 40)) if y < 6 else STAHL
        b.quader(-24, y, 8 - w, -23, y, 8 + w, m)
        if y >= 5:
            b.quader(-24, y, 8, -23, y, 8, HOHLKEHLE)
    b.quader(-25, 19, 3, -22, 20, 13, 'waxed_exposed_cut_copper')
    b.quader(-25, 19, 3, -22, 20, 4, 'gilded_blackstone')
    b.quader(-25, 19, 12, -22, 20, 13, 'gilded_blackstone')
    b.quader(-24, 21, 7, -23, 26, 9, 'dark_oak_wood')
    b.quader(-25, 27, 6, -22, 29, 10, 'waxed_exposed_cut_copper')
    b.quader(-22, 28, 7, -22, 28, 9, 'shroomlight')
    b.ellipse((-23.5, -0.5, 8), (3.6, 1.6, 4.6), SCHLACKE, 'luft')


def eingang(b):
    """Tunnel in der Kraterwand mit einem abgebrochenen Steg."""
    X, Z = b.X, b.Z
    b.quader(-7, 0, -34, 7, 12, -25, SCHLACKE)
    b.raum(1, 9, lambda y: (np.abs(X) <= 3) & (Z >= -33) & (Z <= -25) & (y <= 4 + np.sqrt(np.maximum(0, 9.5 - X ** 2))), 'air')
    b.raum(0, 9, lambda y: (Z == -25) & (np.abs(X) <= 5) & ((np.abs(X) > 3) | (y > 4 + np.sqrt(np.maximum(0, 9.5 - X ** 2)))) & (y <= 6 + np.sqrt(np.maximum(0, 26 - X ** 2)) * 0.8), 'polished_blackstone_bricks')
    b.block(0, 9, -24, 'gilded_blackstone')
    b.quader(-3, 0, -33, 3, 0, -23, 'polished_blackstone_bricks')
    b.quader(-3, 1, -33, 3, 7, -31, SCHLACKE)
    for x in range(-2, 3):
        b.quader(x, 1, -30, x, 1 + int(b.zufall.integers(0, 4)), -30, SCHLACKE)
    for x in (-4, 4):
        b.quader(x, 0, -24, x, 2, -23, 'polished_blackstone_bricks')
        b.block(x, 3, -24, 'netherrack')
        b.block(x, 4, -24, 'fire')
        b.block(x, 3, -23, 'polished_blackstone_brick_slab[type=bottom]')


def baue():
    b = Bau('glutfuerst', 47, -2, 45, saat=23)
    scheibe(b)
    krater(b)
    esse(b)
    amboss(b)
    werkzeug(b)
    eingang(b)
    b.freiraeumen(17.4, 14)
    # Auf Bodenhoehe nur auf der Scheibe Bloecke, die der Mod als Zone oder Insel liest
    a = b.a[:, 0 - b.unten, :]
    aussen = b.D > R
    a[aussen & (a == b.id('smooth_basalt'))] = b.id('basalt[axis=y]')
    a[aussen & (a == b.id('polished_blackstone'))] = b.id('blackstone')
    b.gong(-13)
    b.barriere(SEE, 24.0, 1, 30)
    return b


def pruefe(b):
    f = b.frei(15.4, 14)
    boden = {'smooth_basalt', 'basalt', 'polished_basalt', 'blackstone', 'gilded_blackstone', 'polished_blackstone_bricks', 'cracked_polished_blackstone_bricks'}
    inseln = 0
    for x in range(-22, 23):
        for z in range(-22, 23):
            s, d = b.da(x, 0, z).split('[')[0], math.hypot(x, z)
            inseln += s == 'polished_blackstone'
            if d <= 15.5 and s not in boden | {'polished_blackstone'}:
                f.append('Boden wird nicht zu Lava: %s bei %d %d' % (s, x, z))
            if d > 15.5 and s in ('smooth_basalt', 'polished_blackstone'):
                f.append('Zone oder Insel ausserhalb: %s bei %d %d' % (s, x, z))
    if inseln != 6 * 21:
        f.append('Inseln haben %d statt 126 Zellen' % inseln)
    return f


ANSICHTEN = [('eingang', 0, 0, -12, 0, -8), ('mitte', 0, 0, -4, 0, -14), ('zurueck', 0, 0, 12, 180, -8), ('oben', 0, 27, -21, 0, 50), ('klinge', 9, 0, 0, 90, -10), ('ost', -10, 0, -4, -75, -10)]
