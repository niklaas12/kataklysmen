"""Zauber und Deko von Kataklysmen: je Kataklysmus ein Zauber, eine Laterne, ein Baustein, eine Trophaee und mehr.

    python werkzeuge/zauberdeko/inhalt.py [--bild vorschau.png]
"""
from bau import Bild, Modell, Symbol, Werkstatt, geflecht, laterne, mische, ton, ziegel

EIS = ["#06232e", "#0b3a48", "#11687a", "#2fb3cf", "#9ceef7", "#ffffff"]
FEUER = ["#2b0906", "#5c1509", "#a8300c", "#ec6a14", "#ffc04a", "#fff3b0"]
BLITZ = ["#050620", "#0a0f52", "#152ab8", "#2f7bf0", "#93d8ff", "#ffffff"]
NATUR = ["#0e1508", "#1f2f10", "#3c5a1c", "#6c9a2e", "#b4d65a", "#f2ffc4"]
TIEFE = ["#04050c", "#120d28", "#2b1a52", "#5b2f96", "#a567e0", "#f1d8ff"]

w = Werkstatt("kataklysmen")

# ------------------------------------------------------------------------------------------------ Zauber

s = Symbol(EIS, 3)
s.kreis(7.5, 8, 7.2, 0.42, 6.2).kreis(7.5, 8, 5.0, 0.6, 4.2)
s.muster([".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."], {"#": 0.98}, 4, 5).muster(["..", "#."], {"#": 0.72}, 9, 8)
w.zauber("herzschlag_des_winters", "Herzschlag des Winters", "Heartbeat of Winter",
         "Vier Herzschläge laufen als Frostringe durch den Boden. Jeder verletzt und kühlt aus, wer alle vier abbekommt, erstarrt.",
         "Four heartbeats run through the ground as rings of frost. Each one wounds and chills, whoever takes all four freezes solid.", s)

s = Symbol(FEUER, 5, glanz=(8, 13))
for x, y in ((3, 2), (10, 1), (13, 6)):
    s.strich([(x + 3, y - 4), (x, y + 1)], 0.5, 0.5, 0.36).kreis(x - 0.5, y + 2, 1.6, 0.68).kreis(x - 0.5, y + 2, 0.8, 0.95)
s.strich([(6, 5), (6, 9)], 0.62, 0.8, 0.4).kreis(6, 10.5, 2.6, 0.7).kreis(6, 10.5, 1.4, 0.98).hell((s.y >= 14), 0.55).hell((s.y == 14) & (abs(s.x - 6) < 5), 0.88)
w.zauber("schlackenregen", "Schlackenregen", "Slag Rain",
         "Glühende Schlacke fällt auf die Stelle, auf die du schaust. Zeichen am Boden zeigen, wo der nächste Brocken einschlägt.",
         "Glowing slag falls where you look. Marks on the ground show where the next chunk will hit.", s)

s = Symbol(BLITZ, 7)
s.kreis(7.5, 7.5, 7.4, 0.42, 5.2).kreis(7.5, 7.5, 6.2, 0.62, 5.4)
s.strich([(1, 4), (3, 6), (2, 8), (4, 11)], 0.95, 0.45, 0.6).strich([(14, 11), (12, 9), (13, 7), (11, 3)], 0.95, 0.45, 0.6)
s.setze(((s.x - 7.5) ** 2 / 16 + (s.y - 7.5) ** 2 / 5) <= 1, 0.7).setze(((s.x - 7.5) ** 2 + (s.y - 7.5) ** 2) <= 2.6, 0.04).setze((s.x == 8) & (s.y == 7), 0.98)
w.zauber("auge_des_sturms", "Auge des Sturms", "Eye of the Storm",
         "Um dich steht ein Wirbel, in seiner Mitte ist es still. Geschosse verwehen, und wer den Wirbel durchquert, wird getroffen und fortgerissen.",
         "A whirl rises around you with calm at its heart. Projectiles are blown away, and whoever crosses the whirl is struck and swept off.", s)

