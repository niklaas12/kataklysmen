"""Baut die Vorlagen der Arenen (mod/src/main/resources/data/kataklysmen/structure/arena) und prueft die festen Plaetze.

    python gen/arenen.py [name ...]          alle oder nur diese (winterherz glutfuerst sturmauge urwuchs lichtschlinger)
    python gen/arenen.py --blick <ordner> …  dazu eine grobe Vorschau als PNG (echte Bilder: mod/werkzeuge/sicht.sh)
    python gen/arenen.py --probe <ordner> …  nur Vorschau und Pruefung, die Vorlagen bleiben, wie sie sind
"""
import importlib
import multiprocessing
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
NAMEN = ['winterherz', 'glutfuerst', 'sturmauge', 'urwuchs', 'lichtschlinger']


def einer(auftrag):
    name, ordner, sichern = auftrag
    m = importlib.import_module('arena_' + name)
    b = m.baue()
    f = m.pruefe(b)
    import sprungfelder
    f += sprungfelder.ergaenze(b)
    if name != 'sturmauge':                                       # dort steigen Schollen auf
        import pfeiler
        f += pfeiler.ergaenze(b)
    text = b.speichern() if sichern else name + ' (nur Probe)'
    if ordner:
        import arenablick
        arenablick.blicke(b, m.ANSICHTEN, m.STIMMUNG, os.path.join(ordner, 'arena_%s.png' % name))
    return text, f


def main():
    a = sys.argv[1:]
    ordner, sichern = None, True
    if a and a[0] in ('--blick', '--probe'):
        ordner, sichern, a = a[1], a[0] == '--blick', a[2:]
    namen = a or [n for n in NAMEN if os.path.exists(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'arena_%s.py' % n))]
    with multiprocessing.Pool(min(len(namen), 5)) as p:
        fehler = 0
        for text, f in p.imap(einer, [(n, ordner, sichern) for n in namen]):
            print(text)
            for z in f[:8]:
                print('   FEHLER', z)
            fehler += len(f)
    sys.exit(1 if fehler else 0)


if __name__ == '__main__':
    main()
