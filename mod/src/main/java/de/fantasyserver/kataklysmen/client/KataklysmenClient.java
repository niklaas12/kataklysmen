package de.fantasyserver.kataklysmen.client;

import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Map;
import java.util.Set;

/** Client-Registrierung: Renderer, HUD, Texturvarianten-Modelle, Tick und F3-Zeilen. */
public final class KataklysmenClient {
    private KataklysmenClient() {}

    @EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            // Platzhalter: Der Riss ist bis zum eigenen Modell nur Partikel (RissEntity#tick).
            e.registerEntityRenderer(ModRegistry.RISS_EINGANG.get(), NoopRenderer::new);
            e.registerEntityRenderer(ModRegistry.EFFEKT.get(), EffektRenderer::new);
            e.registerEntityRenderer(ModRegistry.STURMAUGE.get(), SturmaugeRenderer::auge);
            e.registerEntityRenderer(ModRegistry.STURMAUGE_ARM.get(), SturmaugeRenderer::arm);
            e.registerEntityRenderer(ModRegistry.WINTERHERZ.get(), WinterherzRenderer::herz);
            e.registerEntityRenderer(ModRegistry.WINTERHERZ_SAEULE.get(), ctx -> WinterherzRenderer.teil(ctx, "winterherz_saeule"));
            e.registerEntityRenderer(ModRegistry.WINTERHERZ_ADER.get(), ctx -> WinterherzRenderer.teil(ctx, "winterherz_ader"));
            e.registerEntityRenderer(ModRegistry.WINTERHERZ_SPLITTER.get(), ctx -> WinterherzRenderer.teil(ctx, "winterherz_splitter"));
            e.registerEntityRenderer(ModRegistry.GLUTFUERST.get(), GlutfuerstRenderer::glutfuerst);
            e.registerEntityRenderer(ModRegistry.URWUCHS.get(), UrwuchsRenderer::urwuchs);
            e.registerEntityRenderer(ModRegistry.URWUCHS_RANKE.get(), UrwuchsRenderer::schlagranke);
            e.registerEntityRenderer(ModRegistry.SETZLING.get(), UrwuchsRenderer::setzling);
            e.registerEntityRenderer(ModRegistry.RANKE.get(), ctx -> UrwuchsRenderer.ranke(ctx, "ranke"));
            e.registerEntityRenderer(ModRegistry.DORNEN.get(), ctx -> UrwuchsRenderer.ranke(ctx, "dornen"));
            e.registerEntityRenderer(ModRegistry.WURZEL.get(), ctx -> UrwuchsRenderer.ranke(ctx, "wurzel"));
            e.registerEntityRenderer(ModRegistry.WURZELKNOTEN.get(), ctx -> UrwuchsRenderer.ranke(ctx, "wurzelknoten"));
            e.registerEntityRenderer(ModRegistry.LICHTSCHLINGER.get(), LichtschlingerRenderer::lichtschlinger);
            e.registerEntityRenderer(ModRegistry.ALTAR.get(), LichtschlingerRenderer::altar);
            e.registerEntityRenderer(ModRegistry.SCHATTENHAND.get(), LichtschlingerRenderer::hand);
            e.registerEntityRenderer(ModRegistry.SCHATTENSTRANG.get(), LichtschlingerRenderer::strang);
        }

        @SubscribeEvent
        public static void particles(RegisterParticleProvidersEvent e) {
            e.registerSpriteSet(ModRegistry.REGEN.get(), SturmPartikel.RegenProvider::new);
            e.registerSpriteSet(ModRegistry.NEBEL.get(), SturmPartikel.NebelProvider::new);
            e.registerSpriteSet(ModRegistry.SCHNEE.get(), WinterPartikel.SchneeProvider::new);
            e.registerSpriteSet(ModRegistry.ATEM.get(), WinterPartikel.AtemProvider::new);
            e.registerSpriteSet(ModRegistry.ASCHE.get(), AschePartikel.AscheProvider::new);
            e.registerSpriteSet(ModRegistry.FLIMMERN.get(), AschePartikel.FlimmernProvider::new);
            e.registerSpriteSet(ModRegistry.DAMPF.get(), AschePartikel.DampfProvider::new);
            e.registerSpriteSet(ModRegistry.SPOREN.get(), WucherungPartikel.SporeProvider::new);
            e.registerSpriteSet(ModRegistry.LEUCHTEN.get(), WucherungPartikel.LeuchtenProvider::new);
            e.registerSpriteSet(ModRegistry.POLLEN.get(), WucherungPartikel.PollenProvider::new);
            e.registerSpriteSet(ModRegistry.SCHATTEN.get(), NachtPartikel.SchattenProvider::new);
        }

        @SubscribeEvent
        public static void guiLayers(RegisterGuiLayersEvent e) {
            // Farbstimmung und Blitz-Nachleuchten unter allem HUD, die Debuff-Anzeige darueber
            e.registerBelowAll(Kataklysmen.id("stimmung"), SturmClient::renderOverlay);
            e.registerBelowAll(Kataklysmen.id("winter"), WinterClient::renderOverlay);
            e.registerBelowAll(Kataklysmen.id("asche"), AscheClient::renderOverlay);
            e.registerBelowAll(Kataklysmen.id("wucherung"), WucherungClient::renderOverlay);
            e.registerBelowAll(Kataklysmen.id("nacht"), NachtClient::renderOverlay);
            e.registerBelowAll(Kataklysmen.id("arena_sturm"), ArenaSturm::renderOverlay);
            e.registerAbove(VanillaGuiLayers.CROSSHAIR, Kataklysmen.id("debuffs"), DebuffHud::render);
            e.registerAbove(VanillaGuiLayers.CROSSHAIR, Kataklysmen.id("ziel"), ZielHud::render);
        }

        /** Ewige Nacht: eigener Himmel und eigenes Licht der Oberwelt (ohne Ewige Nacht wie Vanilla). */
        @SubscribeEvent
        public static void effekte(RegisterDimensionSpecialEffectsEvent e) {
            e.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, new NachtEffekte());
        }

        /** Distant Horizons (weich): Nebel und Farben der Fernsicht. */
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            if (ModList.get().isLoaded("distanthorizons")) e.enqueueWork(DhNebel::anbinden);
            e.enqueueWork(Toenung::anbinden);
            Vorschau.anbinden();
        }

        /** Texturvarianten: Block-Modelle von Gras, Erde, Stein, Staemmen und Laub umhuellen. */
        @SubscribeEvent
        public static void bake(ModelEvent.ModifyBakingResult e) {
            OverlayModel.clearCache();
            int n = 0;
            for (Map.Entry<ModelResourceLocation, BakedModel> m : e.getModels().entrySet()) {
                ModelResourceLocation key = m.getKey();
                if (key.variant().equals(ModelResourceLocation.INVENTORY_VARIANT) || key.variant().equals(ModelResourceLocation.STANDALONE_VARIANT)) continue;
                Block b = BuiltInRegistries.BLOCK.getOptional(key.id()).orElse(null);
                Bewuchs.Art art = b == null ? null : overlayArt(b);
                if (art == null) continue;
                m.setValue(new OverlayModel(m.getValue(), art));
                n++;
            }
            Kataklysmen.LOGGER.info("Kataklysmen: {} Block-Modelle fuer Texturvarianten umhuellt", n);
        }
    }

    private static final Set<Block> ERDE = Set.of(Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.ROOTED_DIRT);
    private static final Set<Block> STEIN = Set.of(
            Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF, Blocks.DEEPSLATE, Blocks.COBBLESTONE);

    /** Welche Texturvariante der Block bekommt, null = keine. Gilt auch fuer die Farbe in der Fernsicht ({@link DhNebel}). */
    @org.jetbrains.annotations.Nullable
    static Bewuchs.Art overlayArt(Block b) {
        if (b instanceof GrassBlock || ERDE.contains(b)) return Bewuchs.Art.ERDE;
        if (STEIN.contains(b)) return Bewuchs.Art.STEIN;
        if (b instanceof LeavesBlock) return Bewuchs.Art.LAUB;
        if (b instanceof RotatedPillarBlock) {
            String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
            if ((path.endsWith("_log") || path.endsWith("_wood")) && !path.startsWith("stripped_")) return Bewuchs.Art.STAMM;
        }
        return null;
    }

    @EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            ClientState.tick();
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
            ClientState.reset();
            ServerWerte.reset();
        }

        @SubscribeEvent
        public static void debug(CustomizeGuiOverlayEvent.DebugText e) {
            if (!Minecraft.getInstance().getDebugOverlay().showDebugScreen()) return;
            EventType ev = ClientState.event();
            if (ev == null) return;
            e.getRight().add("");
            e.getRight().add(String.format("[Kataklysmen] %s %s, Staerke %.2f (aussen %.2f)%s",
                    ev.id(), ClientState.phase().id(), ClientState.strength(), ClientState.outdoorStrength(), ClientState.storm() ? ", Sturm" : ""));
            if (ev == EventType.EWIGER_WINTER) e.getRight().add(WinterClient.debug());
            if (ev == EventType.ASCHESOMMER) e.getRight().add(AscheClient.debug());
            if (ev == EventType.WUCHERUNG) e.getRight().add(WucherungClient.debug());
            if (ev == EventType.EWIGE_NACHT) e.getRight().add(NachtClient.debug());
            if (ev == EventType.STURMFRONT)
                e.getRight().add(String.format("Wind %.0f, Boeen-Faktor %.2f, Shader %s, Config vom Server %s", SturmClient.windYaw(), ClientState.boeen(), Shader.aktiv(0) ? "ja" : "nein", ServerWerte.vomServer() ? "ja" : "nein"));
            e.getRight().add(Nebel.debug());
            e.getRight().add(String.format("Textur %d, Hinweis %.2f%s", ClientState.textureStage(), ClientState.hint(),
                    Float.isNaN(ClientState.hintYaw()) ? "" : String.format(", Richtung %.0f, Naehe %.2f", ClientState.hintYaw(), ClientState.near())));
            StringBuilder b = new StringBuilder("Debuffs:");
            for (DebuffType t : DebuffType.values()) b.append(' ').append(t.id(), 0, 4).append(String.format("=%.2f", ClientState.debuff(t)));
            e.getRight().add(b.toString());
        }
    }
}
