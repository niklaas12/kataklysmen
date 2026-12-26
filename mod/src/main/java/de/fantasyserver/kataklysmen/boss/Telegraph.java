package de.fantasyserver.kataklysmen.boss;

import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;

/**
 * Farben der Telegraphs (Abschnitt 16.3), gleich bei allen Bossen: Wer einen Boss kennt, liest auch die anderen. Die Zeichen
 * selbst (Kreis, Ring, Kegel, Streifen, Welle, Ziel) schickt der Boss als {@link de.fantasyserver.kataklysmen.net.KampfEffekt},
 * der Client malt sie auf den Boden, auch ueber Stufen.
 * <ul>
 * <li>Weiss: normaler Angriff, aus der Flaeche gehen.</li>
 * <li>Rot: schwerer Treffer.</li>
 * <li>Violett: Angriff mit eigener Regel (Sog, Dunkelheit, gefressenes Licht, Leiden eines Mitspielers).</li>
 * <li>Gruen: keine Warnung, sondern eine Gelegenheit (offene Stelle fuer den Nahkampf).</li>
 * </ul>
 */
public final class Telegraph {
    public static final int WEISS = 0xF2F2F2, ROT = 0xFF3030, VIOLETT = 0xB05CFF, GRUEN = 0x7CFF6B;

    private Telegraph() {}

    /** Farbiger Staub in dieser Farbe. */
    public static DustParticleOptions farbe(int rgb, float groesse) {
        return new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), groesse);
    }
}
