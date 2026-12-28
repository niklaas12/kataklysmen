package de.fantasyserver.kataklysmen.zauberdeko;

import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sturmglas-Barometer: Die Fluessigkeit steigt bei Regen, bei Gewitter und Sturmfront tobt sie. Ein Komparator liest den Stand (0, 7, 14). */
public class Barometer extends DekoBlock {
    public static final IntegerProperty WETTER = IntegerProperty.create("wetter", 0, 2);
    private static final int TAKT = 60;

    public Barometer(Properties p, VoxelShape form) {
        super(p, Halt.BODEN, form);
        registerDefaultState(defaultBlockState().setValue(WETTER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(WETTER);
    }

    static int stand(ServerLevel l) {
        CataclysmData d = CataclysmData.get(l.getServer());
        if (l.isThundering() || d.phase == Phase.ACTIVE && d.eventType == EventType.STURMFRONT) return 2;
        return l.isRaining() ? 1 : 0;
    }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos p, BlockState alt, boolean bewegt) {
        if (!alt.is(this)) l.scheduleTick(p, this, 2);
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        int w = stand(l);
        if (w != s.getValue(WETTER)) {
            l.setBlock(p, s.setValue(WETTER, w), Block.UPDATE_ALL);
            l.playSound(null, p, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4f, 1.2f + w * 0.2f);
        }
        l.scheduleTick(p, this, TAKT);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState s) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) {
        return s.getValue(WETTER) * 7;
    }
}
