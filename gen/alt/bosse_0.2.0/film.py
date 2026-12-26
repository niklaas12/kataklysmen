"""Filmstreifen einer Boss-Animation ohne Minecraft: eine Zeile je Animation, Bilder in gleichem Abstand.

Die Koerperanimation (erste Animation des Modells, sonst --basis) laeuft mit, die gezeigte Animation hat Vorrang wie im
Spiel. Unter der Bodenlinie ist nichts zu sehen, ausser mit --schwebt.
Aufruf: python gen/film.py <modell> <ausgabe.png> <animation>[,<animation>...] [--textur=x] [--bilder=9] [--px=2]
        [--yaw=25] [--pitch=8] [--basis=stehen] [--schwebt]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

from geo_render import ASSETS, flaechen


def dreh(r):
    """Drehmatrix wie geo_render.rot (Grad, X dann Y dann Z, X und Y negiert)."""
    a, b, c = math.radians(-r[0]), math.radians(-r[1]), math.radians(r[2])
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X


def wert(kf, t):
    """Linear zwischen den Keyframes, davor und danach gehalten."""
    z = sorted((float(k), v if isinstance(v, list) else [v] * 3) for k, v in kf.items()) if isinstance(kf, dict) else [(0.0, kf)]
    if t <= z[0][0]:
        return z[0][1]
    for (a, u), (b, v) in zip(z, z[1:]):
        if t <= b:
            k = (t - a) / (b - a) if b > a else 1
            return [u[i] + (v[i] - u[i]) * k for i in range(3)]
    return z[-1][1]


def punkte(geo, tex, glow):
    """Je Knochen die Texel aller Quader: Positionen und Farben."""
    T, G = np.asarray(tex).astype(float), np.asarray(glow).astype(float) if glow else None
    out = {}
    for b in geo["bones"]:
        P, C = [], []
        for c in b.get("cubes", []):
            for o, du, dv, (u0, v0, w, h), licht in flaechen(c):
                if w <= 0 or h <= 0:
                    continue
                su, sv = np.meshgrid((np.arange(int(w) * 2) + 0.5) / (w * 2), (np.arange(int(h) * 2) + 0.5) / (h * 2))
                su, sv = su.ravel(), sv.ravel()
                tu, tv = (u0 + su * w).astype(int), (v0 + sv * h).astype(int)
                ok = (tu >= 0) & (tv >= 0) & (tu < tex.width) & (tv < tex.height)
                su, sv, tu, tv = su[ok], sv[ok], tu[ok], tv[ok]
                f = T[tv, tu]
                ok = f[:, 3] >= 128
                p = np.array(o) + np.outer(su, du) + np.outer(sv, dv)
                if "rotation" in c:
                    pi = np.array(c.get("pivot", c["origin"]), float)
                    p = (p - pi) @ dreh(c["rotation"]).T + pi
                farbe = f[:, :3] * licht
                if G is not None:
                    a = G[tv, tu, 3:4] / 255
                    farbe = farbe * (1 - a) + G[tv, tu, :3] * a
                P.append(p[ok])
                C.append(farbe[ok])
        if P:
            out[b["name"]] = (np.concatenate(P), np.concatenate(C))
    return out


def bild(geo, teile, pose, yaw, pitch, px, breite, unten, oben, schwebt):
    bones = {b["name"]: b for b in geo["bones"]}
    P, C = [], []
    for name, (p, c) in teile.items():
        n = name
        while n:
            b, q = bones[n], pose.get(n, {})
            pi = np.array(b["pivot"], float)
            r = np.array(b.get("rotation", [0, 0, 0]), float) + np.array(q.get("rotation", [0, 0, 0]), float)
            p = ((p - pi) * np.array(q.get("scale", [1, 1, 1]), float)) @ dreh(r).T + pi + np.array(q.get("position", [0, 0, 0]), float)
            n = b.get("parent")
        ok = np.ones(len(p), bool) if schwebt else p[:, 1] >= -0.5
        P.append(p[ok])
        C.append(c[ok])
    p, c = np.concatenate(P), np.concatenate(C)
    ya, pa = math.radians(yaw), math.radians(pitch)
    x, y, z = p[:, 0], p[:, 1], p[:, 2]
    x, z = x * math.cos(ya) - z * math.sin(ya), x * math.sin(ya) + z * math.cos(ya)
    y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
    B, H = breite * px, (oben - unten) * px
    img = np.full((H, B, 3), (150, 170, 190), np.uint8)
    boden = int((oben - 0) * px)
    if 0 <= boden < H:
        img[boden:, :] = (118, 128, 110)
    folge = np.argsort(-z)
    X, Y = ((x + breite / 2) * px).astype(int)[folge], ((oben - y) * px).astype(int)[folge]
    c = np.clip(c, 0, 255).astype(np.uint8)[folge]
    for dx in range(max(1, px // 2 + 1)):
        for dy in range(max(1, px // 2 + 1)):
            u, v = X + dx, Y + dy
            ok = (u >= 0) & (v >= 0) & (u < B) & (v < H)
            img[v[ok], u[ok]] = c[ok]
    return Image.fromarray(img)


def main(modell, aus, namen, textur=None, bilder=9, px=2, yaw=25, pitch=8, basis=None, schwebt=False, breite=120, unten=-12, oben=130):
    geo = json.load(open(os.path.join(ASSETS, "geo", "entity", modell + ".geo.json"), encoding="utf-8"))["minecraft:geometry"][0]
    anim = json.load(open(os.path.join(ASSETS, "animations", "entity", modell + ".animation.json"), encoding="utf-8"))["animations"]
    pfad = os.path.join(ASSETS, "textures", "entity", (textur or modell))
    tex = Image.open(pfad + ".png").convert("RGBA")
    glow = Image.open(pfad + "_glowmask.png").convert("RGBA") if os.path.exists(pfad + "_glowmask.png") else None
    teile = punkte(geo, tex, glow)
    grund = anim["animation.%s.%s" % (modell, basis)] if basis else next(iter(anim.values()))
    zeilen = []
    for n in namen:
        a = anim["animation.%s.%s" % (modell, n)]
        for i in range(bilder):
            t = a["animation_length"] * i / (bilder - 1)
            pose = {}
            for q in (grund, a):
                tt = t % q["animation_length"] if q.get("loop") else t
                for b, k in q["bones"].items():
                    pose.setdefault(b, {}).update({art: wert(kf, tt) for art, kf in k.items()})
            im = bild(geo, teile, pose, yaw, pitch, px, breite, unten, oben, schwebt)
            ImageDraw.Draw(im).text((4, 3), "%s %.2f s" % (n, t), fill=(20, 20, 30))
            zeilen.append(im)
    w, h = zeilen[0].size
    out = Image.new("RGB", (w * bilder, h * len(namen)))
    for i, im in enumerate(zeilen):
        out.paste(im, (i % bilder * w, i // bilder * h))
    out.save(aus)


if __name__ == "__main__":
    fest = [a for a in sys.argv[1:] if not a.startswith("--")]
    opt = {}
    for a in sys.argv[1:]:
        if a.startswith("--"):
            k, _, v = a[2:].partition("=")
            opt[k] = True if not v else int(v) if v.lstrip("-").isdigit() else v
    main(fest[0], fest[1], fest[2].split(","), **opt)
