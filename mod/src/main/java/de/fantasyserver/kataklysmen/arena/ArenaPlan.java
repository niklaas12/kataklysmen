package de.fantasyserver.kataklysmen.arena;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Was der Mod ueber eine Arena wissen muss, alles relativ zum Ursprung: Orte, an denen etwas steht oder landet (je Ebene),
 * Kaesten (Teile, die im Kampf einstuerzen oder wachsen) und Bodenzonen. gen/arena_&lt;boss&gt;.py schreibt den Plan zusammen mit
 * der Vorlage und prueft dabei, dass jeder Ort frei und erreichbar ist.
 */
public record ArenaPlan(Map<String, List<Vec3>> punkte, Map<String, List<int[]>> kaesten, Map<String, List<BlockPos>> zonen) {
    private static final Map<String, ArenaPlan> ALLE = new ConcurrentHashMap<>();

    public static ArenaPlan von(String boss) {
        return ALLE.computeIfAbsent(boss, ArenaPlan::lies);
    }

    /** Leerer Plan zum Fuellen, fuer kleine Arenen in den GameTests. */
    public static ArenaPlan leer() {
        return new ArenaPlan(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    private static ArenaPlan lies(String boss) {
        String pfad = "/data/kataklysmen/arena_plan/" + boss + ".json";
        try (InputStream in = ArenaPlan.class.getResourceAsStream(pfad)) {
            if (in == null) throw new IllegalStateException("Es fehlt " + pfad + " (gen/arenen.py)");
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            ArenaPlan p = leer();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("punkte").entrySet()) {
                List<Vec3> l = new ArrayList<>();
                for (JsonElement q : e.getValue().getAsJsonArray()) {
                    JsonArray a = q.getAsJsonArray();
                    l.add(new Vec3(a.get(0).getAsDouble() + 0.5, a.get(1).getAsDouble(), a.get(2).getAsDouble() + 0.5));
                }
                p.punkte.put(e.getKey(), List.copyOf(l));
            }
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("kaesten").entrySet()) {
                List<int[]> l = new ArrayList<>();
                for (JsonElement q : e.getValue().getAsJsonArray()) {
                    int[] k = new int[6];
                    for (int i = 0; i < 6; i++) k[i] = q.getAsJsonArray().get(i).getAsInt();
                    l.add(k);
                }
                p.kaesten.put(e.getKey(), List.copyOf(l));
            }
            // Zonen stehen als Laeufe [x von, x bis, z] in der Datei
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("zonen").entrySet()) {
                List<BlockPos> l = new ArrayList<>();
                for (JsonElement q : e.getValue().getAsJsonArray()) {
                    JsonArray a = q.getAsJsonArray();
                    for (int x = a.get(0).getAsInt(); x <= a.get(1).getAsInt(); x++) l.add(new BlockPos(x, 0, a.get(2).getAsInt()));
                }
                p.zonen.put(e.getKey(), List.copyOf(l));
            }
            return p;
        } catch (IOException e) {
            throw new IllegalStateException("Nicht lesbar: " + pfad, e);
        }
    }
}
