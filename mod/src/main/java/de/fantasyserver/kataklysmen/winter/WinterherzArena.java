package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Gletscherdom des Winterherzens (Abschnitt 17.1, Aufbau in gen/arena_winterherz.py): eine Kreuzkirche mit Gletscherspalte,
 * Hoehlen, Krypta, Chor, Emporen, Turmstube und begehbarem Radleuchter. Die Waermebecken sind Lagerfeuer auf allen Ebenen: Der Boss loescht sie in Phase 2,
 * Spieler entzuenden sie mit Feuerstein und Stahl (Vanilla, es wird nichts gebaut). Whitelist: keine.
 */
public class WinterherzArena extends PlanArena {
    public WinterherzArena() {
        this(ArenaPlan.von("winterherz"));
    }

    public WinterherzArena(ArenaPlan plan) {
        super(plan);
    }

    /** Kleine Halle fuer die GameTests: ebener Boden, darauf zwei Becken, vier Saeulen und eine Stufe (+4) im Osten. */
    public static WinterherzArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        List<BlockPos> boden = new ArrayList<>();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) boden.add(new BlockPos(x, 0, z));
        p.zonen().put("boden", boden);
        int s = r - 1;
        p.punkte().put("start", List.of(ort(0, 1, -r + 1)));
        p.punkte().put("mitte", List.of(ort(0, 1, 0)));
        p.punkte().put("auftritt", List.of(ort(0, 1, 0)));
        p.punkte().put("schwebe", List.of(ort(0, 1, 0), ort(3, 1, 2), ort(-3, 5, 0)));
        p.punkte().put("becken", List.of(ort(5, 1, 0), ort(-5, 1, 0)));
        p.punkte().put("saeule", List.of(ort(s, 1, s), ort(-s, 1, s), ort(s, 1, -s), ort(-s, 1, -s)));
        return new WinterherzArena(p);
    }

    private static Vec3 ort(int x, int y, int z) {
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    public void planen(BlockPos o) {
        this.o = o;
    }

    public List<BlockPos> becken() {
        return orte("becken").stream().map(BlockPos::containing).toList();
    }

    public List<Vec3> saeulen() {
        return orte("saeule");
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        this.o = o;
        for (BlockPos p : zone("boden")) arena.setBlock(p, Blocks.PACKED_ICE.defaultBlockState(), 2);
        for (BlockPos b : becken()) arena.setBlock(b, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    /** Eisgeysire. */
    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.CLOUD;
    }

    @Override
    protected BlockState[] pfeilerBloecke() {
        return new BlockState[]{Blocks.PACKED_ICE.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState()};
    }

    @Override
    protected BlockState[] bodenBloecke() {
        return new BlockState[]{Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.PACKED_ICE.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState()};
    }

    @Override
    protected String bossOrte() {
        return "schwebe";
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.PLAYER_SPLASH_HIGH_SPEED;
    }

    /** Brennt das Becken? */
    public static boolean brennt(ServerLevel l, BlockPos b) {
        BlockState s = l.getBlockState(b);
        return s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT);
    }

    public static void loeschen(ServerLevel l, BlockPos b) {
        BlockState s = l.getBlockState(b);
        if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) {
            l.setBlock(b, s.setValue(CampfireBlock.LIT, false), 3);
            CampfireBlock.dowse(null, l, b, s);
        }
    }

    public static void entzuenden(ServerLevel l, BlockPos b) {
        BlockState s = l.getBlockState(b);
        if (s.getBlock() instanceof CampfireBlock) l.setBlock(b, s.setValue(CampfireBlock.LIT, true), 3);
    }
}
