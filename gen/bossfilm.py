"""Filme der Bosse aus dem echten Spiel (bilder/bosse/*.gif), zehn Bilder je Sekunde.

    python gen/bossfilm.py skripte                 schreibt zwei Bildskripte nach mod/build
    bash mod/werkzeuge/sicht.sh build/film1.txt build/film2.txt      (dauert rund zwei Minuten)
    python gen/bossfilm.py filme [name ...]        macht aus den Bildern die Filme, alle oder nur diese

Eine Szene: Event, Zahl der Bilder und die Befehle bis zum ersten Bild (client/Vorschau). "halt x y z" stellt den Boss hin und
haelt seine Angriffe an, "ort x y z drehung neigung" stellt die Kamera auf, gemessen von der Mitte des Arenabodens.
"""
import glob
import os
import sys

HIER = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.join(HIER, "..", "mod")
KAMPF = ["befehl kataklysmen boss 100", "warte 100", "angriff -"]

# Zwei Listen, weil zwei Clients gleichzeitig laufen
SZENEN = [
    [("aschenschmied_hammer", "aschesommer", 26, KAMPF + ["halt 0 0 -3", "ort 0 1 -11 0 -6", "warte 10", "angriff hammer"]),
     ("aschenschmied_schwung", None, 22, ["ort -2 1 -10 -20 -6", "angriff schwung"]),
     ("aschenschmied_bruecke", None, 28, ["halt aus", "angriff -", "befehl kataklysmen boss 45", "warte 160", "angriff -", "halt 0 7 -5", "ort -10 4 -19 -34 -2",
                                          "warte 6", "halt aus", "angriff -", "befehl kataklysmen boss 15"]),
     ("winterherz_absturz", "ewiger_winter", 46, KAMPF + ["halt 0 3 -4", "ort 0 0 -9 0 -4", "angriff absturz", "ort 0 1 -20 0 -4"])],
    # Erst warten: Beim ersten Auftritt laedt der Client noch
    [("lichtschlinger_auftritt", "ewige_nacht", 46, ["ort 0 0 -34 0 -14", "warte 220", "befehl kataklysmen boss 100", "warte 4"]),
     ("sturmauge_sturz", "sturmfront", 42, KAMPF + ["halt 0 1 2", "ort 0 0 -8 0 -8", "angriff sturz", "ort 9 2 -16 48 -6"]),
     ("urwuchs_waechst", "wucherung", 56, KAMPF + ["halt 4 4 26", "ort 2 6 13 -8 0", "warte 10", "befehl kataklysmen boss 45"])],
]


def skripte():
    for nr, szenen in enumerate(SZENEN, 1):
        z = ["welt vorschau 4242", "befehl gamemode spectator @a", "befehl kataklysmen phase cooldown", "befehl time set 6000",
             "befehl effect clear @a", "anker 0 0", "befehl gamemode creative @a"]
        for name, event, zahl, vorher in szenen:
            if event:
                z += ["befehl kataklysmen phase cooldown", "warte 10", "befehl kataklysmen start " + event, "befehl kataklysmen phase active",
                      "befehl kataklysmen arena", "warte 40", "gesund", "ort 0 0 -18 0 -4"]
            z += vorher
            for i in range(zahl):
                z += ["warte 2", "bild film_%s_%02d" % (name, i)]
        p = os.path.join(MOD, "build", "film%d.txt" % nr)
        with open(p, "w", newline="\n") as f:
            f.write("\n".join(z + ["ende"]) + "\n")
        print(os.path.normpath(p))


def filme(nur):
    from PIL import Image
    for name, zahl in [(s[0], s[2]) for szenen in SZENEN for s in szenen if not nur or s[0] in nur]:
        bilder = sorted(glob.glob(os.path.join(MOD, "run-sicht*", "screenshots", "vorschau_film_%s_*.png" % name)))[:zahl]
        if not bilder:
            print(name, "keine Bilder")
            continue
        ims = [Image.open(b).convert("RGB").resize((560, 315), Image.LANCZOS) for b in bilder]
        # Eine Farbtafel fuer alle Bilder, sonst flackert der Hintergrund
        probe = Image.new("RGB", (560, 315 * 6))
        for k in range(6):
            probe.paste(ims[k * (len(ims) - 1) // 5], (0, 315 * k))
        tafel = probe.quantize(160, method=Image.Quantize.MEDIANCUT)
        ps = [im.quantize(palette=tafel, dither=Image.Dither.NONE) for im in ims]
        ziel = os.path.normpath(os.path.join(HIER, "..", "bilder", "bosse", name + ".gif"))
        ps[0].save(ziel, save_all=True, append_images=ps[1:], duration=100, loop=0, optimize=True)
        print(name, len(ims), "Bilder,", os.path.getsize(ziel) // 1024, "KB")


if __name__ == "__main__":
    if sys.argv[1:2] == ["skripte"]:
        skripte()
    elif sys.argv[1:2] == ["filme"]:
        filme(sys.argv[2:])
    else:
        print(__doc__)
