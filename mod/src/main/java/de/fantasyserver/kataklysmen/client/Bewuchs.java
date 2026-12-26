package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.Arena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bewuchs der Wucherung (Texturvariante, Abschnitt 10): Die Welt sieht ueberwuchert aus, rein clientseitig.
 * <ul>
 * <li>Oberseiten: Moospolster, Klee, Flechten oder Bluetenteppiche, dazu echte kleine Pflanzen aus zwei gekreuzten
 * Flaechen (Gras, Farn, Blumen, Sporenkapseln, in Stufe 2 auch die grosse Wucherbluete). Pflanzen nur, wenn ueber dem
 * Block Luft ist.</li>
 * <li>Seiten: Moos, das von der Kante haengt oder vom Boden hochwaechst, Bluetenranken, Flechten.</li>
 * <li>Unterseiten (Ueberhaenge, Baumkronen): haengendes Moos und Bluetenranken.</li>
 * <li>Laub: Bluetenbueschel.</li>
 * </ul>
 * Nur an Seiten, deren Nachbar Luft mit Himmelslicht ist (Oberflaeche, keine tiefen Hoehlen). Die Blumen wachsen in
 * Flecken: Bloecke in einem Feld von etwa {@link #FELD} Bloecken tragen dieselbe Sorte ({@link #FLORA} Sorten).
 * Alles haengt nur an der Position, das Bild bleibt beim Neubau der Chunks gleich.
 * <p>
 * Die Umgebung liest {@link OverlayModel#getModelData}, das Vanilla und Sodium beim Chunk-Bau mit der Welt aufrufen.
 * Pflanzen haengen an der Liste der Oberseite (bzw. Unterseite): Sie verschwinden mit der Flaeche, wenn dort ein
 * Block steht, und bekommen das Licht des Nachbarblocks.
 */
final class Bewuchs {
    enum Art { ERDE, STEIN, STAMM, LAUB }

    record Umgebung(int frei, long hash, int flora) {}

    static final ModelProperty<Umgebung> UMGEBUNG = new ModelProperty<>();
    static final int FLORA = 6;
    static final int FELD = 7;
    /** Bit in {@code frei}: Ueber dem Block steht eine Pflanze (Decke ja, eigene Pflanzen nein). */
    private static final int BIT_PFLANZE_OBEN = 1 << 6;
    private static final float EPS = 0.002f;
    private static final float[] HOEHEN = {0.55f, 0.7f, 0.85f, 1.0f};
    private static final float[] HELL = {1.0f, 0.9f, 0.8f};

    /** Platzhalter-Anteile je Stufe (leicht, voll), beim Testen abstimmen. */
    private static final float[] DECKE = {0.45f, 0.8f}, PFLANZEN = {0.3f, 0.6f}, SEITE = {0.3f, 0.65f}, UNTEN = {0.15f, 0.4f};

    private static final Map<Long, List<BakedQuad>> CACHE = new ConcurrentHashMap<>();
    private static final List<String> TEXTUREN = new ArrayList<>();
    private static final Map<String, Integer> TEX_ID = new ConcurrentHashMap<>();

    private Bewuchs() {}

    static void clearCache() {
        CACHE.clear();
    }

    // ------------------------------------------------------------ Umgebung

    static ModelData umgebung(BlockAndTintGetter level, BlockPos pos, ModelData data) {
        // Der Kampfplatz bleibt frei, sonst verdecken Pflanzen die Bodenzonen. Die Kulisse ringsum waechst zu
        if (ClientState.arena() && Arena.aufKampfplatz(pos, 21.5)) return data;
        int frei = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            m.setWithOffset(pos, d);
            BlockState s = level.getBlockState(m);
            boolean luft = s.isAir();
            boolean pflanze = !luft && d == Direction.UP && s.canBeReplaced() && s.getFluidState().isEmpty();
            if (!luft && !pflanze) continue;
            if (level.getBrightness(LightLayer.SKY, m) <= 0) continue;
            frei |= pflanze ? BIT_PFLANZE_OBEN : 1 << d.ordinal();
        }
        if (frei == 0) return data;
        long h = mix(Mth.getSeed(pos));
        int jx = (int) (h & 3) - 1, jz = (int) ((h >>> 2) & 3) - 1;
        int cx = Math.floorDiv(pos.getX() + jx, FELD), cz = Math.floorDiv(pos.getZ() + jz, FELD);
        int flora = (int) Math.floorMod(mix(Mth.getSeed(cx, 17, cz)) >>> 8, FLORA);
        return data.derive().with(UMGEBUNG, new Umgebung(frei, h, flora)).build();
    }

    // ------------------------------------------------------------ Auswahl

    /** Zusaetzliche Flaechen fuer eine Seite, oder eine leere Liste. */
    static List<BakedQuad> quads(Art art, int stufe, Direction side, Umgebung u) {
        boolean offen = (u.frei() >> side.ordinal() & 1) != 0;
        boolean deckeOben = side == Direction.UP && (offen || (u.frei() & BIT_PFLANZE_OBEN) != 0);
        if (!offen && !deckeOben) return List.of();
        int s = Math.min(stufe, 2) - 1;
        Wurf w = new Wurf(u.hash() ^ (side.ordinal() + 1) * 0x632BE59BD9B4E019L);
        String fl = String.valueOf(u.flora());
        List<BakedQuad> out = new ArrayList<>(4);
        switch (side) {
            case UP -> oben(art, s, offen, w, fl, out);
            case DOWN -> unten(art, s, w, fl, out);
            default -> seite(art, s, side, w, fl, out);
        }
        return out;
    }

    private static void oben(Art art, int s, boolean luft, Wurf w, String fl, List<BakedQuad> out) {
        float decke = art == Art.LAUB ? DECKE[s] * 0.6f : art == Art.STEIN ? DECKE[s] * 0.85f : DECKE[s];
        if (w.f() < decke) {
            float r = w.f();
            String t = switch (art) {
                case ERDE -> r < 0.35f ? "moos_decke_" + (1 + w.i(3)) : r < 0.55f ? "klee" : "teppich_" + fl;
                case STEIN -> r < 0.5f ? "moos_decke_" + (1 + w.i(3)) : r < 0.8f ? "flechte_" + (1 + w.i(2)) : "klee";
                case STAMM -> r < 0.65f ? "moos_decke_" + (1 + w.i(3)) : "flechte_" + (1 + w.i(2));
                case LAUB -> "laub_" + fl;
            };
            out.addAll(flach(t, Direction.UP, w.i(4), w.f() < 0.5f, 1));
            if (s == 1 && art == Art.ERDE && w.f() < 0.3f) {
                out.addAll(flach(w.f() < 0.5f ? "klee" : "teppich_" + fl, Direction.UP, w.i(4), w.f() < 0.5f, 2));
            }
        }
        if (!luft || art == Art.LAUB) return;
        float anteil = art == Art.ERDE ? PFLANZEN[s] : art == Art.STEIN ? PFLANZEN[s] * 0.4f : PFLANZEN[s] * 0.25f;
        if (w.f() >= anteil) return;
        int n = 1 + (s == 1 && w.f() < 0.5f ? 1 : 0) + (w.f() < 0.2f ? 1 : 0);
        for (int k = 0; k < n; k++) {
            float r = w.f();
            String t = r < 0.42f ? "gras_" + (1 + w.i(2)) : r < 0.55f ? "farn" : r < 0.88f ? "pflanze_" + fl
                    : r < 0.94f ? "sporenkapsel" : s == 1 ? "wucherbluete" : "pflanze_" + fl;
            out.addAll(pflanze(t, Direction.UP, w.i(7) - 3, w.i(7) - 3, t.startsWith("pflanze") || t.equals("wucherbluete") ? 2 + w.i(2) : w.i(4),
                    w.i(4), w.f() < 0.5f, w.i(3)));
        }
    }

    private static void unten(Art art, int s, Wurf w, String fl, List<BakedQuad> out) {
        float anteil = art == Art.LAUB ? UNTEN[s] * 1.15f : art == Art.STAMM ? UNTEN[s] * 0.6f : UNTEN[s];
        if (w.f() >= anteil) return;
        int n = 1 + (w.f() < 0.4f ? 1 : 0);
        for (int k = 0; k < n; k++) {
            boolean ranke = art == Art.LAUB ? w.f() < 0.7f : w.f() < 0.3f;
            String t = ranke ? "haengeranke_" + fl : "haengemoos_" + (1 + w.i(2));
            out.addAll(pflanze(t, Direction.DOWN, w.i(7) - 3, w.i(7) - 3, w.i(4), w.i(4), w.f() < 0.5f, w.i(3)));
        }
    }

    private static void seite(Art art, int s, Direction side, Wurf w, String fl, List<BakedQuad> out) {
        float anteil = art == Art.STAMM ? SEITE[s] * 1.1f : art == Art.LAUB ? SEITE[s] * 0.75f : art == Art.STEIN ? SEITE[s] * 0.85f : SEITE[s];
        if (w.f() >= anteil) return;
        String ranke = "ranke_" + fl + "_" + (1 + w.i(2));
        float r = w.f();
        String t = switch (art) {
            case ERDE -> r < 0.45f ? "moos_seite_" + (1 + w.i(2)) : r < 0.75f ? ranke : "moos_sockel";
            case STEIN -> r < 0.35f ? "flechte_" + (1 + w.i(2)) : r < 0.65f ? "moos_seite_" + (1 + w.i(2)) : r < 0.85f ? ranke : "moos_sockel";
            case STAMM -> r < 0.5f ? ranke : r < 0.75f ? "moos_sockel" : r < 0.9f ? "flechte_2" : "moos_seite_" + (1 + w.i(2));
            case LAUB -> "laub_" + fl;
        };
        out.addAll(flach(t, side, 0, w.f() < 0.5f, 1));
        if (s == 1 && art != Art.LAUB && w.f() < 0.3f && !t.startsWith("ranke")) {
            out.addAll(flach(ranke, side, 0, w.f() < 0.5f, 2));
        }
    }

    // ------------------------------------------------------------ Flaechen

    private static int texId(String name) {
        Integer id = TEX_ID.get(name);
        if (id != null) return id;
        synchronized (TEXTUREN) {
            id = TEX_ID.get(name);
            if (id != null) return id;
            TEXTUREN.add(name);
            id = TEXTUREN.size() - 1;
            TEX_ID.put(name, id);
            return id;
        }
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(Kataklysmen.id("block/bewuchs/" + name));
    }

    /** Flaeche auf der Blockseite, {@code lage} * EPS nach aussen versetzt, Oberseite um {@code rot} * 90 Grad gedreht. */
    private static List<BakedQuad> flach(String tex, Direction d, int rot, boolean spiegeln, int lage) {
        long key = ((long) texId(tex) << 20) | ((long) d.ordinal() << 12) | ((long) rot << 8) | (spiegeln ? 1L << 4 : 0) | lage;
        List<BakedQuad> q = CACHE.get(key);
        if (q != null) return q;
        TextureAtlasSprite sp = sprite(tex);
        float e = EPS * lage, lo = -e, hi = 1 + e;
        float[][] v = switch (d) {
            case UP -> new float[][]{{0, hi, 0}, {0, hi, 1}, {1, hi, 1}, {1, hi, 0}};
            case DOWN -> new float[][]{{0, lo, 1}, {0, lo, 0}, {1, lo, 0}, {1, lo, 1}};
            case NORTH -> new float[][]{{1, 1, lo}, {1, 0, lo}, {0, 0, lo}, {0, 1, lo}};
            case SOUTH -> new float[][]{{0, 1, hi}, {0, 0, hi}, {1, 0, hi}, {1, 1, hi}};
            case WEST -> new float[][]{{lo, 1, 0}, {lo, 0, 0}, {lo, 0, 1}, {lo, 1, 1}};
            case EAST -> new float[][]{{hi, 1, 1}, {hi, 0, 1}, {hi, 0, 0}, {hi, 1, 0}};
        };
        float ua = spiegeln ? sp.getU1() : sp.getU0(), ub = spiegeln ? sp.getU0() : sp.getU1();
        float[][] uv = {{ua, sp.getV0()}, {ua, sp.getV1()}, {ub, sp.getV1()}, {ub, sp.getV0()}};
        QuadBakingVertexConsumer b = new QuadBakingVertexConsumer();
        b.setSprite(sp);
        b.setDirection(d);
        b.setTintIndex(-1);
        b.setShade(true);
        b.setHasAmbientOcclusion(true);
        for (int i = 0; i < 4; i++) {
            float[] t = uv[(i + rot) & 3];
            b.addVertex(v[i][0], v[i][1], v[i][2]).setColor(255, 255, 255, 255).setUv(t[0], t[1]).setUv2(0, 0)
                    .setNormal(d.getStepX(), d.getStepY(), d.getStepZ());
        }
        List<BakedQuad> neu = List.of(b.bakeQuad());
        List<BakedQuad> alt = CACHE.putIfAbsent(key, neu);
        return alt != null ? alt : neu;
    }

    /**
     * Pflanze aus zwei gekreuzten, beidseitigen Flaechen. UP: steht auf dem Block, DOWN: haengt darunter (oben in der
     * Textur = Ansatz am Block). Versatz {@code ox, oz} in 1/16, Hoehe aus {@link #HOEHEN}, Winkel in 22,5-Grad-Schritten.
     */
    private static List<BakedQuad> pflanze(String tex, Direction d, int ox, int oz, int hoehe, int winkel, boolean spiegeln, int hell) {
        long key = (1L << 40) | ((long) texId(tex) << 24) | ((long) d.ordinal() << 20) | ((long) (ox + 8) << 15) | ((long) (oz + 8) << 10)
                | ((long) hoehe << 7) | ((long) winkel << 4) | (spiegeln ? 1L << 3 : 0) | hell;
        List<BakedQuad> q = CACHE.get(key);
        if (q != null) return q;
        TextureAtlasSprite sp = sprite(tex);
        float h = HOEHEN[hoehe], halb = 0.55f * h;
        float cx = 0.5f + ox / 16f, cz = 0.5f + oz / 16f;
        float yOben = d == Direction.UP ? 1 + h : -EPS, yUnten = d == Direction.UP ? 1 : -EPS - h;
        int c = Math.round(255 * HELL[hell]);
        List<BakedQuad> neu = new ArrayList<>(4);
        for (int ebene = 0; ebene < 2; ebene++) {
            double a = Math.toRadians(45 + 22.5 * winkel + 90 * ebene);
            float nx = (float) Math.cos(a), nz = (float) Math.sin(a);
            for (int seite = 0; seite < 2; seite++) {
                float fx = seite == 0 ? nx : -nx, fz = seite == 0 ? nz : -nz;
                // links -> rechts von vorn gesehen: oben x n
                float tx = fz, tz = -fx;
                float lx = cx - tx * halb, lz = cz - tz * halb, rx = cx + tx * halb, rz = cz + tz * halb;
                // Rueckseite: gleiche Texel an gleicher Stelle, links und rechts sind von hinten vertauscht
                boolean sp2 = spiegeln ^ (seite == 1);
                float ua = sp2 ? sp.getU1() : sp.getU0(), ub = sp2 ? sp.getU0() : sp.getU1();
                QuadBakingVertexConsumer b = new QuadBakingVertexConsumer();
                b.setSprite(sp);
                b.setDirection(d);
                b.setTintIndex(-1);
                b.setShade(false);
                b.setHasAmbientOcclusion(false);
                float[][] v = {{lx, yOben, lz}, {lx, yUnten, lz}, {rx, yUnten, rz}, {rx, yOben, rz}};
                float[][] uv = {{ua, sp.getV0()}, {ua, sp.getV1()}, {ub, sp.getV1()}, {ub, sp.getV0()}};
                for (int i = 0; i < 4; i++) {
                    b.addVertex(v[i][0], v[i][1], v[i][2]).setColor(c, c, c, 255).setUv(uv[i][0], uv[i][1]).setUv2(0, 0)
                            .setNormal(fx, 0, fz);
                }
                neu.add(b.bakeQuad());
            }
        }
        List<BakedQuad> fertig = List.copyOf(neu);
        List<BakedQuad> alt = CACHE.putIfAbsent(key, fertig);
        return alt != null ? alt : fertig;
    }

    // ------------------------------------------------------------ Zufall

    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Kleiner fester Zufall je Block und Seite (SplitMix64). */
    private static final class Wurf {
        private long s;

        Wurf(long seed) {
            s = seed;
        }

        float f() {
            s += 0x9E3779B97F4A7C15L;
            return (mix(s) >>> 40) / (float) (1 << 24);
        }

        int i(int n) {
            return Math.min(n - 1, (int) (f() * n));
        }
    }
}
