package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.sturm.SturmaugeArena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;

/**
 * Aufbau einer Arena je Boss (Abschnitt 6 und 17): Platzhalter-Bau, solange die Strukturvorlage fehlt, Spawnpunkt
 * und Effektzonen, die jeden Tick laufen (z. B. Windstroemungen des Sturmauges). Je Kampf eine neue Instanz.
 */
public interface ArenaLayout {
    /** Platzhalter, wenn data/kataklysmen/structure/arena/&lt;boss&gt;.nbt fehlt. */
    void bauePlatzhalter(ServerLevel arena, BlockPos o);

    /** Die Vorlage wurde gebaut. Effektzonen ohne Platzhalter-Daten entfallen dann, bis die Vorlage Marker hat. */
    default void vorlageGebaut(ServerLevel arena, BlockPos o) {}

    /** Hier landen Spieler beim Betreten. */
    BlockPos spawn(BlockPos o);

    /** Jeden Tick waehrend des Kampfes (auch vor dem Erwachen). */
    default void tick(ServerLevel arena, BossFight f) {}

    /** Runde Scheibe mit Gong, fuer Bosse ohne eigenes Layout. */
    ArenaLayout STANDARD = new ArenaLayout() {
        static final int R = 24;

        @Override
        public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
            BlockState floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            BlockState rim = Blocks.CRYING_OBSIDIAN.defaultBlockState();
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double dist = Math.sqrt(x * x + z * z);
                    if (dist > R + 0.5) continue;
                    arena.setBlock(o.offset(x, 0, z), dist > R - 1 ? rim : floor, 2);
                }
            }
            gong(arena, o.offset(0, 1, -R + 2));
        }

        @Override
        public BlockPos spawn(BlockPos o) {
            return o.offset(0, 1, -R + 4);
        }
    };

    static void gong(ServerLevel arena, BlockPos pos) {
        arena.setBlock(pos, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), 2);
    }

    static ArenaLayout fuer(EventType type) {
        return switch (type) {
            case STURMFRONT -> new SturmaugeArena();
            case EWIGER_WINTER -> new de.fantasyserver.kataklysmen.winter.WinterherzArena();
            case ASCHESOMMER -> new de.fantasyserver.kataklysmen.asche.GlutfuerstArena();
            case WUCHERUNG -> new de.fantasyserver.kataklysmen.wucherung.UrwuchsArena();
            case EWIGE_NACHT -> new de.fantasyserver.kataklysmen.nacht.LichtschlingerArena();
            default -> STANDARD;
        };
    }
}
