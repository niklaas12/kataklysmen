package de.fantasyserver.kataklysmen.core;

import de.fantasyserver.kataklysmen.debuff.DebuffType;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Die fuenf Kataklysmen (Abschnitt 1). {@code season} ist der Index der Jahreszeit in Ecliptic Seasons
 * (0 Fruehling, 1 Sommer, 2 Herbst, 3 Winter) oder -1 fuer das Sonderevent ohne Jahreszeit.
 */
public enum EventType {
    EWIGER_WINTER(3, DebuffType.UNTERKUEHLUNG, "winterherz", true),
    ASCHESOMMER(1, DebuffType.HITZSCHLAG, "glutfuerst", false),
    STURMFRONT(2, DebuffType.AUFGELADEN, "sturmauge", true),
    WUCHERUNG(0, DebuffType.POLLEN, "urwuchs", false),
    EWIGE_NACHT(-1, DebuffType.SCHLAFLOS, "lichtschlinger", false);

    public final int season;
    public final DebuffType debuff;
    /** Name des Bosses, zugleich Name der Arena-Vorlage (data/kataklysmen/structure/arena/&lt;boss&gt;.nbt). */
    public final String boss;
    /** Hat das Event Regen/Gewitter in der Sturmphase (Abschnitt 8)? Sonst wird das Wetter klar gehalten. */
    public final boolean hasWeather;

    EventType(int season, DebuffType debuff, String boss, boolean hasWeather) {
        this.season = season;
        this.debuff = debuff;
        this.boss = boss;
        this.hasWeather = hasWeather;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Haelt dieses Event den Kalender fest? Die Ewige Nacht nicht. */
    public boolean holdsCalendar() {
        return season >= 0;
    }

    public String translationKey() {
        return "kataklysmen.event." + id();
    }

    @Nullable
    public static EventType forSeason(int season) {
        for (EventType t : values()) if (t.season == season) return t;
        return null;
    }

    @Nullable
    public static EventType byId(String id) {
        for (EventType t : values()) if (t.id().equals(id)) return t;
        return null;
    }
}
