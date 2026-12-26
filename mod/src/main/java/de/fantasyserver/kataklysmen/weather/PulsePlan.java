package de.fantasyserver.kataklysmen.weather;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import net.minecraft.util.RandomSource;

/**
 * Pulsplan (Abschnitt 8): Der Hauptsturm liegt nachts. Tagsueber hoechstens ein kurzer Sturm, zufaellig gelegt,
 * nie zweimal am Tag, und mindestens {@code pulsTagRuheMinMin} am Stueck Ruhe.
 * <p>
 * Der "Tag" ist hier das Ruhefenster vom Ende des Nachtsturms bis zum Beginn des naechsten. Der Plan fuer jedes
 * Fenster wird einmal gewuerfelt und in {@link CataclysmData} gespeichert, damit er einen Neustart uebersteht.
 * Die Ruhe-Vorgabe hat Vorrang: Laesst das Fenster keinen Sturm mit Mindestdauer zu, gibt es an dem Tag keinen.
 */
public final class PulsePlan {
    private PulsePlan() {}

    /** Aktualisiert {@code d.pulseStorm} und {@code d.pulseLeft} fuer die Tageszeit {@code dayTime} (absolut). */
    public static void update(CataclysmData d, long dayTime, RandomSource random) {
        if (d.runtime < d.pulsBefehlBis) {
            d.pulseStorm = d.pulsBefehlSturm;
            d.pulseNight = false;
            d.pulseSinceStormEnd = -1;
            d.pulseLeft = d.pulsBefehlBis - d.runtime;
            return;
        }
        int nightStart = KataklysmenConfig.PULS_NACHT_START.get();
        int nightEnd = KataklysmenConfig.PULS_NACHT_ENDE.get();
        int window = Math.floorMod(nightStart - nightEnd, 24000);
        long key = Math.floorDiv(dayTime - nightEnd, 24000L);
        int o = (int) Math.floorMod(dayTime - nightEnd, 24000L);

        if (o >= window) {
            d.pulseStorm = true;
            d.pulseNight = true;
            d.pulseSinceStormEnd = -1;
            d.pulseLeft = 24000 - o;
            return;
        }
        d.pulseNight = false;
        if (d.pulsePlanDay != key) plan(d, key, window, random);
        int s = d.pulseDayStart;
        int e = s + d.pulseDayLength;
        if (s >= 0 && o >= s && o < e) {
            d.pulseStorm = true;
            d.pulseSinceStormEnd = -1;
            d.pulseLeft = e - o;
        } else {
            d.pulseStorm = false;
            d.pulseSinceStormEnd = (s >= 0 && o >= e) ? o - e : o;
            d.pulseLeft = (s >= 0 && o < s) ? s - o : window - o;
        }
    }

    private static void plan(CataclysmData d, long key, int window, RandomSource random) {
        d.pulsePlanDay = key;
        d.pulseDayStart = -1;
        d.pulseDayLength = 0;
        if (random.nextDouble() >= KataklysmenConfig.PULS_TAG_CHANCE.get()) return;
        int ruhe = (int) (KataklysmenConfig.PULS_TAG_RUHE_MIN_MIN.get() * 1200);
        int min = (int) (KataklysmenConfig.PULS_TAG_MIN_DAUER_MIN.get() * 1200);
        int max = Math.max(min, (int) (KataklysmenConfig.PULS_TAG_MAX_DAUER_MIN.get() * 1200));
        int len = min + (max > min ? random.nextInt(max - min + 1) : 0);
        len = Math.min(len, window - ruhe);
        if (len < min || len <= 0) return;
        // Gueltige Starts: davor mindestens 'ruhe' Ruhe (s >= ruhe) oder danach (s <= window - len - ruhe).
        int lowEnd = window - len - ruhe; // [0, lowEnd]
        int highStart = ruhe;             // [ruhe, window - len]
        int highEnd = window - len;
        int lowCount = Math.max(0, lowEnd + 1);
        int highCount = Math.max(0, highEnd - highStart + 1);
        if (lowCount + highCount == 0) return;
        int pick = random.nextInt(lowCount + highCount);
        d.pulseDayStart = pick < lowCount ? pick : highStart + (pick - lowCount);
        d.pulseDayLength = len;
    }
}
