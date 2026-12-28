"""Landeplaetze fuer den Wurfwind und Plaetze fuer die Pfeiler, die in Phase 3 aus dem Boden brechen.
Beides sucht das Skript selbst auf den begehbaren Feldern der fertigen Arena (nach pruefe_wege), die Vorlage bleibt gleich."""
import math

import numpy as np

import arenabau

HOEHEN = (6, 10, 14, 8)                 # so hoch steht man auf den Pfeilern ueber dem Boden, der Reihe nach
STUFEN = ((4.6, 14, 6), (4.0, 12, 5), (3.4, 10, 4))   # Radius, Abstand der Mitten, Luft ueber dem Kopf
# Beim Schmied treiben Schollen auf der Lava: alle gleich hoch, dafuer mehr
SCHOLLEN = ((3,) * 6, ((4.2, 13, 8), (3.6, 11, 8), (3.0, 9, 7)), 6)
MEIDEN = {'landung', 'schatten', 'erde', 'boden', 'mitte', 'auftritt', 'sonne', 'licht', 'lampe', 'decke', 'schwebe', 'ring', 'pfeiler', 'dorn', 'insel', 'ruhefeld'}


def ergaenze(b, saat=5):
    """Schreibt punkte landung und pfeiler (x, Standhoehe, z) und die Zonen pfeiler0 ... @return Fehler"""
    gut, r = b.gut, b.r
    rng = np.random.default_rng(saat)
    leer = np.array([s.split('[')[0] in ('air', 'light') for s in b.palette])[b.a]

    def frei(x, z, y0, y1):
        return leer[x + r, y0 - b.unten:y1 - b.unten + 1, z + r].all()

    zellen = sorted(gut)
    rng.shuffle(zellen)
    land = []
    for x, y, z in list(getattr(b, 'landung_zuerst', [])) + zellen:
        if math.hypot(x, z) > 42 or not all((x + i, y, z + j) in gut and frei(x + i, z + j, y, y + 3) for i in (-1, 0, 1) for j in (-1, 0, 1)):
            continue
        if all(math.dist((x, y, z), q) >= 6.5 for q in land):
            land.append((int(x), int(y), int(z)))
    land.sort(key=lambda p: (p[1], p[0], p[2]))
    feste = [q for n, l in b.punkte.items() if n not in MEIDEN for q in l if -2 < q[1] < 26]
    boden = list(getattr(b, 'pfeiler_zuerst', [])) + [(x, z) for x, y, z in zellen if y == 1 and math.hypot(x, z) < 34]
    # Unruhiger Rand der Pfeiler, einmal fuer die ganze Flaeche
    gx, gz = np.meshgrid(np.arange(-40.0, 41), np.arange(-40.0, 41), indexing='ij')
    rand = arenabau.rausch2(gx, gz, 3.0, 7)
    hoehen, stufen, genug = SCHOLLEN if b.name == 'glutfuerst' else (HOEHEN, STUFEN, 3)
    pfeiler, zonen, offen = [], [], list(hoehen)
    for radius, abstand, luft in stufen:                              # erst grosse mit viel Abstand, in engen Arenen kleinere
        for hoch in list(offen):
            for x, z in boden:
                if any(math.hypot(x - p[0], z - p[2]) < abstand for p in pfeiler) or any(math.hypot(x - q[0], z - q[2]) < radius + 1 for q in feste):
                    continue
                felder = [(x + i, z + j) for i in range(-6, 7) for j in range(-6, 7)
                          if math.hypot(i, j) <= radius + 1.3 * (rand[x + i + 40, z + j + 40] - 0.5)]
                drin = sum((fx, 1, fz) in gut for fx, fz in felder)
                if drin < 0.8 * len(felder) or not all(frei(fx, fz, 2, hoch + luft) for fx, fz in felder):
                    continue
                pfeiler.append((int(x), 1 + hoch, int(z)))
                zonen.append(felder)
                offen.remove(hoch)
                break
        if len(pfeiler) >= genug:
            break
    b.punkte['landung'] = [list(p) for p in land]
    b.punkte['pfeiler'] = [list(p) for p in pfeiler]
    for i, felder in enumerate(zonen):
        m = np.zeros((2 * r + 1, 2 * r + 1), bool)
        for x, z in felder:
            m[x + r, z + r] = True
        b.zonen['pfeiler%d' % i] = m
    flur = np.zeros((2 * r + 1, 2 * r + 1), bool)
    for x, y, z in zellen:
        if y == 1 and math.hypot(x, z) < 44:
            flur[x + r, z + r] = True
    b.zonen['flur'] = flur
    ebenen = {}
    for p in land:
        ebenen[p[1]] = ebenen.get(p[1], 0) + 1
    print('%-14s Landeplaetze je Hoehe %s, Pfeiler %s' % (b.name, ebenen, pfeiler))
    return [] if len(pfeiler) >= 3 and len(land) >= 15 else ['nur %d Pfeiler und %d Landeplaetze' % (len(pfeiler), len(land))]
