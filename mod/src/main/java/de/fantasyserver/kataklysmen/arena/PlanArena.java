package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;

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
        if (pfeiler != null) pfeiler.tick(l);
        // Ein Lauf darf am Ende neue anstossen
        for (Lauf u : List.copyOf(laeufe)) if (u.tick(l)) {
            laeufe.remove(u);
            bahnenPruefen(l);
        }
        if (!laeufe.isEmpty() && tick % 8 == 0) bahnenPruefen(l);
        List<Vec3> d = orte("duese");
        geladeneFuehren(l, f);
        // Ein geladenes Feld wirft auf sein Ziel, nicht nur nach oben
        d.removeIf(q -> geladenes(q) != null);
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

    // ------------------------------------------------------------------ Geladene Sprungfelder

    /** Ein Sprungfeld, das staerker wirft als sonst: genau auf eine Stelle einer anderen Ebene. Ohne freie Bahn traegt es dorthin, dann ist der Schwung null. */
    public record Wurf(Vec3 ort, Vec3 ziel, Vec3 schwung) {
        public boolean traegt() {
            return schwung.equals(Vec3.ZERO);
        }
    }

    /** Bei diesem Feld sind so viele Bahnen schon geprueft. */
    private final Map<Vec3, Integer> geprueft = new HashMap<>();
    private final List<Wurf> geladene = new ArrayList<>();
    private final Map<UUID, Long> eben = new HashMap<>();
    private int naechstesFeld;

    /** So weit wirft ein geladenes Feld hoechstens; so viele Bahnen prueft es je Tick. */
    private static final double WURF_WEIT = 46;
    private static final int BAHNEN = 10;

    public List<Wurf> geladeneFelder() {
        return List.copyOf(geladene);
    }

    @Nullable
    private Wurf geladenes(Vec3 feld) {
        for (Wurf w : geladene) if (w.ort.distanceToSqr(feld) < 0.01) return w;
        return null;
    }

    public void felderEntladen() {
        geladene.clear();
        geprueft.clear();
    }

    /** Werfen die Sprungfelder nicht alle zum Boss, sondern verteilt ueber die Arena? */
    public boolean verteilt() {
        return false;
    }

    /** Er steht jetzt woanders: Felder, die mitten zu ihm werfen wuerden, suchen sich ein neues Ziel. */
    public void felderMeiden(Vec3 boss, double weit) {
        geladene.removeIf(w -> w.ziel.distanceTo(boss) < weit);
    }

    /** Die Arena hat sich veraendert: Ein Feld, dessen Bahn jetzt verstellt ist, sucht sich eine neue. */
    protected void bahnenPruefen(ServerLevel l) {
        for (Wurf w : List.copyOf(geladene)) {
            Vec3 v = w.traegt() ? w.schwung : wurfbahn(l, w.ort, w.ziel, true);
            if (w.schwung.equals(v)) continue;
            geladene.remove(w);
            if (v != null) geladene.add(new Wurf(w.ort, w.ziel, v));
        }
    }

    /** Alle Sprungfelder, auch die kleinen auf Inseln und Pfeilern: Die ruhen, bis jemand sie braucht. */
    public List<Vec3> sprungfelder() {
        List<Vec3> r = orte("duese");
        r.addAll(orte("ruhefeld"));
        if (pfeiler != null) r.addAll(pfeiler.felderOben());
        return r;
    }

    /**
     * Einmal je Tick, solange Ebenen gesperrt sind: Jedes Sprungfeld auf ihnen bekommt ein Ziel auf einer sicheren Ebene, eines nach dem anderen.
     * @param gesperrt gilt fuer Stellen, von denen man weg muss
     * @param rang     je kleiner, desto lieber wirft das Feld (erster Wert) auf diese Stelle (zweiter)
     */
    public void felderLaden(ServerLevel l, Predicate<Vec3> gesperrt, ToDoubleBiFunction<Vec3, Vec3> rang) {
        List<Vec3> felder = sprungfelder();
        geladene.removeIf(w -> !gesperrt.test(w.ort) || gesperrt.test(w.ziel) || !felder.contains(w.ort) || tick % 10 == 0 && !traegt(l, w.ziel));
        List<Vec3> offen = new ArrayList<>(felder);
        offen.removeIf(q -> !gesperrt.test(q) || geladenes(q) != null || !traegt(l, q));
        if (offen.isEmpty()) return;
        Vec3 q = offen.get(naechstesFeld++ % offen.size());
        List<Vec3> ziele = new ArrayList<>(orte("landung"));
        ziele.addAll(orte("arm"));
        ziele.removeIf(z -> gesperrt.test(z) || Math.hypot(z.x - q.x, z.z - q.z) < 2.5 || Math.hypot(z.x - q.x, z.z - q.z) > WURF_WEIT
                || felder.stream().anyMatch(x -> x.distanceTo(z) < 1.9) || !traegt(l, z));
        if (ziele.isEmpty()) return;
        ziele.sort(Comparator.comparingDouble(z -> rang.applyAsDouble(q, z)));
        // Bahnen zu pruefen kostet Zeit: je Tick nur einige, beim naechsten Mal geht es dort weiter
        int ab = geprueft.getOrDefault(q, 0);
        if (ab >= ziele.size()) {
            // In einer Hoehle oder unter einer Decke gibt es keine freie Bahn. Ein Feld, das nichts tut, waere eine Falle
            geladene.add(new Wurf(q, ziele.get(0), Vec3.ZERO));
            geprueft.remove(q);
            return;
        }
        for (int i = ab; i < Math.min(ab + BAHNEN, ziele.size()); i++) {
            Vec3 v = wurfbahn(l, q, ziele.get(i), true);
            if (v == null) continue;
            geladene.add(new Wurf(q, ziele.get(i), v));
            geprueft.remove(q);
            l.playSound(null, q.x, q.y, q.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 2f, 1.4f);
            return;
        }
        geprueft.put(q, ab + BAHNEN);
    }

    /** Kann man hier stehen? Lava zaehlt nicht. */
    private static boolean traegt(ServerLevel l, Vec3 q) {
        return !Boden.lava(l, q) && !Double.isNaN(Boden.unter(l, q.x, q.y + 0.5, q.z, 1));
    }

    private static final ParticleOptions GELADEN = new DustParticleOptions(new Vector3f(0.35f, 1f, 0.45f), 2.2f);

    private void geladeneFuehren(ServerLevel l, BossFight f) {
        if (geladene.isEmpty()) return;
        List<ServerPlayer> alle = Arena.spielerImSlot(l, f);
        for (Wurf w : geladene) {
            // Ein hoher Strahl, damit man das Feld auch ueber die halbe Arena sieht
            if (tick % 2 == 0) for (ServerPlayer p : alle) {
                l.sendParticles(p, aufwindPartikel(), true, w.ort.x, w.ort.y + 0.2, w.ort.z, 0, 0, 1, 0, 0.9);
                l.sendParticles(p, GELADEN, true, w.ort.x, w.ort.y + 0.5 + tick * 0.6 % 9, w.ort.z, 2, 0.35, 0.4, 0.35, 0);
            }
            for (ServerPlayer p : alle) {
                double dy = p.getY() - w.ort.y;
                if (dy < -0.4 || dy > 1.3 || Math.hypot(p.getX() - w.ort.x, p.getZ() - w.ort.z) > FELD_R || p.isShiftKeyDown() || p.getAbilities().flying || tick - eben.getOrDefault(p.getUUID(), -100L) < 20) continue;
                // Er steht nicht genau in der Mitte: von dort aus gerechnet landet er trotzdem auf der Stelle
                Vec3 v = w.traegt() ? null : wurfbahn(l, p.position(), w.ziel, p.onGround());
                if (w.traegt()) {
                    l.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
                    p.teleportTo(l, w.ziel.x, w.ziel.y + 1.2, w.ziel.z, RelativeMovement.ALL, p.getYRot(), p.getXRot());
                }
                wirf(l, p, v == null ? w.schwung : v);
            }
        }
    }

    public static final double FELD_R = 1.4;

    /** Ticks, seit ein Sprungfeld diesen Spieler geworfen hat. */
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
     * Der Weg aus der Lava: von ihrer Oberflaeche auf den naechsten trockenen Platz, fuer den {@code gut} gilt. Ist dort alles verbaut
     * (unter einer Buehne), traegt sie ihn erst ein paar Bloecke weit ins Freie.
     * {@code null} = keine freie Bahn.
     */
    @Nullable
    public Wurf auswurf(ServerLevel l, Vec3 in, Predicate<Vec3> gut) {
        Vec3 hier = oberflaeche(l, in);
        List<Vec3> ziele = trocken(l, hier, gut);
        for (int i = -1; i < 24; i++) {
            Vec3 ab = i < 0 ? hier : hier.add(Vec3.directionFromRotation(0, i % 8 * 45).scale(3 + i / 8 * 3));
            if (i >= 0 && !treibt(l, hier, ab)) continue;
            for (Vec3 z : ziele.subList(0, Math.min(i < 0 ? 20 : 6, ziele.size()))) {
                Vec3 v = Math.hypot(z.x - ab.x, z.z - ab.z) < 1.5 ? null : wurfbahn(l, ab, z, false);
                if (v != null) return new Wurf(ab, z, v);
            }
        }
        return null;
    }

    /** Fuehrt an der Oberflaeche der Lava ein gerader, freier Weg von hier nach dort? */
    private static boolean treibt(ServerLevel l, Vec3 von, Vec3 nach) {
        int n = (int) Math.ceil(von.distanceTo(nach) * 2);
        for (int i = 1; i <= n; i++) {
            Vec3 q = von.lerp(nach, i / (double) n);
            if (!Boden.lava(l, q) || !l.noCollision(new AABB(q.x - 0.3, q.y, q.z - 0.3, q.x + 0.3, q.y + 1.8, q.z + 0.3))) return false;
        }
        return true;
    }

    /** Wirft einen Spieler aus der Lava. @param notfalls ohne freie Bahn wird er auf den naechsten Platz gesetzt. @return false = er steckt noch */
    public boolean ausLava(ServerLevel l, ServerPlayer p, Predicate<Vec3> gut, boolean notfalls) {
        Wurf w = auswurf(l, p.position(), gut);
        List<Vec3> ziele = w != null || !notfalls ? List.of() : trocken(l, p.position(), gut);
        if (w == null && ziele.isEmpty()) return false;
        Vec3 ab = w == null ? ziele.get(0) : w.ort;
        l.sendParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 0.8, p.getZ(), 14, 0.4, 0.2, 0.4, 0);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LAVA_POP, SoundSource.HOSTILE, 2f, 0.6f);
        p.teleportTo(l, ab.x, ab.y, ab.z, RelativeMovement.ALL, p.getYRot(), p.getXRot());
        wirf(l, p, w == null ? Vec3.ZERO : w.schwung);
        return true;
    }

    /** Trockene Landeplaetze, die naechsten zuerst. */
    private List<Vec3> trocken(ServerLevel l, Vec3 ab, Predicate<Vec3> gut) {
        List<Vec3> ziele = new ArrayList<>(orte("landung"));
        if (ziele.isEmpty()) ziele.addAll(bossPlaetze());
        ziele.removeIf(z -> Math.hypot(z.x - ab.x, z.z - ab.z) < 1.5 || Boden.lava(l, z) || Double.isNaN(Boden.unter(l, z.x, z.y + 0.5, z.z, 1)) || !gut.test(z));
        ziele.sort(Comparator.comparingDouble(z -> z.distanceTo(ab)));
        return ziele;
    }

    private static Vec3 oberflaeche(ServerLevel l, Vec3 in) {
        BlockPos p = BlockPos.containing(in);
        if (!l.getFluidState(p).is(FluidTags.LAVA)) p = p.below();
        for (int i = 0; i < 6 && l.getFluidState(p.above()).is(FluidTags.LAVA); i++) p = p.above();
        return new Vec3(in.x, p.getY() + 1.05, in.z);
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
        /** Je Pfeiler ein Sprungfeld nah am Rand. */
        final List<BlockPos> oben = new ArrayList<>();
        final BlockState[] feld = new BlockState[9];

        Pfeiler(ServerLevel l) {
            Set<BlockPos> alle = new HashSet<>();
            for (int i = 0; i < spitzen.size(); i++) {
                felder.add(new HashSet<>(zone("pfeiler" + i)));
                alle.addAll(felder.get(i));
            }
            // In Flecken, von innen nach aussen
            for (BlockPos p : zone("flur")) if (!alle.contains(p) && Math.floorMod((p.getX() >> 1) * 73 + (p.getZ() >> 1) * 151 + ((p.getX() >> 2) * 31 ^ (p.getZ() >> 2) * 17), 100) < 48) verdirbt.add(p);
            List<Vec3> duesen = orte("duese");
            verdirbt.removeIf(p -> duesen.stream().anyMatch(q -> Math.abs(q.x - p.getX() - 0.5) < 2 && Math.abs(q.z - p.getZ() - 0.5) < 2 && Math.abs(q.y - p.getY() - 1) < 1));
            verdirbt.sort(Comparator.comparingDouble(p -> p.distSqr(o)));
            for (int i = 0; i < spitzen.size() && !duesen.isEmpty(); i++) {
                // Von der Mitte weg, denn dort landet man und dort steht der Boss
                BlockPos m = BlockPos.containing(spitzen.get(i)).atY(0).offset(o), wahl = null;
                double bester = 0;
                for (BlockPos p : felder.get(i)) {
                    double d = Math.sqrt(p.distSqr(m));
                    int n = 0;
                    for (int k = 0; k < 9; k++) if (felder.get(i).contains(p.offset(k / 3 - 1, 0, k % 3 - 1))) n++;
                    double w = n * 2 - Math.abs(d - 2.6) * 3;
                    if (d >= 1.95 && (wahl == null || w > bester)) {
                        wahl = p;
                        bester = w;
                    }
                }
                if (wahl != null) oben.add(wahl.immutable());
            }
            if (!duesen.isEmpty()) for (int k = 0; k < 9; k++) feld[k] = l.getBlockState(BlockPos.containing(duesen.get(0)).offset(k / 3 - 1, -1, k % 3 - 1));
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
                if (hoch == (int) spitzen.get(i).y - 1 && i < oben.size())
                    for (int k = 0; k < 9; k++) {
                        BlockPos p = oben.get(i).offset(k / 3 - 1, 0, k % 3 - 1);
                        if (felder.get(i).contains(p) && (k == 4 || Math.sqrt(p.distSqr(BlockPos.containing(spitzen.get(i)).atY(0).offset(o))) > 1.2)) l.setBlock(p.above(hoch), feld[k], STILL);
                    }
            }
        }

        List<Vec3> felderOben() {
            List<Vec3> r = new ArrayList<>();
            for (int i = 0; i < oben.size(); i++) if (hoch >= spitzen.get(i).y - 1) r.add(Vec3.atBottomCenterOf(oben.get(i).above((int) spitzen.get(i).y)));
            return r;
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

    // ------------------------------------------------------------------ Grosser Umbau ab Phase 2, im Stil des Pulssturms

    /**
     * Phase 2 oder 3 hat begonnen (in Phase 3 stehen die Pfeiler schon): Jede Arena veraendert sich auf ihre Art, zuerst nur zum Teil.
     * Die Plaetze und Sprungfelder der sicheren Ebenen bleiben dabei begehbar.
     */
    public void umbau(ServerLevel l, int phase) {}

    /** Laeuft der grosse Umbau gerade? */
    public boolean bautUm() {
        return !laeufe.isEmpty();
    }

    protected interface Spalte {
        void spalte(ServerLevel l, int x, int z);
    }

    private final List<Lauf> laeufe = new ArrayList<>();

    /** Geht ueber die Arena hinweg, Spalte fuer Spalte in der Reihenfolge von {@code rang}, ueber viele Ticks verteilt. */
    private static final class Lauf {
        final List<BlockPos> spalten;
        final Spalte was;
        final Runnable fertig;
        final double jeTick;
        int naechste;
        double t;

        Lauf(List<BlockPos> spalten, int warten, int dauer, Spalte was, Runnable fertig) {
            this.spalten = spalten;
            this.was = was;
            this.fertig = fertig;
            jeTick = spalten.size() / (double) Math.max(1, dauer);
            t = -warten;
        }

        boolean tick(ServerLevel l) {
            if (++t <= 0) return false;
            for (int bis = (int) Math.min(spalten.size(), Math.ceil(t * jeTick)); naechste < bis; naechste++) was.spalte(l, spalten.get(naechste).getX(), spalten.get(naechste).getZ());
            if (naechste < spalten.size()) return false;
            fertig.run();
            return true;
        }
    }

    /** Koordinaten gemessen vom Ursprung. @param rang kleine Werte zuerst, {@code NaN} = diese Spalte nicht */
    protected void durchlaufe(int weit, int warten, int dauer, java.util.function.ToDoubleFunction<BlockPos> rang, Spalte was, Runnable fertig) {
        record Platz(BlockPos p, double rang) {}
        List<Platz> r = new ArrayList<>();
        for (int x = -weit; x <= weit; x++) for (int z = -weit; z <= weit; z++) {
            BlockPos p = new BlockPos(x, 0, z);
            double w = rang.applyAsDouble(p);
            if (!Double.isNaN(w)) r.add(new Platz(p, w));
        }
        r.sort(Comparator.comparingDouble(Platz::rang));
        laeufe.add(new Lauf(r.stream().map(Platz::p).toList(), warten, dauer, was, fertig));
    }

    /** Zufall in Flecken von rund vier Bloecken (0-1), fuer dieselbe Stelle immer gleich. */
    protected static double fleck(int x, int y, int z) {
        double sx = x / 4.0, sz = z / 4.0;
        int ix = net.minecraft.util.Mth.floor(sx), iz = net.minecraft.util.Mth.floor(sz), iy = Math.floorDiv(y, 4);
        double fx = net.minecraft.util.Mth.smoothstep(sx - ix), fz = net.minecraft.util.Mth.smoothstep(sz - iz);
        return net.minecraft.util.Mth.lerp2(fx, fz, zufall(ix, iy, iz), zufall(ix + 1, iy, iz), zufall(ix, iy, iz + 1), zufall(ix + 1, iy, iz + 1));
    }

    protected static double zufall(int x, int y, int z) {
        long h = x * 341873128712L + y * 42317861L + z * 132897987541L;
        h = (h ^ h >>> 21) * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
        return (h >>> 40) / (double) (1 << 24);
    }

    /** Alle Stellen, an denen jemand landet, steht oder geworfen wird. */
    protected List<Vec3> wichtigePlaetze() {
        List<Vec3> r = new ArrayList<>(sprungfelder());
        for (String s : new String[]{"start", "landung", "arm", "pfeiler", "auftritt", bossOrte()}) r.addAll(orte(s));
        return r;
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
