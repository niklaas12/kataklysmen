package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Das Wrackfeld im Auge des Sturms (Abschnitt 17.3, Aufbau in gen/arena_sturmauge.py): ein losgerissener Hafenplatz, darueber
 * haengen Schiffsteile, eine Bruecke, ein Haus und ein Leuchtturm in der Luft. Eine Wand gibt es nicht: Wer ins Leere faellt oder
 * in den Sturm geraet, landet mit Schaden und Ladung wieder am Eingang. Innerhalb des Auges traegt der Wind, ein Fall von Ebene
 * zu Ebene tut nicht weh. In Phase 3 bricht die Mitte des Platzes weg ({@link #umbau}): Vier Schollen steigen auf und stehen um einen
 * Schacht, wer hineinfaellt, den wirft der Wind wieder hoch. Whitelist: Blitzableiter (Block-Tag).
 */
public class SturmaugeArena extends PlanArena {
    /** So weit vom Ursprung (x oder z) und so tief unter dem Platz beginnt der Sturm. */
    static final double RAND = 43, TIEF = 14;

    /** Die drei Stockwerke nach der Standhoehe ueber dem Ursprung. */
    public enum Stock {
        UNTEN, MITTE, OBEN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Auf welchem Stockwerk jemand steht, dessen Fuesse auf dieser Hoehe sind. */
    public Stock stock(double y) {
        double h = y - o.getY();
        return h < 5.5 ? Stock.UNTEN : h < 13 ? Stock.MITTE : Stock.OBEN;
    }

    public SturmaugeArena() {
        this(ArenaPlan.von("sturmauge"));
    }

    public SturmaugeArena(ArenaPlan plan) {
        super(plan);
    }

    /** Kleiner ebener Platz fuer die GameTests. */
    public static SturmaugeArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        List<BlockPos> boden = new ArrayList<>();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) boden.add(new BlockPos(x, 0, z));
        p.zonen().put("boden", boden);
        p.punkte().put("start", List.of(ort(0, 1, -r + 1)));
        p.punkte().put("mitte", List.of(ort(0, 1, 0)));
        p.punkte().put("auftritt", List.of(ort(0, 1, 0)));
        p.punkte().put("schwebe", List.of(ort(0, 2, 0), ort(2, 4, 2), ort(-2, 6, 0)));
        p.punkte().put("landung", List.of(ort(0, 1, 0)));
        p.punkte().put("arm", List.of(ort(4, 1, -3), ort(-4, 1, 3)));
        p.punkte().put("duese", List.of(ort(r - 1, 1, r - 1)));
        return new SturmaugeArena(p);
    }

    private static Vec3 ort(int x, int y, int z) {
        return new Vec3(x + 0.5, y, z + 0.5);
    }

    public void planen(BlockPos o) {
        this.o = o;
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        this.o = o;
        for (BlockPos p : zone("boden")) arena.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    /** Windsaeulen. */
    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.CLOUD;
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.BREEZE_SLIDE;
    }

    /** Im Auge traegt der Wind immer: Nur der Sturz ins Leere tut weh ({@link #absturz}). */
    @Override
    public boolean getragen(ServerPlayer p) {
        return true;
    }

    @Override
    public void tick(ServerLevel arena, BossFight f) {
        super.tick(arena, f);
        uhr++;
        if (umbau != null && umbau.tick(arena)) umbau = null;
        winde(arena, f);
        for (ServerPlayer p : Arena.spielerImSlot(arena, f)) {
            if (umgebaut && imSchacht(p)) auffangen(arena, p);
            if (draussen(p.position())) absturz(p);
        }
        eben.values().removeIf(t -> uhr - t > 100);
    }

    // ------------------------------------------------------------------ Wurfwinde

    /** Ein Aufwind auf Zeit, der auf eine bestimmte Stelle wirft. */
    public record Wurfwind(Vec3 ort, Vec3 ziel, Vec3 schwung, long bis) {}

    private final List<Wurfwind> winde = new ArrayList<>();
    private final Map<UUID, Long> eben = new HashMap<>();
    private long uhr;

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
        winde.add(new Wurfwind(ort, ziel, v, uhr + ticks));
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.BREEZE_INHALE, SoundSource.HOSTILE, 1.5f, 1.4f);
        return true;
    }

    private void winde(ServerLevel l, BossFight f) {
        winde.removeIf(w -> uhr > w.bis);
        for (Wurfwind w : winde) {
            if (uhr % 2 == 0) for (int i = 0; i < 3; i++) {
                double a = uhr * 0.35 + i * 2.1, r = 1.1 - i * 0.2;
                l.sendParticles(ParticleTypes.CLOUD, w.ort.x + Math.cos(a) * r, w.ort.y + 0.2, w.ort.z + Math.sin(a) * r, 0, w.schwung.x * 0.25, 0.8, w.schwung.z * 0.25, 0.55);
            }
            for (ServerPlayer p : Arena.spielerImSlot(l, f)) {
                double dy = p.getY() - w.ort.y;
                if (dy < -0.4 || dy > 1.3 || Math.hypot(p.getX() - w.ort.x, p.getZ() - w.ort.z) > WIND_R || p.isShiftKeyDown() || p.getAbilities().flying || uhr - eben.getOrDefault(p.getUUID(), -100L) < 20) continue;
                // Er steht nicht genau in der Mitte: von dort aus gerechnet landet er trotzdem auf der Stelle
                Vec3 v = wurfbahn(l, p.position(), w.ziel, p.onGround());
                wirf(l, p, v == null ? w.schwung : v);
            }
        }
    }

    public static final double WIND_R = 1.4;

    private void wirf(ServerLevel l, ServerPlayer p, Vec3 v) {
        eben.put(p.getUUID(), uhr);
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
    static Vec3 wurfbahn(ServerLevel l, Vec3 von, Vec3 nach, boolean amBoden) {
        double dy = nach.y - von.y;
        for (double mehr : new double[]{2, 3.5, 5, 7, 9.5}) {
            double vy = abwurf(Math.max(0, dy) + mehr);
            // Wie weit traegt ein Block Anfangstempo, bis er von oben wieder auf der Hoehe des Ziels ist?
            List<double[]> bahn = new ArrayList<>();
            double y = 0, w = vy, s = 0, h = 1;
            for (int t = 0; t < 160; t++) {
                y += w;
                s += h;
                h *= t == 0 && amBoden ? 0.6 * 0.91 : 0.91;
                w = (w - 0.08) * 0.98;
                bahn.add(new double[]{s, y});
                if (w < 0 && y <= dy) break;
            }
            double vx = (nach.x - von.x) / s, vz = (nach.z - von.z) / s;
            boolean frei = true;
            for (int i = 0; i < bahn.size() - 1 && frei; i++) {
                double[] a = i == 0 ? new double[2] : bahn.get(i - 1), b = bahn.get(i);
                // Kurz vor der Landung streift er die Kante nur
                if (von.y + b[1] < nach.y + 0.4 && i > bahn.size() - 4) continue;
                // Wie Vanilla bewegt: erst hoch oder runter, dann die laengere Seite, dann die andere. Auch ein Pfosten dazwischen zaehlt
                double x0 = von.x + vx * a[0], z0 = von.z + vz * a[0], dx = vx * (b[0] - a[0]), dz = vz * (b[0] - a[0]);
                AABB k = new AABB(x0 - 0.3, von.y + a[1] + 0.05, z0 - 0.3, x0 + 0.3, von.y + a[1] + 1.8, z0 + 0.3);
                AABB oben = k.move(0, b[1] - a[1], 0);
                boolean erstX = Math.abs(dx) >= Math.abs(dz);
                AABB seite = erstX ? oben.move(dx, 0, 0) : oben.move(0, 0, dz);
                frei = l.noCollision(k.minmax(oben)) && l.noCollision(oben.minmax(seite)) && l.noCollision(seite.minmax(oben.move(dx, 0, dz)));
            }
            if (frei) return new Vec3(vx, vy, vz);
        }
        return null;
    }

    // ------------------------------------------------------------------ Phase 3: Der Platz bricht

    /** So hoch ueber und so tief unter dem Platz gehoert etwas zu einer Scholle; darunter wird alles leer. Wie in gen/arena_sturmauge.py. */
    private static final int STAPEL = 8, UNTERSEITE = -4, GRUND = -16;
    private static final int BROECKELT = 14, STUFE = 4;
    private boolean umgebaut;
    @Nullable private Umbau umbau;
    /** Spalten des Kraters (x, z), y ist 0. */
    @Nullable private Set<BlockPos> krater;

    private boolean imKrater(double x, double z) {
        if (krater == null) krater = new HashSet<>(plan.zonen().getOrDefault("krater", List.of()));
        return krater.contains(BlockPos.containing(x - o.getX(), 0, z - o.getZ()));
    }

    /** Hat diese Arena Stockwerke, zwischen denen das Auge wechselt? Der kleine Testplatz nicht. */
    public boolean mitStockwerken() {
        return plan.punkte().containsKey("anlege_mitte");
    }

    public boolean umgebaut() {
        return umgebaut;
    }

    /** Dauer des Umbaus in Ticks. */
    public int umbauDauer() {
        return BROECKELT + STUFE * (int) plan.punkte().getOrDefault("insel", List.of()).stream().mapToDouble(p -> p.y - 1).max().orElse(0);
    }

    /** Beginnt den Umbau: Die Mitte broeckelt weg, die vier Schollen steigen mit allem, was auf ihnen steht. @return Zahl der Felder */
    public int umbau(ServerLevel l) {
        List<BlockPos> felder = zone("krater");
        if (umgebaut || felder.isEmpty()) return 0;
        umgebaut = true;
        umbau = new Umbau(l, felder);
        return felder.size();
    }

    private final class Umbau {
        final List<BlockPos> faellt = new ArrayList<>();
        final List<Scholle> schollen = new ArrayList<>();
        final int felder;
        int t;

        Umbau(ServerLevel l, List<BlockPos> alle) {
            Set<BlockPos> steigt = new HashSet<>();
            List<Vec3> ziel = plan.punkte().getOrDefault("insel", List.of());
            for (int i = 0; i < ziel.size(); i++) {
                List<BlockPos> z = zone("insel" + i);
                schollen.add(new Scholle(z, (int) Math.round(ziel.get(i).y) - 1));
                steigt.addAll(z);
            }
            for (BlockPos p : alle) if (!steigt.contains(p)) faellt.add(p);
            // Von innen nach aussen. Der Zufall steht vorher fest: Ein Vergleich, der jedes Mal anders ausfaellt, laesst sort() abbrechen
            Map<BlockPos, Double> rang = new HashMap<>();
            for (BlockPos p : faellt) rang.put(p, p.distSqr(o) + l.random.nextInt(60));
            faellt.sort(Comparator.comparingDouble(rang::get));
            felder = faellt.size();
            for (BlockPos p : steigt) for (int y = GRUND; y < UNTERSEITE; y++) leere(l, p.above(y));
        }

        /** @return true = fertig */
        boolean tick(ServerLevel l) {
            t++;
            for (int n = (felder + BROECKELT - 1) / BROECKELT; n > 0 && !faellt.isEmpty(); n--) {
                BlockPos p = faellt.remove(0);
                BlockState s = l.getBlockState(p);
                for (int y = STAPEL; y >= GRUND; y--) leere(l, p.above(y));
                if (n % 12 == 0 && !s.isAir()) EffektEntity.truemmer(l, Vec3.atCenterOf(p), 1, 0.3, s);
            }
            if (t % 6 == 0) l.playSound(null, o, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 5f, 0.5f);
            boolean fertig = faellt.isEmpty();
            if (t > BROECKELT / 2 && t % STUFE == 0) for (Scholle s : schollen) if (s.hoch < s.ziel) s.steige(l);
            for (Scholle s : schollen) fertig &= s.hoch >= s.ziel;
            if (fertig) {
                // Aufwinde von Insel zu Insel, erkennbar an ihrem Gitter
                for (Vec3 p : orte("duese3")) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                    l.setBlock(BlockPos.containing(p).offset(x, -1, z), (x != 0 && z != 0 ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Blocks.WAXED_WEATHERED_COPPER_GRATE).defaultBlockState(), STILL);
            }
            return fertig;
        }
    }

    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static void leere(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (!s.isAir() && !s.is(Blocks.BARRIER)) l.setBlock(p, Blocks.AIR.defaultBlockState(), STILL);
    }

    private static final class Scholle {
        final Set<BlockPos> felder;
        final int ziel;
        int hoch;

        Scholle(List<BlockPos> felder, int ziel) {
            this.felder = new HashSet<>(felder);
            this.ziel = ziel;
        }

        /** Einen Block hoeher, mit allen, die darauf stehen. */
        void steige(ServerLevel l) {
            AABB k = null;
            for (BlockPos p : felder) k = k == null ? new AABB(p) : k.minmax(new AABB(p));
            if (k == null) {
                hoch = ziel;
                return;
            }
            for (Entity e : l.getEntities((Entity) null, k.move(0, hoch, 0).expandTowards(0, STAPEL + 1, 0).inflate(0.3, 0.2, 0.3), e -> !e.noPhysics && !(e instanceof EffektEntity) && !e.isSpectator())) {
                if (!felder.contains(BlockPos.containing(e.getX(), 0, e.getZ()).atY(felder.iterator().next().getY()))) continue;
                if (e instanceof ServerPlayer p) p.teleportTo(l, p.getX(), p.getY() + 1, p.getZ(), RelativeMovement.ALL, p.getYRot(), p.getXRot());
                else e.setPos(e.getX(), e.getY() + 1, e.getZ());
                e.fallDistance = 0;
            }
            hoch++;
            for (BlockPos p : felder) {
                for (int y = STAPEL; y >= UNTERSEITE; y--) {
                    BlockState s = l.getBlockState(p.above(hoch - 1 + y));
                    BlockPos q = p.above(hoch + y);
                    if (l.getBlockState(q) != s) l.setBlock(q, s, STILL);
                }
                leere(l, p.above(hoch - 1 + UNTERSEITE));
            }
            if (hoch % 3 == 0) {
                Vec3 m = k.getCenter();
                l.sendParticles(ParticleTypes.CLOUD, m.x, m.y + hoch + UNTERSEITE, m.z, 30, 4, 0.3, 4, 0.05);
                l.playSound(null, m.x, m.y + hoch, m.z, SoundEvents.DEEPSLATE_STEP, SoundSource.HOSTILE, 4f, 0.5f);
            }
        }
    }

    /** Nach dem Umbau fallen die Orte im Krater weg, dafuer kommen die auf den Schollen dazu. */
    @Override
    public List<Vec3> orte(String name) {
        List<Vec3> l = super.orte(name);
        if (!umgebaut || name.endsWith("3")) return l;
        l.removeIf(p -> p.y - o.getY() <= STAPEL && imKrater(p.x, p.z));
        if (umbau == null) l.addAll(super.orte(name + "3"));
        return l;
    }

    private boolean imSchacht(ServerPlayer p) {
        return p.getY() < o.getY() - 5 && p.getDeltaMovement().y <= 0 && imKrater(p.getX(), p.getZ()) && uhr - eben.getOrDefault(p.getUUID(), -100L) >= 8;
    }

    /** Wer in den Schacht faellt, den wirft der Wind auf eine der Schollen; es kostet nur Ladung. */
    private void auffangen(ServerLevel l, ServerPlayer p) {
        List<Vec3> ziele = new ArrayList<>(super.orte("landung3"));
        Collections.shuffle(ziele, new Random(l.random.nextLong()));
        Vec3 v = null;
        // Solange die Schollen noch steigen, haelt ihn der Wind nur in der Schwebe
        for (int i = 0; umbau == null && v == null && i < ziele.size(); i++) v = wurfbahn(l, p.position(), ziele.get(i), false);
        if (v == null && umbau == null && !ziele.isEmpty()) {
            // Unter den Schollen gibt es selten eine freie Bahn: Dann traegt ihn der Wind aussen herum und laesst ihn ueber einer los
            Vec3 z = ziele.get(0);
            wirf(l, p, new Vec3(0, 0.9, 0));
            p.teleportTo(l, z.x, z.y + 2.5, z.z, p.getYRot(), p.getXRot());
            v = Vec3.ZERO;
        }
        wirf(l, p, v == null ? new Vec3(0, 0.9, 0) : v);
        BossFight f = Arena.kampf(p.level());
        if (v != null && (f == null || !f.istBesiegt())) Aufgeladen.laden(p, 0.5f);
    }

    /** Ausserhalb des Auges: zu tief oder zu weit weg. */
    public boolean draussen(Vec3 p) {
        return p.y < o.getY() - TIEF || Math.max(Math.abs(p.x - o.getX() - 0.5), Math.abs(p.z - o.getZ() - 0.5)) > RAND;
    }

    /** Absturz: zurueck an den Eingang, bis zum Sieg mit Schaden und Ladung. */
    public void absturz(ServerPlayer p) {
        BlockPos s = spawn(o);
        p.teleportTo(p.serverLevel(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.hurtMarked = true;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.istBesiegt()) return;
        p.hurt(p.damageSources().fall(), (float) (KataklysmenConfig.STURZ_SCHADEN.get() * Skalierung.stufeSchaden(f == null ? 0 : f.weltstufe())));
        Aufgeladen.laden(p, 0.5f);
    }
}
