package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zeichnet {@link KampfEffekt}: Warnungen als Pixelflaechen auf dem Boden der jeweiligen Ebene, die sich bis zum Treffer
 * fuellen, laufende Wellen und das Wackeln der Kamera (Vanilla-Einstellung "Verzerrungseffekte" regelt die Staerke).
 * Das Ziel einer Aufgabe traegt sein Zeichen mit sich: Kreis um die Fuesse und ein Sinnbild ueber dem Kopf, das es selbst
 * aus den eigenen Augen nicht sieht (dafuer {@link ZielHud}).
 */
@EventBusSubscriber(modid = Kataklysmen.MODID, value = Dist.CLIENT)
public final class BodenZeichen {
    private static final ResourceLocation WEISS = Kataklysmen.id("textures/misc/weiss.png");
    /** Achtel-Bloecke: grob genug fuer den Minecraft-Look, fein genug fuer eine lesbare Kreiskante. Grosse Formen sind groeber, sonst waeren es Hunderttausende. */
    private static final float PIXEL = 0.125f;

    private static float pixel(float weit) {
        return weit > 26 ? 4 * PIXEL : weit > 11 ? 2 * PIXEL : PIXEL;
    }
    private static final int STUFEN = 16, AUFBLITZEN = 3;
    private static final int DUNKEL = 0, RAND = 1, VOLL = 2, LEER = 3;
    private static final float[] DECKUNG = {0.65f, 0.95f, 0.5f, 0.2f};

    private record Lauf(float x0, float z0, float x1, float z1, float y, int klasse) {}

    private static final class Zeichen {
        final KampfEffekt e;
        int alter, stufe = -1;
        final List<Lauf> laeufe = new ArrayList<>();
        final Map<Long, Double> hoehen = new HashMap<>();
        /** Mitte der Form; am Ziel einer Aufgabe wandert sie mit. */
        double x, y, z;

        Zeichen(KampfEffekt e) {
            this.e = e;
            x = e.x();
            y = e.y();
            z = e.z();
        }

        int dauer() {
            return e.art() == KampfEffekt.Art.WELLE ? Mth.ceil(e.b() / Math.max(0.05f, e.a())) + 2 : e.ticks() + AUFBLITZEN;
        }
    }

    private static final List<Zeichen> ZEICHEN = new ArrayList<>();
    private static final List<Zeichen> BEBEN = new ArrayList<>();

    private BodenZeichen() {}

    public static void accept(KampfEffekt e) {
        if (e.art() == KampfEffekt.Art.STURM) {
            ArenaSturm.accept(e);
            return;
        }
        if (e.art() == KampfEffekt.Art.EBENE) {
            EbenenBelag.accept(e);
            return;
        }
        if (e.art() == KampfEffekt.Art.ZIEL) {
            ZEICHEN.removeIf(z -> z.e.art() == KampfEffekt.Art.ZIEL && z.e.wen() == e.wen() && z.e.farbe() == e.farbe());
            if (e.ticks() <= 0) return;
        }
        (e.art() == KampfEffekt.Art.BEBEN ? BEBEN : ZEICHEN).add(new Zeichen(e));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post ev) {
        if (Minecraft.getInstance().isPaused()) return;
        ZEICHEN.removeIf(z -> ++z.alter > z.dauer());
        BEBEN.removeIf(z -> ++z.alter > z.e.ticks());
        for (Zeichen z : ZEICHEN) if (z.e.wen() >= 0) mitgehen(z);
    }

    /** Das Zeichen folgt dem Spieler oder Boss; steht er, bleibt die gerechnete Form. */
    private static void mitgehen(Zeichen z) {
        ClientLevel l = Minecraft.getInstance().level;
        Entity t = l == null ? null : l.getEntity(z.e.wen());
        if (t == null || t.distanceToSqr(z.x, z.y, z.z) < 0.0004) return;
        if (Math.abs(t.getY() - z.y) > 0.05) z.hoehen.clear();
        z.x = t.getX();
        z.y = t.getY();
        z.z = t.getZ();
        z.stufe = -1;
    }

    @SubscribeEvent
    public static void raus(ClientPlayerNetworkEvent.LoggingOut e) {
        ZEICHEN.clear();
        BEBEN.clear();
    }

