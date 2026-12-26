package de.fantasyserver.kataklysmen.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Der Boden unter einer Stelle. Die Arenen haben mehrere Ebenen: Warnungen, Wellen, Feuerstellen und die Bosse selbst
 * richten sich nach dem Boden, der wirklich da ist, nicht nach einer gemeinsamen Hoehe.
 */
public final class Boden {
    private Boden() {}

    /**
     * Oberkante des ersten Bodens unter {@code yAb}, hoechstens {@code tief} Bloecke tiefer; {@code NaN} = keiner (Abgrund,
     * Mauer). Lava zaehlt als Boden (Warnungen liegen auf ihr), die unsichtbare Wand nicht. Darueber muss Platz sein.
     */
    public static double unter(BlockGetter l, double x, double yAb, double z, int tief) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x), bz = Mth.floor(z), oben = Mth.floor(yAb);
        boolean frei = !fest(l, p.set(bx, oben + 1, bz));
        for (int y = oben; y >= oben - tief; y--) {
            p.set(bx, y, bz);
            BlockState s = l.getBlockState(p);
            if (s.getFluidState().is(FluidTags.LAVA)) return y + 0.9;
            VoxelShape v = s.is(Blocks.BARRIER) ? null : s.getCollisionShape(l, p);
            if (v == null || v.isEmpty()) {
                frei = true;
                continue;
            }
            double kante = y + v.max(Direction.Axis.Y);
            if (frei && kante <= yAb + 1e-3) return kante;
            frei = false;
        }
        return Double.NaN;
    }

    private static boolean fest(BlockGetter l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return !s.is(Blocks.BARRIER) && !s.getCollisionShape(l, p).isEmpty();
    }

    /** Die Stelle auf den Boden gelegt, ohne Boden bleibt sie, wo sie ist. */
    public static Vec3 auf(BlockGetter l, Vec3 v) {
        double y = unter(l, v.x, v.y + 1.2, v.z, 48);
        return Double.isNaN(y) ? v : new Vec3(v.x, y, v.z);
    }

    /** Ist an der Stelle Lava (die Schicht unter den Fuessen oder in ihr)? */
    public static boolean lava(BlockGetter l, Vec3 v) {
        return l.getFluidState(BlockPos.containing(v.x, v.y - 0.2, v.z)).is(FluidTags.LAVA) || l.getFluidState(BlockPos.containing(v)).is(FluidTags.LAVA);
    }
}