s = Symbol(NATUR, 9, glanz=(12, 3))
s.strich([(1, 14), (5, 12), (9, 8), (14, 2)], 0.62, 1.2, 0.4).strich([(1, 13.5), (5, 11.5), (9, 7.5), (14, 1.5)], 0.8, 0.4)
for a, b in (((4, 12), (3, 8)), ((7, 10), (6, 5)), ((10, 7), (9, 2)), ((6, 11), (10, 13)), ((9, 8), (13, 10)), ((12, 5), (15, 7))):
    s.strich([a, b], 0.95, 0.35, 0.55)
w.zauber("dornengang", "Dornengang", "Path of Thorns",
         "Dornen brechen in einer Bahn vor dir aus dem Boden, verletzen und halten fest.",
         "Thorns burst from the ground in a line before you, wounding and holding fast.", s)

s = Symbol(TIEFE, 11, grund=0.02, glanz=(7.5, 7.5))
s.kreis(7.5, 7.5, 6.6, 0.55, 5.4).kreis(7.5, 7.5, 5.4, 0.9, 4.7).setze(((s.x - 7.5) ** 2 + (s.y - 7.5) ** 2) <= 20, 0.03)
for a, b in (((0, 1), (4, 4)), ((15, 0), (11, 4)), ((0, 14), (4, 11)), ((15, 15), (11, 11))):
    s.strich([a, b], 0.72, 0.4, 0.42)
s.muster(["#....#", ".#..#."], {"#": 0.98}, 5, 6).muster(["#.#.#.", ".#.#.#"], {"#": 0.62}, 5, 9)
w.zauber("lichtfrass", "Lichtfraß", "Lightdevourer",
         "Schattenstränge greifen nach den nächsten Feinden, zehren an ihnen und heilen dich. Wer im Hellen steht, verliert mehr.",
         "Strands of shadow reach for the nearest enemies, feed on them and heal you. Those standing in light lose more.", s)

for k, de, en in (("schaden", "%s Schaden", "%s Damage"), ("radius", "%s Blöcke Radius", "%s Block Radius"), ("dauer", "%s Sekunden", "%s Seconds"),
                  ("brocken", "%s Brocken", "%s Chunks"), ("laenge", "%s Blöcke lang", "%s Blocks long"), ("ziele", "bis zu %s Ziele", "up to %s Targets")):
    w.text("zauber.kataklysmen." + k, de, en)

# ------------------------------------------------------------------------------------------------ Bausteine


def funkeln(farbe, zahl):
    def f(b, r):
        for _ in range(zahl):
            x, y = int(r.integers(1, 14)), int(r.choice((2, 3, 4, 10, 11, 12)))
            b.p(x, y, farbe)
    return f


def frost(b, r):
    for x, y in ((2, 1), (3, 1), (4, 2), (11, 1), (12, 2), (13, 2), (6, 9), (7, 9), (8, 10), (1, 10), (14, 9)):
        b.p(x, y, "#e4f7fb")
    b.feld(0, 7, 5, 7, "#8fbcd2").feld(10, 15, 14, 15, "#8fbcd2")


def glut(b, r):
    for x, y, c in ((5, 7, "#ff9a2e"), (6, 7, "#ffd05a"), (7, 7, "#ff9a2e"), (8, 7, "#c4461a"), (15, 3, "#c4461a"), (15, 4, "#ff9a2e"), (15, 5, "#c4461a"),
                    (7, 11, "#c4461a"), (7, 12, "#ff9a2e"), (7, 13, "#ffd05a"), (7, 14, "#ff9a2e"), (12, 15, "#c4461a"), (13, 15, "#ff9a2e")):
        b.p(x, y, c)


def niete(b, r):
    for x, y in ((1, 1), (13, 1), (1, 5), (13, 5), (9, 9), (5, 9), (9, 13), (5, 13)):
        b.p(x, y, "#c98a5a").p(x, y + 1, ton("#5f7f82", -0.3))
    for x, y in ((4, 2), (5, 3), (4, 4), (5, 4)):
        b.p(x + 2, y, "#a8d5cf")


