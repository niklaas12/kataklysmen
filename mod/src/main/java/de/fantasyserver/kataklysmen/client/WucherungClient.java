package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.wucherung.RankeEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Client-Visuals der Wucherung (Abschnitt 9 und 10). Ruhe = fast zu schoener Fruehling, Bluete (Sturmphase) = dichte
 * Sporen, starke Farben, Nebel. Alles haengt am Staerke-Regler, unter Daechern abgeschwaecht.
 * <ul>
 * <li>Gesaettigte Pflanzen ueber die Biom-Toenung ({@link Toenung}), Ranken-Textur aus dem M1-Prototyp.</li>
 * <li>Leuchtende Sporen steigen auf und schimmern im Dunkeln: viele im Wald, fast keine in der Wueste.</li>
 * <li>Leicht gruenliches, warmes Licht und feuchter Dunst (Nebelfarbe, kuerzere Sicht, DH-Fernnebel), gelbe
 * Pollenwolken, bei starker Pollen-Belastung ein Schleier auf dem Bildschirm (ab {@code sichtAb}).</li>
 * <li>Summen, Rascheln, leises Knacken nahe Ranken (Platzhalter-Sounds).</li>
 * <li>Hinweis (Abschnitt 7): Alle Sporen stroemen langsam zum Riss, Leuchtpartikel ueber Pflanzen sind in dieser
 * Richtung dichter, nahe am Riss steht eine grosse Bluete am Horizont.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class WucherungClient {
    private static final RandomSource RANDOM = RandomSource.create();
    static final ResourceLocation BLUETE = Kataklysmen.id("textures/misc/bluete_horizont.png");

    /** Ruhe: warmes Hellgruen, Bluete: satteres Gruen. */
    static final float RUHE_R = 0.78f, RUHE_G = 0.88f, RUHE_B = 0.60f;
    static final float BLUETE_R = 0.62f, BLUETE_G = 0.82f, BLUETE_B = 0.42f;

    private static int tick;
    private static float wanderYaw = RANDOM.nextFloat() * 360f;
    private static float bluete;
    private static float horizontAlpha, oHorizontAlpha;
    @Nullable private static Summen summen;
    private static int naechstesRascheln = 100, naechstesKnacken = 60;

    private WucherungClient() {}

    static boolean aktiv() {
        return ClientState.event() == EventType.WUCHERUNG && ClientState.strength() > 0.01f;
    }

    static Vec3 richtung(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    /** Hinweis-Zug 0-1 (wie bei Winter und Asche): naeher = staerker. */
    private static float zug() {
        if (Float.isNaN(ClientState.hintYaw())) return 0f;
        return Mth.clamp(ClientState.hint() * (0.5f + 0.5f * ClientState.near()), 0f, 1f);
    }

    /** Sporendichte des Bioms: Wald 1, ohne Niederschlag (Wueste, Tafelberge, Savanne) fast keine, sonst mittel. */
    static float bewuchs(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA)) return 1f;
        if (!b.value().hasPrecipitation()) return 0.05f;
        return 0.5f;
    }

    static boolean pflanze(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.getBlock() instanceof BushBlock;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        oHorizontAlpha = horizontAlpha;
        if (!aktiv()) {
            if (summen != null) summen.ziel = 0f;
            horizontAlpha = Math.max(0f, horizontAlpha - 0.02f);
            return;
        }
        float aussen = ClientState.outdoorStrength();
        boolean sturm = ClientState.storm();
        bluete += ((sturm ? 1f : 0f) - bluete) * 0.01f;
        wanderYaw += (RANDOM.nextFloat() - 0.5f) * 2f;
        float hy = ClientState.hintYaw(), z = zug();
        float driftYaw = Float.isNaN(hy) ? wanderYaw : wanderYaw + Mth.wrapDegrees(hy - wanderYaw) * z;

        partikel(mc.level, mc.player, aussen, driftYaw, z);
        float zielAlpha = !Float.isNaN(hy) && ClientState.near() > 0.9f ? 0.6f * Mth.clamp(aussen * 1.5f, 0f, 1f) : 0f;
        horizontAlpha += (zielAlpha - horizontAlpha) * 0.02f;
        geraeusche(mc, aussen);
    }

    private static void partikel(ClientLevel level, LocalPlayer p, float aussen, float driftYaw, float zug) {
        float pf = ClientState.particleFactor();
        float dichte = bewuchs(level.getBiome(p.blockPosition()));
        // Leuchtende Sporen: steigen vom Boden auf und stroemen langsam zum Riss
        Vec3 drift = richtung(driftYaw).scale(0.01 + 0.015 * zug);
        int n = Math.round(Mth.lerp(bluete, 3f, 12f) * aussen * pf * dichte);
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 16, zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 16;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz));
            if (Math.abs(y - p.getY()) > 12) continue;
            level.addParticle(ModRegistry.SPOREN.get(), x, y + RANDOM.nextDouble() * 3, zz, drift.x, 0.008 + RANDOM.nextDouble() * 0.01, drift.z);
        }
        // Leuchtpartikel ueber Pflanzen, in Richtung des Risses dichter
        float hy = ClientState.hintYaw();
        int m = Math.round(Mth.lerp(bluete, 2f, 5f) * aussen * pf * dichte);
        for (int i = 0; i < m; i++) {
            float yaw = RANDOM.nextFloat() * 360f;
            if (!Float.isNaN(hy)) {
                float w = 1f + 2f * zug * Math.max(0f, Mth.cos(Mth.wrapDegrees(yaw - hy) * Mth.DEG_TO_RAD));
                if (RANDOM.nextFloat() * (1f + 2f * zug) > w) continue;
            }
            double d = 3 + RANDOM.nextDouble() * 13;
            Vec3 r = richtung(yaw).scale(d);
            double x = p.getX() + r.x, zz = p.getZ() + r.z;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz));
            if (Math.abs(y - p.getY()) > 12 || !pflanze(level.getBlockState(BlockPos.containing(x, y - 1, zz)))) continue;
            level.addParticle(ModRegistry.LEUCHTEN.get(), x, y + 0.2 + RANDOM.nextDouble() * 0.8, zz, 0, 0.002, 0);
        }
        // Gelbe Pollenwolken: in der Bluete haeufiger
        if (tick % 10 == 0 && RANDOM.nextFloat() < Mth.lerp(bluete, 0.15f, 0.6f) * aussen * dichte) {
            Vec3 r = richtung(RANDOM.nextFloat() * 360f).scale(6 + RANDOM.nextDouble() * 14);
            double x = p.getX() + r.x, zz = p.getZ() + r.z;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz));
            for (int i = 0; i < Math.round(10 * pf); i++)
                level.addParticle(ModRegistry.POLLEN.get(), x + RANDOM.nextGaussian() * 1.2, y + 0.5 + RANDOM.nextDouble() * 1.5, zz + RANDOM.nextGaussian() * 1.2, drift.x, 0, drift.z);
        }
    }

    // ------------------------------------------------------------------ Bluete am Horizont (Hinweis nahe am Riss)

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float a = Mth.lerp(pt, oHorizontAlpha, horizontAlpha);
        float hy = ClientState.hintYaw();
        if (a <= 0.01f || Float.isNaN(hy)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        double weit = Math.max(48, Math.min(180, RenderSystem.getShaderFogEnd() * 0.8));
        Vec3 d = richtung(hy).scale(weit);
        float breite = (float) (weit * 0.25);
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucent(BLUETE);
        VertexConsumer v = buf.getBuffer(rt);
        ps.pushPose();
        ps.translate(d.x, mc.player.getY() - 2 + breite * 0.45 - c.y, d.z);
        ps.translate(mc.player.getX() - c.x, 0, mc.player.getZ() - c.z);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-cam.getYRot() + 180f));
        Matrix4f mat = ps.last().pose();
        float x = breite / 2, y = breite / 2;
        v.addVertex(mat, -x, -y, 0).setColor(1f, 1f, 1f, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(mat, x, -y, 0).setColor(1f, 1f, 1f, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(mat, x, y, 0).setColor(1f, 1f, 1f, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(mat, -x, y, 0).setColor(1f, 1f, 1f, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 0, 1);
        ps.popPose();
        buf.endBatch(rt);
    }

    // ------------------------------------------------------------------ Geraeusche

    private static void geraeusche(Minecraft mc, float aussen) {
        LocalPlayer p = mc.player;
        float laut = aussen * (mc.level.isDay() ? Mth.lerp(bluete, 0.3f, 0.6f) : 0.1f);
        if ((summen == null || summen.isStopped()) && laut > 0.02f) {
            summen = new Summen();
            mc.getSoundManager().play(summen);
        }
        if (summen != null) summen.ziel = Mth.clamp(laut, 0f, 1f);
        if (tick >= naechstesRascheln) {
            naechstesRascheln = tick + 120 + RANDOM.nextInt(240);
            if (aussen > 0.1f) {
                Vec3 d = richtung(RANDOM.nextFloat() * 360f).scale(6 + RANDOM.nextDouble() * 8);
                mc.level.playLocalSound(p.getX() + d.x, p.getY() + 1, p.getZ() + d.z, ModRegistry.SOUND_RASCHELN.get(), SoundSource.AMBIENT, 0.5f * aussen, 0.9f + RANDOM.nextFloat() * 0.2f, false);
            }
        }
        if (tick >= naechstesKnacken) {
            naechstesKnacken = tick + 40 + RANDOM.nextInt(80);
            List<RankeEntity> nah = mc.level.getEntitiesOfClass(RankeEntity.class, p.getBoundingBox().inflate(12));
            if (!nah.isEmpty()) {
                RankeEntity r = nah.get(RANDOM.nextInt(nah.size()));
                mc.level.playLocalSound(r.getX(), r.getY() + 0.5, r.getZ(), ModRegistry.SOUND_KNACKEN.get(), SoundSource.HOSTILE, 0.4f, 0.8f + RANDOM.nextFloat() * 0.3f, false);
            }
        }
    }

    /** Summen als Endlosschleife um den Spieler. */
    static final class Summen extends AbstractTickableSoundInstance {
        float ziel;

        Summen() {
            super(ModRegistry.SOUND_SUMMEN.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01f;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            volume += (ziel - volume) * 0.05f;
            pitch = 0.9f + 0.15f * bluete;
            if (ziel <= 0f && volume < 0.01f) stop();
        }
    }

    // ------------------------------------------------------------------ Nebel, Farbe, Schleier

    static float farbe(float ruhe, float voll) {
        return Mth.lerp(bluete, ruhe, voll);
    }

    /** Pollen-Schleier 0-1 ab der Stufe sichtAb (eigener Debuff-Wert, auch nach dem Event, bis er abgebaut ist). */
    static float schleier() {
        float v = ClientState.debuff(DebuffType.POLLEN);
        int ab = ServerWerte.sichtAb();
        if (v < ab) return 0f;
        return Mth.clamp((v - ab + 1f) / (ClientState.maxStage() - ab + 1f), 0f, 1f);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (!aktiv() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        Nebel.toenen(e, Math.min(1f, ClientState.outdoorStrength() * 0.8f) * (Shader.aktiv(tick) ? 0.4f : 1f),
                farbe(RUHE_R, BLUETE_R), farbe(RUHE_G, BLUETE_G), farbe(RUHE_B, BLUETE_B));
    }

    /** Feuchter Dunst: Sicht als Anteil der normalen (Ruhe 0,75, Bluete 0,5). */
    static float sichtAnteil() {
        return Mth.lerp(Nebel.ruhe(ClientState.outdoorStrength()), 1f, Mth.lerp(bluete, 0.75f, 0.5f));
    }

    /** Mit Fernsicht: 1200 Bloecke in der Ruhe, 700 in der Bluete (Startwerte). */
    @Nullable
    static Nebel.Ziel nebel() {
        if (!aktiv()) return null;
        return new Nebel.Ziel(Nebel.ruhe(ClientState.outdoorStrength()), sichtAnteil(), Nebel.weite(bluete, 1200f, 700f), 0.1f);
    }

    /** Pollen-Schleier: nimmt voll ausgepraegt 40 % der normalen Sicht. */
    @Nullable
    static Nebel.Ziel schleierNebel() {
        float s = schleier();
        return s <= 0f ? null : new Nebel.Ziel(s, 1f - 0.4f * s, Nebel.normaleSicht() * 0.6f, 0.2f);
    }

    /** GUI-Ebene: leicht gruenlich-warmer Filter (im Shader-Modus staerker) und der gelbe Pollen-Schleier. */
    public static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        if (Minecraft.getInstance().player == null) return;
        if (aktiv()) {
            float a = (Shader.aktiv(tick) ? 0.14f : 0.06f) * ClientState.outdoorStrength() * (0.8f + 0.4f * bluete);
            if (a > 0.005f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | 0xB8E07A);
        }
        float sch = schleier();
        if (sch > 0f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (0.30f * sch * 255) << 24) | 0xE8D468);
    }

    static String debug() {
        Minecraft mc = Minecraft.getInstance();
        float dichte = mc.level != null && mc.player != null ? bewuchs(mc.level.getBiome(mc.player.blockPosition())) : 0f;
        return String.format("Bluete %.2f, Sicht %.2f, Bewuchs %.2f, Schleier %.2f, Horizont %.2f, Shader %s", bluete, sichtAnteil(), dichte, schleier(), horizontAlpha, Shader.aktiv(0) ? "ja" : "nein");
    }
}
