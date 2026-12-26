"""Grobe Vorschau einer Arena in Sekunden, ohne Spiel: Strahlen durch das Raster, Farben aus den Spieltexturen.
Nur fuer Aufbau und Farben, das echte Bild liefert mod/werkzeuge/sicht.sh."""
import io
import math
import zipfile

import numpy as np
from PIL import Image, ImageDraw

from arenabau import SPIEL, zerlege

UNSICHTBAR = {'air', 'barrier', 'light', 'structure_void'}
DUENN = {'snow', 'pink_petals', 'moss_carpet', 'short_grass', 'fern', 'vine', 'glow_lichen', 'chain', 'iron_bars', 'cobweb', 'torch', 'lever', 'tripwire', 'rail'}
FARBE = {'grass_block': (112, 160, 74), 'lava': (255, 120, 20), 'water': (60, 90, 200), 'campfire': (230, 150, 50), 'soul_campfire': (80, 200, 220), 'bell': (240, 200, 70),
         'lantern': (255, 190, 90), 'soul_lantern': (120, 220, 230), 'fire': (255, 160, 40), 'magma_block': (150, 70, 25), 'cave_vines': (150, 160, 40), 'cave_vines_plant': (110, 140, 40)}
LAUB = (0.44, 0.66, 0.30)
HELL = {'lava', 'glowstone', 'shroomlight', 'sea_lantern', 'pearlescent_froglight', 'verdant_froglight', 'ochre_froglight', 'fire', 'soul_fire', 'lantern', 'soul_lantern', 'campfire',
        'soul_campfire', 'magma_block', 'jack_o_lantern', 'end_rod', 'redstone_lamp', 'beacon', 'cave_vines', 'cave_vines_plant'}
_bild = {}


def _farben(palette):
    with zipfile.ZipFile(SPIEL) as z:
        da = set(z.namelist())
        out, alpha, hell = [], [], []
        for s in palette:
            n, _ = zerlege(s)
            if n not in _bild:
                k = n.replace('waxed_', '')
                for a, b in (('_wood', '_log'), ('_hyphae', '_stem'), ('_stairs', ''), ('_slab', ''), ('_wall', ''), ('_carpet', '_wool'), ('_pane', ''), ('_fence', '_planks'), ('_trapdoor', '_trapdoor')):
                    if k.endswith(a):
                        k = k[:-len(a)] + b
                f = FARBE.get(n)
                if f is None:
                    for t in (k, k + 's', k + '_planks', k + '_side', k + '_top', k + '_front', k + '_block', k.replace('_brick', '_bricks'), k.replace('_tile', '_tiles'), 'stone'):
                        p = 'assets/minecraft/textures/block/%s.png' % t
                        if p in da:
                            b = np.asarray(Image.open(io.BytesIO(z.read(p))).convert('RGBA'), float)
                            m = b[..., 3] > 20
                            f = tuple(b[m][:, :3].mean(0)) if m.any() else (128, 128, 128)
                            break
                if n.endswith('leaves') and n not in ('cherry_leaves', 'azalea_leaves', 'flowering_azalea_leaves') or n in ('vine', 'short_grass', 'fern'):
                    f = tuple(c * q * 1.35 for c, q in zip(f, LAUB))
                _bild[n] = f
            out.append(_bild[n])
            alpha.append(0 if n in UNSICHTBAR or n in DUENN else 0.55 if 'glass' in n else 1)
            hell.append(n in HELL)
    return np.array(out, float), np.array(alpha), np.array(hell)


