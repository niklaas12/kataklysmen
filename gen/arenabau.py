"""Baukasten fuer die Arenen (gen/arena_<boss>.py): Bloecke in ein Raster setzen, Material mischen, als Vorlage speichern.

Koordinaten: x nach Osten, z nach Sueden, y nach oben. 0 0 0 ist die Mitte des Bodens, Spieler stehen auf y = 1.
Sie kommen im Norden an (z negativ) und schauen nach Sueden: Hinter dem Boss (z positiv, Winkel 90) steht das Ziel des Blicks.
Winkel in Grad: 0 = Osten, 90 = Sueden, 180 = Westen, 270 = Norden (Eingang).
"""
import gzip
import json
import math
import os
import re
import struct
import zipfile

import numpy as np

HIER = os.path.dirname(os.path.abspath(__file__))
ZIEL = os.path.join(HIER, '..', 'mod', 'src', 'main', 'resources', 'data', 'kataklysmen', 'structure', 'arena')
PLAENE = os.path.join(HIER, '..', 'mod', 'src', 'main', 'resources', 'data', 'kataklysmen', 'arena_plan')
SPIEL = os.path.join(HIER, '..', 'mod', 'build', 'moddev', 'artifacts', 'neoforge-21.1.268-client-extra-aka-minecraft-resources.jar')
DATEN_VERSION = 3955  # 1.21.1
# Diese Bloecke duerfen auf dem Kampfplatz stehen: keine oder kaum Kollision, oder dort gewollt
FLACH = {'light', 'bell', 'campfire', 'snow', 'short_grass', 'fern', 'pink_petals', 'moss_carpet', 'barrier'}

# Woran man vorbei- oder hindurchgehen kann (Teile des Namens), fuer die unsichtbare Wand
DURCHLASS = ('light[', 'snow[', 'petals', 'grass[', 'short_grass', 'fern', 'vines', 'blossom', 'candle', 'chain', 'azalea[', 'tulip', 'allium', 'lily_of', 'lantern', 'bars', 'pane')


def runde(v):
    """Wie Math.round in Java (0,5 nach oben), damit Marker genau dort liegen, wo der Mod rechnet."""
    return int(math.floor(v + 0.5))


