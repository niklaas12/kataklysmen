"""Baukasten fuer Zauber-Symbole und Deko: Texturen, Blockmodelle, Rezepte, Beute, Tags, Texte und eine Vorschau ohne Spiel.

Wird von inhalt.py benutzt (python werkzeuge/zauberdeko/inhalt.py). Schreibt nach src/zauberdeko/resources, nur die Tags unter
data/minecraft/tags/block liegen in src/main/resources und werden dort ergaenzt. Alle eigenen Bilder entstehen hier im Code,
Materialien wie Holz oder Kupfer kommen direkt aus dem Spiel (minecraft:block/...). Mit --bild DATEI entsteht ein Vorschaubogen.
"""
import glob
import io
import json
import math
import os
import shutil
import sys
import zipfile

import numpy as np
from PIL import Image, ImageDraw

HIER = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.dirname(os.path.dirname(HIER))
HAUPT = os.path.join(MOD, "src", "main", "resources")
ZIEL = os.path.join(MOD, "src", "zauberdeko", "resources")
ERGAENZT = os.path.join(os.path.dirname(ZIEL), "ergaenzt")
ZEILEN = {
    "schaden": ("%s Schaden", "%s Damage"), "radius": ("%s Blöcke Radius", "%s Block Radius"), "dauer": ("%s Sekunden", "%s Seconds"), "laenge": ("%s Blöcke lang", "%s Blocks long"),
    "ziele": ("bis zu %s Ziele", "up to %s Targets"), "heilung": ("%s Heilung", "%s Healing"), "weite": ("%s Blöcke Reichweite", "%s Block Range"), "lichter": ("%s Lichter", "%s Lights"),
    "hoehe": ("%s Blöcke hoch", "%s Blocks high"), "breite": ("%s Blöcke breit", "%s Blocks wide"), "schub": ("%s Wachstumsschübe", "%s Growth Pulses")}
# Beute direkt vom Boss, hat kein Rezept
GEFUNDEN = ("wintersplitter", "ewiger_firn", "schmiedeglut", "schlackenstahl", "sturmpupille", "wolkenseide", "urkeim", "urwurzel", "schlingerauge", "verschlungenes_licht")
RICHTUNG = {"north": 0, "east": 90, "south": 180, "west": 270}


# ------------------------------------------------------------------------------------------------ Farben und Bilder

def rgb(c):
    if isinstance(c, str):
        c = c.lstrip("#")
        return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
    return tuple(int(v) for v in c[:3])


def mische(a, b, t):
    a, b = rgb(a), rgb(b)
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def ton(c, k):
    return mische(c, (255, 244, 214), k) if k > 0 else mische(c, (14, 10, 34), -k)


def rauschen(w, h, skala, saat):
    """Weiches Rauschen, an den Raendern nahtlos."""
    r = np.random.default_rng(saat)
    n = max(1, round(w / skala)), max(1, round(h / skala))
    g = r.random((n[1], n[0]))
    y, x = np.mgrid[0:h, 0:w]
    u, v = x / w * n[0], y / h * n[1]
    i, j = np.floor(u).astype(int), np.floor(v).astype(int)
    a, b = u - i, v - j
    a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
    f = lambda q, p: g[p % n[1], q % n[0]]
    return (f(i, j) * (1 - a) + f(i + 1, j) * a) * (1 - b) + (f(i, j + 1) * (1 - a) + f(i + 1, j + 1) * a) * b


