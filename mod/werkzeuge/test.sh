#!/bin/bash
# Baut den Mod und fuehrt die GameTests aus. Gibt nur das Ergebnis und echte Fehler aus.
#   test.sh               bauen und testen (rund 40 s)
#   test.sh 3             dreimal gleichzeitig in eigenen Ordnern (run, run-b, run-c), um wacklige Tests zu finden
#   test.sh kompilieren   nur kompilieren
#   test.sh kompat        mit den echten Jars von Fremde, Braumeister, Farmer's Delight, Let's Do, Iron's Spells, Carry On
#   test.sh zauber        Zauber und Deko aller eigenen Mods mit Iron's Spells; deren Jars vorher bauen. NACHBARN=-zd fuer Arbeitskopien
#   test.sh alles         normaler Lauf und kompat gleichzeitig
#   test.sh voll          alles auf einmal: drei normale Laeufe und kompat (vier Server, vor einer Auslieferung)
# Volle Protokolle: mod/build/test.log, test-B.log, test-C.log, test-Kompat.log
cd "$(dirname "$0")/.." || exit 1
if [ -n "$JAVA_HOME_21" ]; then export JAVA_HOME="$JAVA_HOME_21"
else for j in "C:/Program Files/Java"/jdk-21*; do [ -d "$j" ] && export JAVA_HOME="$j"; done; fi
mkdir -p build
# Immer mit den Vorgaben aus dem Code testen: Eine vorhandene Config-Datei behaelt sonst ihre alten Werte
rm -rf run{,-b,-c,-kompat,-zauber}/config/kataklysmen run{,-b,-c,-kompat,-zauber}/config/kataklysmen-common*

# melde <Name> <Ergebnis> <Protokoll>
melde() {
    # Bricht der Server schon beim Laden ab, meldet Gradle trotzdem Erfolg
    if [ "$2" = 0 ] && [ "$1" != Kompilieren ] && [ "$1" != Bauen ] && ! grep -qE 'All [0-9]+ required tests passed' "$3"; then
        echo "$1: FEHLER, es liefen keine Tests"
        grep -aE -A4 'Loading errors|Failed to start' "$3" | head -15 | cut -c1-250
        return
    fi
    if [ "$2" = 0 ]; then echo "$1: OK $(grep -oE 'All [0-9]+ required tests passed' "$3")"
    else
        echo "$1: FEHLER"
        grep -E -A1 '\.java:[0-9]+: (error|Fehler)' "$3" | sed 's|.*kataklysmen[\\/]||' | cut -c1-260 | head -60
        grep -E 'failed at' "$3" | grep -v '(optional)' | sed -E 's/.*Reporter\]: //; s/ failed at [-0-9, ]+[!.]/:/' | cut -c1-400 | sort -u | head -30
        grep -qE 'failed at|: (error|Fehler)' "$3" || grep -vE '^\s+at |Warnung' "$3" | tail -20 | cut -c1-250
    fi
    # Daten, die das Spiel verwirft, sind auch bei gruenen Tests ein Fehler
    grep -E "Couldn't parse|Parsing error|Failed to (load|parse)|Couldn't load tag" "$3" | grep -i kataklysmen | cut -c1-300 | sort -u | head -10
}

if [ "$1" = "kompilieren" ]; then
    ./gradlew compileJava compileGametestJava --console=plain > build/test.log 2>&1; E=$?
    melde Kompilieren $E build/test.log; exit $E
fi
if [ "$1" = "voll" ]; then LAEUFE="A B C Kompat"
elif [ "$1" = "zauber" ]; then LAEUFE="Zauber"
elif [ "$1" = "kompat" ] || [ "$1" = "alles" ]; then
    LAEUFE="Kompat"; [ "$1" = "alles" ] && LAEUFE="A Kompat"
elif [ "${1:-1}" != 1 ]; then LAEUFE="A B C"
else
    ./gradlew build runGameTestServer --console=plain > build/test.log 2>&1; E=$?
    melde Lauf $E build/test.log; exit $E
fi
./gradlew build gametestClasses --console=plain > build/test.log 2>&1 || { melde Bauen 1 build/test.log; exit 1; }
rm -f build/ende-*
protokoll() { [ "$1" = A ] && echo build/test.log || echo "build/test-$1.log"; }
for L in $LAEUFE; do
    # Eigene Gradle-Aufrufe, damit jedes Protokoll fuer sich steht
    { ./gradlew "runGameTestServer${L#A}" "-Pnachbarn=$NACHBARN" --console=plain > "$(protokoll $L)" 2>&1; echo $? > "build/ende-$L"; } &
done
wait
S=0
for L in $LAEUFE; do E=$(cat "build/ende-$L"); grep -qE 'All [0-9]+ required tests passed' "$(protokoll $L)" || E=$((E + 1)); melde "Lauf $L" "$E" "$(protokoll $L)"; S=$((S + E)); done
exit $S
