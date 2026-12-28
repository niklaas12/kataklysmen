# Spieltest-Liste

Alles, was die GameTests nicht prüfen können. Gesammelt aus den Punkten „Im Spiel zu prüfen“ in `LIESMICH.md` (Stand 2026-12-28, Version 0.6.0). Abhaken und Auffälligkeiten mit `logs/latest.log` melden.

## Befehle (OP)

| Befehl | Wirkung |
|---|---|
| `/kataklysmen status` | Zustand, Event, Kalender, Wetter, Puls, Koordinaten des Bruchs, Arena |
| `/kataklysmen start <event>` | Vorzeichen für das Event, danach Ausbruch. Springt in die Jahreszeit des Events |
| `/kataklysmen phase active` | Sofort Ausbruch (laufendes Event oder Event der Jahreszeit) |
| `/kataklysmen puls sturm` / `ruhe` / `plan` | 10 Minuten lang Sturm oder Ruhe, `plan` = wieder nach Plan |
| `/kataklysmen arena` | Im Ausbruch direkt in die Arena, ohne Weg zum Bruch |
| `/kataklysmen boss <prozent>` | Weckt den Boss und setzt sein Leben, 0 = besiegt |
| `/kataklysmen bericht` | Protokoll des letzten Kampfes |
| `/kataklysmen phase fading` / `stop` | Event beenden, Nachwirkung |
| `/kataklysmen omen <event>` | Omen benutzen wie mit dem Item |

Events: `sturmfront`, `ewiger_winter`, `aschesommer`, `wucherung`, `ewige_nacht`. Den Bruch (Eingang der Arena) findet man über die Koordinaten in `status`. F3 zeigt rechts die Kataklysmen-Zeilen (u. a. „Config vom Server“).

Jedes Event am besten zweimal ansehen: mit und ohne Shader (Iris).

## Rundgang (zuerst, schließt Stufe 0 ab)

Je Event etwa 10 Minuten, am besten in einer Testwelt mit Kreativmodus:

1. `/kataklysmen start <event>`, dann `/kataklysmen phase active`
2. `/kataklysmen puls ruhe`, umsehen, dann `/kataklysmen puls sturm`
3. `/kataklysmen arena`, einmal über alle Ebenen laufen, dann `/kataklysmen boss 100`: Auftritt ansehen
4. Ein Stück kämpfen und dabei die Ebene wechseln. `/kataklysmen boss 60` = Phase 2, `/kataklysmen boss 30` = Phase 3
5. `/kataklysmen boss 0`: Tod, Beute und Ausgang ansehen, durch den Bruch hinausgehen