class Bild:
    """Pixelbild mit wenigen Toenen."""

    def __init__(self, w=16, h=16, grund=None):
        self.w, self.h = w, h
        self.a = np.zeros((h, w, 4), np.uint8)
        if grund is not None:
            self.a[:] = (*rgb(grund), 255)

    def p(self, x, y, c, alpha=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[int(y), int(x)] = (*rgb(c), alpha)
        return self

    def feld(self, x0, y0, x1, y1, c, alpha=255):
        self.a[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = (*rgb(c), alpha)
        return self

    def weg(self, x0, y0, x1, y1):
        self.a[y0:y1 + 1, x0:x1 + 1] = 0
        return self

    def rahmen(self, x0, y0, x1, y1, c, alpha=255):
        for x in range(x0, x1 + 1):
            self.p(x, y0, c, alpha), self.p(x, y1, c, alpha)
        for y in range(y0, y1 + 1):
            self.p(x0, y, c, alpha), self.p(x1, y, c, alpha)
        return self

    def linie(self, x0, y0, x1, y1, c):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            self.p(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)
        return self

    def kreis(self, cx, cy, r, c, innen=-1.0):
        for y in range(self.h):
            for x in range(self.w):
                d = math.hypot(x - cx, y - cy)
                if innen < d <= r:
                    self.p(x, y, c)
        return self

    def muster(self, zeilen, farben, x=0, y=0):
        for j, z in enumerate(zeilen):
            for i, c in enumerate(z):
                if c not in ". ":
                    self.p(x + i, y + j, farben[c])
        return self

    def umriss(self, dunkel, hell):
        """Umriss wie im Spiel: im Farbton des Gegenstands, oben und links heller als unten und rechts."""
        voll = self.a[..., 3] > 0
        leer = lambda x, y: not (0 <= x < self.w and 0 <= y < self.h) or not voll[y, x]
        for y in range(self.h):
            for x in range(self.w):
                if voll[y, x] and tuple(self.a[y, x, :3]) == rgb(dunkel) and (leer(x - 1, y) or leer(x, y - 1)) and not (leer(x + 1, y) or leer(x, y + 1)):
                    self.p(x, y, hell)
        return self

    def flecken(self, saat, k=0.07, skala=4, anteil=0.32):
        """Grosse weiche Flecken im eigenen Ton, kein Pixelrauschen."""
        n = rauschen(self.w, self.h, skala, saat)
        lo, hi = np.quantile(n, anteil), np.quantile(n, 1 - anteil * 0.7)
        for y in range(self.h):
            for x in range(self.w):
                if self.a[y, x, 3]:
                    if n[y, x] < lo:
                        self.a[y, x, :3] = ton(self.a[y, x], -k)
                    elif n[y, x] > hi:
                        self.a[y, x, :3] = ton(self.a[y, x], k)
        return self

    def bild(self):
        return Image.fromarray(self.a, "RGBA")


def koernung(b, saat, reihe, mitte, streu=1.0, lang=3):
    """Kurze waagrechte Striche aus wenigen Toenen, wie bei Stein und Wolle im Spiel. reihe: Farben dunkel nach hell."""
    r = np.random.default_rng(saat)
    for y in range(b.h):
        x = 0
        while x < b.w:
            n, t = int(r.integers(1, lang + 1)), int(np.clip(round(mitte + r.normal(0, streu)), 0, len(reihe) - 1))
            for i in range(x, min(b.w, x + n)):
                b.p(i, y, reihe[t])
            x += n
    return b


def ziegel(grund, fuge, saat, k=0.09, zier=None):
    """Zwei Lagen versetzter Ziegel wie bei den Steinziegeln des Spiels: sechs Toene, oben und links hell, unten und rechts dunkel."""
    reihe = [ton(grund, f * k) for f in (-3.2, -1.9, -0.9, 0, 0.9, 1.9)]
    b = koernung(Bild(16, 16), saat, reihe, 2.9, 0.75)
    w = lambda x, y: next(i for i, c in enumerate(reihe) if tuple(b.a[y, x, :3]) == rgb(c))
    for y, versatz in ((0, 0), (8, 8)):
        for x in range(16):
            s = (x - versatz) % 16
            b.p(x, y, reihe[min(5, w(x, y) + 1)]).p(x, y + 6, reihe[max(0, w(x, y + 6) - 2)])
            if s == 0:
                for q in range(y + 1, y + 6):
                    b.p(x, q, reihe[min(5, w(x, q) + 1)])
            if s == 14:
                for q in range(y + 1, y + 7):
                    b.p(x, q, reihe[max(0, w(x, q) - 1)])
            if s == 15:
                b.feld(x, y, x, y + 7, fuge)
        b.feld(0, y + 7, 15, y + 7, fuge)
    if zier:
        zier(b, np.random.default_rng(saat))
    return b


def schuppen(grund, saat, k=0.12):
    """Dachschuppen: vier Reihen runder Schuppen, versetzt."""
    b = Bild(16, 16, ton(grund, -0.45))
    r = np.random.default_rng(saat)
    form = ("########", "########", "########", ".######.")
    for reihe in range(4):
        for s in range(-1, 3):
            x0, t = s * 8 + (4 if reihe % 2 else 0), float(r.choice((-0.06, 0, 0.07)))
            for j, z in enumerate(form):
                for i, c in enumerate(z):
                    if c == "#":
                        kante = k * 1.3 if j == 0 else (-k * 1.6 if i in (0, 7) else (k * 0.5 if j == 1 and i in (2, 3) else (-k if j == 3 else 0)))
                        b.p((x0 + i) % 16, reihe * 4 + j, ton(grund, t + kante))
    return b


def geflecht(a, c, fuge):
    """Wurzeln dicht nebeneinander: waagrechte Straenge mit einzelnen Kreuzungen, ruhig wie Bretter."""
    b = Bild(16, 16)
    for y in range(0, 16, 4):
        f = c if y == 8 else a
        reihe = [ton(f, v) for v in (-0.16, -0.07, 0, 0.08)]
        z = koernung(Bild(16, 4), 90 + y, reihe, 1.8, 0.7, 4)
        b.a[y:y + 4] = z.a
        for x in range(16):
            b.p(x, y, reihe[3] if (x + y) % 5 else reihe[2]).p(x, y + 3, fuge)
        q = (y * 3 + 3) % 16
        b.feld(q, y, q + 1, y + 2, ton(c, 0.04)).feld(q + 2, y, q + 2, y + 2, ton(fuge, 0.05))
    return b


def laterne(rahmen, glut, licht, oben=None):
    """Bild fuer die Laternenform des Spiels (template_lantern)."""
    b = Bild()
    oben = oben or rahmen
    b.feld(0, 2, 5, 8, rahmen).feld(1, 3, 4, 7, glut).feld(2, 4, 3, 6, licht)
    b.p(1, 3, ton(glut, -0.25)).p(4, 7, ton(glut, -0.25)).feld(0, 2, 5, 2, ton(rahmen, 0.15)).feld(0, 8, 5, 8, ton(rahmen, -0.25))
    b.feld(0, 9, 5, 14, rahmen).rahmen(0, 9, 5, 14, ton(rahmen, -0.2)).feld(1, 10, 4, 13, ton(oben, 0.05)).feld(2, 11, 3, 12, ton(oben, -0.3))
    b.feld(1, 0, 4, 1, oben).feld(1, 0, 4, 0, ton(oben, 0.18))
    for y in range(1, 13):
        b.p(11 if y % 4 in (1, 2) else 12, y, ton(rahmen, 0.1)).p(13 if y % 4 in (1, 2) else 12, y, ton(rahmen, -0.1))
    return b


# ------------------------------------------------------------------------------------------------ Symbole der Zauber

class Symbol:
    """Zaubersymbol: Helligkeit 0 bis 1 je Pixel, danach auf eine Farbreihe (dunkel nach hell) abgebildet."""

    def __init__(self, reihe, saat=1, grund=0.12, glanz=(7.5, 7.5)):
        y, x = np.mgrid[0:16, 0:16]
        self.x, self.y = x, y
        self.reihe = [rgb(c) for c in reihe]
        d = np.hypot(x - glanz[0], y - glanz[1])
        self.v = np.clip(grund + 0.16 * np.clip(1 - d / 10, 0, 1) + (rauschen(16, 16, 3, saat) - 0.5) * 0.14, 0.02, 1)

    def hell(self, maske, wert):
        self.v = np.where(maske, np.maximum(self.v, wert), self.v)
        return self

    def setze(self, maske, wert):
        self.v = np.where(maske, wert, self.v)
        return self

    def kreis(self, cx, cy, r, wert, innen=-1):
        d = np.hypot(self.x - cx, self.y - cy)
        return self.hell((d <= r) & (d > innen), wert)

    def strich(self, punkte, wert, dick=0.7, saum=0.0):
        """Linienzug, auf Wunsch mit dunklerem Saum."""
        for (x0, y0), (x1, y1) in zip(punkte, punkte[1:]):
            l = max(1e-6, (x1 - x0) ** 2 + (y1 - y0) ** 2)
            t = np.clip(((self.x - x0) * (x1 - x0) + (self.y - y0) * (y1 - y0)) / l, 0, 1)
            d = np.hypot(self.x - x0 - t * (x1 - x0), self.y - y0 - t * (y1 - y0))
            if saum:
                self.hell(d <= dick + 1.05, saum)
            self.hell(d <= dick, wert)
        return self

    def muster(self, zeilen, werte, x=0, y=0):
        for j, z in enumerate(zeilen):
            for i, c in enumerate(z):
                if c in werte and 0 <= x + i < 16 and 0 <= y + j < 16:
                    self.v[y + j, x + i] = werte[c]
        return self

    def bild(self):
        n = len(self.reihe)
        i = np.clip((self.v * n).astype(int), 0, n - 1)
        return Image.fromarray(np.dstack([np.array(self.reihe, np.uint8)[i], np.full((16, 16), 255, np.uint8)]), "RGBA")


# ------------------------------------------------------------------------------------------------ Blockmodelle

class Modell:
    """Quader in Pixeln, Vorderseite nach Norden (-z). bild: Name einer Textur oder dict je Seite (north, east, ..., alle)."""

    def __init__(self, partikel, durchsichtig=None):
        self.teile, self.partikel, self.art = [], partikel, durchsichtig

    def q(self, von, bis, bild, dreh=None, uv=None, hell=False, nur=None):
        """dreh = (Achse, Winkel, Drehpunkt), Winkel -45, -22.5, 22.5 oder 45. uv = Ausschnitt fuer alle Seiten oder dict."""
        self.teile.append((tuple(von), tuple(bis), bild, dreh, uv, hell, nur))
        return self

    def kreuz(self, bild, x0=0, y0=0, x1=16, y1=16, mitte=(8, 8), uv=(0, 0, 16, 16)):
        """Zwei gekreuzte Flaechen wie bei Blumen."""
        for a in (45, -45):
            self.q((mitte[0] - (x1 - x0) / 2, y0, mitte[1]), (mitte[0] + (x1 - x0) / 2, y1, mitte[1]), bild, ("y", a, (mitte[0], 8, mitte[1])), uv=uv, nur=("north", "south"))
        return self

    def json(self, ns):
        namen, tex = {}, {}

        def ref(b):
            b = b if ":" in b else ns + ":block/" + b
            if b not in namen:
                namen[b] = "t%d" % len(namen)
                tex[namen[b]] = b
            return "#" + namen[b]
        teile = []
        for von, bis, bild, dreh, uv, hell, nur in self.teile:
            seiten = {}
            for s in ("north", "east", "south", "west", "up", "down"):
                if nur and s not in nur:
                    continue
                b = bild if isinstance(bild, str) else bild.get(s, bild.get("alle"))
                if b is None:
                    continue
                f = {"texture": ref(b)}
                u = uv.get(s, uv.get("alle")) if isinstance(uv, dict) else uv
                if u is None:
                    u = vorgabe_uv(von, bis, s)
                f["uv"] = [round(v, 3) for v in u]
                seiten[s] = f
            t = {"from": list(von), "to": list(bis), "faces": seiten}
            if dreh:
                t["rotation"] = {"axis": dreh[0], "angle": dreh[1], "origin": list(dreh[2])}
            if hell:
                t["shade"] = False
                t["neoforge_data"] = {"block_light": 15, "sky_light": 15}
            teile.append(t)
        o = {"parent": "minecraft:block/block"}
        if self.art:
            o["render_type"] = "minecraft:" + self.art
        o["ambientocclusion"] = False
        o["textures"] = dict(tex, particle=self.partikel if ":" in self.partikel else ns + ":block/" + self.partikel)
        o["elements"] = teile
        return o


def vorgabe_uv(a, b, s):
    """Wie im Spiel: Lage im Block bestimmt den Ausschnitt; in 0 bis 16 geschoben, damit kein Nachbarbild erscheint."""
    u = {"north": (16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]), "south": (a[0], 16 - b[1], b[0], 16 - a[1]),
         "west": (a[2], 16 - b[1], b[2], 16 - a[1]), "east": (16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]),
         "up": (a[0], a[2], b[0], b[2]), "down": (a[0], 16 - b[2], b[0], 16 - a[2])}[s]
    u = list(u)
    for i in (0, 1):
        w = u[i + 2] - u[i]
        if w > 16:
            u[i], u[i + 2] = 0, 16
        else:
            v = max(0, -u[i]) - max(0, u[i + 2] - 16)
            u[i] += v
            u[i + 2] += v
    return u


