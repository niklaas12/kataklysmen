package de.fantasyserver.kataklysmen;

import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.debuff.Schutzraum;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static de.fantasyserver.kataklysmen.KataklysmenGameTests.check;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.mock;
import static de.fantasyserver.kataklysmen.KataklysmenGameTests.reset;

/** Geschlossene Raeume schuetzen auch ohne Kolonie. */
@GameTestHolder(Kataklysmen.MODID)
@PrefixGameTestTemplate(false)
public final class SchutzraumGameTests {
    private static void kasten(ServerLevel l, BlockPos o, int x1, int y1, int z1, BlockState s) {
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(x1, y1, z1))) {
            boolean rand = p.getX() == o.getX() || p.getX() == o.getX() + x1 || p.getY() == o.getY() || p.getY() == o.getY() + y1 || p.getZ() == o.getZ() || p.getZ() == o.getZ() + z1;
            l.setBlock(p, rand ? s : Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @GameTest(template = "leer", batch = "schutzraum", timeoutTicks = 100 + KataklysmenGameTests.WARTEN)
    public static void schutzraum(GameTestHelper h) {
        ServerLevel l = h.getLevel();
        CataclysmData d = reset(l.getServer());
        BlockPos o = h.absolutePos(BlockPos.ZERO).above(60), innen = o.offset(3, 2, 3);
        kasten(l, o, 6, 4, 6, Blocks.STONE.defaultBlockState());
        check(h, Schutzraum.dicht(l, innen), "Ein Steinhaus ist dicht");
        check(h, !Schutzraum.dicht(l, o.above(8)), "Auf dem Dach ist man draussen");
        BlockPos w = o.offset(0, 2, 3);
        l.setBlock(w, Blocks.AIR.defaultBlockState(), 2);
        check(h, !Schutzraum.dicht(l, innen), "Ein Loch in der Wand macht undicht");
        for (Block b : new Block[]{Blocks.GLASS_PANE, Blocks.GLASS, Blocks.RED_STAINED_GLASS, Blocks.OAK_STAIRS}) {
            l.setBlock(w, b.defaultBlockState(), 2);
            check(h, Schutzraum.dicht(l, innen), b + " muss dicht halten");
        }
        for (Block b : new Block[]{Blocks.OAK_LEAVES, Blocks.OAK_FENCE, Blocks.TORCH, Blocks.WATER}) {
            l.setBlock(w, b.defaultBlockState(), 2);
            check(h, !Schutzraum.dicht(l, innen), b + " darf nicht dicht halten");
        }
        l.setBlock(w, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.OPEN, true), 2);
        l.setBlock(w.below(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, true), 2);
        check(h, Schutzraum.dicht(l, innen), "Eine offene Tuer gilt als Wand");

        // Ein Stollen, laenger als die Grenze: dicht, aber kein Raum
        BlockPos s = o.above(12);
        int weit = KataklysmenConfig.SCHUTZRAUM_WEITE.get();
        for (int x = 0; x <= weit + 6; x += 16) l.getChunk(s.offset(x, 0, 0));
        kasten(l, s, weit + 6, 3, 3, Blocks.STONE.defaultBlockState());
        check(h, !Schutzraum.dicht(l, s.offset(2, 1, 1)), "Ein langer Stollen ist kein Raum");
        for (BlockPos p : BlockPos.betweenClosed(s, s.offset(weit + 6, 3, 3))) l.setBlock(p, Blocks.AIR.defaultBlockState(), 2);

        ServerPlayer p = mock(h);
        d.eventType = EventType.EWIGER_WINTER;
        CataclysmManager.activate(l.getServer(), d);
        Debuffs.set(p, DebuffType.UNTERKUEHLUNG, 2f);
        p.teleportTo(innen.getX() + 0.5, o.getY() + 1, innen.getZ() + 0.5);
        for (int i = 0; i < 30; i++) Debuffs.tickPlayer(p);
        float dunkel = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
        check(h, dunkel == 2f && Debuffs.schutz(p, EventType.EWIGER_WINTER) == 1, "Im dunklen Raum bleibt der Debuff stehen, ist " + dunkel);
        l.setBlock(o.offset(2, 1, 3), Blocks.GLOWSTONE.defaultBlockState(), 3);
        KataklysmenGameTests.sobald(h, () -> {
            if (l.getBrightness(LightLayer.BLOCK, p.blockPosition()) >= 10) return true;
            // Das Licht rechnet in echter Zeit, der Testserver tickt viel schneller
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return false;
        }, () -> {
            for (int i = 0; i < 30; i++) Debuffs.tickPlayer(p);
            float hell = Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG);
            check(h, hell < 1.9f && Debuffs.schutz(p, EventType.EWIGER_WINTER) == 2, "Im hellen Raum baut er ab, ist " + hell);
            p.teleportTo(innen.getX() + 0.5, o.getY() + 6, innen.getZ() + 0.5);
            for (int i = 0; i < 30; i++) Debuffs.tickPlayer(p);
            check(h, Debuffs.get(p).get(DebuffType.UNTERKUEHLUNG) > hell, "Auf dem Dach steigt er wieder");

            // Eine Halle fast so gross wie erlaubt: Was die Pruefung den Server kostet, steht im Protokoll
            BlockPos g = o.above(20);
            for (int x = 0; x <= 32; x += 16) for (int z = 0; z <= 32; z += 16) l.getChunk(g.offset(x, 0, z));
            kasten(l, g, 31, 13, 31, Blocks.STONE.defaultBlockState());
            check(h, Schutzraum.dicht(l, g.offset(16, 6, 16)), "Eine grosse Halle ist auch ein Raum");
            long t = System.nanoTime();
            for (int i = 0; i < 40; i++) Schutzraum.dicht(l, g.offset(16, 6, 16));
            Kataklysmen.LOGGER.info("Schutzraum: {} ms fuer eine Halle mit 10800 Bloecken Luft", (System.nanoTime() - t) / 4e7);
            for (BlockPos q : BlockPos.betweenClosed(g, g.offset(31, 13, 31))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(o, o.offset(6, 4, 6))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            reset(l.getServer());
            h.succeed();
        });
    }
}
