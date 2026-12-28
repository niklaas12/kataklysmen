package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.arena.Gebilde;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Phase 3 beim Urwuchs: Riesenblueten schieben sich an duennen Stielen aus dem Boden und entfalten sich oben, Wurzeln wachsen als Wege
 * dazwischen. Ab und zu welkt eine und sinkt zurueck.
 */
final class Blueten extends Gebilde {
    private static final BlockState INNEN = Blocks.PINK_WOOL.defaultBlockState(), AUSSEN = Blocks.MAGENTA_WOOL.defaultBlockState(), POLLEN = Blocks.YELLOW_WOOL.defaultBlockState(), WELK = Blocks.BROWN_WOOL.defaultBlockState(),
            STIEL = Blocks.MOSS_BLOCK.defaultBlockState(), HOLZ = Blocks.MANGROVE_WOOD.defaultBlockState(), LAUB = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), WURZEL = Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState();
    /** In so vielen Ticks je Ring geht die Bluete auf; so weit reichen die Blaetter ueber den Rand. */
    private static final int OEFFNEN = 8, RINGE = 3, BLAETTER = 6;

    Blueten(ServerLevel l, PlanArena a) {
        super(l, a);
    }

    @Override
    public int untergangTakt() {
        return 420;
    }

    /** Wie weit diese Stelle von der Mitte eines Blatts weg ist: 0 = Mitte, 1 = Luecke zwischen zweien. */
    private static double luecke(Teil n, double x, double z) {
        double w = Math.atan2(z - n.mitte.z, x - n.mitte.x) * BLAETTER / (Math.PI * 2) + n.nr * 0.3;
        return 2 * Math.abs(w - Math.round(w));
    }

    @Override
    protected BlockState platte(Teil n, BlockPos p) {
        if (n.stand == Stand.WARNT && Math.floorMod(p.getX() * 31 + p.getZ() * 17, 20) / 20.0 < n.uhr / (double) Math.max(1, n.warnung)) return WELK;
        double r = n.weit(p);
        return r < 1.3 ? POLLEN : r > 2.2 && luecke(n, p.getX() + 0.5, p.getZ() + 0.5) > 0.72 ? AUSSEN : INNEN;
    }

    @Override
    protected BlockState stiel(Teil n, BlockPos p, int y) {
        // Leicht geschwungen, unter der Bluete ein Kelch
        double x = p.getX() + 0.5 - n.mitte.x - 0.7 * Math.sin(y * 0.55 + n.nr), z = p.getZ() + 0.5 - n.mitte.z - 0.7 * Math.cos(y * 0.4 + n.nr);
        int unter = n.ziel - 1 - y;
        if (unter <= 1 && n.weit(p) < (unter <= 0 ? 3 : 2)) return LAUB;
        double r = Math.hypot(x, z);
        return r > 1.25 ? null : Math.floorMod(p.getX() * 7 + p.getZ() * 13 + y * 3, 4) == 0 ? HOLZ : STIEL;
    }

    /** Solange sie steht, gehen die Blaetter Ring fuer Ring auf. */
    @Override
    protected void steht(ServerLevel l, Teil n, boolean kampf) {
        if (n.stand != Stand.STEHT || n.uhr % OEFFNEN != 0 || n.uhr / OEFFNEN > RINGE) return;
        int ring = n.uhr / OEFFNEN;
        List<Vec3> plaetze = a.wichtigePlaetze();
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            BlockPos u = BlockPos.containing(n.mitte.x + x, o.getY(), n.mitte.z + z);
            if (n.felder.contains(u)) continue;
            double r = n.weit(u), l0 = luecke(n, u.getX() + 0.5, u.getZ() + 0.5), rand = 0;
            Vec3 aus = new Vec3(u.getX() + 0.5 - n.mitte.x, 0, u.getZ() + 0.5 - n.mitte.z).scale(1 / r);
            while (rand < 9 && n.felder.contains(BlockPos.containing(n.mitte.x + aus.x * (rand + 0.5), o.getY(), n.mitte.z + aus.z * (rand + 0.5)))) rand += 0.5;
            double ueber = r - rand;
            // Zur Spitze hin schmaler; die Spitzen biegen sich hoch
            if (ueber > ring || ueber <= ring - 1 || l0 > 1 - 0.27 * ueber) continue;
            ziere(l, n, u.above(n.ziel + (ueber > 2 ? 1 : 0)), l0 > 0.5 || ueber > 2 ? AUSSEN : INNEN, plaetze);
        }
        l.sendParticles(ParticleTypes.CHERRY_LEAVES, n.mitte.x, n.oben().y + 1.5, n.mitte.z, 30, 3, 0.8, 3, 0.02);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.BIG_DRIPLEAF_TILT_UP, SoundSource.HOSTILE, 4f, 0.5f);
    }

    @Override
    protected void alleOben(ServerLevel l) {
        bruecken.addAll(stege(l, 0.8, 1.2, (p, rand) -> rand ? WURZEL : HOLZ));
        l.playSound(null, o.above(6), SoundEvents.MANGROVE_ROOTS_PLACE, SoundSource.HOSTILE, 6f, 0.4f);
    }

    @Override
    protected void warnt(ServerLevel l, Teil n) {
        if (n.uhr % 10 != 0) return;
        for (BlockPos p : n.felder) if (platte(n, p) == WELK && n.feld != null && Math.max(Math.abs(p.getX() - n.feld.getX()), Math.abs(p.getZ() - n.feld.getZ())) > 1) l.setBlock(p.above(n.hoch), WELK, STILL);
        for (BlockPos p : n.zier) if (l.random.nextInt(4) == 0) l.setBlock(p, WELK, STILL);
        l.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, n.mitte.x, n.oben().y + 2, n.mitte.z, 20, 2.5, 0.5, 2.5, 0);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
    }
}
