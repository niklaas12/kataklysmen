# Kataklysmen 0.6.0

Eigener NeoForge-Mod (1.21.1, NeoForge 21.1.268) für seltene Weltkatastrophen. Das Konzept steht in [kataklysmen-konzept.md](kataklysmen-konzept.md), der Weg zur fertigen Version in [PLAN.md](PLAN.md). Alle fünf Events sind gebaut (Meilensteine M1 bis M6), das Fundament ist mit 0.2.0 überarbeitet, 0.3.0 bringt größere Arenen, mehr Angriffe und stärkere Bosse, 0.4.0 und 0.4.1 Kampfregeln gegen sehr starke Ausrüstung. Dazu gehören seit dem 2026-12-24 fünf neue Arenen mit mehreren Ebenen und fünf neu gebaute Bosse, siehe „Arenen“ und „Bosse“.

## Ordner

| Pfad | Inhalt |
|---|---|
| `PLAN.md` | Plan bis zur fertigen Version, Stilregel, offene Entscheidungen |
| `SPIELTEST.md` | Checkliste für die Prüfungen im Spiel mit den Admin-Befehlen (alle Punkte „Im Spiel zu prüfen“ gesammelt) |
| `SCHNITTSTELLE.md` | Schnittstelle für andere Mods (geplanter Mod mit neuen Wesen) |
| `shader-empfehlungen.md` | Anleitung für die Spieler: Sterne aus und Mond-Stil „Reimagined“ in Complementary für die Ewige Nacht |
| `mod/` | Gradle-Projekt (ModDevGradle). Java-Code unter `mod/src/main/java/de/fantasyserver/kataklysmen/` |
| `mod/src/gametest/` | Automatische Tests und der Umbau für den unsichtbaren Client. Landet nicht in der Jar |
| `mod/werkzeuge/test.sh` | Bauen und testen, immer mit den Vorgaben aus dem Code statt einer alten Config: ohne Angabe ein Lauf (rund 40 s), `3` drei Läufe gleichzeitig (rund 1 min), `kompat` mit den echten Jars von Fremde, Braumeister, Farmer's Delight, Let's Do, Iron's Spells und Carry On, `alles` ein Lauf und `kompat` gleichzeitig, `voll` drei Läufe und `kompat` gleichzeitig (rund 1,5 min, vor einer Auslieferung), `kompilieren` |
| `mod/werkzeuge/sicht.sh` | Bilder aus dem echten Spiel ohne Fenster und Ton, mit Distant Horizons und Sodium. Mit `PLAN=SURFACE_THEN_CHUNKS` erzeugt die Fernsicht ihr Gelände wie im Pack, sonst nur grob und schneller. Mit `MODS=name1,name2` kommen weitere Mods aus dem Pack dazu (Dateinamen ohne `.jar`). Arbeitet ein oder zwei Skripte aus `gen/sicht_*.txt` gleichzeitig ab, Bilder in `mod/run-sicht*/screenshots` |
| `mod/werkzeuge/pruefe.py` | In Sekunden, ohne Spiel: Gibt es alle fremden Gegenstände, Blöcke und Effekte aus unseren Tags im Pack? Sind beide Sprachen vollständig? Gibt es jede Animation, Marke und jedes Bild, die der Code nennt? Dazu ein Hinweis, wo die Config der Instanz von den Vorgaben abweicht |
| `mod/src/zauberdeko/`, `mod/werkzeuge/zauberdeko/` | Zauber, Deko, Boss-Beute und eigene Mobs. Alles unter `resources/` und `ergaenzt/` schreibt `python werkzeuge/zauberdeko/inhalt.py` (Beute in `beute.py`), nie von Hand ändern. Mit `--bild DATEI` entsteht ein Bildbogen |
| `mod/libs/` | Kopien aus `mods/` zum Kompilieren: GeckoLib 4.9.6, Curios 9.6.1, Ecliptic Seasons 0.15.6.0.1, Distant Horizons 3.3.3 (nur `compileOnly`, für die Nebel-API) |
| `gen/figur.py` | Figurenbauer für Bosse und ihre Teile: Knochen und Quader, flächige Texturen mit wenigen Tönen, Leuchtmasken, Animationen mit Gelenken und nachschwingenden Teilen. Schreibt zu jeder Animation auch die Zeiten (`data/kataklysmen/takte/`), nach denen der Server den Schaden plant |
| `gen/boss_*.py` | Die fünf Bosse (`boss_glutfuerst.py` ist der Aschenschmied): Modell, Texturen je Phase, Animationen, Zeiten. Mit einem Ordner als Angabe entstehen dort Filmstreifen zur Kontrolle, ohne Spiel |
| `gen/teile_urwuchs.py`, `gen/teile_lichtschlinger.py` | Schlagranke, Ranke, Dornenbusch, Wurzel, Wurzelknoten und Setzling, dazu Altar, Schattenhand, Zunge und Lichtstrang. Säule, Ader und Splitter macht `boss_winterherz.py`, den Wolkenarm `boss_sturmauge.py` |
| `gen/arenen.py` | Baut die fünf Arenen als Vorlagen (`mod/src/main/resources/data/kataklysmen/structure/arena/<boss>.nbt`) samt Plan (`arena_plan/<boss>.json`) und prüft Plätze und Wege, siehe Abschnitt „Arenen“ |
| `gen/arena_*.py` | Eine Datei je Arena: Aufbau, Material, Plätze, Zonen, einstürzende Teile und die Ansichten für die Bilder |
| `gen/arenabau.py` | Baukasten für die Arenen: Formen, Materialmischungen, Farbverläufe, unsichtbare Wand, Prüfung der Wege zwischen den Ebenen, Speichern als Vorlage |
| `gen/arenablick.py` | Grobe Vorschau einer Arena in Sekunden, ohne Spiel |
| `gen/sicht_arenen.py` | Schreibt ein Skript für `werkzeuge/sicht.sh`: Rundgang durch die Arenen, leer und mit Boss. Mit `--alt` auch nach 20 Minuten im Zeitraffer |
| `bilder/arenen/` | Bilder der fünf Arenen aus dem Spiel, alle zusammen in `uebersicht.jpg` (2026-12-24) |
| `bilder/bosse/` | Kurze Filme der Bosse aus dem Spiel, zehn Bilder je Sekunde (2026-12-24) |
| `gen/bossfilm.py` | Macht die Filme: schreibt zwei Bildskripte für `werkzeuge/sicht.sh` und setzt die Bilder zu GIFs zusammen |
| `gen/himmel.py` | Bilder für den bewegten Himmel der Arenen: Polarlicht, Rauch, Glut, Wolkenwirbel, Wolken, schwarze Sonne |
| `gen/assets_bewuchs.py` | 52 Texturen für den Bewuchs der Wucherung (Moos, Klee, Flechten, Ranken, Laub, Gras, Farn, sechs Blumenarten, Wucherblüten, Sporenkapseln, Hängemoos, Hängeranken) |
| `gen/assets_items.py` | Alle 18 Item-Texturen und die 4 Effekt-Symbole |
| `gen/assets_partikel.py` | Partikel mit mehreren Varianten je Art (`particles/*.json`) |
| `gen/assets_misc.py` | Asche-Overlay, Blüte am Horizont, Fata-Morgana-Bilder, Lichtpunkt der Nacht, Tumbleweed |
| `gen/vorschau_*.txt` | Skripte für das Vorschau-Werkzeug im Dev-Client (`gradlew.bat runClient -Pvorschau=../gen/vorschau_bewuchs.txt`): Welt anlegen, Biom suchen, Modelle aufstellen, Screenshots nach `mod/run/screenshots/vorschau_*.png`. Nur im Dev-Client, über die System-Property `kataklysmen.vorschau` |
| `gen/sicht_*.txt` | Skripte für `werkzeuge/sicht.sh`: Nebel, Farben der Fernsicht, Arenen, alle Bosskämpfe und der Moment des Siegs |
| `gen/alt/` | Alte Skripte, Modelle, Bilder und Code: die Platzhalter aus M1 bis M6 und der Stand vor dem Umbau der Arenen und Bosse. Nur zum Nachschlagen. **Nicht mehr ausführen**, sie überschreiben die echten Assets |
| `gen/testvorlage.py` | leere GameTest-Vorlage `leer.nbt` |
| `alte_versionen/` | Die zuletzt ersetzte Jar aus `mods/` (0.1.0), falls man zurück muss |

### Pakete

