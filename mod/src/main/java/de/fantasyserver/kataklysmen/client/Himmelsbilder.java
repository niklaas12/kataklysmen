package de.fantasyserver.kataklysmen.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/**
 * Was sich am Himmel der Arenen bewegt: Polarlicht, Rauch mit Glut und Funken, ein Wolkenwirbel mit Wetterleuchten, ziehende
 * Wolken, und in der Ewigen Nacht die erloschene Sonne, die dem Himmel die Sterne nimmt. Nach dem Sieg vergeht das alles, helle
 * Wolken ziehen auf, und die Sonne kehrt zurueck. Bilder aus {@code gen/himmel.py}. Nur Optik, gezeichnet nach der Kuppel von
 * {@link ArenaHimmel}.
 */
final class Himmelsbilder {
    private static final ResourceLocation WOLKEN = bild("wolken"), RAUCH = bild("rauch"), GLUT = bild("glut"), WIRBEL = bild("wirbel"), POLARLICHT = bild("polarlicht"),
            SCHWARZE_SONNE = bild("schwarze_sonne"), KORONA = bild("korona"), SCHEIN = bild("schein");
    private static final ResourceLocation SONNE = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");

    /** Abstand der Wolkenebene vom Auge und die Radien ihrer Ringe. Der letzte liegt knapp 6 Grad ueber dem Horizont. */
    private static final float EBENE = 8f;
    private static final float[] RINGE = {0f, 5f, 10f, 16f, 24f, 34f, 48f, 64f, 82f};
    private static final int TEILE = 24;
    private static final int[][] ECKEN = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private Himmelsbilder() {}

    private static ResourceLocation bild(String name) {
        return Kataklysmen.id("textures/environment/" + name + ".png");
    }

    /**
     * @param t Zeit in Ticks
     * @param k 0 waehrend des Events, 1 nach dem Sieg
     */
    static void zeichnen(Matrix4f m, EventType event, Vec3 kamera, float t, float k) {
        // Mitte des Arenaplatzes: Die Wolken haengen ueber ihm, nicht ueber dem Spieler
        double platz = KataklysmenConfig.ARENA_SLOT_ABSTAND.get();
        Vec3 ort = new Vec3(kamera.x - Math.round(kamera.x / platz) * platz, 0, kamera.z);
        float a = 1f - k;
        if (a > 0.01f) switch (event) {
            case EWIGER_WINTER -> winter(m, t, a);
            case ASCHESOMMER -> asche(m, ort, t, a);
            case STURMFRONT -> sturm(m, ort, t, a);
            case EWIGE_NACHT -> nacht(m, ort, t, a);
            default -> {}
        }
        if (event == EventType.EWIGE_NACHT && k > 0.01f) {
            leuchtend(true);
            tafel(m, SONNE, 0, NACHT_HOCH, 26f, 0, 0xFFE9B0, k);
        }
        float hell = event == EventType.WUCHERUNG ? 1f : k;
        if (hell > 0.01f) {
            // Zweimal dasselbe Bild, leicht versetzt: Das obere ist die Oberseite, das untere der Schatten
            leuchtend(false);
            decke(m, WOLKEN, ort, 170, 1000, t * 0.14f, t * 0.05f, 0, 0xB9CBDC, 0.75f * hell, 8, 18);
            decke(m, WOLKEN, ort, 176, 1000, t * 0.14f + 5, t * 0.05f + 5, 0, 0xFFFFFF, 0.85f * hell, 8, 18);
        }
    }

    // ------------------------------------------------------------------ Die fuenf Himmel

    private static void winter(Matrix4f m, float t, float a) {
        leuchtend(true);
        vorhang(m, -95, 85, 36, 34, 0f, 0x22FF84, 0x3A5CFF, a, t);
        vorhang(m, 80, 250, 40, 30, 2.1f, 0x2BE8B8, 0x8A3CFF, 0.85f * a, t * 1.2f);
        vorhang(m, -70, 60, 58, 24, 4.4f, 0x38FF9C, 0xC03CFF, 0.7f * a, t * 0.8f);
    }

