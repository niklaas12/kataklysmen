package de.fantasyserver.kataklysmen.debuff;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Ein Debuff je Kataklysmus (Abschnitt 5 und 9). Die Stufen-Namen stehen in den Sprachdateien. */
public enum DebuffType {
    UNTERKUEHLUNG,
    HITZSCHLAG,
    AUFGELADEN,
    POLLEN,
    SCHLAFLOS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "kataklysmen.debuff." + id();
    }

    @Nullable
    public static DebuffType byId(String id) {
        for (DebuffType t : values()) if (t.id().equals(id)) return t;
        return null;
    }
}
