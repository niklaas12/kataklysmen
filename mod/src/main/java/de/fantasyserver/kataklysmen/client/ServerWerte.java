package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.net.ConfigPayload;
import org.jetbrains.annotations.Nullable;

/**
 * Config-Werte fuer den Client: die des Servers, sobald er sie geschickt hat, sonst die eigene Config
 * (Einzelspieler, Server ohne den Mod-Kanal). Beim Verlassen der Welt wird zurueckgesetzt.
 */
public final class ServerWerte {
    // Wird auch vom Render-Thread und Sodiums Chunk-Threads gelesen.
    @Nullable private static volatile ConfigPayload werte;

    private ServerWerte() {}

    public static void accept(ConfigPayload p) {
        werte = p;
    }

    public static void reset() {
        werte = null;
    }

    public static boolean vomServer() {
        return werte != null;
    }

    public static float staerkeRuhe() {
        ConfigPayload w = werte;
        return w != null ? w.staerkeRuhe() : KataklysmenConfig.STAERKE_RUHE.get().floatValue();
    }

    public static int sprintGesperrtAb() {
        ConfigPayload w = werte;
        return w != null ? w.sprintGesperrtAb() : KataklysmenConfig.SPRINT_GESPERRT_AB.get();
    }

    public static int sichtAb() {
        ConfigPayload w = werte;
        return w != null ? w.sichtAb() : KataklysmenConfig.SICHT_AB.get();
    }

    public static float schlaflosSicht() {
        ConfigPayload w = werte;
        return w != null ? w.schlaflosSicht() : KataklysmenConfig.SCHLAFLOS_SICHT.get().floatValue();
    }

    public static float nachtSicht() {
        ConfigPayload w = werte;
        return w != null ? w.nachtSicht() : KataklysmenConfig.NACHT_SICHT.get().floatValue();
    }

    public static float nachtHelligkeit() {
        ConfigPayload w = werte;
        return w != null ? w.nachtHelligkeit() : KataklysmenConfig.NACHT_HELLIGKEIT.get().floatValue();
    }

    public static int finsternisLicht() {
        ConfigPayload w = werte;
        return w != null ? w.finsternisLicht() : KataklysmenConfig.FINSTERNIS_LICHT.get();
    }

    public static float boeenStaerke() {
        ConfigPayload w = werte;
        return w != null ? w.boeenStaerke() : KataklysmenConfig.BOEEN_STAERKE.get().floatValue();
    }
}
