package de.fantasyserver.kataklysmen.debuff;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Schutz ohne Kolonie: ein geschlossener Raum. Geprueft wie das Gewaechshaus mit Kernblock in Ecliptic Seasons: Die Luft breitet sich vom
 * Kopf des Spielers aus. Kommt sie nirgends ins Freie und bleibt sie in den Grenzen, ist der Raum dicht. Tueren und Falltueren
 * gelten auch offen als Wand, Laub ist undicht. Offene Hoehlen und lange Stollen sind zu weit und zaehlen deshalb nicht.
 */
public final class Schutzraum {
    /** Bloecke, durch die das Wetter trotz fester Form dringt. */
    public static final TagKey<Block> UNDICHT = TagKey.create(Registries.BLOCK, Kataklysmen.id("undicht"));
    /** So lange gilt ein Ergebnis, solange der Spieler in derselben Luft bleibt. */
    private static final int GILT_TICKS = 60;

    private record Stand(Level level, long bis, boolean dicht, LongOpenHashSet luft) {}

    private static final Map<ServerPlayer, Stand> STAND = new WeakHashMap<>();

    private Schutzraum() {}

    /** Ist dieser Spieler in einem geschlossenen Raum? Das Ergebnis wird kurz gemerkt. */
    public static boolean in(ServerPlayer p) {
        if (!KataklysmenConfig.SCHUTZRAUM.get()) return false;
        BlockPos kopf = BlockPos.containing(p.getEyePosition());
        long jetzt = p.level().getGameTime();
        Stand s = STAND.get(p);
        if (s != null && s.level == p.level() && jetzt < s.bis && s.luft.contains(kopf.asLong())) return s.dicht;
        LongOpenHashSet luft = new LongOpenHashSet();
        boolean dicht = dicht(p.level(), kopf, luft);
        STAND.put(p, new Stand(p.level(), jetzt + GILT_TICKS, dicht, luft));
        return dicht;
    }

    public static boolean dicht(Level l, BlockPos von) {
        return dicht(l, von, new LongOpenHashSet());
    }

    private static boolean dicht(Level l, BlockPos von, LongOpenHashSet luft) {
        int weit = KataklysmenConfig.SCHUTZRAUM_WEITE.get(), hoch = KataklysmenConfig.SCHUTZRAUM_HOEHE.get(), max = KataklysmenConfig.SCHUTZRAUM_GROESSE.get();
        LongArrayFIFOQueue offen = new LongArrayFIFOQueue();
        offen.enqueue(von.asLong());
        luft.add(von.asLong());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        while (!offen.isEmpty()) {
            p.set(offen.dequeueLong());
            // Unter freiem Himmel ist sofort Schluss, deshalb kostet die Pruefung draussen fast nichts. Nie einen Chunk laden
            if (!l.hasChunkAt(p) || l.isOutsideBuildHeight(p) || p.getY() >= l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ())) return false;
            for (Direction d : Direction.values()) {
                q.setWithOffset(p, d);
                if (luft.contains(q.asLong())) continue;
                if (Math.abs(q.getX() - von.getX()) > weit || Math.abs(q.getZ() - von.getZ()) > weit || Math.abs(q.getY() - von.getY()) > hoch) {
                    if (!l.hasChunkAt(q) || !wand(l.getBlockState(q))) return false;
                    continue;
                }
                if (l.hasChunkAt(q) && wand(l.getBlockState(q))) continue;
                if (luft.size() >= max) return false;
                luft.add(q.asLong());
                offen.enqueue(q.asLong());
            }
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private static boolean wand(BlockState s) {
        return s.isSolid() && !s.is(UNDICHT);
    }
}
