package de.fantasyserver.kataklysmen.season;

import com.teamtea.eclipticseasons.api.EclipticSeasonsApi;
import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Method;

/**
 * Anbindung an Ecliptic Seasons (Abschnitt 4), geprueft gegen 0.15.6.0.1.
 * <ul>
 * <li>Gelesen wird ueber die offizielle API ({@link EclipticSeasonsApi}).</li>
 * <li>Der Kalender wird ueber {@code SolarDataManager.getSolarTermsDay/setSolarTermsDay/sendAndUpdate} festgehalten.
 * Diese Methoden sind oeffentlich, aber nicht Teil der API: Sie werden beim Serverstart per Reflection gesucht.
 * Fehlen sie, wird das Festhalten abgeschaltet statt abzustuerzen (Schutzschicht).</li>
 * </ul>
 * Kalender-Mathematik in 0.15.6: Term-Index = (Tag / LastingDaysOfEachTerm) % 24, Index 0 = Fruehlingsanfang,
 * 6 Terme je Jahreszeit. Der Tag zaehlt ueber die Jahre weiter.
 */
public final class SeasonBridge {
    public static final int TERMS_PER_SEASON = 6;
    private static final String SDM = "com.teamtea.eclipticseasons.common.core.solar.SolarDataManager";

    private static boolean checked;
    private static boolean holdAvailable;
    private static String problem = "";
    private static Method mGet, mGetDay, mSetDay, mSend;

    private SeasonBridge() {}

    /** Beim Serverstart: prueft, ob die internen Methoden fuer das Festhalten vorhanden sind. */
    public static void check() {
        checked = true;
        try {
            Class<?> c = Class.forName(SDM);
            mGet = c.getMethod("get", ServerLevel.class);
            mGetDay = c.getMethod("getSolarTermsDay");
            mSetDay = c.getMethod("setSolarTermsDay", int.class);
            mSend = c.getMethod("sendAndUpdate", ServerLevel.class);
            holdAvailable = true;
            problem = "";
        } catch (Throwable e) {
            holdAvailable = false;
            problem = e.getClass().getSimpleName() + ": " + e.getMessage();
            Kataklysmen.LOGGER.warn("Ecliptic Seasons: Kalender-Festhalten abgeschaltet, interne Methoden fehlen ({}). Events laufen ohne Festhalten.", problem);
        }
    }

    public static boolean holdAvailable() {
        if (!checked) check();
        return holdAvailable;
    }

    public static String problem() {
        return problem;
    }

    private static EclipticSeasonsApi api() {
        return EclipticSeasonsApi.getInstance();
    }

    public static boolean seasonsEnabled(ServerLevel level) {
        try {
            return api().isSeasonEnabled(level);
        } catch (Throwable e) {
            return false;
        }
    }

    /** Laenge eines Terms in Tagen, zur Laufzeit gelesen (im Pack 24). */
    public static int termLength(ServerLevel level) {
        try {
            return Math.max(1, api().getLastingDaysOfEachTerm(level));
        } catch (Throwable e) {
            return 24;
        }
    }

    public static int seasonLength(ServerLevel level) {
        return termLength(level) * TERMS_PER_SEASON;
    }

    /** Aktueller Ecliptic-Tag (absolut). */
    public static int day(ServerLevel level) {
        if (holdAvailable()) {
            try {
                Object sdm = mGet.invoke(null, level);
                return (int) mGetDay.invoke(sdm);
            } catch (Throwable ignored) {
                // weiter mit der API
            }
        }
        try {
            return api().getSolarDays(level);
        } catch (Throwable e) {
            return 0;
        }
    }

    /** Setzt den Ecliptic-Tag und schickt ihn an die Clients. false = nicht moeglich. */
    public static boolean setDay(ServerLevel level, int day) {
        if (!holdAvailable()) return false;
        try {
            Object sdm = mGet.invoke(null, level);
            mSetDay.invoke(sdm, day);
            mSend.invoke(sdm, level);
            return true;
        } catch (Throwable e) {
            holdAvailable = false;
            problem = e.getClass().getSimpleName() + ": " + e.getMessage();
            Kataklysmen.LOGGER.warn("Ecliptic Seasons: setSolarTermsDay schlug fehl ({}), Festhalten abgeschaltet.", problem);
            return false;
        }
    }

    // ------------------------------------------------------------------ Kalender-Mathematik

    /** Absoluter Index der Jahreszeit, in der dieser Tag liegt (zaehlt ueber die Jahre weiter). */
    public static long seasonIndex(int day, int seasonLength) {
        return Math.floorDiv(day, seasonLength);
    }

    /** 0 Fruehling, 1 Sommer, 2 Herbst, 3 Winter. */
    public static int seasonOf(int day, int seasonLength) {
        return (int) Math.floorMod(seasonIndex(day, seasonLength), 4L);
    }

    /** Liegt der Tag im letzten Term seiner Jahreszeit (Vorzeichen-Fenster)? */
    public static boolean inWindow(int day, int termLength) {
        int seasonLength = termLength * TERMS_PER_SEASON;
        return Math.floorMod(day, seasonLength) >= termLength * (TERMS_PER_SEASON - 1);
    }

    /** Letzter Tag der Jahreszeit, in der dieser Tag liegt (= Kalender-Haltewert). */
    public static int lastDayOfSeason(int day, int seasonLength) {
        return (int) ((seasonIndex(day, seasonLength) + 1) * seasonLength - 1);
    }

    /**
     * Letzter Tag der naechsten Jahreszeit {@code season} ab diesem Tag (die laufende zaehlt mit). Nur vorwaerts, damit
     * die Jahre weiterzaehlen.
     */
    public static int lastDayOfNext(int day, int seasonLength, int season) {
        long idx = seasonIndex(day, seasonLength);
        while (Math.floorMod(idx, 4L) != season) idx++;
        return (int) ((idx + 1) * seasonLength - 1);
    }

    /** Erster Tag des letzten Terms der Jahreszeit, in der der Haltewert liegt. */
    public static int windowStartDay(int holdDay, int termLength) {
        return holdDay - termLength + 1;
    }

    public static int currentSeason(ServerLevel level) {
        return seasonOf(day(level), seasonLength(level));
    }

    public static String termName(ServerLevel level) {
        try {
            return api().getSolarTerm(level).name().toLowerCase(java.util.Locale.ROOT);
        } catch (Throwable e) {
            return "?";
        }
    }
}
