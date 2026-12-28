package de.fantasyserver.kataklysmen.weather;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Im Ewigen Winter liegt ueberall Schnee, auch in Wueste, Dschungel und Savanne. Ecliptic Seasons fuehrt je Biom eine Schneehoehe
 * von 0 bis 100 und zeichnet daraus die Decke (nah und in der Fernsicht), von selbst waechst sie aber nur in Biomen, in denen es
 * zur Jahreszeit schneit. Hier wird sie waehrend des Events fuer alle Biome angehoben.
 * <p>
 * Reine Anzeige: Es wird kein Block gesetzt, Bauten und Felder bleiben, wie sie sind. Nach dem Event laesst Ecliptic den Schnee in
 * warmen Biomen selbst tauen, nur in Biomen ohne Niederschlag (Wueste) nicht, das uebernimmt {@link #takt}.
 * <p>
 * Schutzschicht wie bei {@link WeatherControl}: {@code WeatherManager} ist interne API. Fehlt etwas, bleibt nur die Decke aus.
 */
public final class Schneedecke {
    private static final String WM = "com.teamtea.eclipticseasons.common.core.biome.WeatherManager";
    /** Zuwachs und Abtauen je Sekunde: Nach knapp einer Minute ist alles weiss. */
    private static final int WACHSEN = 2, TAUEN = 1;
    private static boolean geprueft;
    private static Method mListe, mHoehe, mSetzen, mSenden;
    /** Seit dem letzten Paket veraendert, seit wie vielen Sekunden. */
    private static int offen;
    private static Field fBiom;

    private Schneedecke() {}

    private static boolean bereit() {
        if (!geprueft) {
            geprueft = true;
            try {
                Class<?> w = Class.forName(WM), b = Class.forName(WM + "$BiomeWeather");
                fBiom = b.getField("biomeHolder");
                mHoehe = b.getMethod("getSnowDepth");
                mSetzen = b.getMethod("setSnowDepth", float.class);
                mSenden = w.getMethod("sendBiomePacket", ServerLevel.class, java.util.ArrayList.class, List.class);
                mListe = w.getMethod("getBiomeList", Level.class);
            } catch (Throwable e) {
                aus(e);
            }
        }
        return mListe != null;
    }

    private static void aus(Throwable e) {
        mListe = null;
        Kataklysmen.LOGGER.warn("Ecliptic Seasons: Schneedecke des Ewigen Winters abgeschaltet ({}: {}).", e.getClass().getSimpleName(), e.getMessage());
    }

    /** Einmal je Sekunde. {@code winter} = der Ewige Winter laeuft. */
    public static void takt(ServerLevel l, boolean winter) {
        if (!bereit()) return;
        winter &= KataklysmenConfig.SCHNEEDECKE_UEBERALL.get();
        try {
            if (!(mListe.invoke(null, l) instanceof List<?> liste)) return;
            boolean anders = false;
            for (Object w : liste) {
                int h = ((Number) mHoehe.invoke(w)).intValue(), neu = h;
                if (winter) neu = Math.min(100, h + WACHSEN);
                else if (h > 0 && fBiom.get(w) instanceof Holder<?> b && b.value() instanceof Biome biom && trockenWarm(biom)) neu = Math.max(0, h - TAUEN);
                if (neu == h) continue;
                mSetzen.invoke(w, (float) neu);
                anders = true;
            }
            // Ecliptic schickt die Hoehen nur, solange die Spielregel doWeatherCycle an ist: alle fuenf Sekunden selbst
            if (anders || offen > 0) offen++;
            if (offen >= 5) {
                offen = 0;
                if (!l.players().isEmpty()) mSenden.invoke(null, l, liste, l.players());
            }
        } catch (Throwable e) {
            aus(e);
        }
    }

    /** Hier laege der Schnee sonst fuer immer: Ohne Niederschlag rechnet Ecliptic das Biom nicht weiter. */
    private static boolean trockenWarm(Biome b) {
        return !b.getModifiedClimateSettings().hasPrecipitation() && b.getBaseTemperature() >= 0.15f;
    }

    /** Mittlere Schneehoehe aller Biome, 0 bis 100, oder -1, wenn unbekannt. */
    public static int mittel(Level l) {
        if (!bereit()) return -1;
        try {
            if (mListe.invoke(null, l) instanceof List<?> liste && !liste.isEmpty()) {
                int summe = 0;
                for (Object w : liste) summe += ((Number) mHoehe.invoke(w)).intValue();
                return summe / liste.size();
            }
        } catch (Throwable e) {
            aus(e);
        }
        return -1;
    }

    /** Schneehoehe 0 bis 100 oder -1, wenn unbekannt. */
    public static int hoehe(Level l, Holder<Biome> biom) {
        if (!bereit()) return -1;
        try {
            if (mListe.invoke(null, l) instanceof List<?> liste)
                for (Object w : liste) if (fBiom.get(w) instanceof Holder<?> b && b.value() == biom.value()) return ((Number) mHoehe.invoke(w)).intValue();
        } catch (Throwable e) {
            aus(e);
        }
        return -1;
    }
}
