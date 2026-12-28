#!/bin/bash
# Bilder aus dem echten Spiel: startet den Client unsichtbar (verstecktes Fenster, ohne Ton) mit Distant Horizons und
# Sodium aus dem Pack, arbeitet ein Vorschau-Skript ab (Befehle: client/Vorschau) und beendet sich selbst.
#   sicht.sh ../gen/sicht_nebel.txt                          ein Skript, Ordner run-sicht
#   sicht.sh ../gen/sicht_arena1.txt ../gen/sicht_arena2.txt zwei Skripte gleichzeitig, das zweite in run-sicht-b
# Mehr als zwei gehen nicht: Jeder Client braucht rund 4 GB Speicher.
# Umgebung: WEITE = Fernsicht in Chunks (64), GRENZE = Abbruch nach so vielen Sekunden (240),
#   PLAN und PLAN_B = Gelaende der Fernsicht im ersten und zweiten Lauf (SURFACE_ONLY = grob und schnell, im Pack SURFACE_THEN_CHUNKS),
#   MODS = weitere Mods aus dem Pack, Dateinamen ohne .jar, durch Komma getrennt
#   NACHBARN = auch die anderen eigenen Mods und Iron's laden, Endung ihrer Ordner (-zd fuer _tools/fremde-zd, leer fuer _tools/fremde)
# Bilder: mod/run-sicht*/screenshots, Protokolle: mod/build/sicht*.log
cd "$(dirname "$0")/.." || exit 1
[ $# -ge 1 ] && [ $# -le 2 ] || { echo "Ein oder zwei Skripte angeben"; exit 1; }
for S in "$@"; do [ -f "$S" ] || { echo "Skript fehlt: $S"; exit 1; }; done
if [ -n "$JAVA_HOME_21" ]; then export JAVA_HOME="$JAVA_HOME_21"
else for j in "C:/Program Files/Java"/jdk-21*; do [ -d "$j" ] && export JAVA_HOME="$j"; done; fi
WELT=vorschau

# ordner <Pfad> <Gelaende der Fernsicht>: Einstellungen und Welt fuer einen Lauf
ordner() {
    mkdir -p "$1/config" "$1/saves"
    rm -rf "$1/screenshots" "$1/config/kataklysmen" "$1"/config/kataklysmen-common*  # Vorgaben aus dem Code statt alter Werte
    printf '%s\n' 'earlyWindowControl = false' 'maxThreads = -1' 'versionCheck = false' > "$1/config/fml.toml"
    printf '%s\n' 'version:3955' 'lang:de_de' 'guiScale:2' 'maxFps:60' 'renderDistance:8' 'simulationDistance:5' 'pauseOnLostFocus:false' 'onboardAccessibility:false' 'tutorialStep:none' \
        'gamma:1.0' 'soundCategory_master:0.0' 'enableVsync:false' 'narrator:0' 'skipMultiplayerWarning:true' 'joinedFirstServer:true' 'graphicsMode:1' > "$1/options.txt"
    # Distant Horizons wie im Pack, nur kleinere Fernsicht, grobes Gelaende und weniger Threads
    sed -E "s/(lodChunkRenderDistanceRadius = ).*/\1${WEITE:-64}/; s/(generatorPlan = ).*/\1\"$2\"/; s/(numberOfThreads = ).*/\16/; s/(enableAutoUpdater = ).*/\1false/; s/(show(LowMemory|Replay)WarningOnStartup = ).*/\1false/" \
        ../../../config/DistantHorizons.toml > "$1/config/DistantHorizons.toml"
    # Eine vorhandene Welt samt fertiger Fernsicht mitnutzen, das spart das Erzeugen
    if [ "$1" != run-sicht ] && [ ! -d "$1/saves/$WELT" ] && [ -d "run-sicht/saves/$WELT" ]; then cp -r "run-sicht/saves/$WELT" "$1/saves/"; fi
}
# lauf <Skript> <''|B> <Protokoll>
lauf() { timeout "${GRENZE:-240}" ./gradlew "runSicht$2" "-Pvorschau=$1" "-Pzusatzmods=${MODS:-}" "-Pnachbarn=${NACHBARN-keine}" --console=plain > "$3" 2>&1; echo "$?" > "$3.ende"; }
melde() {
    echo "$1: Ende mit $(cat "$2.ende")"
    grep -E 'Vorschau: (Fehler|unbekannt|Biom|Skript|Welt|Naher Nebel)|Distant Horizons .*(angebunden|passt nicht|nicht erneuert)|: (error|Fehler):|Mixin apply.*failed|What went wrong|Missing (textures|model).*kataklysmen|Exception.*kataklysmen|at de\.fantasyserver' "$2" \
        | sed 's/^.*\]: //' | sort | uniq -c | cut -c1-240 | head -30
    ls "$3/screenshots" 2> /dev/null | tr '\n' ' '; echo
}

mkdir -p build
ordner run-sicht "${PLAN:-SURFACE_ONLY}"
[ $# = 2 ] && ordner run-sicht-b "${PLAN_B:-SURFACE_ONLY}"
# Erst bauen, sonst stoeren sich die beiden Laeufe dabei
./gradlew gametestClasses jarsSicht jarsSichtB "-Pzusatzmods=${MODS:-}" "-Pnachbarn=${NACHBARN-keine}" --console=plain > build/sicht.log 2>&1 || { grep -E 'error:|Fehler:|went wrong' -A 3 build/sicht.log | head -20; exit 1; }
lauf "$1" '' build/sicht.log &
[ $# = 2 ] && lauf "$2" B build/sicht-b.log &
wait
melde "$(basename "$1")" build/sicht.log run-sicht
[ $# = 2 ] && melde "$(basename "$2")" build/sicht-b.log run-sicht-b
exit "$(cat build/sicht.log.ende)"
