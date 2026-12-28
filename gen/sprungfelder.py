"""Zusaetzliche Sprungfelder: Sperrt ein Boss eine Ebene, werfen ihre Felder auf eine sichere. Von jeder Stelle einer Ebene muss
deshalb eines zu Fuss erreichbar sein. Das Skript sucht die Plaetze selbst (nach pruefe_wege, vor den Pfeilern) und baut dort
dasselbe Feld wie am ersten Ort duese der Arena."""
import math
from collections import deque

STUFEN = (-1, 3.5, 10)                  # wie Ebenen.Stock in Java
STUFEN_STURM = (5.5, 13)                # wie SturmaugeArena.Stock
WEG = 24                                # so viele Schritte sind es hoechstens
JE_EBENE = 5                            # so viele kommen je Ebene hoechstens dazu
VON_HAND = {'lichtschlinger': [(-31, 9, -24)]}  # entlegene Ecken, die die Suche auslaesst
FEST = {'mitte': 5, 'auftritt': 5, 'start': 6, 'turm': 5, 'boden': 5, 'amboss': 6, 'gong': 3, 'erde': 4, 'knoten': 4, 'altar': 4, 'becken': 4,
        'saeule': 4, 'schutz': 3, 'arm': 4, 'landung': 2.6, 'sonne': 4, 'licht': 3, 'lampe': 3, 'dorn': 3, 'insel': 5}


def stock(y, stufen):
    return sum(y >= k for k in stufen)


def wege(gut, quellen):
    """Schritte von jeder Stelle bis zur naechsten Quelle: hoechstens einen Block hinauf, drei hinunter."""
    weit = {q: 0 for q in quellen if q in gut}
    offen = deque(weit)
    while offen:
        p = offen.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (-1, 0, 1, 2, 3):          # der Vorgaenger liegt so viel hoeher
                q = (p[0] + dx, p[1] + dy, p[2] + dz)
                if q in gut and q not in weit:
                    weit[q] = weit[p] + 1
                    offen.append(q)
    return weit


def ergaenze(b):
    stufen = STUFEN_STURM if b.name == 'sturmauge' else STUFEN
    gut, r = b.gut, b.r
    leer = [s.split('[')[0] in ('air', 'light') for s in b.palette]
    alt = [tuple(p) for p in b.punkte['duese']]
    feld = [[b.a[alt[0][0] + i + r, alt[0][1] - 1 - b.unten, alt[0][2] + j + r] for j in (-1, 0, 1)] for i in (-1, 0, 1)]
    besetzt = [(q, w) for n, w in FEST.items() for q in b.punkte.get(n, [])] + [((x, 1, z), 7) for x, z in getattr(b, 'pfeiler_zuerst', [])]
    ruhe = [tuple(p) for p in b.punkte.get('ruhefeld', [])]          # liegen schon, werfen aber nur, wenn ihre Ebene gesperrt ist
    krater = b.zonen.get('krater')

    def hoch(x, y, z):
        """So viele Bloecke Luft ueber dem ganzen Feld."""
        n = 0
        while y + n <= b.oben and n < 14 and all(leer[b.a[x + i + r, y + n - b.unten, z + j + r]] for i in (-1, 0, 1) for j in (-1, 0, 1)):
            n += 1
        return n if y + n <= b.oben else 14

    neu, bericht = list(VON_HAND.get(b.name, [])), []
    assert all((x + i, y, z + j) in gut for x, y, z in neu for i in (-1, 0, 1) for j in (-1, 0, 1)), 'Sprungfeld von Hand ohne Boden'
    for s in range(len(stufen) + 1):
        ebene = {p for p in gut if p[1] > -10 and math.hypot(p[0], p[2]) < 44 and stock(p[1], stufen) == s and (krater is None or not krater[p[0] + r, p[2] + r])}
        platz = {}
        for x, y, z in ebene:
            if any(math.dist((x, y, z), q) < w for q, w in besetzt) or not all((x + i, y, z + j) in ebene for i in (-1, 0, 1) for j in (-1, 0, 1)):
                continue
            if any(k[0] - 2 <= x <= k[3] + 2 and k[1] - 1 <= y <= k[4] + 2 and k[2] - 2 <= z <= k[5] + 2 for n, l in b.kaesten.items() if n != 'glas' for k in l):
                continue
            h = hoch(x, y, z)
            if h >= 4:
                platz[x, y, z] = h
        felder = [p for p in alt + neu + ruhe if stock(p[1], stufen) == s]
        aufgegeben = set()
        for _ in range(JE_EBENE):
            weit = wege(gut, felder)
            fern = {p: weit.get(p, 99) for p in ebene if weit.get(p, 99) > WEG and p not in aufgegeben}
            wahl, bester = None, 11
            # Das Feld, das den meisten zu fernen Stellen hilft
            for p in sorted(platz)[::3]:
                if any(math.dist(p, q) < 10 for q in felder) or weit.get(p, 99) <= WEG / 2:
                    continue
                n = sum(1 for q in fern if abs(q[0] - p[0]) + abs(q[2] - p[2]) <= WEG and abs(q[1] - p[1]) <= 6)
                n += platz[p] * 0.5
                if n > bester:
                    wahl, bester = p, n
            if wahl is None:
                break
            hilft = sum(1 for q, w in wege(gut, [wahl]).items() if q in fern and w <= WEG)
            if hilft < 12:
                aufgegeben |= {q for q in fern if math.dist(q, wahl) < 6}
                platz = {p: h for p, h in platz.items() if math.dist(p, wahl) > 3}
                continue
            felder.append(wahl)
            neu.append(wahl)
        weit = wege(gut, felder)
        if ebene:
            zu = sum(weit.get(p, 99) > WEG for p in ebene)
            bericht.append('Ebene %d: %d Felder, %d%% nah' % (s, len(felder), 100 - 100 * zu // len(ebene)))
    for x, y, z in neu:
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                b.a[x + i + r, y - 1 - b.unten, z + j + r] = feld[i + 1][j + 1]
        for m in b.zonen.values():                                  # ein Feld wird nie geflutet oder verdorben
            m[x - 1 + r:x + 2 + r, z - 1 + r:z + 2 + r] &= y != 1
    b.punkte['duese'] = [list(p) for p in alt + neu]
    print('%-14s neue Sprungfelder %s; %s' % (b.name, neu, ', '.join(bericht)))
    return []
