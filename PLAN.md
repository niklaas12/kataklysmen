# Plan: Kataklysmen bis zur fertigen Version

Stand 2026-12-25. Das Konzept steht in [kataklysmen-konzept.md](kataklysmen-konzept.md), was gebaut ist in [LIESMICH.md](LIESMICH.md).

## Stilregel (Entscheidung 2026-12-24)

- **Vorbild ist „Wesen der Fremde“:** flächige Formen mit wenigen Tönen, kein Pixelrauschen, klare Köpfe mit Augen, Pfoten statt Kastenfüße, bewegte Kiefer, Ohren und Schwänze. Die Regeln stehen in `_tools/fremde/FORMATE.md`, Abschnitt Modell.
- **Rifts & Relics ist nie Vorbild für das Aussehen.** Es weicht zu weit vom Minecraft-Stil ab. Anregung waren nur der Ablauf seiner Bosskämpfe (Ausholen, Schlag, Erholung bei jedem Angriff) und der Aufbau seiner Kampfplätze (Blickachse, Größe, Licht, Deckung). Code, Bilder und Bauten daraus werden nicht verwendet (alle Rechte vorbehalten).
- **Arenen:** nur Vanilla-Blöcke, je Arena ein eigener Ort mit einem klaren Blickfang hinter dem Boss. Kein Kreis als Grundform, mehrere begehbare Ebenen mit mehreren Wegen dazwischen, Deckung im Kampfraum. Die Arena verändert sich im Kampf.
- **Bosse:** bewegen sich durch die ganze Arena und folgen den Spielern auf jede Ebene. Jeder Angriff kündigt sich mit einer Bewegung und einem Zeichen am Boden an.

## Stufen

| Stufe | Inhalt | Stand |
|---|---|---|
| 0 | Fundament (Version 0.2.0): Startlogik und Kalender, Sieg und Nachlauf, Ablauf der Bosse, Warnfarben, Nebel und Farben mit Distant Horizons, Anbindung an Fremde und Braumeister, Namen, Kampfprotokoll. Vorgezogen am 2026-12-24: alle fünf Arenen neu mit mehreren Ebenen, alle fünf Bosse neu gebaut, animiert und beweglich, Zeichen am Boden statt Partikel | gebaut, automatisch getestet und am 2026-12-24 in dieser Instanz installiert, Spieltest offen |
| 0b | Version 0.3.0 (Auftrag vom 2026-12-25): alle Arenen größer, fünf neue Angriffe je Boss, Stärke nach den Erstgeborenen der Fremde und nach der Weltstufe | gebaut, automatisch getestet und am 2026-12-26 in dieser Instanz installiert. Rückmeldung am selben Tag: Bosse auf Pinnacle viel zu leicht |
| 0c | Version 0.4.0 (2026-12-26): Kampfregeln gegen sehr starke Ausrüstung (Mindestdauer, Stehenbleiben, Mindesttreffer, Wunde, Grenze für Prozentschaden), abgestimmt mit den echten Spielerdaten des Servers | gebaut, automatisch getestet und am 2026-12-26 in dieser Instanz installiert, Spieltest offen |
| 0d | Version 0.4.1 (2026-12-26, nach dem Test von 0.4.0): Executing wirkt nicht auf Bosse, Nachsetzen, kürzere Pausen, Treffer außerhalb der Zeichen beim Aschenschmied und beim Urwuchs behoben | gebaut, automatisch getestet und am 2026-12-26 in dieser Instanz installiert, Spieltest offen |
| 0e | Version 0.4.2 (2026-12-26, nach dem Test von 0.4.1): Sturmauge mit Stockwerken, Spannungsfeld und einbrechendem Platz, Arena dazu umgebaut, Flugverbot in allen Arenen, ein paar passende Diener bei jedem Boss, verfehlte Aufgaben tun weh, weniger Heilung nach Treffern | gebaut, automatisch getestet und am 2026-12-26 in dieser Instanz installiert, Spieltest offen |
| 1 | Wucherung als erstes Event ganz fertig: Modell für den Bruch, Chronik, Beute, Nachbesserungen aus dem Spieltest | nicht freigegeben |
| 2 | Die anderen vier Events ebenso: Chronik, Beute, Nachbesserungen aus dem Spieltest | nicht freigegeben |
| 3 | Balance mit echten Kämpfen (Kampfprotokoll). Ausgangspunkt sind seit 0.3.0 die Werte der Erstgeborenen, seit 0.4.0 dazu die Kampfregeln je Weltstufe | nicht freigegeben |
| 4 | Verbindung mit „Wesen der Fremde“ und Veröffentlichung | nicht freigegeben |

Stufe 0 ist abgeschlossen, wenn alle fünf Events einmal im Spiel angesehen sind (Rundgang in [SPIELTEST.md](SPIELTEST.md)).

## Was beim Aussehen noch fehlt (für die Stufen 1 und 2)

- **Bruch** (Eingang und Ausgang der Arena): besteht nur aus Partikeln.
- **Rauschen:** Die Texturen der Bosse sind viel ruhiger als vorher, aber noch etwas unruhiger als die der Fremde (Median 1,0 % statt 4,3 %, die Fremde hat 0,4 %).
- **Klänge:** alle aus Vanilla.

Erledigt am 2026-12-24: Urwuchs und Lichtschlinger haben ein Gesicht, das Sturmauge hat ein klares Auge und hebt sich vom Himmel ab, der Aschenschmied hat eine eigene Gestalt.

## Offene Entscheidungen

| Thema | Vorschlag |
|---|---|
| Beute der Bosse | Trophäe plus ein Gegenstand zum Bauen oder Erkunden, keine stärkere Waffe |
| Erstes fertiges Event | Wucherung |
| Schutz ohne Kolonie | offen: Wo ist man während eines Events sicher, wenn man keine Kolonie hat? |
| Arenen und Bosse | zweite Fassung (2026-12-24, Bilder in `bilder/arenen/`, Filme in `bilder/bosse/`). Nach dem ersten Spielen: größer, mehr Angriffe, stärker (umgesetzt in 0.3.0). Offen: Gefallen sie so? |
| Klänge | offen: Vanilla-Klänge behalten oder eigene |
| Tempo | offen: 2 bis 4 Wochen Pause und höchstens 1 Woche Event beibehalten? |
