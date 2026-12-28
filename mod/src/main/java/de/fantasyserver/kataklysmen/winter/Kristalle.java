package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.arena.Gebilde;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Phase 3 beim Winterherz: Riesige Eiskristalle wachsen aus dem Boden, dazwischen spannen sich Schneebruecken. Wer eine betritt, unter
 * dem bricht sie Stueck fuer Stueck weg, und nach einer Weile friert sie wieder zu.
 */
final class Kristalle extends Gebilde {
    private static final BlockState SCHNEE = Blocks.SNOW_BLOCK.defaultBlockState(), EIS = Blocks.PACKED_ICE.defaultBlockState(), BLAU = Blocks.BLUE_ICE.defaultBlockState();
    /** So lange haelt eine Bruecke unter jemandem, und so lange bleibt das Loch. */
    private static final int REISST = 30, OFFEN = 160;

    /** Was eine Stelle der Bruecke gerade tut: Tick des ersten Risses oder des Bruchs. */
    private static final class Stelle {
        final BlockState war;
        int seit;
        boolean offen;

        Stelle(BlockState war, int seit) {
            this.war = war;
            this.seit = seit;
        }
    }

    private final Map<BlockPos, Stelle> risse = new HashMap<>();

    Kristalle(ServerLevel l, PlanArena a) {
        super(l, a);
    }

    /** Oben liegt Schnee, auf dem man nicht rutscht, der Rand ist Eis. */
    @Override
    protected BlockState platte(Teil n, BlockPos p) {
        boolean rand = !n.felder.contains(p.north()) || !n.felder.contains(p.south()) || !n.felder.contains(p.east()) || !n.felder.contains(p.west());
        return rand && n.weit(p) > 1.5 ? (Math.floorMod(p.getX() * 3 + p.getZ() * 5, 4) == 0 ? BLAU : EIS) : SCHNEE;
    }

    /** Unten schlank, nach oben breiter, mit scharfen Kanten: sechseckig statt rund. */
    @Override
    protected BlockState stiel(Teil n, BlockPos p, int y) {
        double x = Math.abs(p.getX() + 0.5 - n.mitte.x), z = Math.abs(p.getZ() + 0.5 - n.mitte.z), sechs = Math.max(x * 0.87 + z * 0.5, z);
        double k = y / (double) n.ziel;
        if (sechs > 1.4 + 2.9 * k * k) return null;
        return sechs < 0.8 || Math.floorMod(p.getX() + p.getZ() * 2 + y, 7) == 0 ? BLAU : EIS;
    }

    @Override
    protected void fertig(ServerLevel l, Teil n) {
        List<Vec3> plaetze = a.wichtigePlaetze();
        // Kleine Kristalle schiessen schraeg aus Fuss und Rand
        for (int i = 0; i < 9; i++) {
            boolean unten = i >= 6;
            double w = Math.PI * 2 * i / (unten ? 3 : 6) + n.nr * 0.7, r = 0;
            Vec3 aus = new Vec3(Math.cos(w), 0, Math.sin(w));
            if (unten) r = 1.2;
            else while (r < 8 && n.felder.contains(BlockPos.containing(n.mitte.x + aus.x * (r + 0.5), o.getY(), n.mitte.z + aus.z * (r + 0.5)))) r += 0.5;
            Vec3 s = (unten ? n.mitte : n.oben().add(0, -2.5, 0)).add(aus.scale(r));
            double lang = unten ? 4 + i % 2 * 2 : 3.5 + (i * 5 + n.nr * 3) % 4;
            for (double k = 0; k < lang; k += 0.6) {
                BlockPos p = BlockPos.containing(s.add(aus.scale(k * (unten ? 0.7 : 0.45))).add(0, k, 0));
                ziere(l, n, p, k > lang - 1.4 ? BLAU : EIS, plaetze);
                if (k < lang * 0.5) ziere(l, n, BlockPos.containing(Vec3.atCenterOf(p).add(-aus.z, 0, aus.x)), EIS, plaetze);
            }
        }
        l.playSound(null, n.mitte.x, n.oben().y, n.mitte.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4f, 0.6f);
    }

    @Override
    protected void alleOben(ServerLevel l) {
        bruecken.addAll(stege(l, 1, 0.9, (p, rand) -> rand && Math.floorMod(p.getX() * 5 + p.getZ() * 3, 3) != 0 ? EIS : SCHNEE));
        for (BlockPos p : bruecken) if (l.random.nextInt(6) == 0) l.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 4, 0.4, 0.3, 0.4, 0.02);
        l.playSound(null, o.above(8), SoundEvents.GLASS_PLACE, SoundSource.HOSTILE, 6f, 0.4f);
    }

    @Override
    protected void tick(ServerLevel l, boolean kampf) {
        super.tick(l, kampf);
        if (bruecken.isEmpty()) return;
        if (kampf) for (ServerPlayer s : l.players()) {
            if (s.isSpectator() || !s.onGround()) continue;
            BlockPos u = BlockPos.containing(s.getX(), s.getY() - 0.3, s.getZ());
            for (BlockPos p : BlockPos.betweenClosed(u.offset(-1, 0, -1), u.offset(1, 0, 1)))
                if (bruecken.contains(p) && !risse.containsKey(p)) risse.put(p.immutable(), new Stelle(l.getBlockState(p), t + (p.equals(u) ? 0 : 4 + l.random.nextInt(8))));
        }
        for (Iterator<Map.Entry<BlockPos, Stelle>> i = risse.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<BlockPos, Stelle> e = i.next();
            BlockPos p = e.getKey();
            Stelle s = e.getValue();
            int alt = t - s.seit;
            if (!s.offen) {
                if (alt >= 0 && alt % 3 == 0 && alt < REISST) l.destroyBlockProgress(p.hashCode(), p, Math.min(9, alt * 10 / REISST));
                if (alt == 0) l.playSound(null, p, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 1.2f, 0.6f);
                if (alt < REISST) continue;
                l.destroyBlockProgress(p.hashCode(), p, -1);
                l.setBlock(p, Blocks.AIR.defaultBlockState(), STILL);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.war), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
                l.playSound(null, p, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.8f, 0.7f);
                s.offen = true;
                s.seit = t;
            } else if (alt >= OFFEN && l.getBlockState(p).isAir() && l.getEntities((net.minecraft.world.entity.Entity) null, new AABB(p).inflate(0.1)).isEmpty()) {
                l.setBlock(p, s.war, STILL);
                l.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.01);
                i.remove();
            }
        }
    }
}