w.bausatz("raureifziegel", "Raureifziegel", "Hoarfrost Bricks", ziegel("#a6cbdd", "#6d9ab5", 21, 0.09, frost), mauer=True)
w.bausatz("schlackenziegel", "Schlackenziegel", "Slag Bricks", ziegel("#4b4146", "#2a2227", 22, 0.1, glut), mauer=True)
w.bausatz("gewitterziegel", "Gewitterziegel", "Thunder Bricks", ziegel("#5f7f82", "#38504f", 23, 0.09, niete), mauer=True)
w.bausatz("wurzelflechtwerk", "Wurzelflechtwerk", "Root Wickerwork", geflecht("#8d6742", "#71803f", "#38281b"), "axe")
w.bausatz("nachtziegel", "Nachtziegel", "Night Bricks", ziegel("#352d4a", "#1c172b", 25, 0.09, funkeln("#cdb8f5", 4)), mauer=True)
for n, stoff, stein in (("raureifziegel", "frostkristall", "minecraft:stone_bricks"), ("schlackenziegel", "glutasche", "minecraft:deepslate_bricks"), ("gewitterziegel", "sturmglas", "minecraft:tuff_bricks"),
                        ("wurzelflechtwerk", "wuchersporen", "minecraft:mangrove_roots"), ("nachtziegel", "schattenstaub", "minecraft:polished_blackstone_bricks")):
    w.rezept(n, ["###", "#x#", "###"], {"#": stein, "x": "kataklysmen:" + stoff}, 8)

# ------------------------------------------------------------------------------------------------ Laternen

for n, de, en, rahmen, gl, li, stoff in (
        ("eislaterne", "Eislaterne", "Ice Lantern", "#7fa9c4", "#8fe4f2", "#ffffff", "frostkristall"),
        ("glutlaterne", "Glutlaterne", "Ember Lantern", "#3c3236", "#f08a2a", "#ffe08a", "glutasche"),
        ("sturmlaterne", "Sturmlaterne", "Storm Lantern", "#4c7d78", "#6aa6f0", "#e6f7ff", "sturmglas"),
        ("bluetenlaterne", "Blütenlaterne", "Blossom Lantern", "#6f7f3a", "#f07fa8", "#ffe3a0", "wuchersporen"),
        ("schattenlaterne", "Schattenlaterne", "Shadow Lantern", "#2a2338", "#7b45c0", "#d9b0ff", "schattenstaub")):
    w.laterne(n, de, en, laterne(rahmen, gl, li))
    w.rezept(n, ["nnn", "nxn", "nnn"], {"n": "minecraft:iron_nugget", "x": "kataklysmen:" + stoff}, 2)

# ------------------------------------------------------------------------------------------------ Einzelstuecke

# Sturmglas-Barometer: Kolben auf Holzfuss, die Fluessigkeit zeigt das Wetter
for i, (f, t) in enumerate((("#8fd0e8", "#dff6ff"), ("#5f86b8", "#a8c4e6"), ("#4a3f86", "#ffe36a"))):
    b = Bild(16, 16, f).flecken(40 + i, 0.08)
    r = [(3, 3), (9, 5), (6, 9), (12, 11), (4, 13)] if i < 2 else [(5, 2), (6, 3), (7, 4), (6, 5), (5, 6), (6, 7), (7, 8), (11, 6), (12, 7), (11, 8), (10, 9), (11, 10)]
    for x, y in r:
        b.p(x, y, t)
    w.textur("sturmglas_%d" % i, b)
w.textur("kolbenglas", Bild(16, 16).rahmen(0, 0, 15, 15, "#e4f4f8", 150).linie(2, 3, 2, 8, "#ffffff").linie(3, 2, 5, 2, "#ffffff"))
HOLZ, GOLD = "minecraft:block/stripped_dark_oak_log", "minecraft:block/gold_block"


