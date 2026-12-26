"""Kleiner Modellbauer fuer GeckoLib (Bedrock-Geometrie 1.12.0): Knochen, Quader, Box-UV, gemalte Texturen.

Ein Modell besteht aus Knochen mit Quadern. Jeder Quader hat ein Material (eine Funktion, die je Pixel einer
Flaeche die Farbe liefert). bauen() verteilt die UVs (Box-UV, Regalpackung), schreibt geo/entity/<name>.geo.json und
je Variante textures/entity/<textur>.png plus <textur>_glowmask.png (GeckoLib AutoGlowingGeoLayer: was dort deckend
ist, leuchtet mit voller Helligkeit).

Material-Signatur: mat(f) -> (r, g, b) | (r, g, b, a) | (r, g, b, a, glow) | None
  f.seite: 'oben' 'unten' 'vorn' (Norden, -z) 'hinten' 'links' 'rechts'
  f.x, f.y: Pixel in der Flaeche (y = 0 oben), f.w, f.h: Groesse der Flaeche
  f.q: der Quader (q.param = Zusatzwerte), f.v: Variante (dict), f.n(...) Rauschen, f.r: Zufall je Quader
  glow 0..1: Anteil, der in die Leuchtmaske geht
"""
import json
import math
import os
import random

from PIL import Image

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")


