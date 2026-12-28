package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.arena.Gebilde;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Phase 3 beim Aschenschmied: Erstarrte Schollen heben sich aus dem Boden, und sobald die Lava steht, treiben sie auf ihr, mit allen,
 * die darauf stehen. Statt die ganze mittlere Ebene zu sperren, laesst er eine Scholle gluehen und schmelzen.
 */
final class Schollen extends Gebilde {
    /** Standhoehe ueber dem Hallenboden (oberste Lage) und Lage darunter, die halb in der Lava liegt. */
    private static final int OBEN = 3, KIEL = 2;
    /** So viele Ticks je Block Fahrt; so viel Luft braucht eine Scholle ueber sich; so weit von der Mitte bleibt sie. */
    private static final int FAHRT = 40, LUFT = 5, WEIT = 34;
    private static final BlockState LUFTBLOCK = Blocks.AIR.defaultBlockState(), MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();

    private final GlutfuerstArena halle;
    private final Direction[] kurs;

    Schollen(ServerLevel l, GlutfuerstArena a) {
        super(l, a);
        halle = a;
        kurs = new Direction[teile.size()];
        for (int i = 0; i < kurs.length; i++) kurs[i] = Direction.Plane.HORIZONTAL.getRandomDirection(l.random);
    }

    /** Das Muster haengt an der Scholle, nicht an der Welt: Es faehrt mit. */
    @Override
    protected BlockState platte(Teil n, BlockPos p) {
        int x = p.getX() - (int) Math.floor(n.mitte.x), z = p.getZ() - (int) Math.floor(n.mitte.z);
        boolean rand = n.weit(p) > 1.5 && (!n.felder.contains(p.north()) || !n.felder.contains(p.south()) || !n.felder.contains(p.east()) || !n.felder.contains(p.west()));
        int w = Math.floorMod(x * 7 + z * 13 + (x ^ z) * 5 + n.nr * 3, 10);
        // Sie glueht von innen nach aussen durch, je naeher das Schmelzen rueckt
        if (n.stand == Stand.WARNT && Math.floorMod(x * 31 + z * 17, 20) / 20.0 < n.uhr / (double) Math.max(1, n.warnung)) return MAGMA;
        if (rand) return (w < 6 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
        return (w < 6 ? Blocks.SMOOTH_BASALT : w < 9 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
    }

    /** Darunter ist sie heiss. Ganz unten bleibt Platz fuer die Lava. */
    @Nullable
    @Override
    protected BlockState stiel(Teil n, BlockPos p, int y) {
        return y < KIEL ? null : Math.floorMod(p.getX() * 5 + p.getZ() * 11, 4) == 0 ? MAGMA : Blocks.BLACKSTONE.defaultBlockState();
    }

    @Override
    public boolean stattEbene() {
        return true;
    }

    // ------------------------------------------------------------------ Treiben

    @Override
    protected void steht(ServerLevel l, Teil n, boolean kampf) {
        if (n.stand == Stand.WARNT) return;
        if (l.random.nextInt(12) == 0) {
            BlockPos p = n.felder.stream().skip(l.random.nextInt(n.felder.size())).findFirst().orElseThrow();
            l.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, o.getY() + OBEN, p.getZ() + 0.5, 1, 0.5, 0, 0.5, 0);
        }
        if (!kampf || !halle.flutSteht() || (t + n.nr * 7) % FAHRT != 0) return;
        // Mit ihm darauf liegt sie fest
        for (Entity e : l.getEntities((Entity) null, new AABB(BlockPos.containing(n.oben())).inflate(9, 6, 9), e -> e instanceof AufgabenBoss)) if (steht(e, n.felder) && Math.abs(e.getY() - n.oben().y) < 4) return;
        if (l.random.nextInt(12) == 0) kurs[n.nr] = Direction.Plane.HORIZONTAL.getRandomDirection(l.random);
        List<Direction> frei = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) if (passt(l, n, d)) frei.add(d);
        if (frei.isEmpty()) return;
        if (!frei.contains(kurs[n.nr])) kurs[n.nr] = frei.get(l.random.nextInt(frei.size()));
        fahre(l, n, kurs[n.nr]);
    }

