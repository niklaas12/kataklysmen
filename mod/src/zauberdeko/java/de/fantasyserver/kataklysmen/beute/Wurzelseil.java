package de.fantasyserver.kataklysmen.beute;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Kletterseil (Tag {@code minecraft:climbable}): haelt unter einem Block oder neben einer Wand und haengt von dort frei nach unten.
 * Mit weiterem Seil angeklickt wird es unten laenger, so kommt man in tiefe Loecher, ohne sich hinunterzubauen.
 */
public class Wurzelseil extends Block {
    private static final VoxelShape FORM = Block.box(6, 0, 6, 10, 16, 10);
    private static final int LAENGE = 64;

    public Wurzelseil(Properties p) {
        super(p);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return FORM;
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        if (l.getBlockState(p.above()).is(this) || Block.canSupportCenter(l, p.above(), Direction.DOWN)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos w = p.relative(d);
            if (l.getBlockState(w).isFaceSturdy(l, w, d.getOpposite())) return true;
        }
        return false;
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        if (!s.canSurvive(l, p)) l.scheduleTick(p, this, 1);
        return s;
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (!s.canSurvive(l, p)) l.destroyBlock(p, true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack was, BlockState s, Level l, BlockPos p, Player wer, InteractionHand hand, BlockHitResult h) {
        if (!was.is(asItem())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos ende = p;
        for (int i = 0; i < LAENGE && l.getBlockState(ende).is(this); i++) ende = ende.below();
        if (!l.getBlockState(ende).isAir() || l.isOutsideBuildHeight(ende) || !wer.mayUseItemAt(ende, Direction.DOWN, was)) return ItemInteractionResult.FAIL;
        if (!l.isClientSide) {
            if (EventHooks.onBlockPlace(wer, BlockSnapshot.create(l.dimension(), l, ende), Direction.DOWN)) return ItemInteractionResult.FAIL;
            l.setBlockAndUpdate(ende, defaultBlockState());
            l.playSound(null, ende, getSoundType(s, l, p, wer).getPlaceSound(), SoundSource.BLOCKS, 0.8f, 1f);
            was.consume(1, wer);
        }
        return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
}
