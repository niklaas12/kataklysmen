# Kataklysmen: Schnittstelle für andere Mods

Stand 2026-12-24, Schnittstellen-Version 1 (`KataklysmenApi.VERSION`). Die Schnittstelle liest nur, den Ablauf steuert Kataklysmen selbst. Paket `de.fantasyserver.kataklysmen.api`.

## Eigene Wesen im Event spawnen lassen (ohne Code)

Kataklysmen hat einen eigenen Spawner für Event-Mobs. Welche Mobs er spawnt, steht im Entity-Tag `kataklysmen:event_mobs/<event>`. Ein Mod trägt seine Wesen dort per Datapack ein:

`data/kataklysmen/tags/entity_type/event_mobs/ewiger_winter.json`
```json
{ "values": [ { "id": "meinmod:frostwicht", "required": false } ] }
```

- Events: `ewiger_winter`, `aschesommer`, `sturmfront`, `wucherung`, `ewige_nacht`. Belegt ist bisher nur `ewiger_winter` (Stray, Iceologer, Ice Cube, Ice Spider).
- Gewichte in `kataklysmen-common.toml` unter `[eventMobs]`: `gewichte = ["meinmod:frostwicht=3"]`. Ohne eigenen Eintrag gilt `standardGewicht` (2).
- Regeln: nur im Ausbruch, nur in der Oberwelt, an der Oberfläche 24 bis 48 Blöcke vom Spieler, nur im Dunkeln wie normale Monster und nur, wo die Spawnregeln des Mobs selbst es erlauben (`SpawnPlacements`). Nie im Kolonie-Gebiet. Höchstens `maxNahe` Event-Mobs um einen Spieler.
- Gespawnte Mobs haben die Spawn-Art `EVENT` und die Entity-Marke `kataklysmen_eventmob` (`KataklysmenApi.istEventMob(e)`). Sie droppen Event-Material wie andere Monster.

## Material und Helfer beim Boss (ohne Code, ab 0.6.0)

| Entity-Tag | Wirkung |
|---|---|
| `kataklysmen:gibt_material/<event>` | Tötet ein Spieler das Wesen im Ausbruch in der Oberwelt, gibt es mit `material.passendeChance` (0,2) das Event-Material. Auch für Wesen, die keine Monster sind, nie für zahme und Jungtiere |
| `kataklysmen:boss_diener/<event>` | Das Wesen kann als Helfer des Bosses erscheinen. Es sollte am Boden laufen und nicht festhalten oder die Sicht nehmen |
| `kataklysmen:omen_bosse` | Lässt mit `omen.bossChance` ein Omen fallen |

## Zustand abfragen (Server)

```java
EventInfo i = KataklysmenApi.info(server);
if (i.aktiv(EventType.EWIGER_WINTER)) { ... }
```

`EventInfo` enthält: Event (ab den Vorzeichen), Phase (`COOLDOWN`, `ARMED`, `WARNING`, `ACTIVE`, `FADING`), Stärke 0 bis 1, Pulsphase Sturm, Laufzeit und Höchstdauer in Ticks, Hinweisstärke, Riss-Position, ob ein Bosskampf läuft, Texturstufe, ob der Kalender festgehalten wird, aktuelle Jahreszeit (0 Frühling bis 3 Winter), vorgemerktes Omen und die restliche Zufallszeit.

Weitere Abfragen:
- `KataklysmenApi.ausbruch(server)`: Event im Ausbruch, sonst null
- `KataklysmenApi.debuffStufe(player, DebuffType.UNTERKUEHLUNG)`
- `KataklysmenApi.eventMobTag(type)`

Für Nachhall gibt es seit M1 (Konzept Abschnitt 15) außerdem:
- `aktivesEvent(server)`: Id als Text, von den Vorzeichen bis zum Ende der Nachwirkung
- `phase(server)`: Phase als Text, z. B. `"active"`
- `arenaDimension()`: Arena-Dimension, in der kein Stalker angreift

**Skripte, die den Kalender stellen** (KubeJS, eigene Mods), müssen ruhen, solange `KataklysmenApi.info(server).kalenderGehalten()` wahr ist. Das gilt ab den Vorzeichen bis zum Ende des Ausbruchs. Sonst stellen beide den Kalender abwechselnd um, und Kataklysmen meldet das den Admins.

## Eigene Kleidung, Tränke und Getränke anmelden (ohne Code)

Alles über Tags unter `data/kataklysmen/tags/`, Einträge mit `"required": false`:

| Tag | Wirkung |
|---|---|
| `item/fellkleidung`, `fellkleidung_mittel`, `fellkleidung_leicht` | Schutz vor Kälte je Teil 0,25 / 0,2 / 0,1 |
| `item/sonnenhut`, `item/schwere_ruestung` | Hitzschlag steigt langsamer / schneller |
| `item/warme_mahlzeit`, `item/kuehlend`, `item/alkohol` | Essen und Getränke gegen Kälte und Hitze, Alkohol verschlechtert den Hitzschlag |
| `mob_effect/waermt`, `mob_effect/kuehlt` | Solange der Effekt wirkt, steigt die Unterkühlung / der Hitzschlag nicht |
| `mob_effect/frostbiss` | Bekommt ein Spieler den Effekt im Ewigen Winter, steigt die Unterkühlung sofort ein Stück |
| `block/waermequelle` | Block wärmt in der Nähe. Hat er den Zustand `lit`, nur brennend |

## Ereignisse (Server, `NeoForge.EVENT_BUS`)

| Ereignis | Wann |
|---|---|
| `KataklysmusEvent.PhaseGewechselt` | Phase oder Event-Typ hat gewechselt (`getAlt()`, `getNeu()`, `getAltesEvent()`). Erkannt im Sekundentakt. |
| `KataklysmusEvent.PulsGewechselt` | Pulsphase wechselt während des Ausbruchs (`isSturm()`). |
| `KataklysmusEvent.Beendet` | Der Ausbruch endet (`getEvent()`, `isSieg()`: Boss besiegt oder nicht). |

Jedes Ereignis trägt `getServer()` und `getInfo()` (Zustand direkt nach dem Wechsel). Anmelden geht nur auf die drei Unterklassen, nicht auf `KataklysmusEvent` selbst.

```java
@SubscribeEvent
public static void phase(KataklysmusEvent.PhaseGewechselt e) {
    if (e.getNeu() == Phase.ACTIVE && e.getInfo().event() == EventType.EWIGER_WINTER) { ... }
}
```

## Client

`de.fantasyserver.kataklysmen.client.KataklysmenClientApi.info()` gibt zurück, was der Server an den eigenen Spieler schickt:
- Event und Phase
- Stärke, auch unter freiem Himmel
- Sturm
- Nähe zum Riss
- Hinweis und Hinweisrichtung
- Texturstufe

Die Debuff-Anzeige liefert `KataklysmenClientApi.debuff(type)`. Nur auf dem Client aufrufen.

## Einbinden

Kataklysmen als `compileOnly`-Abhängigkeit, im Spiel als optionale Abhängigkeit (`type = "optional"`, `modId = "kataklysmen"`) in `neoforge.mods.toml`. Vor dem Zugriff `ModList.get().isLoaded("kataklysmen")` prüfen. Für den Spawn-Tag reicht ein Datapack-Eintrag ohne Abhängigkeit.