    private static void asche(Matrix4f m, Vec3 ort, float t, float a) {
        leuchtend(false);
        decke(m, RAUCH, ort, 150, 900, t * 0.12f, t * 0.05f, 0, 0x3A1610, 0.85f * a, 7, 20);
        // Die Glut unter den Schwaden atmet
        leuchtend(true);
        decke(m, GLUT, ort, 150, 900, t * 0.12f, t * 0.05f, 0, 0xFF6A20, (0.75f + 0.25f * Mth.sin(t * 0.035f)) * a, 7, 20);
        leuchtend(false);
        decke(m, RAUCH, ort, 90, 640, t * 0.26f, t * -0.09f, 0, 0x140807, 0.6f * a, 10, 26);
        leuchtend(true);
        funken(m, t, a);
    }

    private static final int BLITZ_ABSTAND = 70;

    private static void sturm(Matrix4f m, Vec3 ort, float t, float a) {
        // Wetterleuchten hinter den Wolken, jedes Mal woanders, mit einem Nachzucken
        int nr = Mth.floor(t / BLITZ_ABSTAND);
        float her = t - nr * BLITZ_ABSTAND, blitz = her < 3 ? 1f : her < 5 ? 0.35f : her < 7 ? 0.9f : Math.max(0f, 0.9f - (her - 7) * 0.09f);
        Random r = new Random(nr * 7919L);
        leuchtend(true);
        if (blitz > 0) tafel(m, SCHEIN, r.nextFloat() * 360f, 14 + r.nextFloat() * 24, 46f, 0, 0xDDF2FF, blitz * a);
        leuchtend(false);
        decke(m, RAUCH, ort, 175, 1000, t * 0.35f, t * 0.12f, 0, heller(0x3E535C, blitz * 0.35f), 0.85f * a, 6, 16);
        decke(m, WIRBEL, ort, 140, 620, 0, 0, t * 0.22f, heller(0x7F979C, blitz * 0.5f), 0.95f * a, 24, 40);
        decke(m, WIRBEL, ort, 165, 380, 0, 0, t * 0.5f + 40, heller(0xC9D6CF, blitz * 0.5f), 0.8f * a, 40, 56);
    }

    /** Hier steht die erloschene Sonne: vom Eingang aus genau im Ring auf dem Gipfel des Tempels. */
    private static final float NACHT_HOCH = 22f;

    private static void nacht(Matrix4f m, Vec3 ort, float t, float a) {
        leuchtend(true);
        decke(m, RAUCH, ort, 200, 1500, t * 0.05f, t * 0.2f, 0, 0x5B36B8, 0.5f * a, 7, 24);
        tafel(m, SCHEIN, 0, NACHT_HOCH, 62f, 0, 0x7E5AE0, (0.62f + 0.08f * Mth.sin(t * 0.04f)) * a);
        sternensog(m, t, a);
        tafel(m, KORONA, 0, NACHT_HOCH, 34f, t * 0.05f, 0xD9C8FF, 0.85f * a);
        tafel(m, KORONA, 0, NACHT_HOCH, 29f + 1.5f * Mth.sin(t * 0.05f), 70 - t * 0.08f, 0xFFDDA8, 0.55f * a);
        leuchtend(false);
        tafel(m, SCHWARZE_SONNE, 0, NACHT_HOCH, 19f, t * 0.02f, 0xF4EAFF, a);
    }

    // ------------------------------------------------------------------ Bausteine

    /** Leuchtend: addiert sich zum Himmel. Sonst deckt es ihn zu. */
    private static void leuchtend(boolean an) {
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, an ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }

    private static int heller(int farbe, float k) {
        int r = farbe >> 16 & 255, g = farbe >> 8 & 255, b = farbe & 255;
        return (int) Mth.lerp(k, r, 240) << 16 | (int) Mth.lerp(k, g, 250) << 8 | (int) Mth.lerp(k, b, 255);
    }

    private static BufferBuilder beginne(ResourceLocation bild) {
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, bild);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private static void ecke(BufferBuilder b, Matrix4f m, float x, float y, float z, float u, float v, int farbe, float a) {
        b.addVertex(m, x, y, z).setUv(u, v).setColor((farbe >> 16 & 255) / 255f, (farbe >> 8 & 255) / 255f, (farbe & 255) / 255f, Mth.clamp(a, 0f, 1f));
    }

