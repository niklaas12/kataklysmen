package de.fantasyserver.kataklysmen.boss;

/** Markiert Bosse und ihre Teil-Entities (Arme, Saeulen usw.): Event-Blitze und Debuff-Regeln lassen sie aus. */
public interface BossTeil {
    /** Zeigt das Modell diesen Knochen gerade (z. B. den Riss nur, solange der Arm liegt)? Nur Client. */
    default boolean zeigt(String knochen) {
        return true;
    }

    /** Naehme dieser Knochen einem Spieler die Sicht, der gerade darin feststeckt? Er sieht ihn dann nicht. Nur Client. */
    default boolean verdeckt(String knochen) {
        return false;
    }
}
