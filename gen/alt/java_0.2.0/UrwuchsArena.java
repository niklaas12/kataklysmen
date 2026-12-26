package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pflanzenarena des Urwuchses (Abschnitt 17.4), Platzhalter bis zur Strukturvorlage: runde Halle mit Moosboden, ein
 * Wurzelnetz (Wurzelerde) aus Speichen und zwei Ringen ueberspannt den Boden, eine Wand aus Staemmen und Laub.
 * Auf dem inneren Ring stehen die Wurzelknoten (Phase 1). Whitelist: keine.
 * Mit einer Vorlage gelten deren Bloecke aus schlammigen Mangrovenwurzeln als Stellen der Wurzelknoten. Verlangt die
 * Config eine andere Zahl, stehen die Knoten wieder auf dem festen Ring.
 */
public class UrwuchsArena implements ArenaLayout {
    static final int SPEICHEN = 8;
    private final int r;
    private final List<Vec3> knoten = new ArrayList<>();
    private BlockPos o = BlockPos.ZERO;

    public UrwuchsArena() {
        this(20);
    }

    /** Kleinere Arena fuer GameTests. */
    public UrwuchsArena(int r) {
        this.r = r;
    }

    public int radius() {
        return r;
    }

    public BlockPos ursprung() {
        return o;
    }

    /** Stellen der Wurzelknoten (auf dem Boden). */
    public List<Vec3> knoten() {
        return knoten;
    }

    /** Legt die Knoten fest: gleichmaessig auf dem inneren Ring (0,6 r). */
    public void planen(BlockPos o) {
        this.o = o;
        knoten.clear();
        int n = KataklysmenConfig.KNOTEN_ANZAHL.get();
        double kr = Math.max(2, r * 0.6);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / Math.max(1, n);
            knoten.add(Vec3.atBottomCenterOf(o.offset((int) Math.round(Math.cos(a) * kr), 1, (int) Math.round(Math.sin(a) * kr))));
        }
    }

    /** Gehoert der Bodenblock zum Wurzelnetz (Speichen, Ringe)? */
    public boolean wurzelnetz(int x, int z) {
        double d = Math.sqrt(x * x + z * z);
        if (d < 2.5) return false;
        if (Math.abs(d - r * 0.6) < 0.6 || Math.abs(d - r * 0.85) < 0.6) return true;
        double a = Math.atan2(z, x);
        for (int i = 0; i < SPEICHEN; i++) {
            double s = Math.PI * 2 * i / SPEICHEN;
            double quer = Math.abs(Math.sin(a - s)) * d;
            if (quer < 0.6 && Math.cos(a - s) > 0) return true;
        }
        return false;
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        planen(o);
        BlockState moos = Blocks.MOSS_BLOCK.defaultBlockState(), wurzel = Blocks.ROOTED_DIRT.defaultBlockState();
        BlockState stamm = Blocks.OAK_LOG.defaultBlockState(), laub = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r + 1.5) continue;
                if (d > r + 0.5) {
                    arena.setBlock(o.offset(x, 0, z), stamm, 2);
                    for (int y = 1; y <= 6; y++) arena.setBlock(o.offset(x, y, z), y <= 4 ? stamm : laub, 2);
                    continue;
                }
                arena.setBlock(o.offset(x, 0, z), wurzelnetz(x, z) ? wurzel : moos, 2);
            }
        }
        // Wurzelknoten-Sockel
        for (Vec3 k : knoten) arena.setBlock(BlockPos.containing(k).below(), Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState(), 2);
        ArenaLayout.gong(arena, o.offset(0, 1, -r + 2));
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        this.o = o;
        knoten.clear();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-r - 4, -2, -r - 4), o.offset(r + 4, 8, r + 4))) {
            if (arena.getBlockState(p).is(Blocks.MUDDY_MANGROVE_ROOTS)) knoten.add(Vec3.atBottomCenterOf(p.above()));
        }
        if (knoten.size() == KataklysmenConfig.KNOTEN_ANZAHL.get()) return;
        planen(o);
        for (Vec3 k : knoten) arena.setBlock(BlockPos.containing(k).below(), Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState(), 2);
    }

    @Override
    public BlockPos spawn(BlockPos o) {
        return o.offset(0, 1, -r + 4);
    }
}
