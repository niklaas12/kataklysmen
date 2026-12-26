"""Figurenbauer fuer die Bosse: Knochen und Quader, flaechige Texturen mit wenigen Toenen, Animationen mit Gelenken.

Raum: Alles steht so, wie es das Spiel zeigt. Vorn ist -z, oben +y, +x ist die rechte Seite des Wesens, 16 Pixel = 1 Block.
GeckoLib spiegelt x beim Laden, deshalb schreibt export() die Geometrie gespiegelt. Vorschau und Film rechnen wie das Spiel.

Winkel in Grad (x, y, z), sie zaehlen zur Ruhehaltung dazu:
  x: was haengt (Arm, Bein, Umhang), schwingt mit negativen Werten nach vorn; Rumpf und Kopf neigen sich mit positiven nach vorn
  y: positiv dreht nach rechts (+x), z: positiv bewegt einen haengenden rechten Arm nach aussen, einen linken nach innen

Bewegung: Eine Animation (Clip) besteht aus Haltungen zu Zeitpunkten in Ticks (20 je Sekunde). Dazu rechnet der Bauer selbst:
  bein(...)   zwei Gelenke je Bein, die Fuesse bleiben stehen, wo der Clip nichts anderes sagt
  feder(...)  was haengt oder absteht (Schurz, Ranken, Ketten, Wolken), schwingt mit Verzoegerung nach
Alles wird je Tick ausgerechnet und danach ausgeduennt. So gibt es zwischen Film und Spiel keinen Unterschied.

export() schreibt auch data/kataklysmen/takte/<name>.json: Dauer und Marken jedes Clips in Ticks. Der Server liest daraus,
wann ein Angriff trifft (boss/Takt), Bild und Schaden koennen also nicht auseinanderlaufen.
"""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "mod", "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "kataklysmen")
TAKTE = os.path.join(RES, "data", "kataklysmen", "takte")
SEITEN = ("rechts", "vorn", "links", "hinten", "oben", "unten")


# ---------------------------------------------------------------------------------------------- Farben

def rgb(c):
    if isinstance(c, str):
        c = c.lstrip("#")
        return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
    return tuple(c[:3])


def mische(a, b, t):
    a, b = rgb(a), rgb(b)
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def ton(c, k):
    """Heller (k > 0) oder dunkler (k < 0): Licht wird waermer, Schatten kuehler, damit es nicht grau wirkt."""
    c = rgb(c)
    return mische(c, (255, 244, 214), k) if k > 0 else mische(c, (14, 10, 34), -k)


def _hash(x, y, s):
    x, y = np.asarray(x, np.int64), np.asarray(y, np.int64)
    n = (x * 374761393 + y * 668265263 + s * 1274126177) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    n = ((n ^ (n >> 16)) * 2246822519) & 0xffffffff
    return ((n ^ (n >> 13)) & 0xffff) / 65535.0


def rauschen(w, h, skala, saat):
    y, x = np.mgrid[0:h, 0:w]
    u, v = x / skala, y / skala
    i, j = np.floor(u).astype(np.int64), np.floor(v).astype(np.int64)
    a, b = u - i, v - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    o = _hash(i, j, saat) * (1 - a) + _hash(i + 1, j, saat) * a
    n = _hash(i, j + 1, saat) * (1 - a) + _hash(i + 1, j + 1, saat) * a
    return o * (1 - b) + n * b


# ---------------------------------------------------------------------------------------------- Stoffe

