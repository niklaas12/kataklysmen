package de.fantasyserver.kataklysmen.compat;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Kolonie-Abfrage ueber die MineColonies-API (Abschnitt 8), weiche Abhaengigkeit per Reflection.
 * Geprueft gegen minecolonies 1.1.1427: {@code IMinecoloniesAPI.getInstance().getColonyManager()},
 * {@code IColonyManager.isCoordinateInAnyColony/getAllColonies}, {@code IColony.getCenter/getDimension}.
 * Den Puffer rechnet der Mod selbst.
 */
public final class Colonies {
    private static boolean checked, available;
    private static Method mInstance, mManager, mInAny, mAll, mCenter, mDim;

    private Colonies() {}

    private static boolean init() {
        if (checked) return available;
        checked = true;
        if (!ModList.get().isLoaded("minecolonies")) return false;
        try {
            Class<?> api = Class.forName("com.minecolonies.api.IMinecoloniesAPI");
            Class<?> mgr = Class.forName("com.minecolonies.api.colony.IColonyManager");
            Class<?> col = Class.forName("com.minecolonies.api.colony.IColony");
            mInstance = api.getMethod("getInstance");
            mManager = api.getMethod("getColonyManager");
            mInAny = mgr.getMethod("isCoordinateInAnyColony", Level.class, BlockPos.class);
            mAll = mgr.getMethod("getAllColonies");
            mCenter = col.getMethod("getCenter");
            mDim = col.getMethod("getDimension");
            available = true;
        } catch (Throwable e) {
            Kataklysmen.LOGGER.warn("MineColonies gefunden, aber die API passt nicht ({}). Kolonie-Schutz abgeschaltet.", e.toString());
            available = false;
        }
        return available;
    }

    public static boolean available() {
        return init();
    }

    private static Object manager() throws Exception {
        return mManager.invoke(mInstance.invoke(null));
    }

    /** Liegt die Position im Gebiet einer Kolonie (ohne Puffer)? Nur fuer geladene Chunks. */
    public static boolean inColony(Level level, BlockPos pos) {
        if (!init() || !level.hasChunkAt(pos)) return false;
        try {
            return (boolean) mInAny.invoke(manager(), level, pos);
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Schutzraum: Kolonie-Gebiet plus {@code koloniePuffer}. Geprueft werden die Position und 8 Punkte im Abstand
     * des Puffers; Punkte in nicht geladenen Chunks zaehlen nicht (es wird nie ein Chunk geladen).
     */
    public static boolean isProtected(Level level, BlockPos pos) {
        if (!init()) return false;
        if (inColony(level, pos)) return true;
        int r = KataklysmenConfig.KOLONIE_PUFFER.get();
        if (r <= 0) return false;
        int d = (int) Math.round(r * 0.7071);
        int[][] off = {{r, 0}, {-r, 0}, {0, r}, {0, -r}, {d, d}, {d, -d}, {-d, d}, {-d, -d}};
        for (int[] o : off) {
            if (inColony(level, pos.offset(o[0], 0, o[1]))) return true;
        }
        return false;
    }

    /**
     * Mindestabstand {@code minDist} zum Gebiet jeder Kolonie in dieser Dimension, ohne Chunk-Laden abgeschaetzt:
     * Abstand zum Zentrum minus {@code kolonieReichweite}. Ohne Kolonie (oder ohne MineColonies) immer true.
     */
    public static boolean farFromAll(ResourceKey<Level> dim, BlockPos pos, int minDist) {
        if (!init() || minDist <= 0) return true;
        try {
            List<?> all = (List<?>) mAll.invoke(manager());
            double need = minDist + KataklysmenConfig.KOLONIE_REICHWEITE.get();
            for (Object c : all) {
                if (!dim.equals(mDim.invoke(c))) continue;
                BlockPos center = (BlockPos) mCenter.invoke(c);
                double dx = center.getX() - pos.getX(), dz = center.getZ() - pos.getZ();
                if (dx * dx + dz * dz < need * need) return false;
            }
            return true;
        } catch (Throwable e) {
            return true;
        }
    }
}