def barometer(stufe):
    m = Modell(HOLZ, "translucent")
    m.q((4, 0, 4), (12, 2, 12), HOLZ).q((5, 2, 5), (11, 3, 11), GOLD)
    m.q((6.5, 3.5, 6.5), (9.5, [5.5, 8, 10.5][stufe], 9.5), "sturmglas_%d" % stufe, hell=stufe == 2)
    m.q((6, 3, 6), (10, 12, 10), "kolbenglas", uv=(0, 0, 16, 16)).q((7, 12, 7), (9, 14, 9), "kolbenglas", uv=(0, 0, 8, 8)).q((6.5, 13.5, 6.5), (9.5, 15, 9.5), GOLD)
    return m


# drei Zustaende, dazu die Richtungen: der Blockzustand wird hier von Hand geschrieben
w.deko("sturmglas_barometer", "Sturmglas-Barometer", "Storm Glass Barometer", barometer(0), "axe")
v = {}
for st in range(3):
    m = w._modell("sturmglas_barometer_%d" % st, barometer(st).json(w.id))
    for r, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        v["facing=%s,wetter=%d" % (r, st)] = dict(model=m, **({"y": y} if y else {}))
w._zustand("sturmglas_barometer", {"variants": v})
w.rezept("sturmglas_barometer", [" g ", " x ", "ddd"], {"g": "minecraft:glass_bottle", "x": "kataklysmen:sturmglas", "d": "minecraft:dark_oak_planks"})

# Glutschale
STEIN, KOHLE = "minecraft:block/polished_blackstone", "minecraft:block/coal_block"
w.textur("glutbett", Bild(16, 16, "#3a2220").flecken(50, 0.2).muster(
    ["..a..b..a...ab..", ".abb.....abb....", "..ba...a..ba..a.", "a....abb.....abb", "b.a...ba..a...b.", "..bb.....abb....", ".a.b.a...ba...a.", "abb...abb....abb"] * 2,
    {"a": "#ff8a24", "b": "#ffd25c"}))


def schale(an):
    m = Modell(STEIN)
    m.q((5, 0, 5), (11, 2, 11), STEIN).q((6.5, 2, 6.5), (9.5, 7, 9.5), STEIN)
    m.q((3, 7, 3), (13, 9, 13), STEIN).q((2, 9, 2), (14, 12, 3), STEIN).q((2, 9, 13), (14, 12, 14), STEIN).q((2, 9, 3), (3, 12, 13), STEIN).q((13, 9, 3), (14, 12, 13), STEIN)
    m.q((3, 9, 3), (13, 11, 13), "glutbett" if an else KOHLE, hell=an)
    return m


w.deko("glutschale", "Glutschale", "Ember Bowl", schale(True), "pickaxe", aus=schale(False))
w.rezept("glutschale", ["bxb", " b ", "bbb"], {"b": "minecraft:polished_blackstone", "x": "kataklysmen:glutasche"})

# Eiszapfen
w.textur("eiszapfen", Bild(16, 16).muster([
    "aaaaaaaaaaaaaaaa", "abbabbbabbabbbab", "abb.bbbabb.bbbab", ".bb.bcb.bb.bcb.b", ".bc.bcb.bc.bcb.b", ".b..bcb.b..bcb.b", ".b...cb.b...c..b",
    ".b...c..b...c..c", ".c...c..c...c...", ".....c......c...", ".....c..........", ".....c.........."], {"a": "#e8f8fc", "b": "#a9d8ea", "c": "#d8f3fa"}))
m = Modell("eiszapfen", "cutout")
for z in (3, 8, 13):
    m.q((0, 0, z), (16, 16, z), "eiszapfen", uv=(0, 0, 16, 16) if z != 8 else (16, 0, 0, 16), nur=("north", "south"))
for x in (5, 11):
    m.q((x, 0, 0), (x, 16, 16), "eiszapfen", uv=(0, 0, 16, 16), nur=("east", "west"))
w.deko("eiszapfen", "Eiszapfen", "Icicles", m, "pickaxe", bild="kataklysmen:block/eiszapfen")
w.rezept("eiszapfen", ["iii", "i i", " x "], {"i": "minecraft:ice", "x": "kataklysmen:frostkristall"}, 12)

