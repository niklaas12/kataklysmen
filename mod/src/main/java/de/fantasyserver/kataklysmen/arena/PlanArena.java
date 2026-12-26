package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Arena mit mehreren Ebenen nach einem {@link ArenaPlan}. Gemeinsam sind die Orte fuer den Boss und die Aufwinde: Stellen
 * (Dampfduese, Eisschacht, Sprungpilz ...), die Spieler auf die naechste Ebene werfen, damit man nicht nur Treppen hat.
 */
public abstract class PlanArena implements ArenaLayout {
    protected final ArenaPlan plan;
    protected BlockPos o = BlockPos.ZERO;
    private final Map<UUID, Long> geworfen = new HashMap<>();
    private long tick;

    protected PlanArena(ArenaPlan plan) {
        this.plan = plan;
    }

    public ArenaPlan plan() {
        return plan;
    }

    public BlockPos ursprung() {
        return o;
    }

    /** Orte dieses Namens in der Welt (Fuesse in der Blockmitte), leer = gibt es hier nicht. */
    public List<Vec3> orte(String name) {
        List<Vec3> out = new ArrayList<>();
        for (Vec3 p : plan.punkte().getOrDefault(name, List.of())) out.add(p.add(o.getX(), o.getY(), o.getZ()));
        return out;
    }

    public Vec3 ort(String name) {
        List<Vec3> l = orte(name);
        return l.isEmpty() ? Vec3.atBottomCenterOf(o.above()) : l.get(0);
    }

    /** Der naechste Ort dieses Namens. */
    @Nullable
    public Vec3 naechster(String name, Vec3 zu) {
        return orte(name).stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(zu))).orElse(null);
    }

    protected List<BlockPos> zone(String name) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : plan.zonen().getOrDefault(name, List.of())) out.add(p.offset(o));
        return out;
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        this.o = o;
    }

    @Override
    public BlockPos spawn(BlockPos o) {
        List<Vec3> l = plan.punkte().getOrDefault("start", List.of());
        return l.isEmpty() ? o.above() : BlockPos.containing(l.get(0)).offset(o);
    }

    // ------------------------------------------------------------------ Aufwinde

    /** Womit die Aufwinde dieser Arena sichtbar und hoerbar sind. */
    protected abstract ParticleOptions aufwindPartikel();

    protected abstract SoundEvent aufwindTon();

    /** So hoch wirft ein Aufwind (Bloecke ueber seiner Oeffnung). */
    protected double aufwindHoehe() {
        return 9;
    }

    @Override
    public void tick(ServerLevel l, BossFight f) {
        tick++;
        List<Vec3> d = orte("duese");
        if (d.isEmpty()) return;
        if (tick % 3 == 0) for (Vec3 p : d) l.sendParticles(aufwindPartikel(), p.x, p.y + 0.2, p.z, 0, 0, 1, 0, 0.35);
        for (ServerPlayer p : Arena.spielerImSlot(l, f)) {
            if (p.isShiftKeyDown() || p.getAbilities().flying || tick - geworfen.getOrDefault(p.getUUID(), -100L) < 20) continue;
            for (Vec3 q : d) {
                double dy = p.getY() - q.y;
                if (dy < -0.3 || dy > 0.6 || Math.hypot(p.getX() - q.x, p.getZ() - q.z) > 1.1) continue;
                geworfen.put(p.getUUID(), tick);
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x * 0.6, abwurf(aufwindHoehe()), v.z * 0.6);
                p.hurtMarked = true;
                p.fallDistance = 0;
                l.sendParticles(aufwindPartikel(), q.x, q.y + 0.4, q.z, 24, 0.4, 0.3, 0.4, 0.12);
                l.playSound(null, q.x, q.y, q.z, aufwindTon(), SoundSource.BLOCKS, 1.2f, 0.9f + l.random.nextFloat() * 0.2f);
                break;
            }
        }
        geworfen.values().removeIf(t -> tick - t > 100);
    }

    /** Anfangstempo, mit dem ein Spieler {@code hoehe} Bloecke hoch fliegt (Schwerkraft und Luftwiderstand von Vanilla). */
    protected static double abwurf(double hoehe) {
        for (double v = 0.4; v < 4; v += 0.02) {
            double y = 0, w = v;
            while (w > 0) {
                y += w;
                w = (w - 0.08) * 0.98;
            }
            if (y >= hoehe) return v;
        }
        return 4;
    }

    /** Wurde dieser Spieler gerade von einem Aufwind getragen? Dann tut die Landung nicht weh. */
    public boolean getragen(ServerPlayer p) {
        return geworfen.containsKey(p.getUUID());
    }

    // ------------------------------------------------------------------ Umbau im Kampf

    /** Ein Teil der Arena stuerzt ein: Die Bloecke der Kaesten verschwinden und fliegen als Truemmer. @return Zahl der Bloecke */
    public int einsturz(ServerLevel l, String name) {
        return einsturz(l, name, s -> true, (p, s, n) -> {
            if (n % 4 == 0) EffektEntity.truemmer(l, Vec3.atCenterOf(p), 1, 0.35, s);
        });
    }

    /** Was mit einem Block geschieht, der gerade verschwindet; {@code nr} zaehlt von 0. */
    public interface Bruch {
        void block(BlockPos p, BlockState s, int nr);
    }

    /** Wie {@link #einsturz(ServerLevel, String)}, aber nur fuer die Bloecke, fuer die {@code was} gilt. */
    public int einsturz(ServerLevel l, String name, Predicate<BlockState> was, Bruch bruch) {
        int n = 0;
        for (int[] k : plan.kaesten().getOrDefault(name, List.of()))
            for (BlockPos p : BlockPos.betweenClosed(o.offset(k[0], k[1], k[2]), o.offset(k[3], k[4], k[5]))) {
                BlockState s = l.getBlockState(p);
                if (s.isAir() || s.is(Blocks.BARRIER) || !was.test(s)) continue;
                l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                bruch.block(p.immutable(), s, n++);
            }
        return n;
    }
}
