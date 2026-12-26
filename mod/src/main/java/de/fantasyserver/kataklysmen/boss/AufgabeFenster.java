package de.fantasyserver.kataklysmen.boss;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Ein offenes Zeitfenster einer Aufgabe (Abschnitt 16.3). Eine Aufgabe zaehlt nur im Fenster (der Telegraph
 * leuchtet). Die Anforderung (Zahl der Treffer, Stapel, Befreiungen) richtet sich nach der Stufe des Angriffs,
 * nicht nach den lebenden Spielern.
 */
public final class AufgabeFenster {
    public final Aufgabe aufgabe;
    public final int stufe;
    /** Ziel bei Blocken und Buffen, sonst null. */
    @Nullable public final UUID ziel;
    public final long start, ende;
    public final int benoetigt;
    public int fortschritt;
    private boolean beendet;
    @Nullable private final Consumer<AufgabeFenster> beiErfolg, beiMisserfolg;

    AufgabeFenster(Aufgabe aufgabe, int stufe, @Nullable UUID ziel, long start, long ende, int benoetigt,
                   @Nullable Consumer<AufgabeFenster> beiErfolg, @Nullable Consumer<AufgabeFenster> beiMisserfolg) {
        this.aufgabe = aufgabe;
        this.stufe = stufe;
        this.ziel = ziel;
        this.start = start;
        this.ende = ende;
        this.benoetigt = Math.max(1, benoetigt);
        this.beiErfolg = beiErfolg;
        this.beiMisserfolg = beiMisserfolg;
    }

    public boolean offen(long now) {
        return !beendet && now >= start && now < ende;
    }

    public boolean beendet() {
        return beendet;
    }

    public boolean erfuellt() {
        return fortschritt >= benoetigt;
    }

    /** Ein passender Beitrag eines Spielers im Fenster. */
    void beitrag() {
        if (beendet) return;
        fortschritt++;
        if (erfuellt()) {
            beendet = true;
            if (beiErfolg != null) beiErfolg.accept(this);
        }
    }

    /** Neutral beenden, weder Erfolg noch Misserfolg: Der Boss wechselt die Phase oder stirbt und ist nicht angreifbar. */
    void abbrechen() {
        beendet = true;
    }

    /** Fenster abgelaufen ohne Erfolg: Gruppenschaden und Debuff-Stufen, nie ein sofortiger Tod (macht der Boss). */
    void ablauf() {
        if (beendet) return;
        beendet = true;
        if (beiMisserfolg != null) beiMisserfolg.accept(this);
    }
}