- [ ] Ewiger Winter: Nebel in der Ferne ohne Kante, im Sturm etwa 40 Blöcke Sicht. Zu dicht? (Mit Distant Horizons kam dieser Nebel bis Version 0.1.0 nie im nahen Gelände an, der Sturm ist also deutlich dichter als bisher.)
- [ ] Aschesommer: Asche nah und fern gleich, Wälder bleiben grün
- [ ] Sturmfront: Sicht im Sturm, Böen
- [ ] Wucherung: Übergang vom Bewuchs zur Fernsicht
- [ ] Ewige Nacht: dunkel, aber spielbar
- [ ] Arenen: Wirkt jede wie ein eigener Ort und nicht mehr langweilig? Himmel und Licht mit und ohne Shader ansehen, hinter den Boss und nach oben schauen
- [ ] Ebenen: Kommt man überall hinauf und wieder hinunter? Findet man die Wege, ohne zu suchen? Tragen die Aufwinde? (Höhen: `LIESMICH.md`, Abschnitt „Arenen“)
- [ ] Umbau im Kampf: In Phase 2 und 3 stürzt etwas ein oder birst. Fällt es auf, und kommt man danach noch überall hin?
- [ ] Größe (0.3.0): Sind die Arenen jetzt groß genug, oder zu groß? Verliert man den Boss oder die Gruppe aus den Augen?
- [ ] Neue Angriffe (0.3.0): fünf je Boss. Ist jeder zu erkennen und auszuweichen? Kommt etwas zu oft?
- [ ] Finale in Phase 3 (0.3.0, Violett auf allen Ebenen): Versteht man ohne Erklärung, wo man sicher ist? Reicht die Zeit bis dorthin?
- [ ] Stärke (0.4.0): dieselben Kämpfe wie am 2026-12-26 auf Pinnacle wiederholen. Verliert man jetzt, wenn man nur dasteht? Ist der Kampf zu gewinnen, wenn man ausweicht? Dauert er zu lange?
- [ ] Stehenbleiben (0.4.0): Fällt der rote Kreis unter den Füßen auf? Versteht man, dass er vom Stehenbleiben kommt?
- [ ] Wunde (0.4.0): Fühlt es sich gerecht an, dass Heilung nach einem Treffer 4 Sekunden lang fast nichts bringt?
- [ ] Nachsetzen (0.4.1): Drei weiße Kreise kurz nacheinander, vor und unter dem Spieler. Erkennt man sie neben dem Hauptangriff? Zu viel auf einmal?
- [ ] Executing (0.4.1): Unter 25 % Leben stirbt der Boss nicht mehr sofort, Phase 3 dauert länger als vorher
- [ ] Stockwerke (0.4.2, Sturmauge): Versteht man ohne Erklärung, dass man das Stockwerk wechseln muss? Reichen 5 Sekunden? Findet man den grünen Wind?
- [ ] Platz bricht (0.4.2, Sturmauge Phase 3): Reicht die rote Warnung? Fährt man ruckelfrei mit der Scholle hinauf? Kommt man danach überall hin?
- [ ] Nahkampf oben (0.4.2): Erreicht man das Auge auf jedem Stockwerk mit dem Schwert? Schweben Teile von ihm in Blöcken?
- [ ] Ebenenwechsel (0.5.0, die anderen vier Bosse): Versteht man, dass man die Ebene verlassen muss? Findet man den grünen Wind, und landet man sicher?
- [ ] Schollen (0.5.3, Ascheschmied): Fahren sie ruckelfrei genug mit? Reicht die Zeit, um von einer schmelzenden wegzukommen?
- [ ] Schattenhände (0.5.3, Lichtschlinger): Sieht man im Dunkeln, wo die Hand aufhört und dass sie sich schließt?
- [ ] Riesenblüten (0.5.3, Urwuchs): Kommt man über die Wurzelwege gut von einer zur anderen?
- [ ] Eiskristalle (0.5.3, Winterherz): Ist das Brechen der Brücken rechtzeitig zu sehen?
- [ ] Sprungfelder (0.5.3): Wirft jetzt jedes? Kommt man in Phase 3 immer vom Boss weg und auch wieder an ihn heran?
- [ ] Druck (0.5.3): Sind Lichtschlinger und Urwuchs jetzt schwer genug, ohne zu nerven?
- [ ] Sturmauge (0.5.3): Kostet jeder Sturz so viel wie eine verfehlte Aufgabe?
- [ ] Absorption (0.5.3): Kommen gelbe Herzen nach einem Treffer langsam genug zurück?
- [ ] Weltstufen (0.5.3): Haven, Frontier, Ascent und Summit je einmal mit der Ausrüstung spielen, die zum Freischalten der nächsten Stufe reicht (Haven leicht verzaubert, Summit sehr gut). Dauert der Kampf etwa 4 bis 7 Minuten, ist der Takt ruhig genug, und verzeiht er zwei volle Treffer hintereinander? (Bisher nur gerechnet.)
- [ ] Beute (0.6.0): Nach dem Sieg kommen Kern, 6 Stoff, Trophäe und manchmal eine Schriftrolle, dazu eine Zeile im Chat. Ist das genug, zu viel?
- [ ] Talismane (0.6.0): Firnsiegel auf einem See, Schlackenherz in Lava, Keimherz am Feld, Nachtauge in einer Höhle (flackert nichts?). Im Riss wirken sie nicht.
- [ ] Werkzeuge (0.6.0): Sturmfeder, Taschenesse mit Roherz in der Nebenhand, Rissanker merken und zurück, auch aus dem Nether.
- [ ] Bausteine (0.6.0): Wurzelseil an einer Klippe verlängern und klettern, auf Wolkenballen fallen, Lichtfunke, Klareis, Ziegel neben Vanilla-Ziegeln, Trophäen mit Figur.
- [ ] Zauber (0.6.0): alle fünf Schriftrollen wirken, eine an der Werkbank bauen.
- [ ] Fremde (0.6.0): Geben Frostwolf, Glutschakal, Dornling und Co. im passenden Ausbruch Material? Passen Frostwolf, Glutschakal und Dornling als Helfer beim Boss?
- [ ] Bilder (0.6.0): Symbole, Ziegel, Glutblock und Wolkenballen im Spiel neben Vanilla ansehen.
- [ ] Eigene Mobs (0.6.0): Bei jedem Boss auf die zwei neuen Helfer achten. Kommen sie zu einem hin, stören sie zu sehr, stößt einen etwas von der Plattform?
- [ ] Eigene Mobs draußen (0.6.0): Im Ausbruch nachts herumlaufen. Erscheinen sie oft genug, passen Größe und Aussehen? Spawn-Eier liegen im Kreativ-Reiter.
- [ ] Risse (0.5.2): Passt jeder zu seinem Boss? Ist er groß genug und schon von weitem zu erkennen? Lässt er sich gut anklicken?
- [ ] Richtung (0.5.2): Kommen Schnee, Regen, Asche und Sporen erkennbar vom Riss? Findet man ihn, ohne dass es zu leicht ist?
- [ ] Ewiger Winter (0.5.2): Wüste und Dschungel werden weiß, auch in der Fernsicht und mit Shader. Ruckelt es in der ersten Minute? Taut es nach dem Event?
- [ ] Geschlossener Raum (0.5.0): Im eigenen Haus erscheint „Geschützt“, mit Licht sinkt der Debuff. In Höhlen und unter Bäumen nicht. Gilt ein Haus zu Unrecht als undicht? Bitte Ort notieren
- [ ] Verfehlte Aufgabe (0.4.2): Tut sie spürbar weh, ohne unfair zu sein?
- [ ] Flugverbot (0.4.2): Elytra, Flugzauber, Flugtrank, Origins-Flug und fliegendes Reittier je einmal in einer Arena versuchen, danach draußen: Geht das Fliegen dort wieder?
- [ ] Diener (0.4.2, alle Bosse): Passen die Wesen zum Boss? Zu viele, zu wenige, zu stark, zu schwach? Fällt der weiße Ring vorher auf?
- [ ] Gruppe (0.4.0): Der stärkste und ein schwächerer Spieler zusammen. Hat der schwächere eine Chance?
- [ ] Bosse: Folgen sie auf jede Ebene? Sieht man an der Bewegung, welcher Angriff kommt? Reicht die Zeit zum Ausweichen?
- [ ] Arena betreten: Wie lange ruckelt es? Die Zeit steht im Server-Log („Vorlage … in … ms gebaut“)
- [ ] Sturmarena: Kommt man über Treppen, Brücken und Aufwinde bis zur Turmgalerie? Ein Fall auf ein Wrackteil tut nicht weh, ein Fall ins Leere schon, danach steht man am Eingang
- [ ] Zeichen am Boden: Weiß, Rot, Violett und Grün gut zu unterscheiden, auch auf Stufen, mit Shader und wenn mehrere Spieler kämpfen?
- [ ] Ziel einer Aufgabe: Unter dem Fadenkreuz steht, was hilft und wie viel Zeit bleibt. Verständlich, ohne zu stören?
- [ ] Nach dem Sieg: Himmel klart auf, kein Schaden, 2 Minuten Zeit, Beute im Inventar, Ausgang am Eintrittspunkt
- [ ] Talisman in Nebenhand oder Schnellleiste wirkt (F3 zeigt die Debuffs)