    /** Liegt vor ihr freie Lava, mit Luft darueber und Abstand zu den anderen Schollen? */
    private boolean passt(ServerLevel l, Teil n, Direction d) {
        for (BlockPos p : n.felder) {
            BlockPos q = p.relative(d);
            if (Math.hypot(q.getX() - o.getX(), q.getZ() - o.getZ()) > WEIT) return false;
            for (Teil m : teile) if (m != n) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (m.felder.contains(q.offset(x, 0, z))) return false;
            if (n.felder.contains(q)) continue;
            if (!l.getFluidState(q.above(KIEL)).is(FluidTags.LAVA)) return false;
            for (int y = OBEN; y <= OBEN + LUFT; y++) if (!l.getBlockState(q.above(y)).isAir()) return false;
        }
        return true;
    }

    private void fahre(ServerLevel l, Teil n, Direction d) {
        List<Entity> mit = new ArrayList<>();
        AABB k = new AABB(n.oben(), n.oben()).inflate(8, 0, 8).expandTowards(0, 3, 0).expandTowards(0, -0.6, 0);
        for (Entity e : l.getEntities((Entity) null, k, Gebilde::faehrtMit)) if (steht(e, n.felder)) mit.add(e);
        Set<BlockPos> alt = n.felder, neu = new HashSet<>();
        for (BlockPos p : alt) neu.add(p.relative(d));
        n.felder = neu;
        n.mitte = n.mitte.add(d.getStepX(), 0, d.getStepZ());
        if (n.feld != null) n.feld = n.feld.relative(d);
        // Erst die neuen Felder, dann alle mitnehmen, dann die alten raeumen: So steht niemand im Leeren
        lege(l, n);
        for (Entity e : mit) setze(l, e, e.getX() + d.getStepX(), e.getY(), e.getZ() + d.getStepZ());
        for (BlockPos p : alt) if (!neu.contains(p)) {
            l.setBlock(p.above(OBEN), LUFTBLOCK, STILL);
            halle.lava(l, p.above(KIEL));
        }
    }

    private void lege(ServerLevel l, Teil n) {
        for (BlockPos p : n.felder) {
            l.setBlock(p.above(OBEN), platte(n, p), STILL);
            BlockState s = stiel(n, p, KIEL);
            if (s != null && l.getBlockState(p.above(KIEL)) != s) l.setBlock(p.above(KIEL), s, STILL);
        }
        legeFeld(l, n, OBEN);
    }

    // ------------------------------------------------------------------ Schmelzen und wieder auftauchen

    @Override
    protected void warnt(ServerLevel l, Teil n) {
        if (n.uhr % 10 != 1) return;
        lege(l, n);
        l.sendParticles(ParticleTypes.LAVA, n.mitte.x, o.getY() + OBEN + 1, n.mitte.z, 8, 2, 0.1, 2, 0);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3f, 0.4f + n.uhr / 200f);
    }

    /** Erst sackt sie bis an die Lava, dann ist sie weg. */
    @Override
    protected boolean sinkt(ServerLevel l, Teil n) {
        if (n.uhr == 1) {
            for (BlockPos p : n.felder) {
                l.setBlock(p.above(OBEN), LUFTBLOCK, STILL);
                l.setBlock(p.above(KIEL), MAGMA, STILL);
            }
            l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 5f, 0.5f);
        }
        if (n.uhr < 16) return false;
        for (BlockPos p : n.felder) halle.lava(l, p.above(KIEL));
        l.sendParticles(ParticleTypes.LARGE_SMOKE, n.mitte.x, o.getY() + OBEN + 0.3, n.mitte.z, 40, 2.5, 0.2, 2.5, 0.02);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 4f, 0.6f);
        return true;
    }

    @Override
    protected boolean waechst(ServerLevel l, Teil n) {
        if (!halle.flutSteht()) return super.waechst(l, n);
        if (n.uhr < 30) {
            if (n.uhr % 4 == 0) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), n.mitte.x, o.getY() + OBEN + 0.1, n.mitte.z, 20, 2.5, 0.1, 2.5, 0.05);
            return false;
        }
        n.hoch = OBEN;
        hebeAlle(l, n.felder, OBEN);
        // Beim Abkuehlen taucht sie so auf, wie sie unterging, nur wieder dunkel
        lege(l, n);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.BASALT_PLACE, SoundSource.HOSTILE, 4f, 0.5f);
        return true;
    }
}
