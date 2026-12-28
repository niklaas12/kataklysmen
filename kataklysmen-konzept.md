# Kataklysmen – Konzept und Umsetzungsvorgaben (Stand 2026-12-25)

Mod für seltene Weltkatastrophen, die Endgame-Spieler außerhalb der Nachhall-Mechanik fordern. Alle Inhalte dieses Dokuments sind entschieden. Offen sind nur die Tests in Abschnitt 12 und die Werte, die beim Testen abgestimmt werden (Abschnitt 11, Spalte „Startwert“, sowie Boss-Werte und Zeitfenster der Aufgaben).

**Hinweise für die Umsetzung**
- Maßstab ist der installierte Stand der Instanz. Widerspricht eine Angabe hier den installierten Mods oder Configs, gilt die Instanz, und das Konzept wird angepasst.
- Werte, die hier als „Startwert“ stehen, sind Platzhalter und gehören in die Config, nicht in den Code.
- Gibt es zu einem Detail keine Vorgabe (Boss-Werte, Modelle, Texturen, Sounds, Strukturvorlagen), werden Platzhalter angelegt und nichts erfunden. Die Assets entstehen separat.
  - *Umsetzung (Entscheidung 2026-12-14):* Die Assets entstehen jetzt im Mod-Ordner (`gen/`): Boss-Modelle mit Texturen, Leuchtmasken und Animationen nach den Beschreibungen in Abschnitt 17, Item- und Effekt-Texturen, Partikel, Himmels- und Horizontbilder, Asche-Overlay und der Bewuchs der Wucherung. Sounds bleiben Verweise auf Vanilla-Klänge. Das Aussehen der Omen beschreibt das Konzept nicht. Ausgelegt ist ein Bronze-Medaillon mit Kern in der Event-Farbe und einem Zeichen (Schneeflocke, Sonne, Blitz, Knospe, Finsternis).
- Vor dem Einbau einer Fremd-API zuerst deren Klassen und Methoden in der Jar prüfen (Liste in Abschnitt 12). Ist die Methode nicht vorhanden oder nicht abbrechbar, gilt die genannte Ausweichlösung.
- **Stil (Entscheidung 2026-12-24):** Vorbild für Aussehen und Bewegung der Wesen ist „Wesen der Fremde“ (flächig, wenige Töne, kein Pixelrauschen, klare Schnauzen, Augen und Pfoten). Rifts & Relics weicht zu weit vom Minecraft-Stil ab und ist nie Vorbild für das Aussehen, nur der Ablauf seiner Bosskämpfe diente als Anregung. Der Plan bis zur fertigen Version steht in `PLAN.md`.
- Jeder Meilenstein in Abschnitt 14 hat Abnahmekriterien und wird einzeln abgeschlossen.

## 1. Überblick

| Punkt | Vorgabe |
|---|---|
| Plattform | NeoForge 1.21.1, Mod-ID `kataklysmen` |
| Abhängigkeiten (hart) | Ecliptic Seasons (installiert: 0.15.6.0.1), GeckoLib (4.9.6), Curios (9.6.1) |
| Abhängigkeiten (weich, Funktion entfällt ohne den Mod) | MineColonies, Iron's Spellbooks, NeoOrigins, Distant Horizons, Iris |
| Aufteilung | Server: Zustand, Timer, Debuffs, Entities, Boss-KI, Arena. Client: alle Visuals und Sounds, gesteuert über Netzwerk-Payloads vom Server |
| Eigenes Repo | Der Code liegt nicht in Test2 (Test2 ist das Modpack) |

**Ablauf jedes Kataklysmus:** Vorzeichen → Ausbruch → Ausbreitung → Raidboss → Nachwirkung

**Die fünf Events**

| Jahreszeit | Kataklysmus | Boss | Arena-Thema |
|---|---|---|---|
| Winter | Ewiger Winter | Das Winterherz | Gletscherfestung |
| Sommer | Aschesommer | Der Glutfürst | Vulkankrater |
| Herbst | Sturmfront | Das Sturmauge | Wolkenwand |
| Frühling | Wucherung | Der Urwuchs | Pflanzenarena mit Wurzelnetz |
| keine (Sonderevent) | Ewige Nacht | Der Lichtschlinger | Altäre und Lichtquellen |

## 2. Ablauf, Zustand und Timer

### Grundregeln
| Thema | Regel |
|---|---|
| Gleichzeitigkeit | Höchstens 1 Kataklysmus gleichzeitig. Als belegt gilt auch ein vorgemerktes Omen. |
| Reichweite | Ganze Oberwelt. Verarbeitet wird nur in der Nähe von Spielern. |
| Seltenheit | Massiv selten, nicht in jeder Jahreszeit. Nach jedem Event wird eine Zufallszeit von **2–4 Wochen** gezogen. |
| Zeitbasis | Alle Timer (Zufallszeit, Eventlaufzeit, Fallback) zählen nur Zeit, in der mindestens ein Spieler online ist. Ohne Spieler pausiert alles. |
| Auswahl | Zu Beginn des Vorzeichen-Fensters (siehe Zustände) entscheidet ein Wurf: **20 %** Ewige Nacht, sonst das Event der aktuellen Jahreszeit. |
| Höchstdauer | Ein Event bleibt **höchstens 1 Woche Online-Zeit** (Zeitbasis wie oben), auch die Jahreszeit bleibt so lange stehen. Danach geht es normal weiter: Ohne Boss-Sieg greift der Fallback, die Effekte klingen ohne Belohnung ab. |
| Kalender | Die Jahreszeit wird höchstens 1 Woche festgehalten, also so lange wie das Event. Die Ewige Nacht hält den Kalender nicht fest, die Jahreszeit läuft dort normal weiter. |
| Start | Der saisongebundene Kataklysmus startet unbemerkt: Die Jahreszeit endet einfach nicht. Die Vorzeichen liegen im letzten Term der Jahreszeit. |
| Keine großflächigen Änderungen | **Der Mod verändert die Oberwelt nicht großflächig:** kein Umbau von Biomen, kein flächiges Setzen, Ersetzen oder Entfernen von Blöcken. Gefährliche Elemente sind nicht gespeicherte Entities oder Effektzonen, Optik sind Texturvarianten, Partikel und Filter (alles clientseitig). Vereinzelte Nebeneffekte von Vanilla und Pack-Mods sind in Ordnung. Gebaut wird nur in der Arena-Dimension. |
| Feuer und Blitze | Event-Feuer erzeugt keine Feuerblöcke (Feuer breitet sich aus): Spieler und Mobs werden direkt angezündet, Feuer in der Welt ist nur Partikel. Event-Blitze sind `visualOnly` (Schaden berechnet der Mod, kein Feuer, keine Mob-Verwandlung). Dass sie dabei Kupfer entrosten und Blitzableiter schalten, ist in Ordnung. |
| Schnee | Schnee-Lagen, die Snow! Real Magic bei Schneesturm aufschichtet, gelten als normale Winter-Mechanik des Packs und sind erlaubt. |

### Zustände (Server, gespeichert in `SavedData`)
| Zustand | Bedeutung | Übergang |
|---|---|---|
| `COOLDOWN` | Zufallszeit läuft (2–4 Wochen Online-Zeit). | Ablauf → `ARMED` |
| `ARMED` | Event ist scharf und wartet auf das Ende der aktuellen Jahreszeit. | Beginn des Vorzeichen-Fensters (letzter Term): Wurf 20 %/80 % → `WARNING` |
| `WARNING` | Vorzeichen (subtile Effekte). | Ende des Fensters → `ACTIVE` |
| `ACTIVE` | Ausbruch bis Ende: Debuffs, Wetter, Hinweise, Riss, Kalender festgehalten. Ausbreitung = Hinweisstärke wächst mit der Laufzeit. Raidboss = Kampf in der Arena, jederzeit startbar. | Boss-Sieg oder Höchstdauer → `FADING` |
| `FADING` | Nachwirkung: Effekte klingen über einige Minuten ab, Kalender wird freigegeben, Arena-Slot wird aufgegeben. | Ende → `COOLDOWN` (neue Zufallszeit) |

Zusätzlich im `SavedData`: vorgemerktes Omen (Event-Typ oder leer), Eventtyp, Laufzeit, Position des Risses, Arena-Slotzähler, Kalender-Haltewert, Wetter-Übernahme (ja/nein), laufende Pulsphase mit Restdauer.

Ablaufdetails:
- **Ewige Nacht:** Beim Wurf auf 20 % läuft derselbe Weg (`WARNING`, `ACTIVE`), nur ohne Kalender-Festhalten.
- **Omen:** Siehe Abschnitt 3. Ein Omen setzt den Event-Typ fest und ersetzt den Wurf.
- **Serverneustart und Absturz:** Der Zustand wird aus `SavedData` wiederhergestellt, Timer laufen weiter, Wetter und Kalender-Festhalten werden neu gesetzt (Abschnitte 4 und 8), die Arena-Dimension wird gelöscht (Abschnitt 6).
- **Admin-Befehle** (OP): `/kataklysmen status`, `/kataklysmen start <event>`, `/kataklysmen stop`, `/kataklysmen omen <event>`, `/kataklysmen phase <zustand>`. Nötig zum Testen, ohne Wochen zu warten.
  - *Umsetzung (2026-12-14):* Startet ein Jahreszeiten-Event per Befehl außerhalb seiner Jahreszeit, springt der Kalender beim Ausbruch vorwärts in den letzten Term der nächsten passenden Jahreszeit und wird dort gehalten. Vorher hielt es die gerade laufende fremde Jahreszeit fest, zum Beispiel einen Ewigen Winter im Frühling.
  - *Umsetzung (2026-12-24):* Weitere Befehle zum Testen: `/kataklysmen puls sturm|ruhe|plan` (Pulsphase für 10 Minuten festhalten), `arena` (ohne Weg zum Bruch in die Arena), `boss <prozent>` (Leben setzen, 0 = besiegt) und `bericht` (letzter Kampf).
- *Umsetzung (2026-12-24):* Die Jahreszeit wird schon ab den Vorzeichen festgehalten, nicht erst ab dem Ausbruch. Der Ausbruch folgt, wenn das Fenster vorbei ist **und** die Vorzeichen mindestens `vorzeichenMinStunden` (2 Online-Stunden) gedauert haben. So fällt er nicht aus, wenn die Gruppe durch die Nächte schläft oder das Omen erst am letzten Tag benutzt wird.

## 3. Omen-Items

