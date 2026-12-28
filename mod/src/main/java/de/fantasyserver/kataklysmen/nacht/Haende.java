package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.arena.Gebilde;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Phase 3 beim Lichtschlinger: Aus dem Nebel greifen riesige Schattenhaende. Man steht auf der offenen Handflaeche, und von Zeit zu
 * Zeit schliesst sich eine: Erst kruemmen sich die Finger, dann zieht sie alles hinab, was noch darauf ist.
 */
final class Haende extends Gebilde {
    private static final BlockState HAUT = Blocks.BLACK_CONCRETE.defaultBlockState(), KNOCHEN = Blocks.DEEPSLATE.defaultBlockState(), ADER = Blocks.SCULK.defaultBlockState(), KRALLE = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    /** Finger: Richtung (Grad, von der Hand aus), Laenge. Der erste ist der Daumen. */
    private static final double[][] FINGER = {{-100, 5}, {-38, 7}, {-11, 8}, {15, 8}, {42, 6.5}};

    Haende(ServerLevel l, PlanArena a) {
        super(l, a);
    }

    @Override
    public int untergangTakt() {
        return 320;
    }

    /** Wohin die Finger zeigen, jede Hand anders. */
    private double dreht(Teil n) {
        // Zur Mitte der Halle hin offen
        return Math.toDegrees(Math.atan2(n.mitte.z - o.getZ(), n.mitte.x - o.getX())) + 25 * (n.nr % 3 - 1);
    }

    @Override
    protected BlockState platte(Teil n, BlockPos p) {
        // Falten der Handflaeche leuchten schwach
        double w = Math.toRadians(dreht(n)), x = p.getX() + 0.5 - n.mitte.x, z = p.getZ() + 0.5 - n.mitte.z;
        double laengs = x * Math.cos(w) + z * Math.sin(w), quer = z * Math.cos(w) - x * Math.sin(w);
        if (Math.abs(laengs - 0.9 - 0.35 * Math.sin(quer * 0.9)) < 0.5 || Math.abs(quer + 1.6 - 0.25 * laengs) < 0.5 && laengs < 0.9) return ADER;
        // Der hellere Rand zeigt auch im Dunkeln, wo sie aufhoert
        boolean rand = n.weit(p) > 1.5 && (!n.felder.contains(p.north()) || !n.felder.contains(p.south()) || !n.felder.contains(p.east()) || !n.felder.contains(p.west()));
        return rand || Math.floorMod(p.getX() * 7 + p.getZ() * 13 + (p.getX() ^ p.getZ()), 5) == 0 ? KNOCHEN : HAUT;
    }

    /** Ein duenner Arm, der oben in den Handballen uebergeht. */
    @Override
    protected BlockState stiel(Teil n, BlockPos p, int y) {
        int unter = n.ziel - 1 - y;
        double r = 1.7 + (unter <= 0 ? 2 : unter == 1 ? 1 : 0) + 0.35 * Math.sin(y * 0.9 + n.nr);
        if (n.weit(p) > r) return null;
        int h = Math.floorMod(p.getX() * 7 + p.getZ() * 13 + y * 5 + (p.getX() ^ y), 9);
        return h == 0 ? ADER : h < 3 ? KNOCHEN : HAUT;
    }

    @Override
    protected void fertig(ServerLevel l, Teil n) {
        finger(l, n, 0);
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 3f, 0.5f);
    }

    /** @param zu 0 = offen, 1 = geschlossen */
    private void finger(ServerLevel l, Teil n, double zu) {
        zierWeg(l, n);
        List<Vec3> plaetze = zu > 0 ? List.of() : a.wichtigePlaetze();
        for (double[] f : FINGER) {
            double w = Math.toRadians(dreht(n) + f[0]);
            Vec3 aus = new Vec3(Math.cos(w), 0, Math.sin(w));
            double r = 0;
            while (r < 8 && n.felder.contains(BlockPos.containing(n.mitte.x + aus.x * (r + 0.5), o.getY(), n.mitte.z + aus.z * (r + 0.5)))) r += 0.5;
            // Glied fuer Glied: Die Neigung waechst von flach nach aussen bis ueber die Hand
            Vec3 s = n.oben().add(aus.scale(r + 0.3)).add(0, -0.5, 0);
            for (double k = 0; k < f[1]; k += 0.5) {
                double neigung = Math.toRadians(20 + (75 + 95 * zu) * Math.min(1, k / 4.5));
                s = s.add(aus.scale(0.5 * Math.cos(neigung))).add(0, 0.5 * Math.sin(neigung), 0);
                BlockPos p = BlockPos.containing(s);
                boolean spitze = k >= f[1] - 1;
                ziere(l, n, p, spitze ? KRALLE : Math.floorMod((int) (k * 2) + n.nr, 5) == 3 ? KNOCHEN : HAUT, plaetze);
                // Unten sind die Finger dicker
                if (k < f[1] * 0.45) ziere(l, n, BlockPos.containing(s.add(-aus.z * 0.8, 0, aus.x * 0.8)), HAUT, plaetze);
            }
        }
    }

    @Override
    protected void warnt(ServerLevel l, Teil n) {
        if (n.uhr % 5 == 0) l.sendParticles(ParticleTypes.SCULK_SOUL, n.mitte.x, n.oben().y + 0.3, n.mitte.z, 10, 2.2, 0.2, 2.2, 0.03);
        int stufen = 5, je = Math.max(1, n.warnung / stufen);
        if (n.uhr % je != 0) return;
        finger(l, n, Math.min(1, n.uhr / je / (double) stufen));
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.WARDEN_TENDRIL_CLICKS, SoundSource.HOSTILE, 4f, 0.5f);
    }

    /** Schneller als sie kam: Sie reisst alles mit nach unten. */
    @Override
    protected boolean sinkt(ServerLevel l, Teil n) {
        if (n.uhr == 1) {
            zierWeg(l, n);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, n.mitte.x, n.oben().y + 1, n.mitte.z, 60, 2.5, 1.5, 2.5, 0.03);
            l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3f, 0.7f);
        }
        if (n.uhr % 2 == 0) senke(l, n);
        return n.hoch <= 0;
    }
}
