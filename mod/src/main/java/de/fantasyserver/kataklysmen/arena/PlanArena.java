package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        if (pfeiler == null) return out;
        // Was jetzt in einem Pfeiler laege, gibt es nicht mehr. Bliebe nichts uebrig, rutscht es auf die Spitze
        List<Vec3> uebrig = new ArrayList<>(out);
        uebrig.removeIf(q -> !pfeiler.heben(q).equals(q));
        if (uebrig.isEmpty()) out.replaceAll(pfeiler::heben);
        else out = uebrig;
        if (name.equals("landung") || name.equals(bossOrte())) out.addAll(orte("pfeiler"));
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
        windeFuehren(l, f);
        if (pfeiler != null) pfeiler.tick(l);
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
        eben.values().removeIf(t -> tick - t > 100);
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
        return geworfen.containsKey(p.getUUID()) || seitWurf(p) < 100;
    }

    // ------------------------------------------------------------------ Wurfwinde

    /** Ein Aufwind auf Zeit, der auf eine bestimmte Stelle wirft. */
    public record Wurfwind(Vec3 ort, Vec3 ziel, Vec3 schwung, long bis) {}

    private final List<Wurfwind> winde = new ArrayList<>();
    private final Map<UUID, Long> eben = new HashMap<>();

    public List<Wurfwind> wurfwinde() {
        return List.copyOf(winde);
    }

    public void windeWeg() {
        winde.clear();
    }

    /** Oeffnet einen Wurfwind. @return false = von hier fuehrt keine freie Bahn dorthin */
    public boolean wurfwind(ServerLevel l, Vec3 ort, Vec3 ziel, int ticks) {
        Vec3 v = wurfbahn(l, ort, ziel, true);
        if (v == null) return false;
        winde.add(new Wurfwind(ort, ziel, v, tick + ticks));
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 1.5f, 1.4f);
        return true;
    }

    private void windeFuehren(ServerLevel l, BossFight f) {
        winde.removeIf(w -> tick > w.bis);
        for (Wurfwind w : winde) {
            if (tick % 2 == 0) for (int i = 0; i < 3; i++) {
                double a = tick * 0.35 + i * 2.1, r = 1.1 - i * 0.2;
                l.sendParticles(aufwindPartikel(), w.ort.x + Math.cos(a) * r, w.ort.y + 0.2, w.ort.z + Math.sin(a) * r, 0, w.schwung.x * 0.25, 0.8, w.schwung.z * 0.25, 0.55);
            }
            for (ServerPlayer p : Arena.spielerImSlot(l, f)) {
                double dy = p.getY() - w.ort.y;
                boolean lava = Boden.lava(l, p.position());
                if (dy < (lava ? -1.2 : -0.4) || dy > 1.3 || Math.hypot(p.getX() - w.ort.x, p.getZ() - w.ort.z) > WIND_R || p.isShiftKeyDown() || p.getAbilities().flying || tick - eben.getOrDefault(p.getUUID(), -100L) < 20) continue;
                // Lava bremst den ersten Schwung: erst heraus, dann fliegen
                if (lava) p.teleportTo(l, p.getX(), w.ort.y, p.getZ(), RelativeMovement.ALL, p.getYRot(), p.getXRot());
                // Er steht nicht genau in der Mitte: von dort aus gerechnet landet er trotzdem auf der Stelle
                Vec3 v = wurfbahn(l, p.position(), w.ziel, p.onGround());
                wirf(l, p, v == null ? w.schwung : v);
            }
        }
    }

    public static final double WIND_R = 1.4;

    /** Ticks, seit ein Wurfwind diesen Spieler geworfen hat. */
    protected long seitWurf(ServerPlayer p) {
        return tick - eben.getOrDefault(p.getUUID(), -100L);
    }

    protected void wirf(ServerLevel l, ServerPlayer p, Vec3 v) {
        eben.put(p.getUUID(), tick);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.fallDistance = 0;
        l.sendParticles(ParticleTypes.GUST, p.getX(), p.getY() + 0.3, p.getZ(), 2, 0.3, 0.1, 0.3, 0);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.HOSTILE, 1.5f, 1f);
    }

    /**
     * Anfangsschwung, mit dem ein Spieler ohne eigenes Zutun auf {@code nach} landet (Schwerkraft, Luftwiderstand und Bodenreibung
     * von Vanilla), {@code null} = ueberall ist etwas im Weg.
     */
    @Nullable
    public static Vec3 wurfbahn(ServerLevel l, Vec3 von, Vec3 nach, boolean amBoden) {
        if (bremst(l, von.x, von.y, von.z)) return null;
        double dy = nach.y - von.y, glatt = l.getBlockState(BlockPos.containing(von.x, von.y - 0.5, von.z)).getBlock().getFriction();
        for (double mehr : new double[]{2, 3.5, 5, 7, 9.5}) {
            double vy = abwurf(Math.max(0, dy) + mehr);
            // Wie weit traegt ein Block Anfangstempo, bis er von oben wieder auf der Hoehe des Ziels ist?
            List<double[]> bahn = new ArrayList<>();
            double y = 0, w = vy, s = 0, h = 1;
            for (int t = 0; t < 160; t++) {
                y += w;
                s += h;
                h *= t == 0 && amBoden ? glatt * 0.91 : 0.91;
                w = (w - 0.08) * 0.98;
                bahn.add(new double[]{s, y});
                if (w < 0 && y <= dy) break;
            }
            double vx = (nach.x - von.x) / s, vz = (nach.z - von.z) / s;
            boolean frei = true;
            for (int i = 0; i < bahn.size() && frei; i++) {
                double[] a = i == 0 ? new double[2] : bahn.get(i - 1), b = bahn.get(i);
                // Wie Vanilla bewegt: erst hoch oder runter, dann die laengere Seite, dann die andere. Auch ein Pfosten dazwischen zaehlt
                double x0 = von.x + vx * a[0], z0 = von.z + vz * a[0], dx = vx * (b[0] - a[0]), dz = vz * (b[0] - a[0]);
                AABB k = new AABB(x0 - 0.3, von.y + a[1] + 0.001, z0 - 0.3, x0 + 0.3, von.y + a[1] + 1.8, z0 + 0.3);
                AABB oben = k.move(0, b[1] - a[1], 0);
                if (i == bahn.size() - 1) {
                    // Hier setzt er auf: Der Boden muss schon unter ihm sein, sonst prallt er an die Kante davor
                    frei = !l.noCollision(k.minmax(oben));
                    break;
                }
                boolean erstX = Math.abs(dx) >= Math.abs(dz);
                AABB seite = erstX ? oben.move(dx, 0, 0) : oben.move(0, 0, dz);
                frei = l.noCollision(k.minmax(oben)) && l.noCollision(oben.minmax(seite)) && l.noCollision(seite.minmax(oben.move(dx, 0, dz)))
                        && !bremst(l, von.x + vx * b[0], von.y + b[1], von.z + vz * b[0]);
            }
            if (frei) return new Vec3(vx, vy, vz);
        }
        return null;
    }

    /** Wer hier hindurchfliegt, verliert seinen Schwung: Ranken und Leitern (an den Fuessen), Spinnweben, Beeren, Pulverschnee und Fluessigkeit. */
    private static boolean bremst(ServerLevel l, double x, double y, double z) {
        if (l.getBlockState(BlockPos.containing(x, y, z)).is(BlockTags.CLIMBABLE)) return true;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(x - 0.3, y, z - 0.3), BlockPos.containing(x + 0.3, y + 1.8, z + 0.3))) {
            BlockState s = l.getBlockState(p);
            if (!s.getFluidState().isEmpty() || s.is(Blocks.COBWEB) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ Phase 3: Pfeiler brechen aus dem Boden

    private static final int PFEILER_TAKT = 3;
    @Nullable private Pfeiler pfeiler;

    /** Woraus die Pfeiler sind und was aus dem Boden dazwischen wird. */
    protected BlockState[] pfeilerBloecke() {
        return new BlockState[]{Blocks.STONE.defaultBlockState()};
    }

    protected BlockState[] bodenBloecke() {
        return pfeilerBloecke();
    }

    /** Name der Orte, an denen der Boss auftauchen kann: Nach dem Umbau gehoeren die Pfeiler dazu. */
    protected String bossOrte() {
        return "";
    }

    /** Die Orte des Bosses auf allen Ebenen. */
    public List<Vec3> bossPlaetze() {
        return orte(bossOrte());
    }

    /** Hat diese Arena Landeplaetze auf mehreren Ebenen? Die kleinen Testplaetze nicht. */
    public boolean mitEbenen() {
        return plan.punkte().containsKey("landung");
    }

    public boolean hatPfeiler() {
        return pfeiler != null;
    }

    public int pfeilerDauer() {
        return PFEILER_TAKT * (int) plan.punkte().getOrDefault("pfeiler", List.of()).stream().mapToDouble(p -> p.y - 1).max().orElse(0);
    }

    /** Beginnt den Umbau: Pfeiler wachsen mit allen, die auf ihnen stehen, der Boden dazwischen verdirbt. */
    public void pfeiler(ServerLevel l) {
        if (pfeiler == null && plan.punkte().containsKey("pfeiler")) pfeiler = new Pfeiler(l);
    }

    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final class Pfeiler {
        final List<Set<BlockPos>> felder = new ArrayList<>();
        final List<Vec3> spitzen = plan.punkte().get("pfeiler");
        final List<BlockPos> verdirbt = new ArrayList<>();
        final int jeTick;
        int t, hoch;

        Pfeiler(ServerLevel l) {
            Set<BlockPos> alle = new HashSet<>();
            for (int i = 0; i < spitzen.size(); i++) {
                felder.add(new HashSet<>(zone("pfeiler" + i)));
                alle.addAll(felder.get(i));
            }
            // In Flecken, von innen nach aussen
            for (BlockPos p : zone("flur")) if (!alle.contains(p) && Math.floorMod((p.getX() >> 1) * 73 + (p.getZ() >> 1) * 151 + ((p.getX() >> 2) * 31 ^ (p.getZ() >> 2) * 17), 100) < 48) verdirbt.add(p);
            verdirbt.sort(Comparator.comparingDouble(p -> p.distSqr(o)));
            jeTick = verdirbt.size() / 40 + 1;
        }

        void tick(ServerLevel l) {
            BlockState[] neu = bodenBloecke(), stein = pfeilerBloecke();
            for (int n = 0; n < jeTick && !verdirbt.isEmpty(); n++) {
                BlockPos p = verdirbt.remove(0);
                BlockState s = l.getBlockState(p);
                if (s.isCollisionShapeFullBlock(l, p) && !s.hasBlockEntity() && !s.is(Blocks.BARRIER)) l.setBlock(p, neu[l.random.nextInt(neu.length)], STILL);
            }
            if (++t % PFEILER_TAKT != 0 || t > 200) return;
            hoch++;
            for (int i = 0; i < felder.size(); i++) {
                hebeAlle(l, felder.get(i), Math.min(hoch, (int) spitzen.get(i).y - 1));
                if (hoch <= spitzen.get(i).y - 1) steige(l, felder.get(i), stein);
            }
        }

        /** Hebt alle auf den Pfeiler, die darauf stehen oder in ihm stecken, etwa ein Boss, der gerade dort landet. */
        void hebeAlle(ServerLevel l, Set<BlockPos> f, int bis) {
            AABB k = null;
            for (BlockPos p : f) k = k == null ? new AABB(p) : k.minmax(new AABB(p));
            if (k == null) return;
            double y = o.getY() + bis + 1;
            for (Entity e : l.getEntities((Entity) null, new AABB(k.minX, o.getY() + 0.9, k.minZ, k.maxX, y + 0.1, k.maxZ), e -> (!e.noPhysics || e instanceof AufgabenBoss) && !(e instanceof EffektEntity) && !e.isSpectator())) {
                // Auch wer nur mit dem Rand des Koerpers darueber steht, sonst steckt er danach im Pfeiler
                AABB b = e.getBoundingBox().deflate(0.05, 0, 0.05);
                boolean drauf = false;
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(b.minX, o.getY(), b.minZ), BlockPos.containing(b.maxX, o.getY(), b.maxZ))) drauf |= f.contains(p);
                if (!drauf || e.getY() >= y - 0.01 || e.getY() < o.getY() + 0.5 || e instanceof AufgabenBoss u && u.unterwegs()) continue;
                if (e instanceof ServerPlayer p) p.teleportTo(l, p.getX(), y, p.getZ(), RelativeMovement.ALL, p.getYRot(), p.getXRot());
                else e.setPos(e.getX(), y, e.getZ());
                e.fallDistance = 0;
            }
        }

        void steige(ServerLevel l, Set<BlockPos> f, BlockState[] stein) {
            for (BlockPos p : f) {
                BlockState oben = l.getBlockState(p.above(hoch - 1));
                l.setBlock(p.above(hoch), oben.isAir() ? stein[0] : oben.getBlock().getFriction() > 0.7f ? Blocks.SNOW_BLOCK.defaultBlockState() : oben, STILL);
                l.setBlock(p.above(hoch - 1), stein[Math.floorMod(p.getX() * 7 + p.getZ() * 13 + hoch * 5 + (p.getX() ^ hoch), stein.length)], STILL);
            }
            if (hoch % 2 == 0) {
                Vec3 m = Vec3.atCenterOf(f.iterator().next());
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stein[0]), m.x, o.getY() + 1.2, m.z, 40, 3, 0.2, 3, 0.1);
                l.playSound(null, m.x, m.y + hoch, m.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
            }
        }

        /** Dieselbe Stelle, oder die Spitze des Pfeilers, in dem sie jetzt laege. */
        Vec3 heben(Vec3 q) {
            if (q.y < o.getY() - 0.5) return q;
            BlockPos u = BlockPos.containing(q.x, o.getY(), q.z);
            for (int i = 0; i < felder.size(); i++) {
                double y = o.getY() + spitzen.get(i).y;
                if (q.y < y && felder.get(i).contains(u)) return new Vec3(q.x, y, q.z);
            }
            return q;
        }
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
