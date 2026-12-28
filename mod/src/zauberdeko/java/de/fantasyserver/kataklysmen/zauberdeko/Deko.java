package de.fantasyserver.kataklysmen.zauberdeko;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Registrierung der Deko: jeder Block mit Gegenstand, in der Reihenfolge des Kreativ-Reiters. */
public final class Deko {
    public static final DeferredRegister.Blocks BLOECKE = DeferredRegister.createBlocks(ZauberDeko.MODID);
    public static final DeferredRegister.Items GEGENSTAENDE = DeferredRegister.createItems(ZauberDeko.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCKWESEN = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ZauberDeko.MODID);
    /** Alle Deko-Gegenstaende. */
    public static final List<DeferredItem<? extends Item>> REIHE = new ArrayList<>();

    private Deko() {}

    public static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> s) {
        DeferredBlock<B> b = BLOECKE.register(name, s);
        REIHE.add(GEGENSTAENDE.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    /** Baustein mit Treppe und Stufe, auf Wunsch auch mit Mauer. */
    public static DeferredBlock<Block> bausatz(String name, Supplier<BlockBehaviour.Properties> art, boolean mauer) {
        DeferredBlock<Block> b = block(name, () -> new Block(art.get()));
        block(name + "_treppe", () -> new StairBlock(b.get().defaultBlockState(), art.get()));
        block(name + "_stufe", () -> new SlabBlock(art.get()));
        if (mauer) block(name + "_mauer", () -> new WallBlock(art.get().forceSolidOn()));
        return b;
    }

    /** Quader in Pixeln (0 bis 16), je sechs Zahlen, zu einer Form vereint. Blickt nach Norden. */
    public static VoxelShape form(double... q) {
        VoxelShape s = Shapes.empty();
        for (int i = 0; i + 5 < q.length; i += 6) s = Shapes.or(s, Block.box(q[i], q[i + 1], q[i + 2], q[i + 3], q[i + 4], q[i + 5]));
        return s;
    }
}
