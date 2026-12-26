package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Riesengiesserei des Aschenschmieds (Abschnitt 17.2, Aufbau in gen/arena_glutfuerst.py): Hallenboden aus Platten, die ein
 * Lavaschub ueberflutet, darueber Barrenstapel, Ladebuehnen, Amboss, Laufstege, Tuerme und die Kranbahn mit der Giesspfanne. Die Regel ist einfach zu sehen: Auf
 * Bodenhoehe brennt es, alles darueber ist sicher. Whitelist: Eis und Wasser (Tag arena_whitelist/glutfuerst).
 */
public class GlutfuerstArena extends PlanArena {
    public static final BlockState BODEN = Blocks.SMOOTH_BASALT.defaultBlockState();
    /** Boden, den ein Lavaschub verwandelt. Alles andere (Obsidian und Eis der Spieler) bleibt. */
    public static final TagKey<Block> LAVABODEN = TagKey.create(Registries.BLOCK, Kataklysmen.id("lavaboden"));

    /** Der Boden, wie er vor dem Lavaschub aussah. */
    private final Map<BlockPos, BlockState> vorher = new HashMap<>();

    public GlutfuerstArena() {
        this(ArenaPlan.von("glutfuerst"));
    }

    public GlutfuerstArena(ArenaPlan plan) {
        super(plan);
    }

    /** Kleine Halle fuer die GameTests: Boden in vier Platten, ein Turm (+4) im Osten. */
    public static GlutfuerstArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        for (int i = 0; i < 4; i++) {
            List<BlockPos> z = new ArrayList<>();
            for (int x = -r; x <= r; x++) for (int zz = -r; zz <= r; zz++) if ((x < 0) == (i < 2) && (zz < 0) == (i % 2 == 0)) z.add(new BlockPos(x, 0, zz));
            p.zonen().put("platte" + i, z);
        }
        p.punkte().put("start", List.of(new Vec3(0.5, 1, -r + 1.5)));
        p.punkte().put("mitte", List.of(new Vec3(0.5, 1, 0.5)));
        p.punkte().put("boden", List.of(new Vec3(0.5, 1, 0.5), new Vec3(-r / 2 + 0.5, 1, 0.5)));
        p.punkte().put("turm", List.of(new Vec3(r - 0.5, 5, 0.5)));
        p.punkte().put("amboss", List.of(new Vec3(0.5, 1, r - 2.5)));
        return new GlutfuerstArena(p);
    }

    public void planen(BlockPos o) {
        this.o = o;
    }

    /** Zahl der Platten. */
    public int platten() {
        return plan.zonen().size();
    }

    public List<BlockPos> platte(int i) {
        return zone(plan.zonen().keySet().stream().skip(i).findFirst().orElse(""));
    }

    public List<BlockPos> alles() {
        List<BlockPos> out = new ArrayList<>();
        for (String s : plan.zonen().keySet()) out.addAll(zone(s));
        return out;
    }

    /** Bodenzellen um eine Stelle. */
    public List<BlockPos> umkreis(Vec3 m, double r) {
        return alles().stream().filter(p -> Math.hypot(p.getX() + 0.5 - m.x, p.getZ() + 0.5 - m.z) <= r).toList();
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        this.o = o;
        for (BlockPos p : alles()) arena.setBlock(p, BODEN, 2);
        for (Vec3 t : orte("turm"))
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) arena.setBlock(BlockPos.containing(t).offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.CAMPFIRE_COSY_SMOKE;
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.FIRE_EXTINGUISH;
    }

    // ------------------------------------------------------------------ Lavaschub

    /** Setzt die Zellen, die noch Boden sind, auf Lava. Obsidian und Plattformen der Spieler bleiben. */
    public int zuLava(ServerLevel l, List<BlockPos> zellen) {
        int n = 0;
        for (BlockPos p : zellen) {
            BlockState s = l.getBlockState(p);
            if (!s.is(LAVABODEN)) continue;
            vorher.put(p.immutable(), s);
            l.setBlock(p, Blocks.LAVA.defaultBlockState(), 3);
            n++;
        }
        return n;
    }

    /** Lava weicht zurueck: Zellen, die noch Lava sind, sehen wieder aus wie vorher. */
    public void zurueck(ServerLevel l, List<BlockPos> zellen) {
        for (BlockPos p : zellen) if (l.getFluidState(p).is(net.minecraft.tags.FluidTags.LAVA)) l.setBlock(p, vorher.getOrDefault(p, BODEN), 3);
    }
}
