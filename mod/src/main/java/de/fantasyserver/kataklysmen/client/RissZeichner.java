package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.RissEntity;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Zeichnet den Riss. Die Oeffnung wird im Raster der Blocktexturen gerechnet (16 Pixel je Block): {@link #tiefe} sagt fuer jeden
 * Pixel, wie weit er im Inneren liegt, daraus entstehen Innenwelt, gluehender Rand und Schein. Jeder Kataklysmus hat eine eigene
 * Form und eigene Teile darum herum. Durch die Oeffnung sieht man drei Ebenen (gen/riss.py), die sich beim Vorbeigehen
 * gegeneinander verschieben, der Riss wirkt dadurch tief.
 */
public class RissZeichner extends EntityRenderer<RissEntity> {
    private static final int B = 120, H = 154, MITTE = 71;
    /** Vergroesserung der Formen. Die Pixel bleiben so gross wie die der Bloecke, der Riss bekommt nur mehr davon. */
    private static final float GROSS = 1.6f;
    private static final float P = 1 / 16f;
    /** Je Kataklysmus: Rand hell, Rand, Schein innen, Schein aussen. */
    private static final int[][] FARBEN = {
            {0xFFFFFF, 0x9CEEF7, 0x2FB3CF, 0x11687A}, {0xFFF3B0, 0xFFA63A, 0xD9541A, 0x6A1C0C}, {0xFFFFFF, 0x93D8FF, 0x2F7BF0, 0x152AB8},
            {0xFFF6C0, 0xB4D65A, 0x6C9A2E, 0x2C5A20}, {0xF1D8FF, 0xA567E0, 0x5B2F96, 0x2B1A52}};
    private static final ResourceLocation WEISS = Kataklysmen.id("textures/entity/riss/weiss.png");
    private static final ResourceLocation[][] EBENEN = new ResourceLocation[EventType.values().length][3];

    static {
        for (EventType t : EventType.values()) for (int i = 0; i < 3; i++) EBENEN[t.ordinal()][i] = Kataklysmen.id("textures/entity/riss/" + t.id() + "_" + i + ".png");
    }

    /** Art je Pixel: 0 nichts, 1 Schein aussen, 2 Schein innen, 3 Rand, 4 Rand hell, 5 Innenwelt. */
    private final byte[] raster = new byte[B * H];
    /** Das Raster aendert sich nur alle zwei Ticks: So lange gilt es weiter. */
    private int rasterVon = -1;
    private float rasterStufe = -1;

    public RissZeichner(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public boolean shouldRender(RissEntity e, Frustum f, double x, double y, double z) {
        return e.shouldRender(x, y, z) && f.isVisible(e.getBoundingBox().inflate(4));
    }

    @Override
    public ResourceLocation getTextureLocation(RissEntity e) {
        return WEISS;
    }

    // ------------------------------------------------------------------ Form

    private static float rausch(float x, int saat) {
        int i = Mth.floor(x);
        float t = x - i;
        t = t * t * (3 - 2 * t);
        return Mth.lerp(t, streu(i, saat), streu(i + 1, saat)) * 2 - 1;
    }

    private static float streu(int i, int saat) {
        int n = i * 374761393 + saat * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xffff) / 65535f;
    }

    /** Richtungen der sechs Zacken des Winterrisses, einmal gerechnet: {@link #tiefe} laeuft fuer jeden Pixel. */
    private static final float[][] ZACKEN = new float[6][];

    static {
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 2 + i * Math.PI / 3 + (i % 3 == 0 ? 0 : 0.12 * (i % 2 == 0 ? 1 : -1));
            ZACKEN[i] = new float[]{(float) Math.cos(a), (float) Math.sin(a)};
        }
    }

    /** Abstand zum Rand in Pixeln, innen groesser 0. x nach rechts, y nach oben, 0 = Mitte der Oeffnung, t in Ticks. */
    private static float tiefe(EventType e, float x, float y, float t) {
        return switch (e) {
            // Bruch wie eine Schneeflocke: sechs spitze Zacken, die obere und die untere lang
            case EWIGER_WINTER -> {
                float d = 6.5f - Mth.sqrt(x * x + y * y);
                for (int i = 0; i < 6; i++) {
                    float ux = ZACKEN[i][0], uy = ZACKEN[i][1], lang = i % 3 == 0 ? 39 : 21 + i * 1.7f;
                    float s = x * ux + y * uy, q = Math.abs(x * uy - y * ux), breit = i % 3 == 0 ? 12.5f : 9.5f;
                    if (s > 0) d = Math.max(d, breit * (1 - s / lang) - q);
                    // kleine Nebenzacken
                    float s2 = s - lang * 0.42f;
                    if (s2 > 0) d = Math.max(d, 7f * (1 - s2 / (lang * 0.4f)) - Math.abs(q - s2 * 0.9f) - 2.2f);
                }
                yield d;
            }
            // Aufgeplatzte Naht: senkrecht, scharfkantig, zittert nur wenig
            case ASCHESOMMER -> riss(x, y, 39, 13, 4, 7, 31) + 0.5f * Mth.sin(y * 0.8f - t * 0.25f);
            // Auge: Scheibe mit Zaehnen, die im Kreis laufen
            case STURMFRONT -> {
                float r = Mth.sqrt(x * x + y * y);
                double a = Math.atan2(y, x) * 5 / (Math.PI * 2) + t * 0.028 + r * 0.018;
                float zahn = (float) (a - Math.floor(a));
                yield 24 + zahn * zahn * 9 - r;
            }
            // Tor: Spitzbogen mit Laubrand, unten am breitesten
            case WUCHERUNG -> {
                float k = (y + 38) / 72;
                if (k < 0 || k > 1) yield -9;
                float breit = 19f * Mth.sqrt(1 - k * k * k) * (0.86f + 0.14f * Mth.sin(k * 3)) + Mth.sin(y * 0.55f + (x > 0 ? 0 : 2)) * 1.7f + Mth.sin(t * 0.06f + y * 0.13f) * 0.8f;
                yield Math.min(breit - Math.abs(x), (y + 38) * 1.5f);
            }
            // Klaffender Bruch im Himmel, in der Mitte weit offen, atmet langsam
            case EWIGE_NACHT -> riss(x, y, 42, 17, 7, 9, 47) + 0.9f * Mth.sin(t * 0.07f);
        };
    }

    /**
     * Zerrissener Spalt mit geraden, scharfen Kanten: lang und breit sind die halben Masse, zahn die Laenge der Zacken, schritt
     * ihr Abstand. Die Zacken sitzen links und rechts verschieden, die Mitte knickt hin und her.
     */
    private static float riss(float x, float y, float lang, float breit, float zahn, float schritt, int saat) {
        float k = Math.abs(y) / lang;
        if (k >= 1) return -9;
        float mitte = (knick(y / 15, saat) - 0.5f) * 11 * (1 - k * 0.5f);
        boolean rechts = x > mitte;
        float q = y / schritt + (rechts ? 0.45f : 0);
        int n = Mth.floor(q);
        // Jeder Zahn steigt flach an und bricht steil ab
        float s = q - n, spitze = s < 0.72f ? s / 0.72f : (1 - s) / 0.28f, gross = 0.35f + 0.65f * streu(n, saat + (rechts ? 1 : 2));
        return 0.85f * (breit * (1 - k * Mth.sqrt(k)) + zahn * gross * spitze * (1 - k) - Math.abs(x - mitte));
    }

    /** Gerade Stuecke zwischen gewuerfelten Punkten, 0 bis 1. */
    private static float knick(float x, int saat) {
        int i = Mth.floor(x);
        return Mth.lerp(x - i, streu(i, saat), streu(i + 1, saat));
    }

    /** Wo der Rand in dieser Hoehe liegt, in Pixeln; seite 1 = rechts, -1 = links. */
    private static float kante(EventType e, float y, int seite, float t) {
        float x = seite * 34;
        while (x * seite > -20 && tiefe(e, x, y, t) < 0) x -= seite;
        return x;
    }

    /** Wie weit der Schein an dieser Stelle reicht, in Pixeln. */
    private static float schein(EventType e, float x, float y, float t) {
        return switch (e) {
            case EWIGER_WINTER -> 3f;
            case ASCHESOMMER -> 3.5f + 1.5f * rausch(y * 0.2f - t * 0.12f, 11);
            case STURMFRONT -> 3.5f;
            case WUCHERUNG -> 3.5f + Mth.sin(t * 0.08f);
            case EWIGE_NACHT -> 4.5f + 1.5f * rausch(y * 0.12f + t * 0.03f, 14);
        };
    }

    private void rastern(EventType e, float t, float offen) {
        for (int j = 0; j < H; j++)
            for (int i = 0; i < B; i++) {
                float x = (i - B / 2 + 0.5f) / offen, y = (j - MITTE + 0.5f) / offen;
                float d = tiefe(e, x, y, t) * offen;
                byte art;
                if (d > 3.2f) art = 5;
                else if (d > 1.7f) art = 3;
                else if (d > 0) art = 4;
                else {
                    float s = schein(e, x, y, t) * offen;
                    art = (byte) (-d < s * 0.5f ? 2 : -d < s ? 1 : 0);
                }
                raster[j * B + i] = art;
            }
        if (e == EventType.EWIGER_WINTER || e == EventType.ASCHESOMMER || e == EventType.EWIGE_NACHT) spruenge(e, t, offen);
    }

    /** Feine Spruenge laufen vom Rand in die Luft, als waere sie Glas. Sie wachsen und schrumpfen langsam. */
    private void spruenge(EventType e, float t, float offen) {
        int saat = 60 + e.ordinal();
        for (int n = 0; n < 8; n++) {
            float a = (n + 0.2f + 0.6f * streu(n, saat)) * Mth.TWO_PI / 8, x = 0, y = 0;
            while (Math.abs(x) < 36 && Math.abs(y) < 46 && tiefe(e, x, y, t) > 0) {
                x += Mth.cos(a);
                y += Mth.sin(a);
            }
            int lang = (int) ((9 + 9 * streu(n, saat + 1)) * (0.8f + 0.2f * Mth.sin(t * 0.045f + n * 2)));
            float w = a;
            for (int i = 0; i < lang * 2; i++) {
                if (i % 8 == 0) w = a + (streu(n * 16 + i / 2, saat + 2) - 0.5f) * 2.1f;
                x += Mth.cos(w) / 2;
                y += Mth.sin(w) / 2;
                sprung(x * offen, y * offen, i < lang);
                // eine Abzweigung
                if (i == lang) for (int k = 1; k < 12; k++) sprung((x + Mth.cos(w + 1) * k / 2) * offen, (y + Mth.sin(w + 1) * k / 2) * offen, false);
            }
        }
    }

    private void sprung(float x, float y, boolean hell) {
        int i = Mth.floor(x) + B / 2, j = Mth.floor(y) + MITTE;
        if (i < 1 || j < 1 || i >= B - 1 || j >= H - 1) return;
        int p = j * B + i;
        if (raster[p] < 3) raster[p] = (byte) (hell ? 4 : 3);
        for (int q : new int[]{p - 1, p + 1, p - B, p + B}) if (raster[q] == 0) raster[q] = 1;
    }

    /** Springt auf, schwingt ueber und kommt zur Ruhe. */
    private static float offen(float t) {
        float k = Mth.clamp(t / 34, 0, 1);
        return k >= 1 ? 1 : Math.max(0.03f, 1 - (float) (Math.exp(-5 * k) * Math.cos(11 * k) * (1 - k)));
    }

    // ------------------------------------------------------------------ Zeichnen

    @Override
    public void render(RissEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int licht) {
        Vec3 kamera = entityRenderDispatcher.camera.getPosition();
        float zeit = e.tickCount + pt, offen = offen(zeit) * GROSS;
        double kx = kamera.x - e.getX(), kz = kamera.z - e.getZ();
        float soll = (float) Math.toDegrees(Math.atan2(kx, kz));
        if (!e.gedreht) {
            e.gedreht = true;
            e.dreh = soll;
        }
        // hoechstens 45 Grad je Sekunde, dazwischen weich
        float jetzt = zeit, vorher = e.drehAlt == 0 ? zeit : e.drehAlt;
        e.drehAlt = jetzt;
        e.dreh = Mth.approachDegrees(e.dreh, soll, Mth.clamp(jetzt - vorher, 0, 5) * Mth.clamp(Math.abs(Mth.wrapDegrees(soll - e.dreh)) * 0.08f, 0.05f, 2.25f));
        EventType t = e.event();
        // Die Oeffnung laeuft wie eine Pixelanimation in Schritten von zwei Ticks
        float stufe = Mth.floor(zeit / 2) * 2;
        if (rasterVon != e.getId() || rasterStufe != stufe) {
            rastern(t, stufe, offen(stufe) * GROSS);
            rasterVon = e.getId();
            rasterStufe = stufe;
        }
        teile(e, t, zeit, offen, ps, buf, licht);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.dreh));
        ps.translate(0, MITTE * P + 0.08f + Mth.sin(zeit * 0.05f) * (t == EventType.WUCHERUNG ? 0 : 0.04f), 0);
        float schraeg = (float) Math.toRadians(Mth.wrapDegrees(soll - e.dreh)), hoch = (float) Math.atan2(kamera.y - e.getY() - MITTE * P, Math.sqrt(kx * kx + kz * kz));
        // Auch wer genau davor steht, sieht die Ebenen wandern: Die Blickrichtung um den Riss zaehlt mit
        float seit = (float) Math.toRadians(soll) + schraeg;
        innen(t, zeit, seit, hoch, ps, buf);
        rand(t, zeit, ps, buf);
        ps.popPose();
        super.render(e, yaw, pt, ps, buf, licht);
    }

    private interface Lauf {
        void quad(int art, int x0, int x1, int y);
    }

    /** Fasst gleiche Pixel einer Zeile zusammen. */
    private void laeufe(Lauf f) {
        for (int j = 0; j < H; j++) {
            int ab = 0;
            for (int i = 1; i <= B; i++) {
                if (i < B && raster[j * B + i] == raster[j * B + ab]) continue;
                f.quad(raster[j * B + ab], ab, i, j);
                ab = i;
            }
        }
    }

    private void innen(EventType t, float zeit, float seit, float hoch, PoseStack ps, MultiBufferSource buf) {
        for (int n = 0; n < 3; n++) {
            float tief = 26 - n * 11, u, v, kreis = 0;
            u = Mth.sin(seit) * tief;
            v = Mth.sin(hoch) * tief;
            switch (t) {
                case EWIGER_WINTER -> {
                    u += n == 0 ? zeit * 0.03f : zeit * (n * 0.55f);
                    v += n == 0 ? 0 : -zeit * n * 0.28f;
                }
                case ASCHESOMMER -> v += n == 0 ? 0 : zeit * (n == 1 ? 0.22f : 0.55f);
                case STURMFRONT -> {
                    kreis = -zeit * (n == 0 ? 0.022f : 0.034f);
                    u *= 0.4f;
                    v *= 0.4f;
                    // Blitze nur kurz, immer andere
                    if (n == 2) {
                        int takt = (int) (zeit / 3);
                        if (streu(takt, 21) < 0.72f) continue;
                        kreis = streu(takt, 22) * 6.28f;
                    }
                }
                case WUCHERUNG -> {
                    u += n == 1 ? Mth.sin(zeit * 0.03f) * 2.5f : 0;
                    v += n == 2 ? zeit * 0.12f : 0;
                }
                case EWIGE_NACHT -> {
                    if (n == 1) kreis = zeit * 0.004f;
                    // Die Augen sind selten offen und blinzeln
                    if (n == 2 && (Mth.sin(zeit * 0.021f) < 0.15f || (int) zeit % 47 < 3)) continue;
                }
            }
            float cu = 64 + Math.round(u), mv = 64 + Math.round(v), c = Mth.cos(kreis), s = Mth.sin(kreis), z = 0.004f * n;
            VertexConsumer b = buf.getBuffer(RenderType.entityCutoutNoCull(EBENEN[t.ordinal()][n]));
            PoseStack.Pose m = ps.last();
            boolean hinten = n == 0 && kreis == 0;
            laeufe((art, x0, x1, y) -> {
                if (art != 5) return;
                float a = x0 - B / 2f, e = x1 - B / 2f, h = y - MITTE;
                // Der Hintergrund ist nur waagrecht nahtlos: Oben und unten laeuft seine letzte Zeile weiter
                float cv = hinten ? Mth.clamp(mv - h, 1, 127) + h : mv;
                ecke(b, m, a, h, z, 0xFFFFFFFF, cu, cv, c, s);
                ecke(b, m, e, h, z, 0xFFFFFFFF, cu, cv, c, s);
                ecke(b, m, e, h + 1, z, 0xFFFFFFFF, cu, cv, c, s);
                ecke(b, m, a, h + 1, z, 0xFFFFFFFF, cu, cv, c, s);
            });
        }
    }

    private static void ecke(VertexConsumer b, PoseStack.Pose m, float x, float y, float z, int farbe, float cu, float cv, float c, float s) {
        b.addVertex(m, x * P, y * P, z).setColor(farbe).setUv((cu + x * c + y * s) / 128f, (cv - y * c + x * s) / 128f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private void rand(EventType t, float zeit, PoseStack ps, MultiBufferSource buf) {
        int[] f = FARBEN[t.ordinal()];
        // Der Rand steht vorn und hinten etwas ueber und hat so eine Kante
        VertexConsumer b = buf.getBuffer(RenderType.entityCutoutNoCull(WEISS));
        PoseStack.Pose m = ps.last();
        for (float z : new float[]{0.03f, -0.03f})
            laeufe((art, x0, x1, y) -> {
                if (art == 3 || art == 4) flaeche(b, m, x0, x1, y, z, 0xFF000000 | f[art == 4 ? 0 : 1]);
            });
        float puls = 0.85f + 0.15f * Mth.sin(zeit * 0.09f);
        VertexConsumer g = buf.getBuffer(RenderType.entityTranslucentEmissive(WEISS));
        laeufe((art, x0, x1, y) -> {
            if (art == 1 || art == 2) flaeche(g, m, x0, x1, y, 0, (int) ((art == 2 ? 150 : 70) * puls) << 24 | f[art == 2 ? 2 : 3]);
        });
    }

    private static void flaeche(VertexConsumer b, PoseStack.Pose m, int x0, int x1, int y, float z, int farbe) {
        float a = x0 - B / 2f, e = x1 - B / 2f, h = y - MITTE;
        ecke(b, m, a, h, z, farbe, 64, 64, 0, 0);
        ecke(b, m, e, h, z, farbe, 64, 64, 0, 0);
        ecke(b, m, e, h + 1, z, farbe, 64, 64, 0, 0);
        ecke(b, m, a, h + 1, z, farbe, 64, 64, 0, 0);
    }

    // ------------------------------------------------------------------ Teile darum herum

    private static BlockState s(Block b) {
        return b.defaultBlockState();
    }

    private void teile(RissEntity e, EventType t, float zeit, float offen, PoseStack ps, MultiBufferSource buf, int licht) {
        RandomSource r = RandomSource.create(e.getUUID().getLeastSignificantBits());
        boden(e, t, r, offen, ps, buf, licht);
        int hell = LightTexture.FULL_BRIGHT;
        if (t == EventType.WUCHERUNG) {
            ps.pushPose();
            ps.scale(GROSS, GROSS, GROSS);
            wurzeln(zeit, offen / GROSS, ps, buf, licht);
            ps.popPose();
            return;
        }
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.dreh));
        ps.translate(0, MITTE * P + 0.08f, 0);
        switch (t) {
            case EWIGER_WINTER -> {
                // Eissplitter zeigen von der Mitte weg und atmen
                for (int i = 0; i < 16; i++) {
                    double a = i * Math.PI / 8 + r.nextDouble() * 0.25;
                    boolean lang = i % 4 == 0;
                    float w = (1.55f + r.nextFloat() * 0.55f + (Math.abs(Mth.sin((float) a)) > 0.8f ? 0.75f : 0)) * offen + Mth.sin(zeit * 0.05f + i) * 0.05f, z = r.nextFloat() * 0.7f - 0.35f;
                    ps.pushPose();
                    ps.translate(Math.cos(a) * w, Math.sin(a) * w, z);
                    ps.mulPose(Axis.ZP.rotation((float) a - Mth.HALF_PI));
                    ps.mulPose(Axis.YP.rotationDegrees(45 + i * 20));
                    BlockState b = s(i % 3 == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                    float g = offen * (lang ? 1.35f : 0.8f + r.nextFloat() * 0.35f);
                    quader(b, ps, buf, licht, 0, 0, 0, 0.2f * g, 0.5f * g, 0.2f * g);
                    quader(b, ps, buf, licht, 0, 0.45f * g, 0, 0.11f * g, 0.3f * g, 0.11f * g);
                    ps.popPose();
                }
            }
            case ASCHESOMMER -> {
                kruste(t, zeit, offen, 7, 0.36f, new Block[]{Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.BLACKSTONE}, ps, buf, licht);
                // Schlacke treibt langsam nach oben, faellt in sich zusammen und beginnt unten neu
                for (int i = 0; i < 15; i++) {
                    float lauf = (zeit * (0.004f + r.nextFloat() * 0.004f) + r.nextFloat()) % 1, y = -2.3f + lauf * 4.9f, seite = i % 2 == 0 ? 1 : -1;
                    float x = seite * (0.75f + r.nextFloat() * 0.55f + 0.5f * Mth.sin(lauf * 3.1f)) * offen, g = (0.16f + r.nextFloat() * 0.24f) * Mth.sin(lauf * Mth.PI) * offen;
                    boolean glut = i % 3 == 0;
                    ps.pushPose();
                    ps.translate(x, y, r.nextFloat() * 0.7f - 0.35f);
                    ps.mulPose(Axis.XP.rotationDegrees(zeit * 0.9f * seite + i * 40));
                    ps.mulPose(Axis.ZP.rotationDegrees(i * 33 + zeit * 0.5f));
                    quader(s(glut ? Blocks.MAGMA_BLOCK : i % 3 == 1 ? Blocks.BLACKSTONE : Blocks.BASALT), ps, buf, glut ? hell : licht, 0, -g / 2, 0, g, g, g * 0.8f);
                    ps.popPose();
                }
            }
            case STURMFRONT -> {
                // Truemmer kreisen auf zwei schraegen Bahnen um das Auge
                Block[] b = {Blocks.OXIDIZED_COPPER, Blocks.TUFF, Blocks.OAK_PLANKS, Blocks.WEATHERED_COPPER, Blocks.STRIPPED_OAK_LOG};
                for (int i = 0; i < 18; i++) {
                    float a = zeit * (0.045f + (i % 3) * 0.006f) + i * Mth.TWO_PI / 18, w = (2.25f + (i % 2) * 0.35f + r.nextFloat() * 0.2f) * offen, g = 0.12f + r.nextFloat() * 0.18f;
                    ps.pushPose();
                    ps.mulPose(Axis.XP.rotationDegrees(i % 2 == 0 ? 16 : -20));
                    ps.translate(Math.cos(-a) * w, Math.sin(-a) * w, 0);
                    ps.mulPose(Axis.ZP.rotationDegrees(zeit * 5 + i * 50));
                    ps.mulPose(Axis.XP.rotationDegrees(zeit * 3));
                    quader(s(b[i % b.length]), ps, buf, licht, 0, -g / 2, 0, g * (i % 5 == 4 ? 0.5f : 1), g * (i % 5 == 4 ? 2.2f : 1), g * 0.6f);
                    ps.popPose();
                }
                blitze(zeit, offen, ps, buf);
            }
            case EWIGE_NACHT -> {
                kruste(t, zeit, offen, 8, 0.42f, new Block[]{Blocks.OBSIDIAN, Blocks.AMETHYST_BLOCK, Blocks.CRYING_OBSIDIAN, Blocks.OBSIDIAN, Blocks.AMETHYST_BLOCK}, ps, buf, licht);
                // Haende fassen den Rand von innen und ziehen ihn auf
                for (int i = 0; i < 4; i++) {
                    int seite = i % 2 == 0 ? 1 : -1;
                    float y = new float[]{15, 6, -13, -20}[i] + Mth.sin(zeit * 0.02f + i * 2) * 1.2f, zieht = 0.5f + 0.5f * Mth.sin(zeit * 0.035f + i * 2.1f);
                    ps.pushPose();
                    ps.translate((kante(t, y, seite, zeit) - seite * (9 - zieht * 2)) * P * offen, y * P * offen, 0.1f);
                    ps.mulPose(Axis.ZP.rotation(-seite * (Mth.HALF_PI - (y > 0 ? 0.35f : -0.25f)) + Mth.sin(zeit * 0.05f + i) * 0.06f));
                    ps.mulPose(Axis.XP.rotationDegrees(14));
                    hand(ps, buf, licht, offen * 0.95f, zeit * 0.08f + i);
                    ps.popPose();
                }
                for (int i = 0; i < 10; i++) {
                    float a = -zeit * 0.012f + i * Mth.TWO_PI / 10, w = (2.05f + (i % 3) * 0.22f) * offen, g = 0.14f + r.nextFloat() * 0.14f;
                    ps.pushPose();
                    ps.translate(Mth.cos(a) * w, Mth.sin(a) * w, r.nextFloat() * 0.8f - 0.4f);
                    ps.mulPose(Axis.ZP.rotation(a + 0.7f));
                    ps.mulPose(Axis.YP.rotationDegrees(45));
                    quader(s(i % 3 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN), ps, buf, licht, 0, -g, 0, g, g * 2.2f, g);
                    ps.popPose();
                }
            }
            default -> {}
        }
        ps.popPose();
    }

    /** Bruchstuecke stecken rundum im Rand und zeigen nach aussen: Sie geben dem Riss Koerper. */
    private void kruste(EventType t, float zeit, float offen, int schritt, float gross, Block[] arten, PoseStack ps, MultiBufferSource buf, int licht) {
        for (int seite = -1; seite <= 1; seite += 2)
            for (int y = -34 + (seite > 0 ? schritt / 2 : 0); y <= 36; y += schritt) {
                int n = y * 2 + seite;
                Block b = arten[(int) (streu(n, 71) * arten.length * 0.999f)];
                float g = gross * (0.6f + 0.8f * streu(n, 72)), ruck = 0.02f * Mth.sin(zeit * 0.06f + n);
                ps.pushPose();
                ps.translate((kante(t, y, seite, 0) * P + seite * (0.02f + ruck)) * offen, y * P * offen, -0.12f + 0.16f * streu(n, 73));
                ps.mulPose(Axis.ZP.rotation(-seite * (Mth.HALF_PI - y * 0.022f - (streu(n, 74) - 0.5f) * 0.7f)));
                ps.mulPose(Axis.YP.rotationDegrees(45));
                int l = b == Blocks.MAGMA_BLOCK || b == Blocks.AMETHYST_BLOCK ? LightTexture.FULL_BRIGHT : licht;
                quader(s(b), ps, buf, l, 0, -g * 0.3f, 0, g * 0.62f * offen, g * 0.9f * offen, g * 0.62f * offen);
                quader(s(b), ps, buf, l, 0, g * 0.55f, 0, g * 0.34f * offen, g * 0.6f * offen, g * 0.34f * offen);
                ps.popPose();
            }
    }

    /** Unterarm und vier Finger, die sich kruemmen. Zeigt nach +y. */
    private void hand(PoseStack ps, MultiBufferSource buf, int licht, float g, float t) {
        BlockState b = s(Blocks.BLACK_CONCRETE), kralle = s(Blocks.CRYING_OBSIDIAN);
        ps.scale(g, g, g);
        quader(b, ps, buf, licht, 0, -0.4f, 0, 0.17f, 0.95f, 0.15f);
        quader(b, ps, buf, licht, 0, 0.5f, 0, 0.36f, 0.28f, 0.14f);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.translate(i < 3 ? (i - 1) * 0.125f : 0.2f, i < 3 ? 0.76f : 0.56f, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(i < 3 ? (1 - i) * 12 : -52));
            ps.mulPose(Axis.XP.rotationDegrees(14 + 14 * Mth.sin(t + i * 0.7f)));
            quader(b, ps, buf, licht, 0, 0, 0, 0.08f, 0.22f, 0.09f);
            ps.translate(0, 0.21f, 0);
            ps.mulPose(Axis.XP.rotationDegrees(22 + 16 * Mth.sin(t + i * 0.7f)));
            quader(b, ps, buf, licht, 0, 0, 0, 0.07f, 0.18f, 0.08f);
            quader(kralle, ps, buf, licht, 0, 0.17f, 0, 0.04f, 0.1f, 0.05f);
            ps.popPose();
        }
    }

    /** Lichtbogen springt am Rand entlang, alle drei Ticks ein anderer. */
    private void blitze(float zeit, float offen, PoseStack ps, MultiBufferSource buf) {
        VertexConsumer b = buf.getBuffer(RenderType.entityTranslucentEmissive(WEISS));
        PoseStack.Pose m = ps.last();
        RandomSource r = RandomSource.create((long) (zeit / 3) * 7919);
        for (int n = 0; n < 3; n++) {
            double a = r.nextDouble() * Math.PI * 2;
            float x = (float) Math.cos(a) * 25 * offen, y = (float) Math.sin(a) * 25 * offen;
            for (int i = 0; i < 9; i++) {
                a += 0.16;
                float w = (25 + r.nextFloat() * 13) * offen, x1 = Math.round(Math.cos(a) * w), y1 = Math.round(Math.sin(a) * w);
                strich(b, m, x, y, x1, y1, 1.1f, 0xFFFFFFFF, 0.05f);
                strich(b, m, x, y, x1, y1, 2.6f, 0x662F7BF0, 0.045f);
                x = x1;
                y = y1;
            }
        }
    }

    private static void strich(VertexConsumer b, PoseStack.Pose m, float x0, float y0, float x1, float y1, float dick, int farbe, float z) {
        float l = Math.max(0.01f, Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0))), nx = -(y1 - y0) / l * dick / 2, ny = (x1 - x0) / l * dick / 2;
        ecke(b, m, x0 - nx, y0 - ny, z, farbe, 64, 64, 0, 0);
        ecke(b, m, x1 - nx, y1 - ny, z, farbe, 64, 64, 0, 0);
        ecke(b, m, x1 + nx, y1 + ny, z, farbe, 64, 64, 0, 0);
        ecke(b, m, x0 + nx, y0 + ny, z, farbe, 64, 64, 0, 0);
    }

    /** Vier Wurzeln wachsen aus dem Boden, winden sich und halten den Riss oben offen. Sie stehen fest, nur das Tor dreht sich. */
    private void wurzeln(float zeit, float offen, PoseStack ps, MultiBufferSource buf, int licht) {
        BlockState holz = s(Blocks.MANGROVE_WOOD), wurzel = s(Blocks.MANGROVE_ROOTS), moos = s(Blocks.MOSS_BLOCK), laub = s(Blocks.FLOWERING_AZALEA_LEAVES), bluete = s(Blocks.SHROOMLIGHT);
        float da = Mth.clamp(zeit / 40, 0, 1);
        for (int n = 0; n < 4; n++) {
            float grund = n * 90 + 45;
            Vec3 alt = null;
            int teile = 13;
            for (int i = 0; i <= teile * da; i++) {
                float k = i / (float) teile, w = 1.95f * Mth.sqrt(Math.max(0, 1 - k * k)) + 0.12f, dreh = (grund + k * 55 + Mth.sin(k * 9 + n) * 7) * Mth.DEG_TO_RAD;
                Vec3 p = new Vec3(Mth.cos(dreh) * w, -0.3 + k * 5.1, Mth.sin(dreh) * w);
                if (alt != null) {
                    Vec3 d = p.subtract(alt);
                    float dick = 0.5f - 0.3f * k;
                    ps.pushPose();
                    ps.translate(alt.x, alt.y, alt.z);
                    ps.mulPose(Axis.YP.rotation((float) Mth.atan2(d.x, d.z)));
                    ps.mulPose(Axis.XP.rotation((float) Mth.atan2(d.horizontalDistance(), d.y)));
                    ps.mulPose(Axis.YP.rotationDegrees(i * 31));
                    quader(i % 4 == 3 ? wurzel : holz, ps, buf, licht, 0, 0, 0, dick, (float) d.length() * 1.08f, dick);
                    if (i % 3 == 1) quader(moos, ps, buf, licht, dick * 0.3f, 0.05f, 0, dick * 0.7f, 0.22f, dick * 1.08f);
                    ps.popPose();
                    if (i % 3 == 0 && offen > 0.9f) {
                        float g = 0.3f + 0.03f * Mth.sin(zeit * 0.06f + i + n);
                        ps.pushPose();
                        ps.translate(p.x * 1.08, p.y, p.z * 1.08);
                        ps.mulPose(Axis.YP.rotationDegrees(i * 47));
                        ps.mulPose(Axis.XP.rotationDegrees(20));
                        quader(laub, ps, buf, licht, 0, -g / 2, 0, g * 1.5f, g, g * 1.5f);
                        if (i % 2 == 0) quader(bluete, ps, buf, LightTexture.FULL_BRIGHT, 0, g * 0.3f, 0, g * 0.5f, g * 0.45f, g * 0.5f);
                        ps.popPose();
                    }
                }
                alt = p;
            }
        }
    }

    /** Der Boden ist aufgebrochen: Schollen aus dem Material, das dort wirklich liegt, dazwischen das des Kataklysmus. */
    private void boden(RissEntity e, EventType t, RandomSource r, float offen, PoseStack ps, MultiBufferSource buf, int licht) {
        BlockState[] eigen = switch (t) {
            case EWIGER_WINTER -> new BlockState[]{s(Blocks.PACKED_ICE), s(Blocks.SNOW_BLOCK)};
            case ASCHESOMMER -> new BlockState[]{s(Blocks.MAGMA_BLOCK), s(Blocks.BLACKSTONE)};
            case STURMFRONT -> new BlockState[]{s(Blocks.TUFF), s(Blocks.OXIDIZED_CUT_COPPER)};
            case WUCHERUNG -> new BlockState[]{s(Blocks.MOSS_BLOCK), s(Blocks.ROOTED_DIRT)};
            case EWIGE_NACHT -> new BlockState[]{s(Blocks.OBSIDIAN), s(Blocks.SCULK)};
        };
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24 + r.nextDouble() * 0.3, w = (0.8 + r.nextDouble() * 1.5) * GROSS;
            float g = (float) (0.75 - w * 0.1 + r.nextFloat() * 0.2) * offen, kipp = 18 + r.nextFloat() * 28, dreh = r.nextFloat() * 40 - 20;
            BlockPos p = BlockPos.containing(e.getX() + Math.cos(a) * w, e.getY() - 0.5, e.getZ() + Math.sin(a) * w);
            BlockState b = e.level().getBlockState(p);
            if (i % 3 == 0 || b.getRenderShape() != RenderShape.MODEL || !b.isCollisionShapeFullBlock(e.level(), p)) b = eigen[i / 3 % 2];
            // ueber einer Kante schwebt sonst eine Scholle in der Luft
            if (e.level().getBlockState(p).isAir()) continue;
            ps.pushPose();
            ps.translate(Math.cos(a) * w, 0.02, Math.sin(a) * w);
            ps.mulPose(Axis.YP.rotation((float) (Math.PI / 2 - a)));
            ps.mulPose(Axis.XP.rotationDegrees(kipp));
            ps.mulPose(Axis.YP.rotationDegrees(dreh));
            quader(b, ps, buf, b.is(Blocks.MAGMA_BLOCK) ? LightTexture.FULL_BRIGHT : licht, 0, -g * 0.4f, 0, g, g * 0.62f, g * 0.8f);
            ps.popPose();
        }
    }

    /** Block als Quader: waagrecht mittig bei x, z, Unterkante bei y. */
    private static void quader(BlockState b, PoseStack ps, MultiBufferSource buf, int licht, float x, float y, float z, float breit, float hoch, float tief) {
        ps.pushPose();
        ps.translate(x, y, z);
        ps.scale(breit, hoch, tief);
        ps.translate(-0.5f, 0, -0.5f);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(b, ps, buf, licht, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        ps.popPose();
    }
}
