"""Schreibt ein Bildskript fuer mod/werkzeuge/sicht.sh: Rundgang durch die leeren Arenen (Ansichten aus gen/arena_<boss>.py),
danach je zwei Bilder mit dem Boss.

    python gen/sicht_arenen.py <datei> <name> [name ...]
    python gen/sicht_arenen.py <datei> --alt <name> ...   dazu ein Bild, nachdem die Zeit gerast ist (20 Minuten Zufallsticks in 4 Sekunden):
                                                          Brennt, schmilzt oder verwelkt etwas in der Kulisse?
"""
import importlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
EVENT = {'sturmauge': 'sturmfront', 'winterherz': 'ewiger_winter', 'glutfuerst': 'aschesommer', 'urwuchs': 'wucherung', 'lichtschlinger': 'ewige_nacht'}


def skript(namen, alt=False):
    z = ['welt vorschau 4242', 'befehl gamemode spectator @a', 'befehl kataklysmen phase cooldown', 'befehl time set 6000', 'befehl weather clear', 'befehl gamerule randomTickSpeed 3',
         'befehl effect clear @a', 'anker 0 0', 'befehl gamemode creative @a']
    for n in namen:
        m = importlib.import_module('arena_' + n)
        ort = lambda w: 'ort ' + ' '.join(str(v) for v in w)
        z += ['befehl kataklysmen start ' + EVENT[n], 'befehl kataklysmen phase active', 'befehl kataklysmen arena', 'warte 30']
        for i, (name, *w) in enumerate(m.ANSICHTEN):
            z += [ort(w), 'warte %d' % (90 if i == 0 else 4), 'bild n_%s_%s' % (n, name)]
        erste = m.ANSICHTEN[0][1:]
        if alt:
            z += ['befehl gamerule randomTickSpeed 1000', 'warte 80', ort(erste), 'warte 4', 'bild n_%s_alt' % n]
            z += [ort(m.ANSICHTEN[3][1:]), 'warte 4', 'bild n_%s_alt2' % n, 'befehl gamerule randomTickSpeed 3']
        z += ['befehl kataklysmen boss 100', ort(erste), 'warte 70', 'bild n_%s_boss1' % n]
        z += ['blick 14 3 160', 'warte 8', 'bild n_%s_boss2' % n, 'befehl kataklysmen phase cooldown', 'warte 10']
    return z + ['ende']


if __name__ == '__main__':
    a = sys.argv[2:]
    with open(sys.argv[1], 'w', newline='\n') as f:
        f.write('\n'.join(skript([n for n in a if n != '--alt'], '--alt' in a)) + '\n')