    // ------------------------------------------------------------------ Kamera

    @SubscribeEvent
    public static void kamera(ViewportEvent.ComputeCameraAngles ev) {
        if (BEBEN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 c = ev.getCamera().getPosition();
        double k = 0;
        for (Zeichen z : BEBEN) {
            double fern = Math.sqrt(c.distanceToSqr(z.e.x(), z.e.y(), z.e.z())) / Math.max(1, z.e.b());
            double rest = 1 - (z.alter + ev.getPartialTick()) / z.e.ticks();
            if (fern < 1 && rest > 0) k += z.e.a() * rest * rest * (1 - fern);
        }
        k = Math.min(k, 3) * mc.options.screenEffectScale().get();
        if (k <= 0.001) return;
        double t = (mc.level == null ? 0 : mc.level.getGameTime() % 24000) + ev.getPartialTick();
        ev.setPitch((float) (ev.getPitch() + k * 1.1 * Math.sin(t * 2.3)));
        ev.setYaw((float) (ev.getYaw() + k * 0.7 * Math.sin(t * 1.9 + 1)));
        ev.setRoll((float) (ev.getRoll() + k * 0.9 * Math.sin(t * 2.7 + 2)));
    }

    // ------------------------------------------------------------------ Boden

    @SubscribeEvent
    public static void zeichnen(RenderLevelStageEvent ev) {
        if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ZEICHEN.isEmpty() && ZielHud.stellen(0).isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = ev.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 c = ev.getCamera().getPosition();
        PoseStack ps = ev.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        RenderType rt = RenderType.entityTranslucentEmissive(WEISS);
        // Lage fuer Lage: Innerhalb eines Durchgangs sortiert das Spiel nach Entfernung, dann laege Violett stellenweise ueber Gruen
        for (int lage = 0; lage < 3; lage++) {
            lage(mc, ps, buf.getBuffer(rt), c, pt, lage);
            buf.endBatch(rt);
        }
        saeulen(ps, buf, c, pt);
        // Nahkampf: ein Schwert ueber jeder Stelle, auf die man schlagen muss
        float gr = (Telegraph.GRUEN >> 16 & 255) / 255f, gg = (Telegraph.GRUEN >> 8 & 255) / 255f, gb = (Telegraph.GRUEN & 255) / 255f;
        for (ZielHud.Stelle s : ZielHud.stellen(pt)) tafelBild(ps, buf.getBuffer(rt), s.ort(), c, pt, SCHWERT, s.anteil(), gr, gg, gb);
        buf.endBatch(rt);
    }

    /** Ueber jedem geladenen Sprungfeld steht ein gruenes Licht. Es scheint durch Schneesturm und schwarzen Nebel, sonst faende man das Feld nicht. */
    private static void saeulen(PoseStack ps, MultiBufferSource.BufferSource buf, Vec3 c, float pt) {
        RenderType rt = RenderType.entityTranslucentEmissive(WEISS);
        VertexConsumer v = null;
        for (Zeichen z : ZEICHEN) {
            if (z.e.art() != KampfEffekt.Art.RING || z.e.farbe() != Telegraph.GRUEN || z.e.wen() >= 0 || z.e.a() > 2 || z.alter > z.e.ticks()) continue;
            if (v == null) v = buf.getBuffer(rt);
            double dx = c.x - z.x, dz = c.z - z.z;
            float puls = 0.8f + 0.2f * Mth.sin((float) (z.alter + pt) * 0.31416f);
            ps.pushPose();
            ps.translate(-dx, z.y - c.y, -dz);
            ps.mulPose(Axis.YP.rotation((float) Math.atan2(dx, dz)));
            Matrix4f m = ps.last().pose();
            for (float[] s : new float[][]{{0.55f, 0.22f}, {0.2f, 0.6f}}) {
                float a = s[1] * puls;
                ecke(v, ps, m, -s[0], 0, 0, 0.3f, 1, 0.45f, a);
                ecke(v, ps, m, s[0], 0, 0, 0.3f, 1, 0.45f, a);
                ecke(v, ps, m, s[0], 11, 0, 0.3f, 1, 0.45f, 0);
                ecke(v, ps, m, -s[0], 11, 0, 0.3f, 1, 0.45f, 0);
            }
            ps.popPose();
        }
        if (v == null) return;
        float von = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart(), bis = com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(200);
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(400);
        buf.endBatch(rt);
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(von);
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(bis);
    }

    /** Violett (gilt ueberall) liegt unten, Gruen (hier ist es sicher) immer obenauf. */
    private static int lage(KampfEffekt e) {
        return e.farbe() == Telegraph.VIOLETT ? 0 : e.farbe() == Telegraph.GRUEN ? 2 : 1;
    }

    private static void lage(Minecraft mc, PoseStack ps, VertexConsumer v, Vec3 c, float pt, int lage) {
        for (Zeichen z : ZEICHEN) {
            KampfEffekt e = z.e;
            if (lage(e) != lage || e.art() == KampfEffekt.Art.FELD && EbenenBelag.liegt(z.y)) continue;
            Entity traeger = e.wen() >= 0 ? mc.level.getEntity(e.wen()) : null;
            if (e.wen() >= 0 && (traeger == null || !traeger.isAlive())) continue;
            int stufe = e.art() == KampfEffekt.Art.WELLE ? z.alter : Math.min(STUFEN, (int) (STUFEN * (z.alter + pt) / Math.max(1, e.ticks())));
            if (stufe != z.stufe) {
                z.stufe = stufe;
                bauen(mc.level, z);
            }
            float blitz = e.art() != KampfEffekt.Art.WELLE && z.alter >= e.ticks() ? 1 - (z.alter + pt - e.ticks()) / AUFBLITZEN : 0;
            boolean nach = e.art() != KampfEffekt.Art.WELLE && z.alter >= e.ticks();
            float r = (e.farbe() >> 16 & 255) / 255f, g = (e.farbe() >> 8 & 255) / 255f, b = (e.farbe() & 255) / 255f;
            // Weit weg etwas hoeher ueber dem Boden, sonst flackern die Flaechen
            float hoch = 0.02f + (float) Math.min(0.1, Math.sqrt(c.distanceToSqr(z.x, z.y, z.z)) * 0.0012);
            hoch *= 1 + lage * 0.5f;
            if (e.art() == KampfEffekt.Art.ZIEL && !nach) sinnbild(ps, v, traeger, c, pt, e, (z.alter + pt) / Math.max(1, e.ticks()), r, g, b, mc);
            // Wo der Belag schon zeigt, was mit der Ebene geschieht, bleibt vom Kreis nur der Rand
            boolean nurRand = e.art() == KampfEffekt.Art.KREIS && e.farbe() == Telegraph.VIOLETT && e.a() >= 12 && EbenenBelag.kommt(z.y);
            Vec3 mitte = traeger == null ? new Vec3(z.x, 0, z.z) : traeger.getPosition(pt);
            ps.pushPose();
            ps.translate(mitte.x - c.x, -c.y, mitte.z - c.z);
            Matrix4f m = ps.last().pose();
            for (Lauf l : z.laeufe) {
                if (nurRand && l.klasse >= VOLL) continue;
                float a = nach ? Math.max(0, blitz) * 0.8f : DECKUNG[l.klasse];
                float d = l.klasse == DUNKEL ? 0.12f : 1f, y = l.y + hoch;
                if (a <= 0.01f) continue;
                ecke(v, ps, m, l.x0, y, l.z0, r * d, g * d, b * d, a);
                ecke(v, ps, m, l.x0, y, l.z1, r * d, g * d, b * d, a);
                ecke(v, ps, m, l.x1, y, l.z1, r * d, g * d, b * d, a);
                ecke(v, ps, m, l.x1, y, l.z0, r * d, g * d, b * d, a);
            }
            ps.popPose();
        }
    }

    /** Pfeil nach unten (Blocken) und Kreuz (jemand braucht Hilfe), je Zeile von oben: X = Farbe, o = Rand. */
    private static final String[] PFEIL = {"  ooo  ", "  oXo  ", "  oXo  ", "oooXooo", "oXXXXXo", " oXXXo ", "  oXo  ", "   o   "};
    private static final String[] KREUZ = {"  ooo  ", "  oXo  ", "oooXooo", "oXXXXXo", "oooXooo", "  oXo  ", "  ooo  "};
    private static final String[] SCHWERT = {"      ooo", "     oXXo", "    oXXXo", "oo oXXXo ", "oXoXXXo  ", " oXXXo   ", " oXXXo   ", "oXooXXo  ", "oo  oooo "};

    /** Sinnbild ueber dem Kopf, zur Kamera gedreht, darunter die Restzeit. Aus den eigenen Augen waere es nur im Weg. */
    private static void sinnbild(PoseStack ps, VertexConsumer v, Entity t, Vec3 c, float pt, KampfEffekt e, float anteil, float r, float g, float b, Minecraft mc) {
        if (t == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
        tafelBild(ps, v, t, c, pt, e.b() > 0 ? PFEIL : KREUZ, anteil, r, g, b);
    }

    /** Ueber kleinen Traegern, vor grossen (sonst steckte es im Boss oder haengt weit ueber dem Blick). In der Ferne waechst es mit. */
    private static void tafelBild(PoseStack ps, VertexConsumer v, Entity t, Vec3 c, float pt, String[] bild, float anteil, float r, float g, float b) {
        Vec3 p = t.getPosition(pt);
        boolean gross = t.getBbHeight() > 3.5f;
        if (gross) {
            Vec3 zu = new Vec3(c.x - p.x, 0, c.z - p.z);
            p = p.add(zu.normalize().scale(Math.min(zu.length() * 0.6, t.getBbWidth() / 2 + 0.8)));
        }
        float px = 0.09f * (float) Mth.clamp(Math.sqrt(c.distanceToSqr(p)) / 10, 1, 3);
        float hoch = (gross ? 1.6f : t.getBbHeight() + 0.45f) + 0.08f * Mth.sin((t.tickCount + pt) * 0.35f);
        ps.pushPose();
        ps.translate(p.x - c.x, p.y - c.y + hoch, p.z - c.z);
        ps.mulPose(Axis.YP.rotation((float) Math.atan2(c.x - p.x, c.z - p.z)));
        Matrix4f m = ps.last().pose();
        int n = bild.length, breit = bild[0].length();
        for (int i = 0; i < n; i++) for (int j = 0; j < breit; j++) {
            char k = bild[i].charAt(j);
            if (k == ' ') continue;
            float d = k == 'o' ? 0.12f : 1f;
            tafel(v, ps, m, (j - breit / 2f) * px, (n - 1 - i + 2.5f) * px, px, px, r * d, g * d, b * d);
        }
        float weit = 9 * px, rest = Mth.clamp(1 - anteil, 0, 1);
        tafel(v, ps, m, -weit / 2 - px * 0.5f, 0, weit + px, px * 1.8f, r * 0.12f, g * 0.12f, b * 0.12f);
        ps.translate(0, 0, 0.01f);
        tafel(v, ps, ps.last().pose(), -weit / 2, px * 0.4f, weit * rest, px, r, g, b);
        ps.popPose();
    }

    /** Ein stehendes Rechteck, von beiden Seiten zu sehen. */
    private static void tafel(VertexConsumer v, PoseStack ps, Matrix4f m, float x, float y, float b, float h, float r, float g, float bl) {
        ecke(v, ps, m, x, y, 0, r, g, bl, 1);
        ecke(v, ps, m, x + b, y, 0, r, g, bl, 1);
        ecke(v, ps, m, x + b, y + h, 0, r, g, bl, 1);
        ecke(v, ps, m, x, y + h, 0, r, g, bl, 1);
    }

    private static void ecke(VertexConsumer v, PoseStack ps, Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
        v.addVertex(m, x, y, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ps.last(), 0, 1, 0);
    }

    /** Die Form Pixel fuer Pixel; gleiche Nachbarn in einer Reihe werden ein Rechteck. */
    private static void bauen(ClientLevel level, Zeichen z) {
        z.laeufe.clear();
        KampfEffekt e = z.e;
        boolean welle = e.art() == KampfEffekt.Art.WELLE;
        float front = welle ? e.a() * z.alter : 0, weit = welle ? Math.min(e.b(), front) : e.art() == KampfEffekt.Art.STREIFEN ? Mth.sqrt(e.a() * e.a() + e.b() * e.b()) : e.art() == KampfEffekt.Art.ZIEL ? Math.max(e.a(), e.b()) : e.a();
        float fuell = z.stufe / (float) STUFEN;
        double yaw = Math.toRadians(e.yaw());
        float vx = (float) -Math.sin(yaw), vz = (float) Math.cos(yaw);
        float px1 = pixel(weit);
        int n = Mth.ceil(weit / px1);
        for (int j = -n; j < n; j++) {
            float pz = (j + 0.5f) * px1;
            int ab = 0, klasse = -1;
            float y = Float.NaN;
            for (int i = -n; i <= n; i++) {
                float px = (i + 0.5f) * px1;
                int k = i == n ? -1 : klasse(e, px, pz, vx, vz, front, fuell, px1);
                float h = Float.NaN;
                if (k >= 0) {
                    h = hoehe(level, z, z.x + px, z.z + pz);
                    if (Float.isNaN(h)) k = -1;
                }
                if (k == klasse && (k < 0 || h == y)) continue;
                if (klasse >= 0) z.laeufe.add(new Lauf(ab * px1, j * px1, i * px1, (j + 1) * px1, y, klasse));
                ab = i;
                klasse = k;
                y = h;
            }
        }
    }

    private static int klasse(KampfEffekt e, float px, float pz, float vx, float vz, float front, float fuell, float px1) {
        float r = Mth.sqrt(px * px + pz * pz), rand, d;
        switch (e.art()) {
            case KREIS -> {
                rand = e.a() - r;
                d = r / e.a();
            }
            case RING -> {
                rand = Math.min(e.a() - r, r - e.b());
                d = (r - e.b()) / Math.max(0.01f, e.a() - e.b());
            }
            case KEGEL -> {
                double w = Math.toRadians(e.b()) - Math.acos(Mth.clamp((px * vx + pz * vz) / Math.max(1e-4f, r), -1, 1));
                rand = Math.min(e.a() - r, (float) (w > 1.2 ? r : w < 0 ? -1 : r * Math.sin(w)));
                d = r / e.a();
            }
            case STREIFEN -> {
                float f = px * vx + pz * vz, s = Math.abs(px * vz - pz * vx);
                rand = Math.min(Math.min(f, e.a() - f), e.b() - s);
                d = f / e.a();
            }
            case ZIEL -> {
                // Aussen gestrichelt: so weit reisst es andere mit
                if (r > e.a()) return e.b() > 0 && r < e.b() && r > e.b() - PIXEL * 2 && Mth.floor((Math.atan2(pz, px) + Math.PI) * 24 / Math.PI) % 2 == 0 ? VOLL : -1;
                rand = e.a() - r;
                d = r / e.a();
            }
            case FELD -> {
                // Zackenlinien, die wandern; an der Welt ausgerichtet, damit sich ueberlappende Felder decken
                if (r > e.a()) return -1;
                float wx = e.x() + px, wz = e.z() + pz, zacke = Math.abs(Mth.positiveModulo(wx + (Mth.floor(wz / 3) & 1) * 1.5f, 3f) - 1.5f);
                float u = Mth.positiveModulo(wz + zacke + fuell * 6, 3f);
                if (r > e.a() - 2.5f && (Mth.floor(wx * 2) + Mth.floor(wz * 2) & 1) == 0) return -1;
                return u < 0.3f ? RAND : u < 0.55f ? DUNKEL : LEER;
            }
            case WELLE -> {
                float t = front - r;
                if (t < 0 || t > 1.6f || r > e.b()) return -1;
                return t < 0.25f ? DUNKEL : t < 0.75f ? RAND : t < 1.1f ? VOLL : LEER;
            }
            default -> {
                return -1;
            }
        }
        if (rand < 0) return -1;
        return rand < px1 ? DUNKEL : rand < px1 * (px1 > PIXEL ? 2 : 3) ? RAND : d <= fuell ? VOLL : LEER;
    }

    private static float hoehe(ClientLevel level, Zeichen z, double x, double zz) {
        long k = (long) Mth.floor(x) << 32 ^ Mth.floor(zz) & 0xffffffffL;
        return z.hoehen.computeIfAbsent(k, q -> Boden.unter(level, Mth.floor(x) + 0.5, z.y + 1.3, Mth.floor(zz) + 0.5, 4)).floatValue();
    }
}
