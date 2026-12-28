package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;

/**
 * Der Pulssturm zieht in die Arena ({@link KampfEffekt.Art#STURM}): ab Phase 2 schwach, in Phase 3 mit voller Kraft. Hier entstehen
 * Partikel und Geraeusche, {@link ArenaHimmel} verdunkelt den Himmel und verkuerzt die Sicht. Beim Lichtschlinger kommt der
 * schwarze Nebel dazu: Von oben ein wogendes Meer, darin sieht man kaum die Hand vor Augen, ausser neben einem Licht.
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
final class ArenaSturm {
    private static final ResourceLocation NEBEL = Kataklysmen.id("textures/misc/schwarzer_nebel.png");
    private static final float KEINER = (float) AufgabenBoss.KEIN_NEBEL, TIEF = -8;

    @Nullable private static KampfEffekt zuletzt;
    private static int rest, uhr;
    private static float staerke, vorher, hoch = TIEF, hochVorher = TIEF, blind, licht;
    private static float windYaw = 40;
    @Nullable private static BlockPos mitte;

    private ArenaSturm() {}

    static void accept(KampfEffekt e) {
        zuletzt = e;
        rest = e.ticks();
        mitte = BlockPos.containing(e.x(), e.y(), e.z());
    }

    /** 0 = ruhig, 1 = voller Sturm. */
    static float staerke() {
        return staerke;
    }

    /** So weit steckt die Kamera im schwarzen Nebel (0-1). */
    static float blind() {
        return blind;
    }

    /** Sicht im schwarzen Nebel; neben einem Licht weicht er zurueck. */
    static float blindSicht() {
        return Mth.lerp(licht, 7f, 17f);
    }

    /** Der Wind frischt auf und laesst nach (0-1). */
    static float boe() {
        return Mth.clamp(0.5f + 0.35f * Mth.sin(uhr * 0.031f) + 0.25f * Mth.sin(uhr * 0.083f + 1), 0, 1);
    }

    private static EventType typ() {
        return EventType.values()[Math.floorMod(zuletzt.farbe(), EventType.values().length)];
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post ev) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        if (mc.level == null || mc.player == null || mc.level.dimension() != Arena.DIMENSION) {
            zuletzt = null;
            staerke = vorher = blind = 0;
            hoch = hochVorher = TIEF;
            return;
        }
        if (zuletzt == null) return;
        uhr++;
        boolean da = --rest > 0;
        vorher = staerke;
        staerke += Mth.clamp((da ? zuletzt.a() : 0) - staerke, -0.008f, 0.012f);
        hochVorher = hoch;
        float soll = da && zuletzt.b() > KEINER + 1 ? zuletzt.b() : TIEF;
        hoch += Mth.clamp(soll - hoch, -0.2f, 0.12f);
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        boolean drin = hoch > TIEF + 0.1f && c.y < zuletzt.y() + hoch && c.distanceToSqr(zuletzt.x(), c.y, zuletzt.z()) < 60 * 60;
        blind += Mth.clamp((drin ? 1 : 0) - blind, -0.12f, 0.12f);
        boolean hell = mc.level.getBrightness(LightLayer.BLOCK, BlockPos.containing(c)) >= LichtschlingerEntity.NEBEL_LICHT;
        licht += Mth.clamp((hell ? 1 : 0) - licht, -0.05f, 0.05f);
        if (!da && staerke <= 0 && hoch <= TIEF) {
            zuletzt = null;
            return;
        }
        windYaw += (mc.level.random.nextFloat() - 0.5f) * 4;
        partikel(mc.level, mc.player, staerke * ClientState.particleFactor());
        geraeusch(mc.level, mc.player);
        if (hoch > TIEF + 0.1f) schwaden(mc.level, c);
    }

    // ------------------------------------------------------------------ Partikel

    /** Ist ueber dieser Stelle freier Himmel? Die unsichtbare Decke der Arena zaehlt nicht. */
    private static boolean offen(ClientLevel l, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 34; i += i < 12 ? 1 : 2) {
            BlockState s = l.getBlockState(p.set(Mth.floor(x), Mth.floor(y) + i, Mth.floor(z)));
            if (!s.isAir() && !s.is(Blocks.BARRIER) && s.canOcclude()) return false;
        }
        return true;
    }

    private static int zahl(RandomSource r, float n) {
        int k = (int) n;
        return r.nextFloat() < n - k ? k + 1 : k;
    }

    private static double streu(RandomSource r, double weit) {
        return (r.nextDouble() * 2 - 1) * weit;
    }

    private static void partikel(ClientLevel l, Player p, float k) {
        if (k <= 0.02f) return;
        RandomSource r = l.random;
        float boe = boe();
        Vec3 w = Vec3.directionFromRotation(0, windYaw);
        switch (typ()) {
            case ASCHESOMMER -> {
                for (int i = zahl(r, 16 * k); i > 0; i--) {
                    double x = p.getX() + streu(r, 18), y = p.getY() + 1 + r.nextDouble() * 9, z = p.getZ() + streu(r, 18);
                    l.addParticle(ModRegistry.ASCHE.get(), x, y, z, w.x * 0.06, -0.03 - r.nextDouble() * 0.03, w.z * 0.06);
                }
                // Funken steigen mit der Hitze auf
                for (int i = zahl(r, 5 * k); i > 0; i--) {
                    double x = p.getX() + streu(r, 20), z = p.getZ() + streu(r, 20);
                    l.addParticle(r.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, x, p.getY() - 3 + r.nextDouble() * 5, z, w.x * 0.03, 0.06 + r.nextDouble() * 0.1, w.z * 0.03);
                }
                for (int i = zahl(r, 1.2f * k); i > 0; i--) l.addParticle(ModRegistry.FLIMMERN.get(), p.getX() + streu(r, 14), p.getY() + 0.1 + r.nextDouble() * 2, p.getZ() + streu(r, 14), 0, 0, 0);
            }
            case EWIGER_WINTER -> {
                double quer = 0.35 + 0.75 * boe;
                for (int i = zahl(r, 60 * k); i > 0; i--) {
                    double x = p.getX() + streu(r, 16) - w.x * 10, y = p.getY() - 1 + r.nextDouble() * 10, z = p.getZ() + streu(r, 16) - w.z * 10;
                    if (offen(l, x, y, z)) l.addParticle(ModRegistry.SCHNEE.get(), x, y, z, w.x * quer, -0.05 - r.nextDouble() * 0.06, w.z * quer);
                }
            }
            case STURMFRONT -> {
                for (int i = zahl(r, 26 * k); i > 0; i--) {
                    double x = p.getX() + streu(r, 14) - w.x * 4, y = p.getY() + 4 + r.nextDouble() * 9, z = p.getZ() + streu(r, 14) - w.z * 4;
                    if (offen(l, x, y, z)) l.addParticle(ModRegistry.REGEN.get(), x, y, z, w.x * 0.45, -1.3 - r.nextDouble() * 0.3, w.z * 0.45);
                }
                if (r.nextFloat() < 0.004f * k) l.setSkyFlashTime(2);
            }
            case WUCHERUNG -> {
                for (int i = zahl(r, 9 * k); i > 0; i--)
                    l.addParticle(ModRegistry.SPOREN.get(), p.getX() + streu(r, 16), p.getY() - 1 + r.nextDouble() * 7, p.getZ() + streu(r, 16), w.x * 0.05, 0.004, w.z * 0.05);
                for (int i = zahl(r, 3 * k); i > 0; i--)
                    l.addParticle(ModRegistry.POLLEN.get(), p.getX() + streu(r, 16), p.getY() + r.nextDouble() * 5, p.getZ() + streu(r, 16), w.x * 0.06, 0, w.z * 0.06);
                for (int i = zahl(r, 2 * k); i > 0; i--)
                    l.addParticle(ParticleTypes.CHERRY_LEAVES, p.getX() + streu(r, 16), p.getY() + 3 + r.nextDouble() * 7, p.getZ() + streu(r, 16), 0, 0, 0);
            }
            case EWIGE_NACHT -> {
                for (int i = zahl(r, 5 * k); i > 0; i--)
                    l.addParticle(ParticleTypes.SMOKE, p.getX() + streu(r, 16), p.getY() + r.nextDouble() * 6, p.getZ() + streu(r, 16), w.x * 0.03, 0.01, w.z * 0.03);
                for (int i = zahl(r, 2 * k); i > 0; i--)
                    l.addParticle(ParticleTypes.REVERSE_PORTAL, p.getX() + streu(r, 14), p.getY() + r.nextDouble() * 5, p.getZ() + streu(r, 14), w.x * 0.04, 0.02, w.z * 0.04);
            }
            default -> {}
        }
    }

    /** Aus dem schwarzen Meer loesen sich Fetzen. */
    private static void schwaden(ClientLevel l, Vec3 c) {
        RandomSource r = l.random;
        for (int i = zahl(r, 5 * ClientState.particleFactor()); i > 0; i--) {
            double x = c.x + streu(r, 22), z = c.z + streu(r, 22), y = zuletzt.y() + hoch - 0.2;
            if (x * x + z * z < 1 || Math.abs(y - c.y) > 24 || !l.getBlockState(BlockPos.containing(x, y, z)).isAir()) continue;
            l.addParticle(r.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, x, y, z, streu(r, 0.02), 0.03 + r.nextDouble() * 0.03, streu(r, 0.02));
        }
    }

    private static void geraeusch(ClientLevel l, Player p) {
        if (staerke < 0.1f || uhr % 60 != 0) return;
        SoundEvent s = switch (typ()) {
            case ASCHESOMMER -> ModRegistry.SOUND_ASCHE_WIND.get();
            case EWIGER_WINTER -> ModRegistry.SOUND_WINTER_WIND.get();
            case STURMFRONT -> uhr % 240 == 0 ? ModRegistry.SOUND_DONNER_FERN.get() : ModRegistry.SOUND_STURM_WIND.get();
            case WUCHERUNG -> uhr % 120 == 0 ? ModRegistry.SOUND_KNACKEN.get() : ModRegistry.SOUND_RASCHELN.get();
            default -> uhr % 180 == 0 ? ModRegistry.SOUND_FLUESTERN.get() : SoundEvents.SCULK_BLOCK_SPREAD;
        };
        Vec3 w = Vec3.directionFromRotation(0, windYaw).scale(6);
        l.playLocalSound(p.getX() - w.x, p.getY() + 3, p.getZ() - w.z, s, SoundSource.WEATHER, 0.35f + 0.55f * staerke, 0.85f + 0.25f * boe(), false);
    }

    // ------------------------------------------------------------------ Schwarzer Nebel

    private static final int WEIT = 52, FELD = 4;
    /** Uebereinander liegende Schleier: Abstand unter der Oberflaeche und Deckung. */
    private static final float[][] SCHLEIER = {{2.2f, 1f}, {1.3f, 1f}, {0.7f, 0.85f}, {0.2f, 0.7f}, {-0.4f, 0.4f}};

    @SubscribeEvent
    public static void zeichnen(RenderLevelStageEvent ev) {
        if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || zuletzt == null || hoch <= TIEF + 0.1f) return;
        Minecraft mc = Minecraft.getInstance();
        float pt = ev.getPartialTick().getGameTimeDeltaPartialTick(false), t = uhr + pt, h = Mth.lerp(pt, hochVorher, hoch);
        Vec3 c = ev.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucentEmissive(NEBEL);
        PoseStack ps = ev.getPoseStack();
        ps.pushPose();
        ps.translate(zuletzt.x() - c.x, zuletzt.y() - c.y, zuletzt.z() - c.z);
        Matrix4f m = ps.last().pose();
        // Von oben gesehen von unten nach oben, von unten umgekehrt
        boolean oben = c.y > zuletzt.y() + h;
        for (int i = 0; i < SCHLEIER.length; i++) {
            float[] s = SCHLEIER[oben ? i : SCHLEIER.length - 1 - i];
            VertexConsumer v = buf.getBuffer(rt);
            float zug = (1 + s[0]) * 0.012f * t, dreh = s[0] * 7;
            for (int x = -WEIT; x < WEIT; x += FELD) for (int z = -WEIT; z < WEIT; z += FELD) {
                if (x * x + z * z > WEIT * WEIT) continue;
                punkt(v, ps, m, x, z, h - s[0], s[1], zug, dreh, t);
                punkt(v, ps, m, x, z + FELD, h - s[0], s[1], zug, dreh, t);
                punkt(v, ps, m, x + FELD, z + FELD, h - s[0], s[1], zug, dreh, t);
                punkt(v, ps, m, x + FELD, z, h - s[0], s[1], zug, dreh, t);
            }
            buf.endBatch(rt);
        }
        ps.popPose();
    }

    private static void punkt(VertexConsumer v, PoseStack ps, Matrix4f m, float x, float z, float y, float a, float zug, float dreh, float t) {
        float rand = Mth.clamp((WEIT - Mth.sqrt(x * x + z * z)) / 14, 0, 1);
        float welle = 0.22f * Mth.sin(x * 0.21f + t * 0.03f + dreh) + 0.18f * Mth.sin(z * 0.17f - t * 0.024f);
        v.addVertex(m, x, y + welle, z).setColor(1, 1, 1, a * rand).setUv((x + dreh + zug) / 16f, (z - dreh + zug * 0.6f) / 16f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 1, 0);
    }

    /** Im schwarzen Nebel wird es auch am Bildschirmrand dunkel; mit Shader, der den Nebel selbst rechnet, ueberall. */
    static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        if (blind <= 0.01f) return;
        int b = g.guiWidth(), h = g.guiHeight();
        float a = blind * (1 - 0.55f * licht);
        if (Shader.aktiv(uhr)) g.fill(0, 0, b, h, (int) (a * 215) << 24 | 0x05030A);
        int rand = (int) (a * 235) << 24 | 0x05030A;
        g.fillGradient(0, 0, b, h / 3, rand, 0x05030A);
        g.fillGradient(0, h - h / 3, b, h, 0x05030A, rand);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
