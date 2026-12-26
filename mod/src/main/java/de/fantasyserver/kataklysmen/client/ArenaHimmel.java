package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Himmel, Licht und Nebel in der Arena (Abschnitt 17): Die Arena-Dimension kennt nur Mitternacht, deshalb bekommt jeder
 * Boss hier seine eigene Stimmung. Alles nur Optik auf dem Client, Tageszeit und Licht des Servers bleiben unberuehrt.
 * Was sich am Himmel bewegt, zeichnet {@link Himmelsbilder}. Nach dem Sieg klart der Himmel in zwanzig Sekunden auf: Das Event
 * selbst klingt viel langsamer ab, dann waeren alle schon wieder zu Hause.
 * <p>
 * Mit Shader bleibt alles beim Alten, denn der rechnet Himmel und Licht selbst.
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
final class ArenaHimmel {
    /** Sonne oder Mond: Vanilla-Bild, Farbe, halbe Groesse, Richtung (0 = hinter dem Boss, vom Eingang gesehen) und Hoehe in Grad. */
    private record Gestirn(ResourceLocation bild, float uv, int farbe, float groesse, float seite, float hoehe) {}

    /**
     * @param zenit    Himmel oben, {@code mitte} auf halber Hoehe, {@code horizont} auf Augenhoehe (auch der Nebel), {@code tiefe} darunter
     * @param licht    Farbe des Himmelslichts, {@code hell} seine Staerke (0-1)
     * @param grund    so hell bleibt es ohne jedes Licht (0-1)
     * @param sicht    hier hat der Nebel alles verdeckt (Bloecke), {@code beginn} = wo er anfaengt, als Anteil davon
     */
    private record Stimmung(int zenit, int mitte, int horizont, int tiefe, int licht, float hell, float grund, float sicht, float beginn, int sterne, @Nullable Gestirn gestirn) {}

    private static final ResourceLocation SONNE = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
    private static final ResourceLocation MOND = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");

    /** Startwerte. */
    private static final Map<EventType, Stimmung> STIMMUNGEN = new EnumMap<>(Map.of(
            EventType.EWIGER_WINTER, new Stimmung(0x0A1738, 0x26508C, 0xBCDDEB, 0x86AABF, 0xCFE4FF, 0.80f, 0.06f, 150f, 0.32f, 260,
                    new Gestirn(MOND, 0.25f, 0xDDEEFF, 13f, 27f, 36f)),
            EventType.ASCHESOMMER, new Stimmung(0x1A0A0B, 0x5C1F14, 0xD4642B, 0x3A0F08, 0xFFB892, 0.58f, 0.07f, 150f, 0.28f, 0,
                    new Gestirn(SONNE, 1f, 0xFF5A2A, 20f, -34f, 24f)),
            EventType.STURMFRONT, new Stimmung(0x35525F, 0x5F8489, 0xC4C69F, 0x6E7F7C, 0xE6EEE4, 0.80f, 0.08f, 175f, 0.36f, 0, null),
            EventType.WUCHERUNG, new Stimmung(0x4A97DA, 0xA6D3EC, 0xF1ECB9, 0x8CA45E, 0xFFF6DC, 0.95f, 0.08f, 165f, 0.32f, 0,
                    new Gestirn(SONNE, 1f, 0xFFF0B8, 24f, 18f, 52f)),
            EventType.EWIGE_NACHT, new Stimmung(0x0B0718, 0x20153F, 0x4A3478, 0x0C0718, 0xCDBEF2, 0.58f, 0.07f, 185f, 0.40f, 0, null)));

    /** Nach dem Sieg: heller Morgen. */
    private static final Stimmung KLAR = new Stimmung(0x6FA9E6, 0xB4D6F2, 0xF6E3C2, 0xA9B4B8, 0xFFF6E6, 0.95f, 0.08f, 160f, 0.4f, 0, null);

    /** Hoehen der Farbstufen in Grad, von unten nach oben. */
    private static final float[] STUFEN = {-90f, -40f, -4f, 3f, 14f, 30f, 55f, 90f};
    private static final int TEILE = 24;

    @Nullable private static EventType letztes;
    private static int tick;
    /** Uhr des Himmels, steht in der Pause. */
    private static int zeit;

    private ArenaHimmel() {}

    // ------------------------------------------------------------------ Zustand

