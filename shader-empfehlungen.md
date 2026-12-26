# Shader-Einstellungen für die Ewige Nacht

Während der Ewigen Nacht gibt es keinen Mond und keine Sterne. Ohne Shader blendet der Mod beides selbst aus. Complementary zeichnet Himmel, Mond und Sterne aber selbst, deshalb legt der Mod mit Shader nur einen starken Dunkel-Filter über das Bild. Damit die Nacht trotzdem stimmt, stellt bitte zwei Dinge im Shaderpack um.

Gilt für beide Packs des Servers: **Complementary Reimagined r5.10** und **Complementary Unbound r5.10** (jeweils mit Euphoria Patches 1.11.2).

## So geht's

1. Optionen → Grafikeinstellungen → **Shaderpakete …** → das Pack auswählen → **Shader-Einstellungen …**.
2. **Atmosphere** → **Night Star Amount** auf **Off**.
3. **Atmosphere** → **Sun / Moon** → **Sun/Moon Style** auf **Reimagined**.
4. Mit **Anwenden** übernehmen.

Ab Werk steht der Mond-Stil auf „Set by Style“. Im Reimagined-Pack ist das schon Reimagined, dort reicht Schritt 2. Im Unbound-Pack ist es der Unbound-Mond, dort ist Schritt 3 nötig.

Die Einstellungen im Pack selbst sind englisch. Die Namen oben sind genau so zu finden.

## Gut zu wissen

- Die Einstellungen gelten immer, nicht nur in der Ewigen Nacht. Auch in normalen Nächten gibt es dann keine Sterne.
- Beim Mond-Stil „Reimagined“ zeichnet der Shader den normalen Minecraft-Mond. Die Unbound-Stile rechnen einen eigenen, helleren Mond mit Schein.
- Wer möchte, schaltet zusätzlich **Aurora Borealis Style** und **Night Nebulae** (beide unter **Atmosphere**) aus. Sonst können in der Ewigen Nacht Polarlichter oder Nebel am Himmel stehen. Dabei soll der einzige Lichtpunkt am Himmel der Hinweis auf den Riss sein.
- Iris speichert die Einstellungen im Ordner `shaderpacks` in einer Textdatei mit dem Namen des Packs. Dort stehen die beiden Werte als `NIGHT_STAR_AMOUNT=0` und `SUN_MOON_STYLE_DEFINE=1`.
