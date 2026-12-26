package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Altarhalle des Lichtschlingers (Abschnitt 17.5), Platzhalter bis zur Strukturvorlage: runde Halle mit dunklem Boden,
 * einem Kernplatz in der Mitte und vier Altaeren. Whitelist: Lichtquellen (Fackeln, Laternen, Tag
 * {@code arena_whitelist/lichtschlinger}). Mit einer Vorlage gilt jeder Leitstein als Sockel eines Altars (der Altar
 * steht darauf). Verlangt die Config eine andere Zahl, stehen die Altaere wieder auf dem festen Ring.
 */
public class LichtschlingerArena implements ArenaLayout {
    private final int r;
    private final List<Vec3> altaere = new ArrayList<>();
    private BlockPos o = BlockPos.ZERO;

    public LichtschlingerArena() {
        this(20);
    }

    /** Kleinere Arena fuer GameTests. */
    public LichtschlingerArena(int r) {
        this.r = r;
    }

    public int radius() {
        return r;
    }

    public BlockPos ursprung() {
        return o;
    }

    /** Stellen der Altaere (auf dem Boden). */
    public List<Vec3> altaere() {
        return altaere;
    }

    /** Legt die Altaere fest: gleichmaessig auf 0,6 r, beginnend im Suedosten. So steht keiner zwischen Eingang und Boss. */
    public void planen(BlockPos o) {
        this.o = o;
        altaere.clear();
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        double ar = Math.max(2, r * 0.6);
        for (int i = 0; i < n; i++) {
            double a = Math.PI / 4 + Math.PI * 2 * i / Math.max(1, n);
            altaere.add(Vec3.atBottomCenterOf(o.offset((int) Math.round(Math.cos(a) * ar), 1, (int) Math.round(Math.sin(a) * ar))));
        }
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        planen(o);
        BlockState boden = Blocks.POLISHED_DEEPSLATE.defaultBlockState(), kern = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState wand = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), rand = Blocks.DEEPSLATE_TILES.defaultBlockState();
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > r + 1.5) continue;
                if (d > r + 0.5) {
                    for (int y = 0; y <= 7; y++) arena.setBlock(o.offset(x, y, z), wand, 2);
                    continue;
                }
                arena.setBlock(o.offset(x, 0, z), d < 2.5 ? kern : Math.abs(d - r * 0.6) < 0.6 ? rand : boden, 2);
            }
        }
        // Altar-Sockel
        for (Vec3 a : altaere) arena.setBlock(BlockPos.containing(a).below(), Blocks.LODESTONE.defaultBlockState(), 2);
        ArenaLayout.gong(arena, o.offset(0, 1, -r + 2));
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        this.o = o;
        altaere.clear();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-r - 4, -2, -r - 4), o.offset(r + 4, 8, r + 4))) {
            if (arena.getBlockState(p).is(Blocks.LODESTONE)) altaere.add(Vec3.atBottomCenterOf(p.above()));
        }
        if (altaere.size() == KataklysmenConfig.ALTAR_ANZAHL.get()) return;
        planen(o);
        for (Vec3 a : altaere) arena.setBlock(BlockPos.containing(a).below(), Blocks.LODESTONE.defaultBlockState(), 2);
    }

    @Override
    public BlockPos spawn(BlockPos o) {
        return o.offset(0, 1, -r + 4);
    }

    /** Liegt die Stelle in der Halle (fuer den Lichtfrass, der nur hier Bloecke abbaut)? */
    public boolean inHalle(BlockPos p) {
        int dx = p.getX() - o.getX(), dz = p.getZ() - o.getZ();
        return dx * dx + dz * dz <= (r + 1.0) * (r + 1.0) && p.getY() >= o.getY() - 1 && p.getY() <= o.getY() + 12;
    }
}