    /** Die Stimmung der Arena, in der der Spieler steht, sonst null (auch mit Shader). */
    @Nullable
    private static Stimmung stimmung() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Arena.DIMENSION || Shader.aktiv(tick)) return null;
        if (ClientState.event() != null) letztes = ClientState.event();
        return letztes == null ? null : STIMMUNGEN.get(letztes);
    }

    static boolean aktiv() {
        return stimmung() != null;
    }

    /** Id des Bosses, in dessen Arena man steht. */
    @Nullable
    static String letzterBoss() {
        EventType e = ClientState.event() != null ? ClientState.event() : letztes;
        return e == null ? null : e.boss;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        tick++;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isPaused()) zeit++;
        if (mc.level == null || mc.level.dimension() != Arena.DIMENSION) {
            letztes = null;
            seitSieg = 0;
        } else if (!mc.isPaused()) seitSieg = ClientState.event() == null || ClientState.phase() == Phase.FADING ? seitSieg + 1 : 0;
    }

    /** Ticks seit dem Sieg, und so lange nach ihm beginnt und dauert das Aufklaren. */
    private static int seitSieg;
    private static final int KLAR_AB = 80, KLAR_DAUER = 400;

    /** 0 bis zum Sieg, dann langsam bis 1. */
    private static float klar() {
        float k = Mth.clamp((seitSieg - KLAR_AB) / (float) KLAR_DAUER, 0f, 1f);
        return Math.max(k * k * (3 - 2 * k), 1f - Nebel.ruhe(ClientState.strength()));
    }

    private static Vector3f farbe(int alt, int neu, float k) {
        return new Vector3f(Mth.lerp(k, alt >> 16 & 255, neu >> 16 & 255) / 255f, Mth.lerp(k, alt >> 8 & 255, neu >> 8 & 255) / 255f, Mth.lerp(k, alt & 255, neu & 255) / 255f);
    }

    // ------------------------------------------------------------------ Nebel und Licht

    /** Dunst, damit die Kulisse nach hinten verblasst. Der Kampfplatz selbst bleibt klar. */
    @Nullable
    static Nebel.Ziel nebel() {
        Stimmung s = stimmung();
        if (s == null) return null;
        float weit = Mth.lerp(klar(), s.sicht, KLAR.sicht);
        return new Nebel.Ziel(1f, Math.min(1f, weit / Nebel.normaleSicht()), weit, s.beginn);
    }

    /** Nach allen anderen: In der Arena gilt ihre eigene Farbe. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        Stimmung s = stimmung();
        if (s == null || e.getCamera().getFluidInCamera() != FogType.NONE || Nebel.geblendet(e.getCamera())) return;
        Vector3f f = farbe(s.horizont, KLAR.horizont, klar());
        e.setRed(f.x);
        e.setGreen(f.y);
        e.setBlue(f.z);
    }

    /** Lichtfarbe fuer Blocklicht {@code block} und Himmelslicht {@code himmel} (0-15). @return false = nicht zustaendig */
    static boolean licht(ClientLevel level, float flackern, int block, int himmel, Vector3f farbe) {
        Stimmung s = stimmung();
        if (s == null) return false;
        DimensionType dt = level.dimensionType();
        float k = klar(), hell = level.getSkyFlashTime() > 0 ? 1f : Mth.lerp(k, s.hell, KLAR.hell), hs = LightTexture.getBrightness(dt, himmel) * hell;
        float f = LightTexture.getBrightness(dt, block) * flackern;
        Vector3f h = farbe(s.licht, KLAR.licht, k);
        // Blocklicht wie Vanilla: warm, zur Quelle hin weiss
        farbe.set(f, f * ((f * 0.6f + 0.4f) * 0.6f + 0.4f), f * (f * f * 0.6f + 0.4f));
        farbe.add(h.x * (hs + s.grund), h.y * (hs + s.grund), h.z * (hs + s.grund));
        farbe.set(Math.min(1f, farbe.x), Math.min(1f, farbe.y), Math.min(1f, farbe.z));
        return true;
    }

    // ------------------------------------------------------------------ Himmel

    /** Zeichnet den Himmel der Arena. @return false = nicht zustaendig */
    static boolean zeichnen(Matrix4f sicht, Camera kamera, Runnable nebel) {
        Stimmung s = stimmung();
        if (s == null) return false;
        nebel.run();
        if (kamera.getFluidInCamera() != FogType.NONE || Nebel.geblendet(kamera)) return true;
        float k = klar();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        kuppel(sicht, s, k);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        if (s.sterne > 0 && k < 0.99f) sterne(sicht, s.sterne, 1f - k);
        if (s.gestirn != null) gestirn(sicht, s.gestirn, 1f - 0.4f * k);
        Himmelsbilder.zeichnen(sicht, letztes, kamera.getPosition(), zeit + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), k);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        return true;
    }

    /** Kugel um die Kamera mit einem Farbverlauf von unten nach oben. */
    private static void kuppel(Matrix4f m, Stimmung s, float k) {
        Vector3f zenit = farbe(s.zenit, KLAR.zenit, k), mitte = farbe(s.mitte, KLAR.mitte, k), horizont = farbe(s.horizont, KLAR.horizont, k), tiefe = farbe(s.tiefe, KLAR.tiefe, k);
        Vector3f[] farben = {tiefe, tiefe, horizont, horizont, new Vector3f(horizont).lerp(mitte, 0.55f), mitte, new Vector3f(mitte).lerp(zenit, 0.6f), zenit};
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i + 1 < STUFEN.length; i++)
            for (int j = 0; j < TEILE; j++) {
                float a = j * 360f / TEILE, z = (j + 1) * 360f / TEILE;
                punkt(b, m, a, STUFEN[i], farben[i]);
                punkt(b, m, z, STUFEN[i], farben[i]);
                punkt(b, m, z, STUFEN[i + 1], farben[i + 1]);
                punkt(b, m, a, STUFEN[i + 1], farben[i + 1]);
            }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static void punkt(BufferBuilder b, Matrix4f m, float seite, float hoehe, Vector3f f) {
        Vector3f v = richtung(seite, hoehe).mul(90f);
        b.addVertex(m, v.x, v.y, v.z).setColor(f.x, f.y, f.z, 1f);
    }

    /** Richtung am Himmel: {@code seite} 0 = hinter dem Boss, vom Eingang gesehen (Sueden), positiv nach rechts. */
    static Vector3f richtung(float seite, float hoehe) {
        float a = seite * Mth.DEG_TO_RAD, h = hoehe * Mth.DEG_TO_RAD;
        return new Vector3f(-Mth.sin(a) * Mth.cos(h), Mth.sin(h), Mth.cos(a) * Mth.cos(h));
    }

    private static void sterne(Matrix4f m, int zahl, float a) {
        Random r = new Random(10842L);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < zahl; i++) {
            float hoehe = 22f + r.nextFloat() * 66f, seite = r.nextFloat() * 360f, g = 0.12f + r.nextFloat() * 0.2f;
            float al = a * Mth.clamp((hoehe - 20f) / 25f, 0f, 1f) * (0.45f + 0.55f * r.nextFloat());
            Vector3f v = richtung(seite, hoehe).mul(88f), rechts = new Vector3f(v).cross(0, 1, 0).normalize().mul(g), oben = new Vector3f(rechts).cross(v).normalize().mul(g);
            for (int[] e : ECKEN) b.addVertex(m, v.x + rechts.x * e[0] + oben.x * e[1], v.y + rechts.y * e[0] + oben.y * e[1], v.z + rechts.z * e[0] + oben.z * e[1]).setColor(1f, 1f, 1f, al);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static final int[][] ECKEN = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private static void gestirn(Matrix4f m, Gestirn g, float a) {
        Vector3f v = richtung(g.seite, g.hoehe).mul(86f), rechts = new Vector3f(v).cross(0, 1, 0).normalize().mul(g.groesse), oben = new Vector3f(rechts).cross(v).normalize().mul(g.groesse);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, g.bild);
        RenderSystem.setShaderColor((g.farbe >> 16 & 255) / 255f, (g.farbe >> 8 & 255) / 255f, (g.farbe & 255) / 255f, a);
        // Der Vollmond ist das erste von acht Bildern (4 x 2), die Sonne ein ganzes
        float u = g.uv, w = g.uv < 1f ? 0.5f : 1f;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int[] e : ECKEN)
            b.addVertex(m, v.x + rechts.x * e[0] + oben.x * e[1], v.y + rechts.y * e[0] + oben.y * e[1], v.z + rechts.z * e[0] + oben.z * e[1]).setUv(e[0] < 0 ? 0f : u, e[1] < 0 ? w : 0f);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }
}
