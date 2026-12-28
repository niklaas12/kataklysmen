package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Eine Ebene, die der Boss unbrauchbar macht, zeigt das am ganzen Boden, bei jedem Boss anders: Beim Aschenschmied glueht sie auf,
 * beim Winterherz friert sie zu, beim Sturmauge springen Funken, beim Urwuchs wuchert sie zu, beim Lichtschlinger ertrinkt sie in
 * Schatten. Waehrend der Warnung breitet sich der Belag Block fuer Block aus.
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class EbenenBelag {
    private static final int WEIT = 44, HOEHE = 26;
    /** Eine Kachel der Textur deckt so viele Bloecke. */
    private static final int KACHEL = 4;

    private record Zelle(int x, float y, int z, float zufall) {}

    private static final class Ebene {
        KampfEffekt e;
        int rest;
        /** Wie weit sich der Belag ausgebreitet hat (0-1), jetzt und im letzten Tick. */
        float ist, vorher;
        List<Zelle> zellen = List.of();
        BlockPos um = BlockPos.ZERO;
        int naechste;
    }

    private static final Map<Integer, Ebene> EBENEN = new HashMap<>();

    private EbenenBelag() {}

    public static void accept(KampfEffekt e) {
        Ebene b = EBENEN.computeIfAbsent(Math.round(e.y() * 2), k -> new Ebene());
        b.e = e;
        b.rest = e.ticks();
    }

    /** Liegt auf dieser Hoehe schon ein eigener Belag? Dann braucht es die Zackenlinien nicht mehr. */
    static boolean liegt(double y) {
        for (Ebene b : EBENEN.values()) if (b.ist > 0.6f && y >= b.e.y() - 0.1 && y < b.e.y() + b.e.a()) return true;
        return false;
    }

    /** Breitet sich auf dieser Hoehe gerade ein Belag aus? */
    static boolean kommt(double y) {
        for (Ebene b : EBENEN.values()) if (b.ist > 0.12f && y >= b.e.y() - 0.1 && y < b.e.y() + b.e.a()) return true;
        return false;
    }

    private static EventType typ(KampfEffekt e) {
        return EventType.values()[Math.floorMod(e.farbe(), EventType.values().length)];
    }

    @SubscribeEvent
    public static void raus(ClientPlayerNetworkEvent.LoggingOut e) {
        EBENEN.clear();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post ev) {
        Minecraft mc = Minecraft.getInstance();
        if (EBENEN.isEmpty() || mc.isPaused()) return;
        if (mc.level == null) {
            EBENEN.clear();
            return;
        }
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        for (Ebene b : EBENEN.values()) {
            b.vorher = b.ist;
            float soll = --b.rest > 0 ? b.e.b() : 0;
            b.ist += Mth.clamp(soll - b.ist, -0.05f, 0.04f);
            if (--b.naechste <= 0 || b.um.distToCenterSqr(c) > 64) {
                b.naechste = 30;
                b.um = BlockPos.containing(c);
                b.zellen = suche(mc.level, b);
            }
            if (!b.zellen.isEmpty()) beleben(mc.level, b, c);
        }
        EBENEN.values().removeIf(b -> b.rest <= 0 && b.ist <= 0);
    }

    /** Alle freien Bodenflaechen dieser Hoehe rings um die Kamera. */
    private static List<Zelle> suche(ClientLevel l, Ebene b) {
        List<Zelle> r = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), o = new BlockPos.MutableBlockPos();
        int ab = Mth.floor(Math.max(b.e.y() - 1, b.um.getY() - HOEHE)), bis = Mth.ceil(Math.min(b.e.y() + b.e.a(), b.um.getY() + HOEHE));
        for (int dx = -WEIT; dx <= WEIT; dx++) for (int dz = -WEIT; dz <= WEIT; dz++) {
            if (dx * dx + dz * dz > WEIT * WEIT) continue;
            for (int y = ab; y < bis; y++) {
                p.set(b.um.getX() + dx, y, b.um.getZ() + dz);
                BlockState s = l.getBlockState(p);
                if (s.isAir()) continue;
                o.setWithOffset(p, 0, 1, 0);
                BlockState oben = l.getBlockState(o);
                if (!oben.getFluidState().isEmpty() || !oben.getCollisionShape(l, o).isEmpty()) continue;
                VoxelShape f = s.getCollisionShape(l, p);
                if (f.isEmpty() || f.max(net.minecraft.core.Direction.Axis.X) - f.min(net.minecraft.core.Direction.Axis.X) < 0.99 || f.max(net.minecraft.core.Direction.Axis.Z) - f.min(net.minecraft.core.Direction.Axis.Z) < 0.99) continue;
                float h = y + (float) f.max(net.minecraft.core.Direction.Axis.Y);
                if (h < b.e.y() || h >= b.e.y() + b.e.a()) continue;
                r.add(new Zelle(p.getX(), h, p.getZ(), zufall(p.getX(), p.getZ())));
            }
        }
        return r;
    }

    private static float zufall(int x, int z) {
        long h = x * 341873128712L + z * 132897987541L;
        h = (h ^ h >>> 21) * 0x9E3779B97F4A7C15L;
        return (h >>> 40) / (float) (1 << 24);
    }

    /** So deckend liegt der Belag auf diesem Block: Er springt von Block zu Block ueber. */
    private static float deckung(Zelle z, float ist) {
        return Mth.clamp((ist * 1.25f - z.zufall) * 4, 0, 1);
    }

    // ------------------------------------------------------------------ Partikel und Geraeusch

    private static void beleben(ClientLevel l, Ebene b, Vec3 c) {
        RandomSource r = l.random;
        EventType t = typ(b.e);
        for (int i = 0; i < 26; i++) {
            Zelle z = b.zellen.get(r.nextInt(b.zellen.size()));
            if (deckung(z, b.ist) < 0.5f || r.nextFloat() > b.ist) continue;
            double x = z.x + r.nextDouble(), y = z.y + 0.05, zz = z.z + r.nextDouble();
            // Weiter weg weniger, sonst ist das Budget der Partikel dort verbraucht, wo man sie kaum sieht
            if (c.distanceToSqr(x, y, zz) > 18 * 18 && r.nextInt(3) > 0) continue;
            switch (t) {
                case ASCHESOMMER -> {
                    int k = r.nextInt(10);
                    if (k < 2) l.addParticle(ParticleTypes.LAVA, x, y, zz, 0, 0, 0);
                    else if (k < 6) l.addParticle(ParticleTypes.SMALL_FLAME, x, y, zz, g(r, 0.01), 0.03 + r.nextDouble() * 0.06, g(r, 0.01));
                    else if (k < 8) l.addParticle(ParticleTypes.FLAME, x, y, zz, g(r, 0.02), 0.05 + r.nextDouble() * 0.08, g(r, 0.02));
                    else l.addParticle(k == 8 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, x, y, zz, 0, 0.04, 0);
                }
                case EWIGER_WINTER -> {
                    ParticleOptions p = r.nextInt(4) == 0 ? ParticleTypes.ITEM_SNOWBALL : ParticleTypes.SNOWFLAKE;
                    l.addParticle(p, x, y + r.nextDouble() * 0.6, zz, g(r, 0.03), 0.02 + r.nextDouble() * 0.05, g(r, 0.03));
                    if (r.nextInt(6) == 0) l.addParticle(ParticleTypes.CLOUD, x, y, zz, g(r, 0.02), 0.01, g(r, 0.02));
                }
                case STURMFRONT -> {
                    // Ein Funke springt in kurzen Schritten ueber den Boden
                    double w = r.nextDouble() * Math.PI * 2;
                    for (int j = 0; j < 4; j++) l.addParticle(ParticleTypes.ELECTRIC_SPARK, x + Math.cos(w) * j * 0.25 + g(r, 0.08), y + 0.1 + r.nextDouble() * 0.5, zz + Math.sin(w) * j * 0.25 + g(r, 0.08), g(r, 0.4), 0.3 + r.nextDouble() * 0.8, g(r, 0.4));
                }
                case WUCHERUNG -> {
                    if (r.nextInt(3) == 0) l.addParticle(ModRegistry.POLLEN.get(), x, y + r.nextDouble() * 1.2, zz, g(r, 0.02), 0.02, g(r, 0.02));
                    else l.addParticle(r.nextInt(4) == 0 ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.COMPOSTER, x, y + 0.2 + r.nextDouble() * 0.6, zz, 0, 0.02, 0);
                }
                default -> {
                    int k = r.nextInt(6);
                    if (k < 3) l.addParticle(ParticleTypes.REVERSE_PORTAL, x, y, zz, g(r, 0.02), 0.03 + r.nextDouble() * 0.06, g(r, 0.02));
                    else if (k < 5) l.addParticle(ParticleTypes.SMOKE, x, y, zz, 0, 0.02, 0);
                    else l.addParticle(ParticleTypes.SCULK_SOUL, x, y, zz, 0, 0.05, 0);
                }
            }
        }
        if (r.nextInt(18) == 0 && b.ist > 0.2f) {
            Zelle z = b.zellen.get(r.nextInt(b.zellen.size()));
            SoundEvent s = switch (t) {
                case ASCHESOMMER -> r.nextInt(3) == 0 ? SoundEvents.LAVA_POP : SoundEvents.FIRE_AMBIENT;
                case EWIGER_WINTER -> SoundEvents.POWDER_SNOW_STEP;
                case STURMFRONT -> SoundEvents.AMETHYST_BLOCK_RESONATE;
                case WUCHERUNG -> SoundEvents.CAVE_VINES_STEP;
                default -> SoundEvents.SCULK_BLOCK_SPREAD;
            };
            l.playLocalSound(z.x + 0.5, z.y, z.z + 0.5, s, SoundSource.HOSTILE, 1.4f * b.ist, 0.6f + r.nextFloat() * 0.4f, false);
        }
    }

    private static double g(RandomSource r, double weit) {
        return (r.nextDouble() * 2 - 1) * weit;
    }

    // ------------------------------------------------------------------ Boden

    /** Vor den Bodenzeichen: Warnungen liegen obenauf. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void zeichnen(RenderLevelStageEvent ev) {
        if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || EBENEN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = ev.getPartialTick().getGameTimeDeltaPartialTick(false), t = mc.level.getGameTime() % 72000 + pt;
        Vec3 c = ev.getCamera().getPosition();
        PoseStack ps = ev.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        for (Ebene b : EBENEN.values()) {
            RenderType rt = RenderType.entityTranslucentEmissive(bild(typ(b.e)));
            float ist = Mth.lerp(pt, b.vorher, b.ist);
            // Erst der Belag, darueber versetzt ein zweites Mal als Glimmen, das von der Mitte nach aussen laeuft
            for (int lage = 0; lage < 2; lage++) {
                VertexConsumer v = buf.getBuffer(rt);
                for (Zelle z : b.zellen) {
                    double dx = z.x + 0.5 - c.x, dz = z.z + 0.5 - c.z, fern = Math.sqrt(dx * dx + dz * dz);
                    if (lage == 1 && fern > 26) continue;
                    float a = deckung(z, ist) * (float) Mth.clamp((WEIT - fern) / 8, 0, 1);
                    float mitte = Mth.sqrt((z.x - b.e.x()) * (z.x - b.e.x()) + (z.z - b.e.z()) * (z.z - b.e.z()));
                    float puls = 0.5f + 0.5f * Mth.sin(t * 0.13f - mitte * 0.45f + z.zufall);
                    // Wo er gerade uebergesprungen ist, blitzt es kurz heller
                    a *= lage == 0 ? 0.9f : 0.75f * puls;
                    if (a < 0.02f) continue;
                    float hell = lage == 0 ? 0.78f + 0.22f * puls : 1;
                    float hoch = 0.008f + 0.004f * lage + (float) Math.min(0.06, Math.sqrt(dx * dx + dz * dz + (z.y - c.y) * (z.y - c.y)) * 0.0008);
                    int uv = lage == 0 ? 0 : KACHEL / 2;
                    float u0 = Math.floorMod(z.x + uv, KACHEL) / (float) KACHEL, w0 = Math.floorMod(z.z + uv, KACHEL) / (float) KACHEL, s = 1f / KACHEL;
                    ps.pushPose();
                    ps.translate(z.x - c.x, z.y + hoch - c.y, z.z - c.z);
                    Matrix4f m = ps.last().pose();
                    ecke(v, ps, m, 0, 0, u0, w0, hell, a);
                    ecke(v, ps, m, 0, 1, u0, w0 + s, hell, a);
                    ecke(v, ps, m, 1, 1, u0 + s, w0 + s, hell, a);
                    ecke(v, ps, m, 1, 0, u0 + s, w0, hell, a);
                    ps.popPose();
                }
                buf.endBatch(rt);
            }
        }
    }

    private static ResourceLocation bild(EventType t) {
        return Kataklysmen.id("textures/misc/ebene_" + t.boss + ".png");
    }

    private static void ecke(VertexConsumer v, PoseStack ps, Matrix4f m, float x, float z, float u, float w, float hell, float a) {
        v.addVertex(m, x, 0, z).setColor(hell, hell, hell, a).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 1, 0);
    }
}