def mische(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def hell(c, k):
    return tuple(max(0, min(255, int(round(v * k)))) for v in c[:3])


def _hash(*w):
    h = 2166136261
    for v in w:
        h = ((h ^ (int(v) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 0x5bd1e995) & 0xFFFFFFFF
    return (h ^ (h >> 15)) / 4294967295.0


def wert_rauschen(x, y, skala, seed):
    """Glattes Wert-Rauschen 0..1."""
    xs, ys = x / skala, y / skala
    x0, y0 = math.floor(xs), math.floor(ys)
    fx, fy = xs - x0, ys - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = _hash(x0, y0, seed)
    b = _hash(x0 + 1, y0, seed)
    c = _hash(x0, y0 + 1, seed)
    d = _hash(x0 + 1, y0 + 1, seed)
    return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy


def zellen(x, y, skala, seed):
    """Voronoi: (Abstand zum naechsten Punkt, Abstand zur Kante) in Zellgroessen."""
    xs, ys = x / skala, y / skala
    xi, yi = math.floor(xs), math.floor(ys)
    d1 = d2 = 9.0
    for j in (-1, 0, 1):
        for i in (-1, 0, 1):
            px = xi + i + _hash(xi + i, yi + j, seed)
            py = yi + j + _hash(xi + i, yi + j, seed + 7)
            d = math.hypot(px - xs, py - ys)
            if d < d1:
                d1, d2 = d, d1
            elif d < d2:
                d2 = d
    return d1, d2 - d1


class Flaeche:
    __slots__ = ("seite", "x", "y", "w", "h", "q", "v", "r", "gx", "gy")

    def n(self, skala=3.0, kanal=0):
        """Rauschen in Flaechen-Koordinaten (je Quader und Seite anders)."""
        return wert_rauschen(self.gx + self.x, self.gy + self.y, skala, self.q.seed + kanal * 101)

    def z(self, skala=4.0, kanal=0):
        return zellen(self.gx + self.x, self.gy + self.y, skala, self.q.seed + kanal * 131)

    def rand(self):
        """Abstand zum naechsten Rand der Flaeche in Pixeln."""
        return min(self.x, self.y, self.w - 1 - self.x, self.h - 1 - self.y)

    def zufall(self, kanal=0):
        return _hash(self.gx + self.x, self.gy + self.y, self.q.seed + kanal * 977)


class Quader:
    def __init__(self, knochen, origin, size, mat, rotation=None, pivot=None, inflate=0.0, mirror=False, **param):
        self.knochen = knochen
        self.origin = [float(v) for v in origin]
        self.size = [int(v) for v in size]
        self.mat = mat
        self.rotation = rotation
        self.pivot = pivot
        self.inflate = inflate
        self.mirror = mirror
        self.param = param
        self.uv = (0, 0)
        self.seed = 0

    def uv_groesse(self):
        w, h, d = self.size
        return 2 * (w + d), d + h


class Knochen:
    def __init__(self, modell, name, parent, pivot, rotation):
        self.modell = modell
        self.name = name
        self.parent = parent
        self.pivot = [float(v) for v in pivot]
        self.rotation = rotation
        self.quader = []

    def q(self, origin, size, mat, **kw):
        q = Quader(self, origin, size, mat, **kw)
        q.seed = len(self.modell.alle_quader()) * 7919 + 13
        self.quader.append(q)
        return q


class Modell:
    def __init__(self, name, breite=256, bounds=(4, 6, 3.0)):
        self.name = name
        self.breite = breite
        self.bounds = bounds
        self.knochen = []

    def k(self, name, parent=None, pivot=(0, 0, 0), rotation=None):
        b = Knochen(self, name, parent, pivot, rotation)
        self.knochen.append(b)
        return b

    def alle_quader(self):
        return [q for b in self.knochen for q in b.quader]

    def packen(self):
        qs = sorted(self.alle_quader(), key=lambda q: (-q.uv_groesse()[1], -q.uv_groesse()[0]))
        x = y = zeile = 0
        for q in qs:
            w, h = q.uv_groesse()
            if w > self.breite:
                raise ValueError("Quader zu breit fuer die Textur: %s" % (q.size,))
            if x + w > self.breite:
                x, y, zeile = 0, y + zeile, 0
            q.uv = (x, y)
            x += w
            zeile = max(zeile, h)
        hoehe = y + zeile
        p = 16
        while p < hoehe:
            p *= 2
        self.hoehe = max(p, 16)

    def geo(self):
        bones = []
        for b in self.knochen:
            d = {"name": b.name, "pivot": b.pivot}
            if b.parent:
                d["parent"] = b.parent
            if b.rotation:
                d["rotation"] = b.rotation
            cubes = []
            for q in b.quader:
                c = {"origin": q.origin, "size": q.size, "uv": list(q.uv)}
                if q.inflate:
                    c["inflate"] = q.inflate
                if q.rotation:
                    c["rotation"] = q.rotation
                    c["pivot"] = q.pivot or [q.origin[i] + q.size[i] / 2 for i in range(3)]
                if q.mirror:
                    c["mirror"] = True
                cubes.append(c)
            if cubes:
                d["cubes"] = cubes
            bones.append(d)
        bw, bh, oy = self.bounds
        return {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.name, "texture_width": self.breite, "texture_height": self.hoehe,
                            "visible_bounds_width": bw, "visible_bounds_height": bh, "visible_bounds_offset": [0, oy, 0]},
            "bones": bones}]}

    def malen(self, variante):
        img = Image.new("RGBA", (self.breite, self.hoehe), (0, 0, 0, 0))
        glow = Image.new("RGBA", (self.breite, self.hoehe), (0, 0, 0, 0))
        px, gp = img.load(), glow.load()
        f = Flaeche()
        f.v = variante
        for q in self.alle_quader():
            w, h, d = q.size
            u, v = q.uv
            f.q = q
            f.r = random.Random(q.seed)
            seiten = (("oben", u + d, v, w, d), ("unten", u + d + w, v, w, d), ("rechts", u, v + d, d, h),
                      ("vorn", u + d, v + d, w, h), ("links", u + d + w, v + d, d, h), ("hinten", u + 2 * d + w, v + d, w, h))
            for k, (seite, fu, fv, fw, fh) in enumerate(seiten):
                f.seite, f.w, f.h = seite, fw, fh
                f.gx, f.gy = fu * 3 + k * 1000, fv * 3
                for yy in range(fh):
                    for xx in range(fw):
                        f.x, f.y = xx, yy
                        c = q.mat(f)
                        if c is None:
                            continue
                        a = c[3] if len(c) > 3 else 255
                        if a <= 0:
                            continue
                        px[fu + xx, fv + yy] = (int(c[0]), int(c[1]), int(c[2]), int(a))
                        g = c[4] if len(c) > 4 else 0
                        if g > 0:
                            gp[fu + xx, fv + yy] = (int(c[0]), int(c[1]), int(c[2]), int(255 * min(1.0, g)))
        return img, glow

    def _belegt(self, x, y):
        for q in self.alle_quader():
            w, h, d = q.size
            u, v = q.uv
            if u <= x < u + 2 * (w + d) and v <= y < v + d + h:
                return True
        return False

    def bauen(self, varianten, glowmask=True):
        """varianten: {texturname: dict}. Schreibt Geometrie, Texturen und Leuchtmasken."""
        self.packen()
        with open(os.path.join(ASSETS, "geo", "entity", self.name + ".geo.json"), "w", encoding="utf-8") as fh:
            json.dump(self.geo(), fh, indent=1)
        for name, var in varianten.items():
            img, glow = self.malen(var)
            img.save(os.path.join(ASSETS, "textures", "entity", name + ".png"))
            if glowmask:
                # GeckoLib verlangt mindestens ein Pixel: eines an einer Stelle, die kein Quader nutzt
                if glow.getbbox() is None:
                    ip = img.load()
                    for yy in range(self.hoehe - 1, -1, -1):
                        frei = [xx for xx in range(self.breite - 1, -1, -1) if ip[xx, yy][3] == 0 and not self._belegt(xx, yy)]
                        if frei:
                            glow.putpixel((frei[0], yy), (0, 0, 0, 1))
                            break
                glow.save(os.path.join(ASSETS, "textures", "entity", name + "_glowmask.png"))
        return self