Mit mehreren Spielern danach ein ganzer Kampf je Boss, dann `/kataklysmen bericht`: Dauer, Tode und welcher Angriff wie oft trifft. Leben und Schaden sind nach den Erstgeborenen der Fremde berechnet und haben sich im ersten echten Test als zu leicht erwiesen. Die Regeln aus 0.4.0 sind bisher nur mit simulierten Spielern erprobt.

## Allgemein (M1)

- [ ] Config nach dem Einspielen: `config/kataklysmen-common.toml` behält ihre Werte, neue Schlüssel kommen dazu, alte fallen weg (Sicherung als `.bak` daneben).
- [ ] Server-Config wirkt: F3 zeigt „Config vom Server ja“, eine abweichende lokale Config (z. B. `sprintGesperrtAb`) wirkt nicht.
- [ ] Wetter nach hartem Abbruch mitten im Sturm (Server killen, neu starten): Wetter kommt zurück.
- [ ] Kolonisten gehen bei Event-Regen heim.
- [ ] Tod in der Arena mit Corpse, Curios-Inhalt und Rucksäcken: nichts geht verloren, Rückgabe am selben Platz.
- [ ] Omen aus Lootr-Truhen und YUNG-Strukturen, von Apotheosis- und Iron's-Bossen.
- [ ] Event-Materialien: Reichen 5 % Drop-Chance für ein Amulett oder einen Talisman pro Abend? Boss-Beute nach einem echten Sieg.

## Sturmfront (M2)

- [ ] Visuals mit und ohne Shader, DH-Nebel, Böen auf dem Client.
- [ ] Sturm-Amulett gegen den Regenschaden der Origins.
- [ ] Sturmauge mit mehreren Spielern: Blitzlanze mit Schild blocken. Nach dem Armschlag bleibt der Arm liegen, Treffer darauf schaden dem Auge. Ist es hoch oben gut zu treffen?