def weich(v, a, b):
    """0 bis a, 1 ab b, dazwischen weich."""
    t = np.clip((np.asarray(v, float) - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def rausch(x, y, z, skala, saat=0):
    """Weiches Rauschen 0-1 (Wertrauschen, dreilinear)."""
    x, y, z = (np.asarray(v, float) / skala for v in np.broadcast_arrays(x, y, z))
    xi, yi, zi = (np.floor(v).astype(np.int64) for v in (x, y, z))
    u, v, w = (t * t * (3 - 2 * t) for t in (x - xi, y - yi, z - zi))

    def h(i, j, k):
        n = (i * 374761393 + j * 668265263 + k * 1440662683 + saat * 1274126177) & 0xffffffff
        n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
        n = ((n ^ (n >> 16)) * 2246822519) & 0xffffffff
        return ((n ^ (n >> 13)) & 0xffff) / 65535.0
    a = [[h(xi + i, yi + j, zi) * (1 - w) + h(xi + i, yi + j, zi + 1) * w for j in (0, 1)] for i in (0, 1)]
    b = [a[i][0] * (1 - v) + a[i][1] * v for i in (0, 1)]
    return b[0] * (1 - u) + b[1] * u


def rausch2(x, y, z, skala, saat=0):
    """Zwei Lagen Rauschen: grobe Form und feine Unruhe."""
    return 0.68 * rausch(x, y, z, skala, saat) + 0.32 * rausch(x, y, z, skala / 2.7, saat + 91)


def naechste(X, Z, kx, kz):
    """Zellenmuster: je Stelle Nummer der naechsten Zellmitte und Abstand zur Naht (0 = genau zwischen zwei Zellen).
    Zeilenweise gerechnet, damit auch grosse Arenen wenig Speicher brauchen."""
    nr, naht = np.empty(X.shape, int), np.empty(X.shape)
    for i in range(X.shape[0]):
        ab = np.hypot(X[i][:, None] - kx, Z[i][:, None] - kz)
        zwei = np.partition(ab, 1, axis=1)[:, :2]
        nr[i], naht[i] = np.argmin(ab, axis=1), zwei[:, 1] - zwei[:, 0]
    return nr, naht


class Mix:
    """Mischt Bloecke in Flecken: Teile (Block, Gewicht) in der Reihenfolge, in der sie aneinandergrenzen sollen."""

    def __init__(self, *teile, skala=5.0, fein=0.4, saat=1):
        self.bloecke = [t[0] for t in teile]
        g = np.array([t[1] for t in teile], float)
        self.grenzen = np.cumsum(g) / g.sum()
        self.skala, self.fein, self.saat = skala, fein, saat

    def ids(self, b, x, y, z):
        n = len(x)
        zufall = b.zufall.random(n)
        if n < 30:
            r = zufall
        else:
            v = (1 - self.fein) * rausch(x, y, z, self.skala, self.saat) + self.fein * zufall
            r = np.empty(n)
            r[np.argsort(v)] = (np.arange(n) + 0.5) / n
        return np.array([b.id(s) for s in self.bloecke])[np.minimum(np.searchsorted(self.grenzen, r), len(self.bloecke) - 1)]


class Verlauf:
    """Farbverlauf nach der Hoehe: bloecke von unten (y0) nach oben (y1), streu = wie unruhig die Grenzen sind."""

    def __init__(self, y0, y1, *bloecke, streu=0.35, skala=4.0, saat=5):
        self.y0, self.y1, self.bloecke, self.streu, self.skala, self.saat = y0, y1, bloecke, streu, skala, saat

    def ids(self, b, x, y, z):
        t = (y - self.y0) / max(1e-6, self.y1 - self.y0) + (0.75 * rausch(x, y, z, self.skala, self.saat) + 0.25 * b.zufall.random(len(x)) - 0.5) * self.streu * 2
        i = np.clip((t * len(self.bloecke)).astype(int), 0, len(self.bloecke) - 1)
        return np.array([b.id(s) for s in self.bloecke])[i]


class Nach:
    """Block, der sich je Zelle nach dem Winkel um cx, cz ausrichtet: {aus} und {ein} = Himmelsrichtung nach aussen
    und innen, {achse} = Achse dorthin, {quer} = Achse entlang der Rundung."""
    AUS = ('east', 'south', 'west', 'north')

    def __init__(self, muster, cx=0.0, cz=0.0):
        self.muster, self.cx, self.cz = muster, cx, cz

    def ids(self, b, x, y, z):
        w = np.degrees(np.arctan2(z - self.cz, x - self.cx)) % 360
        r = (((w + 45) % 360) // 90).astype(int)
        t = [self.muster.format(aus=self.AUS[i], ein=self.AUS[(i + 2) % 4], achse='xz'[i % 2], quer='zx'[i % 2]) for i in range(4)]
        return np.array([b.id(s) for s in t])[r]


class Bau:
    def __init__(self, name, r, unten, oben, saat=1):
        self.name, self.r, self.unten, self.oben = name, r, unten, oben
        n = 2 * r + 1
        self.a = np.zeros((n, oben - unten + 1, n), np.int16)
        self.palette, self.nr = ['air'], {'air': 0}
        self.X, self.Z = np.meshgrid(np.arange(-r, r + 1), np.arange(-r, r + 1), indexing='ij')
        self.D = np.hypot(self.X, self.Z)
        self.W = np.degrees(np.arctan2(self.Z, self.X)) % 360
        self.zufall = np.random.default_rng(saat)
        self.saat = saat
        # Fuer den Mod (arena/ArenaPlan): punkte {Name: [(x, y, z)]}, kaesten {Name: [(x0, y0, z0, x1, y1, z1)]}, zonen {Name: 2D-Maske}
        self.punkte, self.kaesten, self.zonen = {}, {}, {}

    # ---------------------------------------------------------------- Setzen

    def id(self, s):
        if s not in self.nr:
            self.nr[s] = len(self.palette)
            self.palette.append(s)
        return self.nr[s]

    def _ids(self, mat, x, y, z):
        return mat.ids(self, x, y, z) if hasattr(mat, 'ids') else np.full(len(x), self.id(mat))

    def fuell(self, x, y, z, mat, nur=None):
        """Setzt Zellen. nur: None = ueberschreiben, 'luft' = nur in freie Zellen, 'fest' = nur vorhandene Bloecke tauschen."""
        x, y, z = (np.atleast_1d(np.asarray(v)).astype(int).ravel() for v in np.broadcast_arrays(x, y, z))
        ok = (np.abs(x) <= self.r) & (np.abs(z) <= self.r) & (y >= self.unten) & (y <= self.oben)
        x, y, z = x[ok], y[ok], z[ok]
        if len(x) == 0:
            return
        i = (x + self.r, y - self.unten, z + self.r)
        if nur:
            da = self.a[i] != 0
            k = da if nur == 'fest' else ~da
            x, y, z = x[k], y[k], z[k]
            if len(x) == 0:
                return
            i = (x + self.r, y - self.unten, z + self.r)
        self.a[i] = self._ids(mat, x, y, z)

    def block(self, x, y, z, mat, nur=None):
        self.fuell([runde(x)], [runde(y)], [runde(z)], mat, nur)

    def da(self, x, y, z):
        if abs(x) > self.r or abs(z) > self.r or not self.unten <= y <= self.oben:
            return 'air'
        return self.palette[self.a[x + self.r, y - self.unten, z + self.r]]

    def schicht(self, y, maske, mat, nur=None):
        """Eine Lage: alle Zellen, fuer die die 2D-Maske gilt."""
        self.fuell(self.X[maske], y, self.Z[maske], mat, nur)

    def turm(self, y0, y1, maske, mat, nur=None):
        """Maske von y0 bis y1 hochgezogen (Mischungen wirken ueber alle Lagen zusammen)."""
        if y1 < y0:
            return
        x, z = self.X[maske], self.Z[maske]
        n = y1 - y0 + 1
        self.fuell(np.tile(x, n), np.repeat(np.arange(y0, y1 + 1), len(x)), np.tile(z, n), mat, nur)

    def raum(self, y0, y1, fkt, mat, nur=None):
        """fkt(y) liefert je Lage die Maske."""
        xs, ys, zs = [], [], []
        for y in range(y0, y1 + 1):
            m = fkt(y)
            xs.append(self.X[m])
            zs.append(self.Z[m])
            ys.append(np.full(int(m.sum()), y))
        self.fuell(np.concatenate(xs), np.concatenate(ys), np.concatenate(zs), mat, nur)

    def quader(self, x0, y0, z0, x1, y1, z1, mat, nur=None):
        x, y, z = np.meshgrid(np.arange(min(x0, x1), max(x0, x1) + 1), np.arange(min(y0, y1), max(y0, y1) + 1), np.arange(min(z0, z1), max(z0, z1) + 1), indexing='ij')
        self.fuell(x.ravel(), y.ravel(), z.ravel(), mat, nur)

    def ellipse(self, c, r, mat, nur=None, rauh=0.0, schale=None, loch=0.0, saat=0, skala=3.5):
        """Ellipsoid um c. rauh = wellige Oberflaeche, schale = nur eine Haut dieser Dicke, loch = Anteil fehlender Zellen."""
        cx, cy, cz = c
        rx, ry, rz = (r, r, r) if np.isscalar(r) else r
        g = [np.arange(math.floor(m - q - 1), math.ceil(m + q + 1) + 1) for m, q in ((cx, rx), (cy, ry), (cz, rz))]
        x, y, z = (v.ravel() for v in np.meshgrid(*g, indexing='ij'))
        d = np.sqrt(((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2)
        if rauh:
            d = d + (rausch(x, y, z, skala, self.saat + saat) - 0.5) * rauh * 2
        k = d <= 1
        if schale:
            k &= d >= 1 - schale / min(rx, ry, rz)
        if loch:
            k &= self.zufall.random(len(x)) >= loch
        self.fuell(x[k], y[k], z[k], mat, nur)

    def ast(self, punkte, radien, mat, nur=None, schritte=None):
        """Zieht einen runden Strang durch die Punkte (weiche Kurve), Radien werden mitgefuehrt."""
        p = kurve(np.array(punkte, float), schritte)
        r = np.interp(np.linspace(0, 1, len(p)), np.linspace(0, 1, len(radien)), radien)
        zellen = set()
        for (x, y, z), q in zip(p, r):
            k = math.ceil(q)
            for i in range(-k, k + 1):
                for j in range(-k, k + 1):
                    for l in range(-k, k + 1):
                        cx, cy, cz = runde(x) + i, runde(y) + j, runde(z) + l
                        if (cx - x) ** 2 + (cy - y) ** 2 + (cz - z) ** 2 <= max(q, 0.45) ** 2 + 0.05 or (i == j == l == 0):
                            zellen.add((cx, cy, cz))
        if zellen:
            c = np.array(sorted(zellen))
            self.fuell(c[:, 0], c[:, 1], c[:, 2], mat, nur)
        return p

    def linie(self, p, q, mat, nur=None):
        """Gerade aus einzelnen Bloecken."""
        p, q = np.array(p, float), np.array(q, float)
        n = int(np.abs(q - p).max()) + 1
        t = np.linspace(0, 1, n)[:, None]
        c = np.unique(np.floor(p + (q - p) * t + 0.5).astype(int), axis=0)
        self.fuell(c[:, 0], c[:, 1], c[:, 2], mat, nur)

    def bild(self, zeilen, farben, ort, nur=None):
        """Pixelbild: zeilen von oben nach unten, ort(spalte, zeile von unten) liefert x, y, z. Punkt und Leerzeichen bleiben frei."""
        h = len(zeilen)
        for i, z in enumerate(zeilen):
            for j, c in enumerate(z):
                if c not in '. ':
                    self.block(*ort(j, h - 1 - i), farben[c], nur)

    def gelaende(self, maske, H, mat, grund=None, dicke=2, umgebung=None):
        """Huegel: Saeulen bis H, aber nur so tief, wie man sie von den Nachbarn aus sieht. grund = unterste Lage,
        umgebung = Hoehen der Nachbarn ausserhalb der Maske (sonst gelten sie als leer)."""
        U = np.where(maske, np.floor(H), self.unten - 1 if umgebung is None else np.floor(umgebung)).astype(int)
        H = np.floor(H).astype(int)
        t = np.pad(U, 1, constant_values=10 ** 6)
        nb = np.minimum.reduce([t[:-2, 1:-1], t[2:, 1:-1], t[1:-1, :-2], t[1:-1, 2:]])
        ab = np.minimum(nb + 1, H - dicke + 1)
        ab = np.maximum(ab, self.unten if grund is None else grund)
        x, z, h, u = self.X[maske], self.Z[maske], H[maske], ab[maske]
        n = np.maximum(h - u + 1, 0)
        xs, zs = np.repeat(x, n), np.repeat(z, n)
        ys = np.concatenate([np.arange(a, b + 1) for a, b in zip(u, h)]) if len(x) else np.array([], int)
        self.fuell(xs, ys, zs, mat)

    def leeren(self, maske, y0, y1):
        self.a[:, y0 - self.unten:y1 - self.unten + 1, :][np.repeat(maske[:, None, :], y1 - y0 + 1, axis=1)] = 0

    def oben_auf(self, maske, bis=None):
        """Hoechster Block je Spalte: Arrays x, y, z (nur Spalten mit Bloecken)."""
        a = self.a if bis is None else self.a[:, :bis - self.unten + 1, :]
        da = a != 0
        h = a.shape[1] - 1 - np.argmax(da[:, ::-1, :], axis=1) + self.unten
        k = maske & da.any(axis=1)
        return self.X[k], h[k], self.Z[k]

    def barriere(self, innen, aussen, y0, y1):
        """Unsichtbare Wand rund um den Kampfplatz: Niemand klettert in die Kulisse. Ihr aeusserer Ring ist lueckenlos, dort
        weicht alles, wodurch man gehen kann (Pflanzen, Schnee, Kerzen)."""
        self.turm(y0, y1, (self.D > innen) & (self.D <= aussen), 'barrier', 'luft')
        ids = [i for i, s in enumerate(self.palette) if i and any(t in s for t in DURCHLASS)]
        ring = (self.D > aussen - 1.15) & (self.D <= aussen)
        teil = self.a[:, y0 - self.unten:y1 - self.unten + 1, :]
        teil[np.isin(teil, ids) & ring[:, None, :]] = self.id('barrier')

    def wand(self, maske, y0, y1, deckel=True):
        """Unsichtbare Wand um eine beliebige Flaeche, oben mit Deckel (auch Fliegende bleiben drin). Rundum lueckenlos: Was man
        durchqueren kann (Pflanzen, Ketten), weicht ihr."""
        m = np.pad(maske, 1)
        nah = np.zeros_like(m)
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                nah |= np.roll(np.roll(m, i, 0), j, 1)
        ring = nah[1:-1, 1:-1] & ~maske
        self.turm(y0, y1, ring, 'barrier', 'luft')
        ids = [i for i, s in enumerate(self.palette) if i and any(t in s for t in DURCHLASS)]
        teil = self.a[:, y0 - self.unten:y1 - self.unten + 1, :]
        teil[np.isin(teil, ids) & ring[:, None, :]] = self.id('barrier')
        if deckel:
            self.schicht(y1, maske, 'barrier', 'luft')
        return ring

    def begehbar(self, start, maske, duesen=(), fall=11):
        """Wohin kommt man zu Fuss (ein Block hoch, Spruenge ueber eine Luecke, hoechstens fall Bloecke tief, Duesen nach oben)?
        Zurueck: Menge der Stellen (x, y, z), an denen man steht und von denen man wieder zum Start kommt, und die Sackgassen."""
        n = [s.split('[')[0] for s in self.palette]
        weich = np.array([s in FLACH and s not in ('bell', 'campfire', 'barrier') or s in ('air', 'water') or any(t in s + '[' for t in ('light[', 'petals', 'fern', 'vines', 'blossom', 'candle', 'tulip', 'torch', 'carpet', 'button', 'sign', 'banner', 'vine[', 'rail'))
                          for s in n])
        lava = np.array([s == 'lava' for s in n])
        frei, fest = weich[self.a], ~weich[self.a] & ~lava[self.a]
        X = self.r
        steht = np.zeros_like(frei)
        steht[:, 1:-1, :] = fest[:, :-2, :] & frei[:, 1:-1, :] & frei[:, 2:, :]
        steht &= maske[:, None, :]
        h = steht.shape[1]
        alle = set(zip(*(v.tolist() for v in np.nonzero(steht))))
        ziel = {(x + X, z + X): y for x, z, y in duesen}
        self.sprung = {}                                                  # so viele Bloecke hoeher kommt man mit jeder Duese

        def bahn(x, z, i, j, u):
            """Kommt man auf Hoehe u waagrecht von (x, z) um (i, j) weiter?"""
            n = max(abs(i), abs(j))
            return all(frei[runde(x + i * k / n), u, runde(z + j * k / n)] and frei[runde(x + i * k / n), u + 1, runde(z + j * k / n)] for k in range(1, n + 1))

        def kanten(p):
            x, y, z = p
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                for weit in (1, 2, 3):                                   # 2, 3: Sprung ueber eine Luecke
                    qx, qz = x + dx * weit, z + dz * weit
                    if not (0 <= qx < steht.shape[0] and 0 <= qz < steht.shape[2]) or not maske[qx, qz]:
                        break
                    if (qx, y + 1, qz) in alle and y + 2 < h and frei[x, y + 2, z] and weit < 3:
                        yield qx, y + 1, qz
                    for t in range(y, max(0, y - fall) - 1, -1):
                        if (qx, t, qz) in alle:
                            yield qx, t, qz
                            break
                        if not frei[qx, t, qz]:
                            break
                    if not (frei[qx, y, qz] and y + 1 < h and frei[qx, y + 1, qz]):
                        break
            if (x, z) in ziel:                                            # Duese: landet auf jeder Kante ringsum, zu der er freie Bahn hat
                oben = y
                while oben < min(ziel[x, z] - self.unten, h - 2) and frei[x, oben + 2, z]:
                    oben += 1
                for i in range(-4, 5):
                    for j in range(-4, 5):
                        for t in range(y + 2, oben + 1):
                            if (x + i, t, z + j) in alle and any(bahn(x, z, i, j, u) for u in range(t, min(oben, t + 3) + 1)):
                                self.sprung[x - X, z - X] = max(self.sprung.get((x - X, z - X), 0), t - y)
                                yield x + i, t, z + j
        s0 = (start[0] + X, start[1] - self.unten, start[2] + X)
        if s0 not in alle:
            return set(), {start}
        vor, rueck, stapel = {s0}, {}, [s0]
        while stapel:
            p = stapel.pop()
            for q in kanten(p):
                rueck.setdefault(q, []).append(p)
                if q not in vor:
                    vor.add(q)
                    stapel.append(q)
        heim, stapel = {s0}, [s0]
        while stapel:
            for q in rueck.get(stapel.pop(), ()):
                if q not in heim:
                    heim.add(q)
                    stapel.append(q)
        welt = lambda m: {(x - X, y + self.unten, z - X) for x, y, z in m}
        return welt(heim), welt(vor - heim)

    def fallen_fuellen(self, start, maske, duesen, mat, fall=11):
        """Winkel, aus denen man nicht mehr herauskaeme (raue Hoehlenwaende), werden zugesetzt. Zurueck: Zahl der gefuellten Stellen."""
        n = 0
        for _ in range(8):
            falle = self.begehbar(start, maske, duesen, fall)[1] - {start}
            if not falle or len(falle) > 60:
                break
            for x, y, z in falle:
                self.block(x, y, z, mat)
            n += len(falle)
        return n

    def pruefe_wege(self, start, maske, ziele, duesen=(), fall=11, nutzlos=()):
        """Fehlerliste: Kommt man zu allen Zielen und von ueberall wieder weg, und hebt jede Duese auf eine hoehere Kante (ausser denen in nutzlos)?"""
        gut, falle = self.begehbar(start, maske, duesen, fall)
        self.gut = gut
        out = []
        for name, orte in ziele.items():
            for x, y, z in orte:
                if not any((math.floor(x) + i, runde(y), math.floor(z) + j) in gut for i in (-1, 0, 1) for j in (-1, 0, 1)):
                    out.append('%s bei %s nicht erreichbar' % (name, (x, y, z)))
        if len(falle) > 0:
            out.append('%d Stellen ohne Rueckweg, z. B. %s' % (len(falle), sorted(falle)[:3]))
        for x, z, _ in duesen:
            if self.sprung.get((x, z), 0) < 4 and (x, z) not in nutzlos:
                out.append('Duese bei %s %s wirft an eine Decke oder ins Leere' % (x, z))
        ebenen = {}
        for _, y, _ in gut:
            ebenen[y] = ebenen.get(y, 0) + 1
        self.ebenen = {y: k for y, k in sorted(ebenen.items()) if k >= 12}
        return out

    def leer3(self):
        """Leere 3D-Maske in der Form des Rasters, fuer hohl()."""
        return np.zeros(self.a.shape, bool)

    def raum3(self, m, y0, y1, fkt):
        """Traegt je Lage y die 2D-Maske fkt(y) in eine 3D-Maske ein."""
        for y in range(max(y0, self.unten), min(y1, self.oben) + 1):
            m[:, y - self.unten, :] |= fkt(y)
        return m

    def hohl(self, frei, mat, dicke=2, bis=-1):
        """Hohlraum im Untergrund (Spalte, Grotte, Gang): Rundum entsteht Fels in dicke Lagen, hoechstens bis zur Hoehe bis, innen ist
        alles frei. So gibt es unter dem Boden nur, was man auch sieht."""
        h = frei.copy()
        for _ in range(dicke):
            p = np.pad(h, 1)
            h = p[1:-1, 1:-1, 1:-1] | p[:-2, 1:-1, 1:-1] | p[2:, 1:-1, 1:-1] | p[1:-1, :-2, 1:-1] | p[1:-1, 2:, 1:-1] | p[1:-1, 1:-1, :-2] | p[1:-1, 1:-1, 2:]
        h &= ~frei
        h[:, bis - self.unten + 1:, :] = False
        x, y, z = np.nonzero(h)
        self.fuell(x - self.r, y + self.unten, z - self.r, mat, 'luft')
        self.a[frei] = 0
        return h

    def freiraeumen(self, radius, hoch, erlaubt=()):
        """Nimmt alles mit Kollision weg, was in den Kampfplatz ragt."""
        ids = [i for i, s in enumerate(self.palette) if i and s.split('[')[0] not in FLACH and s.split('[')[0] not in erlaubt]
        teil = self.a[:, 1 - self.unten:hoch + 1 - self.unten, :]
        teil[np.isin(teil, ids) & (self.D <= radius)[:, None, :]] = 0

    def gong(self, z, x=0, y=1):
        self.block(x, y, z, 'bell[attachment=floor,facing=south]')

    # ---------------------------------------------------------------- Pruefen und Speichern

    def zaehle(self, *namen):
        """Alle Zellen mit einem dieser Bloecke: Liste (x, y, z)."""
        ids = [i for i, s in enumerate(self.palette) if s.split('[')[0] in namen]
        x, y, z = np.nonzero(np.isin(self.a, ids) & (self.a != 0))
        return list(zip((x - self.r).tolist(), (y + self.unten).tolist(), (z - self.r).tolist()))

    def frei(self, radius, hoch, erlaubt=(), boden=True):
        """Meldet Loecher im Boden und Bloecke mit Kollision ueber dem Kampfplatz."""
        flach = FLACH | {'air', *erlaubt}
        out = []
        m = self.D <= radius
        for x, z in zip(self.X[m], self.Z[m]):
            if boden and self.da(x, 0, z) == 'air':
                out.append('Loch im Boden bei %d %d' % (x, z))
            for y in range(1, hoch + 1):
                s = self.da(x, y, z).split('[')[0]
                if s not in flach:
                    out.append('%s im Kampfplatz bei %d %d %d' % (s, x, y, z))
        return out

    def speichern(self, ordner=ZIEL):
        benutzt = np.unique(self.a)
        benutzt = benutzt[benutzt != 0]
        fehler = pruefe_namen([self.palette[i] for i in benutzt])
        if fehler:
            raise SystemExit('%s: %s' % (self.name, '; '.join(fehler)))
        neu = np.zeros(len(self.palette), int)
        neu[benutzt] = np.arange(len(benutzt))
        y, x, z = np.nonzero(self.a.transpose(1, 0, 2))
        st = neu[self.a[x, y, z]]
        # Je Block ein Compound: pos (Liste aus drei Ints), state (Int), Ende
        kopf = b'\x09' + _s('pos') + b'\x03' + struct.pack('>i', 3)
        mitte = b'\x03' + _s('state')
        teil = np.zeros(len(x), dtype=[('k', 'S%d' % len(kopf)), ('p', '>i4', 3), ('m', 'S%d' % len(mitte)), ('s', '>i4'), ('e', 'u1')])
        roh = np.frombuffer(teil.tobytes(), np.uint8).reshape(len(x), -1).copy()
        o = 0
        for wert, breite in ((np.frombuffer(kopf, np.uint8), len(kopf)), (np.stack([x, y, z], 1).astype('>i4').view(np.uint8).reshape(len(x), 12), 12),
                             (np.frombuffer(mitte, np.uint8), len(mitte)), (st.astype('>i4').view(np.uint8).reshape(len(x), 4), 4), (np.zeros(1, np.uint8), 1)):
            roh[:, o:o + breite] = wert
            o += breite
        pal = b''.join(_zustand(self.palette[i]) for i in benutzt)
        d = b'\x0a\x00\x00' + b'\x03' + _s('DataVersion') + struct.pack('>i', DATEN_VERSION)
        d += b'\x09' + _s('size') + b'\x03' + struct.pack('>iiii', 3, *self.a.shape)
        d += b'\x09' + _s('entities') + b'\x00' + struct.pack('>i', 0)
        d += b'\x09' + _s('palette') + b'\x0a' + struct.pack('>i', len(benutzt)) + pal
        d += b'\x09' + _s('blocks') + b'\x0a' + struct.pack('>i', len(x)) + roh.tobytes() + b'\x00'
        os.makedirs(ordner, exist_ok=True)
        pfad = os.path.join(ordner, self.name + '.nbt')
        with open(pfad, 'wb') as f:
            f.write(gzip.compress(d, 9, mtime=0))
        if self.punkte:
            os.makedirs(PLAENE, exist_ok=True)
            zonen = {}
            for k, m in self.zonen.items():
                # je Zeile (z) Laeufe von - bis, das ist klein und auch in Java schnell gelesen
                lauf = []
                for j in np.nonzero(m.any(axis=0))[0]:
                    i = np.flatnonzero(np.diff(np.concatenate([[0], m[:, j].astype(int), [0]])))
                    lauf += [[int(a) - self.r, int(e) - 1 - self.r, int(j) - self.r] for a, e in zip(i[::2], i[1::2])]
                zonen[k] = lauf
            with open(os.path.join(PLAENE, self.name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
                json.dump({'punkte': self.punkte, 'kaesten': self.kaesten, 'zonen': zonen}, f, separators=(',', ':'))
                f.write('\n')
        return '%-14s %6d Bloecke, %3d Sorten, %d x %d x %d, %d KB' % (self.name, len(x), len({self.palette[i].split('[')[0] for i in benutzt}), *self.a.shape, os.path.getsize(pfad) // 1024)


def kurve(p, schritte=None):
    """Weiche Kurve durch alle Punkte (Catmull-Rom), dicht genug fuer einzelne Bloecke."""
    if len(p) == 2:
        n = schritte or max(2, int(np.linalg.norm(p[1] - p[0]) * 2))
        return p[0] + (p[1] - p[0]) * np.linspace(0, 1, n)[:, None]
    q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(q) - 2):
        a, b, c, d = q[i - 1:i + 3]
        n = schritte or max(2, int(np.linalg.norm(c - b) * 2))
        t = np.linspace(0, 1, n, endpoint=i == len(q) - 3)[:, None]
        out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3))
    return np.vstack(out)


def _s(t):
    b = t.encode()
    return struct.pack('>H', len(b)) + b


def zerlege(s):
    m = re.fullmatch(r'([a-z0-9_:]+)(?:\[(.*)\])?', s)
    if not m:
        raise ValueError('Block nicht lesbar: ' + s)
    return m.group(1), dict(p.split('=') for p in m.group(2).split(',')) if m.group(2) else {}


def _zustand(s):
    n, e = zerlege(s)
    d = b'\x08' + _s('Name') + _s(n if ':' in n else 'minecraft:' + n)
    if e:
        d += b'\x0a' + _s('Properties') + b''.join(b'\x08' + _s(k) + _s(v) for k, v in e.items()) + b'\x00'
    return d + b'\x00'


_ZUSTAENDE = {}


def pruefe_namen(liste):
    """Gibt es Block und Eigenschaften wirklich? (Blockstates des Spiels)"""
    # Diese Eigenschaften aendern das Aussehen nicht und stehen deshalb nicht in den Blockstates
    still = {'waterlogged', 'persistent', 'distance', 'signal_fire', 'level', 'attachment', 'lit', 'powered', 'age', 'note', 'instrument', 'tilt', 'facing', 'axis', 'honey_level'}
    if not _ZUSTAENDE:
        with zipfile.ZipFile(SPIEL) as z:
            for n in z.namelist():
                if n.startswith('assets/minecraft/blockstates/'):
                    _ZUSTAENDE[os.path.basename(n)[:-5]] = z.read(n).decode()
    out = []
    for s in liste:
        n, e = zerlege(s)
        t = _ZUSTAENDE.get(n.replace('minecraft:', ''))
        if t is None:
            out.append('Block unbekannt: ' + n)
            continue
        for k, v in e.items():
            if k in still:
                continue
            if not re.search(r'%s=%s\b' % (k, v), t) and not re.search(r'"%s":\s*"[^"]*\b%s\b' % (k, v), t):
                out.append('Eigenschaft unbekannt: %s in %s' % (k + '=' + v, s))
    return out
