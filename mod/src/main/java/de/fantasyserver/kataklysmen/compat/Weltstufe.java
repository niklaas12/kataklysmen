package de.fantasyserver.kataklysmen.compat;

import de.fantasyserver.kataklysmen.Kataklysmen;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Weltstufe eines Spielers aus Apotheosis (weiche Abhaengigkeit, Reflection): 0 Haven, 1 Frontier, 2 Ascent, 3 Summit,
 * 4 Pinnacle. Ohne Apotheosis gilt immer die erste Stufe.
 */
public final class Weltstufe {
    private static final String[] NAMEN = {"Haven", "Frontier", "Ascent", "Summit", "Pinnacle"};
    private static boolean geprueft;
    @Nullable private static Method getTier;

    private Weltstufe() {}

    public static int von(Player p) {
        if (!geprueft) {
            geprueft = true;
            if (ModList.get().isLoaded("apotheosis")) try {
                getTier = Class.forName("dev.shadowsoffire.apotheosis.tiers.WorldTier").getMethod("getTier", Player.class);
            } catch (Throwable e) {
                Kataklysmen.LOGGER.warn("Apotheosis gefunden, aber die Weltstufe ist nicht lesbar ({}). Bosse bleiben auf der ersten Stufe.", e.toString());
            }
        }
        if (getTier == null) return 0;
        try {
            return getTier.invoke(null, p) instanceof Enum<?> e ? e.ordinal() : 0;
        } catch (Throwable e) {
            return 0;
        }
    }

    public static String name(int stufe) {
        return stufe >= 0 && stufe < NAMEN.length ? NAMEN[stufe] : "Stufe " + (stufe + 1);
    }
}