## Ewiger Winter (M3)

- [ ] Start per Befehl in einer anderen Jahreszeit: Kalender springt auf Winter und bleibt dort (Fehler vom 2026-12-14).
- [ ] Keine Overlay-Textur auf den Blöcken, Schnee kommt von Ecliptic Seasons.
- [ ] Event-Mobs: Stray, Iceologer, Ice Cube, Ice Spider erscheinen nachts an der Oberfläche. Rate und Mischung passend?
- [ ] Visuals und DH-Nebel, Sprintsperre ab Stufe 3.
- [ ] Fellkleidung (Meadow), warme Mahlzeiten, Feuer-Zauber und Verpuffen (Iron's).
- [ ] Winterherz mit mehreren Spielern: Säulen und Wärmebecken stehen auf verschiedenen Ebenen. Findet man sie im Kampf?

## Aschesommer (M4)

- [ ] Asche-Overlay (neue Textur: Flocken bzw. geschlossene Schicht) auf den Blöcken mit Sodium, kein Absturz beim Wechsel der Texturstufe.
- [ ] Biom-Tönung (gelblich) mit Sodium.
- [ ] Hitzschlag: im Wasser und in Höhlen baut er ab, unter Dach oder Bäumen steigt er halb so schnell, Kühlstein (Talisman-Slot, Nebenhand oder Schnellleiste) halbiert.
- [ ] Getränke aus Brewery und Herbal Brews (kühlend bzw. Alkohol).
- [ ] Tumbleweeds und Fata Morgana mit und ohne Shader, DH-Nebel.
- [ ] Aschenschmied (früher Glutfürst) mit mehreren Spielern: Kommt man rechtzeitig nach oben, wenn ab Phase 2 der ganze Hallenboden zu Lava wird? Kommt man trotz Hitzering (5 Blöcke) noch zum Nahkampf an ihn heran?

## Wucherung (M5)

- [ ] Bewuchs auf den Blöcken mit Sodium und mit Iris-Shader: Moos, Blumen, Gras und Hängemoos richtig hell (nicht schwarz), Blumenwiesen statt Konfetti, Stämme und Laub bewachsen. Kein Absturz beim Wechsel der Texturstufe. Im Vanilla-Renderer geprüft.
- [ ] Biom-Tönung (satter) mit Sodium.
- [ ] Ranken im Gelände, Pollenmaske im Curios-Menü, Räucherwerk-Animation.
- [ ] Blüte am Horizont, Visuals und DH-Nebel.
- [ ] Urwuchs mit mehreren Spielern: Ist zu erkennen, wo er aus dem Boden kommt? Bleibt zwischen den Dornenzonen genug Platz? Natur-Resistenz und `blight` mit Iron's.

## Ewige Nacht (M6)

- [ ] Himmel, Licht und Mindest-Helligkeit mit Sodium, ohne und mit Shader, mit LambDynamicLights. Mit Shader zusätzlich `nachtHimmelMitShader = true` versuchen.
- [ ] Finsternis (Sturmphase), Lichtpunkt am Himmel, Schatten am Rand und am Boden, Geräusche, DH-Nebel.
- [ ] Schlafen im Bett geht nicht, Spawnpunkt wird gesetzt. Schattenfänger im Talisman-Slot, in der Nebenhand oder in der Schnellleiste halbiert Schlaflos.
- [ ] Tageslichtschaden der echten NeoOrigins bleibt aus.
- [ ] Spawner im Gelände und um Kolonien.
- [ ] Lichtschlinger allein: Sind alle Altäre dunkel, ist er kaum zu schaffen? Fühlt er sich mit zwei bis drei brennenden fair an? Reicht in Phase 3 die Zeit, um Altäre neu zu entzünden? Sind die Hinweise und die blauen Funken gut zu sehen?
- [ ] Lichtschlinger mit mehreren Spielern: Saugt er an einem Altar, lassen genug Treffer ihn sich verschlucken, und der Altar brennt weiter. Schafft man das rechtzeitig? Heilig- und Eldritch-Zauber mit Iron's.

## Assets (alle Bosse)

- [ ] Leuchtschicht der Bosse mit Iris-Shader: Glut, Augen, Kern und Laternen leuchten, ohne zu überstrahlen oder zu flackern.
- [ ] Urwuchs, Ranken, Wurzelknoten und Setzling im echten Kampf (im Dev-Client angesehen).
- [ ] Item-Texturen, Effekt-Symbole und Partikel im Spiel ansehen (nur als Bildbogen geprüft).
