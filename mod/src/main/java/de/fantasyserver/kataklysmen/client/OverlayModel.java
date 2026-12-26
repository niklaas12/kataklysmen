package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Texturvarianten (Abschnitt 10): Betroffene Bloecke bekommen beim Aufbau der Chunk-Geometrie zusaetzliche Flaechen
 * mit eigener Textur, der Block selbst bleibt unveraendert. Rein clientseitig.
 * <p>
 * Umsetzung ohne Mixin: Die gebackenen Block-Modelle werden in {@code ModelEvent.ModifyBakingResult} umhuellt. Die
 * Huelle meldet zusaetzlich die Render-Schicht {@code cutout_mipped} an und liefert dort die Zusatzflaechen. Das geht
 * auch mit Sodium (nutzt {@code getModelData/getRenderTypes/getQuads} der Modelle). Nur 3 Stufen (aus, leicht, voll).
 * <ul>
 * <li>Aschesommer: Asche auf Oberseiten (textures/block/overlay_asche_*).</li>
 * <li>Wucherung: Bewuchs aus Moos, Blueten, Ranken und kleinen Pflanzen, siehe {@link Bewuchs}.</li>
 * <li>Ewiger Winter: keine Texturvariante, den Schnee zeichnet Ecliptic Seasons.</li>
 * </ul>
 */
public class OverlayModel extends BakedModelWrapper<BakedModel> {
    private static final float EPS = 0.002f;
    /** Sodium baut Chunks in mehreren Threads gleichzeitig: der Cache muss thread-sicher sein. */
    private static final Map<String, BakedQuad> CACHE = new ConcurrentHashMap<>();
    private final Bewuchs.Art art;

    public OverlayModel(BakedModel original, Bewuchs.Art art) {
        super(original);
        this.art = art;
    }

    public static void clearCache() {
        CACHE.clear();
        Bewuchs.clearCache();
    }

    private static boolean wucherung() {
        return ClientState.textureEvent() == EventType.WUCHERUNG && ClientState.textureStage() > 0;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData d = super.getModelData(level, pos, state, data);
        return wucherung() ? Bewuchs.umgebung(level, pos, d) : d;
    }

    /**
     * Flache Zusatzflaechen liegen in {@code cutout_mipped} (weiches Licht wie die Blockseite), Pflanzen in {@code cutout}
     * wie Vanilla-Blumen. In dieser Schicht ist die Umgebungsverdeckung aus ({@link #useAmbientOcclusion}): Vanilla
     * nimmt dann das Licht des Nachbarblocks der Seite. Mit Verdeckung laege das Licht im (festen) Block selbst und die
     * senkrechten Pflanzen waeren schwarz.
     */
    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.union(originalModel.getRenderTypes(state, rand, data), ChunkRenderTypeSet.of(RenderType.cutoutMipped(), RenderType.cutout()));
    }

    @Override
    public net.neoforged.neoforge.common.util.TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        if (renderType == RenderType.cutout() && !originalModel.getRenderTypes(state, RandomSource.create(42), data).contains(renderType)) return net.neoforged.neoforge.common.util.TriState.FALSE;
        return super.useAmbientOcclusion(state, data, renderType);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        RenderType cut = RenderType.cutoutMipped();
        boolean origHas = renderType == null || state == null || originalModel.getRenderTypes(state, rand, data).contains(renderType);
        List<BakedQuad> base = origHas ? originalModel.getQuads(state, side, rand, data, renderType) : List.of();
        boolean pflanzen = renderType == RenderType.cutout();
        if (side == null || (renderType != null && renderType != cut && !pflanzen)) return base;
        int stage = ClientState.textureStage();
        EventType e = ClientState.textureEvent();
        if (stage <= 0 || e == null) return base;
        List<BakedQuad> extra;
        if (e == EventType.ASCHESOMMER) {
            if (side != Direction.UP || pflanzen) return base;
            extra = List.of(asche(stage));
        } else if (e == EventType.WUCHERUNG) {
            Bewuchs.Umgebung u = data.get(Bewuchs.UMGEBUNG);
            if (u == null) return base;
            // Pflanzen haben shade = false, flache Teile shade = true (siehe Bewuchs)
            List<BakedQuad> alle = Bewuchs.quads(art, stage, side, u);
            extra = new ArrayList<>(alle.size());
            for (BakedQuad q : alle) if (q.isShade() != pflanzen) extra.add(q);
        } else {
            return base;
        }
        if (extra.isEmpty()) return base;
        List<BakedQuad> out = new ArrayList<>(base.size() + extra.size());
        out.addAll(base);
        out.addAll(extra);
        return out;
    }

    static BakedQuad asche(int stage) {
        String key = "asche_" + Math.min(stage, 2);
        BakedQuad q = CACHE.get(key);
        if (q != null) return q;
        TextureAtlasSprite s = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(Kataklysmen.id("block/overlay_" + key));
        // Doppeltes Backen bei gleichzeitigem Zugriff ist harmlos; das erste Ergebnis gewinnt.
        float hi = 1 + EPS;
        float[][] v = {{0, hi, 0}, {0, hi, 1}, {1, hi, 1}, {1, hi, 0}};
        float[][] uv = {{s.getU0(), s.getV0()}, {s.getU0(), s.getV1()}, {s.getU1(), s.getV1()}, {s.getU1(), s.getV0()}};
        QuadBakingVertexConsumer b = new QuadBakingVertexConsumer();
        b.setSprite(s);
        b.setDirection(Direction.UP);
        b.setTintIndex(-1);
        b.setShade(true);
        b.setHasAmbientOcclusion(true);
        for (int i = 0; i < 4; i++) {
            b.addVertex(v[i][0], v[i][1], v[i][2]).setColor(255, 255, 255, 255).setUv(uv[i][0], uv[i][1]).setUv2(0, 0).setNormal(0, 1, 0);
        }
        BakedQuad neu = b.bakeQuad();
        BakedQuad alt = CACHE.putIfAbsent(key, neu);
        return alt != null ? alt : neu;
    }
}
