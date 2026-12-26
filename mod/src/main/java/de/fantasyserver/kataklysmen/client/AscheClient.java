package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Client-Visuals des Aschesommers (Abschnitt 9 und 10). Ruhe = bernsteinfarbener Dunst, Hitzewelle (Sturmphase) =
 * tiefrot, starkes Flimmern, Ascheregen. Alles haengt am Staerke-Regler, unter Daechern abgeschwaecht.
 * <ul>
 * <li>Orange bis roetlicher Farbfilter (GUI-Ebene), dunstiger Himmel ueber Nebelfarbe und kuerzere Sicht, DH-Fernnebel.
 * Eine eigene Himmelsfarbe gibt es in NeoForge 1.21.1 nicht als Event.</li>
 * <li>Hitzeflimmern als fast durchsichtige Partikel ueber heissem Boden, feiner grauer Ascheregen, Dampf ueber
 * Wasser, unter Wasser truebere Farbe.</li>
 * <li>Tumbleweeds: reine Client-Objekte (kein Entity, keine Kollision, kein Schaden, nicht anvisierbar), nur an Land,
 * nur in der Ferne, verschwinden vor der Annaeherung.</li>
 * <li>Fata Morganas als Client-Billboards am Horizont: natuerliche Spiegelungen (See, Oase) in zufaelliger Richtung,
 * Hinweis-Spiegelungen nur in Richtung des Risses, nahe am Riss zeigt sie den Riss selbst. Nicht greifbar,
 * verschwinden beim Naeherkommen.</li>
 * <li>Heisser Wind, ferne Zikaden, knisterndes Feuer (Platzhalter-Sounds).</li>
 * <li>Hinweis (Abschnitt 7): Anteil der Hinweis-Spiegelungen steigt mit der Laufzeit; die Tumbleweeds rollen vom
 * Riss her.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class AscheClient {
    private static final RandomSource RANDOM = RandomSource.create();
    static final ResourceLocation TUMBLEWEED = Kataklysmen.id("textures/misc/tumbleweed.png");
    static final ResourceLocation[] SPIEGELUNG = {
            Kataklysmen.id("textures/misc/fata_morgana_see.png"),
            Kataklysmen.id("textures/misc/fata_morgana_oase.png"),
            Kataklysmen.id("textures/misc/fata_morgana_riss.png")};
    static final int SEE = 0, OASE = 1, RISS = 2;

    /** Ruhe: Bernstein, Hitzewelle: Tiefrot. */
    static final float RUHE_R = 0.86f, RUHE_G = 0.66f, RUHE_B = 0.40f;
    static final float WELLE_R = 0.78f, WELLE_G = 0.33f, WELLE_B = 0.18f;

    private static int tick;
    private static float windYaw = RANDOM.nextFloat() * 360f;
    private static float welle;
    @Nullable private static WarmerWind wind;
    private static final List<Tumbleweed> TUMBLEWEEDS = new ArrayList<>();
    private static final List<Spiegelung> SPIEGELUNGEN = new ArrayList<>();
    private static int naechsteZikaden = 200, naechstesFeuer = 300;

    private AscheClient() {}

    static boolean aktiv() {
        return ClientState.event() == EventType.ASCHESOMMER && ClientState.strength() > 0.01f;
    }

    static Vec3 richtung(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    /** Hinweis-Zug 0-1 (wie beim Winter): naeher = staerker. */
    private static float zug() {
        if (Float.isNaN(ClientState.hintYaw())) return 0f;
        return Mth.clamp(ClientState.hint() * (0.5f + 0.5f * ClientState.near()), 0f, 1f);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (!aktiv()) {
            if (wind != null) wind.ziel = 0f;
            TUMBLEWEEDS.clear();
            SPIEGELUNGEN.clear();
            return;
        }
        float s = ClientState.strength();
        float aussen = ClientState.outdoorStrength();
        boolean hitzewelle = ClientState.storm();
        welle += ((hitzewelle ? 1f : 0f) - welle) * 0.01f;

        // Heisser Wind: wechselt langsam die Richtung, mit der Hinweisstaerke weht er vom Riss her
        windYaw += (RANDOM.nextFloat() - 0.5f) * 1.5f;
        float hy = ClientState.hintYaw();
        float z = zug();
        float rollYaw = Float.isNaN(hy) ? windYaw : windYaw + Mth.wrapDegrees(hy + 180f - windYaw) * z;

        partikel(mc.level, mc.player, s, aussen, hitzewelle);
        tumbleweeds(mc.level, mc.player, aussen, rollYaw);
        spiegelungen(mc.level, mc.player, aussen);
        geraeusche(mc, aussen, hitzewelle);
    }

    // ------------------------------------------------------------------ Partikel

    private static void partikel(ClientLevel level, LocalPlayer p, float s, float aussen, boolean hitzewelle) {
        float pf = ClientState.particleFactor();
        // Hitzeflimmern ueber heissem Boden in der Sonne
        boolean tag = level.isDay();
        int n = Math.round((hitzewelle ? 6 : 2) * aussen * pf * (tag ? 1f : 0.3f));
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 14, zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 14;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(zz));
            if (Math.abs(y - p.getY()) > 8 || Math.hypot(x - p.getX(), zz - p.getZ()) < 4) continue;
            BlockState boden = level.getBlockState(BlockPos.containing(x, y - 1, zz));
            if (!boden.getFluidState().isEmpty()) continue;
            level.addParticle(ModRegistry.FLIMMERN.get(), x, y + 0.1, zz, 0, 0, 0);
        }
        // Ascheregen in der Hitzewelle (in der Ruhe nur vereinzelt)
        int asche = Math.round((hitzewelle ? 14 : 1) * s * pf);
        Vec3 w = richtung(windYaw);
        for (int i = 0; i < asche; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 16, zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 16;
            double y = p.getY() + 4 + RANDOM.nextDouble() * 8;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz)) > y) continue;
            level.addParticle(ModRegistry.ASCHE.get(), x, y, zz, w.x * 0.03, -0.03 - RANDOM.nextDouble() * 0.02, w.z * 0.03);
        }
        // Dampf ueber Wasserflaechen
        if (tick % 2 == 0) {
            for (int i = 0; i < Math.round(3 * aussen * pf); i++) {
                double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 12, zz = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 12;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz));
                BlockPos wasser = BlockPos.containing(x, y - 1, zz);
                if (!level.getFluidState(wasser).is(FluidTags.WATER) || Math.abs(y - p.getY()) > 10) continue;
                level.addParticle(ModRegistry.DAMPF.get(), x, y + 0.05, zz, 0, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------------ Tumbleweeds

    static final class Tumbleweed {
        double x, y, z, ox, oy, oz;
        float roll, oRoll, alpha, oAlpha;
        final double tempo;
        final float groesse;
        boolean weg;

        Tumbleweed(double x, double y, double z) {
            this.x = ox = x;
            this.y = oy = y;
            this.z = oz = z;
            tempo = 0.12 + RANDOM.nextDouble() * 0.12;
            groesse = 0.7f + RANDOM.nextFloat() * 0.5f;
        }
    }

    private static void tumbleweeds(ClientLevel level, LocalPlayer p, float aussen, float rollYaw) {
        Vec3 r = richtung(rollYaw);
        int max = Math.round(6 * aussen * ClientState.particleFactor());
        if (TUMBLEWEEDS.size() < max && tick % 30 == 0) {
            // gegen die Rollrichtung versetzt erzeugen, damit sie am Spieler vorbeirollen
            double a = RANDOM.nextDouble() * Math.PI * 2, d = 40 + RANDOM.nextDouble() * 30;
            double x = p.getX() + Math.cos(a) * d - r.x * 20, zz = p.getZ() + Math.sin(a) * d - r.z * 20;
            double dist = Math.hypot(x - p.getX(), zz - p.getZ());
            if (dist > 32 && level.hasChunkAt(BlockPos.containing(x, p.getY(), zz))) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(zz));
                if (land(level, x, y, zz)) TUMBLEWEEDS.add(new Tumbleweed(x, y, zz));
            }
        }
        for (Iterator<Tumbleweed> it = TUMBLEWEEDS.iterator(); it.hasNext(); ) {
            Tumbleweed t = it.next();
            t.ox = t.x;
            t.oy = t.y;
            t.oz = t.z;
            t.oRoll = t.roll;
            t.oAlpha = t.alpha;
            double nx = t.x + r.x * t.tempo, nz = t.z + r.z * t.tempo;
            int boden = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(nx), Mth.floor(nz));
            double grund = t.y - Math.abs(Mth.sin((float) (t.roll * 0.5))) * 0.6;
            if (!land(level, nx, boden, nz) || Math.abs(boden - grund) > 2.5 || !level.hasChunkAt(BlockPos.containing(nx, boden, nz))) t.weg = true;
            t.x = nx;
            t.z = nz;
            t.roll += (float) (t.tempo / (0.5 * t.groesse));
            t.y = boden + Math.abs(Mth.sin((float) (t.roll * 0.5))) * 0.6;
            double dist = Math.hypot(t.x - p.getX(), t.z - p.getZ());
            if (dist < 24 || dist > 100) t.weg = true;
            t.alpha = t.weg ? t.alpha - 0.08f : Math.min(1f, t.alpha + 0.03f);
            if (t.weg && t.alpha <= 0f) it.remove();
        }
    }

    private static boolean land(ClientLevel level, double x, int y, double z) {
        BlockPos unten = BlockPos.containing(x, y - 1, z);
        return level.getFluidState(unten).isEmpty() && level.getFluidState(unten.above()).isEmpty() && !level.getBlockState(unten).is(BlockTags.LEAVES);
    }

    // ------------------------------------------------------------------ Fata Morgana

    static final class Spiegelung {
        final double x, y, z;
        final int art;
        final double abstand;
        final float breite;
        float alpha, oAlpha;
        int alter;
        final int dauer;
        boolean weg;

        Spiegelung(double x, double y, double z, int art, double abstand) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.art = art;
            this.abstand = abstand;
            breite = (float) (abstand * (art == RISS ? 0.12 : 0.18));
            dauer = 1200 + RANDOM.nextInt(1200);
        }
    }

    private static void spiegelungen(ClientLevel level, LocalPlayer p, float aussen) {
        if (SPIEGELUNGEN.size() < 3 && level.isDay() && tick % 100 == 0 && RANDOM.nextFloat() < 0.35f * aussen) {
            float hy = ClientState.hintYaw();
            boolean hinweis = !Float.isNaN(hy) && RANDOM.nextFloat() < ClientState.hint();
            float yaw = hinweis ? hy + (RANDOM.nextFloat() - 0.5f) * 10f : RANDOM.nextFloat() * 360f;
            int art = hinweis && ClientState.near() > 0.9f ? RISS : RANDOM.nextBoolean() ? SEE : OASE;
            double weit = Math.max(48, Math.min(180, RenderSystem.getShaderFogEnd() * 0.8));
            Vec3 d = richtung(yaw).scale(weit);
            SPIEGELUNGEN.add(new Spiegelung(p.getX() + d.x, p.getY() - 1, p.getZ() + d.z, art, weit));
        }
        for (Iterator<Spiegelung> it = SPIEGELUNGEN.iterator(); it.hasNext(); ) {
            Spiegelung s = it.next();
            s.oAlpha = s.alpha;
            s.alter++;
            double dist = Math.hypot(s.x - p.getX(), s.z - p.getZ());
            // beim Naeherkommen verschwinden; zu weit weg (Spieler laeuft davon) ebenso
            if (dist < s.abstand * 0.6 || dist > s.abstand * 1.6 || s.alter > s.dauer || !level.isDay()) s.weg = true;
            float ziel = 0.55f * Mth.clamp(aussen * 1.5f, 0f, 1f);
            s.alpha = s.weg ? s.alpha - 0.02f : s.alpha + (ziel - s.alpha) * 0.02f;
            if (s.weg && s.alpha <= 0f) it.remove();
        }
    }

    // ------------------------------------------------------------------ Zeichnen

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (TUMBLEWEEDS.isEmpty() && SPIEGELUNGEN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();

        RenderType tw = RenderType.entityTranslucent(TUMBLEWEED);
        VertexConsumer vc = buf.getBuffer(tw);
        for (Tumbleweed t : TUMBLEWEEDS) {
            double x = Mth.lerp(pt, t.ox, t.x), y = Mth.lerp(pt, t.oy, t.y), z = Mth.lerp(pt, t.oz, t.z);
            float a = Mth.lerp(pt, t.oAlpha, t.alpha);
            if (a <= 0.01f) continue;
            ps.pushPose();
            ps.translate(x - c.x, y + t.groesse * 0.5 - c.y, z - c.z);
            ps.mulPose(cam.rotation());
            ps.mulPose(com.mojang.math.Axis.ZP.rotation(Mth.lerp(pt, t.oRoll, t.roll)));
            int licht = LevelRenderer.getLightColor(mc.level, BlockPos.containing(x, y + 0.5, z));
            quad(ps, vc, t.groesse, t.groesse, 1f, 1f, 1f, a, licht, 0f);
            ps.popPose();
        }
        buf.endBatch(tw);

        for (int art = 0; art < SPIEGELUNG.length; art++) {
            RenderType rt = RenderType.entityTranslucent(SPIEGELUNG[art]);
            VertexConsumer v = null;
            for (Spiegelung s : SPIEGELUNGEN) {
                if (s.art != art) continue;
                float a = Mth.lerp(pt, s.oAlpha, s.alpha);
                if (a <= 0.01f) continue;
                if (v == null) v = buf.getBuffer(rt);
                ps.pushPose();
                ps.translate(s.x - c.x, s.y + s.breite * 0.15 - c.y, s.z - c.z);
                // nur um die senkrechte Achse zur Kamera drehen (steht am Horizont)
                ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-cam.getYRot() + 180f));
                float flimmern = Mth.sin((tick + pt) * 0.15f) * 0.04f * ClientState.screenEffectFactor();
                quad(ps, v, s.breite, s.breite * 0.3f, 1f, 1f, 1f, a, LightTexture.FULL_BRIGHT, flimmern);
                ps.popPose();
            }
            if (v != null) buf.endBatch(rt);
        }
    }

    /** Billboard-Quad, Mitte im Ursprung; {@code wabern} verschiebt die obere Kante seitlich (Flimmern). */
    private static void quad(PoseStack ps, VertexConsumer v, float b, float h, float r, float g, float bl, float a, int licht, float wabern) {
        Matrix4f m = ps.last().pose();
        float x = b / 2, y = h / 2, w = wabern * b;
        v.addVertex(m, -x, -y, 0).setColor(r, g, bl, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(licht).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(m, x, -y, 0).setColor(r, g, bl, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(licht).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(m, x + w, y, 0).setColor(r, g, bl, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(licht).setNormal(ps.last(), 0, 0, 1);
        v.addVertex(m, -x + w, y, 0).setColor(r, g, bl, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(licht).setNormal(ps.last(), 0, 0, 1);
    }

    // ------------------------------------------------------------------ Geraeusche

    private static void geraeusche(Minecraft mc, float aussen, boolean hitzewelle) {
        float laut = aussen * (hitzewelle ? 0.8f : 0.4f);
        if (wind == null || wind.isStopped()) {
            if (laut > 0.02f) {
                wind = new WarmerWind();
                mc.getSoundManager().play(wind);
            }
        }
        if (wind != null) wind.ziel = Mth.clamp(laut, 0f, 1f);
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (tick >= naechsteZikaden) {
            naechsteZikaden = tick + 200 + RANDOM.nextInt(400);
            if (mc.level.isDay() && aussen > 0.1f) {
                Vec3 d = richtung(RANDOM.nextFloat() * 360f).scale(16 + RANDOM.nextDouble() * 10);
                mc.level.playLocalSound(p.getX() + d.x, p.getY() + 2, p.getZ() + d.z, ModRegistry.SOUND_ZIKADEN.get(), SoundSource.AMBIENT, 0.5f * aussen, 1f, false);
            }
        }
        if (tick >= naechstesFeuer) {
            naechstesFeuer = tick + 300 + RANDOM.nextInt(500);
            if (aussen > 0.1f) {
                Vec3 d = richtung(RANDOM.nextFloat() * 360f).scale(10 + RANDOM.nextDouble() * 10);
                mc.level.playLocalSound(p.getX() + d.x, p.getY(), p.getZ() + d.z, ModRegistry.SOUND_FEUER.get(), SoundSource.AMBIENT, 0.4f * aussen, 0.9f + RANDOM.nextFloat() * 0.2f, false);
            }
        }
    }

    /** Heisser Wind als Endlosschleife aus der Windrichtung. */
    static final class WarmerWind extends AbstractTickableSoundInstance {
        float ziel;

        WarmerWind() {
            super(ModRegistry.SOUND_ASCHE_WIND.get(), SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01f;
            relative = false;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            volume += (ziel - volume) * 0.05f;
            pitch = 0.8f + 0.2f * welle;
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 von = richtung(windYaw).scale(-6);
            x = cam.x + von.x;
            y = cam.y + 1;
            z = cam.z + von.z;
            if (ziel <= 0f && volume < 0.01f) stop();
        }
    }

    // ------------------------------------------------------------------ Nebel und Farbe

    static float farbe(float ruhe, float hitze) {
        return Mth.lerp(welle, ruhe, hitze);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (!aktiv()) return;
        if (e.getCamera().getFluidInCamera() == FogType.WATER) {
            // Wasser wirkt trueber
            float k = 0.45f * ClientState.strength();
            e.setRed(Mth.lerp(k, e.getRed(), 0.42f));
            e.setGreen(Mth.lerp(k, e.getGreen(), 0.40f));
            e.setBlue(Mth.lerp(k, e.getBlue(), 0.22f));
            return;
        }
        Nebel.toenen(e, Math.min(1f, ClientState.outdoorStrength() * 1.2f) * (Shader.aktiv(tick) ? 0.4f : 1f),
                farbe(RUHE_R, WELLE_R), farbe(RUHE_G, WELLE_G), farbe(RUHE_B, WELLE_B));
    }

    /** Dunst: Sicht als Anteil der normalen (Ruhe 0,6, Hitzewelle 0,45). */
    static float sichtAnteil() {
        return Mth.lerp(Nebel.ruhe(ClientState.outdoorStrength()), 1f, Mth.lerp(welle, 0.6f, 0.45f));
    }

    /** Mit Fernsicht: 1000 Bloecke in der Ruhe, 600 in der Hitzewelle (Startwerte). */
    @Nullable
    static Nebel.Ziel nebel() {
        if (!aktiv()) return null;
        return new Nebel.Ziel(Nebel.ruhe(ClientState.outdoorStrength()), sichtAnteil(), Nebel.weite(welle, 1000f, 600f), 0.1f);
    }

    /** GUI-Ebene: orange bis roetlicher Farbfilter (im Shader-Modus staerker). */
    public static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        if (!aktiv() || Minecraft.getInstance().player == null) return;
        float a = (Shader.aktiv(tick) ? 0.20f : 0.10f) * ClientState.outdoorStrength() * (0.7f + 0.5f * welle);
        if (a <= 0.005f) return;
        int r = (int) (farbe(0.95f, 0.85f) * 255), gg = (int) (farbe(0.55f, 0.20f) * 255), b = (int) (farbe(0.15f, 0.08f) * 255);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | (r << 16) | (gg << 8) | b);
    }

    static String debug() {
        return String.format("Hitzewelle %.2f, Sicht %.2f, Tumbleweeds %d, Spiegelungen %d, Shader %s", welle, sichtAnteil(), TUMBLEWEEDS.size(), SPIEGELUNGEN.size(), Shader.aktiv(0) ? "ja" : "nein");
    }
}
