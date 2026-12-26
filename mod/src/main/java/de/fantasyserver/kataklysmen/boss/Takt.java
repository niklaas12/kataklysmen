package de.fantasyserver.kataklysmen.boss;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zeiten der Boss-Animationen in Ticks. gen/figur.py schreibt sie zusammen mit den Animationen, der Server plant damit den
 * Schaden: Der Hammer trifft in dem Tick, in dem er im Bild aufschlaegt. Neue Zeiten gelten nach dem naechsten Bauen, ohne
 * dass Zahlen im Code nachzuziehen sind.
 */
public final class Takt {
    /**
     * Eine Animation: Dauer und benannte Zeitpunkte (z. B. "treffer").
     *
     * @param orte  wo die Waffe zu dieser Marke ist, in Bloecken: x nach rechts, y nach oben, z nach hinten
     * @param werte weitere Zahlen, z. B. das Tempo beim Gehen
     */
    public record Clip(String name, int dauer, boolean schleife, Map<String, Integer> marken, Map<String, Vec3> orte, Map<String, Double> werte) {
        public int marke(String m) {
            Integer t = marken.get(m);
            if (t == null) throw new IllegalArgumentException("Animation " + name + " hat keine Marke " + m);
            return t;
        }
    }

    private static final Map<String, Takt> ALLE = new ConcurrentHashMap<>();
    private final String figur;
    private final Map<String, Clip> clips = new HashMap<>();

    private Takt(String figur) {
        this.figur = figur;
        String pfad = "/data/kataklysmen/takte/" + figur + ".json";
        try (InputStream in = Takt.class.getResourceAsStream(pfad)) {
            if (in == null) throw new IllegalStateException("Es fehlt " + pfad + " (gen/figur.py)");
            for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                Map<String, Integer> m = new HashMap<>();
                o.getAsJsonObject("marken").entrySet().forEach(k -> m.put(k.getKey(), k.getValue().getAsInt()));
                Map<String, Vec3> orte = new HashMap<>();
                o.getAsJsonObject("orte").entrySet().forEach(k -> {
                    JsonArray a = k.getValue().getAsJsonArray();
                    orte.put(k.getKey(), new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()));
                });
                Map<String, Double> werte = new HashMap<>();
                o.getAsJsonObject("werte").entrySet().forEach(k -> werte.put(k.getKey(), k.getValue().getAsDouble()));
                clips.put(e.getKey(), new Clip(e.getKey(), o.get("dauer").getAsInt(), o.get("schleife").getAsBoolean(), Map.copyOf(m), Map.copyOf(orte), Map.copyOf(werte)));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Nicht lesbar: " + pfad, e);
        }
    }

    public static Takt von(String figur) {
        return ALLE.computeIfAbsent(figur, Takt::new);
    }

    public Clip clip(String name) {
        Clip c = clips.get(name);
        if (c == null) throw new IllegalArgumentException("Die Figur " + figur + " hat keine Animation " + name);
        return c;
    }

    public boolean hat(String name) {
        return clips.containsKey(name);
    }

    public Map<String, Clip> clips() {
        return clips;
    }
}
