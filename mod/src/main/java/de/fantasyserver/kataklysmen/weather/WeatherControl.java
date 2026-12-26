package de.fantasyserver.kataklysmen.weather;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Wetterhoheit (Abschnitt 8). Das Soll kommt allein aus dem gespeicherten Zustand, hier wird nur abgeglichen.
 * <p>
 * Stand Ecliptic Seasons 0.15.6: Das Biom-Wetter haengt am globalen Wetter der Welt
 * ({@code WeatherManager.isRainingOrSnowAtBiome} liefert {@code level.isRaining()} fuer jedes Biom mit Wetterdaten),
 * und Ecliptic setzt selbst ueber {@code ServerLevelData} Regen- und Klarzeiten. Gesteuert wird deshalb ueber die
 * globalen Wetterwerte ({@code setWeatherParameters}, dasselbe wie {@code /weather}), dazu je Biom ueber
 * {@code WeatherManager.getBiomeList/setBiomeWeather}, damit Ecliptics Biomdaten (letzter Regen, Wettereffekt)
 * dazu passen. Damit stimmt auch das globale {@code Level.isRaining()}, das MineColonies prueft.
 * <p>
 * Schutzschicht: {@code WeatherManager} ist interne API. Fehlt eine Methode, wird die Wettersteuerung abgeschaltet.
 */
public final class WeatherControl {
    public enum Soll {
        /** Der Mod greift nicht ein (Ecliptic Seasons steuert). */
        FREI,
        KLAR,
        REGEN,
        GEWITTER
    }

    private static final String WM = "com.teamtea.eclipticseasons.common.core.biome.WeatherManager";
    private static boolean checked;
    private static boolean available;
    private static String problem = "";
    private static Method mBiomeList, mSetBiomeWeather;

    private WeatherControl() {}

    public static void check() {
        checked = true;
        try {
            Class<?> c = Class.forName(WM);
            Class<?> bw = Class.forName(WM + "$BiomeWeather");
            mBiomeList = c.getMethod("getBiomeList", net.minecraft.world.level.Level.class);
            mSetBiomeWeather = c.getMethod("setBiomeWeather", ServerLevel.class, bw, int.class);
            available = true;
            problem = "";
        } catch (Throwable e) {
            available = false;
            problem = e.getClass().getSimpleName() + ": " + e.getMessage();
            Kataklysmen.LOGGER.warn("Ecliptic Seasons: Wettersteuerung abgeschaltet, WeatherManager-Methoden fehlen ({}). Events laufen ohne Event-Wetter.", problem);
        }
    }

    public static boolean available() {
        if (!checked) check();
        return available;
    }

    public static String problem() {
        return problem;
    }

    /**
     * Gleicht das Wetter der Oberwelt mit dem Soll ab. {@code dauer} = wie lange das Soll mindestens gelten soll
     * (Restdauer der Pulsphase plus Reserve), damit Ecliptic nicht vorher umschaltet.
     *
     * @return true, wenn etwas geaendert wurde
     */
    public static boolean apply(ServerLevel level, Soll soll, int dauer) {
        if (soll == Soll.FREI || !available()) return false;
        boolean rain = soll != Soll.KLAR;
        boolean thunder = soll == Soll.GEWITTER;
        int rest = remaining(level, rain);
        // Die gespeicherten Flags vergleichen: level.isRaining() blendet ueber Ticks ein und hinkt hinterher.
        boolean wrong = rainFlag(level) != rain || thunderFlag(level) != thunder;
        if (!wrong && rest >= dauer / 2) return false;
        level.setWeatherParameters(rain ? 0 : dauer, rain ? dauer : 0, rain, thunder);
        setBiomes(level, rain ? dauer : 0);
        return wrong;
    }

    /** Gibt das Wetter an Ecliptic Seasons zurueck: klar mit Restzeit 0, Ecliptic wuerfelt selbst neu. */
    public static void release(ServerLevel level) {
        level.setWeatherParameters(0, 0, false, false);
        if (available()) setBiomes(level, 0);
    }

    /** Gespeichertes Regen-Flag der Welt (das Ziel, zu dem level.isRaining() hinblendet). */
    public static boolean rainFlag(ServerLevel level) {
        return level.getLevelData() instanceof ServerLevelData d ? d.isRaining() : level.isRaining();
    }

    public static boolean thunderFlag(ServerLevel level) {
        return level.getLevelData() instanceof ServerLevelData d ? d.isThundering() : level.isThundering();
    }

    private static int remaining(ServerLevel level, boolean rain) {
        if (level.getLevelData() instanceof ServerLevelData d) return rain ? d.getRainTime() : d.getClearWeatherTime();
        return Integer.MAX_VALUE;
    }

    private static void setBiomes(ServerLevel level, int rainTime) {
        try {
            Object list = mBiomeList.invoke(null, level);
            if (list instanceof List<?> l) {
                for (Object bw : l) mSetBiomeWeather.invoke(null, level, bw, rainTime);
            }
        } catch (Throwable e) {
            available = false;
            problem = e.getClass().getSimpleName() + ": " + e.getMessage();
            Kataklysmen.LOGGER.warn("Ecliptic Seasons: setBiomeWeather schlug fehl ({}), Wettersteuerung abgeschaltet.", problem);
        }
    }
}