- Ein Omen pro Event: Winter-Omen, Sommer-Omen, Herbst-Omen, Frühlings-Omen und ein Nacht-Omen.
- **Beschaffung:** Seltener Drop von Bossmonstern (Apotheosis-Bosse, Bosse aus Iron's Spellbooks), selten in höherwertigen Loottruhen (Global Loot Modifier, funktioniert mit Lootr und den YUNG-Strukturen).
  - *Umsetzung:* Die Truhen kommen über den Global Loot Modifier `kataklysmen:omen_truhe` auf die Loottabellen aus `omen.truhen`, mit Chance `omen.truhenChance`. Die Liste ist ein Platzhalter mit den Schatz-Truhen aus Vanilla und YUNG. Lootr füllt aus derselben Tabelle und würfelt dabei pro Spieler. Bossmonster sind der Entity-Tag `kataklysmen:omen_bosse` (Dead King, Tyros) und Apotheosis-Bosse. Sie droppen mit Chance `omen.bossChance`, nur wenn ein Spieler tötet. Welches Omen fällt, ist gleich verteilt: Gewichte legt das Konzept nicht fest. Wither und Enderdrache zählen nicht, das Konzept nennt sie nicht. Sie lassen sich über den Tag ergänzen.
- Ein Omen wird beim Benutzen **sofort verbraucht**.
- **Passende Jahreszeit:** Das Event wird sofort scharf (`ARMED`, ohne Zufallszeit und ohne Wurf). Vorzeichen und Ausbruch folgen am Ende der laufenden Jahreszeit.
- **Andere Jahreszeit:** Es passiert zunächst nichts, das Event wird **vorgemerkt**. Mit Beginn der passenden Jahreszeit wird es scharf, sonst wie oben.
- **Nacht-Omen:** Das Event wird sofort scharf und startet mit dem nächsten Vorzeichen-Fenster ohne Wurf.
- **Bereits vorgemerkt oder aktiv:** Anzeige des Textes **„Ein Unheil steht bereits am Horizont.“** Das Omen wird nicht verbraucht.

## 4. Anbindung Ecliptic Seasons

### Kalender
- **Stand im Pack:** `LastingDaysOfEachTerm = 24` in `config/eclipticseasons-common.toml`, 6 Terme je Jahreszeit. Eine Jahreszeit dauert damit 48 Stunden Server-Laufzeit (Schlafen verkürzt das), der letzte Term 8 Stunden. Der Mod liest die Länge zur Laufzeit.
- Die Jahreszeit-Länge wird **nur über die Config** eingestellt. Es gibt kein Skript, das den Kalender an die echte Uhrzeit koppelt.
- **Kalender festhalten:** Haltewert ist der letzte Tag der Jahreszeit (`SolarDataManager.getSolarTermsDay`). Sobald der Tag den Haltewert erreicht, setzt der Mod ihn **um 1 zurück** (`setSolarTermsDay`, danach `sendAndUpdate`, sonst erfahren die Clients nichts). Der nächste Tageswechsel führt so nur wieder auf den Haltewert: Es gibt keinen Term-Wechsel und damit keine Chat-Meldung, die den unbemerkten Start verraten würde. Ein Mixin ist dafür nicht nötig.
- **Nach Neustart oder Absturz:** Haltewert aus `SavedData` lesen. Steht der Kalender außerhalb des gehaltenen Terms, wird er zurückgesetzt.
- **Schutzschicht:** Die Methoden sind öffentlich, aber nicht Teil der offiziellen API. Beim Serverstart wird geprüft, ob sie existieren. Fehlen sie, wird das Festhalten abgeschaltet statt abzustürzen, mit Log-Warnung und Meldung an Admins. Das Event läuft dann ohne Festhalten weiter.
- **Freigabe:** Mit Boss-Sieg oder Fallback hört das Zurücksetzen auf. Die Jahreszeit läuft normal zu Ende, der nächste Term folgt.
- *Umsetzung (2026-12-24):* Verstellt etwas anderes den Kalender während des Festhaltens, setzt der Mod ihn weiter zurück und meldet es ab dem dritten Mal an Admins. Das alte Skript `fantasy_season_clock.js` (Jahreszeit nach der echten Uhr) würde genau das tun und darf auf dem Server nicht mehr liegen.
- **Version festhalten**, nach jedem Update des Mods testen.

### API
- **Offiziell:** `EclipticSeasonsApi` mit `getSeason(level)`, `getSolarTerm(level)`, `getSolarDays(level)` und `getLastingDaysOfEachTerm(level)`. `SolarTermChangeEvent` ist **nicht abbrechbar**.
- **Admin-Befehle zum Testen:** `/ecliptic solar set <Tag>`, `/ecliptic solar setTerm <Term>` (z. B. `beginning_of_winter`), `/ecliptic solar getTerm`. `/eclipticseasons` ist ein Alias.
- Ecliptic Seasons steuert selbst Wetter (**je Biom**), Schnee-Optik, Biomfarben und Wachstum je Jahreszeit. Event-Effekte in diesen Bereichen müssen dagegen arbeiten können (Wetter: Abschnitt 8).

## 5. Spieler-Debuffs

### Framework
- Jeder Debuff ist ein Wert pro Spieler (NeoForge Data Attachment, Stufen 0–4 als Startwert), der mit einer Anstiegsrate wächst und abbaut, wenn die Bedingung wegfällt.
- Zustände, die Spieler oder Zauber aufheben können sollen (z. B. eingefroren, festgehalten), sind zusätzlich **MobEffects**. `cleanse` wirkt nur auf MobEffects, nicht auf Data Attachments.
- Anzeige über ein HUD-Overlay mit Stufen. **Kein Tod durch den Debuff allein:** Debuff-Schaden stoppt bei einem Rest-Lebenswert (Startwert 2 HP).
- Jeder Kataklysmus trifft eine andere Stärke der Spieler, keine Ausrüstung hilft gegen alle.
- Jedes Event hat ein eigenes Material und ein Amulett oder einen Talisman in einem **Curios-Slot**, der teilweise schützt.
  - *Umsetzung (festgelegt 2026-12-13):* Die Materialien sind Sturmglas (Sturmfront), Frostkristall (Ewiger Winter), Glutasche (Aschesommer), Wuchersporen (Wucherung) und Schattenstaub (Ewige Nacht). Die Namen sind eine Auslegung.
  - Bezug über Mob-Drops: Ein Monster, das ein Spieler im laufenden Event (Ausbruch, nicht in den Vorzeichen) in der Oberwelt tötet, droppt mit `material.mobChance` (0,05) das Material des Events. Monster aus Spawner-Blöcken droppen nichts (`material.spawnerMobs`, gegen Mob-Farmen). Nach dem Sieg über den Boss bekommt jeder Teilnehmer `material.bossAnzahl` (8) direkt ins Inventar.
  - Die Gegenmittel entstehen per Rezept aus den Materialien (Auslegung der Rezepte): Sturm-Amulett = Faden, Blitzableiter, 3 Sturmglas. Wärmestein = Magmablock, 4 Frostkristalle. Pollenmaske = 2 Leder, Wolle, 3 Wuchersporen. Räucherwerk (2 Stück) = Wuchersporen, Kohle oder Holzkohle, Stock. Kühlstein = Packeis, 4 Glutasche. Traumfänger = 4 Schattenstaub, 3 Faden, Feder.
  - *Umsetzung (2026-12-24):* Der Traumfänger heißt im Spiel jetzt **Schattenfänger**, weil es im Pack schon einen Traumfänger in „Wesen der Fremde“ und einen als Deko gibt (Id unverändert `traumfaenger`). Wärmestein, Kühlstein und Schattenfänger wirken im Talisman-Slot, in der Nebenhand und in der Schnellleiste: Es gibt nur einen Talisman-Slot, und die Stücke aus „Wesen der Fremde“ und Nachhall wollen ihn auch.
- **Kolonie-Gebiet:** Debuffs steigen dort nicht. In Gebäuden mit Wärme- oder Lichtquelle bauen sie ab.
- **Nether und End:** Debuffs bauen dort langsam ab. Das Event läuft weiter, wer flieht, verpasst den Boss.
- **Iron's Spellbooks:** Zauber-Debuffs nutzen dessen Attribute (`cast_time_reduction`, `casting_movespeed`, `mana_regen`, `*_spell_power`). Bosse machen Schaden über eine passende Schule (Abschnitt 16.4), Iron's-Resistenzen helfen dadurch teilweise.
- **Kein Durst:** Im Pack ist kein Durst-Mod. Ersatz ist der Hitzschlag (Aschesommer).

### Item-Tags (Datapack, pflegbar)
| Tag | Zweck | Startinhalt |
|---|---|---|
| `kataklysmen:metallruestung` | Aufgeladen, Magnetpuls | Eisen, Gold, Netherit, Kettenrüstung (Kupferrüstung gibt es im Pack nicht) |
| `kataklysmen:schwere_ruestung` | Hitzschlag | Eisen, Diamant, Netherit |
| `kataklysmen:kuehlend` | Getränke senken den Hitzschlag um eine Stufe | Wasserflasche, Tees aus Herbal Brews |
| `kataklysmen:alkohol` | Alkohol verschlechtert den Hitzschlag | Getränke aus Brewery und Vinery |
| `kataklysmen:warme_mahlzeit` | Gegenmittel Unterkühlung | Suppen und Eintöpfe aus Farmer's Delight mit Effekt Wohlbehagen |
| `kataklysmen:fellkleidung`, `…_mittel`, `…_leicht` | Schutz vor der Unterkühlung je Teil 0,25 / 0,2 / 0,1 (2026-12-24) | Pelz aus Meadow und Firnpelz / Bärenfell / Leder und Moosfell |
| `kataklysmen:sonnenhut` | Hitzschlag steigt langsamer, `sonnenhutFaktor` (2026-12-24) | Strohhut, Strandhut, Hitzeschutz-Helme aus Ecliptic Seasons |
| Effekte `kataklysmen:waermt`, `kuehlt`, `frostbiss` | Tränke und kalte Bisse anderer Mods zählen mit (2026-12-24) | Wohlbehagen und Kälteschutz / Hitzeschutz / Unterkühlung der Fremde und „Chilled“ aus Iron's |

### Origins (NeoOrigins)
Die Faktoren stehen in einer Config-Datei `origin_factors.json` (Origin-ID → Faktor je Debuff). Die Origin wird über `NeoOriginsAPI` gelesen. Unbekannte oder neue Origins bekommen Faktor 1. Ein Faktor wirkt auf die **Anstiegsrate** des Debuffs.

```json
{ "neoorigins:frostborn": { "unterkuehlung": { "max_stufe": 2 }, "hitzschlag": 1.5 },
  "neoorigins:merling":   { "unterkuehlung": 0.5 } }
```

| Gruppe | Origins | Wirkung |
|---|---|---|
| Kälte resistent | Merling, Avian, Enderian, Abyssal, Siren, Sculkborn, Enderite, Kraken, Warden, Windwalker, Sea Dragon | Unterkühlung ×0,5 |
| Kälte immun | Frostborn | Unterkühlung höchstens Stufe „Kalt“ (Stufe 2) |
| Kälte schwach | Blazeling, Strider, Piglin, Cinderborn, Fire Mage | Unterkühlung ×1,5 |
| Hitze resistent / feuerimmun | Blazeling, Draconic, Strider, Cinderborn, Fire Mage, Piglin, Cave Dragon | Hitzschlag ×0,5, nie 0 |
| Hitze schwach | Frostborn, Sea Dragon | Hitzschlag ×1,5 |
| Fliegen per Power | Elytrian, Phantom, Draconic, Hiveling | Böen der Sturmfront gelten für jeden fliegenden Spieler |
| Windwesen | Breeze, Air Mage, Windwalker | Böen ×0,5 |
| Kein Hunger | Automaton | Hunger-Anteile der Debuffs durch Verlangsamung ersetzt, zählt wegen `iron_frame` als Metall für Aufgeladen |
| Starker Hunger | Feline, Draconic, Tiny, Hiveling, Gorgon, Wraith, Fire Mage | Hunger-Anteil der Debuffs gedeckelt |
| Nachtsicht | alle Origins mit `night_vision`, `darkvision` oder `night_optics` (29 in NeoOrigins 2.2.44, Liste in Abschnitt 12) | Dunkel-Overlay und Sichtverlust durch Schlaflos ×0,5 |
| Schlaflos | Phantom (`no_sleep`) | Schlaflos ×0,5 |
| Pflanzen/Sporen | Sporeling, Sylvan, Verdant, Forest Dragon | Pollen ×0,25 |
| Regenschaden | Enderian, Blazeling, Voidwalker, Enderite, Feline, Draconic, Strider, Cinderborn, Vampire, Fire Mage | Sturm-Amulett blockt Regenschaden (NeoOrigins: Typ `drown`) |
| Tageslichtschaden | Revenant, Umbral, Sporeling, Sculkborn, Necromancer, Kraken, Warden, Vampire, Wraith, Skeleton, Caveborn, Phantom, Darkness Mage (Enderite: Schwäche) | Kein Tageslichtschaden während der Ewigen Nacht |

- **Tageslichtschaden unterdrücken** (Ewige Nacht): siehe Abschnitt 9.
- *Umsetzung (M6):* Der Faktor `nachtsicht` (0,5) steht als Vorgabe in `origin_factors.json` und kommt per Netzwerk zum Client. Die Datei trägt jetzt einen Stand (`_stand`). Eine ältere Datei wird beim Laden um fehlende Einträge ergänzt (`nachtsicht` und die `boeen`-Einträge aus M2), vorhandene Werte bleiben.
- Die `coldsweat_*`-Powers von NeoOrigins verlangen den Mod Cold Sweat, der nicht installiert ist. Sie wirken nicht und dienen nur als Vorlage für die Einteilung.
- Die 22 Klassen haben keine relevanten Powers. Optional: Bei der Koch-Klasse wirken warme Mahlzeiten länger.

## 6. Arena-Dimension und Riss

### Dimension
- Eigene Dimension `kataklysmen:riss`, fest über Datapack angelegt: leer, ohne Wetter, ohne natürliche Spawns, feste Tageszeit, für Ecliptic Seasons ausgenommen.
- Es gibt keine Arena in der Oberwelt und keine dauerhafte Struktur.
- *Umsetzung (2026-12-24):* Die Dimension beginnt bei Höhe 0 statt −64. Darunter hielt DH die leere Welt für ein Meer und zeichnete unter den Wolkeninseln eine blaue Fläche.

### Eingang in der Oberwelt
- Beim Ausbruch würfelt der Server die Position. Ist dann niemand online, geschieht das, sobald der erste Spieler da ist.
  - Zufallspunkt höchstens `rissAbstandMax` um einen zufällig gewählten Spieler in der Oberwelt (ist keiner dort, um den Welt-Spawn),
  - mindestens `rissAbstandZuKolonie` von **jeder** Kolonie entfernt (gemessen vom Kolonie-Gebiet). Gibt es keine Kolonie, entfällt diese Bedingung. Ohne Chunk-Laden lässt sich das Gebiet nicht abfragen, daher gilt: Abstand zum Kolonie-Zentrum mindestens `rissAbstandZuKolonie` + `kolonieReichweite` (320 Blöcke = `maxColonySize` 20 Chunks in `minecolonies-server.toml`),
  - kein Ozean und kein Fluss (Biom-Abfrage ohne Chunk-Generierung).
- Die Höhe wird beim Laden des Chunks bestimmt.
- Der Eingang ist ein **Riss**: Entity `kataklysmen:riss_eingang`, die **nicht gespeichert** wird. Die Position steht in `SavedData`, die Entity wird beim Laden des Chunks neu erzeugt. Es entstehen keine Blöcke.
- Rechtsklick am Riss teleportiert in die Arena. Die Rückkehrposition jedes Spielers wird gespeichert.
- *Umsetzung (2026-12-24):* Im Spiel heißt der Riss **Bruch**, damit ihn niemand mit den Rissen anderer Mods verwechselt. Id und Bezeichnungen in diesem Dokument bleiben.

### Arena
- Die Arena wird aus einer Strukturvorlage (`.nbt`, eine je Boss) an einem **neuen Slot** gebaut: Slot n bei x = n × 20 000, der Zähler steht in `SavedData`. Alte Slots tauchen dadurch nie als LOD auf.
  - *Umsetzung (2026-12-24, zweite Fassung):* Die fünf Vorlagen entstehen aus Skripten (`gen/arenen.py`), jede mit Kulisse 93 bis 103 Blöcke breit. Keine Arena ist rund, jede hat fünf bis sieben begehbare Höhen mit mehreren Wegen dazwischen (Treppen, Rampen, Stege und Aufwinde, die eine Ebene höher werfen). Säulen, Mauern und Möbel stehen im Kampfraum und geben Deckung. Hinter dem Boss steht ein großes Ziel für den Blick.
  - *Umsetzung (2026-12-25):* Alle fünf Arenen vergrößert, jetzt mit Kulisse 117 bis 133 Blöcke breit, die Kampffläche ist etwa doppelt so groß. Jede hat neue Teile, vier haben eine Ebene mehr oder eine höhere. Aufbau und Höhen: `LIESMICH.md`, Abschnitt „Arenen“.
  - In jeder Arena verändert sich beim Phasenwechsel ein Teil: Etwas bricht ein, birst oder geht aus. Lava entzündet in der Arena nichts.
  - Eine unsichtbare Wand hält alle in der Arena, nur die Sturmarena ist offen.
  - Orte für Boss, Teile und Aufwinde, einstürzende Teile und Bodenzonen stehen im **Arena-Plan** (`data/kataklysmen/arena_plan/<boss>.json`), den das Skript zusammen mit der Vorlage schreibt. Marker-Blöcke in der Vorlage, wie sie die Notizen zu M2 bis M6 beschreiben, gibt es nicht mehr.
- Der Boss erwacht **60 Sekunden nach dem ersten Spieler** oder früher per Gong in der Arena.
- Der Boss skaliert mit der Zahl der Spieler, die am Kampf teilgenommen haben, siehe Abschnitt 16.
- **Regeln:**
  - Abbauen und Bauen sind verboten, außer einer Whitelist je Boss (Abschnitt 17: Eis und Wasser beim Glutfürst, Blitzableiter beim Sturmauge, Lichtquellen beim Lichtschlinger).
  - Waystones und Betten sind nicht platzierbar. Wer die Arena per Waystone oder Teleport verlässt, gilt als Spieler, der die Arena verlassen hat.
  - Kein Nachhall-Stalker greift in dieser Dimension an.
- **Tod in der Arena:** Das Inventar fällt nicht in der Arena. Gegenstände werden gesichert und beim Respawn zurückgegeben (Haltbarkeitsabzug als Config-Option, Standard aus). Mit Corpse und Corpse-Curios-Compat testen (auch Curios-Slots und Rucksäcke), weil sie am selben Todesvorgang ansetzen.
- **Kampf ohne Sieg:** Sind alle Spieler tot oder draußen, wird der Kampf zurückgesetzt, der Slot verworfen und die Teilnehmerliste (Abschnitt 16.1) geleert. Der Riss bleibt bis zum Event-Ende bestehen, ein neuer Versuch baut einen neuen Slot.

### Ende und Aufräumen
- **Ende** (Sieg, Fallback): Alle Spieler zurück an ihre Rückkehrposition, Riss weg, Slot „tot“. Wer ausgeloggt in einem toten Slot liegt, wird beim Einloggen an seine Rückkehrposition gesetzt.
  - *Umsetzung (2026-12-24):* Nach dem Sieg bleibt die Arena noch `arenaNachlaufSekunden` (120) offen. In dieser Zeit nehmen Spieler keinen Schaden, wer hinunterfällt, wird zurückgeholt. Dunkelheit, Eingefroren und Festgehalten enden mit dem Sieg. Ist der Boss zerfallen, öffnet sich am Eintrittspunkt ein Bruch nach draußen. Jeder Teilnehmer bekommt seine eigene Beute und Erfahrung, auch wer beim Sieg tot oder offline war (Auszahlung beim nächsten Einloggen).
- **Beim Serverstart, bevor die Welten laden:** Den Ordner der Riss-Dimension löschen (Regionen, Entities, POI). Die DH-Serverdaten liegen im selben Ordner (`data/DistantHorizons.sqlite`) und verschwinden mit. Das deckt Absturz und Abbruch ab.
- **Nicht auffindbar:** Die Arena ist keine Structure im Worldgen-Register, sie erscheint nicht in `/locate` und Struktur-Tags. Das gilt damit auch für den installierten Explorer's Compass (Strukturen) und Nature's Compass (Biome).
- **Karte:** Kein JourneyMap-Waypoint. Die Riss-Dimension wird in der JourneyMap-Serverkonfiguration vom Kartieren ausgenommen. Die Arena ist nur über Hinweise (Abschnitt 7) findbar.

## 7. Hinweise auf den Riss

Jedes Event verrät die **Richtung** zum Riss durch seine eigenen Effekte, nie eine Entfernung. Alle Hinweise sind rein visuell oder akustisch.

**Regeln für alle Events**
- Nur Richtung, keine Koordinaten, keine Entfernung, keine Karte. Die Stärke des Hinweises nimmt in der Nähe zu.
- **Hinweise werden häufiger und deutlicher, je länger das Event läuft:** linear von 20 % beim Ausbruch bis 100 % nach der Höchstdauer (Startwert und Kurve in der Config). Gezählt wird die Eventlaufzeit.
- Die Richtung wird **leicht verrauscht**, weil sich aus zwei Peilungen sonst die Position genau bestimmen ließe. Das Rauschen ist für alle Spieler gleich (fester Wert pro Event), sonst entsteht Streit über die Position.
- Der Hinweis hängt nur an der Position des Risses, nicht an der Stalking-Stufe von Nachhall.
- Er muss auch ohne Shader und mit abgeschwächten Spieleroptionen lesbar bleiben.

| Event | Hinweis |
|---|---|
| Ewiger Winter | Wind und Schneeflocken kommen aus der Richtung des Risses, der Wind ist von dort hörbar. Je näher, desto gleichmäßiger und stärker. |
| Aschesommer | Unter den Fata Morganas sind **Hinweis-Spiegelungen**, die nur in dieser Richtung erscheinen. Natürliche Spiegelungen (See, Oase) erscheinen in zufälliger Richtung. Die Tumbleweeds rollen von dort. Nahe am Riss zeigt die Spiegelung den Riss selbst, verschwommen (vorgefertigte Textur). Der Anteil der Hinweis-Spiegelungen steigt mit der Laufzeit. |
| Sturmfront | Dichtere, dunklere Wolken und häufigere Blitze in dieser Richtung, Nebel und Wind kommen von dort (seit 0.5.2). |
| Wucherung | Alle Sporen strömen vom Riss weg (seit 0.5.2). Leuchtpartikel über Pflanzen sind in dieser Richtung dichter. Nahe am Riss ist eine große Blüte am Horizont sichtbar. |
| Ewige Nacht | In dieser Richtung ist der einzige Lichtpunkt am Himmel, ein kaltes, pulsierendes Leuchten. Die Schatten am Bildschirmrand weichen dorthin zurück. |

## 8. MineColonies

- Kolonisten erleiden nie dauerhaften Schaden. Nur MineColonies-Gebiete sind geschützt, im Pack gibt es keinen Claim-Mod.
- Das Kolonie-Gebiet wird über die MineColonies-API abgefragt (Kolonie-Grenzen). Alle Event-Regeln „nicht in Kolonien“ gelten für das Gebiet **plus 16 Blöcke Puffer**.
- **Schutzraum:** Im Gebiet plus Puffer gibt es keinen Event-Spawner, keine Event-Blitze und keine Ranken-Entities. Debuffs steigen dort nicht.
- **Wetter als Hebel:** Kolonisten gehen bei Regen nach Hause. MineColonies prüft dafür das globale `Level.isRaining()`. Die Option `workersalwaysworkinrain` steht auf `false` und muss so bleiben.

| Event | Sturmphase | Ruhephase |
|---|---|---|
| Ewiger Winter | Regen oder Gewitter (in kalten Biomen Schneefall bzw. Schneesturm) | klar |
| Sturmfront | Gewitter, Blitze nur vom Mod | Regen ohne Blitze, dann klar |
| Aschesommer | kein Wetter | kein Wetter |
| Wucherung | kein Wetter | kein Wetter |
| Ewige Nacht | kein Wetter | kein Wetter |

- **Kein unsichtbarer Regen:** Server-Regen auf dem Client auszublenden geht nicht, weil Origins mit Wasserschwäche (z. B. Enderian: `damage_in_water` mit `include_rain: true`) durch Regen verletzt würden, den niemand sieht. Daher haben Aschesommer, Wucherung und Ewige Nacht kein Wetter, die Kolonisten arbeiten dort normal.
- **Pulsplan** (1 Ingame-Tag = 20 Minuten): Der Hauptsturm liegt nachts, dann schlafen die Kolonisten ohnehin. Tagsüber höchstens ein kurzer Sturm (4–6 Minuten real), zufällig gelegt, nie zweimal am Tag. Mindestens 8 Minuten am Stück Ruhe am Tag.
  - **Rechnung (M1):** Die drei Vorgaben passen nur knapp zusammen. Mit Nachtsturm von Tick 13 000 bis 23 000 bleiben 11,7 Minuten Tag, dann ist neben 8 Minuten Ruhe kein 4-Minuten-Sturm möglich. Startwerte daher: Nachtsturm 13 500 bis 22 500 (`pulsNachtStart`, `pulsNachtEnde`), Tagesfenster 12,5 Minuten. Die Ruhe-Vorgabe hat Vorrang: Ein Tagessturm dauert damit 4 bis 4,5 Minuten und liegt am Rand des Tages. Passt kein Sturm, gibt es an dem Tag keinen. Die Chance auf einen Tagessturm ist `pulsTagChance` (Platzhalter 0,5).
- **Landwirtschaft** (über `CropGrowEvent.Pre`, Handler mit niedrigster Priorität, damit er das Ergebnis von Ecliptic Seasons im Kolonie-Gebiet überschreibt). `GROW` erzwingt Wachstum ohne Vanilla-Zufall und ist daher nicht als Faktor geeignet:
  - Ewiger Winter: Kolonie-Felder wachsen mit **50 %** des normalen Wachstums (je Tick gewürfelt: `DEFAULT` oder `DO_NOT_GROW`), Felder außerhalb von Kolonien gar nicht (`DO_NOT_GROW`).
  - Wucherung: Kolonie-Felder **+25 %** (`DEFAULT`, dazu zusätzliche Wachstums-Ticks).
- Warme Mahlzeiten aus der Kolonie-Küche helfen gegen die Unterkühlung (Suppen und Eintöpfe sind per KubeJS-Tags als Koloniespeisen eingetragen).

### Wetterhoheit und Wiederherstellung
**Vorgabe:** Das Event-Wetter funktioniert nach Absturz, Neustart, Ausloggen aller Spieler, Schlafen und Wetter-Befehlen **immer wieder von selbst**.

- **Soll aus dem Zustand:** Das Soll-Wetter ergibt sich allein aus `SavedData` (Event, Zustand, Pulsphase mit Restdauer). Es hängt an keinem Wert, der nur im Arbeitsspeicher liegt.
- **Abgleich statt Einmal-Befehl:** Der Server vergleicht Soll und Ist beim Start und danach regelmäßig (alle paar Sekunden) und setzt Abweichungen neu.
- **Über Ecliptic Seasons steuern:** Stand 0.15.6 (Jar geprüft): Das Biom-Wetter hängt am globalen Wetter der Welt (`WeatherManager.isRainingOrSnowAtBiome` liefert `level.isRaining()` für jedes Biom mit Wetterdaten), und Ecliptic setzt in `runWeather` selbst Regen- und Klarzeiten über `ServerLevelData`. `setBiomeWeather` setzt nur letzten Regen und Wettereffekt des Bioms. Gesteuert wird deshalb über die globalen Wetterwerte (`setWeatherParameters`, wie `/weather`) und zusätzlich je Biom über `WeatherManager.getBiomeList`, `setBiomeWeather`, damit Ecliptics Biomdaten passen.
- **Globales Regen-Flag:** Ergibt sich damit von selbst: `Level.isRaining()` folgt dem gesetzten Flag (mit der normalen Überblendung über einige Ticks). Der Abgleich vergleicht die gespeicherten Flags, nicht den überblendeten Wert. Im Spiel noch zu bestätigen: Kolonisten gehen heim.
- **Sauberes Aufräumen:** Vor der ersten Änderung wird „Wetter übernommen“ gespeichert. Steht das beim Start noch, obwohl kein Event mehr läuft, gibt der Mod das Wetter an Ecliptic Seasons zurück.
- **Schutzschicht:** `WeatherManager` ist interne API. Fehlt eine Methode, wird die Wettersteuerung mit Log-Warnung und Admin-Meldung abgeschaltet, das Event läuft weiter.

## 9. Die Kataklysmen

Jedes Event beschreibt Server-Regeln und Client-Visuals. Gemeinsame Client-Technik steht in Abschnitt 10, Skalierung und Aufgaben der Bosse in Abschnitt 16, Aussehen, Phasen und Koop-Angriffe der Bosse in Abschnitt 17.

### Ewiger Winter – Das Winterherz
**Server**
- Vorzeichen: Kälte außerhalb der Saison, Tiere ziehen weg.
- Der Winter hört nicht auf, Feldfrüchte außerhalb von Kolonien wachsen nicht. Wetter siehe Abschnitt 8.
- **Eis- und Schneemobs** (Entscheidung 2026-12-14): Im Ausbruch spawnen zusätzlich Stray, Iceologer (Friends & Foes), Ice Cube (YUNG's Cave Biomes) und Ice Spider (Iron's Spellbooks), im Dunkeln wie normale Monster, nie in Kolonien. Die Liste steht im Entity-Tag `kataklysmen:event_mobs/ewiger_winter`, die Gewichte in `eventMobs.gewichte`. Ein geplanter Mod mit neuen Wesen hängt sich über diesen Tag und die Schnittstelle an (`SCHNITTSTELLE.md`).
- **Debuff Unterkühlung:** Kühl → Kalt → Unterkühlt → Erfrierung (Hunger, Verlangsamung, Sprint gesperrt). Bogen: mehr Streuung. Zauber: `cast_time_reduction` −10/−20/−30 % je Stufe, ab Erfrierung eine Chance, dass der Zauber verpufft (über `SpellPreCastEvent`, siehe Abschnitt 12). Die beste Rüstung hält nicht warm.
- **Gegenmittel:** Feuer, Wärmesteine (eigenes Item des Mods), Fellkleidung (Fur-Rüstung aus Meadow), Feuer-Zauber (kurz), Items im Tag `warme_mahlzeit`.
  - *Umsetzung (M3):* „Warm“ ist ein Spieler, der brennt, in Lava steht, den Effekt Wohlbehagen (`farmersdelight:comfort`) hat, kurz nach einem Feuer-Zauber (`feuerzauberWaermeSek`) oder nahe einem brennenden Block aus dem Tag `kataklysmen:waermequelle` (Feuer, Lagerfeuer, Lava, Magmablock, Öfen, Herd aus Farmer's Delight; Radius `waermequelleRadius`). Dann baut die Unterkühlung ab, sonst steigt sie.
  - Fellkleidung (Tag `kataklysmen:fellkleidung`, die vier Fur-Teile aus Meadow) senkt den Anstieg je Teil um ein Viertel von `fellSchutz`. Sie hält also nicht ganz warm.
  - Der **Wärmestein** ist ein Curios-Talisman (Slot `charm`) und multipliziert den Anstieg mit `waermesteinFaktor` (0,5). Rezept aus Frostkristallen (Abschnitt 5).
  - Eine warme Mahlzeit senkt die Unterkühlung sofort um `warmeMahlzeitAbbau`.
  - Origins ohne Hunger (`keinHungerOrigins`, Automaton) werden stattdessen stärker verlangsamt. Für Origins mit starkem Hunger (`starkerHungerOrigins`) wird der Hunger aus der Unterkühlung mit `hungerDeckel` gedeckelt.
- **Boss:** Das Winterherz in der Gletscherfestung, siehe Abschnitt 17.1.

**Client:** Waagrecht fliegende Schneeflocken, Böen in Wellen, wechselnde Windrichtung. Weißer Nebel mit sehr kurzer Sicht im Sturm, mäßiger in der Ruhephase (Fern-Nebel von DH entsprechend dicht). Fast kein Sonnenlicht, grau-bläulicher Himmel. Frost an den Bildschirmrändern (wächst mit der Unterkühlung), Atemwolken, heulender Wind mit Richtung. Verwehungen nur visuell. Keine Texturvariante auf den Blöcken, den Schnee zeichnet Ecliptic Seasons (Entscheidung 2026-12-14). Pulsphasen: Ruhe = dichter, stiller Schneefall, Sturm = voller Blizzard.

### Aschesommer – Der Glutfürst
**Server**
- Hitze und Dürre, kein Wetter, Kolonisten arbeiten normal. Kein Feuer in Kolonien, keine Feuerblöcke.
- **Wasser wird knapp, ohne Blockänderung:** Eimer und Flaschen aus offenem Wasser außerhalb von Kolonien geben **Brackwasser** (eigenes Item des Mods), das erst abgekocht werden muss.
- **Debuff Hitzschlag (ersetzt Durst):** Schwere Rüstung heizt auf, Hunger sinkt schneller, Feuerresistenz wirkt nur teilweise (höchstens ×0,5). Getränke im Tag `kuehlend` senken eine Stufe, Alkohol verschlechtert.
  - *Umsetzung (M4):* Der Hitzschlag steigt im Aschesommer in der Oberwelt außerhalb von Kolonien.
  - **Ausnahmen** (Entscheidung 2026-12-14):
    - Im Wasser steigt er nicht, er baut ab.
    - Ohne Himmelslicht am Kopf (Höhlen, geschlossene Räume) steigt er ebenfalls nicht, er baut ab.
    - Ohne freien Himmel (Dach, Bäume, Überhang) steigt er nur ×`hitzeSchattenFaktor` (0,5).
  - *Umsetzung:* „Freier Himmel“ ist volles Himmelslicht (Vanilla `canSeeSky`), Schatten also jedes Himmelslicht unter 15.
  - Schwere Rüstung (Item-Tag `kataklysmen:schwere_ruestung`) erhöht den Anstieg je Teil um `schwereRuestungProTeil`. Feuerresistenz multipliziert ihn mit `feuerresistenzFaktor` (0,5 bis 1).
  - Wirkung: Hunger je Stufe (`hitzschlagHunger`), ab Stufe `hitzschlagSchadenAb` alle `hitzschlagSchadenSek` Sekunden Schaden bis `debuffMinLeben`. Origins ohne Hunger werden stattdessen verlangsamt (`hitzschlagLangsam`), für Origins mit starkem Hunger gilt `hungerDeckel`.
  - Getrunkenes aus `kataklysmen:kuehlend` senkt den Wert um `kuehlendAbbau`. Bei Tränken zählt nur die Wasserflasche, weil der Tag `minecraft:potion` enthält. Getrunkenes aus `kataklysmen:alkohol` erhöht ihn um `alkoholAnstieg`.
  - Brackwasser: Glasflasche und Eimer an einer Wasserquelle in der Oberwelt geben `brackwasser` bzw. `brackwasser_eimer`, ausgenommen geschützte Kolonien und Orte ohne Baurecht. Die Quelle bleibt wie beim Vanilla-Eimer (Flasche: bleibt, Eimer: wird entnommen). Ofen, Räucherofen und Lagerfeuer kochen es zu Wasserflasche bzw. Wassereimer ab.
  - **Kühlstein** (Entscheidung 2026-12-14): Curios-Talisman (Slot `charm`), Gegenstück zum Wärmestein. Multipliziert den Anstieg mit `kuehlsteinFaktor` (0,5). Rezept aus Glutasche (Abschnitt 5).
- **Boss:** Der Glutfürst im Vulkankrater, siehe Abschnitt 17.2.

**Client:** Orange bis rötlicher Farbfilter, dunstiger Himmel, verdorrt wirkende Vegetation (Tönung), Asche-Textur auf den Blöcken. Hitzeflimmern am Horizont und über heißem Boden, feiner grauer Ascheregen als Partikel. Wasser wirkt trüber (Farbe) mit Dampfpartikeln. **Tumbleweeds** rollen in allen Biomen, nur in der Ferne, nur als Client-Objekte ohne Kollision, Schaden oder Zielbarkeit, verschwinden vor der Annäherung, nur an Land. **Fata Morganas** am Horizont als Client-Billboards (natürliche und Hinweis-Spiegelungen, Abschnitt 7), nicht greifbar, verschwinden beim Näherkommen. Heißer Wind, ferne Zikaden, knisterndes Feuer. Pulsphasen: Ruhe = bernsteinfarbener Dunst, Hitzewelle = tiefrot, starkes Flimmern, Ascheregen.

*Umsetzung (M4, Client):* Tumbleweeds entstehen 40 bis 70 Blöcke entfernt an Land, rollen mit dem Wind und blenden aus, wenn man näher als 24 Blöcke kommt. Bis zu drei Fata Morganas am Tag in 0,8-facher Nebelweite (48 bis 180 Blöcke): See oder Oase. Hinweis-Spiegelungen erscheinen in Richtung Riss mit der Hinweisstärke als Wahrscheinlichkeit, nahe am Riss als Riss-Bild. Sie verblassen beim Näherkommen oder Entfernen. Wasser bekommt keine eigene Oberflächenfarbe, nur trüben Unterwasser-Nebel und Dampf.

### Sturmfront – Das Sturmauge
**Server**
- Gewitter mit Böen in Pulsphasen (Abschnitt 8). Event-Blitze (`visualOnly`) treffen bevorzugt Spieler mit Metallrüstung. **Blitzableiter in der Nähe ziehen Event-Blitze ab** (Vanilla und die Varianten aus Friends & Foes).
- **Fliegen:** Böen treffen jeden fliegenden Spieler (Elytra und Origins mit Flug), Flug ist kaum möglich. Der Wind wird auf dem Client berechnet, der Server prüft nur grob.
- **Debuff Aufgeladen:** Ladung steigt mit Blitzen, volle Ladung schadet dem Spieler und Nahestehenden.
- **Sturm-Amulett:** Schützt teilweise vor Ladung und blockt Regenschaden von Origins mit Wasserschwäche. Rezept aus Sturmglas (Abschnitt 5).
- **Boss:** Das Sturmauge an der Wolkenwand, siehe Abschnitt 17.3.

**Client:** Schräger, dichter Regen mit Aufprall-Spritzern, Pfützen nur als Textur-Effekt. Wallende Nebelbänke in Senken. Dunkle Wolkenwand, grünlich-graues Licht, Blitze mit Nachleuchten, die die Szene kurz erhellen, Donner verzögert nach Entfernung. Regen, Wind, ferner Donner. Pulsphasen: Ruhe = nasser Nebel, Sturm = Starkregen, Böen, häufige Blitze. Dynamic Waters macht Flüsse bei Gewitter von selbst trüb und schneller.

### Wucherung – Der Urwuchs
**Server**
- Vorzeichen: Pflanzen wachsen auffällig schnell, wirkt zunächst wie ein schöner Frühling. Der Frühling endet nicht. Kein Wetter, Kolonisten arbeiten normal.
- **Ranken und Dornen** sind nicht gespeicherte Entities in Spielernähe, die festhalten, Schaden machen und von selbst verschwinden. Nicht in Kolonien.
- **Debuff Pollen:** Niesen, Sichtstörung, Atemnot im Wald. Gegenmittel: Masken und Räucherwerk (eigene Items des Mods).
  - *Umsetzung (M5):* Die Pollen steigen in der Wucherung überall in der Oberwelt außerhalb von Kolonien. Nur die Atemnot hängt am Biom (Biom-Tags Wald, Dschungel, Taiga). Weitere Abhängigkeiten sind nicht festgelegt und daher nicht umgesetzt.
  - Ab Stufe `niesenAb` niest der Spieler mit der Chance `niesenChance` je Stufe und Sekunde: kurz langsamer, Sprint aus. Ab `sichtAb` Sichtstörung, nur auf dem Client (gelber Schleier, kürzerer Nebel). Ab `atemnotAb` im Wald Atemnot: Tempo −`atemnotLangsam`, kein Sprint.
  - Pollenmaske (`pollenmaske`, Curios-Slot `head`, zugleich der Event-Talisman): Anstieg ×`maskeFaktor`, auch in Pollenwolken des Bosses. Räucherwerk (`raeucherwerk`): wird benutzt wie Essen und gibt `raeucherwerkSek` lang den Effekt Räucherduft. Solange steigen die Pollen nicht, und Pollenwolken wirken nicht. Beide entstehen per Rezept aus Wuchersporen (Abschnitt 5).
- *Umsetzung (M5), Ranken:* Je Spieler und Sekunde mit der Chance `rankenProMinute`/60 eine Ranke oder Dornenranke im Abstand `rankenAbstandMin` bis `rankenAbstandMax`, höchstens `rankenMaxProSpieler` im Umkreis, auf festem Boden, nicht im Wasser, nicht im Kolonie-Gebiet plus Puffer. Die Rate hängt nicht an den Pulsphasen. Ranken halten fest (Effekt Festgehalten: Tempo und Sprung 0, höchstens `rankenHaltSek`, danach kurz frei) und machen `rankenSchaden` je Sekunde. Dornenranken machen `dornenSchaden` und verlangsamen, halten aber nicht fest. Beide verschwinden nach `rankenLebensdauerSek`, ohne Spieler in der Nähe oder in einer Kolonie, und haben `rankenLeben` Leben.
- *Umsetzung (M5), Vorzeichen und Feldfrüchte:* Im Vorzeichen bekommen Pflanzen im Umkreis `vorzeichenRadius` um jeden Spieler `vorzeichenWachstum` zusätzliche Wachstums-Ticks je Sekunde. Im Event wachsen Feldfrüchte im Kolonie-Gebiet mit `koloniewachstumWucherung` (zusätzliche Ticks nach dem Wachstums-Ereignis), außerhalb normal.
- **Boss:** Der Urwuchs in der Pflanzenarena mit Wurzelnetz, siehe Abschnitt 17.4.

**Client:** Gesättigte, leuchtende Pflanzen (Biom-Tönung, ohne Texturänderung), Ranken-Textur auf den Blöcken. Leuchtende Sporen steigen auf und schimmern im Dunkeln (mehr im Wald, fast keine in der Wüste). Leicht grünliches, warmes Licht, feuchter Dunst, gelbe Pollenwolken, bei starker Belastung leichter Schleier auf dem Bildschirm. Summen, Rascheln, leises Knacken nahe Ranken. Pulsphasen: Ruhe = fast zu schöner Frühling, Blüte = dichte Sporen, starke Farben, Nebel.

*Umsetzung (M5, Client):* Sporen treiben mit dem Wind und leuchten im Dunkeln. Ihre Dichte richtet sich nach dem Biom: Wald, Dschungel und Taiga voll, Biome ohne Niederschlag fast keine, sonst die Hälfte. Leuchtpartikel über Pflanzen werden in Richtung Riss dichter. Nahe dem Riss (Hinweisstärke über 0,9) steht eine riesige Blüte am Horizont (Client-Billboard). Summen als Schleife, Rascheln und Knacken nahe Ranken. Grünlich-warmer Nebel, in der Blüte kürzer, grün-warme Bildschirm-Tönung. Der gelbe Pollen-Schleier wächst ab `sichtAb` mit der Belastung. DH-Fernnebel in derselben Farbe.

### Ewige Nacht (Sonderevent) – Der Lichtschlinger
**Server**
- **Nur optisch:** Die echte Tageszeit läuft weiter, sonst würden die Kolonisten dauerhaft schlafen und Pulsphasen wären nicht möglich. Kein Wetter, Kolonisten arbeiten normal.
- Zusätzliche Mobs kommen über einen **eigenen Spawner** um Spieler herum, auch bei Licht (seltener als im Dunkeln), nie im Kolonie-Gebiet plus Puffer.
- **Tageslichtschaden unterdrücken:** Origins mit Tageslichtschaden würden sonst unter schwarzem Himmel brennen. Sie bekommen `in_fire`-Schaden und werden angezündet. Während der Ewigen Nacht fängt der Mod den Schaden (`in_fire`, `on_fire`) ab und löscht das Feuer jeden Tick (`clearFire`, für das Anzünden selbst gibt es kein Event), wenn der Spieler unter freiem Himmel steht und nicht in Feuer oder Lava. Sauberer wäre ein Eingriff in die NeoOrigins-Bedingung `exposed_to_sun`, dann aber mit festgehaltener Version.
- **Debuff Schlaflos:** Schlafen nicht möglich, mit der Zeit sinkt die Sichtweite, Schatten am Bildschirmrand, Regeneration lässt nach.
- **Traumfänger** (Entscheidung 2026-12-14): Curios-Talisman (Slot `charm`), multipliziert den Anstieg von Schlaflos mit `traumfaengerFaktor` (0,5). Rezept aus Schattenstaub (Abschnitt 5).
- **Boss:** Der Lichtschlinger in der Altarhalle, siehe Abschnitt 17.5.

- *Umsetzung (M6), Schlaflos:* Steigt überall in der Oberwelt außerhalb von Kolonien. Schlafen wird in der Oberwelt verweigert (`CanPlayerSleepEvent`), der Spawnpunkt wird trotzdem gesetzt. Jede Heilung sinkt je Stufe um `schlaflosHeilung`. Sichtweite und Schatten macht der Client (je Stufe `schlaflosSicht` weniger Sicht).
- *Umsetzung (M6), Tageslicht:* Gilt für die Origins aus `tageslichtOrigins` (die 13 aus Abschnitt 5, ohne Enderite) und für Mobs aus dem eigenen Spawner. Abgefangen wird nur am Tag, mit freiem Himmel über den Augen, nicht in Lava, nicht in Feuer und nicht an einem brennenden Lagerfeuer. Die Schwäche von Enderite bleibt.
- *Umsetzung (M6), Spawner:* Je Spieler und Sekunde mit der Chance `spawnerProMinute`/60 ein Monster aus der Monster-Liste des Bioms im Abstand `spawnerAbstandMin` bis `spawnerAbstandMax`, auf der Oberfläche, höchstens `spawnerMaxNahe` Event-Mobs in 48 Blöcken, nie im Kolonie-Gebiet plus Puffer. An Stellen mit Blocklicht ab `spawnerLichtAb` nur mit der Chance `spawnerLichtFaktor`. Die Mobs tragen den Tag `kataklysmen_nachtmob` und brennen nicht in der echten Sonne.

**Client:** Keine Sterne, kein Mond (eigener Himmels-Renderer). Fast schwarzer, bläulich-violetter Himmel, stark reduziertes Licht, aber mit Mindest-Helligkeit, damit die Nacht spielbar bleibt. Lichtquellen müssen deutlich wirken (LambDynamicLights hilft). Dunkle, bewegte Schatten am Boden, mit der Zeit mehr Schatten am Bildschirmrand. Gedämpfte Umgebung, leises Flüstern, ferne Rufe. Pulsphasen: Ruhe = tiefe Nacht, Finsternis = Dunkelheit verschluckt Licht, Fackelreichweite sinkt (nur optisch).

*Umsetzung (M6, Client):* Eigene `DimensionSpecialEffects` für `minecraft:overworld` (gelten auch in der Arena-Dimension). Bei voller Nacht zeichnet der Himmels-Hook nichts, die Löschfarbe ist die Nebelfarbe (keine Sterne, kein Mond, keine Sonne). Beim Überblenden liegt eine Kuppel in Nachtfarbe über dem Vanilla-Himmel. Keine Wolken. Die Lightmap rechnet das Himmelslicht unabhängig von der Tageszeit mit `nachtHelligkeit` neu, Blocklicht bleibt voll. In der Finsternis wirkt Blocklicht um `finsternisLicht` Stufen schwächer. Nebel auf `nachtSicht`, mit Schlaflos kürzer. Schatten am Bildschirmrand wachsen mit Schlaflos (Nachtsicht-Origins ×0,5). Kriechende Schattenpartikel am Boden, Flüstern hinter dem Spieler (mit Schlaflos häufiger), ferne Rufe. Fremde Umgebungsgeräusche (Quelle `ambient`, ohne Schleifen) werden leiser. Hinweis: ein kalter, pulsierender Lichtpunkt am Himmel Richtung Riss, die Randschatten weichen dorthin zurück. Dunkler DH-Fernnebel.

## 10. Client-Rendering (gemeinsam)

- **Stärke-Regler 0–1** steuert die Pulsphasen. Partikelmenge, Nebeldichte, Farbstärke und Lautstärke hängen daran und blenden weich über Sekunden ein und aus.
- **Nur wo Himmel sichtbar ist:** Unter Dächern und in Höhlen abgeschwächt.
- **Spieleroptionen:** weniger Partikel, weniger Wackeln, weniger Flackern.
- **Anfang und Ende:** Vorzeichen subtil, Übergang spürbar, aber nicht ruckartig. Beim Tod des Bosses lösen sich die Effekte sichtbar auf (z. B. reißt die Wolkendecke auf) und klingen über einige Minuten ab.
- **Bosskampf:** Es gelten dieselben Visuals wie im Event, der Boss bringt keine eigenen Himmels- oder Wetter-Effekte mit. Modell, Angriffseffekte und Telegraphs des Bosses stehen in Abschnitt 17. Die Client-Effekte hängen am aktiven Event, nicht an der Oberwelt, und laufen daher auch in der Arena-Dimension (die selbst kein Wetter hat).
  - *Umsetzung (2026-12-24):* Der Nebel des Events gilt in der Arena nicht, sonst wäre der Boss im Schneesturm nicht zu sehen. Farben, Partikel und Filter bleiben, und ein Debuff (Schlaflos, Pollen-Schleier) nimmt dort weiter Sicht.
  - *Umsetzung (2026-12-24, Arenen):* Abweichung von der Regel oben: Jede Arena hat einen eigenen, bewegten Himmel, eine eigene Lichtfarbe und leichten Dunst. Die Arena-Dimension kennt sonst nur Mitternacht, und alle fünf wären gleich dunkel. Winterherz: Polarlicht. Aschenschmied: Rauch, Glut und Funken. Sturmauge: ein Wolkenwirbel mit Wetterleuchten. Urwuchs: ziehende Wolken am Frühlingsmorgen. Lichtschlinger: eine schwarze Sonne, die dem Himmel die Sterne nimmt.
  - Nach dem Sieg klart der Himmel in 20 Sekunden auf, und die Sonne kehrt zurück. Das Event selbst klingt langsamer ab (Abschnitt 10, „Anfang und Ende“), die Arena schließt vorher.
  - Mit Shader bleibt es bei der alten Regel. Distant Horizons zeichnet in der Arena und in der Ewigen Nacht keine Wolken.

### Texturvarianten auf Blöcken
- **Wie der Schnee von Ecliptic Seasons:** Betroffene Blöcke sehen anders aus (eigene Textur), der Block selbst bleibt unverändert. Rein clientseitig, beim Aufbau der Chunk-Geometrie (Vorlage: `SnowQuadSplitter`, `ExtraModelManager` in der Ecliptic-Seasons-Jar).
- Asche (Aschesommer) auf Oberseiten, Ranken (Wucherung) auf Ober- und Seitenflächen von Gras, Erde, Stein und Holz, kein Raureif im Ewigen Winter (Entscheidung 2026-12-14). Die Texturen sind gemalt (Asche als Flocken bzw. geschlossene Schicht, Bewuchs siehe unten).
- *Umsetzung (2026-12-14, ersetzt die Vanilla-Ranken):* Die Wucherung soll wirklich überwuchert aussehen, nicht wie eine Rankentextur über allem (Entscheidung 2026-12-14). Jeder Block bekommt einen eigenen Bewuchs, passend zum Untergrund:
  - Erde und Gras: Moos- und Kleedecken, darauf Gras, Farn, Blumen (sechs Arten), Wucherblüten und Sporenkapseln als gekreuzte Pflanzen.
  - Stein: Flechten und Moospolster.
  - Stämme: Moos und Ranken an den Seiten.
  - Laub: Blütenteppich und Hängeranken.
  - Unterseiten: Hängemoos.
  - Es wächst nur an Seiten, die an Luft mit Himmelslicht grenzen. Die Blumenart wechselt in Feldern von etwa 7 Blöcken, so entstehen Blumenwiesen. Stufe leicht bedeckt etwa die Hälfte, Stufe voll fast alles. Auswahl nach dem Positions-Zufall, ohne Pulsieren (weiter 3 Stufen).
- **Kein Pulsieren:** Jeder Wechsel zwingt Sodium, alle Chunks neu zu bauen. Daher nur 3 Stufen (leicht, voll, aus), umgeschaltet bei Eventstart, Höhepunkt und Ende. Das Pulsieren übernehmen Partikel und Nebel.
- Die Texturen sind nur Optik. Gefährliche Ranken bleiben Entities.
- Größtes Client-Risiko (Zusammenspiel mit Ecliptic Seasons und Sodium), daher früh als Prototyp bauen.

### Biom-Tönung
Satte Farben (Wucherung) und verdorrte Tönung (Aschesommer) ändern sich **nur zweimal** (Eventstart und -ende, langsam überblendet), weil jede Änderung alle Chunks neu baut.
- *Umsetzung (M4):* Die Tönung hängt an den drei Texturstufen und wird mit ihnen umgeschaltet, ohne weiche Überblendung. Der Mod umhüllt per Reflection jede Vanilla-Blockfarbe und mischt Gras, Farne, Ranken, Zuckerrohr und Laub zu 30 % (leicht) bzw. 60 % (voll) Richtung Stroh. Ob Sodium die Farben übernimmt, ist im Spiel zu prüfen.
- *Umsetzung (M5):* In der Wucherung erhöht dieselbe Hülle die Sättigung dieser Farben um 30 % (leicht) bzw. 60 % (voll), ohne Texturänderung.

### Distant Horizons
- Nebel und Farbstimmung kommen über die DH-API auch in der Fernsicht an. Umgesetzt (M3) mit dem Ereignis `DhApiBeforeFogRenderEvent`: Dessen `DhApiMutableFogRenderParam` setzt je Frame Fern-Nebel-Start und -Ende, Dichte und Farbe. Die Config-Objekte bleiben unberührt, die Einstellungen der Spieler werden also nicht überschrieben. Besonders wichtig im Schneesturm: Ohne dichten Fern-Nebel zeigt DH hinter wenigen Blöcken Sicht klare Berge.
  - *Umsetzung (2026-12-24):* Nah- und Fernnebel folgen jetzt einer gemeinsamen Rechnung in Blöcken (`client/Nebel`). Vorher rechnete der nahe Nebel in Anteilen der Sichtweite und der ferne in Anteilen der Fernsicht, dadurch war hinter dem Rand der Chunks alles klar. Während eines Events schaltet der Mod den Nebel von Minecraft über die API ein, danach gilt wieder die Einstellung des Spielers. DH setzt diesen Schalter beim Zeichnen jedes Bildes zurück, der Mod setzt ihn deshalb in jedem Bild neu. Nachts wird der Nebel dunkler, sonst leuchtete der Schneesturm weiß.
- **Texturvarianten in der Fernsicht:** Ecliptic Seasons bringt seinen Schnee per Mixin in die LODs (`FullDataToRenderDataTransformer`, Option `DistantHorizonsWinterLOD`). Die Varianten des Mods nutzen denselben Weg. Er greift in DH-Interna und kann bei Updates brechen, dann kaschiert der getönte Fern-Nebel den Unterschied.
  - *Umsetzung (2026-12-24):* Umgesetzt ohne Eingriff in DH-Interna: Der Mod mischt über das offizielle Farb-Ereignis der API die mittlere Farbe von Asche und Bewuchs in die Blöcke der Fernsicht (`client/Fernfarben`). Bei jedem Wechsel der Texturstufe baut DH seine Ansicht einmal neu.

### Shader (offiziell unterstützt: Complementary Reimagined und Unbound r5.10 mit Euphoria Patches)
- Alle Effekte müssen ohne Shader funktionieren und mit Shadern nur besser aussehen.
- Beide Packs berechnen Himmel, Nebel und Regen selbst und ignorieren Mod-Werte teilweise. Der Mod erkennt aktive Shader über die Iris-API (`isShaderPackInUse`) und schaltet in den **Shader-Modus**: Farbstimmung als Vollbild-Filter über die GUI-Ebene, mehr Partikel und Texturvarianten (werden von den Shadern normal beleuchtet), Nebelfarbe nur als Zusatz.
- **Ewige Nacht ohne Mond:** Mit Shader nicht garantiert, weil die Packs Mond und Sterne teils selbst zeichnen. Fallback: starker Dunkel-Filter plus mitgelieferte Shader-Empfehlungen (Mond-Stil „Reimagined“, Sterne aus). Einen Stil „Vanilla“ gibt es in den Packs nicht. „Reimagined“ zeichnet den Minecraft-Mond als Textur, die Unbound-Stile rechnen einen eigenen.
  - *Umsetzung (M6):* Im Shader-Modus bleibt der Himmel des Packs, dafür liegt ein Dunkel-Filter von 55 % (Finsternis 70 %) über dem Bild, für Nachtsicht-Origins schwächer. Die Empfehlungen für die Spieler stehen in `shader-empfehlungen.md`. Versuch zum Testen im Spiel: Mit `nachtHimmelMitShader` überspringt der Mod den Himmel auch mit Shader. Complementary zeichnet Himmel, Sterne und Mond im Vanilla-Himmelsdurchgang (`gbuffers_skybasic`, `gbuffers_skytextured`), der dann wegfällt. Ob Iris dabei mitspielt, ist ungetestet.

## 11. Konfiguration (Startwerte)

| Schlüssel | Startwert |
|---|---|
| `cooldownMinWochen` / `cooldownMaxWochen` | 2 / 4 (Online-Zeit) |
| `wurfEwigeNacht` | 0,20 |
| `eventHoechstdauerWochen` | 1 (Online-Zeit, gilt auch für das Festhalten der Jahreszeit) |
| `vorzeichenFenster` | letzter Term der Jahreszeit |
| `omen.truhenChance` / `omen.bossChance` | 0,03 / 0,15 (Platzhalter) |
| `omen.truhen` | Schatz-Truhen aus Vanilla und YUNG (Platzhalter-Liste) |
| `omen.apotheosisBosse` | an |
| `material.mobChance` / `material.bossAnzahl` | 0,05 / 8 (Platzhalter) |
| `material.spawnerMobs` | aus |
| `eventMobs.proMinute` / `maxNahe` / `abstandMin` / `abstandMax` | 2,0 / 6 / 24 / 48 (Platzhalter) |
| `eventMobs.gewichte` / `standardGewicht` | Stray 6, Iceologer 2, Ice Cube 2, Ice Spider 1 / 2 (Platzhalter) |
| `hinweisStartAnteil` | 0,20 (linear bis 1,0 nach der Höchstdauer) |
| `hinweisRauschenGrad` | Startwert beim Testen festlegen |
| `rissAbstandMax` | 2500 Blöcke (vom gewählten Spieler) |
| `rissAbstandZuKolonie` | 800 Blöcke (vom Gebiet jeder Kolonie) |
| `koloniePuffer` | 16 Blöcke |
| `arenaSlotAbstand` | 20 000 Blöcke |
| `bossErwachenSekunden` | 60 |
| `debuffMinLeben` | 2 HP |
| `debuffMaxStufe` | 4 |
| `pulsTagMaxDauerMin` / `pulsTagRuheMinMin` | 6 / 8 (reale Minuten) |
| `pulsNachtStart` / `pulsNachtEnde` | 13 500 / 22 500 (Tageszeit in Ticks, siehe Rechnung in Abschnitt 8) |
| `kolonieReichweite` | 320 Blöcke (größter Kolonie-Radius, für den Riss-Abstand) |
| `koloniewachstumWinter` / `koloniewachstumWucherung` | 0,50 / 1,25 |
| `todHaltbarkeitsabzug` | aus |
| `vorzeichenMinStunden` | 2 (Online-Stunden, 2026-12-24) |
| `arenaNachlaufSekunden` | 120 (2026-12-24) |
| `bosse.auftrittSek` / `sterbenSek` / `trefferHoechstAnteil` / `erfahrung` / `kampfprotokoll` | 4 / 5 / 0,02 / 300 / an (2026-12-25) |
| `bosse.weltstufen` / `stufeLebenFaktor` / `stufeSchadenFaktor` / `stufeNebenSchadenFaktor` | an / 0,45, 0,66, 1,35, 4,8, 32,4 / 0,33, 0,53, 0,87, 1,55, 5,29 / 0,55, 0,95, 1,5, 2,7, 5,29 (2026-12-28) |
| `bosse.stufeKampfMindestSek` / `stufeAngriffTaktSek` / `stufeNachsetzenAlleSek` | 90, 105, 120, 135, 150 / 2,4, 1,9, 1,5, 1,1, 0,8 / 0, 16, 12, 8, 6 (2026-12-28) |
| `bosse.stehenbleibenSek` / `stufeStehenSchaden` | 3 / 0,1, 0,12, 0,15, 0,18, 0,2 (2026-12-26) |
| `bosse.stufeTrefferMinAnteil` / `stufeWundeHeilung` / `stufeProzentSchadenLeben` | 0, 0,03, 0,06, 0,1, 0,15 / 1, 0,4, 0,2, 0,12, 0,07 / 100, 150, 250, 350, 2000 (2026-12-28) |
| `bosse.stufeSchutzherzenSperreSek` / `stufeSchutzherzenNachwuchsAnteil` | 0, 6, 10, 15, 20 / 1, 0,04, 0,02, 0,01, 0,005 (2026-12-28) |
| `druck` / `lueckeSek` je Boss | Lichtschlinger 1,5 / 1, Urwuchs 1,25 / 1,4, sonst 1 / 0 (2026-12-28) |
| `ewigerWinter.frostbissAnstieg` / `aschesommer.sonnenhutFaktor` | 0,25 Stufen je Biss / 0,75 (2026-12-24) |
| `koopMaxSpieler` | 5 (bis hierher mehr Angriffe, darüber nur Werte) |
| `bossLebenProSpieler` | 0,75 je zusätzlichem Spieler bis `koopMaxSpieler` |
| `bossLebenProSpielerUeberKoopMax` | 0,50 je weiterem Spieler |
| `bossSchadenProSpieler` / `bossSchadenMaxFaktor` | 0,10 / 2,0 |
| `fernkampfMinAbstand` / `nahkampfMaxAbstand` | 8 / 4 Blöcke |
| `schuleSchwaeche` / `schuleResistenz` | ×1,25 / ×0,5 |
| Zeitfenster der Aufgaben (Warnzeit Wuchtangriff, Dauer Schwachpunkt, Dauer Nahkampf-Stelle, Dauer Schutzwert) und `aufgabeVersatz` je Stufe 2 bis 5 | Platzhalter, werden beim Testen abgestimmt. Der Versatz sinkt mit der Stufe. Ziel: Ein sehr guter Spieler schafft jede Stufe allein |
| `phasenPauseSekunden` (Atempause nach einem Phasenwechsel) | Platzhalter |
| `setzlingeMax` (gleichzeitige Setzlinge des Urwuchses) | Platzhalter |
| Boss-Werte (`grundLeben`, `grundSchaden`, `ruestung`, `ruestungshaerte`) | nach den Erstgeborenen der Fremde (2026-12-25), siehe 16.2. Die Grenze von 1024 Leben gilt nicht mehr. Die alten Zahlen für Leben und Schaden in den Zeilen darunter sind überholt |
| Sturmfront (`sturmfront.*`): Blitze pro Minute, Metall-Gewichtung, Ableiter-Radius, Blitzschaden, Ladung je Blitz, Entladung, Abbau am Ableiter, Amulett-Faktor, Böen-Stärke und Absturz-Chance, Metall-Origins | Platzhalter in der Config, werden beim Testen abgestimmt |
| Sturmauge (`sturmauge.*`): Leben 600, Schaden 8, Phasen bei 66 % / 33 %, Panzer-Faktor, Verwundbarkeit, Sturzschaden, Bodenladung, Rückschlag über Ableiter; Anforderungen der Aufgaben (`anforderungBasis`, `anforderungProStufe`) | Platzhalter in der Config |
| Ewiger Winter (`ewigerWinter.*`): Wärmequelle-Radius 4, Fellschutz 0,75, Wärmestein-Faktor 0,5, warme Mahlzeit −1 Stufe, Feuer-Zauber-Wärme 20 s, Hunger 0,03 und Verlangsamung 0,06 je Stufe, Sprint gesperrt ab Stufe 3, Zauber −10 % je Stufe, Verpuffen ab Stufe 4 mit 25 %, Bogenstreuung ×1,5 je Stufe, Tiere fliehen im Umkreis von 24 | Platzhalter in der Config |
| Aschesommer (`aschesommer.*`): schwere Rüstung +0,25 je Teil, Feuerresistenz ×0,5, Kühlstein ×0,5, Schatten ×0,5, kühlendes Getränk −1, Alkohol +1, Hunger 0,04 und Verlangsamung 0,03 je Stufe, Schaden 1 alle 10 s ab Stufe 4 | Platzhalter in der Config |
| Glutfürst (`glutfuerst.*`): Leben 800, Schaden 10, Phasen bei 66 % / 33 %, Magie-Anteil 0,5, Lava-Warnung 60 Ticks, Lava-Dauer 200 Ticks, Schübe alle 14 s (Phase 1) bzw. 18 s (ab Phase 2), Hitzschlag in Lava +0,3 je Sekunde, Hitzezone r 5 (`hitzeringRadius`) mit +0,15 je Sekunde und Schaden 1, Feuerzone r 2,5 für 100 Ticks, Magmawelle 0,5 Blöcke je Tick, Hammerschlag r 4 um den Einschlag (`hammerEinschlagRadius`), Hitzewelle 6 s Brennen | Platzhalter in der Config |
| Wucherung (`wucherung.*`): Maske ×0,5, Räucherduft 300 s, Niesen ab Stufe 1 mit 2 % je Stufe und Sekunde, Sichtstörung ab Stufe 2, Atemnot ab Stufe 3 mit −15 % Tempo, Vorzeichen 6 Extra-Ticks je Sekunde im Umkreis von 16, Ranken 2 pro Minute, höchstens 4 je Spieler, Abstand 4 bis 12, Lebensdauer 30 s, Leben 6, Reichweite 1,6, Halten 4 s, Schaden 1 (Ranke) bzw. 2 (Dornenranke) | Platzhalter in der Config |
| Urwuchs (`urwuchs.*`): Leben 900, Schaden 9, Phasen bei 66 % / 33 %, 6 Wurzelknoten mit je 40 Leben, Regeneration 0,2 % je Knoten und Sekunde, Gift stoppt sie 5 s, Wachstum ×1,3, alle 15 s eine Dornenzone (`dornenzoneSek`), mindestens 55 % der Zonen bleiben frei (`dornenzoneFrei`), Pollenwolke r 4 mit +0,2 je Sekunde für 120 Ticks, Samenkapsel alle 12 s, Setzling mit 8 Leben und 3 Schaden, Feuer ×2, Blüte ×1,5, Sporenstoß r 6, Warnung vor dem Wurzelbruch 30 Ticks; `setzlingeMax` 6 (unter `bosse`) | Platzhalter in der Config |
| Ewige Nacht (`ewigeNacht.*`): Heilung −15 % und Sicht −15 % je Schlaflos-Stufe, Traumfänger ×0,5, Mindest-Helligkeit 0,14, Sicht 0,7, Finsternis −4 Lichtstufen, Spawner 3 pro Minute (bei Licht ×0,3 ab Blocklicht 8), höchstens 8 in 48 Blöcken, Abstand 16 bis 40, Tageslicht-Origins | Platzhalter in der Config |
| Lichtschlinger (`lichtschlinger.*`): Leben 800, Schaden 9, Phasen bei 66 % / 33 %, 4 Altäre mit +10 % Schaden je brennendem Altar, Licht 0,25 je Altar und 0,02 je Fackel, Fressen alle 20 s, 60 Ticks lang saugen, 6 Treffer stören ihn dabei (`altarStoerTreffer`, je weiterem Spieler die Hälfte mehr), Wachstum +50 % und Schaden +50 % bei vollem Licht, Lichtfraß r 6, Dunkelheitspuls r 12 für 6 s, Sog r 14 mit 0,08 für 40 Ticks, Schattenhand mit 12 Leben, 30 Ticks Warnung und r 1,8, Kern ×1,5 | Platzhalter in der Config |
| Winterherz (`winterherz.*`): Leben 700, Schaden 9, Phasen bei 66 % / 33 %, Säulenleben 30, Hülle ×0,25, Frostzone r 5 mit +0,1 je Sekunde, Becken r 3, Erlöschen alle 8 s, außerhalb +0,05 je Sekunde, Blizzard-Böe 0,6, 5 Splitter, 12 s Zeit, Heilung 8 %, Herzschlag 18 bis 34 Ticks | Platzhalter in der Config |

*Umsetzung:* Die Config ist `kataklysmen-common.toml` und liegt auf Server und Client. Werte, die der Client braucht (`staerkeRuhe`, `sprintGesperrtAb`, `sichtAb`, `schlaflosSicht`, `nachtSicht`, `nachtHelligkeit`, `finsternisLicht`, `boeenStaerke`), schickt der Server beim Login und nach jedem Neuladen der Config. Auf einem Server gelten damit dessen Werte. Nur `nachtHimmelMitShader` bleibt beim Spieler, weil es vom eigenen Shader abhängt.

## 12. Prüfstand

### Gegen Jars und Configs geprüft (2026-12-12, noch nicht im Spiel getestet)
| Punkt | Ergebnis |
|---|---|
| `SolarTermChangeEvent` | Nicht abbrechbar, Tageswert zurücksetzen (Abschnitt 4) |
| `SpellPreCastEvent` | Abbrechbar |
| `SpellDamageEvent`, `SpellHealEvent` | Schule und Schadensquelle lesbar, `healing_circle` löst das Heil-Event aus |
| Zauber und Attribute aus den Abschnitten 5 und 16 | Vorhanden |
| MineColonies | `isCoordinateInAnyColony`, `getIColony`, `IColony.isCoordInColony`, `getCenter` vorhanden. Puffer und „in einem Gebäude“ rechnet der Mod selbst |
| NeoOrigins | `NeoOriginsAPI.getOrigin` vorhanden, alle Origins aus Abschnitt 5 existieren |
| Iris | `isShaderPackInUse` vorhanden |
| Distant Horizons | Serverdaten liegen im Dimensionsordner, API für Fernsicht-Objekte vorhanden |
| JourneyMap | Serverkonfiguration je Dimension vorhanden |
| Ecliptic Seasons, Kalender | `SolarDataManager.get/getSolarTermsDay/setSolarTermsDay/sendAndUpdate` vorhanden. Term = (Tag / `LastingDaysOfEachTerm`) % 24, Index 0 = Frühlingsanfang, der Tag zählt über die Jahre weiter. `updateTicks` erhöht den Tag und ruft sofort `sendAndUpdate` (dort Term-Event und Chat-Meldung) |
| Ecliptic Seasons, Wetter | Biom-Wetter folgt dem globalen Wetter, siehe Abschnitt 8 |
| `LightningBolt` | Kein Getter für `visualOnly` in 1.21.1: Event-Blitze tragen zusätzlich den Entity-Tag `kataklysmen_event_blitz` |
| `LivingShieldBlockEvent`, `MobEffectEvent.Added`, `LivingHealEvent` | Vorhanden, im Aufgaben-Framework eingebaut (Wirkung im Kampf noch zu testen) |
| Farmer's Delight | Installiert (1.3.4), Suppen und Eintöpfe für `warme_mahlzeit` eingetragen |
| `max_health` | Vanilla-Grenze 1024. Die Lebens-Skalierung (16.1) teilt daher den eingehenden Schaden, statt das Maximalleben zu erhöhen |
| NeoOrigins, Regenschaden | `damage_in_water` mit `include_rain` = Bedingung „im Wasser oder im Regen“ plus Schaden vom Typ `minecraft:drown`. Das Sturm-Amulett bricht Ertrinkungsschaden ab, wenn der Spieler im Regen und nicht im Wasser ist |
| Friends & Foes, Blitzableiter | Eigene POI-Typen (`friendsandfoes:*_lightning_rod`). Der Mod erkennt Ableiter am POI-Schlüssel (`…lightning_rod`) und an Vanilla `lightning_rod` |
| `LightningBolt.setVisualOnly` | Kein Feuer, kein Schaden, Blitzableiter wird trotzdem aktiviert und Kupfer entoxidiert |
| Iron's Spellbooks, Schadenstypen | `irons_spellbooks:<schule>_magic` (fire, ice, lightning, nature, eldritch, holy). Effekte `chilled`, `frostbite`, `slowed`, `fortify`, `enchanted_ward` vorhanden |
| Curios | Slots `necklace` und `charm` vorhanden, Spieler bekommen sie per `data/kataklysmen/curios/entities` |
| Iron's Spellbooks, Ereignisse | `SpellPreCastEvent` (abbrechbar) und `SpellOnCastEvent` liefern `getSchoolType()`, `SchoolType.getId()` ist z. B. `irons_spellbooks:fire`. Attribut `irons_spellbooks:cast_time_reduction` vorhanden. Der Mod hängt sich per Reflection an, ohne Iron's gibt es kein Verpuffen und keine Feuer-Wärme |
| Farmer's Delight, Wärme | Effekt `farmersdelight:comfort` (Wohlbehagen) und Block `farmersdelight:stove` vorhanden |
| Meadow, Fellkleidung | `meadow:fur_helmet`, `fur_chestplate`, `fur_leggings`, `fur_boots` |
| Ecliptic Seasons, Wachstum | Ecliptic behandelt `CropGrowEvent.Pre` selbst. Der Mod hängt sich mit niedrigster Priorität dahinter und setzt das Ergebnis im Ewigen Winter (`DO_NOT_GROW` außerhalb von Kolonien, `DEFAULT` mit `koloniewachstumWinter` im Kolonie-Gebiet) |
| Distant Horizons 3.3.3 | `DhApi.events.bind(DhApiBeforeFogRenderEvent.class, …)`, im Ereignis `getFogRenderParam()` mit Settern für Fern-Nebel-Start/-Ende, Dichte und `setFogColor` |
| Vanilla `fireImmune` | Feuerschaden wird vor allen Ereignissen verworfen: Das Winterherz ist deshalb nicht feuerfest, sonst zählen Feuer-Treffer nicht |
| GameTest-Server | Mock-Spieler früherer Tests bleiben angemeldet und zählen im Slot-Umkreis als Kämpfer. Kampf-Tests melden sie vorher ab |
| GameTest-Server | Hält nur die Chunks der Teststruktur geladen: Ein Boss auf seiner Bahn tickt außerhalb nicht mehr, im Test steht er deshalb still (`ortsfest`) |
| NeoForge, Abfüllen | Kein `FillBucketEvent` in NeoForge 21.1. Flasche und Eimer laufen über `PlayerInteractEvent.RightClickItem` mit eigener Strahlprüfung auf Wasserquellen (`ClipContext.Fluid.SOURCE_ONLY`) |
| Vanilla-Schneeball | Macht nur Lohen Schaden, beim Glutfürst kommt also kein Schadens-Ereignis an. Der Debuff-Treffer wird über `ProjectileImpactEvent` gezählt |
| `BlockColors` | Die Zuordnung Block → Farbe liegt im privaten Feld `blockColors` (Map). Die Biom-Tönung umhüllt die Einträge per Reflection |
| `RenderLevelStageEvent` | Die Block-Stufen liefern keinen PoseStack, Tumbleweeds und Fata Morganas werden in `AFTER_PARTICLES` gezeichnet |
| GameTest-Server | Mock-Spieler ticken nicht und halten ihre Chunks nicht im Entity-Tick. Die Glutfürst-Tests erzwingen die Chunks der Test-Arena (`setChunkForced`) |
| Apotheosis 8.9.0 | Bosse tragen den Persistent-Data-Schlüssel `apoth.boss` (Minibosse `apoth.miniboss`). Apotheosis' eigenes Advancement-Prädikat prüft genau `getPersistentData().contains("apoth.boss")` |
| Iron's Spellbooks 3.16.4 | Tag `c:bosses` = `dead_king`, `fire_boss`. Beide würfeln zusätzlich Loottabellen pro Spieler (`*_per_player`), der Omen-Drop läuft deshalb über `LivingDropsEvent` statt über den Loot Modifier |
| NeoForge, Global Loot Modifier | `CommonHooks.modifyLoot` läuft in `LootTable.getRandomItems` (nicht für verschachtelte Tabellen) und setzt die Tabellen-ID. Lootr und YUNG gehen über denselben Weg. YUNG-Tabellen: z. B. `betterdeserttemples:chests/tomb_pharaoh`, `betterstrongholds:chests/treasure` |
| GameTest-Server | Lädt keine Datapack-Dimensionen (Vanilla baut die Testwelt mit leerer Dimensions-Registry). Arena-Tests laufen daher im Dev-Server über `/test runall` |
| Curios, Kopf | Slot `head` vorhanden (`data/curios/curios/slots/head.json`). Spieler bekommen ihn per `data/kataklysmen/curios/entities`, die Pollenmaske steht im Tag `curios:head` |
| Iron's Spellbooks, Natur | Effekt `irons_spellbooks:blight` und Schadenstyp `irons_spellbooks:nature_magic` vorhanden |
| GeckoLib 4.9.6 | `GeoEntityRenderer` übernimmt `LivingEntity.getScale()`: Das Wachsen des Urwuchses läuft über das Attribut `scale` |
| `sounds.json` | Eigene Sound-Events verweisen mit `"type": "event"` auf Vanilla-Events (Platzhalter ohne eigene Dateien) |
| NeoForge, Milch | `removeEffectsCuredBy` entfernt die Effekte in einer Schleife und löst je Effekt das Remove-Ereignis aus. Wer darin denselben Effekt noch einmal entfernt, bricht die Schleife ab (ConcurrentModificationException). Das Aufgaben-Framework merkt sich deshalb den Effekt, der gerade entfernt wird, und entfernt ihn beim Buffen-Erfolg nicht noch einmal (betraf auch Winterherz und Sturmauge) |
| NeoOrigins 2.2.44, Tageslicht | 13 Origins mit Tageslichtschaden (wie Abschnitt 5): Aktion `neoorigins:damage` mit Quelle `in_fire` plus `set_on_fire` alle 20 Ticks, Bedingung `exposed_to_sun` und nicht im Wasser. Enderite hat nur `modify_damage` ×1,5 in der Sonne |
| NeoOrigins 2.2.44, Nachtsicht | 29 Origins: abyssal, arachnid, automaton, blazeling, caveborn, cinderborn, class_fisher, class_scout, darkness_mage, dwarf, enderite, feline, kraken, merling, necromancer, phantom, piglin, revenant, sculkborn, siren, sporeling, strider, sylvan, umbral, vampire, voidwalker, warden, water_mage, wraith |
| Iron's Spellbooks, Heilig und Eldritch | Schadenstypen `irons_spellbooks:holy_magic` und `eldritch_magic` vorhanden, `sunbeam` und `guiding_bolt` gehören zur Schule Heilig |
| Vanilla-Leuchtpfeil | `SpectralArrow` gibt Glowing, das ist ein neutraler Effekt und zählt nicht als Debuff. Der Lichtschlinger zählt deshalb den Treffer des Spektralpfeils |
| NeoForge, Himmel und Licht | `RegisterDimensionSpecialEffectsEvent.register` überschreibt die Effekte von `minecraft:overworld` (nur Iron's registriert eigene, für seine `pocket_dimension`). `renderSky` und `renderClouds` können Vanilla ersetzen. `adjustLightmapColors` läuft nach Himmels- und Blocklicht, vor Nachtsicht, Darkness und Gamma |
| NeoForge, Schlafen | `CanPlayerSleepEvent` mit `setProblem`. NeoForge prüft vorher die Vanilla-Bedingungen und setzt dabei schon den Spawnpunkt (nicht bei Betten ohne Ausrichtung, deshalb setzt ihn der Mod zusätzlich). Am echten Tag meldet Vanilla „nur nachts“, der Mod ersetzt das in der Ewigen Nacht durch die eigene Meldung |
| Sodium | Baut Chunk-Geometrie in mehreren Threads. Alles, was `getQuads` oder Blockfarben liest, muss thread-sicher sein (Absturz im ersten Spieltest, behoben mit `ConcurrentHashMap` und `volatile`) |
| GameTest-Server | `Level.isDay()` und das Himmelslicht folgen einer neuen Tageszeit oder einem neuen Block erst im nächsten Tick (`updateSkyBrightness`, Licht-Engine) |
| Complementary r5.10 mit Euphoria Patches 1.11.2 | Optionen `NIGHT_STAR_AMOUNT` (0 = aus, Standard 2) und `SUN_MOON_STYLE_DEFINE` (−1 nach Stil, 1 Reimagined, 2 Unbound, 3 Unbound kleiner; Reimagined-Pack nach Stil = 1, Unbound-Pack = 2), Menü „Atmosphere“ bzw. „Atmosphere → Sun / Moon“, nur englisch. Himmel, Sterne und berechnete Sonne und Mond in `gbuffers_skybasic`, der Textur-Mond (Stil 1) in `gbuffers_skytextured`. Iris 1.8.14 speichert die Werte in `shaderpacks/<Pack>.txt` |
| GameTest-Server | Ecliptic Seasons bremst Feldfrüchte außerhalb ihrer Jahreszeit. Wachstums-Tests stellen den Kalender kurz in den Frühling |
| GameTest-Server | Erzwungene Chunks an den zufälligen Testpositionen brauchen manchmal einige Ticks bis zum Entity-Tick. Die Boss-Tests warten darauf. `onEachTick` legt einen Eintrag je Tick an und darf nicht aus einem Callback heraus aufgerufen werden |

### Noch im Spiel zu testen
| Prüfpunkt | Ausweichlösung |
|---|---|
| Omen in Lootr-Truhen und von echten Apotheosis- und Iron's-Bossen | Chancen und Truhenliste in der Config |
| Event-Materialien: Menge im Spiel (Drop-Chance, Boss-Beute), Rezepte im Rezeptbuch und mit JEI/EMI | Werte in der Config |
| Globales `isRaining()` beim Event-Wetter, Kolonisten gehen heim | Regen-Flag selbst setzen, sonst Mixin |
| Event-Wetter nach Absturz, Neustart, Schlafen (Abschnitt 8) | Keine, muss funktionieren |
| Ecliptic Seasons erzeugt im Event kein eigenes Wetter, das gegen den Mod arbeitet | Abgleich häufiger ausführen, sonst Mixin |
| Immersive Weathering (`config/immersive_weathering-common.toml`, `block_growths = true`) bei Event-Wetter | Nur eingreifen, wenn es großflächig Blöcke verändert |
| Texturvarianten mit Ecliptic Seasons und Sodium, auch in DH-LODs | Nur bei Konflikt abschalten, Fern-Nebel kaschiert |
| NeoForge `LivingShieldBlockEvent` und `MobEffectEvent.Added` für die Aufgaben | Block und Debuff-Treffer über Schadens- bzw. Effekt-Zustand abfragen |
| Nahkampf und Fernkampf über die direkte Schadensquelle unterscheiden | Abstand zum Treffer: höchstens `nahkampfMaxAbstand` = Nahkampf, mindestens `fernkampfMinAbstand` = Fernkampf |
| Feuer-Treffer und Leuchtpfeil als Debuff-Treffer erkennbar | Eigene Liste von Items und Zaubern als Tag |
| Tod in der Arena mit Corpse, Corpse-Curios-Compat und Rucksäcken | Eigene Sicherung vor deren Handlern |
| Blitzlanze mit Schild blocken (`LivingShieldBlockEvent` mit Quelle in Richtung Boss) | Schild in Blickrichtung und Ziel prüfen, sonst nur Iron's `enchanted_ward` |
| Sturm-Amulett gegen Regenschaden der Origins (im GameTest-Server regnet es am Testort nicht) | Keine, Logik ist einfach |
| Böen auf dem Client (Elytra, Origins-Flug), Sturmauge und Wrackfeld, Visuals mit und ohne Shader | Werte in der Config |
| Ewiger Winter auf dem Client: Schnee, Wind mit Richtung, Nebel, Frost-Rand, Sprintsperre, DH-Fernnebel, mit und ohne Shader | Werte in der Config, Nebel-Ziel in `WinterClient` |
| Zauber verpuffen und Feuer-Zauber wärmen (Iron's Spellbooks) | Keine, Logik ist einfach |
| Fellkleidung aus Meadow und warme Mahlzeiten (Farmer's Delight; im GameTest-Server nicht installiert) | Tags anpassen |
| Winterherz in der echten Arena: Säulen schmelzen mit Feuerpfeilen und `firebolt`, Becken mit Feuerstein entzünden, Splitter-Reihenfolge erkennbar | Werte in der Config |
| Aschesommer auf dem Client: Flimmern, Asche, Dampf, Tumbleweeds, Fata Morgana, Nebel, DH-Fernnebel, mit und ohne Shader | Werte in `AscheClient` |
| Biom-Tönung mit Sodium | Tönung abschalten, Nebel und Filter tragen die Stimmung |
| Getränke aus Brewery, Herbal Brews und Farmer's Delight in `kuehlend` und `alkohol` (im GameTest-Server nicht installiert) | Tags anpassen |
| Glutfürst in der echten Arena: Eis-Plattformen und Obsidian auf Lava, Schneebälle und `ray_of_frost` gegen den Panzer, Sprünge zwischen den Ebenen | Werte in der Config |
| Wucherung auf dem Client: Sporen, Leuchtpartikel, Pollenschleier, Blüte am Horizont, Nebel, DH-Fernnebel, Sättigung, mit und ohne Shader | Werte in `WucherungClient` |
| Ranken im Gelände (Hänge, Wald, Dörfer), Pollenmaske im Curios-Menü, Räucherwerk | Werte in der Config |
| Ewige Nacht mit Shader: Dunkel-Filter mit den Empfehlungen aus `shader-empfehlungen.md`, Versuch `nachtHimmelMitShader` | Dunkel-Filter stärker |
| Ewige Nacht auf dem Client: Himmel ohne Sterne und Mond, Mindest-Helligkeit, Finsternis, Lichtpunkt am Himmel, Schatten am Rand und am Boden, Geräusche, DH-Fernnebel, mit Sodium, mit und ohne Shader, mit LambDynamicLights | Werte in der Config (`nachtHelligkeit`, `nachtSicht`, `finsternisLicht`) und in `NachtClient` |
| Tageslichtschaden der echten NeoOrigins in der Ewigen Nacht, Schlafen im Bett | Eingriff in die NeoOrigins-Bedingung `exposed_to_sun` mit festgehaltener Version |
| Spawner im Gelände und um Kolonien | Werte in der Config |
| Lichtschlinger in der echten Arena: Altäre mit Fackeln neu entzünden, Leuchtpfeile, `sunbeam` und `guiding_bolt` gegen die Schattenhaut, Nachtsicht-Trank und `cleanse`, Schattenhände im Nahkampf, Kern in Phase 3, Eldritch-Resistenz | Werte in der Config |
| Urwuchs in der echten Arena: Knoten mit Feuer und Pfeilen kappen, Gift-Wurftränke und `blight` gegen den Rindenpanzer, `cleanse` beim Wurzelnetz, Natur-Resistenz, Dornenzonen, Setzlinge | Werte in der Config |

## 13. Tests und Abnahme

- **Distant Horizons:** Event starten, weit weg fliegen, Event beenden, Chunks neu laden: Im DH-Bereich dürfen keine flächigen Event-Reste zurückbleiben. Dazu Serverneustart mitten im Event.
- **Shader-Matrix:** ohne Shader, Complementary Reimagined, Complementary Unbound (beide mit Euphoria Patches), jeweils mit DH. Pro Event: Ruhe, Sturm, Übergang.
- **Leistung:** Starkregen und Schneesturm testen, Wetter von Ecliptic Seasons darf nicht dagegen arbeiten.
- **Neustart und Absturz:** Zustand bleibt erhalten, Arena-Reste werden beim Start gelöscht. Serverprozess mitten im Sturm hart beenden: Nach dem Start läuft das Wetter wieder und die Jahreszeit steht. Nach dem Event-Ende, auch nach einem Absturz währenddessen, gilt wieder das normale Ecliptic-Wetter.
- **Origins:** Stichproben je Gruppe aus der Tabelle in Abschnitt 5.
- **Corpse-Mod:** Tod in der Arena.
- **Kolonien:** Schutzraum, Wetterverhalten, Feldwachstum.
- **Gruppengrößen:** Jeden Boss mit 1, 2, 3, 4, 5 und 7 Spielern testen. Solo bekommt nur Basisangriffe, ab 2 Spielern kommt je Spieler eine Stufe dazu, ab 6 Spielern darf es keine neuen Angriffe mehr geben.
- **Solo-Machbarkeit:** Ein geübter Spieler muss jede Stufe (auch Stufe 5 mit allen fünf Aufgaben) allein knapp schaffen können, durch schnelles Wechseln der Ausrüstung. Mit passender Gruppe muss es deutlich entspannter werden.
- **Teilnehmerzahl:** Das Beispiel aus 16.1 testen: Spieler 1 drin, 2 und 3 kommen, 1 stirbt, 4 kommt. Der Boss muss die Stärke für 4 Teilnehmer haben, die Koop-Angriffe bis Stufe 4 sind aktiv und müssen mit den 3 Lebenden lösbar bleiben. Teilnehmer, die sterben, die Arena verlassen oder neu einloggen, dürfen N nicht senken und nicht doppelt zählen.
  - *Umsetzung:* Das Beispiel prüft der GameTest `teilnehmer` (N, Stufe, Ziele nur auf Lebende), Tod und Rückkehr in der echten Arena der optionale Test `arena`. Die Lösbarkeit mit 3 Lebenden bleibt ein Test im Spiel.
- **Aufgaben-Erkennung:** Jede Aufgabe aus 16.3 einzeln testen. Nahkampf und Fernkampf dürfen sich nicht überschneiden, und die Nahkampf-Stellen müssen in der Gefahrenzone des Bosses erreichbar bleiben.
  - *Umsetzung:* Die Aufgaben prüfen die Kampf-Tests der Bosse einzeln, die Trennung von Nah- und Fernkampf der GameTest `abstand`. Ob die Nahkampf-Stellen erreichbar sind, bleibt ein Test im Spiel.
- **Mit und ohne Iron's Spellbooks:** Jede Aufgabe muss auch mit Vanilla-Mitteln lösbar sein.

## 14. Umsetzungsreihenfolge

| Meilenstein | Inhalt | Abnahme |
|---|---|---|
| M1 Grundgerüst | Mod-Gerüst, `SavedData`-Zustand mit Timern (Online-Zeit), Config, Admin-Befehle, Omen-Logik (Platzhalter-Items), Kalender-Festhalten und Wettersteuerung mit Schutzschicht und Wiederherstellung, Prototyp der Texturvarianten, Stärke-Regler und Netzwerk-Sync, Debuff-Framework mit HUD, Origin-Faktoren, Kolonie-Abfrage, Arena-Dimension mit Riss, Slots und Aufräumen beim Start, Skalierungs- und Koop-Framework (Spielerzahl, Stufen, fünf Aufgaben, Abschnitt 16) | `/kataklysmen start` läuft durch alle Zustände, nach Neustart stimmt der Zustand, die Arena-Dimension ist danach leer, die Jahreszeit bleibt bis zum Ende stehen, das Wetter übersteht einen Absturz |
| M2 Sturmfront | Wetter, `visualOnly`-Blitze, Aufgeladen, Böen, Sturm-Amulett, Hinweise, Visuals, Boss Das Sturmauge | Tests aus Abschnitt 13 für dieses Event bestanden |
| M3 Ewiger Winter | Unterkühlung, Gegenmittel, Kolonie-Wachstum, Visuals mit DH-Nebel, Boss Das Winterherz | wie M2 |
| M4 Aschesommer | Hitzschlag, Brackwasser, Asche-Textur, Tumbleweeds, Fata Morgana, Boss Der Glutfürst | wie M2 |
| M5 Wucherung | Ranken-Entities, Pollen, Ranken-Textur, Sporen, Boss Der Urwuchs | wie M2 |
| M6 Ewige Nacht | Himmels-Renderer, Spawner, Schlaflos, Tageslichtschaden-Unterdrückung, Shader-Fallback, Boss Der Lichtschlinger | wie M2 |
| M7 Nachhall | Formen und Buffs aus Abschnitt 15, erst wenn Nachhall angebunden wird | getrennt abgestimmt |

Jeder Boss-Meilenstein (M2–M6) enthält Modell, Phasen, Basisangriffe und die Koop-Angriffe des Bosses aus Abschnitt 17.

## 15. Interaktion mit Nachhall

**Stand:** Wird nur vorgesehen, die Umsetzung kommt später. Kataklysmen bietet von Anfang an eine kleine Schnittstelle (aktives Event, Phase, Arena-Dimension), damit Nachhall ohne Umbau andocken kann. Kataklysmen hängt nicht von Nachhall ab. Anpassungen an bestehenden Nachhall-Mechaniken bleiben vorerst draußen.
- *Umsetzung (2026-12-14):* Die Schnittstelle ist für andere Mods erweitert (Zustand, Ereignisse bei Phasen- und Pulswechsel und am Ende, Event-Mob-Tags), siehe `SCHNITTSTELLE.md`. Die drei Abfragen für Nachhall bleiben unverändert.

### Prinzip
Ein Kataklysmus **verstärkt einen Nachhall-Wächter** und gibt ihm neue Moves, nicht nur höhere Werte.
- Die Kataklysmus-Form gilt nur im Bosskampf (nichts verrät die Stalking-Stufe). Ein Wächter, der schon vor dem Event gestalkt hat, wechselt im Event in die neue Form.
- Die Form gibt es nur für **ungereinigte** Wächter. Der Drop gehört nur dem gejagten Spieler.
- **Rückrichtung:** Mit dem Sieg über den Kataklysmus-Boss kehrt der Wächter in seine Basisversion zurück (auch bei Ende im Fallback, weil die Form nur im Event existiert). Die Stalking-Stufe regelt Nachhall.
- Nachhall-Kämpfe finden in der Oberwelt statt, daher gilt auch hier die Regel aus Abschnitt 2: Gelände-Moves sind Effektzonen. In der Arena-Dimension greift kein Stalker an.

### Zuordnung und Formen
| Wächter | Event | Form | Moves | Lösung | Drop |
|---|---|---|---|---|---|
| Großer Kupfergolem | Sturmfront | Der Geladene | **Kettenblitz** (springt von Spieler zu Spieler), **Magnetpuls** (zieht Metallrüstung und Waffen an), **Entladung** (Rundumschlag, danach kurz erschöpft). Blitze in der Nähe laden ihn auf, voll aufgeladen wird er zum Blitzgolem. | Blitzableiter, Holz oder Leder tragen, ihn bewusst überladen | **Sturmkern**, speichert Blitzschläge |
| Naturgeist | Wucherung | Der Erwachte Hirsch | **Rufen der Wurzeln** (Wurzel-Entities halten Spieler fest), **Blütennebel** (Orientierungsverlust), **Hirschrudel** (Geisterhirsche, die man nur ablenken kann). Je mehr Pflanzen um ihn stehen, desto größer werden Geweih und Reichweite (Blöcke im Radius zählen, Ergebnis zwischenspeichern). | Fläche abbrennen oder Schneisen schlagen, ihn in karges Gelände ziehen (Spieleraktionen) | **Herz des Waldes**, stärkt Pflanzen und Tiere (u. a. zusätzliche Wachstums-Ticks im Kolonie-Gebiet) |
| Mumie | Aschesommer | Der Sandkönig | **Sandsturm** (Sicht weg, Sand wird geschleudert), **Sandgruben** (Effektzonen: verlangsamen, ziehen nach unten, Sprung gesperrt), **Skarabäenschwarm** (Mehrfachziele), **Brennende Bandagen** (Nahkämpfer fangen Feuer, Wasser löscht und schwächt ihn) | Wasser, das im Aschesommer knapp ist, Vorsorge zahlt sich aus | **Sandkönigs Siegel**, Schutz gegen Hitze und Sand |
| Steinwächter | Ewiger Winter | Der Eisstatuen-Wächter | **Eisblick** (wer ihn zu lange ansieht, friert ein; Blickrichtung wird wie beim Enderman geprüft), **Schneegestöber** (Sicht weg), **Eisstatuen** (friert Mitspieler ein, andere befreien sie) | Gruppen schauen in verschiedene Richtungen, Feuer taut ihn auf und macht ihn kurz angreifbar | **Frostherz-Splitter**, friert Gegner in der Nähe ein, Kälteschutz |
| Glockenwächter | Ewige Nacht | Der Verlöschende | **Die Glocke läutet** (lockt Nebel und Mobs, Wasser nur als Effektzone), **Das Licht erlischt** (pulsierender Darkness-Effekt im Radius plus Client-Nebel, nur seine Laterne bleibt sichtbar, es werden keine Fackeln entfernt), **Schiffbruch** (Strudel als Effektzone mit Sog hält Spieler fest) | Eigene Lichtquellen mitbringen und verteidigen, seine Laterne gezielt zerstören | **Wächterlaterne**, leuchtet und zeigt Gefahren an |

### Gereinigte Wächter geben Buffs im passenden Event
Fähigkeiten statt reiner Zahlen, nur im passenden Event wirksam.

| Gereinigt | Event | Wirkung |
|---|---|---|
| Kupfergolem | Sturmfront | **Blitzableiter:** fängt Event-Blitze an der Basis ab, Item gibt einmaligen Blitzschutz |
| Naturgeist | Wucherung | **Waldhüter:** Wurzeln und Ranken greifen nicht an, Pollen schaden nicht (nahe Altar) |
| Mumie | Aschesommer | **Balsam der Wüste:** weniger Schaden durch Sandgruben und Hitze, Wasser aus Sand ziehen |
| Steinwächter | Ewiger Winter | **Steinwärme:** Statue speichert Wärme und gibt sie ab |
| Glockenwächter | Ewige Nacht | **Leuchtfeuer:** zeigt die Richtung zum Riss, schützt vor dem Erlöschen |

Lebt der gereinigte Wächter als Verbündeter, kann er zusätzlich aktiv helfen (z. B. Kupfergolem als Wache in der Sturmfront, Naturgeist beruhigt die Wucherung um die Basis).

## 16. Boss-Skalierung und Aufgaben

Die Bosse skalieren mit der Zahl der Spieler, die am Kampf teilgenommen haben. Bis zur Obergrenze `koopMaxSpieler` (Startwert 5) bekommen sie zusätzlich **Koop-Angriffe**, die mehrere Aufgaben nahezu gleichzeitig verlangen. Darüber hinaus steigen nur noch die Werte.

**Keine festen Rollen:** Es gibt keine Klassen wie Tank oder Heiler. Jeder Spieler kann jede der fünf Aufgaben (Abschnitt 16.3) übernehmen und beliebig wechseln. Ein sehr guter Spieler soll jede Stufe theoretisch allein durch schnelles Wechseln schaffen können, eine zu kleine Gruppe ebenso. Eine passende Gruppe verteilt die Aufgaben und hat es dadurch leichter, muss aber nicht mehr leisten.

### 16.1 Teilnehmerzahl N
- N ist die Zahl der **verschiedenen Spieler, die an diesem Kampf teilgenommen haben**, also die Arena betreten haben, seit der Kampf läuft. Jeder neue Spieler erhöht N sofort und dauerhaft. Tod, Verlassen der Arena und Logout senken N nicht, ein zurückkehrender Spieler zählt nicht doppelt (Erkennung über die Spieler-UUID).
- **Beispiel:** Spieler 1 ist drin, Spieler 2 und 3 kommen dazu, Spieler 1 stirbt, Spieler 4 kommt dazu. Dann ist N = 4, und der Boss hat die Stärke wie gegen 4 Spieler, obwohl nur 3 leben.
- Spieler im Zuschauermodus, Beschwörungen (z. B. Iron's `summon_*`, `raise_dead`), Tiere und die Setzlinge des Urwuchses zählen nicht.
- Ein zurückgesetzter Kampf (Abschnitt 6, „Kampf ohne Sieg“) leert die Teilnehmerliste. Der neue Versuch beginnt wieder bei N = 0.
- Das Leben des Bosses bleibt bei einem steigenden N prozentual gleich, der absolute Wert steigt mit. Umsetzung: Vanilla deckelt `max_health` bei 1024, deshalb bleibt das Maximalleben beim Basiswert und der Boss teilt eingehenden Schaden durch den Lebensfaktor. Die Wirkung ist dieselbe. Neue Angriffsstufen gelten ab der nächsten Angriffsauswahl, nie mitten in einem Angriff.
- Solo (N = 1): nur Basisangriffe, vollständig allein lösbar.
- Werte und freigeschaltete Angriffsstufen richten sich nach N. Stufen und Anforderungen der Koop-Angriffe bleiben auch dann bei N, wenn Spieler ausfallen. Die Lebenden müssen die Aufgaben dann mit weniger Händen schaffen. Es gibt keine Pause der Koop-Angriffe und keine längeren Zeitfenster für kleine Gruppen.

### 16.2 Werte und Angriffsstufen
| Teilnehmer N | Angriffe | Werte |
|---|---|---|
| 1 | Basisangriffe (höchstens eine Aufgabe zugleich) | Basis |
| 2 | + Koop-Angriff Stufe 2 (2 Aufgaben) | Leben und Schaden steigen |
| 3 | + Koop-Angriff Stufe 3 (3 Aufgaben) | Leben und Schaden steigen |
| 4 | + Koop-Angriff Stufe 4 (4 von 5 Aufgaben) | Leben und Schaden steigen |
| 5 (`koopMaxSpieler`) | + Koop-Angriff Stufe 5 (alle 5 Aufgaben) | Leben und Schaden steigen |
| mehr als 5 | keine neuen Angriffe, Zahl der Ziele und Anforderungen bleibt wie bei 5 | nur Leben und Schaden steigen, das Leben schwächer als bis 5 |

- **Leben** = Basis × (1 + `bossLebenProSpieler` × (min(N, `koopMaxSpieler`) − 1) + `bossLebenProSpielerUeberKoopMax` × max(0, N − `koopMaxSpieler`))
- **Schaden** = Basis × min(1 + `bossSchadenProSpieler` × (N − 1), `bossSchadenMaxFaktor`)
- Koop-Angriff Stufe k ist aktiv, wenn min(N, `koopMaxSpieler`) ≥ k. Aktive Koop-Angriffe sind in jeder Phase Teil der Angriffsrotation, die Phasen ändern nur die Gewichtung.
- Die Angriffe dürfen dicht aufeinanderfolgen. Es gibt keine vorgeschriebene Pause zwischen zwei Angriffen, der Druck entsteht aus der Abfolge. Nur nach einem Phasenwechsel gibt es eine kurze Atempause (`phasenPauseSekunden`).
- Mehrfachziel-Angriffe wählen höchstens min(lebende Spieler, `koopMaxSpieler`) Ziele.
- *Umsetzung (2026-12-24), Auswahl der Angriffe:* Der Boss wählt nach Entfernung und Ebene seines Ziels. Was lange nicht kam, wird wahrscheinlicher, ebenso Angriffe, mit denen er den Ort oder die Ebene wechselt, je länger er am selben Fleck kämpft. Koop-Angriffe kommen in einer Gruppe dadurch zuverlässig, und die einzelne Fernkampf-Aufgabe beginnt nur, wenn jemand den Boss sieht.
- *Umsetzung (2026-12-24), Bewegung und Ebenen:* Alle Bosse folgen den Spielern auf jede Ebene. Eine Zone, eine Welle oder ein Schlag trifft nur die Ebene, auf der das Zeichen liegt. Bei gerichteten Angriffen dreht sich der Boss nicht mehr mit.
- *Umsetzung (2026-12-25), Stärke:* Leben, Schaden und Rüstung richten sich nach den Erstgeborenen aus „Wesen der Fremde“ (Leben 2200 bis 2700, Schaden 36 bis 42, Rüstung 10 bis 14 für einen Spieler in der untersten Weltstufe). Wie dort steigen sie mit der Weltstufe von Apotheosis: Leben ×1 / 2,43 / 6 / 14,6 / 32,4, Schaden ×1 / 1,36 / 2,07 / 3,14 / 5,29, ab der dritten Stufe dazu Rüstungsdurchschlag. Die Rechnung nach der Teilnehmerzahl oben kommt dazu.
- *Umsetzung (2026-12-26), sehr starke Ausrüstung:* Leben allein macht einen Boss nicht schwer, weil Apotheosis Schaden als Anteil am aktuellen Leben kennt. Deshalb gelten je Weltstufe eine Mindestdauer, kürzere Pausen, ein Einschlag gegen Stehenbleiben, ein Mindestschaden je Treffer und eine Grenze für Heilung nach einem Treffer. Dazu setzt der Boss mit weißen Kreisen nach, und Effekte, die ohne Treffer töten („Executing“), wirken nicht. Ziel: Wer nur dasteht, verliert mit jeder Ausrüstung, wer ausweicht, kann gewinnen.
- *Umsetzung (2026-12-25), Finale:* Jeder Boss hat in Phase 3 einen Angriff auf die ganze Arena mit sicheren Stellen, frühestens alle 45 Sekunden. Danach ist er kurz verwundbar. Wer das Zeichen nicht mindestens 12 Ticks sehen konnte, bleibt verschont.

### 16.3 Aufgaben
Es gibt fünf Aufgaben. Jede Aufgabe ergibt sich aus der Aktion, die der Boss verlangt, nicht aus Klasse oder Ausrüstung.

| Aufgabe | Was der Boss verlangt | Vanilla | Iron's Spellbooks (zusätzlich) | Erkennung |
|---|---|---|---|---|
| **Blocken** | Wuchtangriff auf einen markierten Spieler, vorher Warnung und Markierung. Ohne Abwehr trifft die Gruppe Splash-Schaden. | Mit Schild blocken | `shield`, `fortify`, `oakskin` (Effekt `enchanted_ward`) | Schild-Block-Event, bzw. Effekt auf dem Ziel im Moment des Treffers |
| **Debuffen** | Der Boss baut einen Schutzwert (Panzer) auf, auch in Phasen, in denen er sonst keinen trägt. Passende Treffer im Zeitfenster senken ihn, bei 0 ist der Boss kurz verwundbar. Die Art des Treffers gibt der Boss vor (Abschnitt 17). | Wurftränke (Verlangsamung, Schwäche, Gift), Feuer-Treffer, Schneebälle, Leuchtpfeil | `slow`, `root`, `arcane_shackle`, `blight`, `frostbite`, `ray_of_frost`, `icicle`, `sunbeam` (Effekte `slowed`, `chilled`, `blight`, `frostbite`) | Effekt-Event auf dem Boss, bzw. Schadenstyp oder Zauberschule des Treffers |
| **Buffen** | Ein Spieler oder die Gruppe braucht einen Buff, eine Reinigung oder eine Befreiung, vor oder nach dem Treffer. Auch auf sich selbst wirkbar. | Tränke, Nahrung, Befreien per Interaktion | `heal`, `greater_heal`, `healing_circle`, `cleanse`, `blessing_of_life`, `fortify`, `oakskin` | Heil-Event, entfernter Debuff, aktiver Buff im Moment des Treffers, Interaktion |
| **Fernkampf** | Ein Schwachpunkt öffnet sich kurz, nur Distanztreffer wirken. | Bogen, Armbrust, Dreizack | Projektil- und Strahlzauber (z. B. `magic_missile`, `firebolt`, `icicle`, `lightning_lance`, `guiding_bolt`, `magic_arrow`) | Treffer aus mindestens `fernkampfMinAbstand` zum Boss, gilt für Pfeile und Zauber gleich |
| **Nahkampf** | Eine Stelle am Boss liegt kurz frei, meist in Bodennähe und immer in der Gefahrenzone des Bosses (Frost, Hitze, Ladung). Nur Treffer aus der Nähe wirken. | Alle Nahkampfwaffen (auch der Streitkolben) | Nahkampfwaffen aus dem Pack | Nahkampfschaden (direkte Quelle ist der Spieler, kein Projektil, kein Fernzauber) aus höchstens `nahkampfMaxAbstand` |

**Regeln**
- Jede Aufgabe ist mit Vanilla-Mitteln lösbar, Iron's Spellbooks bietet nur zusätzliche Wege.
- **Basisangriffe** stellen höchstens eine Aufgabe zugleich. So lernt jeder die Aufgaben einzeln kennen, auch solo.
- Ein **Koop-Angriff der Stufe k** stellt k verschiedene Aufgaben **gestaffelt, nahezu gleichzeitig**. Der Versatz zwischen den Aufgaben sinkt mit der Stufe (`aufgabeVersatz` je Stufe, Platzhalter). Stufe 5 stellt alle fünf Aufgaben.
- **Zeitfenster:** Eine Aufgabe zählt nur im markierten Fenster (der Telegraph leuchtet). Liegt ein Schwachpunkt in einer Phase dauerhaft frei (z. B. der Kern des Winterherzens in Phase 2), macht ein Treffer außerhalb des Fensters nur normalen Schaden und erfüllt keine Aufgabe.
- **Solo-Machbarkeit:** Die Zeitfenster sind so bemessen, dass ein sehr guter Spieler jede Stufe allein durch schnelles Wechseln schafft. Dazu zählt, dass Bogen und Schild nicht gleichzeitig nutzbar sind (der Bogen in der Haupthand hat Vorrang) und ein Bogen rund eine Sekunde zum Spannen braucht. Es gibt keinen Fenster-Bonus für kleine Gruppen.
- **Zielwahl:** Das Ziel von Blocken und Buffen rotiert unter den lebenden Spielern. Derselbe Spieler wird nicht zweimal hintereinander gewählt, solange mehrere leben. Es entsteht dadurch kein fester Tank.
- **Anforderungen** (Zahl der Treffer, Debuff-Stapel, Befreiungen) richten sich nach der Stufe, nicht nach den lebenden Spielern.
- **Telegraph** (gleiche Form bei allen Bossen, Farbe passend zum Boss):
  - Blocken: roter Ring am Boden und Marker über dem Ziel.
  - Fernkampf: leuchtender, pulsierender Schwachpunkt mit hohem Ton.
  - Nahkampf: pulsierender Ring am Boden an der freien Stelle, in Farbe und Form vom Fernkampf-Leuchten getrennt.
  - Debuffen: sichtbarer Panzer am Boss, der bei Treffern bricht, dazu eine Anzeige des Schutzwerts.
  - Buffen: Symbol und Fortschrittsring über dem Betroffenen.
- Spieler über `koopMaxSpieler` hinaus sind frei und machen Schaden.
- Beschwörungen und Tiere dürfen Aggro ziehen, ersetzen aber keine Aufgabe: Block, Treffer, Debuff und Heilung müssen von Spielern kommen.
- Misserfolg bedeutet Gruppenschaden und Debuff-Stufen, nie einen sofortigen Tod.
- *Umsetzung (2026-12-24):* Ein Treffer nimmt dem Boss höchstens `trefferMaxAnteil` (5 %) seines Lebens und nie mehr als bis zur nächsten Phase. Auch die stärkste Ausrüstung überspringt so keine Phase.
- *Umsetzung (2026-12-25):* Die Grenze ist jetzt 2 % (`trefferHoechstAnteil`), wie bei den Erstgeborenen.
- *Umsetzung (2026-12-25), Lagen:* Liegen Zeichen übereinander, liegt Violett unten, Weiß und Rot darüber, Grün obenauf.
- *Umsetzung (2026-12-24):* Einheitliche Warnfarben bei allen Bossen: **Weiß** normaler Angriff (aus der Fläche gehen), **Rot** schwerer Treffer (auch der Ring beim Blocken), **Violett** Angriff mit eigener Regel (Sog, Dunkelheit, Leiden eines Mitspielers), **Grün** Gelegenheit für den Nahkampf.
- *Umsetzung (2026-12-24), Warnzeichen:* Kreis, Ring, Kegel, Streifen und Welle zeichnet der Client selbst auf den Boden, auch über Stufen. Die Fläche füllt sich bis zum Treffer. Vorher waren es Partikel auf einer einzigen Höhe. Ein Zeichen, das zum Boss gehört (Hitzezone des Aschenschmieds), wandert mit ihm.
- *Umsetzung (2026-12-24), Ziel einer Aufgabe:* Wer Ziel ist (Blocken, Buffen), trägt für alle sichtbar einen Kreis um die Füße und ein Zeichen über dem Kopf. Er selbst sieht unter dem Fadenkreuz, was hilft und wie viel Zeit bleibt. Beim Blocken zeigt ein zweiter Kreis die 6 Blöcke, in denen ein ungeblockter Treffer andere mitreißt.
- *Umsetzung (2026-12-24), Zeitgleich:* Ausholen, Schlag und Erholung sind eigene Teile jeder Animation. Der Server liest die Zeiten aus derselben Quelle wie das Bild (`data/kataklysmen/takte/`), der Schaden fällt also in dem Tick, in dem der Schlag im Bild ankommt.

### 16.4 Zauberschulen der Bosse
Das Konzept nutzt die Schulen von Iron's Spellbooks (Schule des Schadens über `SpellDamageEvent`). Genutzt werden `fire`, `ice`, `lightning`, `nature`, `eldritch` und `holy`.

| Boss | Schadensschule | Resistent | Schwach (`schuleSchwaeche`) |
|---|---|---|---|
| Das Winterherz | Eis | Eis | Feuer |
| Der Glutfürst | Feuer | Feuer | Eis |
| Das Sturmauge | Blitz | Blitz | Eis |
| Der Urwuchs | Natur | Natur | Feuer |
| Der Lichtschlinger | Eldritch | Eldritch | Heilig (wird von Licht geschwächt) |

## 17. Die Bosse im Detail

**Für alle Bosse**
- Alle Bosse sind GeckoLib-Entities. Modelle, Texturen und Sounds entstehen separat, bis dahin Platzhalter.
- Bewegliche Teile (Säulen, Wurzelknoten, Wolkenarme, Schattenhände, Altäre) sind eigene Entities. Sie gehören zum Boss, werden nicht gespeichert und enden mit dem Boss.
- Leuchtflächen in den Texturen halten Boss und Telegraphs auch in dunklen Arenen und mit Shadern lesbar.
- Phasenwechsel sind am Modell sichtbar (Textur und Leuchtflächen) und haben einen Sound-Akzent. Danach folgt eine kurze Atempause (`phasenPauseSekunden`).
- *Umsetzung (2026-12-24):* Auftritt, Phasenwechsel und Tod sind eigene Abschnitte mit Animation. Währenddessen greift der Boss nicht an und ist nicht angreifbar. Jeder Kampf wird für die Balance protokolliert (`logs/kataklysmen-kaempfe.log`).
- *Umsetzung (2026-12-24, Umbau der Bosse):* Alle fünf Modelle sind neu, nach dem Vorbild „Wesen der Fremde“: flächige Formen, wenige Töne, ein Gesicht, Gelenke, nachschwingende Teile. Je Boss 15 bis 30 Animationen mit 22 bis 42 bewegten Knochen (vorher 5 bis 6 mit 1 bis 7). Geschosse, Stacheln und Trümmer sind zu sehen und bestehen aus Vanilla-Blöcken. Die Notizen „Umsetzung (M2)“ bis „(M6)“ unten beschreiben den Stand davor, wo sie den neueren widersprechen, gelten die neueren.
- *Umsetzung (2026-12-24):* Anzeigenamen geändert: Der Glutfürst heißt **Der Aschenschmied** (Verwechslung mit den Fremdfürsten und dem Ember Sovereign), die Dornenranke **Wucherranke**. Ids, Config-Abschnitte und die Bezeichnungen in diesem Dokument bleiben.
- Die Event-Visuals aus Abschnitt 10 gelten im Kampf unverändert. Modell, Angriffseffekte und Telegraphs sind neu, eigene Himmels- oder Wetter-Effekte kommen nicht dazu.
- Pro Boss gibt es **Basisangriffe** (höchstens eine Aufgabe zugleich, Aufbau nach Phasen), fünf **Ausprägungen der Aufgaben** und vier **Koop-Angriffe** (Stufe 2 bis 5, Regeln in Abschnitt 16).

### 17.1 Das Winterherz (Gletscherfestung)
- **Schule:** Eis, resistent gegen Eis, schwach gegen Feuer.
- **Arena:** Runde Thronhalle mit vier Eckpfeilern und einem Ring aus Wärmebecken. Whitelist: keine, die Wärmebecken werden mit Feuerstein entzündet, nichts wird gebaut.
  - *Umsetzung (M3):* Wärmebecken sind Lagerfeuer. In einer eigenen Arena-Vorlage gilt jedes Lagerfeuer als Becken.
  - Feuerstein auf einem Lagerfeuer setzt nur den Zustand und keinen Block, deshalb greift die Bau-Regel nicht.
  - Ohne Vorlage baut der Mod einen Platzhalter: Eisboden mit Wand, 8 Becken im Ring, 4 Säulensockel.
  - *Umsetzung (2026-12-24, zweite Fassung):* Der **Gletscherdom**, ein langes Kirchenschiff, das der Gletscher aufgerissen hat. Höhen: Grotte in der Gletscherspalte (−6), Schiff und Seitenschiffe (1), Chor (3), Emporen und Lettner (7), Orgelempore (12). Wege sind eine Eistreppe, die Krypta, die Gletscherzunge, ein Schutthang, Treppen und Eisgeysire. Hinter dem Boss leuchtet die blaue Rosette im Chor.
  - Die acht Wärmebecken stehen auf vier Höhen, jede der vier Frostsäulen auf einer anderen.

**Aussehen**
- Ein schwebendes Herz aus blauem Gletschereis, etwa viermal so hoch wie ein Spieler. Um einen blassen, pulsierenden Kern liegt ein Rippenkäfig aus Eiskristallen. Darunter hängen gefrorene Adern wie Eiszapfen, die bis zum Boden reichen.
- Risse im Eis leuchten bei Treffern heller. Der Atem ist eine weiße Wolke.
- Phase 1: geschlossene Eishülle. Phase 2: Die Hülle bricht, der Kern liegt frei im Schneetreiben. Phase 3: Splitter kreisen um den Kern.
- Der Herzschlag gibt den Takt der Angriffe vor. Er wird mit sinkendem Leben langsamer und stolpert in Phase 3.

**Phasen und Basisangriffe**
- **Basisangriffe:** Eissplitter-Salven auf Spieler, ein Frostatem-Kegel.
- **Phase 1:** Vier Frostsäulen in den Ecken erzeugen Frostzonen, in denen die Unterkühlung steigt. Sie schmelzen nur durch Feuer (z. B. `firebolt`, Feuerpfeile). Jede geschmolzene Säule öffnet die Hülle ein Stück.
- **Phase 2:** Blizzard mit Böen (Sicht und Standfestigkeit). Die Wärmebecken am Rand erlöschen reihum. Wer außerhalb eines Beckens steht, kühlt schneller aus. Spieler entzünden die Becken mit Feuerstein neu.
- **Phase 3:** Der Kern zerbricht in Splitter, die in einer angezeigten Reihenfolge leuchten. Sie müssen kurz nacheinander zerstört werden, sonst fügen sie sich zusammen und heilen den Boss.
- *Umsetzung (2026-12-24):* Das Herz gleitet durch den ganzen Dom, am liebsten dorthin, wo sein Ziel steht.
  - Neue Angriffe: **Absturz** (es steigt auf, faltet sich zum Dorn und rammt sich beim Ziel in den Boden, danach steckt es kurz fest, die Schale steht offen: Zeit für den Nahkampf), **Eisstacheln** in einer Reihe zum Ziel (ab Phase 2 als Fächer, jeder wird höchstens einmal getroffen) und **Frostpuls** (eine Welle über seine Ebene, darüber springen).
  - *Umsetzung (2026-12-25):* Fünf weitere: **Krallen** (drei Hiebe mit den Rippen), **Zapfen** (Eiszapfen fallen herab, bleiben stecken und zerspringen kurz darauf), **Kiefer** (zwei Reihen Eiszähne schnappen zu), **Kranzhieb** (ab Phase 2, die Splitter fegen erst außen herum, dann schlagen sie innen ein) und **Frost** (Finale: Alles gefriert, sicher ist man an einem brennenden Wärmebecken). Die Kirche ist jetzt eine Kreuzkirche mit 10 Becken, in Phase 3 stürzt der Radleuchter.
  - Hinter Pfeilern ist man vor Frostatem und Böen geschützt.
  - Phase 2: Die Schale bricht, und der Boden über der Grotte stürzt ein. Phase 3: Die Fenster bersten.

**Aufgaben**

| Aufgabe | Ausprägung |
|---|---|
| Blocken | Frostlanze auf einen markierten Spieler |
| Debuffen | Die Eishülle schließt sich, Feuer-Treffer (Feuerpfeil, `firebolt`) schmelzen sie |
| Buffen | Ein Spieler ist eingefroren und braucht Wärme (warme Mahlzeit, Feuerresistenz-Trank, `cleanse`), auch auf sich selbst. Umsetzung: Effekt „Eingefroren“ (kein Laufen, kein Springen). Es zählen das Entfernen des Effekts (Milch, `cleanse`), ein Feuerresistenz-Trank und eine warme Mahlzeit |
| Fernkampf | Der Kern blitzt kurz auf |
| Nahkampf | Die Eisadern unter dem Herzen liegen frei und müssen zerschlagen werden (Frostzone) |

**Koop-Angriffe**

| Stufe | Angriff | Aufgaben | Ablauf |
|---|---|---|---|
| 2 | Frostlanze | Blocken + Fernkampf | Die Lanze zielt auf einen Markierten, kurz danach blitzt der Kern auf. |
| 3 | Frostfesseln | Buffen + Debuffen + Nahkampf | Ein Spieler wird eingefroren, die Eishülle schließt sich, die Eisadern unter dem Herzen liegen frei. |
| 4 | Eissturm | Blocken + Buffen + Fernkampf + Nahkampf | Lanze, Kälteimpuls (Wärme nötig), Kern und Eisadern gestaffelt im Blizzard. |
| 5 | Herzstillstand | alle fünf | Der Herzschlag setzt aus, alle fünf Ausprägungen kommen gestaffelt, zuletzt der Kern. |

### 17.2 Der Glutfürst (Vulkankrater)
- **Schule:** Feuer, resistent gegen Feuer, schwach gegen Eis. Ein Teil des Schadens ist magisch, damit Feuerimmunität (Origins) ihn nicht trivial macht.
- **Arena:** Basaltscheibe in der Mitte, Lavasee ringsum. Whitelist: Eis und Wasser (Plattformen, Wasser verwandelt Lava in Obsidian).
  - *Umsetzung (M4):* Ohne Vorlage baut der Mod einen Platzhalter: eine Scheibe aus geglättetem Basalt (r = 15) mit 6 Sektoren für die Lavaschübe und 6 Inseln aus poliertem Schwarzstein auf 0,6 r, dazu Lavasee und Schwarzstein-Wand.
  - *Umsetzung (2026-12-24, zweite Fassung):* Die **Riesengießerei**, eine geborstene Werkhalle im Lavasee. Höhen: Hallenboden aus neun Platten mit offenen Lavarinnen, Gussblöcke (1 höher), zwei Ladebühnen (3), der Riesenamboss (4), vier Ecktürme mit Laufstegen und Kranbrücke (7). Dampfdüsen werfen nach oben. Hinter dem Boss glüht das Maul der Esse.
  - Die Regel ist leicht zu sehen: Auf Bodenhöhe brennt es, alles darüber ist sicher. Ein Lavaschub verwandelt jeden Block aus dem Tag `kataklysmen:lavaboden`, danach kommt genau der Block zurück, der dort lag. Eis und Obsidian der Spieler bleiben.

**Aussehen**
- Ein Riese in Königsgestalt aus erkaltender Schlacke und Basalt. Er trägt eine Krone aus Lavazacken und Schulterplatten aus Obsidian, in den Fugen glüht Magma. Seine Waffe ist ein Schlackenhammer.
- Der **Schlackenpanzer** besteht aus sichtbaren Platten, die bei Kälte-Treffern zischend abplatzen. Er ist zugleich die Anzeige des Schutzwerts.
- Wo Wasser oder Eis ihn berührt, steigt Dampf auf. Ein Mantel aus Rauch und Asche umgibt ihn.
- Mit sinkendem Leben werden die Fugen heller. In Phase 3 ist der Panzer weg und der Körper glüht weiß-orange.

**Phasen und Basisangriffe**
- **Basisangriffe:** Lavabälle (landen als Feuerzone), eine Magmawelle über den Boden (überspringen), Hammerschlag.
- **Phase 1:** Der Boden steigt in Zonen zu Lava auf, jeweils mit Warnung durch glühende Risse. Spieler bauen Plattformen aus Eis und verwandeln Lava mit Wasser in Obsidian.
- **Phase 2:** Schnellere Schübe, es bleiben nur Inseln. Der Boss steht in einer Hitzezone, in der Nahkämpfer Schutz brauchen.
- **Phase 3:** Der Panzer ist weg, der Boss springt zwischen den Inseln.

**Aufgaben**

| Aufgabe | Ausprägung |
|---|---|
| Blocken | Schlackenhieb mit dem Hammer auf einen markierten Spieler |
| Debuffen | Der Schlackenpanzer bricht durch Kälte-Treffer (Wurftrank der Verlangsamung, Schneebälle, `ray_of_frost`, `frostbite`) |
| Buffen | Hitzewelle: Ohne Hitzeschutz (Feuerresistenz-Trank, `fortify`) brennt man |
| Fernkampf | Ein Sichtschlitz im Panzer öffnet sich, hinter der Hitzezone |
| Nahkampf | Die Fußplatten springen direkt nach dem Hammerschlag auf (Hitzezone) |

*Umsetzung (M4):*
- Debuffen zählt Verlangsamung, Iron's `chilled`/`slowed`/`frostbite`, Eis-Schaden und Schneebälle von Spielern.
- Buffen zählt, wenn das Ziel am Ende der Hitzewelle Feuerresistenz oder `fortify` hat. Sonst brennt es `hitzewelleBrennSek` Sekunden und bekommt Schaden und Hitzschlag.
- Nahkampf zählt Nahkampftreffer am Boss, solange die Fußplatten offen sind.
- Feuerschwerter zählen nicht als Kälte-Treffer.
- Die Hitzezone ab Phase 2 erhöht den Hitzschlag und schadet ohne Schutz. Mit Feuerresistenz oder `fortify` gibt es keinen Schaden, nur weniger Hitzschlag.
- *Umsetzung (2026-12-24):* Phase 1: Je Schub werden drei Platten zu Lava. Ab Phase 2: der ganze Hallenboden. Dann muss man nach oben, und er kommt nach.
- *Umsetzung (2026-12-24):* Der Schmied geht durch die Halle, watet durch Lava und springt in jeder Phase auf Türme und Amboss, in Phase 3 öfter.
  - Neue Angriffe: **Schwung** (fast rundum, hinter ihm ist man sicher), **Hieb nach oben** gegen Spieler auf Stegen und Türmen, **Sprung** mit Einschlag und der **Amboss** (drei Schläge im Takt, jeder schickt eine Welle durch die Halle und Schlacke nach oben).
  - *Umsetzung (2026-12-25):* Fünf weitere: **Sturmlauf** (mit der Schulter voran, gegen einen Pfeiler gelockt ist er benommen), **Haken** (reißt sein Ziel heran), **Wirbel** (dreht sich mit dem Hammer auf die Spieler zu), **Glutregen** (ab Phase 2, unter Stegen und Bühnen ist man sicher) und **Guss** (Finale: Das Eisen rollt als Welle durch die ganze Halle, sicher ist man auf Bühnen, Amboss, Türmen und Stegen, die Barrenstapel sind zu niedrig). Neu sind die Kranbahnen (14).
  - Nach dem Hammerschlag steckt der Hammer kurz fest.
  - Die Hitzezone gilt nur auf seiner Ebene, nicht im Sprung, und erst eine gute Sekunde nach der Landung. Ihr Ring läuft mit ihm mit.
  - Phase 3: Sein Brüllen reißt die Kranbrücke ein. Steht er darauf, stürzt er mit.

**Koop-Angriffe**

| Stufe | Angriff | Aufgaben | Ablauf |
|---|---|---|---|
| 2 | Schlackenhieb | Blocken + Nahkampf | Der Hammer trifft den Markierten, direkt danach liegen die Fußplatten frei. |
| 3 | Schlackenpanzer | Debuffen + Fernkampf + Buffen | Der Panzer schließt sich, hinter der Hitzezone öffnet sich der Sichtschlitz, die Hitzewelle verlangt Schutz. |
| 4 | Eruption | Blocken + Debuffen + Buffen + Nahkampf | Der Boden wird zu Lava (Lavaschub), Hammer, Panzer, Hitzewelle und Fußplatten gestaffelt. |
| 5 | Feuersbrunst | alle fünf | Wie die Eruption, dazu der Sichtschlitz. Der Lavaschub erfasst die ganze Arena bis auf die Inseln. |

### 17.3 Das Sturmauge (Wolkenwand)
- **Schule:** Blitz, resistent gegen Blitz, schwach gegen Eis.
- **Arena:** Spiralförmig angeordnete Wolkeninseln. Windströmungen (Effektzonen) tragen die Spieler nach oben, wer abstürzt, landet mit Schaden und Ladung auf der untersten Insel. Whitelist: Blitzableiter.
  - *Umsetzung:* Ohne Vorlage baut der Mod 8 Inseln aus weißer Wolle auf einer steigenden Spirale.
  - *Umsetzung (2026-12-24, zweite Fassung):* Das **Wrackfeld**, ein losgerissener Hafenplatz, darüber hängen Trümmer der Stadt in der Luft. Es gibt keine Inseln und keine Strömungen von Insel zu Insel mehr. Höhen: Platz und Laderaum (1), Schiffsdeck (7), Steinbrücke und Hängebrücke (9), Achterdeck (11), Bug, Dachboden und Balkon des Leuchtturms (15), Baumscholle (18), Galerie des Turms (22). Wege sind Treppen, Planken, die Hängebrücke und vier Aufwinde.
  - Wer auf ein Wrackteil fällt, den trägt der Wind, das tut nicht weh. Wer ins Leere fällt, landet mit Schaden und Ladung am Eingang.
  - Ein Dach fängt Blitze ab. Phase 2: Der Sturm reißt das Dach vom Haus. Phase 3: Die Steinbrücke bricht.
  - *Umsetzung (2026-12-26, 0.4.2):* Das Auge wechselt zwischen drei Stockwerken und setzt das verlassene unter Spannung. In Phase 3 bricht die Mitte des Platzes weg, vier Schollen steigen auf. In allen Arenen ist Fliegen gesperrt.

**Aussehen**
- Es hat keinen Körper, sondern ist ein riesiges Wolkenauge: ein Wirbelring aus dunkelgrünen Wolken mit einer Iris aus weiß-blauem Blitz und senkrechter Pupille.
- Blitzbögen kreisen wie Wimpern darum, vier Wolkenarme greifen in die Arena. Der Kern und die Arme sind Teil-Entities.
- Phase 1: Das Auge ist halb geschlossen und ruhig. Phase 2: Es ist weit offen. Phase 3: Es glüht weiß, der Wirbel dreht schneller.
- Der Donner kommt verzögert. Öffnen und Schließen des Auges begleitet ein Knall.

**Phasen und Basisangriffe**
- **Basisangriffe:** Blitzschläge auf markierte Kreise mit kurzer Warnzeit (`visualOnly`, der Mod berechnet den Schaden), Windstoß-Wellen mit Rückstoß, Armschläge der Wolken.
- **Debuff Aufgeladen** (Abschnitt 9): Jeder Treffer lädt auf. Volle Ladung schadet auch Umstehenden, also verteilen sich die Spieler. Abgebaut wird die Ladung an Blitzableitern.
- **Phase 1:** Aufstieg durch die Strömungen, der Boss kreist weit oben.
- **Phase 2:** Er sinkt ins Zentrum, die Windrichtung wechselt.
- **Phase 3:** Das Auge bleibt offen. Der Boden lädt sich auf, und die Spieler leiten die Ladung über die Blitzableiter gegen den Boss zurück.
- *Umsetzung (2026-12-24):* Das Auge senkt sich beim Auftritt aus den Wolken und kreist auf der Höhe seines Ziels. Es steigt und sinkt mit ihm, statt in Phase 1 weit oben zu bleiben. Die wechselnde Windrichtung in Phase 2 entfällt.
  - Neue Angriffe: **Sturzflug** auf jede Ebene (danach hängt es kurz benommen am Boden), ab Phase 2 **Blitzkette** in einer Reihe zum Ziel, in Phase 3 **Blick**: Ein Strahl streicht über eine ganze Ebene. Deckung, eine andere Ebene oder ein Platz dicht am Auge schützen.
  - *Umsetzung (2026-12-25):* Fünf weitere: **Windhosen** (wandern über den Platz), **Trommel** (vier Arme schlagen rund um das Ziel ein, dann der Blitz in die Mitte), ab Phase 2 **Trümmerwurf** und **Sog** (zieht heran, dann der Stoß) und **Himmelssturz** (Finale: Blitze überall, sicher ist man unter Dach, grüne Ringe zeigen wo). Neu sind Unterscholle, Trittscholle und Mühle.
  - Der Windstoß ist ein Kegel auf allen Ebenen zugleich. Deckung hilft, Schleichen hält fest.
  - Die Wolkenarme schlagen auf der Ebene ihres Ziels zu und bleiben liegen. Nur dann sind sie zu treffen, der Schaden geht an das Auge.

**Aufgaben**

| Aufgabe | Ausprägung |
|---|---|
| Blocken | Blitzlanze, lädt das Ziel auf |
| Debuffen | Der Wolkenpanzer bricht durch Eis-Treffer (Wurftrank der Verlangsamung, `ray_of_frost`, `icicle`) |
| Buffen | Volle Ladung abbauen: `cleanse`, Schutz (`fortify`) oder Kontakt mit einem Blitzableiter |
| Fernkampf | Das Auge öffnet sich kurz |
| Nahkampf | Ein Wolkenarm liegt auf der Insel und lässt sich zerschlagen (Ladung steigt in der Nähe) |

**Koop-Angriffe**

| Stufe | Angriff | Aufgaben | Ablauf |
|---|---|---|---|
| 2 | Blitzlanze | Blocken + Buffen | Die Lanze lädt den Markierten auf, die Ladung muss abgebaut werden, bevor sie Umstehende trifft. |
| 3 | Wolkenauge | Fernkampf + Debuffen + Nahkampf | Das Auge öffnet sich, der Wolkenpanzer schließt sich, ein Wolkenarm liegt auf der Insel. |
| 4 | Gewitterwand | Debuffen + Buffen + Fernkampf + Nahkampf | Die Ladung vom Boden wird gegen den Boss zurückgeschleudert, Wolkenpanzer, Ladung, Auge und Wolkenarm gestaffelt. |
| 5 | Auge des Sturms | alle fünf | Das Auge öffnet sich ganz, alle fünf Ausprägungen kommen gestaffelt. |

### 17.4 Der Urwuchs (Pflanzenarena)
- **Schule:** Natur, resistent gegen Natur, schwach gegen Feuer.
- **Arena:** Runde Pflanzenhalle, ein Wurzelnetz überspannt den Boden. Whitelist: keine.
  - *Umsetzung (2026-12-24, zweite Fassung):* Das **verwilderte Palmenhaus** aus Kupfer und Glas: eine lange Halle, im Westen das Seerosenhaus, im Osten das Haus um den Riesenbaum. Höhen: Graben und Becken (−3), Boden (1), Terrasse (5), Eisengalerie (9), Pilzhut, Ast und Baumdeck (14). Wege sind eine Eisentreppe, eine Wurzelrampe, Pilzstufen, Rankenstege und Springpilze.
  - Auf den Kampfflächen zeigt die Wucherung keinen Bewuchs, damit Warnungen am Boden sichtbar bleiben.

**Aussehen**
- Ein Koloss aus verflochtenen Baumstämmen, Wurzeln und Moos mit Pilzen. Die Arme sind dornige Ranken, die Beine Wurzeln, die sich durch den Boden graben.
- In der Brust sitzt eine geschlossene, riesige Blüte. Hellgrüne Leuchtadern laufen vom Boss durch die Wurzeln in die Arena. Sie pulsieren zum Boss hin, solange er regeneriert.
- Anfangs wirkt er schön: Blüten, Schmetterlinge, Summen. Das passt zum Frühling, der nicht endet. Wo Wurzeln gekappt werden, verwelken die Blüten, und er wird zunehmend bedrohlich.
- Phase 3: Die Blüte öffnet sich. Innen sind Dornen und ein leuchtender Kern zu sehen.

**Phasen und Basisangriffe**
- **Basisangriffe:** Wurzeln brechen aus dem Boden (der Boden hebt sich vorher als Warnung), Dornenwürfe, Pollenwolken (Debuff Pollen, Sicht).
- **Phase 1:** Das Wurzelnetz besteht aus Wurzelknoten mit eigenem Leben. Solange sie stehen, regeneriert der Boss. Sie werden durch Nahkampf, Fernkampf oder Feuer gekappt.
- **Phase 2:** Der Boss wächst. Ranken (nur Entities) verengen die Arena, die Pollenwolken werden dichter. Samenkapseln platzen und entlassen **Setzlinge**.
- **Phase 3:** Die Blüte ist offen und damit ein Schwachpunkt. Der Boss wehrt sich mit Sporenstößen.
- **Setzlinge:** Kleine Pflanzenwesen mit wenig Leben, die im Nahkampf angreifen und leicht brennen (Feuer wirkt besonders). Höchstens `setzlingeMax` gleichzeitig. Sie zählen nicht für N, dürfen Aggro ziehen und ersetzen keine Aufgabe.
- *Umsetzung (2026-12-24):* Der Urwuchs kriecht auf seiner Ebene hinter dem Ziel her. Steht es woanders, **gräbt** er sich ein und bricht dort hervor, wo lockere Erde liegt: im Graben, in der Halle oder auf der Terrasse. Die Spur am Boden zeigt den Weg, der rote Kreis die Stelle. Unter der Erde ist er nicht zu treffen.
  - Neue Angriffe: **Hieb** (die Faust steckt danach kurz im Boden), **Fegen** fast rundum und **Schlagranken**, die auf jeder Ebene neben den Zielen hervorbrechen. Wer eine Ranke kappt, bevor sie fällt, hat den Schlag verhindert.
  - *Umsetzung (2026-12-25):* Fünf weitere: **Geweihsturm** (rennt er gegen eine Wand, ist er kurz verwundbar), **Stampfen** (zwei Wellen zum Überspringen), **Rankenpeitsche** (auf jede Ebene), **Wurzelknäuel** (ab Phase 2, springt durch die Halle) und **Frühling** (Finale: drei Pulse, sicher ist man in den wandernden grünen Ringen). Neu sind Firststeg und Hängebeet.
  - Phase 2: Das Glas der Halle birst. Statt des Dornenrings **überwuchern Dornen einzelne Zonen**: erst Keime, dann Dornen, später welken sie wieder. Mindestens 55 % der Zonen bleiben frei.
  - Phase 3: Der Laufsteg über dem Eingang und ein Stück der Galerie stürzen ein.
  - Vollblüte: Die Pollen sinken nach unten. Auf der Terrasse, dem Laufsteg und in den Kronen atmet man frei.

**Aufgaben**

| Aufgabe | Ausprägung |
|---|---|
| Blocken | Wurzelhieb auf einen markierten Spieler |
| Debuffen | Der Rindenpanzer bricht durch Gift-Treffer (Wurftrank des Giftes, `blight`), dabei stoppt die Regeneration kurz |
| Buffen | Das Wurzelnetz hält einen Spieler fest: Wurzeln kappen oder `cleanse` |
| Fernkampf | Die Blüte öffnet sich kurz |
| Nahkampf | Der Wurzelstock liegt offen, wenn der Wurzelhieb ins Leere schlägt |

**Koop-Angriffe**

| Stufe | Angriff | Aufgaben | Ablauf |
|---|---|---|---|
| 2 | Wurzelhieb | Blocken + Debuffen | Eine Wurzel hebt sich unter dem Markierten, der Rindenpanzer schließt sich. |
| 3 | Wurzelnetz | Buffen + Nahkampf + Fernkampf | Wurzeln halten einen Spieler fest, der Wurzelstock liegt offen, die Blüte öffnet sich kurz. |
| 4 | Dornenblüte | Blocken + Debuffen + Fernkampf + Nahkampf | Dornenwurf auf den Markierten, Rindenpanzer, Blüte und Wurzelstock gestaffelt. |
| 5 | Vollblüte | alle fünf | Die Blüte steht ganz offen, Pollen und Wurzeln greifen gleichzeitig an, alle fünf Ausprägungen gestaffelt. |

*Umsetzung (M5):*
- Arena-Platzhalter (r = 20): Moosboden, Wurzelnetz aus Wurzelerde (8 Speichen, Ringe auf 0,6 r und 0,85 r), Wand aus Eichenstämmen und Laub. `urwuchs.knoten` Wurzelknoten auf 0,6 r, ihre Sockel sind schlammige Mangrovenwurzeln. In einer eigenen Vorlage gilt jede schlammige Mangrovenwurzel als Sockel eines Knotens (der Knoten steht darauf).
- Phase 1: Die Knoten sind eigene Entities mit `knotenLeben`. Jeder Schaden von Spielern kappt sie, Treffer auf Knoten zählen nicht als Fernkampf oder Nahkampf am Boss. Solange einer steht, heilt der Boss je Sekunde `regenProKnoten` × Maximalleben je Knoten.
- Debuffen zählt Gift und Iron's `blight` von Spielern. Jeder Gift-Treffer stoppt die Regeneration für `regenStopSek`, auch außerhalb des Fensters.
- Buffen: Das Ziel bekommt Festgehalten, eine Wurzel wächst bei ihm. Erfüllt wird es durch das Kappen der Wurzel (von einem Spieler) oder das Entfernen des Effekts (Milch, `cleanse`). Sonst gibt es Schaden und Pollen.
- Nahkampf: Der Wurzelhieb schlägt ins Leere, solange der Wurzelstock offen ist, zählen Nahkampftreffer am Boss.
- Phase 2: Die Knoten verwelken, der Boss wächst auf ×`urwuchs.wachstum`. Der Dornenring beginnt bei r − 1 und rückt alle `dornenringSek` zwei Blöcke nach innen bis `dornenringMin` × r. Außerhalb gibt es je Sekunde `dornenSchaden` und einen Stoß nach innen. Die Dornenranken des Rings sind nur Optik. Die Pollenwolken werden ×1,5 größer (für „dichter“). Alle `samenkapselSek` landet eine Samenkapsel bei einem Spieler und entlässt nach kurzer Warnung 1 bis 2 Setzlinge. Feuer macht bei Setzlingen ×`setzlingFeuerFaktor` und setzt sie 8 s in Brand.
- Phase 3: Geschosse, die die Blüte treffen (45 bis 80 % der Boss-Höhe), machen ×`blueteFaktor`. Sporenstoß im Umkreis `sporenstossRadius` mit Rückstoß und Pollen.
- Stufe 5 (Vollblüte): Reihenfolge wie in der Aufgaben-Tabelle (Blocken, Debuffen, Buffen, Fernkampf, Nahkampf). Das Konzept legt sie nicht fest. Dazu eine Pollenwolke über der ganzen Arena und Wurzeln unter allen Spielern.

### 17.5 Der Lichtschlinger (Altarhalle)
- **Schule:** Eldritch, resistent gegen Eldritch, schwach gegen Heilig (wird von Licht geschwächt).
- **Arena:** Runde Halle mit vier Altären und einem Kernplatz in der Mitte. Whitelist: Lichtquellen (Fackeln, Laternen). Erloschene Altäre lassen sich in jeder Phase mit Licht neu entzünden.
  - *Umsetzung (2026-12-24, zweite Fassung):* Der **Tempel der erloschenen Sonne**, eine offene Stufenpyramide unter schwarzem Himmel. Die runde Halle gibt es nicht mehr. Höhen: Grube (−4), Hof und Brücke (1), erste Stufe (5), Galerie, Hallendach und zweite Stufe (9), Gipfel (13). Oben steht der bronzene Sonnenring, angebissen, dahinter die schwarze Sonne am Himmel.
  - Die vier Altäre stehen auf vier Höhen (Grube, erste Stufe, Hallendach, Gipfel). Das Licht der Kulisse kommt aus Blöcken, die der Boss nicht abbaut.

**Aussehen**
- Ein Wesen aus lichtschluckenden Schatten. Die Silhouette ist hoch und schmal, mit überlangen Armen und einem Maul statt eines Gesichts. Eine kalte, violett-blaue Kontur hält es lesbar, auch in der Dunkelheit.
- Im Körper sitzt als **Kern** ein gestohlenes Licht. Je mehr Licht der Boss frisst, desto heller ist der Kern und desto größer und stärker wird er. Der Kern ist zugleich der Schwachpunkt.
- Ein Chor aus Flüstern, ein leiser Herzschlag und Schmatzen begleiten ihn, die Tonhöhe fällt, wenn er Licht frisst.
- Es gibt keine Sterne und keinen Mond, weil die Ewige Nacht beides nicht hat. Der Körper wirkt wie ein Loch in der Szene.

**Phasen und Basisangriffe**
- **Basisangriffe:** Verschlingen (Sog zum Maul), Schattenhände als Bodenzonen, Dunkelheitspulse mit Darkness-Effekt, **Lichtfraß** (löscht Lichtquellen im Radius, Fackeln werden in der Arena abgebaut, nur dort).
- **Phase 1:** Die Altäre brennen und halten ihn schwach. Er frisst sie einzeln, Spieler tragen Licht zurück und verteidigen es.
- **Phase 2:** Die Fackeln gehen aus. Je weniger Licht in der Arena ist, desto stärker wird er. Eine Anzeige zeigt, wie viel er gefressen hat.
- **Phase 3:** Alle Altäre erlöschen, der Kern liegt frei.
- *Umsetzung (2026-12-24):* Er trägt die goldene Sonnenmaske des Tempels. Sie ist senkrecht gespalten, der Spalt ist sein Maul. Gestohlene Laternen an Gürtel und Schultern leuchten auf, je mehr Licht er gefressen hat.
  - Er **zerfließt in eine Pfütze**, kriecht als Schatten über die Stufen und taucht auf einer anderen Ebene wieder auf. Er **hängt kopfüber** am Torbalken über der Grube, spuckt Dunkelheit und lässt sich auf sein Ziel fallen.
  - Zum Fressen geht er zum Altar und beugt sich darüber. Wer ihn dabei oft genug trifft (`altarStoerTreffer`), rettet den Altar: Er verschluckt sich und ist kurz verwundbar. Erlischt ein Altar, gehen die Lampen ringsum mit aus, neu entzündet gehen sie wieder an.
  - Neue Angriffe: **Krallen** (zwei Hiebe) und **Schattenspeere** (ab Phase 2 fünf statt drei je Ziel).
  - *Umsetzung (2026-12-25):* Fünf weitere: **Schere** (gekreuzte Arme, erst schräg, dann gerade), **Hatz** (er jagt dreimal als Schatten durch sein Ziel, beim dritten Mal kommt er selbst), **Lichtfächer** (zweimal, versetzt), **Schattenflut** (ab Phase 2, erst die eine Hälfte der Ebene, dann die andere) und **Finsternis** (Finale: sicher ist man in ausgespucktem Licht oder an einem brennenden Altar). Die Pyramide hat eine vierte Stufe, der Gipfel liegt jetzt auf 17.
  - Blocken: Eine **Zunge aus Schatten** schießt aus dem Maul. Ungeblockt reißt sie das Ziel bis vor seine Füße.
  - Phase 2: Er stürzt durch die Brücke in die Grube, Lampen und Fackeln gehen aus. Phase 3: Am Gipfel saugt er den Sonnenring und alle Altäre leer, ein Stück des Rings bricht ab.

**Aufgaben**

| Aufgabe | Ausprägung |
|---|---|
| Blocken | Verschlingen: Das Maul öffnet sich zum markierten Spieler |
| Debuffen | Die Schattenhaut bricht durch Leuchten-Treffer (Leuchtpfeil, `sunbeam`, `guiding_bolt`) |
| Buffen | Der Dunkelheitspuls raubt die Sicht (Darkness-Effekt): Nachtsicht-Trank oder `cleanse` |
| Fernkampf | Der Kern liegt kurz frei (Heilig-Zauber wie `sunbeam` und `guiding_bolt` wirken zusätzlich stärker) |
| Nahkampf | Die Schattenhände greifen zu und lassen sich nur im Nahkampf zerschlagen |

**Koop-Angriffe**

| Stufe | Angriff | Aufgaben | Ablauf |
|---|---|---|---|
| 2 | Verschlingen | Blocken + Buffen | Das Maul öffnet sich zum Markierten, während der Dunkelheitspuls kommt. |
| 3 | Lichtraub | Buffen + Debuffen + Fernkampf | Ein Altar erlischt und der Boss saugt sein Licht, die Schattenhaut schließt sich, der Kern liegt kurz frei. Spieler tragen das Licht zurück. |
| 4 | Finsternis | Blocken + Buffen + Fernkampf + Nahkampf | Alle Altäre erlöschen gleichzeitig, der Kern liegt frei, die Schattenhände greifen zu. |
| 5 | Der große Hunger | alle fünf | Der Boss frisst alles Licht der Arena, alle fünf Ausprägungen kommen gestaffelt, der Kern leuchtet am hellsten. |

*Umsetzung (M6):*
- Arena-Platzhalter (r = 20): Boden aus poliertem Tiefenschiefer, Kernplatz (r 2,5) aus weinendem Obsidian, Ring aus Tiefenschieferfliesen auf 0,6 r, Wand aus Schwarzstein-Ziegeln. `lichtschlinger.altaere` Altäre auf 0,6 r, ihre Sockel sind Leitsteine. In einer eigenen Vorlage gilt jeder Leitstein als Sockel eines Altars. Die Whitelist der Halle sind Fackeln und Laternen (Block-Tag `arena_whitelist/lichtschlinger`).
- Altäre: eigene Entities, unverwundbar, mit echtem Licht (Lichtblock Stufe 15) über sich. Rechtsklick mit einem Item aus dem Tag `kataklysmen:licht` (Fackel, Seelenfackel, Laterne, Seelenlaterne) im Inventar entzündet einen erloschenen Altar neu, das Item bleibt. Brennen alle, nimmt der Boss `altarHellFaktor` Schaden, sind alle dunkel, nur noch `altarDunkelFaktor`, dazwischen gleichmäßig.
- Phase 1 und 2: Alle `altarFrassSek` peilt er einen brennenden Altar an (dunkler Strahl, `altarFrassWarnungTicks`) und frisst ihn.
- Gefressenes Licht 0 bis 1 als dritte Leiste: Altar +`altarLicht`, Lichtquelle +`fackelLicht`, neu entzündeter Altar −`altarLicht`. Daran hängen Größe (`hungerWachstum`, Attribut `scale`), Schaden (`hungerSchaden`), Helligkeit des Kerns und die Tonhöhe von Herzschlag, Flüstern und Schmatzen.
- Lichtfraß baut Fackeln und Laternen nur innerhalb der Halle ab, ohne Drop. Phase 2 frisst alle Lichtquellen der Halle, Phase 3 alle Altäre.
- Phase 3: Geschosse auf Kernhöhe (40 bis 75 % der Höhe) machen ×`kernFaktor`.
- Debuffen zählt Treffer von Spektralpfeilen und Iron's Heilig-Schule. Buffen: Das Ziel bekommt Darkness für das Fenster. Erfüllt durch Nachtsicht (Trank) oder Entfernen der Darkness (Milch, `cleanse`), sonst Schaden und eine Stufe Schlaflos.
- Nahkampf: Schattenhände greifen bei den Zielen aus dem Boden und halten fest (Effekt Festgehalten). Sie nehmen nur Nahkampfschaden. Zerschlagene Hände wachsen nach, solange das Fenster offen ist.
- Blocken: Das Maul öffnet sich, ungeblockt wird das Ziel zum Maul gerissen. Misserfolge geben Gruppenschaden und Schlaflos.
- Koop: 2 mit dunklem Ring, 3 frisst einen zufälligen brennenden Altar, 4 alle Altäre, 5 alles Licht der Halle samt Altären. Stufe 5 folgt der Reihenfolge der Aufgaben-Tabelle (Blocken, Debuffen, Buffen, Fernkampf, Nahkampf). Das Konzept legt sie nicht fest.

## 18. Nicht eingeplant
- **Seuche – Seuchenmutter:** Infektionsstufen (Ansteckung, Fieber, Fäule, Verfall), reduzierte Heilung, Ansteckung zwischen Spielern. Boss: Eitersäcke, Brut, Gasphase.
- **Großes Beben – Der Tiefentitan:** Erschütterung, Steinschlag nur als Geschosse, Arena bricht ein.
