package de.fantasyserver.kataklysmen.compat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Origin-Faktoren (Abschnitt 5). Die Faktoren stehen in config/kataklysmen/origin_factors.json
 * (Origin-ID -&gt; Faktor je Debuff, oder ein Objekt mit "faktor" und "max_stufe"). Ein Faktor wirkt auf die
 * Anstiegsrate. Unbekannte Origins bekommen Faktor 1. Die Origin wird ueber {@code NeoOriginsAPI.getOrigins}
 * gelesen (weiche Abhaengigkeit, Reflection). Hat ein Spieler mehrere Origins (Origin und Klasse), werden die
 * Faktoren multipliziert und die kleinste Hoechststufe gilt.
 */
public final class Origins {
    public record Factor(double rate, int maxStage) {
        static final Factor ONE = new Factor(1.0, Integer.MAX_VALUE);
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<String, Map<String, Factor>> table = Collections.emptyMap();
    private static boolean checked, available;
    private static Method mGetOrigins;

    private Origins() {}

    private static boolean init() {
        if (checked) return available;
        checked = true;
        if (!ModList.get().isLoaded("neoorigins")) return false;
        try {
            Class<?> api = Class.forName("com.cyberday1.neoorigins.api.NeoOriginsAPI");
            mGetOrigins = api.getMethod("getOrigins", ServerPlayer.class);
            available = true;
        } catch (Throwable e) {
            Kataklysmen.LOGGER.warn("NeoOrigins gefunden, aber die API passt nicht ({}). Origin-Faktoren abgeschaltet.", e.toString());
        }
        return available;
    }

    /** Alle Origins des Spielers (alle Ebenen). Ohne NeoOrigins leer. */
    @SuppressWarnings("unchecked")
    /** Hat der Spieler eine der Origins (volle IDs, z. B. neoorigins:automaton)? */
    public static boolean hat(ServerPlayer p, java.util.List<? extends String> ids) {
        if (ids.isEmpty()) return false;
        for (ResourceLocation id : originsOf(p)) if (ids.contains(id.toString())) return true;
        return false;
    }

    public static Collection<ResourceLocation> originsOf(ServerPlayer p) {
        if (!init()) return List.of();
        try {
            Map<ResourceLocation, ResourceLocation> m = (Map<ResourceLocation, ResourceLocation>) mGetOrigins.invoke(null, p);
            return m == null ? List.of() : m.values();
        } catch (Throwable e) {
            return List.of();
        }
    }

    public static Factor factor(ServerPlayer p, DebuffType type) {
        return factor(p, type.id());
    }

    /** Faktor fuer einen beliebigen Schluessel (Debuff-ID oder z. B. "boeen"). */
    public static Factor factor(ServerPlayer p, String key) {
        double rate = 1.0;
        int max = Integer.MAX_VALUE;
        for (ResourceLocation id : originsOf(p)) {
            Map<String, Factor> m = table.get(id.toString());
            if (m == null) continue;
            Factor f = m.get(key);
            if (f == null) continue;
            rate *= f.rate;
            max = Math.min(max, f.maxStage);
        }
        return new Factor(rate, max);
    }

    // ------------------------------------------------------------------ Datei

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(Kataklysmen.MODID).resolve("origin_factors.json");
    }

