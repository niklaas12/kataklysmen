package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Shader-Erkennung ueber die Iris-API (Abschnitt 10, weiche Abhaengigkeit, Reflection):
 * {@code IrisApi.getInstance().isShaderPackInUse()}. Im Shader-Modus kommt die Farbstimmung als Vollbild-Filter
 * ueber die GUI-Ebene, weil die Shader Himmel und Nebel selbst berechnen.
 */
public final class Shader {
    private static boolean checked;
    private static Object api;
    private static Method inUse;
    private static boolean cached;
    private static int nextCheck;

    private Shader() {}

    /** Ist ein Shaderpack aktiv? Wird alle 100 Client-Ticks neu gelesen. */
    public static boolean aktiv(int tick) {
        if (!init()) return false;
        if (tick >= nextCheck) {
            nextCheck = tick + 100;
            try {
                cached = (Boolean) inUse.invoke(api);
            } catch (Throwable e) {
                cached = false;
            }
        }
        return cached;
    }

    private static boolean init() {
        if (checked) return api != null;
        checked = true;
        if (!ModList.get().isLoaded("iris")) return false;
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = c.getMethod("getInstance").invoke(null);
            inUse = c.getMethod("isShaderPackInUse");
        } catch (Throwable e) {
            api = null;
            Kataklysmen.LOGGER.warn("Iris gefunden, aber die API passt nicht ({}). Shader-Modus abgeschaltet.", e.toString());
        }
        return api != null;
    }
}
