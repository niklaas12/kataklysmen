package de.fantasyserver.kataklysmen.zauberdeko;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Deko mit eigener Form: vier Richtungen, wasserfest, haelt je nach Art am Boden, an der Decke oder an der Wand. Lampen lassen
 * sich mit der Hand aus- und einschalten, Klangspiele erklingen bei Beruehrung.
 */
public class DekoBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public enum Halt { FREI, BODEN, DECKE, WAND }

    /** Partikel und Geraeusche, nur auf dem Client. */
    public interface Leben {
        void zeige(BlockState s, Level l, BlockPos p, RandomSource r);
    }

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final BooleanProperty AN = BlockStateProperties.LIT;

    private final Map<Direction, VoxelShape> formen = new EnumMap<>(Direction.class);
    private final Halt halt;
    @Nullable private Leben leben;
    @Nullable private Supplier<SoundEvent> klang;
    private boolean lampe, durchgang;

    public DekoBlock(BlockBehaviour.Properties p, Halt halt, VoxelShape nord) {
        super(p);
        this.halt = halt;
        for (Direction d : Direction.Plane.HORIZONTAL) formen.put(d, drehe(nord, d));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false).setValue(AN, true));
    }

    public DekoBlock leben(Leben l) {
        leben = l;
        return this;
    }

    /** Mit leerer Hand an- und auszuschalten. */
    public DekoBlock lampe() {
        lampe = true;
        return this;
    }

    public DekoBlock klang(Supplier<SoundEvent> s) {
        klang = s;
        return this;
    }

    /** Man laeuft hindurch (Teppiche, Gehaenge). */
    public DekoBlock durchgang() {
        durchgang = true;
        return this;
    }

    private static VoxelShape drehe(VoxelShape nord, Direction d) {
        VoxelShape[] s = {Shapes.empty()};
        nord.forAllBoxes((x0, y0, z0, x1, y1, z1) -> s[0] = Shapes.or(s[0], switch (d) {
            case EAST -> Shapes.box(1 - z1, y0, x0, 1 - z0, y1, x1);
            case SOUTH -> Shapes.box(1 - x1, y0, 1 - z1, 1 - x0, y1, 1 - z0);
            case WEST -> Shapes.box(z0, y0, 1 - x1, z1, y1, 1 - x0);
            default -> Shapes.box(x0, y0, z0, x1, y1, z1);
        }));
        return s[0].optimize();
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new DekoBlock(p, Halt.FREI, Shapes.block()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, WATERLOGGED, AN);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return formen.get(s.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return durchgang ? Shapes.empty() : super.getCollisionShape(s, l, p, c);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = defaultBlockState().setValue(WATERLOGGED, c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER);
        if (halt != Halt.WAND) {
            s = s.setValue(FACING, c.getHorizontalDirection().getOpposite());
            return s.canSurvive(c.getLevel(), c.getClickedPos()) ? s : null;
        }
        for (Direction d : c.getNearestLookingDirections()) {
            if (!d.getAxis().isHorizontal()) continue;
            BlockState w = s.setValue(FACING, d.getOpposite());
            if (w.canSurvive(c.getLevel(), c.getClickedPos())) return w;
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        return switch (halt) {
            case FREI -> true;
            case BODEN -> Block.canSupportCenter(l, p.below(), Direction.UP);
            case DECKE -> Block.canSupportCenter(l, p.above(), Direction.DOWN);
            case WAND -> {
                Direction d = s.getValue(FACING);
                BlockPos w = p.relative(d.getOpposite());
                yield l.getBlockState(w).isFaceSturdy(l, w, d);
            }
        };
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        if (s.getValue(WATERLOGGED)) l.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(l));
        return s.canSurvive(l, p) ? s : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player wer, BlockHitResult h) {
        if (klang != null) {
            if (!l.isClientSide) {
                l.playSound(null, p, klang.get(), SoundSource.BLOCKS, 1f, 0.8f + l.random.nextFloat() * 0.5f);
                l.gameEvent(wer, GameEvent.BLOCK_ACTIVATE, p);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (!lampe) return InteractionResult.PASS;
        if (!l.isClientSide) {
            boolean an = !s.getValue(AN);
            l.setBlock(p, s.setValue(AN, an), Block.UPDATE_ALL);
            l.playSound(null, p, an ? net.minecraft.sounds.SoundEvents.FLINTANDSTEEL_USE : net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, an ? 1.2f : 1.6f);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (leben != null && s.getValue(AN)) leben.zeige(s, l, p, r);
    }

    /** Lichtwert fuer Lampen: nur, solange sie an sind. */
    public static java.util.function.ToIntFunction<BlockState> licht(int wert) {
        return s -> s.getValue(AN) ? wert : 0;
    }
}
