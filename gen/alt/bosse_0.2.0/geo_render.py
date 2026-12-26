"""Offline-Ansicht eines GeckoLib-Modells (geo.json + Textur + Leuchtmaske) ohne Minecraft.

Ruhepose (ohne Animation), orthografisch, Z-Buffer per Texel-Splatting. Zum Pruefen von Form, Proportion und
Texturlage, nicht pixelgenau wie im Spiel.
Aufruf: python gen/geo_render.py <modell> <textur>[,<textur>...] <ausgabe.png> [yaw=200] [pitch=15] [px=4] [nacht]
"""
import json
import math
import os
import sys

from PIL import Image

ASSETS = os.path.join(os.path.dirname(__file__), "..", "mod", "src", "main", "resources", "assets", "kataklysmen")


def rot(v, r, p):
    """Punkt v um Pivot p mit Bedrock-Rotation r (Grad, Reihenfolge X dann Y dann Z wie GeckoLib Z*Y*X)."""
    x, y, z = v[0] - p[0], v[1] - p[1], v[2] - p[2]
    rx, ry, rz = (math.radians(a) for a in r)
    # GeckoLib negiert X und Y fuer Bedrock-Daten (rechts- vs. linkshaendig)
    rx, ry = -rx, -ry
    c, s = math.cos(rx), math.sin(rx)
    y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(ry), math.sin(ry)
    x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(rz), math.sin(rz)
    x, y = x * c - y * s, x * s + y * c
    return (x + p[0], y + p[1], z + p[2])


def flaechen(c):
    """Die sechs Flaechen eines Quaders: (Ecke oben-links, Richtung u, Richtung v, uv-Rechteck, Helligkeit)."""
    x0, y0, z0 = c["origin"]
    w, h, d = c["size"]
    inf = c.get("inflate", 0)
    x0, y0, z0 = x0 - inf, y0 - inf, z0 - inf
    W, H, D = w + 2 * inf, h + 2 * inf, d + 2 * inf
    u, v = c["uv"]
    x1, y1, z1 = x0 + W, y0 + H, z0 + D
    return [
        ((x1, y1, z0), (-W, 0, 0), (0, -H, 0), (u + d, v + d, w, h), 0.8),          # vorn (Norden)
        ((x0, y1, z1), (W, 0, 0), (0, -H, 0), (u + 2 * d + w, v + d, w, h), 0.8),    # hinten
        ((x1, y1, z1), (0, 0, -D), (0, -H, 0), (u, v + d, d, h), 0.6),               # Osten
        ((x0, y1, z0), (0, 0, D), (0, -H, 0), (u + d + w, v + d, d, h), 0.6),        # Westen
        ((x1, y1, z1), (-W, 0, 0), (0, 0, -D), (u + d, v, w, d), 1.0),               # oben
        ((x1, y0, z0), (-W, 0, 0), (0, 0, D), (u + d + w, v, w, d), 0.5),            # unten
    ]


def render(modell, texturen, aus, yaw=200, pitch=15, px=4, nacht=False):
    geo = json.load(open(os.path.join(ASSETS, "geo", "entity", modell + ".geo.json"), encoding="utf-8"))["minecraft:geometry"][0]
    bones = {b["name"]: b for b in geo["bones"]}
    bilder = []
    for t in texturen:
        tex = Image.open(os.path.join(ASSETS, "textures", "entity", t + ".png")).convert("RGBA")
        gp = os.path.join(ASSETS, "textures", "entity", t + "_glowmask.png")
        glow = Image.open(gp).convert("RGBA") if os.path.exists(gp) else None
        bilder.append(einzel(geo, bones, tex, glow, yaw, pitch, px, nacht))
    breite = sum(b.width for b in bilder)
    hoehe = max(b.height for b in bilder)
    out = Image.new("RGBA", (breite, hoehe), (24, 26, 34, 255) if nacht else (150, 170, 190, 255))
    x = 0
    for b in bilder:
        out.paste(b, (x, hoehe - b.height), b)
        x += b.width
    out.save(aus)


def einzel(geo, bones, tex, glow, yaw, pitch, px, nacht):
    tp, gp = tex.load(), (glow.load() if glow else None)
    ya, pa = math.radians(yaw), math.radians(pitch)

    def kette(name):
        out = []
        while name:
            b = bones[name]
            out.append(b)
            name = b.get("parent")
        return out

    def ansicht(p):
        x, y, z = p
        x, z = x * math.cos(ya) - z * math.sin(ya), x * math.sin(ya) + z * math.cos(ya)
        y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
        return x, y, z

    punkte = []
    for b in geo["bones"]:
        ch = kette(b["name"])
        for c in b.get("cubes", []):
            for (o, du, dv, (u0, v0, fw, fh), licht) in flaechen(c):
                if fw <= 0 or fh <= 0:
                    continue
                n = 3
                for ty in range(int(fh) * n):
                    for tx in range(int(fw) * n):
                        su, sv = (tx + 0.5) / (fw * n), (ty + 0.5) / (fh * n)
                        tu, tv = int(u0 + su * fw), int(v0 + sv * fh)
                        if not (0 <= tu < tex.width and 0 <= tv < tex.height):
                            continue
                        col = tp[tu, tv]
                        if col[3] < 128:
                            continue
                        p = (o[0] + du[0] * su + dv[0] * sv, o[1] + du[1] * su + dv[1] * sv, o[2] + du[2] * su + dv[2] * sv)
                        if "rotation" in c:
                            p = rot(p, c["rotation"], c.get("pivot", c["origin"]))
                        for bb in ch:
                            if "rotation" in bb:
                                p = rot(p, bb["rotation"], bb["pivot"])
                        g = gp[tu, tv] if gp else (0, 0, 0, 0)
                        k = licht * (0.3 if nacht else 1.0)
                        r = [min(255, int(col[i] * k)) for i in range(3)]
                        if g[3] > 8:
                            a = g[3] / 255
                            r = [min(255, int(r[i] * (1 - a) + g[i] * a + (r[i] * a * 0.3))) for i in range(3)]
                        punkte.append((ansicht(p), tuple(r)))
    if not punkte:
        return Image.new("RGBA", (16, 16))
    xs = [p[0][0] for p in punkte]
    ys = [p[0][1] for p in punkte]
    mx, Mx, my, My = min(xs), max(xs), min(ys), max(ys)
    W, H = int((Mx - mx) * px) + 2 * px + 8, int((My - my) * px) + 2 * px + 8
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ip = img.load()
    zb = {}
    s = max(1, int(px / 3 + 0.999))
    for (x, y, z), c in punkte:
        X = int((x - mx) * px) + 4
        Y = int((My - y) * px) + 4
        for yy in range(Y, Y + s):
            for xx in range(X, X + s):
                if 0 <= xx < W and 0 <= yy < H and z < zb.get((xx, yy), 1e9):
                    zb[(xx, yy)] = z
                    ip[xx, yy] = c + (255,)
    return img


if __name__ == "__main__":
    a = sys.argv[1:]
    opt = [x for x in a[3:]]
    render(a[0], a[1].split(","), a[2],
           yaw=float(opt[0]) if len(opt) > 0 else 200, pitch=float(opt[1]) if len(opt) > 1 else 15,
           px=int(opt[2]) if len(opt) > 2 else 4, nacht="nacht" in opt)