def animationen(name, anim):
    """anim: {kurzname: {"loop": bool, "laenge": s, "knochen": {bone: {"rotation"|"position"|"scale": {zeit: [x,y,z]}}}}}"""
    out = {"format_version": "1.8.0", "animations": {}}
    for kurz, a in anim.items():
        bones = {}
        for b, kanaele in a["knochen"].items():
            bones[b] = {k: {("%.4g" % t if isinstance(t, float) else str(t)): v for t, v in kf.items()} for k, kf in kanaele.items()}
        e = {"animation_length": a["laenge"], "bones": bones}
        if a.get("loop", True):
            e["loop"] = True
        out["animations"]["animation.%s.%s" % (name, kurz)] = e
    with open(os.path.join(ASSETS, "animations", "entity", name + ".animation.json"), "w", encoding="utf-8") as fh:
        json.dump(out, fh, indent=1)


def welle(laenge, schritte, fn):
    """Keyframes {t: fn(phase 0..1)} gleichmaessig, Anfang = Ende (fuer Schleifen)."""
    kf = {}
    for i in range(schritte + 1):
        t = laenge * i / schritte
        kf[round(t, 4)] = [round(v, 3) for v in fn(i / schritte)]
    return kf


def abschnitte(auftritt, wechsel, sterben):
    """Auftritt, Phasenwechsel und Tod eines Bosses (AufgabenBoss.abschnittRegler): je ein dict mit den Kanaelen des
    Wurzelknochens. Nur "root" bewegt sich, die Koerperanimation laeuft weiter, und ein Umbau des Modells aendert hier
    nichts. Laengen wie die Startwerte in der Config (auftrittSek, phasenPauseSekunden, sterbenSek)."""
    return {kurz: {"loop": False, "laenge": laenge,
                   "knochen": {"root": {k: dict(sorted(kf.items())) for k, kf in kanaele.items()}}}
            for kurz, laenge, kanaele in (("auftritt", 4.0, auftritt), ("wechsel", 5.0, wechsel), ("sterben", 5.0, sterben))}


def beben(von, bis, haltung, staerke, takt=0.1):
    """Zittern um eine Haltung [x, y, z] in Grad, von/bis in Sekunden."""
    n = max(1, round((bis - von) / takt))
    return {round(von + (bis - von) * i / n, 3): [haltung[0] + staerke * (0.5, -0.5, -0.5, 0.5)[i % 4], haltung[1],
                                                  haltung[2] + staerke * (1, -1)[i % 2]] for i in range(n + 1)}


def groesse(mitte, kf):
    """Gleichmaessig wachsen oder schrumpfen {Zeit: Faktor} um einen Punkt in der Hoehe mitte statt um die Fuesse."""
    return {"scale": {t: [s, s, s] for t, s in kf.items()},
            "position": {t: [0, round(mitte * (1 - s), 2), 0] for t, s in kf.items()}}


def vorschau(modell, textur, pfad, skala=2):
    """Textur mit Leuchtmaske nebeneinander (zum Ansehen)."""
    b = Image.open(os.path.join(ASSETS, "textures", "entity", textur + ".png"))
    g = Image.open(os.path.join(ASSETS, "textures", "entity", textur + "_glowmask.png"))
    s = Image.new("RGBA", (b.width * 2 + 8, b.height), (60, 60, 70, 255))
    s.paste(b, (0, 0), b)
    s.paste(g, (b.width + 8, 0), g)
    s.resize((s.width * skala, s.height * skala), Image.NEAREST).save(pfad)


def treffer(name, quelle=None):
    """Treffer-Textur: rot getoente Kopie (quelle oder name selbst), Leuchtmaske wird mitkopiert."""
    pfad = os.path.join(ASSETS, "textures", "entity")
    img = Image.open(os.path.join(pfad, (quelle or name) + ".png")).convert("RGBA")
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (min(255, int(r * 0.6 + 120)), int(g * 0.55), int(b * 0.55), a)
    img.save(os.path.join(pfad, name + ".png"))
    if quelle and os.path.exists(os.path.join(pfad, quelle + "_glowmask.png")):
        Image.open(os.path.join(pfad, quelle + "_glowmask.png")).save(os.path.join(pfad, name + "_glowmask.png"))
