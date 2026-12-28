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

    // ------------------------------------------------------------------ Die Kathedrale zerfaellt

    /** Alles darunter bleibt: Boeden, Emporen und die Mauern, die den Kampfplatz begrenzen. */
    private static final int MAUER = 13, DACH = 48;

    private static boolean imDom(int x, int z) {
        return Math.abs(x) <= 25 && Math.abs(z) <= 39 || Math.abs(x) <= 42 && z >= -6 && z <= 15;
    }

    private static boolean innen(int x, int z) {
        return Math.abs(x) <= 20 && Math.abs(z) <= 35 || Math.abs(x) <= 37 && z >= -3 && z <= 12;
    }

    /** Phase 2 reisst Loecher ins Gewoelbe, Phase 3 bringt Dach und obere Mauern zu Fall: Der Schneesturm hat freie Bahn. */
    @Override
    public void umbau(ServerLevel l, int phase) {
        List<Vec3> hoch = wichtigePlaetze();
        hoch.removeIf(q -> q.y - o.getY() < MAUER - 4);
        java.util.Set<BlockPos> pfeiler = new java.util.HashSet<>();
        for (String s : plan.zonen().keySet()) if (s.startsWith("pfeiler")) for (BlockPos p : plan.zonen().get(s)) pfeiler.add(p.atY(0));
        int[] nr = {0};
        // Vom First nach aussen, mit ausgefransten Raendern
        durchlaufe(42, 0, phase == 3 ? 170 : 90, p -> !imDom(p.getX(), p.getZ()) || phase == 2 && fleck(p.getX(), 0, p.getZ()) > 0.4 ? Double.NaN : Math.abs(p.getX()) + 0.15 * Math.abs(p.getZ()) + 7 * zufall(p.getX(), 1, p.getZ()), (w, x, z) -> {
            int ab = phase == 2 ? MAUER + 9 : MAUER + (int) (6 * fleck(x + 90, 0, z));
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int y = DACH; y >= ab; y--) {
                p.setWithOffset(o, x, y, z);
                BlockState s = w.getBlockState(p);
                if (s.isAir() || s.is(Blocks.BARRIER) || pfeiler.contains(new BlockPos(x, 0, z)) && y <= 15) continue;
                double px = p.getX() + 0.5, py = p.getY(), pz = p.getZ() + 0.5;
                if (hoch.stream().anyMatch(q -> py < q.y && py > q.y - 4 && Math.abs(q.x - px) < 4 && Math.abs(q.z - pz) < 4)) continue;
                // Wo eine Mauer stand, haelt weiter etwas Unsichtbares die Spieler in der Arena
                w.setBlock(p, (innen(x, z) || y > 34 ? Blocks.AIR : Blocks.BARRIER).defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                int n = nr[0]++;
                if (n % 22 == 0) de.fantasyserver.kataklysmen.boss.EffektEntity.truemmer(w, Vec3.atCenterOf(p), 1, 0.3, s);
                if (n % 14 == 0) w.sendParticles(ParticleTypes.CLOUD, px, py, pz, 3, 0.8, 0.5, 0.8, 0.02);
                if (n % 130 == 0) w.playSound(null, px, py - 6, pz, SoundEvents.DEEPSLATE_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 5f, 0.4f + 0.2f * w.random.nextFloat());
                if (n % 600 == 0) w.playSound(null, px, py - 8, pz, SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 3f, 0.4f);
            }
        }, () -> l.playSound(null, o.above(8), de.fantasyserver.kataklysmen.ModRegistry.SOUND_WINTER_WIND.get(), net.minecraft.sounds.SoundSource.HOSTILE, 6f, 0.7f));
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