    /**
     * Waagrechte Wolkendecke, die zum Horizont hin verschwindet.
     *
     * @param hoch        Hoehe ueber dem Kampfplatz in Bloecken, {@code kachel} = so breit ist das Bild
     * @param dx          Verschiebung in Bloecken, {@code dreh} = Drehung um die Mitte des Platzes in Grad
     * @param unten       bis zu dieser Hoehe am Himmel (Grad) unsichtbar, ab {@code oben} ganz da
     */
    private static void decke(Matrix4f m, ResourceLocation bild, Vec3 ort, float hoch, float kachel, float dx, float dz, float dreh, int farbe, float a, float unten, float oben) {
        BufferBuilder b = beginne(bild);
        float cos = Mth.cos(dreh * Mth.DEG_TO_RAD), sin = Mth.sin(dreh * Mth.DEG_TO_RAD), mal = hoch / EBENE;
        for (int i = 0; i + 1 < RINGE.length; i++) {
            float a0 = a * deckkraft(RINGE[i], unten, oben), a1 = a * deckkraft(RINGE[i + 1], unten, oben);
            if (a0 <= 0f && a1 <= 0f) break;
            for (int j = 0; j < TEILE; j++) for (int n = 0; n < 4; n++) {
                boolean aussen = n == 1 || n == 2;
                float r = RINGE[aussen ? i + 1 : i], w = (j + (n >= 2 ? 1 : 0)) * Mth.TWO_PI / TEILE, x = Mth.cos(w) * r, z = Mth.sin(w) * r;
                float wx = (float) ort.x + x * mal, wz = (float) ort.z + z * mal;
                ecke(b, m, x, EBENE, z, (wx * cos - wz * sin - dx) / kachel + 0.5f, (wx * sin + wz * cos - dz) / kachel + 0.5f, farbe, aussen ? a1 : a0);
            }
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static float deckkraft(float radius, float unten, float oben) {
        float hoehe = radius <= 0 ? 90f : (float) Math.toDegrees(Math.atan(EBENE / radius));
        return Mth.clamp((hoehe - unten) / (oben - unten), 0f, 1f);
    }

    /** Ein Bild an dieser Stelle des Himmels. {@code halb} = halbe Groesse, {@code dreh} in Grad. */
    private static void tafel(Matrix4f m, ResourceLocation bild, float seite, float hoehe, float halb, float dreh, int farbe, float a) {
        BufferBuilder b = beginne(bild);
        Vector3f v = ArenaHimmel.richtung(seite, hoehe).mul(86f), rechts = new Vector3f(v).cross(0, 1, 0).normalize(), oben = new Vector3f(rechts).cross(v).normalize();
        float cos = Mth.cos(dreh * Mth.DEG_TO_RAD) * halb, sin = Mth.sin(dreh * Mth.DEG_TO_RAD) * halb;
        for (int[] e : ECKEN) {
            float x = e[0] * cos - e[1] * sin, y = e[0] * sin + e[1] * cos;
            ecke(b, m, v.x + rechts.x * x + oben.x * y, v.y + rechts.y * x + oben.y * y, v.z + rechts.z * x + oben.z * y, e[0] < 0 ? 0 : 1, e[1] < 0 ? 1 : 0, farbe, a);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static final int FALTEN = 44;

    /** Polarlicht: ein Vorhang aus senkrechten Strahlen, der sich langsam wellt. Winkel in Grad. */
    private static void vorhang(Matrix4f m, float von, float bis, float hoehe, float hoch, float phase, int unten, int oben, float a, float t) {
        BufferBuilder b = beginne(POLARLICHT);
        for (int i = 0; i < FALTEN; i++) for (int n = 0; n < 4; n++) {
            int s = i + (n == 1 || n == 2 ? 1 : 0);
            boolean top = n >= 2;
            float w = Mth.lerp(s / (float) FALTEN, von, bis), rand = Mth.sin(Mth.PI * s / FALTEN);
            float seite = w + 5f * Mth.sin(w * 0.10f + t * 0.011f + phase), y = hoehe + 5f * Mth.sin(w * 0.055f + t * 0.007f + phase) + 2f * Mth.sin(w * 0.16f - t * 0.015f);
            // Die Strahlen neigen sich zur Mitte des Himmels
            Vector3f v = ArenaHimmel.richtung(seite + (top ? 4f * Mth.sin(w * 0.07f + t * 0.009f) : 0), top ? y + hoch * (0.85f + 0.15f * Mth.sin(w * 0.2f + t * 0.02f)) : y).mul(85f);
            ecke(b, m, v.x, v.y, v.z, s * 0.055f + t * 0.0004f + phase, top ? 0 : 1, top ? oben : unten, a * rand * (0.75f + 0.25f * Mth.sin(w * 0.13f + t * 0.03f)));
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    /** Funken steigen aus der Tiefe auf und verloeschen. */
    private static void funken(Matrix4f m, float t, float a) {
        BufferBuilder b = beginne(SCHEIN);
        Random r = new Random(5573L);
        for (int i = 0; i < 150; i++) {
            float seite = r.nextFloat() * 360f, dauer = 260 + r.nextFloat() * 300, p = Mth.frac(t / dauer + r.nextFloat()), tief = -12 + r.nextFloat() * 22, g = 0.35f + r.nextFloat() * 0.55f, takt = r.nextFloat() * 6f;
            float y = tief + p * 46, al = Math.min(1f, p * 6) * (1 - p) * (0.65f + 0.35f * Mth.sin(t * 0.25f + takt));
            punkt(b, m, ArenaHimmel.richtung(seite + 3f * Mth.sin(t * 0.03f + takt), y).mul(84f), g, 0xFF9A48, a * al);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    /** Ein kleiner Lichtpunkt, dem Auge zugewandt. */
    private static void punkt(BufferBuilder b, Matrix4f m, Vector3f v, float g, int farbe, float a) {
        Vector3f rechts = new Vector3f(v).cross(0, 1, 0).normalize().mul(g), oben = new Vector3f(rechts).cross(v).normalize().mul(g);
        // Nur die helle Mitte des Bildes: ein Pixel, kein Fleck
        for (int[] e : ECKEN) ecke(b, m, v.x + rechts.x * e[0] + oben.x * e[1], v.y + rechts.y * e[0] + oben.y * e[1], v.z + rechts.z * e[0] + oben.z * e[1], 0.5f + e[0] * 0.03f, 0.5f + e[1] * 0.03f, farbe, a);
    }

    /** Die Sterne loesen sich vom Himmel und stuerzen in die erloschene Sonne, kurz davor ziehen sie sich in die Laenge. */
    private static void sternensog(Matrix4f m, float t, float a) {
        BufferBuilder b = beginne(SCHEIN);
        Vector3f ziel = ArenaHimmel.richtung(0, NACHT_HOCH);
        Random r = new Random(10842L);
        for (int i = 0; i < 320; i++) {
            Vector3f von = ArenaHimmel.richtung(r.nextFloat() * 360f, 4f + 84f * r.nextFloat());
            float dauer = 900 + r.nextFloat() * 1500, p = Mth.frac(t / dauer + r.nextFloat()), g = 0.16f + r.nextFloat() * 0.26f, hell = 0.5f + 0.5f * r.nextFloat();
            // Von der Gegenseite aus gibt es keinen Weg am Himmel entlang: Diese Sterne stehen
            boolean steht = von.dot(ziel) < -0.3f;
            float zug = steht ? 0 : p * p * p, al = a * hell * (steht ? 0.8f + 0.2f * Mth.sin(t * 0.05f + i) : Math.min(1f, p * 7) * Mth.clamp((1 - p) * 14, 0f, 1f));
            Vector3f v = new Vector3f(von).lerp(ziel, zug).normalize();
            Vector3f weg = new Vector3f(ziel).sub(v), quer = new Vector3f(weg).cross(v).normalize().mul(g);
            float lang = g * (1 + 26 * zug * (1 - zug) * p);
            Vector3f vor = new Vector3f(quer).cross(v).normalize().mul(lang);
            v.mul(84f);
            for (int[] e : ECKEN) ecke(b, m, v.x + quer.x * e[0] + vor.x * e[1], v.y + quer.y * e[0] + vor.y * e[1], v.z + quer.z * e[0] + vor.z * e[1], 0.5f + e[0] * 0.03f, 0.5f + e[1] * 0.03f, i % 5 == 0 ? 0xFFE2B0 : 0xE8E4FF, al);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }
}