class Seite:
    """Eine Flaeche beim Malen: bild (h, w, 4) und glut (h, w) werden direkt veraendert. Zeile 0 ist oben (bei oben und
    unten: hinten), Spalte 0 ist links, wenn man von aussen auf die Flaeche schaut."""

    def __init__(self, name, w, h, saat, v):
        self.name, self.w, self.h, self.saat, self.v = name, w, h, saat, v
        self.bild = np.zeros((h, w, 4), np.uint8)
        self.glut = np.zeros((h, w))
        self.zufall = np.random.default_rng(saat)

    def setze(self, x, y, farbe, glut=0.0):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.bild[int(y), int(x)] = (*rgb(farbe), 255)
            self.glut[int(y), int(x)] = glut

    def feld(self, x0, y0, x1, y1, farbe, glut=0.0):
        """Rechteck einschliesslich beider Ecken; negative Werte zaehlen vom anderen Rand."""
        x0, x1 = (v + self.w if v < 0 else v for v in (x0, x1))
        y0, y1 = (v + self.h if v < 0 else v for v in (y0, y1))
        self.bild[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = (*rgb(farbe), 255)
        self.glut[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = glut

    def weg(self, x0, y0, x1, y1):
        self.bild[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = 0

    def muster(self, zeilen, farben, x=0, y=0, glut=()):
        """Pixelbild aus Zeichen; Punkt und Leerzeichen bleiben frei. glut = Zeichen, die leuchten."""
        for j, z in enumerate(zeilen):
            for i, c in enumerate(z):
                if c not in ". ":
                    self.setze(x + i, y + j, farben[c], 1.0 if c in glut else 0.0)


class Stoff:
    """Material mit wenigen Toenen.

    farbe    Grundton, oder Funktion (Variante) -> Grundton
    unten    Farbe an der Unterkante (Verlauf in Stufen)
    flecken  Anteil grosser, weicher Flecken im eigenen Ton (0 = glatt)
    kante    Licht auf der Oberkante, Schatten an der Unterkante (0-1)
    glut     leuchtet: Zahl 0-1 oder Funktion (Variante) -> Zahl
    adern    (Farbe hell, Farbe dunkel, Dichte, Glut), jedes auch als Funktion der Variante
    deko     Funktion (Seite) malt darueber
    """

    def __init__(self, farbe, unten=None, flecken=0.3, kante=0.5, glut=0.0, adern=None, deko=None, skala=5.0, stufen=0.13):
        self.farbe, self.unten, self.flecken, self.kante, self.glut = farbe, unten, flecken, kante, glut
        self.adern, self.deko, self.skala, self.stufen = adern, deko, skala, stufen

    def mit(self, **kw):
        s = Stoff.__new__(Stoff)
        s.__dict__.update(self.__dict__)
        s.__dict__.update(kw)
        return s

    def male(self, s):
        w, h, v = s.w, s.h, s.v

        def wert(x):
            return x(v) if callable(x) else x
        grund = wert(self.farbe)
        if grund is None:
            return
        t = np.zeros((h, w))
        seitlich = s.name not in ("oben", "unten")
        if s.name == "oben":
            t += 1
        elif s.name == "unten":
            t -= 1.4
        n = rauschen(w, h, self.skala, s.saat)
        if self.flecken:
            t -= n < self.flecken * 0.9
            t += n > 1 - self.flecken * 0.45
        if self.kante and min(w, h) >= 3:
            if seitlich:
                t[0] += self.kante * 1.2
                t[-1] -= self.kante * 1.6
                if h >= 8:
                    rand = (np.arange(w) % 3 == 0) | (rauschen(w, 1, 2.0, s.saat + 3)[0] > 0.55)
                    t[-2, rand] -= self.kante
            elif s.name == "oben" and h >= 4 and w >= 4:
                t[[0, -1]] += self.kante * 0.5
                t[:, [0, -1]] += self.kante * 0.5
        t = np.clip(np.round(t), -2, 2).astype(int)
        farben = np.array([ton(grund, k * self.stufen) for k in range(-2, 3)], float)
        bild = farben[t + 2]
        unten = wert(self.unten)
        if unten is not None:
            f2 = np.array([ton(unten, k * self.stufen) for k in range(-2, 3)], float)[t + 2]
            if seitlich:
                y = np.arange(h)[:, None] / max(1, h - 1) + (n - 0.5) * 0.35
                k = np.clip(np.floor((y - 0.25) / 0.75 * 4) / 3, 0, 1)[..., None]
            else:
                k = float(s.name == "unten")
            bild = bild * (1 - k) + f2 * k
        s.bild[..., :3] = np.clip(bild, 0, 255)
        s.bild[..., 3] = 255
        g = wert(self.glut)
        if g:
            s.glut[:] = g
        if self.adern:
            self._adern(s, [wert(a) for a in self.adern])
        if self.deko:
            self.deko(s)

    @staticmethod
    def _adern(s, a):
        """Risse als kurze, gezackte Linien: wenige, dafuer deutlich."""
        hell, dunkel, dichte, glut = a
        if not dichte:
            return
        zahl = s.w * s.h * dichte / 60
        zahl = int(zahl) + (s.zufall.random() < zahl % 1)
        for _ in range(zahl):
            x, y = s.zufall.integers(0, s.w), s.zufall.integers(0, s.h)
            dx, dy = (1, 0) if s.zufall.random() < 0.5 else (0, 1)
            weg = []
            for _ in range(int(s.zufall.integers(4, 9 + (s.w + s.h) // 6))):
                weg.append((x, y))
                if s.zufall.random() < 0.38:
                    dx, dy = (0, s.zufall.choice((-1, 1))) if dx else (s.zufall.choice((-1, 1)), 0)
                x, y = x + dx, y + dy
            for i, (x, y) in enumerate(weg):
                innen = 0 < i < len(weg) - 1
                s.setze(x, y, hell if innen else dunkel, glut if innen else glut * 0.6)


def glatt(farbe, glut=0.0):
    return Stoff(farbe, flecken=0, kante=0, glut=glut, stufen=0.08)


# ---------------------------------------------------------------------------------------------- Rechnen

def mat(x, y, z):
    """Drehung wie im Spiel aus Winkeln in Grad (Arrays der Form n): n x 3 x 3."""
    a, b, c = (np.radians(np.atleast_1d(np.asarray(v, float))) for v in (-np.asarray(x, float), -np.asarray(y, float), z))
    a, b, c = np.broadcast_arrays(a, b, c)
    ca, sa, cb, sb, cc, sc = np.cos(a), np.sin(a), np.cos(b), np.sin(b), np.cos(c), np.sin(c)
    m = np.empty(a.shape + (3, 3))
    m[..., 0, 0], m[..., 0, 1], m[..., 0, 2] = cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa
    m[..., 1, 0], m[..., 1, 1], m[..., 1, 2] = sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa
    m[..., 2, 0], m[..., 2, 1], m[..., 2, 2] = -sb, cb * sa, cb * ca
    return m


def winkel(m):
    """Umkehrung von mat: n x 3 Winkel in Grad."""
    b = np.arcsin(np.clip(-m[..., 2, 0], -1, 1))
    a = np.arctan2(m[..., 2, 1], m[..., 2, 2])
    c = np.arctan2(m[..., 1, 0], m[..., 0, 0])
    return np.degrees(np.stack([-a, -b, c], -1))


def _glattstueck(t, art):
    if art == "gerade":
        return t
    if art == "weich":
        return 0.5 - 0.5 * np.cos(np.pi * t)
    if art == "ein":          # langsam los, schnell an
        return t ** 3
    if art == "aus":          # schnell los, sanft an
        return 1 - (1 - t) ** 3
    if art == "schnapp":      # schiesst etwas ueber das Ziel hinaus
        s = 1.7
        return 1 + (s + 1) * (t - 1) ** 3 + s * (t - 1) ** 2
    if art == "federnd":      # pendelt nach
        return 1 - np.exp(-5.5 * t) * np.cos(9.5 * t) * (1 - t)
    if art == "sprung":       # springt am Ende um
        return (t >= 1).astype(float)
    raise ValueError("Uebergang unbekannt: " + art)


# ---------------------------------------------------------------------------------------------- Figur

class Quader:
    __slots__ = ("knochen", "ecke", "groesse", "stoff", "auf", "dreh", "um", "saat", "uv", "nur")


class Knochen:
    def __init__(self, name, eltern, gelenk, dreh):
        self.name, self.eltern = name, eltern
        self.gelenk = np.array(gelenk, float)
        self.dreh = np.array(dreh or (0, 0, 0), float)
        self.quader = []


class Figur:
    def __init__(self, name, sicht=(5, 7), breite=256):
        self.name, self.sicht, self.breite = name, sicht, breite
        self.knochen, self.folge = {}, []
        self.beine, self.federn, self.clips = [], [], []

    # ------------------------------------------------------------------ Bauen

    def k(self, name, eltern=None, gelenk=(0, 0, 0), dreh=None):
        """Knochen mit Gelenk (Drehpunkt) und Ruhedrehung."""
        if eltern and eltern not in self.knochen:
            raise ValueError("%s: Eltern %s fehlen" % (name, eltern))
        self.knochen[name] = Knochen(name, eltern, gelenk, dreh)
        self.folge.append(name)
        return name

    def q(self, knochen, ecke, groesse, stoff, auf=0.0, dreh=None, um=None):
        """Quader: Ecke mit den kleinsten Werten und Groesse (ganze Pixel), auf = rundum dicker, dreh um den Punkt um."""
        q = Quader()
        q.knochen, q.ecke, q.groesse = knochen, np.array(ecke, float), tuple(int(v) for v in groesse)
        q.stoff, q.auf, q.dreh = stoff, auf, dreh
        q.um = np.array(um, float) if um is not None else q.ecke + np.array(groesse, float) / 2
        q.saat = sum(len(b.quader) for b in self.knochen.values()) * 7919 + 13
        self.knochen[knochen].quader.append(q)
        return q

    def bein(self, name, ober, unter, fuss):
        """Bein aus drei Knochen (gerade nach unten gebaut): Die Fuesse stehen fest, Huefte und Knie folgen dem Koerper."""
        self.beine.append((name, ober, unter, fuss))

    def feder(self, knochen, laenge=10.0, richtung=(0, -1, 0), steif=0.10, bremse=0.16, schwere=0.35, wind=0.0, hoechstens=70.0, seite=1.0):
        """Der Knochen schwingt nach. steif = Rueckstellkraft in die Ruhelage, schwere = wie sehr er lotrecht haengen will,
        bremse = Daempfung, wind = leichtes Treiben in Ruhe, seite = Anteil der seitlichen Bewegung."""
        self.federn.append(dict(k=knochen, l=laenge, d=np.array(richtung, float) / np.linalg.norm(richtung), steif=steif, bremse=bremse,
                                schwere=schwere, wind=wind, max=hoechstens, seite=seite))

    def clip(self, name, ticks, schleife=False, marken=None, regler="koerper", orte=None, werte=None):
        """marken: {Name: Tick}. orte: {Marke: (Knochen, Punkt)}, der Ort dieses Punktes zur Marke geht in Bloecken an den Server
        (wo der Hammer wirklich aufschlaegt). werte: weitere Zahlen, z. B. das Tempo beim Gehen."""
        c = Clip(self, name, ticks, schleife, marken or {}, regler)
        c.orte, c.werte = orte or {}, werte or {}
        self.clips.append(c)
        return c

    # ------------------------------------------------------------------ Stellungen

    def stellen(self, spuren, n):
        """Alle Knochen im Raum der Figur: name -> (n x 3 x 3 Drehung samt Groesse, n x 3 Verschiebung)."""
        aus = {}
        for name in self.folge:
            b = self.knochen[name]
            d = b.dreh + spuren.get((name, "d"), np.zeros((1, 3)))
            m = mat(d[:, 0], d[:, 1], d[:, 2])
            s = spuren.get((name, "s"))
            if s is not None:
                m = m * s[:, None, :]
            m = np.broadcast_to(m, (n, 3, 3))
            v = b.gelenk + spuren.get((name, "p"), np.zeros((1, 3))) - np.einsum("nij,j->ni", m, b.gelenk)
            v = np.broadcast_to(v, (n, 3))
            if b.eltern:
                pm, pv = aus[b.eltern]
                m, v = np.einsum("nij,njk->nik", pm, m), np.einsum("nij,nj->ni", pm, v) + pv
            aus[name] = (m, v)
        return aus

    def punkt(self, stellung, knochen, p):
        m, v = stellung[knochen]
        return np.einsum("nij,j->ni", m, np.array(p, float)) + v

    # ------------------------------------------------------------------ Texturen

    def packen(self):
        qs = sorted((q for n in self.folge for q in self.knochen[n].quader), key=lambda q: (-(q.groesse[2] + q.groesse[1]), -(q.groesse[0] + q.groesse[2])))
        x = y = zeile = 0
        for q in qs:
            w, h, d = q.groesse
            bw, bh = 2 * (w + d), d + h
            if bw > self.breite:
                raise ValueError("Quader zu breit fuer die Textur: %s in %s" % (q.groesse, q.knochen))
            if x + bw > self.breite:
                x, y, zeile = 0, y + zeile, 0
            q.uv = (x, y)
            x += bw
            zeile = max(zeile, bh)
        hoch = 32
        while hoch < y + zeile:
            hoch *= 2
        self.hoehe = hoch

    @staticmethod
    def _felder(q):
        w, h, d = q.groesse
        u, v = q.uv
        return {"rechts": (u, v + d, d, h), "vorn": (u + d, v + d, w, h), "links": (u + d + w, v + d, d, h),
                "hinten": (u + 2 * d + w, v + d, w, h), "oben": (u + d, v, w, d), "unten": (u + d + w, v, w, d)}

    def malen(self, variante):
        bild = np.zeros((self.hoehe, self.breite, 4), np.uint8)
        glut = np.zeros((self.hoehe, self.breite, 4), np.uint8)
        for n in self.folge:
            for q in self.knochen[n].quader:
                for i, (seite, (u, v, w, h)) in enumerate(self._felder(q).items()):
                    if w <= 0 or h <= 0:
                        continue
                    s = Seite(seite, w, h, q.saat + i * 31, variante)
                    q.stoff.male(s)
                    # GeckoLib zeichnet Leuchtpixel nur aus der Maske, mit deren Deckkraft: Schwache Glut ist darum eine
                    # dunklere Farbe bei voller Deckkraft, sonst saehe man durch das Modell
                    an = (s.glut > 0.2) & (s.bild[..., 3] > 0)
                    s.bild[an, :3] = np.clip(s.bild[an, :3] * (0.6 + 0.4 * np.minimum(1, s.glut[an]))[:, None], 0, 255)
                    bild[v:v + h, u:u + w] = s.bild
                    g = np.zeros((h, w, 4), np.uint8)
                    g[an, :3] = s.bild[an, :3]
                    g[an, 3] = 255
                    glut[v:v + h, u:u + w] = g
        return Image.fromarray(bild, "RGBA"), Image.fromarray(glut, "RGBA")

    # ------------------------------------------------------------------ Ausgabe

    def geo(self):
        bones = []
        for n in self.folge:
            b = self.knochen[n]
            e = {"name": n, "pivot": _liste((-b.gelenk[0], b.gelenk[1], b.gelenk[2]))}
            if b.eltern:
                e["parent"] = b.eltern
            if b.dreh.any():
                e["rotation"] = _liste(b.dreh)
            cubes = []
            for q in b.quader:
                c = {"origin": _liste((-(q.ecke[0] + q.groesse[0]), q.ecke[1], q.ecke[2])), "size": list(q.groesse), "uv": list(q.uv)}
                if q.auf:
                    c["inflate"] = q.auf
                if q.dreh:
                    c["rotation"] = _liste(q.dreh)
                    c["pivot"] = _liste((-q.um[0], q.um[1], q.um[2]))
                cubes.append(c)
            if cubes:
                e["cubes"] = cubes
            bones.append(e)
        return {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.name, "texture_width": self.breite, "texture_height": self.hoehe,
                            "visible_bounds_width": self.sicht[0], "visible_bounds_height": self.sicht[1], "visible_bounds_offset": [0, self.sicht[1] / 2, 0]},
            "bones": bones}]}

    def export(self, varianten):
        """varianten: {Texturname: dict fuer die Stoffe}. Schreibt Geometrie, Texturen, Leuchtmasken, Animationen und Takte."""
        self.packen()
        for o in (os.path.join(ASSETS, "geo", "entity"), os.path.join(ASSETS, "textures", "entity"), os.path.join(ASSETS, "animations", "entity"), TAKTE):
            os.makedirs(o, exist_ok=True)
        _json(os.path.join(ASSETS, "geo", "entity", self.name + ".geo.json"), self.geo())
        for t, v in varianten.items():
            bild, glut = self.malen(v)
            pfad = os.path.join(ASSETS, "textures", "entity", t)
            bild.save(pfad + ".png")
            if glut.getbbox() is None:
                # GeckoLib verlangt mindestens ein Pixel in der Maske
                glut.putpixel((self.breite - 1, self.hoehe - 1), (0, 0, 0, 1))
            glut.save(pfad + "_glowmask.png")
        self.rechnen()
        anim = {}
        for c in self.clips:
            knochen = {}
            for (b, art), s in sorted(c.spuren.items(), key=lambda e: (self.folge.index(e[0][0]), e[0][1])):
                knochen.setdefault(b, {})[{"d": "rotation", "p": "position", "s": "scale"}[art]] = _tasten(s, art)
            anim["animation.%s.%s" % (self.name, c.name)] = {"animation_length": round(c.ticks / 20, 4), "loop": True if c.schleife else "hold_on_last_frame", "bones": knochen}
        _json(os.path.join(ASSETS, "animations", "entity", self.name + ".animation.json"), {"format_version": "1.8.0", "animations": anim}, eng=True)
        _json(os.path.join(TAKTE, self.name + ".json"), {c.name: self._takt(c) for c in self.clips if c.regler == "koerper"})
        return self

    def _takt(self, c):
        o = {}
        for m, (knochen, p) in c.orte.items():
            t = c.marken[m]
            st = self.stellen({k: v[t:t + 1] for k, v in c.spuren.items()}, 1)
            o[m] = [round(float(v) / 16, 3) for v in self.punkt(st, knochen, p)[0]]
        return {"dauer": c.ticks, "schleife": c.schleife, "marken": c.marken, "orte": o, "werte": c.werte}

    def rechnen(self):
        """Rechnet alle Clips aus und ergaenzt Knochen, die ein anderer Clip desselben Reglers bewegt, in Ruhe."""
        for c in self.clips:
            c.rechne()
        for r in {c.regler for c in self.clips}:
            cs = [c for c in self.clips if c.regler == r]
            alle = set().union(*(c.spuren for c in cs))
            for c in cs:
                for (b, art) in alle - set(c.spuren):
                    c.spuren[(b, art)] = np.full((c.ticks + 1, 3), 1.0 if art == "s" else 0.0)
        doppelt = {}
        for c in self.clips:
            for (b, _) in c.spuren:
                if doppelt.setdefault(b, c.regler) != c.regler:
                    raise ValueError("%s: Knochen %s gehoert zwei Reglern (%s, %s)" % (self.name, b, doppelt[b], c.regler))

    def zahlen(self):
        """Kurzer Bericht: Clips, bewegte Knochen, Quader."""
        q = sum(len(b.quader) for b in self.knochen.values())
        bewegt = {b for c in self.clips for (b, _), s in c.spuren.items() if np.ptp(s, axis=0).max() > 0.01}
        return "%s: %d Knochen (%d bewegt), %d Quader, %d Animationen, Textur %d x %d" % (self.name, len(self.folge), len(bewegt), q, len(self.clips), self.breite, self.hoehe)


def _liste(v):
    return [round(float(x), 4) + 0.0 for x in v]


def _json(pfad, daten, eng=False):
    with open(pfad, "w", encoding="utf-8", newline="\n") as f:
        json.dump(daten, f, indent=None if eng else 1, separators=(",", ":") if eng else None)
        f.write("\n")


def _tasten(s, art):
    """Spur je Tick -> wenige Keyframes: Alles, was auf der Geraden zwischen zwei anderen liegt, faellt weg."""
    grenze = {"d": 0.35, "p": 0.05, "s": 0.004}[art]
    if art == "p":
        s = s * (-1, 1, 1)
    n = len(s)
    if art == "d" and n > 1:
        # Volle Umdrehungen: Springt ein Winkel um 360 Grad, laeuft er bis kurz vor diesen Tick weiter und beginnt dort neu
        runden = np.round((s[1:] - s[:-1]) / 360)
        naehte = np.flatnonzero(np.abs(runden).max(axis=1) > 0) + 1
        if len(naehte):
            aus, ab = {}, 0
            for i in list(naehte) + [n]:
                teil = s[ab:i]
                if i < n:
                    teil = np.vstack([teil, s[i] - 360 * runden[i - 1]])
                for j in _knicke(teil, grenze):
                    t = (ab + j) / 20 - (0.0004 if i < n and j == len(teil) - 1 else 0)
                    aus["%.6g" % t] = [round(float(v), 2) + 0.0 for v in teil[j]]
                ab = i
            return aus
    if np.ptp(s, axis=0).max() < grenze / 3:
        return {"0": [round(float(v), 3) + 0.0 for v in s[0]]}
    return {"%.4g" % (i / 20): [round(float(v), 2 if art == "d" else 3) + 0.0 for v in s[i]] for i in _knicke(s, grenze)}


def _knicke(s, grenze):
    """Nummern der Stellen, zwischen denen die Spur gerade verlaeuft."""
    n = len(s)
    behalten, stapel = {0, n - 1}, [(0, n - 1)]
    while stapel:
        a, b = stapel.pop()
        if b - a < 2:
            continue
        t = np.arange(a + 1, b)[:, None]
        ab = np.abs(s[a + 1:b] - (s[a] + (s[b] - s[a]) * (t - a) / (b - a))).max(axis=1)
        i = int(ab.argmax())
        if ab[i] > grenze:
            m = a + 1 + i
            behalten.add(m)
            stapel += [(a, m), (m, b)]
    return sorted(behalten)


# ---------------------------------------------------------------------------------------------- Clip

class Clip:
    def __init__(self, figur, name, ticks, schleife, marken, regler):
        self.figur, self.name, self.ticks, self.schleife, self.regler = figur, name, int(ticks), schleife, regler
        self.marken = {k: int(v) for k, v in marken.items()}
        for k, v in self.marken.items():
            if not 0 <= v <= self.ticks:
                raise ValueError("%s: Marke %s liegt ausserhalb" % (name, k))
        self.tasten, self.dazu, self.fuesse = {}, [], {}
        self.weltweg, self.federn_ruhen = None, set()
        self.fuesse_an = None                               # Knochen, mit dem sich die Fuesse drehen (sonst stehen sie fest)
        self.spuren = {}

    def pose(self, t, _art="weich", **knochen):
        """Haltung zum Zeitpunkt t (Ticks). Wert = (x, y, z) Winkel oder dict(d=Winkel, p=Verschiebung, s=Groesse).
        _art = Weg dorthin: weich, ein, aus, schnapp, federnd, gerade, sprung."""
        for b, v in knochen.items():
            if b not in self.figur.knochen:
                raise ValueError("%s: Knochen %s gibt es nicht" % (self.name, b))
            if not isinstance(v, dict):
                v = {"d": v}
            for art, w in v.items():
                if art == "s" and np.isscalar(w):
                    w = (w, w, w)
                self.tasten.setdefault((b, art), {})[float(t)] = (np.array(w, float), _art)
        return self

    def ruhe(self, t, _art="weich", nur=None):
        """Alles bisher Bewegte (oder nur diese Knochen) ist zum Zeitpunkt t wieder in Ruhe."""
        for (b, art), kf in self.tasten.items():
            if nur is None or b in nur:
                kf[float(t)] = (np.ones(3) if art == "s" else np.zeros(3), _art)
        return self

    def halten(self, t, *knochen):
        """Die letzte Haltung (vor t) bleibt bis t stehen."""
        for (b, art), kf in self.tasten.items():
            if knochen and b not in knochen:
                continue
            vor = [z for z in kf if z < t]
            if vor:
                kf[float(t)] = (kf[max(vor)][0], "gerade")
        return self

    def welle(self, b, art="d", achse=0, weit=3.0, dauer=None, versatz=0.0, mitte=0.0, von=None, bis=None):
        """Sinuswelle auf einer Achse, zaehlt zu den Haltungen dazu. dauer in Ticks (Standard: ganzer Clip)."""
        dauer = dauer or self.ticks

        def f(sp, n):
            t = np.arange(n)
            k = np.ones(n)
            if von is not None:
                k = np.clip(np.minimum((t - von) / 4, (bis - t) / 4), 0, 1)
            _dazu(sp, (b, art), n)[:, achse] += k * (mitte + weit * np.sin(2 * np.pi * (t / dauer + versatz)))
        self.dazu.append(f)
        return self

    def zittern(self, b, weit=1.0, von=0, bis=None, art="d", saat=1):
        bis = self.ticks if bis is None else bis

        def f(sp, n):
            t = np.arange(n)
            k = np.clip(np.minimum((t - von) / 3, (bis - t) / 3), 0, 1)
            z = np.random.default_rng(saat + self.ticks).uniform(-1, 1, (n, 3)) * weit
            z[1::2] *= -1
            _dazu(sp, (b, art), n)[:] += np.where(t[:, None] % 1 == 0, z, 0) * k[:, None]
        self.dazu.append(f)
        return self

    def kreisel(self, b, von, bis, grad, achse=1, anlauf=0.15):
        """Volle Umdrehungen (grad = Vielfaches von 360) mit Anlauf und Auslauf. Der Winkel bleibt unter 360 Grad: Bricht der Clip
        ab, dreht sich die Figur hoechstens eine Runde zurueck."""
        def f(sp, n):
            u = np.clip((np.arange(n) - von) / (bis - von), 0, 1)
            a = anlauf
            w = np.where(u < a, u * u / (2 * a), np.where(u > 1 - a, 1 - a - (1 - u) ** 2 / (2 * a), u - a / 2)) / (1 - a)
            w = np.where(np.arange(n) >= bis, 0, np.fmod(w * grad, 360))
            _dazu(sp, (b, "d"), n)[:, achse] += w
        self.dazu.append(f)
        return self

    def fuss(self, name, wege):
        """Weg eines Fusses: {Tick: (dx, dy, dz) oder (dx, dy, dz, Neigung)} gegenueber der Ruhe, dazwischen weich."""
        self.fuesse[name] = wege
        return self

    def rechne(self):
        n = self.ticks + 1
        zeit = np.arange(n, dtype=float)
        sp = {}
        for (b, art), kf in self.tasten.items():
            leer = np.ones(3) if art == "s" else np.zeros(3)
            z = sorted(kf)
            if z[0] > 0:
                kf[0.0] = (kf[z[-1]][0] if self.schleife else leer, "weich")
                z = sorted(kf)
            s = np.empty((n, 3))
            s[:] = kf[z[-1]][0]
            s[zeit <= z[0]] = kf[z[0]][0]
            for a, e in zip(z, z[1:]):
                m = (zeit >= a) & (zeit <= e)
                k = _glattstueck((zeit[m] - a) / (e - a), kf[e][1])[:, None]
                s[m] = kf[a][0] + (kf[e][0] - kf[a][0]) * k
            sp[(b, art)] = s
        for f in self.dazu:
            f(sp, n)
        if self.regler == "koerper":
            for bein in self.figur.beine:
                self._bein(sp, n, *bein)
            self._federn(sp, n)
        self.spuren = sp

    # ------------------------------------------------------------------ Fuesse

    def _bein(self, sp, n, name, ober, unter, fuss):
        fig = self.figur
        if any((b, "d") in self.tasten for b in (ober, unter)):
            return                                          # der Clip fuehrt dieses Bein selbst
        kn = fig.knochen
        h, k, a = kn[ober].gelenk, kn[unter].gelenk, kn[fuss].gelenk
        l1, l2 = np.linalg.norm(k - h), np.linalg.norm(a - k)
        weg = self.fuesse.get(name)
        ziel, neig = np.tile(a, (n, 1)), np.zeros(n)
        if weg:
            z = sorted(weg)
            v = np.array([tuple(weg[t]) + (0,) * (4 - len(weg[t])) for t in z], float)
            t = np.clip(np.arange(n), z[0], z[-1])
            i = np.clip(np.searchsorted(z, t, "right") - 1, 0, max(0, len(z) - 2))
            if len(z) > 1:
                zz = np.array(z, float)
                u = ((t - zz[i]) / (zz[i + 1] - zz[i]))
                u = (0.5 - 0.5 * np.cos(np.pi * u))[:, None]
                w = v[i] + (v[i + 1] - v[i]) * u
            else:
                w = np.tile(v[0], (n, 1))
            ziel, neig = ziel + w[:, :3], w[:, 3]
        st = fig.stellen(sp, n)
        grund = np.tile(np.eye(3), (n, 1, 1))
        if self.fuesse_an:
            grund, gv = st[self.fuesse_an]
            ziel = np.einsum("nij,nj->ni", grund, ziel) + gv
        pm, pv = st[kn[ober].eltern]
        g = np.linalg.norm(pm, axis=1).mean(axis=1)          # Groesse der Eltern
        r = pm / np.linalg.norm(pm, axis=1, keepdims=True)
        huefte = np.einsum("nij,j->ni", pm, h) + pv
        v = np.einsum("nji,nj->ni", r, ziel - huefte) / g[:, None]
        c = np.arctan2(v[:, 0], -v[:, 1])
        vor, tief = -v[:, 2], np.hypot(v[:, 0], v[:, 1])
        L = np.clip(np.hypot(vor, tief), abs(l1 - l2) + 0.5, l1 + l2 - 0.01)
        phi = np.arctan2(vor, tief)
        knie = np.pi - np.arccos(np.clip((l1 * l1 + l2 * l2 - L * L) / (2 * l1 * l2), -1, 1))
        beta = np.arccos(np.clip((l1 * l1 + L * L - l2 * l2) / (2 * l1 * L), -1, 1))
        o = np.stack([-np.degrees(phi + beta), np.zeros(n), np.degrees(c)], 1)
        u = np.stack([np.degrees(knie), np.zeros(n), np.zeros(n)], 1)
        m = np.einsum("nij,njk,nkl->nil", r, mat(*o.T), mat(*u.T))
        sp[(ober, "d")], sp[(unter, "d")] = o, u
        sp[(fuss, "d")] = winkel(np.einsum("nji,njk->nik", m, grund @ mat(neig, 0 * neig, 0 * neig)))

    # ------------------------------------------------------------------ Nachschwingen

    def _federn(self, sp, n):
        fig = self.figur
        for nr, f in enumerate(fig.federn):
            b = fig.knochen[f["k"]]
            if f["k"] in self.federn_ruhen:
                continue
            fein = 4
            # Bewegung der Eltern, auf Viertelticks verfeinert; Schleifen laufen vorweg zweimal durch
            st = fig.stellen(sp, n)
            pm, pv = st[b.eltern] if b.eltern else (np.tile(np.eye(3), (n, 1, 1)), np.zeros((n, 3)))
            r = pm / np.maximum(1e-6, np.linalg.norm(pm, axis=1, keepdims=True))
            ort = np.einsum("nij,j->ni", pm, b.gelenk) + pv
            if self.weltweg is not None:
                ort = ort + np.array([self.weltweg(t) for t in range(n)], float)
            ruhe = np.einsum("nij,j->ni", r, mat(*b.dreh)[0] @ f["d"])
            vorn = sp.get((f["k"], "d"))
            if vorn is not None:                             # Haltung des Clips fuer diesen Knochen gilt als Ruhelage
                w = b.dreh + vorn
                ruhe = np.einsum("nij,nj->ni", r, np.einsum("nij,j->ni", mat(*w.T), f["d"]))
            tt = np.linspace(0, n - 1, (n - 1) * fein + 1)
            i = np.minimum(tt.astype(int), n - 2) if n > 1 else np.zeros(1, int)
            k = (tt - i)[:, None]
            po, ru = ort[i] * (1 - k) + ort[i + 1] * k, ruhe[i] * (1 - k) + ruhe[i + 1] * k
            runden = 3 if self.schleife else 1
            d = ru[0].copy() + np.array((0, -1, 0)) * f["schwere"]
            d /= np.linalg.norm(d)
            sch = np.zeros(3)
            m = len(tt) - 1 if self.schleife else len(tt)
            aus = np.empty((len(tt), 3))
            alt, altv = po[0], np.zeros(3)
            if not self.schleife:
                # Einmalige Clips beginnen ausgependelt
                for _ in range(80 * fein):
                    z = ru[0] * f["steif"] + np.array((0, -1.0, 0)) * f["schwere"] * 0.1
                    sch = (sch + (z - d * np.dot(z, d)) / fein) * (1 - max(0.3, f["bremse"]) / fein)
                    d = d + sch / fein
                    d /= np.linalg.norm(d)
                sch = np.zeros(3)
            for runde in range(runden):
                for j in range(m):
                    if j == 0 and runde:
                        alt = po[0] - altv                     # Naht der Schleife
                    vel = po[j] - alt
                    traeg = -(vel - altv) * fein / f["l"]      # Beschleunigung des Gelenks wirft das Ende zurueck
                    alt, altv = po[j], vel
                    z = ru[j] * f["steif"] + np.array((0, -1.0, 0)) * f["schwere"] * 0.1
                    if f["wind"]:
                        w = 2 * np.pi * (tt[j] / self.ticks * max(1, round(self.ticks / 60)) + nr * 0.37)
                        z = z + f["wind"] * 0.02 * np.array((math.sin(w), 0, math.cos(w * (2 if nr % 2 else 1) + nr)))
                    kraft = z - d * np.dot(z, d)
                    sch = (sch + kraft / fein) * (1 - f["bremse"] / fein) + traeg
                    sch -= d * np.dot(sch, d)
                    d = d + sch / fein
                    d /= np.linalg.norm(d)
                    aus[j] = d
            if self.schleife:
                aus[-1] = aus[0]
            aus = aus[::fein]
            lok = np.einsum("nji,nj->ni", r, aus)              # Richtung im Raum der Eltern
            wq = _hin(f["d"], np.einsum("ij,nj->ni", mat(*b.dreh)[0].T, lok), f["max"], f["seite"])
            if not self.schleife:
                # am Ende zurueck in die Haengelage des Anfangs, damit der Uebergang nicht ruckt
                e = np.clip((np.arange(n) - (n - 9)) / 8, 0, 1)[:, None]
                wq = wq * (1 - e) + wq[0] * e
            sp[(f["k"], "d")] = wq


def _dazu(sp, schluessel, n):
    if schluessel not in sp:
        sp[schluessel] = np.full((n, 3), 1.0 if schluessel[1] == "s" else 0.0)
    return sp[schluessel]


def _hin(d0, ziel, grenze, seite):
    """Winkel (x, y, z), die die Richtung d0 auf ziel drehen, ohne Verdrehung um die eigene Achse."""
    if abs(d0[1]) > 0.7:                                       # haengt oder steht: um x und z kippen
        s = -np.sign(d0[1])
        a = np.arcsin(np.clip(-ziel[:, 2] * s, -1, 1))
        c = np.arctan2(ziel[:, 0] * s, -ziel[:, 1] * s)
        w = np.stack([-np.degrees(a), 0 * a, np.degrees(c) * seite], 1)
    else:                                                      # steht waagrecht ab: um x (auf und ab) und y (zur Seite)
        s = np.sign(d0[2]) or 1.0
        b = np.arctan2(ziel[:, 0] * s, ziel[:, 2] * s)
        a = np.arcsin(np.clip(ziel[:, 1] * s, -1, 1))
        w = np.stack([np.degrees(a), -np.degrees(b) * seite, 0 * a], 1)
    return np.clip(w, -grenze, grenze)


# ---------------------------------------------------------------------------------------------- Bild und Film

HIMMEL, BODEN = (150, 170, 190), (118, 128, 110)


class Blick:
    """Zeichnet die Figur wie im Spiel: Texturen, Leuchtmaske, Licht von oben."""

    def __init__(self, figur, variante, ohne=()):
        self.f = figur
        bild, glut = figur.malen(variante)
        self.tex, self.glut = np.asarray(bild).astype(float), np.asarray(glut).astype(float)
        self.flaechen = []
        for n in figur.folge:
            if n in ohne:
                continue
            for q in figur.knochen[n].quader:
                felder = figur._felder(q)
                w, h, d = q.groesse
                a, b = q.ecke - q.auf, q.ecke + np.array(q.groesse) + q.auf
                (x0, y0, z0), (x1, y1, z1) = a, b
                ecken = {"vorn": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)), "hinten": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
                         "rechts": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)), "links": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
                         "oben": ((x1, y1, z1), (x0, y1, z1), (x1, y1, z0)), "unten": ((x1, y0, z1), (x0, y0, z1), (x1, y0, z0))}
                for s, p in ecken.items():
                    if felder[s][2] <= 0 or felder[s][3] <= 0:
                        continue
                    p = np.array(p, float)
                    if q.dreh:
                        p = (p - q.um) @ mat(*q.dreh)[0].T + q.um
                    nrm = np.cross(p[1] - p[0], p[2] - p[0])
                    laenge = np.linalg.norm(nrm)
                    if laenge < 1e-6:
                        continue
                    if (p[0] - (a + b) / 2) @ nrm < 0 and not q.dreh:
                        nrm = -nrm
                    elif q.dreh and (p.mean(0) - ((a + b) / 2 - q.um) @ mat(*q.dreh)[0].T - q.um) @ nrm < 0:
                        nrm = -nrm
                    self.flaechen.append((n, p, nrm / laenge, felder[s]))

    def bild(self, spuren, i, yaw=25, pitch=8, px=3, breite=130, unten=-10, oben=130, hintergrund=HIMMEL, boden=BODEN, mitte=(0, 0, 0), licht=1.0):
        """Bild i der Spuren. yaw 0 = von vorn, positiv = Kamera wandert zur rechten Seite des Wesens."""
        st = self.f.stellen({k: v[i:i + 1] for k, v in spuren.items()}, 1)
        B, H = int(breite * px), int((oben - unten) * px)
        aus = np.empty((H, B, 3))
        aus[:] = hintergrund
        if boden is not None:
            aus[int(oben * px):] = boden
        tiefe = np.full((H, B), 1e9)
        ya, pa = math.radians(yaw), math.radians(pitch)
        # Kamera vor der Figur (bei -z), schaut nach +z: Bild-x = -x, dann um yaw und pitch gedreht
        rechts = np.array((-math.cos(ya), 0, -math.sin(ya)))
        hin = np.array((-math.sin(ya) * math.cos(pa), -math.sin(pa), math.cos(ya) * math.cos(pa)))
        hoch = np.array((-math.sin(ya) * math.sin(pa), math.cos(pa), math.cos(ya) * math.sin(pa)))
        l1, l2 = np.array((0.16, 0.8, -0.58)), np.array((-0.16, 0.8, 0.58))
        mitte = np.array(mitte, float)
        for n, p, nrm, (u, v, w, h) in self.flaechen:
            m, t = st[n][0][0], st[n][1][0]
            if abs(np.linalg.det(m)) < 1e-6:
                continue
            nn = m @ nrm
            nn = nn / max(1e-6, np.linalg.norm(nn))
            if nn @ hin > 0:
                continue
            q = p @ m.T + t - mitte
            X, Y, Z = q @ rechts * px + B / 2, (oben - q @ hoch) * px, q @ hin
            ax, bx, ay, by = X[1] - X[0], X[2] - X[0], Y[1] - Y[0], Y[2] - Y[0]
            det = ax * by - bx * ay
            if abs(det) < 1e-6:
                continue
            ex, ey = np.append(X, X[1] + X[2] - X[0]), np.append(Y, Y[1] + Y[2] - Y[0])
            x0, x1 = max(0, int(ex.min())), min(B - 1, int(ex.max()) + 1)
            y0, y1 = max(0, int(ey.min())), min(H - 1, int(ey.max()) + 1)
            if x1 < x0 or y1 < y0:
                continue
            gy, gx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
            dx, dy = gx + 0.5 - X[0], gy + 0.5 - Y[0]
            s, r = (dx * by - dy * bx) / det, (dy * ax - dx * ay) / det
            ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1)
            if not ok.any():
                continue
            z = Z[0] + s * (Z[1] - Z[0]) + r * (Z[2] - Z[0])
            tu, tv = (u + np.clip(s, 0, 0.9999) * w).astype(int), (v + np.clip(r, 0, 0.9999) * h).astype(int)
            f = self.tex[np.clip(tv, 0, self.tex.shape[0] - 1), np.clip(tu, 0, self.tex.shape[1] - 1)]
            ok &= (f[..., 3] > 25) & (z < tiefe[y0:y1 + 1, x0:x1 + 1])
            hell = min(1.0, 0.42 + 0.6 * (max(0, nn @ l1) + max(0, nn @ l2))) * licht
            g = self.glut[np.clip(tv, 0, self.tex.shape[0] - 1), np.clip(tu, 0, self.tex.shape[1] - 1), 3:4] / 255
            farbe = f[..., :3] * (hell * (1 - g) + g)
            aus[y0:y1 + 1, x0:x1 + 1][ok] = farbe[ok]
            tiefe[y0:y1 + 1, x0:x1 + 1][ok] = z[ok]
        return Image.fromarray(np.clip(aus, 0, 255).astype(np.uint8))