def blicke(bau, ansichten, stimmung, pfad, b=480, h=270, spalten=3, fov=70):
    """ansichten: (Name, x, y, z, yaw, pitch) wie im Spiel (Fuesse auf y, 0 = auf dem Boden). stimmung: zenit, mitte, horizont, licht, hell, sicht."""
    farbe, alpha, hell = _farben(bau.palette)
    a, r, unten = bau.a, bau.r, bau.unten
    zen, mit, hor = (np.array([c >> 16 & 255, c >> 8 & 255, c & 255], float) for c in stimmung[:3])
    licht = np.array([stimmung[3] >> 16 & 255, stimmung[3] >> 8 & 255, stimmung[3] & 255], float) / 255
    bilder = []
    for name, px, py, pz, yaw, pitch in ansichten:
        f = math.tan(math.radians(fov) / 2)
        u, v = np.meshgrid((np.arange(b) + 0.5) / b * 2 - 1, 1 - (np.arange(h) + 0.5) / h * 2)
        u, v = u.ravel() * f * b / h, v.ravel() * f
        ya, pi = math.radians(yaw), math.radians(pitch)
        vor = np.array([-math.sin(ya) * math.cos(pi), -math.sin(pi), math.cos(ya) * math.cos(pi)])
        re = np.array([-math.cos(ya), 0, -math.sin(ya)])
        ob = np.cross(re, vor)
        d = vor + u[:, None] * re + v[:, None] * ob
        d /= np.linalg.norm(d, axis=1)[:, None]
        o = np.array([px + 0.5, py + 1 + 1.62, pz + 0.5]) + np.array([r, -unten, r])
        el = np.degrees(np.arcsin(d[:, 1]))
        k1, k2 = np.clip(el / 30, 0, 1)[:, None], np.clip((el - 30) / 50, 0, 1)[:, None]
        himmel = (hor * (1 - k1) + mit * k1) * (1 - k2) + zen * k2
        n = len(d)
        d = np.where(np.abs(d) < 1e-9, 1e-9, d)
        zelle = np.tile(np.floor(o).astype(int), (n, 1))
        st = np.sign(d).astype(int)
        dt = 1 / np.abs(d)
        tm = (np.where(st > 0, zelle + 1, zelle) - o) / d
        aus, rest = np.zeros((n, 3)), np.ones(n)
        lebt = np.arange(n)
        seite = np.zeros(n, int)
        for _ in range(230):
            if len(lebt) == 0:
                break
            c = zelle[lebt]
            i = np.argmin(tm[lebt], 1)
            t = tm[lebt, i]
            zelle[lebt, i] += st[lebt, i]
            tm[lebt, i] += dt[lebt, i]
            seite[lebt] = i
            c = zelle[lebt]
            drin = ((c >= 0) & (c < np.array(a.shape))).all(1)
            blk = np.zeros(len(lebt), int)
            blk[drin] = a[c[drin, 0], c[drin, 1], c[drin, 2]]
            al = alpha[blk]
            tr = al > 0
            if tr.any():
                j = lebt[tr]
                s = i[tr]
                hv = np.where(s == 1, np.where(d[j, 1] < 0, 1.0, 0.5), np.where(s == 2, 0.8, 0.62))
                fb = farbe[blk[tr]] * np.where(hell[blk[tr]], 1.0, hv * (0.12 + 0.88 * stimmung[4]))[:, None] * np.where(hell[blk[tr]][:, None], 1.0, licht)
                nb = np.clip((t[tr] / stimmung[5] - 0.32) / 0.68, 0, 1)[:, None]
                fb = fb * (1 - nb) + hor * nb
                aus[j] += fb * (rest[j] * al[tr])[:, None]
                rest[j] *= 1 - al[tr]
            weiter = (rest[lebt] > 0.03) & (t < 190) & ~((~drin) & ((c < -60) | (c > np.array(a.shape) + 60)).any(1))
            lebt = lebt[weiter]
        aus += himmel * rest[:, None]
        im = Image.fromarray(np.clip(aus, 0, 255).astype(np.uint8).reshape(h, b, 3))
        ImageDraw.Draw(im).text((4, 3), name, fill=(255, 255, 255), stroke_width=1, stroke_fill=(0, 0, 0))
        bilder.append(im)
    z = -(-len(bilder) // spalten)
    blatt = Image.new('RGB', (b * spalten, h * z))
    for i, im in enumerate(bilder):
        blatt.paste(im, (i % spalten * b, i // spalten * h))
    blatt.save(pfad)
