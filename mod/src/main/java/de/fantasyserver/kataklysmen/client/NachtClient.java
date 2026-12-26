package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Client-Visuals der Ewigen Nacht (Abschnitt 9 und 10). Die echte Tageszeit laeuft auf dem Server weiter, die Nacht
 * ist nur optisch. Alles haengt am Staerke-Regler ({@link #dunkel()}, in der Ruhe schon voll: Ruhe = tiefe Nacht).
 * <ul>
 * <li>Himmel ohne Sterne, Mond und Sonne: {@link NachtEffekte#renderSky} zeichnet bei voller Nacht nichts, die
 * Loeschfarbe ist die Nebelfarbe (fast schwarz, blaeulich-violett). Beim Ueberblenden liegt eine Kuppel ueber dem
 * Vanilla-Himmel, keine Wolken.</li>
 * <li>Licht: {@link NachtEffekte#adjustLightmapColors} rechnet das Himmelslicht mit der Mindest-Helligkeit
 * {@code nachtHelligkeit} neu, Blocklicht bleibt voll (Lichtquellen wirken deutlich). Finsternis (Sturmphase):
 * Blocklicht wirkt um {@code finsternisLicht} Stufen schwaecher, nur optisch.</li>
 * <li>Sicht: Nebel auf {@code nachtSicht}, mit Schlaflos je Stufe um {@code schlaflosSicht} kuerzer; Schatten am
 * Bildschirmrand wachsen mit Schlaflos. Origins mit Nachtsicht: beides mal Faktor {@code nachtsicht}.</li>
 * <li>Hinweis (Abschnitt 7): der einzige Lichtpunkt am Himmel, kalt und pulsierend, in Richtung Riss; die Schatten am
 * Bildschirmrand weichen dorthin zurueck.</li>
 * <li>Dunkle, bewegte Schatten am Boden (Partikel), leises Fluestern, ferne Rufe, gedaempfte Umgebungsgeraeusche.</li>
 * <li>Shader (Iris): Mond und Sterne zeichnet das Pack selbst, daher ein starker Dunkel-Filter ueber die GUI-Ebene
 * (Abschnitt 10, Fallback).</li>
 * </ul>
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class NachtClient {
    private static final RandomSource RANDOM = RandomSource.create();
    static final ResourceLocation LICHT = Kataklysmen.id("textures/misc/nacht_licht.png");

    /** Himmel und Nebel: fast schwarz, blaeulich-violett. */
    static final float NACHT_R = 0.025f, NACHT_G = 0.02f, NACHT_B = 0.055f;

    static int tick;
    private static float finsternis;
    private static int naechstesFluestern = 200, naechsterRuf = 400;

    private NachtClient() {}

    static boolean aktiv() {
        return ClientState.event() == EventType.EWIGE_NACHT && ClientState.strength() > 0.01f;
    }

    /** Dunkelheit 0-1: in der Ruhe schon voll (der Regler steht dort auf staerkeRuhe). */
    static float dunkel() {
        if (ClientState.event() != EventType.EWIGE_NACHT) return 0f;
        float ruhe = Math.max(0.01f, ServerWerte.staerkeRuhe());
        return Mth.clamp(ClientState.strength() / ruhe, 0f, 1f);
    }

    /** Finsternis 0-1 (Sturmphase, weich ueberblendet). */
    static float finsternis() {
        return finsternis;
    }

    /** Schlaflos-Stufe des eigenen Spielers (auch nach dem Event, bis sie abgebaut ist). */
    static float schlaflos() {
        return ClientState.debuff(DebuffType.SCHLAFLOS);
    }

    /** Hinweis-Zug 0-1 (wie bei den anderen Events): naeher = staerker. */
    static float zug() {
        if (Float.isNaN(ClientState.hintYaw())) return 0f;
        return Mth.clamp(ClientState.hint() * (0.5f + 0.5f * ClientState.near()), 0f, 1f);
    }

    static Vec3 richtung(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    /** Der eigene Himmel ersetzt den Vanilla-Himmel ganz (nur bei voller Nacht, mit Shader nur mit nachtHimmelMitShader). */
    static boolean himmelErsetzen() {
        return dunkel() >= 0.999f && (!Shader.aktiv(tick) || KataklysmenConfig.NACHT_HIMMEL_MIT_SHADER.get());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        finsternis += ((aktiv() && ClientState.storm() ? 1f : 0f) - finsternis) * 0.01f;
        if (finsternis < 0.001f) finsternis = 0f;
        if (!aktiv() || !(mc.level.effects() instanceof NachtEffekte)) return;
        float k = dunkel();
        schatten(mc.level, mc.player, k);
        geraeusche(mc, k);
    }

    /** Dunkle, bewegte Schatten am Boden, in der Finsternis mehr. */
    private static void schatten(ClientLevel level, LocalPlayer p, float k) {
        int n = Math.round((2f + 3f * finsternis) * k * ClientState.particleFactor());
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (RANDOM.nextDouble() * 2 - 1) * 14, z = p.getZ() + (RANDOM.nextDouble() * 2 - 1) * 14;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - p.getY()) > 10) continue;
            Vec3 v = richtung(RANDOM.nextFloat() * 360f).scale(0.015 + RANDOM.nextDouble() * 0.02);
            level.addParticle(ModRegistry.SCHATTEN.get(), x, y + 0.05, z, v.x, 0, v.z);
        }
    }

    // ------------------------------------------------------------------ Geraeusche

    private static void geraeusche(Minecraft mc, float k) {
        LocalPlayer p = mc.player;
        float st = schlaflos();
        // Leises Fluestern hinter dem Spieler, mit Schlaflos haeufiger
        if (tick >= naechstesFluestern) {
            naechstesFluestern = tick + Math.round((300 + RANDOM.nextInt(400)) / (1f + 0.5f * st));
            if (k > 0.2f) {
                Vec3 d = richtung(p.getYRot() + 180f + (RANDOM.nextFloat() - 0.5f) * 120f).scale(2 + RANDOM.nextDouble() * 4);
                mc.level.playLocalSound(p.getX() + d.x, p.getEyeY(), p.getZ() + d.z, ModRegistry.SOUND_FLUESTERN.get(), SoundSource.AMBIENT,
                        0.35f * k, 0.8f + RANDOM.nextFloat() * 0.3f, false);
            }
        }
        // Ferne Rufe: leise, tief, aus wechselnder Richtung
        if (tick >= naechsterRuf) {
            naechsterRuf = tick + 500 + RANDOM.nextInt(700);
            if (k > 0.2f) {
                Vec3 d = richtung(RANDOM.nextFloat() * 360f).scale(14 + RANDOM.nextDouble() * 8);
                mc.level.playLocalSound(p.getX() + d.x, p.getY() + 2, p.getZ() + d.z, ModRegistry.SOUND_RUFE.get(), SoundSource.AMBIENT,
                        1.2f * k, 0.6f + RANDOM.nextFloat() * 0.2f, false);
            }
        }
    }

    /** Gedaempfte Umgebung: fremde Umgebungsgeraeusche (Quelle AMBIENT, ohne Schleifen) leiser. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || !aktiv() || s instanceof TickableSoundInstance || s.isLooping() || s.getSource() != SoundSource.AMBIENT) return;
        if (s.getLocation().getNamespace().equals(Kataklysmen.MODID)) return;
        e.setSound(new Gedaempft(s, 1f - 0.5f * dunkel()));
    }

    /** Huelle um einen Sound mit kleinerer Lautstaerke, sonst unveraendert. */
    record Gedaempft(SoundInstance s, float faktor) implements SoundInstance {
        @Override public ResourceLocation getLocation() { return s.getLocation(); }
        @Override @Nullable public WeighedSoundEvents resolve(SoundManager m) { return s.resolve(m); }
        @Override public Sound getSound() { return s.getSound(); }
        @Override public SoundSource getSource() { return s.getSource(); }
        @Override public boolean isLooping() { return s.isLooping(); }
        @Override public boolean isRelative() { return s.isRelative(); }
        @Override public int getDelay() { return s.getDelay(); }
        @Override public float getVolume() { return s.getVolume() * faktor; }
        @Override public float getPitch() { return s.getPitch(); }
        @Override public double getX() { return s.getX(); }
        @Override public double getY() { return s.getY(); }
        @Override public double getZ() { return s.getZ(); }
        @Override public Attenuation getAttenuation() { return s.getAttenuation(); }
        @Override public boolean canStartSilent() { return s.canStartSilent(); }
        @Override public boolean canPlaySound() { return s.canPlaySound(); }
    }

    // ------------------------------------------------------------------ Himmel

    /** Nach dem Himmel: Kuppel beim Ueberblenden und der Lichtpunkt des Hinweises. */
    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        // In der Arena gilt ihr eigener Himmel, auch waehrend die Nacht kommt und geht
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || ArenaHimmel.aktiv()) return;
        Minecraft mc = Minecraft.getInstance();
        float k = dunkel();
        if (k <= 0.001f || mc.level == null || !(mc.level.effects() instanceof NachtEffekte) || Shader.aktiv(tick)) return;
        if (e.getCamera().getFluidInCamera() != FogType.NONE) return;
        PoseStack ps = new PoseStack();
        ps.mulPose(e.getModelViewMatrix());
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (k < 0.999f) kuppel(ps.last().pose(), k);
        float z = zug();
        if (z > 0.01f) {
            float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
            lichtpunkt(ps.last().pose(), ClientState.hintYaw(), z * k, (tick + pt) * 0.08f);
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }

    /** Wuerfel um die Kamera in der Nachtfarbe, Deckkraft = Dunkelheit (verdeckt Sonne, Mond und Sterne). */
    private static void kuppel(Matrix4f m, float a) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float s = 50f;
        float[][] ecken = {{-s, -s, -s}, {s, -s, -s}, {s, s, -s}, {-s, s, -s}, {-s, -s, s}, {s, -s, s}, {s, s, s}, {-s, s, s}};
        int[][] flaechen = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        for (int[] f : flaechen)
            for (int i : f) b.addVertex(m, ecken[i][0], ecken[i][1], ecken[i][2]).setColor(NACHT_R, NACHT_G, NACHT_B, a);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    /** Kalter, pulsierender Lichtpunkt am Himmel (additiv), etwas ueber dem Horizont. */
    private static void lichtpunkt(Matrix4f m, float yaw, float a, float t) {
        float puls = 0.6f + 0.4f * Mth.sin(t);
        Vec3 r = richtung(yaw);
        Vector3f vorn = new Vector3f((float) r.x, 0.3f, (float) r.z).normalize().mul(90f);
        Vector3f rechts = new Vector3f(vorn).cross(0, 1, 0).normalize();
        Vector3f oben = new Vector3f(rechts).cross(vorn).normalize();
        float g = 5f + 2f * puls;
        rechts.mul(g);
        oben.mul(g);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, LICHT);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float al = Mth.clamp(a * puls, 0f, 1f);
        ecke(b, m, vorn, rechts, oben, -1, -1, 0, 1, al);
        ecke(b, m, vorn, rechts, oben, 1, -1, 1, 1, al);
        ecke(b, m, vorn, rechts, oben, 1, 1, 1, 0, al);
        ecke(b, m, vorn, rechts, oben, -1, 1, 0, 0, al);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static void ecke(BufferBuilder b, Matrix4f m, Vector3f v, Vector3f r, Vector3f o, int sr, int so, float u, float w, float a) {
        b.addVertex(m, v.x + r.x * sr + o.x * so, v.y + r.y * sr + o.y * so, v.z + r.z * sr + o.z * so).setUv(u, w).setColor(0.75f, 0.85f, 1f, a);
    }

    // ------------------------------------------------------------------ Nebel

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        Minecraft mc = Minecraft.getInstance();
        float k = dunkel();
        if (k <= 0.001f || mc.level == null || !(mc.level.effects() instanceof NachtEffekte)) return;
        if (e.getCamera().getFluidInCamera() != FogType.NONE) {
            float f = 1f - 0.75f * k;
            e.setRed(e.getRed() * f);
            e.setGreen(e.getGreen() * f);
            e.setBlue(e.getBlue() * f);
            return;
        }
        // Nicht ueber Nebel.toenen: Die Farbe ist schon die der Nacht
        e.setRed(Mth.lerp(k, e.getRed(), NACHT_R));
        e.setGreen(Mth.lerp(k, e.getGreen(), NACHT_G));
        e.setBlue(Mth.lerp(k, e.getBlue(), NACHT_B));
    }

    private static boolean oberwelt() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.effects() instanceof NachtEffekte;
    }

    /** Sicht als Anteil der normalen: Nacht und Finsternis. */
    static float sichtAnteil() {
        return Mth.lerp(dunkel(), 1f, ServerWerte.nachtSicht()) * (1f - 0.2f * finsternis);
    }

    /** Mit Fernsicht: 700 Bloecke, in der Finsternis 400 (Startwerte). */
    @Nullable
    static Nebel.Ziel nebel() {
        if (!aktiv() || !oberwelt()) return null;
        return new Nebel.Ziel(dunkel(), sichtAnteil(), Nebel.weite(finsternis, 700f, 400f), 0.15f);
    }

    /** Schlaflos: je Stufe {@code schlaflosSicht} weniger Sicht, Nachtsicht-Origins mildern den Verlust. */
    @Nullable
    static Nebel.Ziel schlaflosNebel() {
        float stufe = schlaflos();
        if (stufe <= 0f || !oberwelt()) return null;
        float jeStufe = ServerWerte.schlaflosSicht() * ClientState.nachtsicht();
        int voll = Math.max(1, ClientState.maxStage());
        return new Nebel.Ziel(Math.min(1f, stufe / voll), Math.max(0.1f, 1f - jeStufe * stufe), Nebel.normaleSicht() * Math.max(0.1f, 1f - jeStufe * voll), 0.3f);
    }

    // ------------------------------------------------------------------ Bildschirm

    /** Schatten am Bildschirmrand 0-1: wachsen mit Schlaflos, Nachtsicht-Origins mildern sie. */
    static float rand() {
        return Mth.clamp(0.25f * dunkel() + 0.15f * schlaflos(), 0f, 0.85f) * ClientState.nachtsicht();
    }

    /** GUI-Ebene: Shader-Fallback (starker Dunkel-Filter) und die Schatten am Rand, die zum Hinweis zurueckweichen. */
    public static void renderOverlay(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(mc.level.effects() instanceof NachtEffekte)) return;
        int w = g.guiWidth(), h = g.guiHeight();
        float k = dunkel();
        if (k > 0.001f && Shader.aktiv(tick)) {
            float a = (0.55f + 0.15f * finsternis) * k * Mth.lerp(ClientState.nachtsicht(), 0.6f, 1f);
            g.fill(0, 0, w, h, argb(a, 0x0A0814));
        }
        float rand = rand();
        if (rand < 0.01f) return;
        float atmen = 1f + 0.05f * Mth.sin(tick * 0.04f);
        float l = rand, r = rand, o = rand, u = rand;
        float z = zug() * dunkel();
        if (z > 0f) {
            float rel = Mth.wrapDegrees(ClientState.hintYaw() - mc.player.getYRot()) * Mth.DEG_TO_RAD;
            float seite = Mth.sin(rel), vorn = Mth.cos(rel);
            r *= 1f - 0.7f * z * Math.max(0f, seite);
            l *= 1f - 0.7f * z * Math.max(0f, -seite);
            o *= 1f - 0.4f * z * Math.max(0f, vorn);
            u *= 1f - 0.4f * z * Math.max(0f, vorn);
        }
        int bx = Math.round(w * 0.28f * atmen), by = Math.round(h * 0.28f * atmen);
        quer(g, 0, 0, bx, h, argb(l, 0x05030A), 0);
        quer(g, w - bx, 0, w, h, 0, argb(r, 0x05030A));
        g.fillGradient(0, 0, w, by, argb(o, 0x05030A), 0);
        g.fillGradient(0, h - by, w, h, 0, argb(u, 0x05030A));
        g.flush();
    }

    private static int argb(float a, int rgb) {
        return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24) | rgb;
    }

    /** Waagerechter Verlauf (fillGradient kann nur senkrecht). */
    private static void quer(GuiGraphics g, int x1, int y1, int x2, int y2, int links, int rechts) {
        VertexConsumer v = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        v.addVertex(m, x1, y1, 0).setColor(links);
        v.addVertex(m, x1, y2, 0).setColor(links);
        v.addVertex(m, x2, y2, 0).setColor(rechts);
        v.addVertex(m, x2, y1, 0).setColor(rechts);
    }

    static String debug() {
        return String.format("Dunkel %.2f, Finsternis %.2f, Sicht %.2f, Rand %.2f, Schlaflos %.2f, Nachtsicht %.2f, Himmel %s, Shader %s",
                dunkel(), finsternis, sichtAnteil(), rand(), schlaflos(), ClientState.nachtsicht(), himmelErsetzen() ? "eigen" : "Vanilla", Shader.aktiv(0) ? "ja" : "nein");
    }
}
