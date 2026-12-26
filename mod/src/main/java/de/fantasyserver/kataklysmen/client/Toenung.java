package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;

/**
 * Biom-Toenung (Abschnitt 10): verdorrt wirkende Vegetation im Aschesommer, gesaettigte, leuchtende Pflanzen in der
 * Wucherung. Die vorhandenen Block-Farben (Vanilla, Ecliptic Seasons, andere Mods) werden umhuellt, nur fuer Gras,
 * Farne, Ranken, Zuckerrohr und Laub: im Aschesommer Richtung Strohfarbe gemischt, in der Wucherung staerker gesaettigt
 * und etwas heller. Die Staerke folgt der Texturvarianten-Stufe (leicht, voll, aus): Jeder Wechsel baut die Chunks
 * neu, deshalb aendert sie sich nur bei Eventstart, Hoehepunkt und Ende. Eine weiche Ueberblendung gibt es daher nicht.
 * Distant Horizons fragt dieselben Block-Farben ab, die Toenung gilt also auch in der Fernsicht.
 */
public final class Toenung {
    /** Zielfarbe "verdorrt" (Platzhalter, beim Testen abstimmen). */
    static final int STROH = 0xB8A468;
    private static final Set<Block> PFLANZEN = Set.of(Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN,
            Blocks.POTTED_FERN, Blocks.VINE, Blocks.SUGAR_CANE);

    private Toenung() {}

    /** Mischanteil 0-1 fuer die aktuelle Stufe. */
    static float anteil() {
        if (ClientState.textureEvent() != EventType.ASCHESOMMER) return 0f;
        return ClientState.textureStage() >= 2 ? 0.6f : ClientState.textureStage() == 1 ? 0.3f : 0f;
    }

    /** Saettigungs-Zuschlag 0-1 der Wucherung fuer die aktuelle Stufe. */
    static float saettigung() {
        if (ClientState.textureEvent() != EventType.WUCHERUNG) return 0f;
        return ClientState.textureStage() >= 2 ? 0.6f : ClientState.textureStage() == 1 ? 0.3f : 0f;
    }

    /** Saettigung um {@code k} erhoehen (Abstand jedes Kanals zum Grauwert waechst), Helligkeit um k/6. */
    static int saettige(int rgb, float k) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        float grau = (r + g + b) / 3f, hell = 1f + k / 6f;
        r = Math.max(0, Math.min(255, Math.round((grau + (r - grau) * (1f + k)) * hell)));
        g = Math.max(0, Math.min(255, Math.round((grau + (g - grau) * (1f + k)) * hell)));
        b = Math.max(0, Math.min(255, Math.round((grau + (b - grau) * (1f + k)) * hell)));
        return (rgb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    static boolean betroffen(BlockState s) {
        return PFLANZEN.contains(s.getBlock()) || s.is(BlockTags.LEAVES);
    }

    static int mische(int rgb, int ziel, float k) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        int zr = (ziel >> 16) & 255, zg = (ziel >> 8) & 255, zb = ziel & 255;
        r = Math.round(r + (zr - r) * k);
        g = Math.round(g + (zg - g) * k);
        b = Math.round(b + (zb - b) * k);
        return (rgb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Nach der Registrierung aller Block-Farben aufrufen (Client-Setup): umhuellt die vorhandenen Eintraege. */
    @SuppressWarnings("unchecked")
    public static void anbinden() {
        try {
            BlockColors colors = Minecraft.getInstance().getBlockColors();
            Field f = null;
            for (Field c : BlockColors.class.getDeclaredFields()) {
                if (Map.class.isAssignableFrom(c.getType()) && (c.getName().equals("blockColors") || f == null)) {
                    f = c;
                    if (c.getName().equals("blockColors")) break;
                }
            }
            if (f == null) throw new NoSuchFieldException("blockColors");
            f.setAccessible(true);
            Map<Block, BlockColor> map = (Map<Block, BlockColor>) f.get(colors);
            int n = 0;
            for (Map.Entry<Block, BlockColor> e : map.entrySet()) {
                BlockColor alt = e.getValue();
                e.setValue((state, level, pos, tint) -> {
                    int c = alt.getColor(state, level, pos, tint);
                    if (c == -1 || !betroffen(state)) return c;
                    float k = anteil();
                    if (k > 0f) return mische(c, STROH, k);
                    float w = saettigung();
                    return w > 0f ? saettige(c, w) : c;
                });
                n++;
            }
            Kataklysmen.LOGGER.info("Kataklysmen: {} Block-Farben fuer die Biom-Toenung umhuellt", n);
        } catch (Throwable t) {
            Kataklysmen.LOGGER.warn("Kataklysmen: Biom-Toenung abgeschaltet ({})", t.toString());
        }
    }
}