# ------------------------------------------------------------------------------------------------ Werkstatt

class Werkstatt:
    def __init__(self, modid):
        self.id = modid
        self.de, self.en = {}, {}
        self.modelle, self.voll, self.symbole = {}, {}, {}
        self.tags, self.namen, self.zutaten = {}, [], set()
        self.gegenstaende = []
        self.fertig = {}
        shutil.rmtree(ZIEL, ignore_errors=True)
        shutil.rmtree(ERGAENZT, ignore_errors=True)

    # ---------------------------------------------------------------- Dateien

    def _json(self, pfad, daten, basis=ZIEL):
        p = os.path.join(basis, *pfad.split("/"))
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            json.dump(daten, f, indent=2, ensure_ascii=False)
            f.write("\n")

    def textur(self, name, bild, ordner="block", meta=None):
        p = os.path.join(ZIEL, "assets", self.id, "textures", *ordner.split("/"), name + ".png")
        os.makedirs(os.path.dirname(p), exist_ok=True)
        b = bild.bild() if hasattr(bild, "bild") else bild
        b.save(p)
        if meta:
            with open(p + ".mcmeta", "w", encoding="utf-8", newline="\n") as f:
                json.dump(meta, f)
        self.fertig["%s:%s/%s" % (self.id, ordner, name)] = b
        return name

    def text(self, schluessel, de, en):
        self.de[schluessel], self.en[schluessel] = de, en

    # ---------------------------------------------------------------- Zauber

    def zauber(self, name, de, en, wirkung_de, wirkung_en, symbol):
        self.text("spell.%s.%s" % (self.id, name), de, en)
        self.text("spell.%s.%s.guide" % (self.id, name), wirkung_de, wirkung_en)
        self.textur(name, symbol, "gui/spell_icons")
        self.symbole[name] = symbol.bild()

    def zeilen(self, *namen):
        """Texte der Zeilen, die unter der Beschreibung stehen."""
        for n in namen:
            self.text("zauber.%s.%s" % (self.id, n), *ZEILEN[n])

    # ---------------------------------------------------------------- Bloecke

    def _block(self, name, de, en, werkzeug, beute=None):
        self.namen.append(name)
        self.text("block.%s.%s" % (self.id, name), de, en)
        if werkzeug:
            self.tags.setdefault("mineable/" + werkzeug, []).append(name)
        eintrag = {"type": "minecraft:item", "name": "%s:%s" % (self.id, name)}
        if beute:
            eintrag["functions"] = beute
        self._json("data/%s/loot_table/blocks/%s.json" % (self.id, name), {
            "type": "minecraft:block", "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [eintrag], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

    def _modell(self, name, m):
        self._json("assets/%s/models/block/%s.json" % (self.id, name), m)
        return "%s:block/%s" % (self.id, name)

    def _zustand(self, name, d):
        self._json("assets/%s/blockstates/%s.json" % (self.id, name), d)

    def _gegenstand(self, name, eltern=None, bild=None):
        self._json("assets/%s/models/item/%s.json" % (self.id, name),
                   {"parent": "minecraft:item/generated", "textures": {"layer0": bild}} if bild else {"parent": eltern or "%s:block/%s" % (self.id, name)})

    def deko(self, name, de, en, modell, werkzeug="axe", aus=None, bild=None):
        """DekoBlock: Modell mit Vorderseite nach Norden. aus = Modell der ausgeschalteten Lampe. bild = flaches Bild im Inventar."""
        self._block(name, de, en, werkzeug)
        m = self._modell(name, modell.json(self.id))
        self.modelle[name] = modell
        v = {}
        if aus:
            a = self._modell(name + "_aus", aus.json(self.id))
        for r, y in RICHTUNG.items():
            d = {"y": y} if y else {}
            if aus:
                v["facing=%s,lit=true" % r] = dict(model=m, **d)
                v["facing=%s,lit=false" % r] = dict(model=a, **d)
            else:
                v["facing=" + r] = dict(model=m, **d)
        self._zustand(name, {"variants": v})
        self._gegenstand(name, bild=bild)

    def einzel(self, name, de, en, modell, werkzeug="pickaxe"):
        """Block ohne Richtung aus einem Modell."""
        self._block(name, de, en, werkzeug)
        self._modell(name, modell.json(self.id))
        self.modelle[name] = modell
        self._zustand(name, {"variants": {"": {"model": "%s:block/%s" % (self.id, name)}}})
        self._gegenstand(name)

    def roh(self, name, de, en, modell):
        """Block ohne Gegenstand mit fertigem Modell aus dem Spiel (Zauberbloecke)."""
        self.text("block.%s.%s" % (self.id, name), de, en)
        self._zustand(name, {"variants": {"": {"model": modell}}})

    def wuerfel(self, name, de, en, bild, werkzeug="pickaxe", art=None):
        self._block(name, de, en, werkzeug)
        self.textur(name, bild)
        m = {"parent": "minecraft:block/cube_all", "textures": {"all": "%s:block/%s" % (self.id, name)}}
        if art:
            m["render_type"] = "minecraft:" + art
        self._modell(name, m)
        self._zustand(name, {"variants": {"": {"model": "%s:block/%s" % (self.id, name)}}})
        self._gegenstand(name)
        self.voll[name] = "%s:block/%s" % (self.id, name)

    def saeule(self, name, de, en, seite, ende, werkzeug="pickaxe"):
        self._block(name, de, en, werkzeug)
        self.textur(name + "_seite", seite)
        self.textur(name + "_ende", ende)
        tex = {"side": "%s:block/%s_seite" % (self.id, name), "end": "%s:block/%s_ende" % (self.id, name)}
        m = self._modell(name, {"parent": "minecraft:block/cube_column", "textures": tex})
        self._zustand(name, {"variants": {"axis=y": {"model": m}, "axis=z": {"model": m, "x": 90}, "axis=x": {"model": m, "x": 90, "y": 90}}})
        self._gegenstand(name)
        self.voll[name] = tex["side"]

    def bausatz(self, name, de, en, bild, werkzeug="pickaxe", mauer=False, mehrzahl=None):
        """Baustein mit Treppe und Stufe (und Mauer), dazu die Rezepte an der Werkbank und am Steinsaeger."""
        self.wuerfel(name, de, en, bild, werkzeug)
        t = "%s:block/%s" % (self.id, name)
        drei = {"bottom": t, "top": t, "side": t}
        n = name + "_treppe"
        self._block(n, "Treppe: " + de, en + " Stairs", werkzeug)
        self.tags.setdefault("stairs", []).append(n)
        for art, eltern in (("", "stairs"), ("_innen", "inner_stairs"), ("_aussen", "outer_stairs")):
            self._modell(n + art, {"parent": "minecraft:block/" + eltern, "textures": drei})
        self._zustand(n, {"variants": treppe("%s:block/%s" % (self.id, n))})
        self._gegenstand(n)
        n = name + "_stufe"
        self._block(n, "Stufe: " + de, en + " Slab", werkzeug, [{"function": "minecraft:set_count", "count": 2, "add": False, "conditions": [
            {"condition": "minecraft:block_state_property", "block": "%s:%s" % (self.id, n), "properties": {"type": "double"}}]}])
        self.tags.setdefault("slabs", []).append(n)
        u = self._modell(n, {"parent": "minecraft:block/slab", "textures": drei})
        o = self._modell(n + "_oben", {"parent": "minecraft:block/slab_top", "textures": drei})
        self._zustand(n, {"variants": {"type=bottom": {"model": u}, "type=top": {"model": o}, "type=double": {"model": t}}})
        self._gegenstand(n)
        ich = "%s:%s" % (self.id, name)
        self.rezept(name + "_treppe", ["#  ", "## ", "###"], {"#": ich}, 4)
        self.rezept(name + "_stufe", ["###"], {"#": ich}, 6)
        formen = [("_treppe", 1), ("_stufe", 2)]
        if mauer:
            n = name + "_mauer"
            self._block(n, "Mauer: " + de, en + " Wall", werkzeug)
            self.tags.setdefault("walls", []).append(n)
            w = {"wall": t}
            pf = self._modell(n + "_pfosten", {"parent": "minecraft:block/template_wall_post", "textures": w})
            se = self._modell(n + "_seite", {"parent": "minecraft:block/template_wall_side", "textures": w})
            ho = self._modell(n + "_seite_hoch", {"parent": "minecraft:block/template_wall_side_tall", "textures": w})
            self._modell(n + "_inventar", {"parent": "minecraft:block/wall_inventory", "textures": w})
            teile = [{"when": {"up": "true"}, "apply": {"model": pf}}]
            for r, y in RICHTUNG.items():
                for hoehe, mod in (("low", se), ("tall", ho)):
                    teile.append({"when": {r: hoehe}, "apply": dict(model=mod, uvlock=True, **({"y": y} if y else {}))})
            self._zustand(n, {"multipart": teile})
            self._gegenstand(n, "%s:block/%s_inventar" % (self.id, n))
            self.rezept(n, ["###", "###"], {"#": ich}, 6)
            formen.append(("_mauer", 1))
        if werkzeug == "pickaxe":
            for form, zahl in formen:
                self._rezept(name + form + "_saege", {"type": "minecraft:stonecutting", "ingredient": {"item": ich}, "result": {"id": ich + form, "count": zahl}})

    def scheibe(self, name, de, en, bild, werkzeug=None, art="translucent"):
        """Glasscheibe (IronBarsBlock) mit eigenem Bild."""
        self._block(name, de, en, werkzeug)
        self.textur(name, bild)
        tex = {"pane": "%s:block/%s" % (self.id, name), "edge": "minecraft:block/glass_pane_top"}
        m = {}
        for s in ("post", "side", "side_alt", "noside", "noside_alt"):
            m[s] = self._modell("%s_%s" % (name, s), {"parent": "minecraft:block/template_glass_pane_" + s, "render_type": "minecraft:" + art, "textures": tex})
        teile = [{"apply": {"model": m["post"]}}]
        for r, s, y in (("north", "side", 0), ("east", "side", 90), ("south", "side_alt", 0), ("west", "side_alt", 90)):
            teile.append({"when": {r: "true"}, "apply": dict(model=m[s], **({"y": y} if y else {}))})
        for r, s, y in (("north", "noside", 0), ("east", "noside_alt", 0), ("south", "noside_alt", 90), ("west", "noside", 270)):
            teile.append({"when": {r: "false"}, "apply": dict(model=m[s], **({"y": y} if y else {}))})
        self._zustand(name, {"multipart": teile})
        self._gegenstand(name, bild="%s:block/%s" % (self.id, name))
        self.voll[name] = "%s:block/%s" % (self.id, name)

    def laterne(self, name, de, en, bild, meta=None):
        self._block(name, de, en, "pickaxe")
        self.textur(name, bild, meta=meta)
        t = {"lantern": "%s:block/%s" % (self.id, name)}
        a = self._modell(name, {"parent": "minecraft:block/template_lantern", "render_type": "minecraft:cutout", "textures": t})
        b = self._modell(name + "_haengend", {"parent": "minecraft:block/template_hanging_lantern", "render_type": "minecraft:cutout", "textures": t})
        self._zustand(name, {"variants": {"hanging=false": {"model": a}, "hanging=true": {"model": b}}})
        self._gegenstand(name)
        l = Modell(name)
        l.q((5, 0, 5), (11, 7, 11), name, uv={"up": (0, 9, 6, 15), "down": (0, 9, 6, 15), "alle": (0, 2, 6, 9)})
        l.q((6, 7, 6), (10, 9, 10), name, uv={"up": (1, 10, 5, 14), "alle": (1, 0, 5, 2)})
        self.modelle[name] = l

    # ---------------------------------------------------------------- Rezepte

    def _rezept(self, name, r):
        self._json("data/%s/recipe/%s.json" % (self.id, name), r)
        eigen = [z["item"] for z in list(r.get("key", {}).values()) + r.get("ingredients", []) + [r.get("ingredient", {})] if z.get("item", "").startswith(self.id + ":")]
        if not eigen:
            return
        # Rezeptbuch: Der erste eigene Stoff im Inventar schaltet das Rezept frei, wie bei Vanilla
        ich, hat = "%s:%s" % (self.id, name), "has_" + eigen[0].split(":")[1]
        a = {"neoforge:conditions": r["neoforge:conditions"]} if "neoforge:conditions" in r else {}
        a.update({"parent": "minecraft:recipes/root", "criteria": {
            hat: {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": eigen[0]}]}},
            "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": ich}}},
            "requirements": [["has_the_recipe", hat]], "rewards": {"recipes": [ich]}})
        self._json("data/%s/advancement/recipes/%s/%s.json" % (self.id, r.get("category", "building"), name), a)

    def _zutat(self, z):
        self.zutaten.add(z)
        return {"tag": z[1:]} if z.startswith("#") else {"item": z}

    def rezept(self, name, muster, zutaten, zahl=1, ergebnis=None, art="building"):
        self._rezept(name, {"type": "minecraft:crafting_shaped", "category": art, "pattern": muster,
                            "key": {k: self._zutat(v) for k, v in zutaten.items()}, "result": {"id": "%s:%s" % (self.id, ergebnis or name), "count": zahl}})

    def formlos(self, name, zutaten, zahl=1):
        self._rezept(name, {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": [self._zutat(z) for z in zutaten],
                            "result": {"id": "%s:%s" % (self.id, name), "count": zahl}})

    # ---------------------------------------------------------------- Abschluss

    def ende(self):
        for sprache, d in (("de_de", self.de), ("en_us", self.en)):
            self._json("assets/%s_zd/lang/%s.json" % (self.id, sprache), d)
        for tag, namen in self.tags.items():
            self._tag("minecraft", "block/" + tag, ["%s:%s" % (self.id, n) for n in namen])
        # Traeger der Zauber sind nichts zum Wegtragen (Carry On)
        self._tag("carryon", "entity_type/entity_blacklist", [self.id + ":zauberfeld"])
        self._tag("c", "entity_type/capturing_not_supported", [self.id + ":zauberfeld"])
        self.pruefe()
        if "--bild" in sys.argv:
            self.bogen(sys.argv[sys.argv.index("--bild") + 1])
        print("%s: %d Bloecke, %d Zauber" % (self.id, len(self.namen), len(self.symbole)))

    def _tag(self, ns, tag, werte):
        """Eintraege fuer Tags, die es in src/main schon geben kann. build.gradle fuegt sie beim Bauen dort an: Zwei Dateien
        am selben Ort vertraegt die Jar nicht, und die in src/main machen teils andere Generatoren."""
        self._json("data/%s/tags/%s.json" % (ns, tag), {"values": werte}, ERGAENZT)

    def pruefe(self):
        """Jedes Bild da? Ausschnitte in 0 bis 16? Hat jeder Block ein Rezept?"""
        van = vanilla()
        for n, m in self.modelle.items():
            for t in m.json(self.id)["textures"].values():
                if t.startswith("minecraft:"):
                    ok = "assets/minecraft/textures/%s.png" % t.split(":")[1] in van.namen
                else:
                    ok = t in self.fertig or os.path.exists(os.path.join(HAUPT, "assets", t.split(":")[0], "textures", t.split(":")[1] + ".png"))
                if not ok:
                    raise SystemExit("%s: Bild fehlt: %s" % (n, t))
            for von, bis, *_ in m.teile:
                if min(von) < -16 or max(bis) > 32 or any(a > b for a, b in zip(von, bis)):
                    raise SystemExit("%s: Quader ungueltig: %s %s" % (n, von, bis))
        for n in self.namen + [g for g in self.gegenstaende if g not in GEFUNDEN]:
            if not os.path.exists(os.path.join(ZIEL, "data", self.id, "recipe", n + ".json")):
                raise SystemExit("%s: kein Rezept" % n)

    # ---------------------------------------------------------------- Vorschau

    def _bild(self, ref):
        if ref in self.fertig:
            return np.asarray(self.fertig[ref].convert("RGBA"))[:16 * max(1, self.fertig[ref].width // 16)]
        ns, p = ref.split(":")
        if ns == "minecraft":
            return vanilla().bild(p)
        return np.asarray(Image.open(os.path.join(HAUPT, "assets", ns, "textures", p + ".png")).convert("RGBA"))[:16]

    def zeichne(self, modell, px=9, yaw=35, pitch=28):
        """Schraegbild eines Modells (Vorderseite links vorn)."""
        g = px * 26
        aus = np.empty((g, g, 3))
        aus[:] = (158, 170, 182)
        tiefe = np.full((g, g), 1e9)
        ya, pa = math.radians(yaw), math.radians(pitch)
        rechts = np.array((-math.cos(ya), 0, -math.sin(ya)))
        hin = np.array((-math.sin(ya) * math.cos(pa), -math.sin(pa), math.cos(ya) * math.cos(pa)))
        hoch = np.array((-math.sin(ya) * math.sin(pa), math.cos(pa), math.cos(ya) * math.sin(pa)))
        j = modell.json(self.id)
        for t in j["elements"]:
            (x0, y0, z0), (x1, y1, z1) = t["from"], t["to"]
            ecken = {"north": ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)), "south": ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
                     "east": ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)), "west": ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
                     "up": ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)), "down": ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0))}
            for s, f in t["faces"].items():
                p = np.array(ecken[s], float)
                if "rotation" in t:
                    r = t["rotation"]
                    a, o = math.radians(r["angle"]), np.array(r["origin"], float)
                    c, si = math.cos(a), math.sin(a)
                    m = {"x": ((1, 0, 0), (0, c, -si), (0, si, c)), "y": ((c, 0, si), (0, 1, 0), (-si, 0, c)), "z": ((c, -si, 0), (si, c, 0), (0, 0, 1))}[r["axis"]]
                    p = (p - o) @ np.array(m).T + o
                n = np.cross(p[1] - p[0], p[2] - p[0])
                if np.linalg.norm(n) < 1e-6:
                    continue
                n = -n / np.linalg.norm(n)
                doppelt = min(x1 - x0, y1 - y0, z1 - z0) == 0
                if n @ hin > 0 and not doppelt:
                    continue
                b = self._bild(j["textures"][f["texture"][1:]])
                q = p - 8
                X, Y, Z = q @ rechts * px + g / 2, g / 2 - q @ hoch * px, q @ hin
                ax, bx, ay, by = X[1] - X[0], X[2] - X[0], Y[1] - Y[0], Y[2] - Y[0]
                det = ax * by - bx * ay
                if abs(det) < 1e-6:
                    continue
                ex, ey = np.append(X, X[1] + X[2] - X[0]), np.append(Y, Y[1] + Y[2] - Y[0])
                u0, u1, v0, v1 = max(0, int(ex.min())), min(g - 1, int(ex.max()) + 1), max(0, int(ey.min())), min(g - 1, int(ey.max()) + 1)
                if u1 < u0 or v1 < v0:
                    continue
                gy, gx = np.mgrid[v0:v1 + 1, u0:u1 + 1]
                dx, dy = gx + 0.5 - X[0], gy + 0.5 - Y[0]
                a, c = (dx * by - dy * bx) / det, (dy * ax - dx * ay) / det
                ok = (a >= 0) & (a < 1) & (c >= 0) & (c < 1)
                z = Z[0] + a * (Z[1] - Z[0]) + c * (Z[2] - Z[0])
                uv, k = f["uv"], b.shape[1] / 16
                tu, tv = ((uv[0] + np.clip(a, 0, 0.9999) * (uv[2] - uv[0])) * k).astype(int), ((uv[1] + np.clip(c, 0, 0.9999) * (uv[3] - uv[1])) * k).astype(int)
                farbe = b[np.clip(tv, 0, b.shape[0] - 1), np.clip(tu, 0, b.shape[1] - 1)].astype(float)
                ok &= (farbe[..., 3] > 25) & (z < tiefe[v0:v1 + 1, u0:u1 + 1])
                hell = 1.0 if t.get("shade") is False else {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.62, "west": 0.62}[s]
                al = farbe[..., 3:4] / 255
                teil = aus[v0:v1 + 1, u0:u1 + 1]
                teil[ok] = (farbe[..., :3] * hell * al + teil * (1 - al))[ok]
                voll = ok & (farbe[..., 3] > 200)
                tiefe[v0:v1 + 1, u0:u1 + 1][voll] = z[voll]
        return Image.fromarray(np.clip(aus, 0, 255).astype(np.uint8))

    def bogen(self, datei, spalten=7):
        """Alle Bloecke und Symbole auf einem Blatt."""
        k = []
        for n, r in self.voll.items():
            m = Modell(r)
            m.q((0, 0, 0), (16, 16, 16), r)
            k.append((n, self.zeichne(m, 7)))
        k += [(n, self.zeichne(m, 7)) for n, m in self.modelle.items()]
        k += [(n, Image.alpha_composite(Image.new("RGBA", (176, 176), (139, 139, 139, 255)), self.fertig["%s:item/%s" % (self.id, n)].resize((176, 176), 0)).convert("RGB")) for n in self.gegenstaende]
        k += [("Zauber " + n, s.resize((176, 176), 0)) for n, s in self.symbole.items()]
        g = 182
        o = Image.new("RGB", (spalten * g, math.ceil(len(k) / spalten) * (g + 14)), (60, 64, 72))
        d = ImageDraw.Draw(o)
        for i, (n, b) in enumerate(k):
            x, y = i % spalten * g, i // spalten * (g + 14)
            o.paste(b, (x + (g - b.width) // 2, y))
            d.text((x + 4, y + g), n, fill=(230, 230, 230))
        o.save(datei)


def treppe(m):
    """Alle 40 Zustaende einer Treppe."""
    v = {}
    for r, y0 in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
        for h in ("bottom", "top"):
            for f in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                y = y0
                if f.endswith("left") and h == "bottom":
                    y -= 90
                if f.endswith("right") and h == "top":
                    y += 90
                e = {"model": m + {"s": "", "i": "_innen", "o": "_aussen"}[f[0]]}
                if h == "top":
                    e["x"] = 180
                if y % 360:
                    e["y"] = y % 360
                if len(e) > 1:
                    e["uvlock"] = True
                v["facing=%s,half=%s,shape=%s" % (r, h, f)] = e
    return v


class _Vanilla:
    def __init__(self):
        orte = glob.glob(os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"))
        self.zip = zipfile.ZipFile(orte[0])
        self.namen, self.b = set(self.zip.namelist()), {}

    def bild(self, p):
        if p not in self.b:
            i = Image.open(io.BytesIO(self.zip.read("assets/minecraft/textures/%s.png" % p))).convert("RGBA")
            self.b[p] = np.asarray(i)[:i.width]
        return self.b[p]


_v = []


def vanilla():
    if not _v:
        _v.append(_Vanilla())
    return _v[0]