# Wucherampel: haengender Korb mit leuchtenden Blueten
w.textur("wucherbluete", Bild(16, 16).muster([
    "................", "...pp......yy...", "..pyyp....yppy..", "..pyyp.g..yppy..", "...pp..gg..yy...", "...g..gGg..g....", "..gg.gGg.g.gg...", ".gGgggg.gGggGg..",
    ".g.gGg.gGg.g.gg.", "....gggGg..gGg..", ".pp..gGgg.gg.pp.", "pyyp.gg.gGg.pyyp", "pyyp..gGgg..pyyp", ".pp....gg....pp."], {"p": "#ee6f9d", "y": "#ffe27a", "g": "#5f8a34", "G": "#86b04a"}))
w.textur("wucherranke", Bild(16, 16).muster([
    "..g....G.....g..", "..gG...g....Gg..", "...g..Gg.....g..", "..Gg...gG...gG..", "..g....g.....g..", "..gG..pg....Gg..", "...g.pyp.....g..", "..Gg..p......gG.",
    "..g..........g..", ".pg.........Gg..", "pyp..........p..", ".p..........pyp.", ".............p.."], {"p": "#ee6f9d", "y": "#ffe27a", "g": "#5f8a34", "G": "#86b04a"}))
KORB = "wurzelflechtwerk"
m = Modell(KORB, "cutout")
m.q((3, 4, 3), (13, 9, 13), KORB).q((4, 3, 4), (12, 4, 12), KORB).q((3.5, 9, 3.5), (12.5, 9.5, 12.5), "minecraft:block/moss_block")
m.kreuz("wucherbluete", 1, 8, 15, 20, uv=(0, 0, 16, 14))
for r in ("n", "o", "s", "w"):
    a = {"n": ((3, -6, 2.8), (13, 7, 2.8), ("north", "south")), "s": ((3, -6, 13.2), (13, 7, 13.2), ("north", "south")), "o": ((13.2, -6, 3), (13.2, 7, 13), ("east", "west")), "w": ((2.8, -6, 3), (2.8, 7, 13), ("east", "west"))}[r]
    m.q(a[0], a[1], "wucherranke", uv=(0, 0, 16, 16), nur=a[2])
for x, z, wi in ((3.5, 8, -22.5), (12.5, 8, 22.5)):
    m.q((x - .5, 9, 7.5), (x + .5, 17, 8.5), "minecraft:block/chain", ("z", wi, (x, 9, 8)), uv=(3, 0, 4, 8))
w.deko("wucherampel", "Wucherampel", "Overgrown Hanging Basket", m, "axe")
w.rezept("wucherampel", [" c ", "fxf", " f "], {"c": "minecraft:chain", "f": "kataklysmen:wurzelflechtwerk", "x": "kataklysmen:wuchersporen"}, 2)

# Schwarze Sonne: Wandschmuck
w.textur("schwarze_sonne", Bild(32, 32).kreis(15.5, 15.5, 10.4, "#1b1430").kreis(15.5, 15.5, 10.4, "#d9a7ff", 9.2).kreis(15.5, 15.5, 11.6, "#8f56d6", 10.4).kreis(12, 12, 2, "#2b2148"))
m = Modell("nachtziegel", "cutout")
m.q((1, 1, 15), (15, 15, 15.9), "schwarze_sonne", uv=(3, 3, 13, 13), nur=("north",), hell=True)
m.q((3, 3, 15), (13, 13, 16), "minecraft:block/polished_blackstone", nur=("east", "west", "up", "down", "south"))
for wi in (0, 45):
    d = ("z", wi, (8, 8, 15)) if wi else None
    m.q((7.25, 14, 15.2), (8.75, 17 if not wi else 16.4, 15.8), GOLD, d).q((7.25, -1 if not wi else -.4, 15.2), (8.75, 2, 15.8), GOLD, d)
    m.q((14, 7.25, 15.2), (17 if not wi else 16.4, 8.75, 15.8), GOLD, d).q((-1 if not wi else -.4, 7.25, 15.2), (2, 8.75, 15.8), GOLD, d)
w.deko("schwarze_sonne", "Schwarze Sonne", "Black Sun", m, "pickaxe")
w.rezept("schwarze_sonne", [" g ", "gxg", " g "], {"g": "minecraft:gold_ingot", "x": "kataklysmen:schattenstaub"})

