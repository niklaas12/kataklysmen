package de.fantasyserver.kataklysmen.core;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Zustaende des Ablaufs (Abschnitt 2). */
public enum Phase {
    /** Zufallszeit laeuft. */
    COOLDOWN,
    /** Event ist scharf und wartet auf das Vorzeichen-Fenster (letzter Term der Jahreszeit). */
    ARMED,
    /** Vorzeichen. */
    WARNING,
    /** Ausbruch, Ausbreitung, Raidboss. */
    ACTIVE,
    /** Nachwirkung, Effekte klingen ab. */
    FADING;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Belegt dieser Zustand den Event-Slot (kein neues Omen moeglich)? */
    public boolean busy() {
        return this == WARNING || this == ACTIVE || this == FADING;
    }

    @Nullable
    public static Phase byId(String id) {
        for (Phase p : values()) if (p.id().equals(id)) return p;
        return null;
    }
}
