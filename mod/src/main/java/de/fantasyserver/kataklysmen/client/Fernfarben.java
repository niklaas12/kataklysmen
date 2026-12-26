package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Texturvarianten in der Fernsicht (Abschnitt 10). Distant Horizons kennt je Block nur eine Farbe und keine Zusatzflaechen.
 * Hier steht deshalb je {@link Bewuchs.Art} die mittlere Farbe der Oberseite. Sie wird aus denselben Flaechen gemittelt, die
 * {@link OverlayModel} im nahen Gelaende zeichnet, der Alphawert sagt, wie viel vom Block sie verdecken. So passt die
 * Fernsicht auch dann noch, wenn sich Texturen oder Anteile aendern.
 * <p>
 * Gerechnet wird einmal je Stufenwechsel auf dem Render-Thread, gelesen auf den Threads von DH.
 */
final class Fernfarben {
    /** So viele zufaellige Bloecke werden je Art gemittelt. */
    private static final int PROBEN = 400;
    /** Eine senkrechte Pflanzenflaeche verdeckt aus der Ferne nur einen Teil des Bodens (vier Flaechen je Pflanze). */
    private static final float PFLANZE = 0.15f;

    /** Je Art 0xAARRGGBB, dahinter die Seiten der Erde. Null ohne Texturvariante. */
    @Nullable private static volatile int[] farben;

    private Fernfarben() {}

    /** Nach jedem Wechsel der Texturstufe aufrufen, bevor die Fernsicht neu gebaut wird. */
    static void berechnen() {
        EventType e = ClientState.textureEvent();
        int stufe = ClientState.textureStage();
        if (stufe <= 0 || (e != EventType.ASCHESOMMER && e != EventType.WUCHERUNG)) {
            farben = null;
            return;
        }
        Map<TextureAtlasSprite, float[]> mittel = new HashMap<>();
        int n = Bewuchs.Art.values().length;
        int[] neu = new int[n + 1];
        for (Bewuchs.Art art : Bewuchs.Art.values()) {
            double[] oben = messen(e, stufe, art, Direction.UP, mittel), seite = messen(e, stufe, art, Direction.NORTH, mittel);
            neu[art.ordinal()] = mischen(oben, seite, vonOben(art));
            if (art == Bewuchs.Art.ERDE) neu[n] = mischen(oben, seite, 0);
        }
        farben = neu;
    }

    /**
     * DH kennt je Block nur eine Farbe fuer alle Seiten. Boden sieht man in der Ferne von oben, Felswaende zum Teil und
     * Baeume vor allem von der Seite. So bleibt ein Wald im Aschesommer gruen mit grauer Haube statt ganz grau.
     */
    private static double vonOben(Bewuchs.Art art) {
        return switch (art) {
            case ERDE -> 1;
            case STEIN -> 0.6;
            case STAMM, LAUB -> 0.35;
        };
    }

    /** Mittlere Deckung einer Blockseite und ihre Farbe, mit der Deckung malgenommen (Deckung, Rot, Gruen, Blau). */
    private static double[] messen(EventType e, int stufe, Bewuchs.Art art, Direction seite, Map<TextureAtlasSprite, float[]> mittel) {
        RandomSource r = RandomSource.create(art.ordinal() * 7919L + 17);
        double[] summe = new double[4];
        for (int i = 0; i < PROBEN; i++) {
            List<BakedQuad> flaechen = e != EventType.ASCHESOMMER
                    ? Bewuchs.quads(art, stufe, seite, new Bewuchs.Umgebung(1 << seite.ordinal(), r.nextLong(), r.nextInt(Bewuchs.FLORA)))
                    : seite == Direction.UP ? List.of(OverlayModel.asche(stufe)) : List.of();
            // Flaechen liegen uebereinander: jede verdeckt einen Teil dessen, was darunter noch zu sehen ist
            double[] a = new double[4];
            for (BakedQuad q : flaechen) {
                float[] m = mittel.computeIfAbsent(q.getSprite(), Fernfarben::mittel);
                double k = m[0] * (q.isShade() ? 1f : PFLANZE);
                a[0] = a[0] * (1 - k) + k;
                for (int c = 1; c < 4; c++) a[c] = a[c] * (1 - k) + m[c] * k;
            }
            for (int c = 0; c < 4; c++) summe[c] += a[c] / PROBEN;
        }
        return summe;
    }

    private static int mischen(double[] oben, double[] seite, double vonOben) {
        double[] m = new double[4];
        for (int c = 0; c < 4; c++) m[c] = oben[c] * vonOben + seite[c] * (1 - vonOben);
        if (m[0] <= 0) return 0;
        return (byteWert(m[0]) << 24) | (byteWert(m[1] / m[0]) << 16) | (byteWert(m[2] / m[0]) << 8) | byteWert(m[3] / m[0]);
    }

    private static int byteWert(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v * 255)));
    }

    /** Mittlere Deckung und Farbe eines Bildes (Deckung, Rot, Gruen, Blau). */
    private static float[] mittel(TextureAtlasSprite s) {
        int w = s.contents().width(), h = s.contents().height();
        double a = 0, r = 0, g = 0, b = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = s.getPixelRGBA(0, x, y);
                double k = (p >>> 24) / 255.0;
                a += k;
                r += k * (p & 255);
                g += k * (p >> 8 & 255);
                b += k * (p >> 16 & 255);
            }
        }
        return a <= 0 ? new float[4] : new float[]{(float) (a / (w * h)), (float) (r / a / 255), (float) (g / a / 255), (float) (b / a / 255)};
    }

    /**
     * Was den Block in der Ferne bedeckt (0xAARRGGBB, Alpha = Deckung), 0 ohne Variante. Reine Erde liegt unter dem Gras
     * und zeigt nur ihre Seiten, DH faerbt mit ihr auch die Seiten der Grasbloecke.
     */
    static int decke(Bewuchs.Art art, boolean nurSeiten) {
        int[] f = farben;
        return f == null ? 0 : f[nurSeiten ? f.length - 1 : art.ordinal()];
    }

    static void reset() {
        farben = null;
    }
}