# Trophaeen: Sockel im Stil des Kataklysmus, die Figur zeichnet das Spiel (TrophaeRenderer)
for n, stoff, de, en, stein, kante in (
        ("winterherz", "frostkristall", "Trophäe: Das Winterherz", "Trophy: The Winterheart", "raureifziegel", "minecraft:block/packed_ice"),
        ("glutfuerst", "glutasche", "Trophäe: Der Aschenschmied", "Trophy: The Ash Smith", "schlackenziegel", "minecraft:block/magma"),
        ("sturmauge", "sturmglas", "Trophäe: Das Sturmauge", "Trophy: The Storm Eye", "gewitterziegel", "minecraft:block/oxidized_copper"),
        ("urwuchs", "wuchersporen", "Trophäe: Der Urwuchs", "Trophy: The Primal Growth", "wurzelflechtwerk", "minecraft:block/moss_block"),
        ("lichtschlinger", "schattenstaub", "Trophäe: Der Lichtschlinger", "Trophy: The Lightdevourer", "nachtziegel", "minecraft:block/crying_obsidian")):
    m = Modell(stein).q((1, 0, 1), (15, 2, 15), stein).q((2.5, 2, 2.5), (13.5, 4, 13.5), kante).q((2, 4, 2), (14, 5, 14), stein)
    m.q((5, 2.4, 2.2), (11, 3.8, 2.5), GOLD, nur=("north", "up", "down", "east", "west"))
    w.deko("trophaee_" + n, de, en, m, "pickaxe")
    w.rezept("trophaee_" + n, ["xxx", "xgx", "bbb"], {"x": "kataklysmen:" + stoff, "g": "minecraft:gold_block", "b": "kataklysmen:" + stein})

# ------------------------------------------------------------------------------------------------ Kreaturen

for n, de, en in (("frostling", "Frostling", "Frostling"), ("eiskoloss", "Eiskoloss", "Ice Colossus"), ("schlackenkrabbler", "Schlackenkrabbler", "Slag Crawler"),
                  ("aschengeist", "Aschengeist", "Ash Wraith"), ("boeenwicht", "Böenwicht", "Gust Imp"), ("donnerwidder", "Donnerwidder", "Thunder Ram"),
                  ("dornenlauerer", "Dornenlauerer", "Thornlurker"), ("sporenspeier", "Sporenspeier", "Spore Spitter"),
                  ("lichtfresser", "Lichtfresser", "Light Eater"), ("finsterling", "Finsterling", "Gloomwalker")):
    w.text("entity.kataklysmen." + n, de, en)
    w.text("item.kataklysmen.%s_spawn_egg" % n, de + "-Spawn-Ei", en + " Spawn Egg")
    w._json("assets/kataklysmen/models/item/%s_spawn_egg.json" % n, {"parent": "minecraft:item/template_spawn_egg"})
for n, stoff, chance in (("frostling", "frostkristall", 0.25), ("eiskoloss", "frostkristall", 1.0), ("schlackenkrabbler", "glutasche", 0.3), ("aschengeist", "glutasche", 0.35), ("boeenwicht", "sturmglas", 0.25),
                         ("donnerwidder", "sturmglas", 0.6), ("dornenlauerer", "wuchersporen", 0.3), ("sporenspeier", "wuchersporen", 0.35), ("lichtfresser", "schattenstaub", 0.25), ("finsterling", "schattenstaub", 0.6)):
    w._json("data/kataklysmen/loot_table/entities/%s.json" % n, {"type": "minecraft:entity", "pools": [{"rolls": 1, "bonus_rolls": 0,
            "conditions": [{"condition": "minecraft:killed_by_player"}, {"condition": "minecraft:random_chance_with_enchanted_bonus", "enchantment": "minecraft:looting", "unenchanted_chance": chance,
                            "enchanted_chance": {"type": "minecraft:linear", "base": min(1, chance + 0.06), "per_level_above_first": 0.06}}],
            "entries": [{"type": "minecraft:item", "name": "kataklysmen:" + stoff}]}]})
w.ende()