def _mit(figur, clip, neben):
    """Spuren eines Clips, dazu die anderen Regler (Name eines Clips je Regler oder die ersten Schleifen)."""
    sp = dict(clip.spuren)
    n = clip.ticks + 1
    for c in figur.clips:
        if c.regler == clip.regler or c.name not in neben:
            continue
        i = np.arange(n) % c.ticks if c.schleife else np.minimum(np.arange(n), c.ticks)
        for k, s in c.spuren.items():
            sp[k] = s[i]
    return sp


def film(figur, variante, namen, aus, bilder=10, neben=(), ohne=(), **ansicht):
    """Filmstreifen: eine Zeile je Clip, Marken stehen rot dabei."""
    if not hasattr(figur, "hoehe"):
        figur.packen()
    if not figur.clips[0].spuren:
        figur.rechnen()
    b = Blick(figur, variante, ohne)
    clips = {c.name: c for c in figur.clips}
    zeilen = []
    for n in namen:
        c = clips[n]
        sp = _mit(figur, c, neben)
        zeiten = sorted({round(c.ticks * i / (bilder - 1)) for i in range(bilder)})
        # Marken gehoeren ins Bild: das naechste Bild rueckt auf die Marke
        for m in c.marken.values():
            i = min(range(len(zeiten)), key=lambda j: abs(zeiten[j] - m))
            zeiten[i] = m
        reihe = []
        for t in zeiten:
            im = b.bild(sp, t, **ansicht)
            d = ImageDraw.Draw(im)
            marke = [k for k, v in c.marken.items() if v == t]
            d.text((4, 3), "%s %d%s" % (n, t, " " + marke[0].upper() if marke else ""), fill=(200, 20, 20) if marke else (20, 20, 30))
            reihe.append(im)
        zeilen.append(reihe)
    w, h = zeilen[0][0].size
    spalten = max(len(r) for r in zeilen)
    out = Image.new("RGB", (w * spalten, h * len(zeilen)), HIMMEL)
    for j, r in enumerate(zeilen):
        for i, im in enumerate(r):
            out.paste(im, (i * w, j * h))
    out.save(aus)


