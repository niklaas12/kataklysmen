package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Arrays;

/** Sockel mit der Figur eines besiegten Bosses. Die Figur zeichnet {@link TrophaeZeichner} aus dem Modell des Bosses. */
public class TrophaeBlock extends DekoBlock implements EntityBlock {
    static final String[] BOSSE = {"winterherz", "glutfuerst", "sturmauge", "urwuchs", "lichtschlinger"};
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Figur>> ART = Deko.BLOCKWESEN.register("trophaee",
            () -> BlockEntityType.Builder.of(Figur::new, Arrays.stream(BOSSE).map(n -> Deko.BLOECKE.getRegistry().get().get(ZauberDeko.id("trophaee_" + n))).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));

    /** Name des Bosses, zugleich seine Entity-ID. */
    public final String boss;

    public TrophaeBlock(Properties p, String boss) {
        super(p, Halt.FREI, Deko.form(1, 0, 1, 15, 5, 15, 4, 5, 4, 12, 16, 12));
        this.boss = boss;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Figur(p, s);
    }

    /** Ohne eigene Daten, nur damit der Client die Figur zeichnet. */
    public static class Figur extends BlockEntity {
        /** Nur Client. */
        public net.minecraft.world.entity.Entity puppe;

        public Figur(BlockPos p, BlockState s) {
            super(ART.get(), p, s);
        }
    }
}
