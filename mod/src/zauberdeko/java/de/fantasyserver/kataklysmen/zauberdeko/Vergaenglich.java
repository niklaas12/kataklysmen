package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Block eines Zaubers, der nach einer Weile von selbst verschwindet. Ohne Gegenstand, laesst nichts fallen. */
public class Vergaenglich extends Block {
    public Vergaenglich(Properties p) {
        super(p.noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    }

    /** Setzt den Block nur in Luft, in der niemand steht, und nur, wo der Zauberer auch von Hand bauen duerfte (Kolonien, Schutzmods). */
    public static boolean setze(ServerLevel l, BlockPos p, Block b, int ticks, LivingEntity wer) {
        if (!l.isLoaded(p) || !l.isInWorldBounds(p) || !l.getBlockState(p).isAir() || !l.isUnobstructed(b.defaultBlockState(), p, CollisionContext.empty())) return false;
        BlockSnapshot vorher = BlockSnapshot.create(l.dimension(), l, p);
        l.setBlock(p, b.defaultBlockState(), Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(wer, vorher, Direction.UP)) {
            vorher.restore(vorher.getFlags() | Block.UPDATE_CLIENTS);
            return false;
        }
        l.scheduleTick(p, b, ticks);
        return true;
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
        l.removeBlock(p, false);
    }
}