def gif(figur, variante, namen, aus, neben=(), ohne=(), schritt=1, **ansicht):
    """Bewegtes Bild: die Clips nacheinander, in Echtzeit."""
    if not hasattr(figur, "hoehe"):
        figur.packen()
    if not figur.clips[0].spuren:
        figur.rechnen()
    b = Blick(figur, variante, ohne)
    clips = {c.name: c for c in figur.clips}
    out = []
    for n in namen:
        sp = _mit(figur, clips[n], neben)
        out += [b.bild(sp, t, **ansicht) for t in range(0, clips[n].ticks + (0 if clips[n].schleife else 1), schritt)]
    out[0].save(aus, save_all=True, append_images=out[1:], duration=50 * schritt, loop=0, optimize=True)


def ansichten(figur, varianten, aus, blicke=((0, 6), (35, 10), (90, 4), (180, 6)), neben=(), ohne=(), **ansicht):
    """Ruhehaltung jeder Variante aus mehreren Richtungen."""
    if not hasattr(figur, "hoehe"):
        figur.packen()
    if figur.clips and not figur.clips[0].spuren:
        figur.rechnen()
    zeilen = []
    for v in varianten:
        b = Blick(figur, v, ohne)
        sp = _mit(figur, figur.clips[0], neben) if figur.clips else {}
        zeilen.append([b.bild(sp, 0, yaw=y, pitch=p, **ansicht) for y, p in blicke])
    w, h = zeilen[0][0].size
    out = Image.new("RGB", (w * len(blicke), h * len(zeilen)))
    for j, r in enumerate(zeilen):
        for i, im in enumerate(r):
            out.paste(im, (i * w, j * h))
    out.save(aus)