    /** Laedt die Datei; fehlt sie, wird sie mit der Einteilung aus Abschnitt 5 angelegt. */
    public static void load() {
        Path f = file();
        try {
            if (!Files.exists(f)) {
                Files.createDirectories(f.getParent());
                Files.writeString(f, GSON.toJson(defaults()), StandardCharsets.UTF_8);
            }
            JsonObject root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            if (nachtragen(root)) {
                Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
                Kataklysmen.LOGGER.info("origin_factors.json auf Stand {} ergaenzt (nur fehlende Eintraege).", STAND);
            }
            Map<String, Map<String, Factor>> t = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                Map<String, Factor> m = new HashMap<>();
                for (Map.Entry<String, JsonElement> d : e.getValue().getAsJsonObject().entrySet()) {
                    String type = d.getKey();
                    JsonElement v = d.getValue();
                    if (v.isJsonPrimitive()) {
                        m.put(type, new Factor(v.getAsDouble(), Integer.MAX_VALUE));
                    } else if (v.isJsonObject()) {
                        JsonObject o = v.getAsJsonObject();
                        double rate = o.has("faktor") ? o.get("faktor").getAsDouble() : 1.0;
                        int max = o.has("max_stufe") ? o.get("max_stufe").getAsInt() : Integer.MAX_VALUE;
                        m.put(type, new Factor(rate, max));
                    }
                }
                t.put(e.getKey(), m);
            }
            table = t;
            Kataklysmen.LOGGER.info("Origin-Faktoren geladen: {} Origins aus {}", t.size(), f);
        } catch (IOException | RuntimeException e) {
            Kataklysmen.LOGGER.error("origin_factors.json nicht lesbar ({}), alle Origins bekommen Faktor 1.", e.toString());
            table = Collections.emptyMap();
        }
    }

    /** Einteilung aus Abschnitt 5 (Debuff-Faktoren und "boeen" fuer die Sturmfront; Sicht usw. kommen mit ihren Events). */
    private static JsonObject defaults() {
        Map<String, JsonObject> m = new LinkedHashMap<>();
        // Kaelte resistent
        for (String o : List.of("merling", "avian", "enderian", "abyssal", "siren", "sculkborn", "enderite", "kraken", "warden", "windwalker", "sea_dragon"))
            put(m, o, "unterkuehlung", 0.5);
        // Kaelte immun: hoechstens Stufe "Kalt" (2)
        JsonObject frost = new JsonObject();
        frost.addProperty("max_stufe", 2);
        m.computeIfAbsent("neoorigins:frostborn", k -> new JsonObject()).add("unterkuehlung", frost);
        // Kaelte schwach
        for (String o : List.of("blazeling", "strider", "piglin", "cinderborn", "fire_mage")) put(m, o, "unterkuehlung", 1.5);
        // Hitze resistent / feuerimmun (nie 0)
        for (String o : List.of("blazeling", "draconic", "strider", "cinderborn", "fire_mage", "piglin", "cave_dragon")) put(m, o, "hitzschlag", 0.5);
        // Hitze schwach
        for (String o : List.of("frostborn", "sea_dragon")) put(m, o, "hitzschlag", 1.5);
        // Schlaflos
        put(m, "phantom", "schlaflos", 0.5);
        // Windwesen: Boeen der Sturmfront x0,5
        for (String o : WIND) put(m, o, "boeen", 0.5);
        // Pflanzen/Sporen
        for (String o : List.of("sporeling", "sylvan", "verdant", "forest_dragon")) put(m, o, "pollen", 0.25);
        // Nachtsicht: Dunkel-Overlay und Sichtverlust durch Schlaflos (Ewige Nacht)
        for (String o : NACHTSICHT) put(m, o, "nachtsicht", 0.5);
        JsonObject root = new JsonObject();
        root.addProperty("_stand", STAND);
        m.forEach(root::add);
        return root;
    }

    /**
     * Origins mit einer Power night_vision, darkvision oder night_optics (in der NeoOrigins-Jar 2.2.44 geprueft,
     * Abschnitt 12; Klassen class_fisher und class_scout eingeschlossen).
     */
    static final List<String> NACHTSICHT = List.of("abyssal", "arachnid", "automaton", "blazeling", "caveborn", "cinderborn", "class_fisher",
            "class_scout", "darkness_mage", "dwarf", "enderite", "feline", "kraken", "merling", "necromancer", "phantom", "piglin", "revenant",
            "sculkborn", "siren", "sporeling", "strider", "sylvan", "umbral", "vampire", "voidwalker", "warden", "water_mage", "wraith");

    /** Stand der Vorgaben. Aeltere Dateien bekommen beim Laden die neuen Eintraege dazu (nur fehlende). */
    static final int STAND = 2;
    /** Windwesen: Boeen wirken halb (Abschnitt 9, Sturmfront). */
    static final List<String> WIND = List.of("breeze", "air_mage", "windwalker");

    /**
     * Ergaenzt eine Datei aus einem aelteren Stand um Eintraege, die seitdem dazugekommen sind (Stand 2: nachtsicht und
     * die boeen-Eintraege aus M2, die Dateien aus M1 noch fehlen).
     * Vorhandene Werte bleiben unberuehrt. @return true, wenn etwas ergaenzt wurde
     */
    public static boolean nachtragen(JsonObject root) {
        int stand = root.has("_stand") && root.get("_stand").isJsonPrimitive() ? root.get("_stand").getAsInt() : 1;
        if (stand >= STAND) return false;
        if (stand < 2) {
            for (String o : NACHTSICHT) {
                String id = "neoorigins:" + o;
                JsonObject e = root.has(id) && root.get(id).isJsonObject() ? root.getAsJsonObject(id) : new JsonObject();
                if (!e.has("nachtsicht")) e.addProperty("nachtsicht", 0.5);
                root.add(id, e);
            }
            for (String o : WIND) {
                String id = "neoorigins:" + o;
                JsonObject e = root.has(id) && root.get(id).isJsonObject() ? root.getAsJsonObject(id) : new JsonObject();
                if (!e.has("boeen")) e.addProperty("boeen", 0.5);
                root.add(id, e);
            }
        }
        root.addProperty("_stand", STAND);
        return true;
    }

    private static void put(Map<String, JsonObject> m, String origin, String debuff, double factor) {
        m.computeIfAbsent("neoorigins:" + origin, k -> new JsonObject()).addProperty(debuff, factor);
    }
}