| Paket | Inhalt (Abschnitt im Konzept) |
|---|---|
| `core` | Zustand (`CataclysmData`, SavedData), Ablauf (`CataclysmManager`: Online-Uhr, Zustände, Omen, Kalender, Wetter, Sync), Admin-Befehle (2, 3) |
| `season` | Ecliptic-Brücke: Jahreszeit, Vorzeichen-Fenster, Kalender festhalten mit Schutzschicht (4) |
| `weather` | Wettersteuerung mit Abgleich und Rückgabe, Pulsplan (8) |
| `compat` | MineColonies (Schutzraum, Abstand), NeoOrigins (Faktoren aus `config/kataklysmen/origin_factors.json`), beide per Reflection (5, 8) |
| `debuff` | Debuff-Werte (Data Attachment), Anstieg/Abbau, geschlossene Räume als Schutz (`Schutzraum`), Schaden mit Rest-Lebenswert (5) |
| `arena` | Riss-Entity (nicht gespeichert), Slots, Betreten/Rückkehr, Kampf ohne Sieg, Aufräumen beim Start, Bau-Regeln, Inventarsicherung bei Tod, Arena-Plan mit Plätzen, Zonen und einstürzenden Teilen (6) |
| `boss` | Skalierung, Teilnehmerzahl N, Aufgaben-Fenster mit Zielrotation, Erkennung der fünf Aufgaben, Boss-Schnittstelle mit Erkennungs-Regeln je Boss, Abschnitte Auftritt, Phasenwechsel und Tod, Warnmarker, Schadensregeln (`Kampfregeln`), Kampfprotokoll (`KampfBericht`). `AufgabenBoss` ist das gemeinsame Gerüst: Angriffsauswahl, Bewegung, Sprünge und Stürze. Dazu Zeiten der Animationen (`Takt`), Boden unter einer Stelle (`Boden`), sichtbare Geschosse, Stacheln und Trümmer (`EffektEntity`) (16) |
| `sturm` | Sturmfront: Event-Blitze mit Metall-Gewichtung, Blitzableiter (Vanilla und Friends & Foes), Aufgeladen, Böen, Hinweis-Blitze Richtung Riss, Regenschaden-Schutz; Boss Das Sturmauge mit Wolkenarmen und dem Wrackfeld (9, 17.3) |
| `winter` | Ewiger Winter: Unterkühlung mit Wirkung je Stufe (Tempo, Hunger, Sprintsperre, Zauber, Bogenstreuung), Gegenmittel, Feldfrüchte nur im Kolonie-Gebiet, Tiere ziehen weg (Vorzeichen), Zauber verpuffen (Iron's); Boss Das Winterherz mit Frostsäulen, Adern, Splittern und dem Gletscherdom (9, 17.1) |
| `asche` | Aschesommer: Hitzschlag mit Wirkung je Stufe (Hunger, Tempo, Schaden), Gegenmittel (Wasserflasche, kühlende Getränke, Feuerresistenz), Alkohol, Brackwasser beim Abfüllen mit Rezepten zum Abkochen; Boss Der Aschenschmied (Id `glutfuerst`) mit Lavaschüben und der Riesengießerei (9, 17.2) |
| `wucherung` | Wucherung: Pollen mit Niesen und Atemnot im Wald, Pollenmaske und Räucherwerk, Ranken und Dornenranken in Spielernähe, schnelles Wachstum (Vorzeichen), Feldfrüchte im Kolonie-Gebiet schneller; Boss Der Urwuchs mit Wurzelknoten, Schlagranken, Dornenzonen, Setzlingen und dem Palmenhaus (9, 17.4) |
| `nacht` | Ewige Nacht: Schlaflos (kein Schlaf, schwächere Heilung), eigener Mob-Spawner (auch bei Licht, seltener), Tageslichtschaden der Origins und Event-Mobs unterdrückt; Boss Der Lichtschlinger mit Altären, Schattenhänden, Zunge, gefressenem Licht und dem Sonnentempel (9, 17.5) |
| `item` | Omen, Sturm-Amulett (Curios-Slot `necklace`), Talismane (Wärmestein, Kühlstein, Schattenfänger: Curios-Slot `charm`, Nebenhand oder Schnellleiste), Pollenmaske (Curios-Slot `head`), Räucherwerk |
| `client` | Stärke-Regler mit Überblendung, Debuff-HUD, F3-Zeilen, Texturvarianten-Prototyp ohne Mixin, Sturm-Visuals: schräger Regen mit Spritzern, Nebelbänke, Wind und Böen, ferner Donner Richtung Riss, Donner verzögert nach Entfernung, Blitz-Nachleuchten, grünliches Licht und Nebel, Iris-Erkennung, Boss-Renderer, Warnzeichen auf dem Boden (`BodenZeichen`), Anzeige für das Ziel einer Aufgabe (`ZielHud`), Himmel und Licht der Arenen (`ArenaHimmel`, `Himmelsbilder`), Winter-Visuals: Schnee mit wechselnder Windrichtung und Böen, Verwehungen, Atemwolken, heulender Wind aus Windrichtung, weißer Nebel, Frost-Rand mit der Unterkühlung, Sprintsperre; Asche-Visuals: Hitzeflimmern, Ascheflocken, Dampf über Wasser, Tumbleweeds, Fata Morgana (auch Richtung Riss), warmer Wind, Zikaden, Feuerknistern, Bernstein- und Rot-Nebel, Biom-Tönung Richtung Stroh; Wucherungs-Visuals: Sporen im Wind, Leuchtpartikel über Pflanzen (dichter Richtung Riss), Pollenschleier, Blüte am Horizont nahe dem Riss, Summen, Rascheln, Knacken, grün-warmer Nebel, Biom-Tönung mit mehr Sättigung; Nacht-Visuals: eigener Himmel ohne Sterne, Mond und Sonne, Lightmap mit Mindest-Helligkeit, Finsternis schwächt Blocklicht, Lichtpunkt am Himmel Richtung Riss, Schatten am Bildschirmrand mit Schlaflos, Schatten am Boden, Flüstern, ferne Rufe, gedämpfte Umgebung, Dunkel-Filter mit Shader; DH-Fernnebel für Winter, Asche, Wucherung, Nacht und Sturm (5, 10) |
| `api` | `KataklysmenApi` für Nachhall (aktives Event, Phase, Arena-Dimension, 15) und andere Mods (Zustand als `EventInfo`, Ereignisse `KataklysmusEvent`, Event-Mob-Tags), siehe `SCHNITTSTELLE.md` |

## Bauen

```
python gen/assets_bewuchs.py
python gen/assets_items.py
python gen/assets_partikel.py
python gen/assets_misc.py
python gen/boss_urwuchs.py
python gen/teile_urwuchs.py
python gen/boss_glutfuerst.py
python gen/boss_winterherz.py
python gen/boss_sturmauge.py
python gen/boss_lichtschlinger.py
python gen/teile_lichtschlinger.py
python gen/himmel.py
python gen/arenen.py
python gen/testvorlage.py
cd mod
gradlew.bat build
```

Ergebnis: `mod/build/libs/kataklysmen-0.5.0.jar`, gehört auf **Client und Server** nach `mods/`. GeckoLib, Curios und Ecliptic Seasons sind im Pack. In dieser Instanz liegt seit dem 2026-12-26 0.4.2, am 2026-12-28 abgeschaltet als `.jar.bak`. 0.5.0 ist noch nicht installiert.

## Tests

`bash werkzeuge/test.sh voll` (aus `mod/`): drei Läufe mit je 74 Tests und einer mit den echten Mods (78 Tests), alle grün (Stand 2026-12-26).

Kraftprobe mit echten Spielern (`KraftGameTests`, Skript `werkzeuge/kraft.sh`): lädt Spielerdateien (`*.dat` aus `world/playerdata`) mit den echten Mods.

- `kraft.sh werte <ordner>`: Schaden, Heilung und was der Spieler aushält.
- `kraft.sh kampf <ordner> [EVENT ...]`: ganze Kämpfe allein gegen den Boss, zwei je Datei, höchstens drei Bosse gleichzeitig. Der Spieler läuft und geht aus 80 % der Zeichen heraus (`AUSWEICHEN=0.8`). Mit `STEHT=true` bleibt er am Boss und schlägt nur zu, mit `ALT=true` gelten die Regeln von 0.3.0, mit `ALT=040` die von 0.4.0. `TREFFER=true` schreibt jeden schweren Treffer mit den Zeichen am Boden auf, so findet man Angriffe ohne Ankündigung.
- Grenzen: Die Figur löst keine Aufgabe, sucht im Finale keine sichere Stelle, isst nur goldene Äpfel aus dem Inventar und kämpft immer allein. Spielerdateien sind privat und gehören nicht in den Projektordner.

Kampfprobe (`KampfprobeGameTests`, je Boss ein Test in der echten Arena): `kampfprobe_winterherz`, `kampfprobe_glutfuerst`, `kampfprobe_sturmauge`, `kampfprobe_urwuchs`, `kampfprobe_lichtschlinger`. Der Boss kämpft ohne Eingriff vom Auftritt bis zum Tod, in Phase 1 gegen einen Spieler, danach gegen fünf, die alle 6,5 Sekunden auf einer anderen Ebene stehen. Geprüft wird:

- Vor jedem Schaden lag mindestens 12 Ticks lang ein Zeichen an dieser Stelle.
- Der Boss nutzt mindestens zwei Höhenbereiche, bleibt in der Arena, steckt nicht in Blöcken und steht nicht in der Luft.
- Er macht nie 8 Sekunden Pause und zeigt mindestens 8 verschiedene Angriffe. Mit fünf Spielern kommt mindestens ein Koop-Angriff.
- Jede Nahkampf-Aufgabe ist mit der Hand erreichbar, bei jeder Fernkampf-Aufgabe sieht man den Boss von einer nahen Stelle aus.

Das Ergebnis steht im Log unter „Kampfprobe“: Höhen, Angriffe, Treffer, längste Pause und wie schnell der Boss den Spieler erreicht.

Angriffe einzeln (`AngriffGameTests`): `angriffe_winterherz`, `angriffe_glutfuerst`, `angriffe_sturmauge`, `angriffe_urwuchs`, `angriffe_lichtschlinger`. Jeder eigene Angriff in jeder Phase gegen einen Spieler, der stehen bleibt: Er trifft, und vorher lag dort ein Zeichen. Angriffe, die jede Ebene erreichen, müssen auch auf einem Podest treffen.

Fertige Arenen (`ArenaGameTests`, je Boss ein Test mit der echten Vorlage): `arena_winterherz`, `arena_glutfuerst`, `arena_sturmauge`, `arena_urwuchs`, `arena_lichtschlinger`.

- An jedem Ort des Plans hat der Boss Platz und festen Boden, auch wenn er gewachsen ist. Es gibt genug begehbare Höhen und genau einen Gong, und vom Eingang aus führt kein Weg durch die Wand. Die Sturmarena hat keine Wand.
- Was einstürzen soll, stürzt ein: Boden und Fenster, Kranbrücke, Dach und Steinbrücke, Glas und Laufsteg, Brücke und Sonnenring.
- Dazu je Arena: keine fremde Wärmequelle beim Winterherz, Lavaschub hin und zurück beim Aschenschmied, kein Blitzableiter in der Kulisse der Sturmarena, Dornenzonen keimen und welken spurlos beim Urwuchs, nichts Fressbares für den Lichtschlinger, und seine Lampen gehen genauso wieder an.
- Ob man zu Fuß auf jede Ebene kommt und wieder weg, prüft `gen/arenen.py` beim Bauen.

Mit den echten Mods (`KompatGameTests`):

- `kompat_kaelte`: Firnpelz, Bärenfell, Moosfell und der Pelz aus Meadow schützen in drei Stufen. Kälteschutz und Wohlbehagen wärmen. Kalte Bisse der Fremde und „Chilled“ aus Iron's treiben die Unterkühlung hoch. Ein brennender Herd wärmt, ein kalter nicht.
- `kompat_hitze`: Sonnenhüte, Plattenrüstung und Hitzeschutz. Getränke aus Braumeister, Brewery und der Fremde zählen als Alkohol, Frostkorn nicht. Bier wird dabei wirklich getrunken.
- `kompat_tragen`: Carry On hebt ein Schwein auf, aber keinen Setzling, keinen Bruch und kein anderes Teil eines Bosses.

M1:

- `ablauf`: Cooldown pausiert ohne Spieler, läuft ab, ARMED; nichts außerhalb des Fensters; Vorzeichen im letzten Term; Ausbruch am letzten Tag; Kalender wird auf Haltewert−1 gesetzt und bleibt dort, auch wenn er in die nächste Jahreszeit gesprungen ist; Höchstdauer → Nachwirkung, Kalender frei, Riss und Slot weg; danach Cooldown von 2 bis 4 Wochen.
- `fenster`: Ohne Omen zählt ein schon laufendes Vorzeichen-Fenster nicht, erst das nächste.
- `vorzeichen_offline`: Beginnt das Vorzeichen-Fenster ohne Spieler, wartet die Jahreszeit, und der Ausbruch kommt erst nach der Mindestzeit online.
- `schnittstelle`: Info zeigt Cooldown und Ausbruch. Ereignisse: genau ein Phasenwechsel beim Ausbruch, keiner ohne Wechsel, „Beendet“ mit Sieg, danach der Wechsel nach FADING. Event-Mobs: Winter-Tag mit Stray (Gewicht 6), Wucherung leer. In einer dunklen Steinzelle entsteht ein Zombie mit Marke und Spawn-Art EVENT, der Stray nicht (braucht freien Himmel), ohne festen Boden nichts.
- `fremde_jahreszeit`: Ein per Befehl außerhalb seiner Jahreszeit gestartetes Event setzt den Kalender vorwärts in den letzten Term seiner Jahreszeit und hält ihn dort.
- `omen`: vormerken, belegt, scharf; ein vorgemerktes Omen wird mit seiner Jahreszeit scharf; bei „belegt“ bleibt das Item erhalten.
- `material`: Im Ausbruch der Sturmfront droppt ein Monster, das ein Spieler tötet, Sturmglas. Ohne Event, in den Vorzeichen, ohne Spieler, bei Kühen, bei Spawner-Monstern und bei Chance 0 droppt nichts. Die Boss-Beute landet im Inventar des Teilnehmers, der online ist, und schaltet nur das passende Rezept frei. Ein echtes Sturmauge, dessen Tod zweimal ausgelöst wird, gibt Sieg und Beute nur einmal. Die vier Rezepte werden über die echte Rezeptsuche gefertigt, das Sturm-Amulett nicht aus dem falschen Material.
- `omen_beute`: Echte Loottabellen: Eine Schatz-Truhe aus der Liste bekommt bei Chance 1 genau ein Omen, eine andere Truhe und Chance 0 keins. Ein Apotheosis-Boss (`apoth.boss`), den ein Spieler tötet, droppt ein Omen, ein normales Mob oder ein Tod ohne Spieler nicht.
- `speichern`: Zustand übersteht Speichern/Laden, der aktive Slot ist danach tot.
- `wetter`: Sturmfront nachts = Gewitter; nach fremder Änderung (Schlafen, Befehl) stellt der Abgleich es wieder her, auch ohne Spieler; am Ende geht das Wetter an Ecliptic zurück; Aschesommer = klar.
- `puls`: 300 Tage: Nachtsturm, höchstens ein Tagessturm, immer mindestens 8 Minuten Ruhe am Stück.
- `skalierung`: Formeln aus 16.2, gestaffelte Koop-Fenster, Erfolg und Misserfolg.
- `origin_nachtrag`: Eine alte `origin_factors.json` ohne `_stand` bekommt die fehlenden `nachtsicht`- und `boeen`-Einträge. Eigene Werte bleiben, ein zweites Laden ändert nichts.
- `config_paket`: Das Config-Paket an den Client trägt die Werte der Server-Config und kommt unverändert an.
- `teilnehmer`: Das Beispiel aus 16.1 (Abnahme in Abschnitt 13): Spieler 1 ist drin, 2 und 3 kommen, 1 stirbt, 4 kommt. Dann ist N = 4 mit Koop-Angriffen bis Stufe 4, und Blocken und Buffen zielen nur auf die 3 Lebenden. Ein zurückkehrender Spieler und ein Zuschauer zählen nicht.
- `abstand`: Nahkampf und Fernkampf überschneiden sich nicht (Abnahme in Abschnitt 13). Ein direkter Treffer bis `nahkampfMaxAbstand` zählt als Nahkampf, ein Pfeil aus der Nähe zählt nicht. Zwischen den beiden Abständen zählt nichts. Ab `fernkampfMinAbstand` zählen Pfeile und direkte Treffer (Zauber) als Fernkampf. Der Test prüft auch, dass `nahkampfMaxAbstand` kleiner ist als `fernkampfMinAbstand`.
- `bossablauf`: Auftritt und Phasenwechsel sind unangreifbar, jeder Angreifer hat seine eigene Trefferpause, ein Treffer ist gedeckelt, keine Phase wird übersprungen. Nach dem Sieg nimmt niemand mehr Schaden, und der Bericht steht.
- `riss`: Position nahe dem Spieler, genau eine Entity beim Laden des Chunks, Höhe bestimmt, wird nicht gespeichert, verschwindet am Ende.
- `debuff`: Anstieg pro Minute, Deckel, Abbau nach dem Event, Debuff-Schaden stoppt bei 2 HP.

M2:

- `sturm_blitz`: Event-Blitz ist `visualOnly` mit Tag, kein Feuer, Schaden und Ladung kommen vom Mod.
- `sturm_ableiter`: Blitzableiter in Reichweite ziehen den Blitz ab, Kontakt baut Ladung ab.
- `sturm_entladung`: Volle Ladung entlädt sich, trifft Spieler und Umstehende, stoppt bei 2 HP.
- `sturm_amulett`: Amulett halbiert die Ladung. Der Regen-Teil wird übersprungen, wenn es am Testort nicht regnet (im GameTest-Server der Normalfall, Hinweis im Log).
- `sturm_boeen`: Böen brechen den Flug ab.
- `sturmauge_arena`: Aufwinde werfen nach oben, ein Fall auf ein Wrackteil tut nicht weh, der Sturz ins Leere endet mit Schaden und Ladung am Eingang.
- `sturmauge_arm`: Vier schwebende Arme, die nichts abfangen. Nach dem Schlag bleibt einer liegen, Treffer auf ihn schaden dem Auge, danach kehrt er zurück.
- `sturmauge_kampf`: Gong ruft den Boss, Skalierung bei N = 2, Wolkenpanzer senkt Schaden und bricht durch Verlangsamung, ungeblockte Blitzlanze trifft, lädt und schadet Umstehenden, Überladung wird durch Entfernen abgebaut, Schwachpunkt durch Fernkampf, Phase 2, Tod = Sieg. Der Boss steht im Test still (`ortsfest`), weil der GameTest-Server nur die Chunks der Teststruktur tickt.

M3:

- `winter_gegenmittel`: Anstieg pro Minute; Wärmestein im Curios-Slot `charm`, in der Nebenhand und in der Schnellleiste halbiert ihn, im Rucksack nicht; Leder schützt schwach; ein kalter Biss zählt sofort, der nächste erst nach einer Pause; brennendes Lagerfeuer wärmt und baut ab, gelöschtes nicht; Feuer-Zauber wärmt kurz; warme Mahlzeit senkt um eine Stufe.
- `winter_stufen`: Stufe 1 ohne Verlangsamung, Stufe 3 mit Verlangsamung und mehr Hunger, Sprint wird beendet, bei Stufe 0 ist alles weg.
- `winter_eingefroren`: Eingefroren setzt Tempo und Sprungkraft auf 0.
- `winter_feld`: Außerhalb von Kolonien kein Wachstum (auch über das echte `CropGrowEvent` nach Ecliptic), im Kolonie-Gebiet der Anteil `koloniewachstumWinter`.
- `winterherz_arena`: 10 Becken auf vier Ebenen oder mehr und 4 Säulen, Löschen und Entzünden trifft nur das eine Becken.
- `winterherz_kampf`: Gong, 4 Säulen und 3 Adern, Skalierung, Eishülle senkt den Schaden, Säule schmilzt nur durch Feuer und öffnet die Hülle, Frostzone, Eis-Panzer bricht nur durch Feuer-Treffer, Eingefroren durch Entfernen gelöst, Kern durch Fernkampf, Adern durch Nahkampf (ohne Schaden an den Adern), ungeblockte Frostlanze trifft, kühlt und schadet Umstehenden, Phase 2 (Säulen zerspringen, Becken erlöschen reihum, warm am Becken, kalt fern davon, Entzünden), Phase 3 (Splitter nur in der Reihenfolge, alle zerstört = verwundbar, Zeit um = Heilung), Tod = Sieg.
- `winterherz_koop`: Herzschlag läuft, Herzstillstand bringt alle fünf Aufgaben mit dem Kern zuletzt, kein Herzschlag während des Angriffs.

M4:

- `asche_hitzschlag`: Anstieg pro Minute, schwere Rüstung je Teil schneller, Feuerresistenz senkt den Anstieg, Wasserflasche kühlt, andere Tränke nicht, Alkohol heizt, Hunger und Verlangsamung je Stufe, Schaden ab der Schadensstufe stoppt bei 2 HP.
- `asche_ausnahmen`: Kühlstein senkt den Anstieg, der Wärmestein nicht. Im Wasser kein Anstieg, er baut ab. Unter einem Dach halber Anstieg. In einer geschlossenen Höhle ohne Himmelslicht kein Anstieg, er baut ab.
- `asche_brackwasser`: Ohne Aschesommer bleibt das Abfüllen normal. Im Aschesommer gibt die Glasflasche Brackwasser (die Quelle bleibt), der Eimer Brackwasser-Eimer (die Quelle ist weg). Ofen und Lagerfeuer machen daraus Wasserflasche bzw. Wassereimer.
- `glutfuerst_arena`: Der Lavaschub verwandelt nur den Hallenboden, Obsidian der Spieler und die Türme bleiben, danach liegt genau der alte Boden wieder da.
- `glutfuerst_kampf`: Gong, feuerfest, Skalierung, Eis-Schwäche, Magie-Anteil trifft auch mit Feuerresistenz, Schlackenpanzer bricht durch Verlangsamung und Schneebälle, Hitzewelle (mit Feuerresistenz Erfolg, ohne brennt das Ziel), Sichtschlitz durch Fernkampf, Fußplatten durch Nahkampf, ungeblockter Schlackenhieb trifft, setzt in Brand und schadet Umstehenden, Lavaschub mit Warnung, Lava und Rückzug, Phase 2 Hitzezone (kündigt sich an, ohne Schutz Schaden, mit Feuerresistenz weniger Hitzschlag), Phase 3 Sprung auf einen Turm, Tod = Sieg.
- `glutfuerst_koop`: Stufe 2 ohne Lavaschub, Stufe 5 mit allen fünf Aufgaben (Sichtschlitz zuletzt) und Lava auf dem ganzen Hallenboden, die Türme bleiben trocken.

M5:

- `wucherung_pollen`: Anstieg pro Minute; Pollenmaske im Curios-Slot `head` halbiert ihn, auch in Pollenwolken; Räucherduft stoppt den Anstieg und schützt vor Pollenwolken; Räucherwerk benutzen verbraucht eins und gibt den Duft für `raeucherwerkSek`; Niesen beendet den Sprint und verlangsamt kurz; Atemnot nur im Wald (Wald, Dschungel, Taiga).
- `wucherung_ranken`: Ranken erscheinen im Abstand `rankenAbstandMin` bis `rankenAbstandMax`, höchstens `rankenMaxProSpieler`, und werden nicht gespeichert. Eine Ranke hält fest (Tempo 0) und schadet. Eine Dornenranke schadet und verlangsamt, hält aber nicht fest. Nach `rankenLebensdauerSek` verschwinden sie, kappen geht.
- `wucherung_wachstum`: Faktor 1,25 ergibt im Mittel 0,25 Extra-Ticks. Das schnelle Wachstum des Vorzeichens lässt Weizen wachsen. Der Test stellt den Kalender dafür kurz in den Frühling, weil Ecliptic Seasons Feldfrüchte außerhalb ihrer Jahreszeit bremst (seit M6 läuft er nach `winter_stufen` und schlug dann zufällig fehl).
- `urwuchs_arena`: Wurzelknoten und eine Dornenzone, die keimt, sticht und spurlos wieder welkt.
- `urwuchs_graben`: Unter der Erde ist er nicht zu treffen, neben dem Ziel bricht er hervor, der Ausbruch trifft, wer im Kreis steht.
- `urwuchs_kampf`: Gong, nicht feuerfest, Feuer-Schwäche, Wurzelknoten gehören zum Kampf und lassen den Boss regenerieren. Rindenpanzer bricht nur durch Gift, Gift stoppt die Regeneration für `regenStopSek`. Alle Knoten gekappt = keine Regeneration. Wurzelnetz: Wurzel kappen oder Milch befreit, ohne Hilfe Misserfolg mit Schaden und Pollen. Blüte durch Fernkampf, Wurzelstock durch Nahkampf, ungeblockter Wurzelhieb trifft und schadet Umstehenden. Phase 2: Boss wächst, eine Dornenzone nach der anderen überwuchert und sticht, die älteste welkt, höchstens `setzlingeMax` Setzlinge, Feuer wirkt auf Setzlinge doppelt und setzt sie in Brand, Pollen steigen in der Pollenwolke. Phase 3: Geschosse auf Blütenhöhe machen ×`blueteFaktor`. Tod = Sieg.
- `urwuchs_koop`: Reihenfolgen für Stufe 2, 3 und 5. Die Vollblüte (Stufe 5) öffnet die Blüte und legt eine Pollenwolke über die ganze Arena.

M6:

- `nacht_schlaflos`: Ohne Event darf man schlafen. In der Ewigen Nacht wird Schlafen verweigert, der Spawnpunkt aber gesetzt, ein Vanilla-Problem (z. B. Monster) bleibt stehen, „nur nachts“ wird zur Nacht-Meldung. Anstieg pro Minute wie bei den anderen Debuffs. Heilung bei Stufe 2 um 2 × `schlaflosHeilung` schwächer, ohne Schlaflos voll. Mit Traumfänger steigt Schlaflos nur ×`traumfaengerFaktor`.
- `nacht_tageslicht`: Am Tag unter freiem Himmel kein `in_fire`/`on_fire`-Schaden für Origins mit Tageslichtschaden, ihr Feuer wird gelöscht, anderer Schaden kommt durch. Ohne Origin, in Lava, unter einem Dach, nachts und ohne Event greift nichts. Event-Mobs brennen nicht, andere Mobs schon. NeoOrigins fehlt im GameTest-Server, der Test ersetzt die Origin-Abfrage.
- `nacht_spawner`: Event-Mobs aus der Monster-Liste des Bioms im Abstand `spawnerAbstandMin` bis `spawnerAbstandMax`, mit Event-Tag, höchstens `spawnerMaxNahe` je Spieler.
- `lichtschlinger_arena`: Altäre mit Leitstein-Sockel, Eingang, Grenze für den Lichtfraß. Ein Altar hat echtes Licht über sich, ist unverwundbar und wird nicht gespeichert. Erloschen ohne Licht, mit einer Fackel in der Hand neu entzündet (die Fackel bleibt), ein entfernter Altar nimmt sein Licht mit.
- `lichtschlinger_kampf`: Gong, Basisleben, vier brennende Altäre gehören zum Kampf. Brennende Altäre machen ihn verwundbarer (hell gegen dunkel: `altarHellFaktor` / `altarDunkelFaktor`). Gefressene Altäre lassen ihn wachsen und stärker werden, neu entzünden gibt das Licht zurück. Lichtfraß nimmt Fackel und Laterne in der Halle, nicht außerhalb und nicht Glowstone. Ein Altar, an dem er saugt, brennt während der Warnzeit und erlischt danach. Genug Treffer dabei, und er verschluckt sich: Der Altar brennt weiter. Schattenhaut bricht nur durch Spektralpfeile, nicht durch normale Pfeile oder Schläge. Dunkelheitspuls: Nachtsicht-Trank oder Milch hilft, sonst Schaden und Schlaflos. Kern durch Fernkampf. Schattenhände halten fest, zählen nur im Nahkampf, Pfeile prallen ab, Schläge auf den Boss zählen nicht. Ungeblocktes Verschlingen trifft und schadet Umstehenden. Phase 2: Fackeln gehen aus, Altäre brennen weiter. Phase 3: alle Altäre erloschen, Geschosse auf Kernhöhe machen ×`kernFaktor`. Tod = Sieg.
- `lichtschlinger_koop`: Reihenfolgen für Stufe 2 bis 5. Lichtraub (3) frisst einen Altar, Finsternis (4) alle, Der große Hunger (5) alles Licht der Arena mit vollem Kern.

Die Boss-Tests (M4, M5, M6), `wucherung_ranken` und `nacht_spawner` erzwingen die Chunks der Test-Arena und warten, bis sie Entities ticken, weil Mock-Spieler nicht ticken und neue Chunks an den zufälligen Testpositionen manchmal einige Ticks brauchen. Der Testserver schafft in einer Sekunde rund 1000 Ticks, die Chunks entstehen aber in echter Zeit auf anderen Threads. Deshalb lädt `sobaldTickend` sie seit dem 2026-12-24 zuerst vollständig und zählt erst dann Ticks. Vorher lief `glutfuerst_kampf` unter Last gelegentlich in sein Zeitlimit, trotz der Reserve `WARTEN` (400 Ticks). Die Reserve bleibt, und das Log warnt, wenn das Warten länger als die Hälfte davon dauert. Die Mock-Spieler bekommen dort 200 Leben, damit ein ungeblockter Treffer nicht tötet.

Fellkleidung, Wohlbehagen, warme Mahlzeiten (Tag-Inhalte aus Meadow und Farmer's Delight) und Iron's Spellbooks sowie Getränke aus Brewery, Herbal Brews und Farmer's Delight sind im GameTest-Server nicht installiert und werden dort nicht geprüft. Damit sind auch die Natur-Resistenz des Urwuchses und `blight` als Gift nicht getestet.

Optional: `arena` (Slots, N ohne Doppelzählung, Tod ohne Drop mit Rückgabe am selben Platz, Rückkehr, Kampf ohne Sieg). Der Vanilla-GameTest-Server lädt keine Datapack-Dimensionen, deshalb schlägt er dort mit Hinweis fehl. Im Dev-Server (`gradlew.bat runServer`, Konsoleneingabe ist durchgereicht) mit `test runall` in der Konsole: alle 10 Tests grün (Stand 2026-12-12). Am 2026-12-13 lief `arena` mit allen 44 Tests bis zum letzten Schritt durch. Das Ergebnis meldet `test runall` im Dev-Server nur im Chat an Spieler, nicht in der Konsole. Fehlgeschlagene Prüfungen schreiben die Tests dort zusätzlich als Warnung „GameTest fehlgeschlagen“ ins Log. Nach dem letzten Test bleibt der Server einfach stehen: mit `stop` beenden. Danach den Dev-Server neu starten, weil die Tests den normalen Sekundentakt abschalten.

## Stand 0.6.0 (2026-12-28)

Der Zweig `zauber-deko` ist damit ganz übernommen (Zauber, Deko, Trophäen, Mobs). Nicht im Spiel gestartet, keine GameTests.

**Beute der Bosse** (`beute/Bossbeute`): Jeder Teilnehmer bekommt sie wie bisher direkt ins Inventar, auch nachträglich.

| Boss | Kern (einer je Sieg) | Stoff (`material.bossStoffAnzahl`, 6) | Aus dem Kern | Aus dem Stoff |
|---|---|---|---|---|
| Winterherz | Splitter des Winterherzens | Ewiger Firn | Firnsiegel: Wasser gefriert unter den Füßen | Klareis: klarer Baustein |
| Aschenschmied | Glut der Urschmiede | Schlackenstahl | Schlackenherz: fängt einen Sturz in Lava ab (15 s Schutz, 2 min Pause) | Glutblock (Licht 15), Taschenesse: schmilzt 16 Stück aus der anderen Hand |
| Sturmauge | Pupille des Sturmauges | Wolkenseide | Sturmfeder: Sprung hoch und nach vorn ohne Fallschaden (4 s Pause) | Wolkenballen: kein Fallschaden beim Aufprall |
| Urwuchs | Urkeim | Urwurzel | Keimherz: Feldfrüchte in 5 Blöcken wachsen etwa viermal so schnell | Wurzelseil: Kletterseil, hängt frei nach unten, mit weiterem Seil anklicken verlängert es |
| Lichtschlinger | Auge des Lichtschlingers | Verschlungenes Licht | Nachtauge: Nachtsicht, solange es dunkel ist | Lichtfunke: winziges schwebendes Licht 15 |

- Dazu immer die Trophäe (`bossTrophaee`) und mit 35 % (`bossRolleChance`) die Schriftrolle des Boss-Zaubers, Stufe 1 bis 3. Eine zweite Trophäe kostet einen Kern.
- Alle fünf Kerne ergeben den **Rissanker**: schleichen und benutzen merkt den Ort, 3 s halten bringt zurück (10 min Pause). Nur Oberwelt, Nether und Ende.
- Schriftrolle Stufe 1 auch an der Werkbank: 3 Stoff, 1 Event-Material, 1 Papier. Nur mit Iron's Spells.
- Firnsiegel, Schlackenherz, Keimherz und Nachtauge sind Talismane (Curios, Nebenhand, Schnellleiste). Im Riss ruhen sie, ebenso Sturmfeder und Rissanker.
- Nichts davon ist eine Waffe, siehe Entscheidung in PLAN.md.

**Zauber** (nur mit Iron's Spells): Herzschlag des Winters, Schlackenregen, Auge des Sturms, Dornengang, Lichtfraß.

**Deko** aus den Event-Materialien: vier Ziegelarten mit Treppe, Stufe und Mauer, Wurzelflechtwerk, fünf Laternen, Barometer, Glutschale, Eiszapfen, Wucherampel, Schwarze Sonne. Die Ziegel sind jetzt schlicht wie bei Vanilla, ohne Nieten und Funken.

**Stil der Bilder:** 16 × 16, Umriss im Farbton des Gegenstands (oben links heller), Blöcke mit wenigen Tönen und kurzer waagrechter Körnung (`koernung`, `ziegel`, `umriss` in `bau.py`). Verglichen als Wand und als Symbol neben Vanilla-Bildern.

**Anbindung an „Wesen der Fremde“**, alles freiwillig über Tags, die Fremde selbst ist unverändert (sie reagiert seit 0.2.0 auf Kataklysmen):

- **Material:** Wesen der Fremde, die zum Event passen, lassen draußen mit 20 % das Event-Material fallen (`material.passendeChance`, Tag `gibt_material/<event>`). Gilt auch für Arten, die keine Monster sind, nicht für zahme und Jungtiere.
- **Helfer beim Boss:** Frostwolf (Winterherz), Glutschakal (Aschenschmied), Dornling (Urwuchs), mit Gewicht 1 neben unseren eigenen (3). Beim Sturmauge und beim Lichtschlinger keiner: Die Flieger würden Spieler von den Plattformen stoßen, die Schemen nehmen die Sicht auf die Zeichen am Boden. Helfer lassen sich nicht zähmen. Ihr Tod im Riss verschiebt die Front der Fremde nicht.
- **Omen:** Die vier Fremdfürsten zählen als Bossmonster (15 % Omen).
- **Rezepte:** Eine Zutat je Talisman geht auch mit einem Stoff der Fremde: Frostessenz (Firnsiegel), Glutschleim (Schlackenherz), Wind- oder Sturmschwingenfeder (Sturmfeder), Dornenfaser (Keimherz), Flüsterstaub (Nachtauge). Tags `zutat/*`.
- **Tee, Licht, Wärme:** Die drei Tees der Fremde wärmen und kühlen wie andere Tees. Grubenlampe, Reiflaterne und unsere Laternen entzünden die Altäre des Lichtschlingers. Glutschale, Glutblock und das Glutfeuer der Fremde wärmen im Ewigen Winter.

**Zehn eigene Mobs, zwei je Event** (`kreatur/`, Modelle aus `gen/kreaturen.py`). Sie erscheinen draußen im laufenden Event (`event_mobs/<event>`) und als Helfer beim Boss (`boss_diener/<event>`).

| Event | Klein | Groß | Leben / Schaden |
|---|---|---|---|
| Sturmfront | Böenwicht: bläst weg, wirft Geschosse zurück | Donnerwidder: rennt um, nach einem Stoß gegen die Wand benommen | 18 / 3, 44 / 7 |
| Ewiger Winter | Frostling: wirft auskühlende Schneebälle | Eiskoloss: langsamer, schwerer Schlag, Feuer schadet ihm mehr | 14 / 3, 60 / 9 |
| Aschesommer | Schlackenkrabbler: gepanzert, bis Wasser oder Eis den Panzer sprengt | Aschengeist (zählt als klein): stürzt hindurch, lässt Glut zurück | 22 / 4, 24 / 6 |
| Wucherung | Dornenlauerer: tarnt sich als Strauch, springt | Sporenspeier (zählt als klein): Sporenwolken | 20 / 5, 26 / 3 |
| Ewige Nacht | Lichtfresser: greift zuerst an, wer Licht trägt | Finsterling: springt im Dunkeln hinter das Opfer, im Licht wehrlos | 12 / 3, 36 / 7 |

**Beim Boss** (`boss/Diener`):

- Die bisherigen Helfer aus Minecraft und anderen Mods bleiben. Eigene Mobs kommen dreimal so oft wie jede andere Art.
- Eiskoloss, Donnerwidder und Finsterling kommen erst ab Ascent und nie zu zweit.
- Der Dornenlauerer tarnt sich dort nicht. Böenwicht und Donnerwidder stoßen nur halb so weit, damit man nicht ständig von den Plattformen fliegt.
- Zahl, Leben und Mindestschaden wie bei allen Helfern nach Weltstufe. Sie lassen dort nichts fallen.

## Stand 0.5.3 (2026-12-28)

Rückmeldung aus dem Spieltest von 0.5.2. Kompiliert, Daten geprüft, Formen und Wege offline nachgerechnet; GameTests auf Wunsch nicht gelaufen.

**Phase 3, in jeder Arena etwas Eigenes** (`arena/Gebilde`, ersetzt die Pfeiler). Die Plätze sucht weiter `gen/pfeiler.py`.

| Boss | Was aus dem Boden kommt | Besonderheit |
|---|---|---|
| Ascheschmied (`asche/Schollen`) | sechs Schollen, Standhöhe 4 | Sie treiben auf der Lava, einen Block je 2 Sekunden, mit allen darauf. Statt die ganze mittlere Ebene zu sperren, lässt er die vollste Scholle glühen und schmelzen. Steht er selbst darauf, liegt sie fest. |
| Lichtschlinger (`nacht/Haende`) | vier Schattenhände | Etwa alle 16 Sekunden schließt sich eine und zieht alles hinab, nie seine. |
| Urwuchs (`wucherung/Blueten`) | drei Riesenblüten mit Wurzelwegen | Etwa alle 21 Sekunden welkt eine. |
| Winterherz (`winter/Kristalle`) | drei Eiskristalle mit Schneebrücken | Die Brücken brechen 1,5 Sekunden nach dem Betreten und frieren nach 8 Sekunden wieder zu. |

Das Sturmauge bleibt, wie es war. Während einer Aufgabe und solange alle klettern müssen, beginnt kein neuer Untergang.

**Sprungfelder** (`PlanArena.felderLaden`): Die kleinen Felder (`ruhefeld`, Phase 3) taten nichts, solange ihre Ebene nicht gesperrt war, und solche unter einer niedrigen Decke warfen dagegen. Beide werfen jetzt immer auf ein Ziel, mindestens 9 Blöcke vom Boss entfernt. Nur wo man weg muss, leuchtet der hohe Strahl.

**Abstand:** Beim Ebenenwechsel nimmt der Boss keinen Platz, auf dem schon jemand steht, wenn es einen anderen gibt. Von selbst taucht er nicht auf einem besetzten Phase-3-Platz auf (der Ascheschmied springt seltener dorthin).

**Lichtschlinger:** Kein Feld wirft mehr dorthin, wo der schwarze Nebel steht. Sperrt er den Boden, gilt auch die Grube als gesperrt.

**Mehr Druck** (`druck`, `lueckeSek` je Boss): Beim Lichtschlinger folgen Angriffe 1,5-mal so dicht, beim Urwuchs 1,25-mal. Droht länger nichts, greifen Schattenhände oder brechen Wurzeln auf. Der Schaden je Treffer ist gleich geblieben.

**Sturmauge:** Resistenz zählt nicht mehr für die Buff-Aufgabe. Wer herunterfällt und zurückgebracht wird, verliert so viel wie bei einer verfehlten Aufgabe (nie tödlich, höchstens alle 3 Sekunden). `absturzSchaden` entfällt.

**Schutzherzen (Absorption):** Nach jedem Treffer des Bosses oder seiner Helfer kommen eine Zeit lang keine dazu, danach bis zum Ende des Kampfs nur langsam.

| | Haven | 1 | 2 | 3 | Pinnacle | Config |
|---|---|---|---|---|---|---|
| Sperre in Sekunden | 0 | 6 | 10 | 15 | 20 | `stufeSchutzherzenSperreSek` |
| Nachwuchs je Sekunde, Anteil am Leben | ohne Grenze | 4 % | 2 % | 1 % | 0,5 % | `stufeSchutzherzenNachwuchsAnteil` |

**Weltstufen Haven bis Summit neu abgestimmt**

Maßstab ist immer ein Spieler am Ende der Stufe: mit der Ausrüstung, die Apotheosis zum Freischalten der nächsten verlangt. Verzaubert ist sie auf Haven leicht, auf Ascent im oberen Mittelfeld, auf Summit sehr gut. Pinnacle ist erspielt und bleibt, wie es war. Bis 0.5.2 galten die Verhältnisse der Erstgeborenen aus „Wesen der Fremde“, damit wären die unteren Stufen kaum zu schaffen gewesen.

| | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Ausrüstung am Ende der Stufe | voll Common, Kette/Eisen | voll Uncommon, Eisen | voll Rare, Diamant | Epic, teils Mythic, Diamant/Netherit | voll Mythic | |
| Verzauberung (Schärfe / Schutz) | II / I–II | III / II–III | V / IV | VIII / VII | | |
| Leben, Vielfaches | 0,45 | 0,66 | 1,35 | 4,8 | 32,4 | `stufeLebenFaktor` (ersetzt `stufeLeben`) |
| Leben im Mittel, ein Spieler | 1.116 | 1.637 | 3.348 | 11.904 | 80.352 | |
| Schaden, Vielfaches | 0,33 | 0,53 | 0,87 | 1,55 | 5,29 | `stufeSchadenFaktor` (ersetzt `stufeSchaden`) |
| Hitzezonen, Lava, Dornen, Setzlinge | 0,55 | 0,95 | 1,5 | 2,7 | 5,29 | `stufeNebenSchadenFaktor` (neu) |
| Eigener Rüstungsdurchschlag | 0 | 0 | 0 | 0 | 15 | `stufeRuestungsdurchschlagWert` (ersetzt `stufeRuestungsdurchschlag`) |
| Eigener Schutzdurchschlag | 0 | 0 | 0 | 0 | 10 | `stufeSchutzdurchschlagWert` (ersetzt `stufeSchutzdurchschlag`) |
| Prozentschaden zählt höchstens von … Leben | 100 | 150 | 250 | 350 | 2000 | `stufeProzentSchadenLeben` (ersetzt `prozentSchadenLeben`) |
| Gerechnet: Kampf allein, je nach Boss | 3:35–5:15 | 4:10–6:00 | 4:50–6:50 | 5:15–7:10 | erspielt | |
| Gerechnet: voller Treffer, Anteil am Leben | 33–38 % | 35–41 % | 35–41 % | 38–46 % | erspielt | |

Dafür weniger Druck unterhalb von Pinnacle:

| | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Pause zwischen zwei Angriffen in Sekunden (bisher) | 2,4 (1,5) | 1,9 (1,3) | 1,5 (1,1) | 1,1 (0,95) | 0,8 | `stufeAngriffTaktSek` (ersetzt `stufeAngriffAbstandSek`) |
| Nachsetzen alle … Sekunden (bisher) | – | 16 (10) | 12 (8) | 8 (7) | 6 | `stufeNachsetzenAlleSek` (ersetzt `stufeNachsetzenSek`) |
| Helfer höchstens gleichzeitig (bisher) | 1 (2) | 1 (2) | 2 (3) | 3 | 4 | `stufeDienerHoechstzahl` (ersetzt `stufeDienerAnzahl`) |
| Sekunden zwischen zwei Wellen (bisher) | 60 (45) | 50 (40) | 40 (35) | 32 (30) | 28 | `stufeDienerWelleSek` (ersetzt `stufeDienerSek`) |

Der Lückenfüller (`lueckeSek`) wartet im selben Verhältnis wie die Pause länger, auf Haven also dreimal so lang wie auf Pinnacle.

- **Annahmen:** Der Spieler trifft gut die halbe Zeit, ohne Auftritt und Phasenwechsel. Er hat 23 / 29 / 38 / 66 Leben und 14 / 17 / 26 / 33 Rüstung, sein Schlag macht 10 / 14 / 22 / 42 Schaden. Mit deutlich besserer Ausrüstung dauert es gut halb so lang, mit knapper auf Summit bis zu 16 Minuten.
- **Apotheosis verstärkt unsere Bosse mit**, wie jedes Monster: Rüstung +4 / +8 / +12 / +16 ab Frontier, dazu Durchschlag ab Ascent. Das ist eingerechnet, deshalb entfällt unser eigener Durchschlag unterhalb von Pinnacle.
- **Unverändert** sind die Mindestdauer und alle Strafen als Anteil am Leben, sie waren schon gestaffelt.
- `weltstufen = false` und ein Spiel ohne Apotheosis rechnen mit Haven.
- Der Sprung von Summit auf Pinnacle ist groß (Leben mal 7). Das ist gewollt: Der Boss dort passt zum Ende von Pinnacle, nicht zum Anfang.

## Stand 0.5.2 (2026-12-28)

**Urwuchs, mehr Plattformen** (`gen/arena_urwuchs.py`, `INSELN`): 15 neue Inseln im Palmenhaus, Riesenblätter und Pilzhüte auf 7 bis 8 Blöcken, Hängebeete auf 11 bis 16. Jede hat einen Landeplatz und ein Sprungfeld am Rand, das ruht, bis ihre Ebene gesperrt wird (Orte `ruhefeld`).

**Sprungfelder verteilen beim Urwuchs** (`PlanArena.verteilt`, `boss/Ebenen`): Bisher zielten alle möglichst nah zum Boss. Jetzt landet man mindestens 9 Blöcke von ihm entfernt, die Felder nehmen verschiedene Plätze, und jedes dritte führt in seine Nähe. Die anderen Arenen werfen wie bisher.

**Schärfe: alle Bosse etwas stärker**

| Regel | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Mehr Schaden | 5 % | 6 % | 7 % | 8 % | 10 % | `schaerfeSchaden` |
| Übergeht diesen Anteil der Rüstung (`armor_shred`) | 3 % | 5 % | 8 % | 10 % | 12 % | `schaerfeRuestungAnteil` |
| Übergeht diesen Anteil der Schutz-Verzauberungen (`prot_shred`) | – | 3 % | 5 % | 8 % | 10 % | `schaerfeSchutzAnteil` |

Jeder Boss nimmt davon seinen Anteil (`schaerfe` bei seinen Werten): das Winterherz ein Viertel, die anderen vier alles. Mit doppelt so hohen Werten gewann der stärkste simulierte Spieler gegen Lichtschlinger, Urwuchs und Sturmauge nur noch 2 von 12 Kämpfen (0.5.1: 12 von 12), das war zu viel. Der feste Durchschlag (`stufeRuestungsdurchschlag`, `stufeSchutzdurchschlag`) kommt wie bisher dazu.

**Wunde:** Schutzherzen (Absorption) wachsen vier Sekunden nach einem Treffer gar nicht mehr nach, vorhandene bleiben. Die Wunde beginnt jetzt auch, wenn Schutzherzen den Treffer ganz geschluckt haben. Vorher begann sie dann nicht, und sie wuchsen ungebremst nach.

**Der Riss (Bruch) ist kein Partikelhaufen mehr** (`client/RissZeichner`, `gen/riss.py`): Eine Öffnung im Pixelraster der Blöcke, rund 9 Blöcke hoch, mit glühendem Rand, Tiefe in drei Ebenen und aufgebrochenem Boden. Jeder Kataklysmus hat seinen eigenen: Eisstern mit Splittern (Winter), aufgeplatzte Naht mit Schlacke (Asche), Sturmauge mit Trümmern und Lichtbögen (Sturm), von Wurzeln gehaltenes Tor (Wucherung), klaffender Spalt mit Kristallen, einem Auge und Händen am Rand (Nacht). Alles eigene Formen und Texturen. Größe: `GROSS`. Zum Ansehen: `/summon kataklysmen:riss_eingang ~ ~ ~ {event:"wucherung"}`, Bilder mit `gen/sicht_risse_kurz.txt`.

**Alles geht vom Riss aus** (`ClientState.vomRiss`): Schnee, Regen, Wind, Asche, Sporen und Schatten strömen immer vom Riss weg. Früh und weit entfernt pendelt die Richtung um bis zu 40 Grad, spät und nah stimmt sie fast genau. Ist der Riss in Sichtweite, zählt seine echte Stelle. Sturm und Wucherung zogen vorher zu ihm hin. Die Böen der Sturmfront drücken Fliegende deshalb jetzt vom Riss weg.

**Ewiger Winter, Schnee in jedem Biom** (`weather/Schneedecke`, `mixin/SchneefallMixin`): Auch Wüste, Dschungel und Savanne werden in knapp einer Minute weiß, nah und in der Fernsicht. Ecliptic Seasons führt je Biom eine Schneehöhe, die wird angehoben. Es fällt dort auch Schnee statt Regen. Nur Anzeige: Es wird kein Block gesetzt, kein Wasser friert zu. Nach dem Event taut alles wieder. Schalter: `schneedeckeUeberall`.

## Stand 0.5.1 (2026-12-28)

- **Umbau in Phase 2 und 3** (`PlanArena.umbau`): Die Lava steigt, die Kathedrale zerfällt, Dornen und Ranken überwuchern das Palmenhaus, schwarzer Nebel steht im Tempel. Dazu ein Sturm im Stil des Pulssturms.
- **Sprungfelder statt grüner Winde:** Sperrt ein Boss eine Ebene, laden sich ihre Sprungfelder auf und werfen auf eine sichere.
- **Harter Panzer statt Schaden** bei verfehltem Debuffen (`panzerHartFaktor`, `panzerHartLeben`), jede Aufgabe verhindert einen sichtbaren Großangriff.
- **Lava** wirft Spieler wieder aus. Die Arenenwelt wird nicht mehr gespeichert.

## Stand 0.5.0 (2026-12-28)

**Ebenenwechsel für die anderen vier Bosse** (`boss/Ebenen`), nach dem Vorbild des Sturmauges:

- **Wechsel:** Winterherz, Aschenschmied, Urwuchs und Lichtschlinger verlassen nach 28, 23 oder 17 Sekunden (Phase 1 bis 3) ihre Ebene. Die Ebene mit den meisten Spielern wird unbrauchbar: 5 Sekunden violette Warnung, dann 8 Sekunden Schaden (`stufeSpannungAnteil`). Während einer Aufgabe ruht das Feld.
- **Grüner Wind:** Er öffnet sich in der Nähe jedes Spielers und trägt ohne eigenes Zutun auf eine sichere Ebene.
- **Phase 3:** Pfeiler brechen aus dem Boden und heben mit, wer darauf steht. Der Boden dazwischen bleibt verdorben, gekämpft wird oben.

**Flugbahnen der Winde** (`PlanArena.wurfbahn`): Drei Fehler ließen einen Wurf manchmal zu kurz geraten. Winde wehten aus Lavarinnen, Blockkanten knapp unter den Füßen wurden übersehen, und Ranken, Leitern oder Wasser auf dem Weg bremsten. Der Test `ebenen_*` wirft jetzt je Arena bis zu 400 Figuren mit den Maßen eines Spielers: 0 von rund 5.900 daneben.

**Geschlossene Räume schützen** (`debuff/Schutzraum`), auch ohne Kolonie:

- Debuffs steigen dort nicht. Mit Blocklicht ab 10 (`debuffGebaeudeLicht`) bauen sie ab. Links am Bildschirm steht dann „Geschützt“.
- Geprüft wird wie beim Gewächshaus mit Kernblock in Ecliptic Seasons: Die Luft breitet sich vom Kopf des Spielers aus und darf nirgends ins Freie kommen.
- Türen und Falltüren gelten auch offen als Wand, Glas und Scheiben sind dicht. Laub, Zäune und Leitern sind undicht (Block-Tag `kataklysmen:undicht`).
- Grenzen: 32 Blöcke zur Seite, 20 nach oben und unten, 12.000 Blöcke Luft (`schutzraumWeite`, `schutzraumHoehe`, `schutzraumGroesse`). Offene Höhlen und lange Stollen zählen deshalb nicht.
- Kosten: 3 bis 5 ms für eine Halle an der Obergrenze, höchstens alle 3 Sekunden je Spieler. Im Freien fast nichts.

Nicht geprüft: echte Spieler, Bilder der neuen Anzeige, Simulation der Kampfstärke mit den Ebenenwechseln.

## Stand 0.4.2 (2026-12-26)

Rückmeldung zu 0.4.1 (Sturmauge, Pinnacle): Das Auge blieb fast nur am Boden in Nahkampfreichweite, die oberen Ebenen waren unnötig, und in den Arenen ließ sich fliegen. Aus den Kampfberichten kam dazu: Verfehlte Aufgaben taten kaum weh (0 von 10 geschafft, trotzdem zwei Siege).

**Sturmauge: Stockwerke**

- **Drei Stockwerke:** unten (unter 5,5), Mitte (unter 13), oben. Das Auge hält sich auf einem auf und wechselt nach 19, 16,5 oder 15 Sekunden (Phase 1 bis 3).
- **Spannungsfeld:** Beim Wechsel lädt sich das alte Stockwerk auf. 5 Sekunden lang violette Flächen als Warnung, dazu ein grüner Wind, der ohne eigenes Zutun auf das neue Stockwerk trägt. Danach steht das alte unter Spannung und schadet, wer dort bleibt. Die Flächen entstehen dort, wo Spieler stehen, und folgen ihnen.
- **Phase 3, der Platz bricht:** Die Mitte des Hafenplatzes liegt rot da, vier Ringe sind grün. Dann bröckelt sie weg, und vier Schollen steigen mit allem, was darauf steht, auf 7, 10, 14 und 18. Dauer 88 Ticks, längster Server-Tick im Test 2 bis 7 ms. Wer in den Schacht fällt, den setzt der Wind über einer Scholle ab, das kostet halbe Ladung.
- **Arena:** fünf neue breite Trümmerstücke (Höhen 9, 16 und 18) und sechs weitere Aufwinde. Begehbare Felder Mitte/oben vorher 919/1155, jetzt 1259/1409, in Phase 3 1604/1820.
- **Flug:** Das Auge sucht sich einen Weg um die Wracks statt hindurch.

**Diener (alle fünf Bosse)**

Ein paar passende Wesen stehen jedem Boss bei (`boss/Diener`). Sie erscheinen 5 bis 10 Blöcke neben einem Spieler, gut eine Sekunde vorher liegt dort ein weißer Ring. Die erste Welle kommt nach 15 Sekunden. Während Aufgaben, Atempause und Finale kommen keine. Welche es sind, steht im Entity-Tag `kataklysmen:boss_diener/<event>`:

| Boss | Diener |
|---|---|
| Winterherz | Eiswanderer, Eiswürfel (YUNG's Cave Biomes), Eisspinne (Iron's Spellbooks) |
| Aschenschmied | Wüstenzombie, Magmawürfel, Lohe |
| Sturmauge | Ertrunkener, Böe, Phantom |
| Urwuchs | Sumpfskelett, Höhlenspinne |
| Lichtschlinger | Skelett, Witherskelett, Phantom |

| Regel | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Höchstens gleichzeitig (je weiterem Spieler einer mehr, nie über 8) | 2 | 2 | 3 | 3 | 4 | `stufeDienerAnzahl` (0 = aus) |
| Sekunden zwischen zwei Wellen | 45 | 40 | 35 | 30 | 28 | `stufeDienerSek` |
| Vielfaches ihres Lebens | 1 | 1,5 | 2,5 | 4 | 6 | `stufeDienerLeben` |
| Ein Treffer nimmt wenigstens | – | 1 % | 2 % | 3 % | 4 % | `stufeDienerTrefferAnteil` |

Sie lassen weder Beute noch Erfahrung fallen und schaden dem Boss nicht. Wer sieben Sekunden keinen Spieler erreicht, verschwindet und kommt bald näher wieder. Mit dem Boss verschwinden alle. Auf der Schwierigkeit „Friedlich“ kommen keine.

**Alle Bosse**

| Regel | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Verfehlte Aufgabe nimmt wenigstens (Rüstung hilft nicht) | 8 % | 14 % | 20 % | 28 % | 35 % | `stufeFehlschlagAnteil` |
| Heilung nach einem schweren Treffer, Anteil am Leben je Sekunde | 100 % | 40 % | 15 % | 6 % | 3 % | `stufeWundeHeilungAnteil` (ersetzt `stufeWundeHeilung`) |
| Spannungsfeld nimmt je Sekunde (Rüstung hilft nicht) | 4 % | 6 % | 8 % | 10 % | 12 % | `stufeSpannungAnteil` |

- **Strafen töten nie:** Sie lassen immer 2 Leben übrig, jetzt auch dann, wenn ein anderer Mod den Schaden zum kritischen Treffer macht (`Debuffs.begrenzen`).
- **Flugverbot in allen fünf Arenen** (`arena/Flugverbot`, `mixin/GleitenMixin`): Gleiten, Flugzauber, Flugtränke und fliegende Reittiere. Kreativmodus und Zuschauer sind ausgenommen. Aufwinde tragen weiter.
- **Kampfbericht:** dazu „Erlitten durch …“ je Quelle und „Spieler auf Ebene: …“.

**Simulation auf Pinnacle, allein** (`werkzeuge/kraft.sh kampf`):

| Boss | stärkster Spieler (29 Leben) | Testfigur (90 Leben) |
|---|---|---|
| Sturmauge | 4 von 6 gewonnen, 2:53 bis 3:26 | 3 von 6 gewonnen, 2:38 bis 2:46 |
| Aschenschmied | 2 von 2, 4:09 und 4:26 | 2 von 2, 3:13 und 3:27 |
| Urwuchs | 2 von 2, 3:34 und 3:38 | 2 von 2, 3:17 und 3:25 |
| Winterherz | 0 von 2 (1 Tod, 1 nach 6:00 offen) | 1 von 2, 4:12 |
| Lichtschlinger | 1 von 2, 2:56 | 2 von 2, 2:37 und 2:50 |

Alle Kämpfe mit Dienern, die Figur weicht 80 % der Zeichen aus. Sie springt nicht in Echtzeit wie ein Mensch, echte Kämpfe waren bisher leichter als die Simulation. Der Anteil der Diener am Schaden blieb klein.


Nicht geprüft: echte Spieler, Gruppen, Fliegen mit den echten Flug-Mods im Spiel.

## Stand 0.4.1 (2026-12-26)

Rückmeldung zu 0.4.0 (Sturmauge, Pinnacle, neuer Charakter mit 90 Leben): „nicht sonderlich schwer“, und „Executing“ aus Apotheosis sei zu stark. Der Kampf dauerte 2:00. Laut Kampfbericht machte der Spieler 53.543 von 71.280 Schaden, den Rest erledigte Executing auf einen Schlag. Phase 3 dauerte nur 13 Sekunden.

- **Hinrichtung wirkt nicht mehr:** Executing setzt das Leben unter 15 bis 25 % ohne Treffer auf 0. Unsere Bosse sterben nur noch durch echte Treffer (`AufgabenBoss.setHealth`, `die`). An anderen Wesen wirkt Executing wie bisher.
- **Nachsetzen:** Ab Frontier schlägt der Boss zusätzlich zu seinem laufenden Angriff bei den Spielern ein, dreimal kurz nacheinander: voraus in Laufrichtung, am aktuellen Ort, wieder voraus. Weiße Kreise (Radius 2,4, knapp eine Sekunde vorher), 35 % des Grundschadens. Während Aufgaben, Atempause und Finale ruht es.

| Regel | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Nachsetzen alle … Sekunden | – | 10 | 8 | 7 | 6 | `stufeNachsetzenSek` |
| Pause zwischen zwei Angriffen in Sekunden | 1,5 | 1,3 | 1,1 | 0,95 | 0,8 | `stufeAngriffAbstandSek` (ersetzt `stufeAngriffPauseSek`) |
| Ein voller Treffer nimmt wenigstens | – | 3 % | 6 % | 10 % | 15 % | `stufeTrefferMinAnteil` (ersetzt `stufeMindestTreffer`) |

- **Sturmläufe:** Beim Aschenschmied und beim Urwuchs trafen sie bis zu gut einen Block hinter dem Ende des gemalten Streifens. Jetzt treffen sie nur noch im Streifen.
- **Zwei unfaire Stellen beim Aschenschmied behoben:** Der Schlag auf den Amboss traf im Umkreis von 6 Blöcken, gemalt war ein Kreis von 2,4. Jetzt gilt beides für 4,5. Ein verpasster Block nahm einem Spieler mit 90 Leben 149 auf einmal, jetzt weit weniger.
- **Urwuchs steckte manchmal fest:** Wuchs er in Phase 2 unter dem dicken Ast an der Südseite, stand er mit dem Kopf im Holz. Jetzt gräbt er sich dort zuerst frei (`AufgabenBoss.muss`).
- **Kein Zufallsbonus auf feste Anteile:** Der Mindesttreffer und der Einschlag beim Stehenbleiben konnten durch Apothic Attributes kritisch treffen, dann war dieser Schaden um die Hälfte höher. Beide stehen jetzt im Tag `cannot_critically_strike`.
- **Übrige Treffer:** Alle anderen schweren Treffer der fünf Bosse lagen in der Simulation unter einem Zeichen oder waren Strafen für verfehlte Aufgaben.

## Stand 0.4.0 (2026-12-26)

Rückmeldung zu 0.3.0 (Pinnacle, gute, aber nicht ausgereizte Ausrüstung): Alle Bosse waren sehr leicht, Stehenbleiben und Zuschlagen reichte. Die Kämpfe dauerten 25 Sekunden bis 2,5 Minuten ohne einen Tod.

**Ursache:** Ein Edelstein von Apotheosis (`core/brawlers`) nimmt je Treffer bis zu 29 % des *aktuellen* Lebens (`current_hp_damage`). Mehr Leben half dem Boss deshalb nichts, nur die Grenze von 2 % je Treffer bremste, und bei fünf Schlägen je Sekunde ist das schnell vorbei. Der stärkste Spieler heilt sich dazu sehr schnell. Lebensraub hat er nicht (gemessen), wahrscheinlich sind es die Regeneration seiner Rüstung bei Treffern („revitalizing“) und doppelt so starke Heilung (`healing_received` 2,07).

| Regel | Haven | Frontier | Ascent | Summit | Pinnacle | Schlüssel in `[bosse]` |
|---|---|---|---|---|---|---|
| Der Boss hält mindestens so viele Sekunden durch (kürzer nur, wenn er verwundbar ist) | 90 | 105 | 120 | 135 | 150 | `stufeKampfMindestSek` |
| Pause zwischen zwei Angriffen in Sekunden (seit 0.4.1 kürzer) | 1,5 | 1,4 | 1,3 | 1,2 | 1,1 | `stufeAngriffPauseSek` (ersetzt `angriffPauseSek`) |
| Einschlag beim Stehenbleiben, Anteil am Leben des Spielers | 10 % | 12 % | 15 % | 18 % | 20 % | `stufeStehenSchaden` |
| Ein voller Treffer nimmt wenigstens (seit 0.4.1 mehr) | – | – | 2 % | 4 % | 6 % | `stufeMindestTreffer` |
| Wunde: 4 Sekunden nach einem Treffer heilt man je Sekunde höchstens | ohne Grenze | 40 % | 20 % | 12 % | 7 % | `stufeWundeHeilung` |

- **Stehenbleiben:** Wer 3 Sekunden (`stehenbleibenSek`) im Umkreis von 2,2 Blöcken bleibt, bekommt einen roten Kreis unter die Füße und gut eine Sekunde später einen Einschlag, gegen den Rüstung nicht hilft. Jeder weitere in Folge ist um die Hälfte des Grundwerts stärker, jeder Schritt weg nimmt eine Stufe zurück. Während Aufgaben, im Phasenwechsel und beim Finale zählt es nicht.
- **Prozentschaden** zählt nur, als hätte der Boss höchstens 2000 Leben (`prozentSchadenLeben`).
- **Wunde:** gilt auch für Schutzherzen, also auch für goldene Äpfel. Die Aufgabe „Heilen“ ist nicht betroffen.
- **Kampfbericht:** zeigt je Spieler, wie oft ihn der Einschlag beim Stehenbleiben traf.

Simulierte Kämpfe mit den Regeln von 0.4.0, noch mit Executing, allein auf Pinnacle, je Boss zwei je Spalte. „Stark“ ist der stärkste Charakter des Servers, „gut“ der Testcharakter aus der Rückmeldung.

| Boss | stark, steht nur | stark, weicht zu 80 % aus | gut, steht nur | gut, weicht zu 80 % aus |
|---|---|---|---|---|
| Aschenschmied | tot nach 24 / 44 s | Sieg 2:11 / 2:31 | tot nach 23 / 37 s | Sieg 4:24 / 4:32 |
| Sturmauge | tot nach 50 / 68 s | Sieg 2:14 / 2:39 | tot nach 17 / 33 s | Sieg 3:55 / 4:07 |
| Lichtschlinger | tot nach 19 / 34 s | Sieg 1:59 / 2:00 | tot nach 21 / 37 s | Sieg 3:16 / 3:17 |
| Winterherz | tot nach 26 / 48 s | Sieg 3:34 / 5:11 | tot nach 26 / 37 s | nach 6:00 offen, Boss bei 20 / 40 % (er heilt sich bei jeder verfehlten Aufgabe) |
| Urwuchs | tot nach 29 / 30 s | Sieg 2:47 / 2:55 | tot nach 16 / 23 s | Sieg 3:57, tot nach 3:35 (Boss bei 6 %) |

Weicht er nur aus 40 % der Zeichen aus, bleibt aber in Bewegung (Aschenschmied, Sturmauge, Lichtschlinger): Der starke gewinnt sechs von sechs Kämpfen, der gute drei von sechs. Unter den Regeln von 0.3.0 gewannen beide gegen den Aschenschmied im Stehen nach 20 bis 32 Sekunden.

Schwächere Charaktere auf Pinnacle (40 bis 125 Leben, wenig Rüstung) sterben weiterhin an ein bis drei vollen Treffern. Sie brauchen eine Gruppe oder eine niedrigere Weltstufe.

## Stand 0.3.0 (2026-12-25)

Auftrag nach dem ersten Spielen: größere Arenen, mehr Angriffe, Bosse etwa so stark wie die „Drachenfürsten“ aus „Wesen der Fremde“.

- **Arenen:** Alle fünf vergrößert, mit neuen Teilen und Ebenen, siehe „Arenen“.
- **Angriffe:** Jeder Boss hat fünf neue, darunter ein Finale in Phase 3, siehe „Bosse“.
- **Stärke:** Als „Drachenfürsten“ gelten die **Erstgeborenen** der Fremde (Ring 4), kein Wesen dort heißt wörtlich so. Leben, Schaden und Rüstung richten sich nach ihnen und steigen wie dort mit der Weltstufe von Apotheosis. Ein Treffer nimmt höchstens 2 % des Lebens (`trefferHoechstAnteil`, vorher 5 %).
- **Mit der Gruppe:** Anders als die Erstgeborenen wachsen unsere Bosse zusätzlich mit der Zahl der Spieler (0,75 Leben und 0,10 Schaden je weiterem Spieler, wie bisher).

| Weltstufe | Erstgeborene (Leben / Schaden) | unsere Bosse, Mittel für einen Spieler |
|---|---|---|
| Haven | 2.520 / 44,8 | 2.480 / 38,8 |
| Frontier | 6.120 / 60,8 | 6.026 / 52,8 |
| Ascent | 15.120 / 92,8 | 14.880 / 80,3 |
| Summit | 36.720 / 140,8 | 36.208 / 121,8 |
| Pinnacle | 81.720 / 236,8 | 80.352 / 205,3 |

| Boss | Leben | Schaden | Rüstung | Härte |
|---|---|---|---|---|
| Winterherz | 2400 | 38 | 12 | 4 |
| Aschenschmied | 2600 | 42 | 14 | 6 |
| Sturmauge | 2200 | 36 | 10 | 2 |
| Urwuchs | 2700 | 40 | 14 | 4 |
| Lichtschlinger | 2500 | 38 | 10 | 2 |

- **Config:** Die neuen Werte stehen unter neuen Schlüsseln (`grundLeben`, `grundSchaden`, `ruestung`, `ruestungshaerte`, in `[bosse]` dazu `trefferHoechstAnteil`, `weltstufen`, `stufeLeben`, `stufeSchaden`, `stufeRuestungsdurchschlag`, `stufeSchutzdurchschlag`). Eine vorhandene Config bekommt sie also von selbst. `weltstufen = false` schaltet das Wachsen mit Apotheosis ab. Auch die Nebenwesen sind angepasst (`frostsaeuleLeben`, `wurzelknotenLeben`, `peitschenrankeLeben`, `schattenhandLeben` und andere).
- **Zeichen am Boden:** Liegen mehrere übereinander, liegt Violett unten und Grün obenauf. Sichere Stellen sind so immer zu sehen.

## Stand 0.2.0 (Stufe 0, 2026-12-24)

- **Start und Kalender:** Die Jahreszeit wird ab den Vorzeichen festgehalten. Der Ausbruch kommt, wenn das Fenster vorbei ist und die Vorzeichen mindestens `vorzeichenMinStunden` gedauert haben, er fällt also nicht mehr aus, wenn die Gruppe durch die Nächte schläft. Verstellt etwas anderes den Kalender wiederholt, bekommen Admins eine Meldung.
- **Ablauf der Bosse:** Auftritt, Phasenwechsel und Tod sind eigene Abschnitte mit Animation, in denen der Boss nicht angreift und nicht angreifbar ist. Ein Treffer nimmt höchstens 5 % seines Lebens (ab 0.3.0: 2 %) und überspringt nie eine Phase. Das System mit den fünf Aufgaben ist unverändert.
- **Warnungen bei allen Bossen:** Weiß normaler Angriff, Rot schwerer Treffer, Violett Angriff mit eigener Regel, Grün Gelegenheit für den Nahkampf. Der Client malt sie selbst auf den Boden, auch über Stufen, sie hängen also nicht mehr an der Partikel-Einstellung. Wer Ziel einer Aufgabe ist, sieht unter dem Fadenkreuz, was hilft und wie viel Zeit bleibt.
- **Nach dem Sieg:** 2 Minuten Zeit in der Arena ohne Schaden, eigene Beute für jeden, Ausgang am Eintrittspunkt. Dunkelheit, Einfrieren und Festhalten enden sofort, damit jeder den Boss zerfallen sieht.
- **Arenen:** Alle fünf neu gebaut, keine mehr rund, jede mit mehreren Ebenen und eigenem, bewegtem Himmel, siehe „Arenen“ unter diesem Abschnitt.
- **Bosse:** Alle fünf neu gebaut und animiert, sie bewegen sich durch die ganze Arena und über alle Ebenen, siehe „Bosse“.
- **Kampfprotokoll:** `logs/kataklysmen-kaempfe.log` und `/kataklysmen bericht` mit Dauer je Phase, Schaden, Toden, Aufgaben und Angriffen.
- **Distant Horizons:** Nah- und Fernnebel folgen einer Rechnung in Blöcken (`client/Nebel`), dadurch gibt es keine Kante mehr am Rand der Chunks. Der unsichtbare Client misst in jedem Bild nach, ob beide wirklich gleich sind (`Nebelwache`, Zeile „Naher Nebel“ in der Ausgabe von `sicht.sh`). In der Arena gibt es keinen Event-Nebel und kein Meer mehr darunter. Asche und Bewuchs reichen farblich in die Fernsicht (`client/Fernfarben`): Boden von oben, Hänge und Bäume von der Seite gerechnet. Nachts ist der Nebel dunkel.
- **Fremde und Braumeister:** Die Pelze der Fremde schützen in ihren drei Stufen, ihre Tränke gegen Kälte und Hitze wirken, kalte Bisse zählen, Getränke beider Mods gelten als Alkohol. Alles über Tags, „Wesen der Fremde“ und Braumeister sind unverändert.
- **Namen:** Schattenfänger (war Traumfänger, den gibt es in der Fremde), Der Aschenschmied (Glutfürst), Wucherranke (Dornenranke), Bruch (Riss). Ids und Config-Abschnitte heißen wie vorher. Die Abschnitte M1 bis M6 unten benutzen noch die alten Namen.
- **Auf dem Client behoben:** Die eigene Atemwolke im Winter und die Tinte des Lichtschlingers verdecken nicht mehr die Sicht.
- **Config:** Eine vorhandene `kataklysmen-common.toml` behält ihre Werte, auch wenn der Mod neue Vorgaben mitbringt. Ändert sich eine Vorgabe oder ihre Bedeutung, bekommt der Schlüssel deshalb einen neuen Namen. Neu benannt sind `hitzeringRadius` und `hammerEinschlagRadius` (Aschenschmied, vorher `hitzezoneRadius` und `hammerRadius`) und `dornenzoneSek` und `dornenzoneFrei` (Urwuchs, vorher `dornenringSek` und `dornenringMin`). `sprungSek` (Aschenschmied) fällt weg. Alle anderen Zahlen stimmen mit der Config in der Instanz überein.

Im unsichtbaren Client angesehen: alle fünf Events in ruhiger und stürmischer Phase, die Rückkehr zum normalen Bild danach, alle fünf Arenen und die Bosse vom Auftritt bis zum Sieg. **Nur im Spiel zu prüfen:** `SPIELTEST.md`, Rundgang.

### Arenen (2026-12-24)

Jede Arena ist eine Vorlage aus Vanilla-Blöcken, mit Kulisse 117 bis 133 Blöcke breit (in 0.2.0 waren es 93 bis 103). Die Grundfläche ist um etwa zwei Drittel größer, die Kampffläche etwa doppelt so groß. Bilder liegen in `bilder/arenen/`, alle auf einen Blick in `uebersicht.jpg`. Die runden Arenen davor sind in `gen/alt/`.

| Boss | Arena (Vorlage in Blöcken) | Ebenen (Höhe über dem Hauptboden) | Was sich im Kampf ändert | Himmel |
|---|---|---|---|---|
| Winterherz | Gletscherdom: Kreuzkirche, vom Gletscher aufgerissen (117 × 59 × 117) | Höhlen, Herzkammer und Krypta −7, Schiff 0, Chor 2, Emporen, Lettner und Steg im Ostarm 6, Orgelempore, Laufgang, Turmstube und Radleuchter 11 | Phase 2: Der Boden über Höhle und Herzkammer bricht ein. Phase 3: Die Fenster bersten, der Leuchter stürzt | Polarlicht |
| Aschenschmied | Riesengießerei im Lavasee (129 × 59 × 129) | Hallenboden 0, Barrenstapel 1 und 2, Ladebühnen 3, Amboss 5, Türme, Laufstege und Bogenbrücke 7, Kranbahnen 14 | Lava flutet den Boden, ab Phase 2 ganz. Phase 3: Die Brücke stürzt ein | Rauch, Glut und Funken |
| Sturmauge | Wrackfeld im Auge des Sturms (133 × 81 × 133) | Unterscholle −6, Hafenplatz 0, Schiffsdeck 6, Brücken 8, Achterdeck 10, Bug, Trittscholle, Dachboden und Balkon 14, Baumscholle 17, Mühle 20, Turmgalerie 21 | Phase 2: Das Dach fliegt weg. Phase 3: Die Steinbrücke und die Mitte des Platzes brechen, vier Schollen steigen auf (0.4.2) | Wolkenwirbel mit Wetterleuchten |
| Urwuchs | Verwildertes Palmenhaus aus Kupfer und Glas mit zwei Flügeln (129 × 59 × 129) | Graben −4, Halle 0, Terrasse 4, Blätter und Pilzhüte 7 bis 8, Eisengalerie 8, Hängebeete 11 bis 16, Pilzhut, Ast, Hängebeet und Baumdeck 13, Firststeg 18 | Phase 2: Das Glas birst, Dornen überwuchern Zonen. Phase 3: Laufsteg und Galerie brechen | Frühlingsmorgen mit ziehenden Wolken |
| Lichtschlinger | Tempel der erloschenen Sonne (129 × 57 × 129) | Grube −5, Hof 0, erste Stufe 4, Galerie, Hallendach und zweite Stufe 8, dritte Stufe 12, Gipfel 16 | Phase 2: Die Brücke bricht, die Lampen gehen aus. Phase 3: Der Sonnenring erlischt und bricht | schwarze Sonne |

- **Regeln für alle:** Keine Arena ist rund. Zu jeder Ebene führen mehrere Wege, dazu Aufwinde (Eisgeysire, Dampfdüsen, Springpilze, Lichtschächte), die eine Ebene höher werfen. Säulen, Mauern und Möbel im Kampfraum geben Deckung. Spieler kommen im Norden an und sehen hinter dem Boss einen großen Blickfang.
- **Wand:** Ringsum steht eine unsichtbare Wand. Nur die Sturmarena ist offen: Wer dort ins Leere fällt, landet mit Schaden wieder am Eingang. Ein Fall auf ein Wrackteil tut nicht weh.
- **Himmel und Licht:** `client/ArenaHimmel` gibt jeder Arena eigenen Himmel, eigene Lichtfarbe und leichten Dunst, `client/Himmelsbilder` zeichnet, was sich bewegt. Nach dem Sieg klart es in 20 Sekunden auf, und die Sonne kommt zurück. Mit Shader rechnet dieser den Himmel selbst. Distant Horizons zeichnet in der Arena und in der Ewigen Nacht keine Wolken.
- **Plan:** Plätze, Zonen und einstürzende Teile stehen in `arena_plan/<boss>.json`, nicht mehr als Marker-Blöcke in der Vorlage. Vorlage und Plan schreibt immer dasselbe Skript, beide gehören zusammen.
- **Lavaboden:** Beim Aschenschmied wird jeder Block aus dem Tag `kataklysmen:lavaboden` zu Lava und danach wieder zu genau dem Block, der dort lag.
- **Kulisse:** Lava entzündet in der Arena nichts. Auf den Kampfflächen zeigt die Wucherung keinen Bewuchs, sonst wären Warnungen verdeckt.
- **Aufbau:** Die Vorlage wird gesetzt, wenn der erste Spieler durch den Bruch geht. Wie lange der Server dafür stillsteht, steht im Log („Vorlage … in … ms gebaut, davon … ms Chunks laden“), im Test 0,2 bis 0,9 Sekunden, im Client beim ersten Mal nach dem Start bis 2,2 Sekunden.
- **Fliegen:** seit 0.4.2 in allen Arenen gesperrt, sonst käme man über die unsichtbare Wand.
- **Ändern:** `python gen/arenen.py --probe <ordner> <name>` zeigt eine Änderung als grobes Bild und prüft die Wege, ohne die Vorlage anzufassen. Ohne `--probe` wird sie gespeichert. Danach `test.sh`.

### Bosse (2026-12-24)

Alle fünf Modelle sind neu, Vorbild ist „Wesen der Fremde“: flächige Formen, wenige Töne, ein Gesicht, Gelenke. Vorher hatte jeder 5 bis 6 Animationen, die 1 bis 7 Knochen bewegten. Filme aus dem Spiel liegen in `bilder/bosse/`.

| Boss | Animationen | So nutzt er die Ebenen | Eigene Angriffe (**neu in 0.3.0**) |
|---|---|---|---|
| Winterherz | 22 | gleitet durch den ganzen Dom | Splittersalve, Frostatem, Absturz, Eisstacheln, Frostpuls, **Krallen, Zapfen, Kiefer, Kranzhieb** (ab Phase 2), **Frost** (Finale) |
| Aschenschmied | 20 | geht, watet durch Lava, springt auf Türme und Amboss | Hammer, Schwung, Magmawelle, Lavawurf, Hieb nach oben, Sprung, Amboss, **Sturmlauf, Haken, Wirbel, Glutregen** (ab Phase 2), **Guss** (Finale) |
| Sturmauge | 22 | kreist auf der Höhe seines Ziels | Blitze, Windstoß, Armschlag, Sturzflug, Blitzkette (ab Phase 2), Strahl (Phase 3), **Windhosen, Trommel, Trümmerwurf** und **Sog** (ab Phase 2), **Himmelssturz** (Finale) |
| Urwuchs | 29 | kriecht, gräbt sich ein und bricht auf einer anderen Ebene hervor | Hieb, Fegen, Schlagranken, Wurzelbruch, Dornenwurf, Pollen, Graben, Sporenstoß (Phase 3), **Geweihsturm, Stampfen, Rankenpeitsche, Wurzelknäuel** (ab Phase 2), **Frühling** (Finale) |
| Lichtschlinger | 34 | zerfließt zur Pfütze und taucht woanders auf, hängt kopfüber am Torbalken | Krallen, Verschlingen, Dunkelheitspuls, Schattenhände, Speere, Versinken, Sturz, Lichtfraß, **Schere, Hatz, Lichtfächer, Schattenflut** (ab Phase 2), **Finsternis** (Finale) |

- **Finale:** Jeder Boss hat in Phase 3 einen Angriff, der die ganze Arena trifft (Violett auf allen Ebenen, frühestens alle 45 Sekunden). Es gibt immer eine sichere Stelle: beim Winterherz an brennenden Wärmebecken, beim Sturmauge unter Dach, beim Urwuchs in den wandernden grünen Ringen, beim Lichtschlinger im ausgespuckten Licht oder an brennenden Altären, beim Aschenschmied auf Bühnen, Amboss, Türmen und Stegen (die Barrenstapel sind zu niedrig). Danach ist der Boss kurz verwundbar. Wer das Zeichen keine 12 Ticks lang sehen konnte, bleibt verschont.
- **Bild und Schaden:** Der Server liest die Zeiten aus derselben Quelle wie die Animation (`takte/<boss>.json`). Der Schaden fällt in dem Tick, in dem der Schlag im Bild ankommt.
- **Auswahl:** Der Boss wählt nach Entfernung und Ebene seines Ziels. Was lange nicht kam, wird wahrscheinlicher, ebenso ein Wechsel des Orts. Koop-Angriffe kommen in einer Gruppe zuverlässig.
- **Unverändert:** die fünf Aufgaben und die Koop-Angriffe. Ein Treffer der eigenen Angriffe macht das 0,3- bis 1,2-Fache des Grundschadens.
- **Behoben beim Prüfen der Mechanik:**
  - Angriffsanimationen begannen erst im Moment des Schadens. Geschosse, Wurzeln und Samenkapseln waren unsichtbar.
  - Der Windstoß des Sturmauges warnte nur auf der untersten Insel. Pollenwolke, Sog und Vollblüte kamen ohne Warnung.
  - Bosse drehten sich bei gerichteten Angriffen weiter mit, Zeichen und Schlag passten dann nicht zusammen.
  - Zonen und Wellen trafen auch Spieler auf anderen Ebenen.
  - Das Ziel einer Aufgabe erfuhr kaum, dass es das Ziel war.
- **Gefunden und behoben durch die Kampfprobe:** Hitzezone traf eine Ebene tiefer und ohne sichtbaren Ring, Eisstacheln trafen bis zu dreimal zugleich, der Urwuchs blieb minutenlang an einem Platz und wuchs in einen Ast, der Aschenschmied stand nach dem Einsturz der Kranbrücke in der Luft.

## Stand M1

Die Abschnitte M1 bis M6 beschreiben, was damals gebaut wurde. Für Arenen, Modelle und eigene Angriffe der Bosse gelten die Abschnitte „Stand 0.3.0“ und „Stand 0.2.0“ oben, die Marker-Blöcke für eigene Vorlagen gibt es nicht mehr.

Fertig und gebaut: Gerüst, Zustand mit Online-Timern, Config (alle Werte aus Abschnitt 11), Admin-Befehle, Omen-Items, Kalender-Festhalten und Wettersteuerung mit Schutzschicht und Wiederherstellung, Pulsplan, Texturvarianten-Prototyp, Stärke-Regler mit Netzwerk-Sync, Debuff-Framework mit HUD, Origin-Faktoren, Kolonie-Abfrage, Arena-Dimension mit Riss, Slots und Aufräumen beim Start (im Dev-Server geprüft: Ordner wird beim Start gelöscht), Skalierungs- und Koop-Framework.

Noch offen für die M1-Abnahme (im Spiel):
- Wetter nach hartem Abbruch mitten im Sturm; Kolonisten gehen bei Event-Regen heim.
- Texturvarianten mit Ecliptic Seasons und Sodium (wird das Overlay gezeichnet, keine Konflikte mit dem Schnee).
- Tod in der Arena mit Corpse, Corpse-Curios-Compat und Rucksäcken.
- Config vom Server: Auf dem Server zeigt F3 „Config vom Server ja“, eine abweichende lokale Config (z. B. `sprintGesperrtAb`) wirkt dann nicht.

Bewusst später: Omen-Beschaffung (erledigt, siehe „Omen-Beschaffung“ unten), DH-Nebel (mit M3 erledigt), JourneyMap-Ausnahme der Riss-Dimension (Eintrag in der Server-Config der Instanz, nicht Teil des Mods).

## Omen-Beschaffung (Abschnitt 3)

Fertig, gebaut und getestet (GameTests):
- **Truhen:** Der Global Loot Modifier `kataklysmen:omen_truhe` legt mit `omen.truhenChance` ein Omen in Truhen aus der Liste `omen.truhen`. Die Liste ist ein Platzhalter mit den Schatz-Truhen aus Vanilla und YUNG (End-City, Bastion, Ancient City, Waldanwesen, vergrabener Schatz, Festungsbibliothek, Wüsten- und Dschungeltempel, Pharaonengrab, YUNG-Schatzkammern). Lootr würfelt pro Spieler.
- **Bossmonster:** Entity-Tag `kataklysmen:omen_bosse` (Dead King und Tyros aus Iron's Spellbooks) und Apotheosis-Bosse (`omen.apotheosisBosse`). Mit `omen.bossChance`, nur wenn ein Spieler tötet.
- **Welches Omen:** gleich verteilt unter den fünf.

Noch offen:
- **Auslegungen:** Was „höherwertig“ ist, ist eine Auswahl nach Namen der Tabellen. Gewichte zwischen den Omen und die Chancen legt das Konzept nicht fest. Wither und Enderdrache zählen nicht, sie lassen sich über den Tag ergänzen.
- **Im Spiel zu prüfen:** Lootr-Truhen, YUNG-Strukturen, echte Apotheosis- und Iron's-Bosse (Iron's und Apotheosis fehlen im GameTest-Server, geprüft ist der Apotheosis-Schlüssel an einem normalen Mob).

## Event-Mobs und Schnittstelle

- **Event-Mobs:** Eigener Spawner (`core/EventMobs`), Mobs aus dem Entity-Tag `kataklysmen:event_mobs/<event>`. Belegt ist nur der Ewige Winter: Stray, Iceologer, Ice Cube, Ice Spider (die drei Mod-Mobs optional). In den Jars nachgesehen: alle drei sind Monster (Iceologer 24 HP, Ice Cube 32 HP, Ice Spider 50 HP und 8 Schaden, daher Gewicht 1).
- **Schnittstelle für andere Mods:** Paket `api` (`KataklysmenApi`, `EventInfo`, `KataklysmusEvent`) und `client/KataklysmenClientApi`. Beschreibung für den geplanten Mod mit neuen Wesen in `SCHNITTSTELLE.md`.
- **Im Spiel prüfen:** Spawnrate und Mischung, ob Iceologer und Ice Spider an der Oberfläche passend auftauchen.

## Event-Materialien und Rezepte (Abschnitt 5)

Fertig, gebaut und getestet (GameTests). Festgelegt am 2026-12-13: Rezepte aus Event-Materialien, die Materialien kommen von Mob-Drops im Event.
- **Materialien:** Sturmglas (Sturmfront), Frostkristall (Ewiger Winter), Glutasche (Aschesommer), Wuchersporen (Wucherung), Schattenstaub (Ewige Nacht). Eigene Texturen, im Kreativ-Tab.
- **Mob-Drops:** Ein Monster, das ein Spieler im Ausbruch (nicht in den Vorzeichen) in der Oberwelt tötet, droppt mit `material.mobChance` (0,05) das Material des laufenden Events. Monster aus Spawner-Blöcken droppen nichts, solange `material.spawnerMobs` aus ist (keine Mob-Farmen). In der Arena droppen Mobs nichts.
- **Boss:** Nach dem Sieg bekommt jeder Teilnehmer `material.bossAnzahl` (8) direkt ins Inventar, wer offline oder tot ist, beim nächsten Einloggen. Bei vollem Inventar fällt der Rest vor ihm auf den Boden.
- **Behoben dabei:** Der Sieg zählt nur beim ersten echten Tod des Bosses. Vorher hätte ein zweiter Tod im selben Moment die Beute verdoppelt, und ein Tod, den ein anderer Mod abbricht, hätte trotzdem als Sieg gegolten.
- **Rezepte:**
  - Sturm-Amulett: Faden oben, Sturmglas links, rechts und unten, Blitzableiter in der Mitte.
  - Wärmestein: Magmablock in der Mitte, Frostkristall oben, unten, links und rechts.
  - Pollenmaske: Leder, Wuchersporen, Leder (oben) und Wuchersporen, Wolle, Wuchersporen (darunter).
  - Räucherwerk (2 Stück, formlos): Wuchersporen, Kohle oder Holzkohle, Stock.
  - Kühlstein (seit 2026-12-14): Packeis in der Mitte, Glutasche oben, unten, links und rechts.
  - Schattenfänger (seit 2026-12-14, bis 0.1.0 „Traumfänger“): Schattenstaub in den vier Ecken, Faden oben, links und rechts, Feder unten in der Mitte, Mitte frei.
- **Rezeptbuch:** Wie bei Vanilla schaltet das Material im Inventar die passenden Rezepte frei (Advancements unter `recipes/`).

Noch offen:
- **Auslegungen:** Namen der Materialien, Chancen, Boss-Menge und die Rezepte selbst. Kühlstein (Glutasche) und Traumfänger (Schattenstaub) seit 2026-12-14.
- **Im Spiel zu prüfen:** Menge im echten Event (reicht 5 % für ein Amulett pro Abend?), Boss-Beute nach einem echten Sieg.

## Stand M2 (Sturmfront)

Fertig, gebaut und getestet (GameTests): Event-Blitze (`visualOnly`, Metallrüstung und Metall-Origins werden bevorzugt, Kolonien werden verschont), Blitzableiter ziehen ab (auch die Friends-&-Foes-Varianten), Debuff Aufgeladen (Blitze laden, volle Ladung entlädt sich auf Umstehende, Abbau am Ableiter), Böen (Elytra und Origins-Flug, Origin-Faktor `boeen`), Sturm-Amulett (halbe Ladung, blockt Regenschaden der Origins), Hinweis-Blitze in Richtung Riss, Client-Visuals, Boss Das Sturmauge mit drei Phasen, Basisangriffen (Blitzkreise, Windstoß, Armschlag), den fünf Aufgaben (Blitzlanze, Wolkenpanzer, Überladung, Auge, liegender Wolkenarm) und den Koop-Angriffen Stufe 2 bis 5.

Skalierung: Vanilla deckelt `max_health` bei 1024. Der Boss behält daher sein Basisleben und teilt eingehenden Schaden durch den Lebensfaktor aus 16.2. Das Basisleben in der Config ist auf 1024 begrenzt.

Alle neuen Zahlen sind Platzhalter in `kataklysmen-common.toml` (Abschnitte `sturmfront` und `sturmauge`, Anforderungen unter `bosse`).

Noch offen:
- **Beschaffung des Sturm-Amuletts:** Erledigt, Rezept aus Sturmglas (siehe „Event-Materialien und Rezepte“).
- **`origin_factors.json`:** Erledigt. Eine Datei aus M1 bekommt die `boeen`-Einträge (Breeze, Air Mage, Windwalker ×0,5) beim Laden dazu, vorhandene Werte bleiben.
- **Im Spiel zu prüfen:** Blitzlanze mit Schild blocken, Amulett gegen Regenschaden, Böen auf dem Client, Modell und Animationen, Visuals mit und ohne Shader, Kampf mit mehreren Spielern in der echten Arena.
- **DH-Nebel:** mit M3 erledigt (auch für die Sturmfront, grünlich).
- **Assets:** Modelle, Texturen, Leuchtmasken, Animationen und Partikel sind eigene Assets aus `gen/` (siehe Abschnitt Assets). Die Sounds verweisen weiter auf Vanilla.

Hinweis: `kuehlend` enthält `minecraft:potion` (alle Tränke). Dass nur die Wasserflasche kühlt, prüft der Code mit dem Hitzschlag (M4).

## Stand M3 (Ewiger Winter)

Fertig, gebaut und getestet (GameTests):
- **Debuff Unterkühlung:** Ab Stufe 2 Verlangsamung, Hunger je Stufe, ab Stufe 3 kein Sprint mehr. Zauber werden langsamer (Iron's `cast_time_reduction`), ab Stufe 4 können sie verpuffen. Pfeile streuen mehr.
- **Gegenmittel:** Wärmequellen (Block-Tag `waermequelle`, nur brennend), Brennen, Lava, Wohlbehagen, Feuer-Zauber, Fellkleidung aus Meadow (je Teil ein Viertel Schutz), Wärmestein (Curios-Talisman, halber Anstieg), warme Mahlzeit.
- **Feldfrüchte:** Im Ewigen Winter wachsen sie nur im Kolonie-Gebiet, mit halber Rate.
- **Vorzeichen:** Tiere ziehen von den Spielern weg.
- **Client:** Schnee, wechselnde Windrichtung mit Böen, Verwehungen, Atemwolken, heulender Wind aus der Windrichtung, weißer Nebel (im Sturm sehr kurze Sicht), Frost-Rand, der mit der Unterkühlung wächst, grau-blaue Tönung. Fernnebel über Distant Horizons. Keine Texturvariante auf den Blöcken, den Schnee zeichnet Ecliptic Seasons (Entscheidung 2026-12-14).
- **Boss Das Winterherz:** Drei Phasen. Der Herzschlag gibt den Takt vor, wird langsamer und stolpert in Phase 3. Basisangriffe Eissplitter-Salve und Frostatem.
  - Phase 1: Frostsäulen mit Frostzonen, sie schmelzen nur durch Feuer.
  - Phase 2: Blizzard-Böen, Wärmebecken erlöschen reihum.
  - Phase 3: Splitter in Reihenfolge, nach Ablauf der Zeit heilen sie den Boss.
  - Die fünf Aufgaben: Frostlanze, Eis-Panzer, Eingefroren, Kern, Eisadern. Dazu die Koop-Angriffe Stufe 2 bis 5.

Gemeinsam genutzt: Sturmauge und Winterherz erben jetzt von `boss/AufgabenBoss` (Phasen, Leisten, Aufgaben-Auswahl, Panzer, Lanze, Schadensregeln). Für das Sturmauge hat sich nichts geändert, seine Tests sind weiter grün.

Alle neuen Zahlen sind Platzhalter in `kataklysmen-common.toml` (Abschnitte `ewigerWinter` und `winterherz`, Origin-Listen für Hunger unter `debuffs`).

Noch offen:
- **Beschaffung des Wärmesteins:** Erledigt, Rezept aus Frostkristallen (siehe „Event-Materialien und Rezepte“).
- **Himmel:** NeoForge hat kein Ereignis für die Himmelsfarbe. Der grau-blaue Himmel entsteht über Nebel und Bildschirm-Tönung.
- **Sprintsperre auf dem Client:** Erledigt. Der Server schickt `sprintGesperrtAb` und die anderen Client-Werte der Config beim Login und nach jedem Neuladen (F3 zeigt „Config vom Server“).
- **Ohne Iron's Spellbooks:** kein Verpuffen und keine Wärme durch Feuer-Zauber. Säulen und Eis-Panzer brauchen dann Feuerpfeile oder andere Feuer-Treffer. Flammenschwerter zählen nicht, weil der Treffer selbst kein Feuerschaden ist.
- **`origin_factors.json`:** Für M3 sind keine neuen Einträge nötig. Die Kälte-Faktoren aus Abschnitt 5 gab es schon in M1.
- **Im Spiel zu prüfen:** Visuals und DH-Nebel mit und ohne Shader, Sprintsperre, Fellkleidung und warme Mahlzeiten, Zauber, Winterherz mit mehreren Spielern in der echten Arena, Modell und Animationen.
- **Assets:** Modelle, Texturen, Leuchtmasken, Animationen und Partikel sind eigene Assets aus `gen/`. Sounds verweisen auf Vanilla (Wind = Elytra-Geräusch), der Frost-Rand ist der Vanilla-Pulverschnee-Rahmen.

## Stand M4 (Aschesommer)

Fertig, gebaut und getestet (GameTests):
- **Debuff Hitzschlag:** Steigt im Aschesommer überall in der Oberwelt außerhalb von Kolonien. Schwere Rüstung (Item-Tag `schwere_ruestung`) beschleunigt je Teil um ein Viertel. Feuerresistenz senkt den Anstieg (`feuerresistenzFaktor`). Wirkung: mehr Hunger je Stufe (Origins ohne Hunger werden stattdessen langsamer), ab Stufe `hitzschlagSchadenAb` Schaden alle paar Sekunden bis 2 HP.
- **Gegenmittel:** Wasserflasche und kühlende Getränke (Item-Tag `kuehlend`, bei Tränken zählt nur die Wasserflasche) senken den Wert. Alkohol (Item-Tag `alkohol`) erhöht ihn.
- **Brackwasser:** Glasflasche oder Eimer an einer Wasserquelle geben im Aschesommer Brackwasser. Abkochen in Ofen, Räucherofen oder auf dem Lagerfeuer ergibt Wasserflasche bzw. Wassereimer. Geschützte Kolonien und fremde Claims (`mayInteract`) sind ausgenommen.
- **Client:** Hitzeflimmern über heißem Boden am Tag, Ascheflocken (in der Hitzewelle dicht), Dampf über Wasser, Tumbleweeds, die mit dem Wind rollen. Fata Morgana mit See, Oase oder (nahe am Riss) einem Riss-Bild, das in Richtung Riss häufiger erscheint und beim Näherkommen verblasst. Warmer Wind, Zikaden, Feuerknistern, Bernstein-Nebel (in der Hitzewelle rot und kürzer), orange-rote Bildschirm-Tönung, DH-Fernnebel.
- **Biom-Tönung:** Gras, Farne, Ranken, Zuckerrohr und Laub werden mit den Texturstufen gelblicher (30 % bzw. 60 % Richtung Stroh). Die Asche-Textur ist die Texturvariante aus dem M1-Prototyp.
- **Boss Der Glutfürst:** Drei Phasen, ein Teil des Schadens ist magisch und trifft auch mit Feuerresistenz.
  - Phase 1: Lavaschübe über einen Sektor, mit Warnung durch glühende Risse. Die Lava weicht nach `lavaDauerTicks` zurück.
  - Phase 2: Lavaschübe über die ganze Fläche bis auf die Inseln, Hitzezone um den Boss.
  - Phase 3: Sprünge von Insel zu Insel mit Flächenschaden bei der Landung.
  - Basisangriffe: Lavaball (mit Warnring und Feuerzone), Magmawelle (Ring, Springen hilft), Hammerschlag.
  - Die fünf Aufgaben: Schlackenhieb (Blocken), Schlackenpanzer (Debuffen: Verlangsamung oder Kälte, auch Schneebälle), Hitzewelle (Buffen: Feuerresistenz), Sichtschlitz (Fernkampf), Fußplatten (Nahkampf).
  - Koop-Angriffe Stufe 2 bis 5. Stufe 4 bringt Lava über drei Sektoren, Stufe 5 (Feuersbrunst) über die ganze Fläche.

Alle neuen Zahlen sind Platzhalter in `kataklysmen-common.toml` (Abschnitte `aschesommer` und `glutfuerst`).

Noch offen:
- **Talisman für den Aschesommer:** Erledigt (Entscheidung 2026-12-14): Kühlstein im Curios-Slot `charm`, Anstieg ×`kuehlsteinFaktor`, Rezept Packeis und 4 Glutasche.
- **Bedingung für den Hitzschlag:** Erledigt (Entscheidung 2026-12-14): Im Wasser und ohne Himmelslicht am Kopf (Höhle, geschlossener Raum) kein Anstieg, er baut ab. Ohne vollen Himmel (Dach, Bäume) Anstieg ×`hitzeSchattenFaktor`. Auslegung: Ein geschlossenes Haus zählt wie eine Höhle.
- **Biom-Tönung mit Sodium:** Die Tönung hängt sich in die Vanilla-Blockfarben. Ob Sodium sie übernimmt, ist im Spiel zu prüfen. Sie springt mit den Texturstufen und blendet nicht weich über.
- **Wasser:** Die Farbe der Wasseroberfläche bleibt. Es gibt nur Unterwasser-Nebel und Dampf.
- **Im Spiel zu prüfen:** Visuals, Tumbleweeds und Fata Morgana mit und ohne Shader, DH-Nebel, Tönung, Getränke aus Brewery und Herbal Brews (Tags `kuehlend`, `alkohol`), Glutfürst mit mehreren Spielern in der echten Arena, Modell und Animationen.
- **Assets:** Modell, Texturen, Leuchtmasken, Animationen, Partikel und das Asche-Overlay sind eigene Assets aus `gen/`. Sounds verweisen auf Vanilla (Wind = Elytra, Zikaden = Bienen, Knistern = Lagerfeuer).

## Stand M5 (Wucherung)

Fertig, gebaut und getestet (GameTests):
- **Debuff Pollen:** Steigt in der Wucherung überall in der Oberwelt außerhalb von Kolonien. Ab Stufe `niesenAb` niesen Spieler (Sprint aus, kurz langsamer), ab `sichtAb` legt sich ein gelber Schleier über das Bild und die Sicht wird kürzer, ab `atemnotAb` gibt es im Wald (Wald, Dschungel, Taiga) Atemnot: langsamer, kein Sprint.
- **Gegenmittel:** Pollenmaske (Curios-Slot `head`, halber Anstieg, gilt auch für Pollenwolken im Kampf), Räucherwerk (benutzen wie Essen, gibt `raeucherwerkSek` lang den Effekt Räucherduft, solange steigen die Pollen nicht und Pollenwolken wirken nicht).
- **Ranken:** In Spielernähe wachsen zufällig Ranken und Dornenranken aus dem Boden (nicht in Kolonien, nicht im Wasser). Ranken halten fest (Effekt Festgehalten: Tempo und Sprung 0, höchstens `rankenHaltSek`, danach kurz frei) und schaden leicht. Dornenranken schaden und verlangsamen. Sie verschwinden nach `rankenLebensdauerSek` und werden nicht gespeichert. Kappen geht mit jedem Schaden.
- **Vorzeichen:** Pflanzen in Spielernähe wachsen schneller (zusätzliche Wachstums-Ticks).
- **Feldfrüchte:** Im Kolonie-Gebiet wachsen sie im Event schneller (`koloniewachstumWucherung`), außerhalb normal.
- **Client:** Sporen treiben mit dem Wind (dicht in Wäldern, kaum in trockenen Biomen), Leuchtpartikel über Pflanzen (dichter Richtung Riss), Pollenschleier, eine riesige Blüte am Horizont nahe dem Riss, Summen, Rascheln und Knacken bei Ranken. Grün-warmer Nebel mit kürzerer Sicht in der Vollblüte, grün-warme Bildschirm-Tönung, DH-Fernnebel. Bewuchs auf den Blöcken (siehe Abschnitt Assets): Moos, Klee, Flechten, Ranken, Gras, Farn, Blumen, Wucherblüten und Hängemoos, je nach Untergrund und freier Seite.
- **Biom-Tönung:** Gras, Farne, Ranken und Laub werden mit den Texturstufen satter (30 % bzw. 60 % mehr Sättigung).
- **Boss Der Urwuchs:** Drei Phasen, Schule Natur (resistent gegen Natur, schwach gegen Feuer).
  - Phase 1: Wurzelknoten mit eigenem Leben. Solange einer steht, regeneriert der Boss, Leuchtadern pulsieren von den Knoten zum Boss. Gift stoppt die Regeneration für `regenStopSek`.
  - Phase 2: Die Knoten verwelken, der Boss wächst (`urwuchs.wachstum`). Ein Ring aus Dornenranken rückt alle `dornenringSek` nach innen bis `dornenringMin`, außerhalb gibt es Dornenschaden und einen Stoß nach innen. Samenkapseln entlassen Setzlinge (höchstens `setzlingeMax`, Feuer wirkt doppelt). Die Pollenwolken werden größer.
  - Phase 3: Die Blüte ist offen, Geschosse auf Blütenhöhe machen ×`blueteFaktor`. Dazu Sporenstöße.
  - Basisangriffe: Wurzelbruch (der Boden hebt sich vorher), Dornenwurf, Pollenwolke.
  - Die fünf Aufgaben: Wurzelhieb (Blocken), Rindenpanzer (Debuffen: nur Gift oder Iron's `blight`), Wurzelnetz (Buffen: die Wurzel kappen, Milch oder `cleanse`), Blüte öffnet sich (Fernkampf), Wurzelstock liegt offen (Nahkampf).
  - Koop-Angriffe: 2 Wurzelhieb (Blocken + Debuffen), 3 Wurzelnetz (Buffen + Nahkampf + Fernkampf), 4 Dornenblüte (Blocken + Debuffen + Fernkampf + Nahkampf), 5 Vollblüte (alle fünf, mit Pollenwolke über der ganzen Arena und Wurzeln unter allen Spielern).

Behoben (betrifft auch M2 und M3): Wenn ein Spieler beim Buffen Milch trank, zählte das als Erfolg, und der Boss entfernte den Effekt gleich noch einmal. Milch entfernt alle Effekte in einer Schleife, das zweite Entfernen hätte den Server abstürzen lassen. Das galt für Eingefroren (Winterherz), Überladen (Sturmauge) und Festgehalten (Urwuchs). Jetzt wird ein Effekt, der gerade entfernt wird, nicht noch einmal entfernt. Der Test nutzt dafür echte Milch-Heilung.

Behoben nach dem ersten Test im Spiel (2026-12-13): Der Client stürzte ab, sobald die Texturvarianten an- oder umsprangen („Encountered exception while building chunk meshes“, `ConcurrentModificationException` in `OverlayModel`). Sodium baut Chunks in mehreren Threads, der Cache der Overlay-Flächen war nicht thread-sicher. Er ist jetzt eine `ConcurrentHashMap`, die Texturstufe in `ClientState` ist `volatile`. Betrifft Aschesommer und Wucherung (der Ewige Winter hat keine Texturvariante mehr). Im GameTest nicht prüfbar (kein Client), also im Spiel erneut prüfen.

Alle neuen Zahlen sind Platzhalter in `kataklysmen-common.toml` (Abschnitte `wucherung` und `urwuchs`).

Noch offen:
- **Beschaffung von Pollenmaske und Räucherwerk:** Erledigt, Rezepte aus Wuchersporen (siehe „Event-Materialien und Rezepte“).
- **Bedingung für die Pollen:** Sie steigen überall außerhalb von Kolonien. Nur die Atemnot hängt am Biom (Wald, Dschungel, Taiga). Weitere Abhängigkeiten (Wüste, Höhlen) nennt das Konzept nicht.
- **Auslegungen:** Atemnot ist umgesetzt als langsamer und kein Sprint, Niesen als kurzes Verlangsamen und Sprint aus. Die Sichtstörung ist nur auf dem Client (Schleier und kürzerer Nebel). Die Pollenmaske belegt den Curios-Slot `head` und ist damit auch der Event-Talisman.
- **Ranken:** Sie erscheinen in einer festen Rate (`rankenProMinute`), unabhängig von Puls oder Phase.
- **Vollblüte:** Die Reihenfolge der fünf Aufgaben folgt der Aufgaben-Tabelle (Blocken, Debuffen, Buffen, Fernkampf, Nahkampf). Das Konzept legt sie nicht fest.
- **Blüte als Schwachpunkt:** Es zählen nur Geschosse auf Blütenhöhe (45 bis 80 % der Boss-Höhe), Nahkampf nicht.
- **Biom-Tönung mit Sodium:** wie in M4 im Spiel zu prüfen.
- **Im Spiel zu prüfen:** Visuals und DH-Nebel mit und ohne Shader, Blüte am Horizont, Pollenmaske im Curios-Menü, Räucherwerk-Animation, Ranken im Gelände, Urwuchs mit mehreren Spielern in der echten Arena, Modell und Animationen, Natur-Resistenz und `blight` mit Iron's Spellbooks.
- **Assets:** Modelle, Texturen, Leuchtmasken, Animationen, Partikel und der Bewuchs sind eigene Assets aus `gen/`. Sounds verweisen auf Vanilla (Summen = Bienen, Rascheln = Azaleenlaub, Knacken = Bambus).

## Stand M6 (Ewige Nacht)

Fertig, gebaut und getestet (GameTests, der Client-Teil nur gebaut):
- **Nur optisch:** Die echte Tageszeit läuft weiter, kein Wetter, Kolonisten arbeiten normal. Dass es im ersten Test im Spiel Tag wurde, lag daran, dass M6 noch fehlte: Der Himmel und das Licht kommen jetzt vom Client.
- **Himmel und Licht (Client):** Die Oberwelt (und die Arena-Dimension, sie nutzt dieselben Effekte) bekommt eigene `DimensionSpecialEffects`. In der Ewigen Nacht gibt es keine Sterne, keinen Mond, keine Sonne und keine Wolken, nur einen fast schwarzen, bläulich-violetten Himmel. Die Lightmap rechnet das Himmelslicht unabhängig von der echten Tageszeit mit der Mindest-Helligkeit `nachtHelligkeit` neu, Blocklicht bleibt voll. Nachtsicht, Darkness-Effekt und Gamma wirken danach wie gewohnt. Ohne Ewige Nacht verhält sich alles wie Vanilla.
- **Finsternis (Sturmphase):** Blocklicht wirkt um `finsternisLicht` Stufen schwächer (nur optisch, Fackelreichweite sinkt), etwas kürzere Sicht, mehr Schatten am Boden.
- **Debuff Schlaflos:** Steigt überall in der Oberwelt außerhalb von Kolonien. Schlafen geht nicht, der Spawnpunkt wird trotzdem gesetzt. Jede Heilung sinkt je Stufe um `schlaflosHeilung`. Auf dem Client wird die Sicht je Stufe um `schlaflosSicht` kürzer, die Schatten am Bildschirmrand wachsen.
- **Origin-Faktor `nachtsicht`:** Die 29 NeoOrigins mit Nachtsicht-Power (Liste im Konzept, Abschnitt 12) bekommen 0,5 auf Dunkel-Overlay und Sichtverlust durch Schlaflos. Eine schon vorhandene `origin_factors.json` wird beim Laden um die fehlenden Einträge ergänzt (neuer Schlüssel `_stand`), vorhandene Werte bleiben.
- **Tageslichtschaden:** Origins aus `tageslichtOrigins` bekommen am Tag unter freiem Himmel keinen `in_fire`/`on_fire`-Schaden, ihr Feuer wird jeden Tick gelöscht. In Feuer, Lava oder an einem brennenden Lagerfeuer gilt das nicht.
- **Eigener Spawner:** Je Spieler im Schnitt `spawnerProMinute` Monster aus der Spawnliste des Bioms, im Abstand `spawnerAbstandMin` bis `spawnerAbstandMax`, höchstens `spawnerMaxNahe` in 48 Blöcken, nie in Kolonien. An hellen Stellen (Blocklicht ab `spawnerLichtAb`) nur mit `spawnerLichtFaktor`. Diese Mobs brennen nicht in der echten Sonne.
- **Client sonst:** Ein kalter, pulsierender Lichtpunkt am Himmel zeigt zum Riss, die Schatten am Bildschirmrand weichen dorthin zurück. Dazu dunkle, kriechende Schatten am Boden, leises Flüstern hinter dem Spieler (mit Schlaflos häufiger), ferne Rufe und gedämpfte Umgebungsgeräusche. Mit Shader (Iris) gibt es stattdessen einen starken Dunkel-Filter, weil die Packs Mond und Sterne selbst zeichnen. Dazu gehören die Spieler-Einstellungen aus `shader-empfehlungen.md` (Sterne aus, Mond-Stil „Reimagined“). Versuch für den Spieltest: `nachtHimmelMitShader = true` lässt den Himmel auch mit Shader weg (Complementary zeichnet ihn im Vanilla-Himmelsdurchgang). Dunkler DH-Fernnebel, eigene F3-Zeile.
- **Boss Der Lichtschlinger:** Drei Phasen, Schule Eldritch (resistent gegen Eldritch, schwach gegen Heilig). Altarhalle mit vier Altären und Kernplatz.
  - Altäre: Sie brennen mit echtem Licht. Brennen alle, nimmt er ×`altarHellFaktor` (1,2) Schaden, sind alle dunkel, nur ×`altarDunkelFaktor` (0,4), dazwischen 0,2 je Altar. Unter 1 sinkt auch die Grenze, wie schnell sein Leben fallen darf (`stufeKampfMindestSek`), sonst spürten starke Gruppen nichts davon. Alle `altarFrassSek` peilt er einen an (Strahl als Warnung, `altarFrassWarnungTicks`) und frisst ihn. Mit einer Fackel oder Laterne im Inventar (Item-Tag `kataklysmen:licht`) entzündet ein Rechtsklick ihn neu, die Fackel bleibt. Wer kein Licht hat, bekommt zu Beginn jeder Phase eine Fackel. Hinweise über der Schnellleiste (`kataklysmen.altar.*`) sagen, wann er saugt, wie viele Treffer fehlen und wie viele Altäre brennen; über dunklen Altären steigen blaue Funken auf.
  - Gefressenes Licht (dritte Leiste, 0 bis 1): Jeder Altar zählt `altarLicht`, jede Fackel `fackelLicht`, ein neu entzündeter Altar gibt `altarLicht` zurück. Damit wächst er (`hungerWachstum`) und macht mehr Schaden (`hungerSchaden`, gilt auch für den Mindestschaden je Treffer). Der Kern leuchtet heller, Herzschlag, Flüstern und Schmatzen werden tiefer.
  - Phase 2: Die Fackeln der Spieler in der Halle gehen aus. Phase 3: Alle Altäre erlöschen, Geschosse auf Kernhöhe (40 bis 75 % der Höhe) machen ×`kernFaktor`.
  - Basisangriffe: Verschlingen (Sog zum Maul), Schattenhände als Bodenzonen, Dunkelheitspuls (Darkness), Lichtfraß (Fackeln und Laternen im Umkreis werden abgebaut, nur in der Halle und ohne Drop, Altäre darin erlöschen).
  - Die fünf Aufgaben: Verschlingen (Blocken, ungeblockt wird man zum Maul gerissen), Schattenhaut (Debuffen: Spektralpfeil, Iron's Heilig-Zauber), Dunkelheitspuls (Buffen: Nachtsicht-Trank, Milch oder `cleanse`), Kern liegt frei (Fernkampf), Schattenhände greifen zu (Nahkampf: nur Nahkampf an den Händen, sie halten ihr Ziel fest).
  - Koop-Angriffe: 2 Verschlingen (Blocken + Buffen), 3 Lichtraub (Buffen + Debuffen + Fernkampf, ein Altar erlischt), 4 Finsternis (Blocken + Buffen + Fernkampf + Nahkampf, alle Altäre erlöschen), 5 Der große Hunger (alle fünf, alles Licht der Arena, Kern am hellsten).
  - Misserfolg: Gruppenschaden und Schlaflos, nie ein sofortiger Tod.

Alle neuen Zahlen sind Platzhalter in `kataklysmen-common.toml` (Abschnitte `ewigeNacht` und `lichtschlinger`).

Noch offen:
- **Talisman der Ewigen Nacht:** Erledigt (Entscheidung 2026-12-14): Traumfänger im Curios-Slot `charm`, Schlaflos steigt ×`traumfaengerFaktor`, Rezept 4 Schattenstaub, 3 Faden, Feder.
- **Enderite:** Hat nur eine Schwäche in der Sonne (Schaden ×1,5), keinen Tageslichtschaden. Die Schwäche bleibt in der Ewigen Nacht bestehen, weil sie über die Power läuft und nicht über einen Schaden, den der Mod abfangen kann.
- **Auslegungen:** Schlaflos senkt jede Heilung, nicht nur die natürliche Regeneration. Der Spawner nimmt die Monster-Liste des Bioms und lässt die Licht-Regel der Monster weg. Die Fackel wird beim Entzünden nicht verbraucht. Frisst der Boss einen Altar, gibt es außer dem Neu-Entzünden keine Abwehr. Der Große Hunger folgt der Reihenfolge der Aufgaben-Tabelle. Unter freiem Himmel löscht der Mod am Tag auch Feuer, das nicht von der Sonne kommt (z. B. ein Feuerpfeil), für Origins aus der Liste und Event-Mobs.
- **Kern als Schwachpunkt:** Es zählen nur Geschosse auf Kernhöhe, Nahkampf nicht.
- **Im Spiel zu prüfen:** Himmel, Licht und Mindest-Helligkeit (mit Sodium, ohne und mit Shader, mit LambDynamicLights), Finsternis, Lichtpunkt am Himmel, Schatten am Rand und am Boden, Geräusche, DH-Nebel, Schlafen im Bett, Tageslichtschaden der echten NeoOrigins, Spawner im Gelände und um Kolonien, Lichtschlinger mit mehreren Spielern in der echten Arena, Modell und Animationen, Heilig- und Eldritch-Zauber mit Iron's Spellbooks.
- **Assets:** Modelle, Texturen, Leuchtmasken, Animationen und Partikel sind eigene Assets aus `gen/`. Sounds verweisen auf Vanilla (Flüstern = Seelensandtal, Rufe = Höhlengeräusche, Boss = Wärter-Herzschlag und -Geräusche).

## Assets

Alle Bilder, Modelle und Animationen entstehen aus den Skripten in `gen/` (Python mit Pillow und NumPy), feste Seeds, also bei jedem Lauf gleich. Nur die Sounds sind weiter Verweise auf Vanilla-Klänge. Eigene Klänge lassen sich hier nicht sinnvoll erzeugen.

- **Bosse:** Jedes Modell ist in `gen/boss_*.py` aus Knochen und Quadern gebaut (`gen/figur.py`), mit einer Textur je Phase. Was leuchtet, steht zusätzlich in `<textur>_glowmask.png` (`client/Leuchten.java`). Panzerplatten, offene Schwachpunkte und Teile, die es nur in einer Phase gibt, sind eigene Knochen, die der Client ein- und ausblendet (`client/BossModell.java`). Den Kopf dreht er selbst zum Ziel.
- **Bewuchs der Wucherung** (`client/Bewuchs.java`, `client/OverlayModel.java`): Statt einer Rankentextur über allem wird je Block aus 52 Texturen zusammengesetzt, was zum Untergrund passt. Erde und Gras bekommen Moos- und Kleedecken, Gras, Farn, Blumen, Wucherblüten und Sporenkapseln. Stein bekommt Flechten und Moospolster, Stämme Moos und Ranken an den Seiten, Laub Blüten und Hängeranken. Unterseiten bekommen Hängemoos. Nur Seiten, die an Luft mit Himmelslicht grenzen, wachsen zu. Die Blumen wechseln in Feldern von etwa 7 Blöcken (Blumenwiesen statt Konfetti). Die Pflanzen liegen in der Ebene `cutout` ohne Umgebungsverdeckung, damit sie in Vanilla nicht schwarz werden. Geprüft im Vanilla-Renderer, mit Sodium und Iris noch im Spiel zu prüfen (SPIELTEST).
- **Omen:** Bronze-Medaillon mit Kern in der Event-Farbe und Zeichen (Schneeflocke, Sonne, Blitz, Knospe, Finsternis). Auslegung, das Konzept beschreibt das Aussehen der Omen nicht.
- **Prüfen ohne Spiel:** `python gen/boss_<name>.py <ordner>` schreibt Ansichten und Filmstreifen aller Animationen dorthin. Sie rechnen wie GeckoLib, was man dort sieht, sieht man auch im Spiel.
- **Prüfen im Spiel ohne Fenster:** `gen/bossfilm.py` für Filme, `gen/sicht_arenen.py` für Bilder der Arenen.
