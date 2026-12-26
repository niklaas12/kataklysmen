package de.fantasyserver.kataklysmen.boss;

import java.util.Locale;

/** Die fuenf Aufgaben (Abschnitt 16.3). Jede ergibt sich aus der Aktion, die der Boss verlangt. */
public enum Aufgabe {
    BLOCKEN,
    DEBUFFEN,
    BUFFEN,
    FERNKAMPF,
    NAHKAMPF;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Hat die Aufgabe ein Ziel unter den Spielern (Blocken, Buffen)? Das Ziel rotiert. */
    public boolean hasTarget() {
        return this == BLOCKEN || this == BUFFEN;
    }
}
