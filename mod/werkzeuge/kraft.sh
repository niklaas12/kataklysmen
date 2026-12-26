#!/bin/bash
# Kraftprobe mit echten Spielerdateien (*.dat, aus world/playerdata).
#   kraft.sh werte <ordner>              misst je Datei Schaden, Heilung und was sie aushaelt
#   kraft.sh kampf <ordner> [EVENT ...]  ganze Kaempfe gegen die Bosse dieser Events, bis zu drei gleichzeitig (Vorgabe ASCHESOMMER);
#                                        STEHT=true: der Spieler bleibt neben dem Boss stehen, sonst laeuft er und weicht aus. AUSWEICHEN=0.8: so oft kommt er
#                                        rechtzeitig aus einem Zeichen heraus. TREFFER=true: jeder schwere Treffer. ALT=true: Regeln von 0.3.0, ALT=040: von 0.4.0.
#                                        OHNESCHILD=true: Nebenhand leer (auch bei werte)
# Ergebnis: Zeilen mit KRAFT, volle Protokolle mod/build/kraft*.log
ART="$1"; D="$(cygpath -m "$(realpath "$2")")"; shift 2; cd "$(dirname "$0")/.." || exit 1
if [ -n "$JAVA_HOME_21" ]; then export JAVA_HOME="$JAVA_HOME_21"
else for j in "C:/Program Files/Java"/jdk-21*; do [ -d "$j" ] && export JAVA_HOME="$j"; done; fi
[ $# = 0 ] && set -- ASCHESOMMER
./gradlew gametestClasses --console=plain > build/kraft.log 2>&1 || { echo "Bauen fehlgeschlagen"; grep -aE -A2 "(error|Fehler):" build/kraft.log | head -30; exit 1; }
N=("" B C); i=0
for E in "$@"; do
    L="${N[$((i % 3))]}"; o="run-kraft${L:+-${L,,}}"; rm -rf "$o"/config/kataklysmen-common*
    { ./gradlew "runGameTestServerKraft$L" "-Pspieler=$D" "-Pkraftboss=$E" "-Pnurkampf=$([ "$ART" = kampf ] && echo true || echo false)" "-Palteregeln=${ALT:-false}" "-Psteht=${STEHT:-false}" "-Ptreffer=${TREFFER:-false}" "-Pohneschild=${OHNESCHILD:-false}" "-Pausweichen=${AUSWEICHEN:-0.8}" --console=plain > "build/kraft-$E.log" 2>&1
      echo "== $E"; grep -oE 'KRAFT.*' "build/kraft-$E.log" || grep -E "error:|Caused by|failed at|Missing" "build/kraft-$E.log" | head -10; } &
    i=$((i + 1)); [ $((i % 3)) = 0 ] && wait
done
wait
