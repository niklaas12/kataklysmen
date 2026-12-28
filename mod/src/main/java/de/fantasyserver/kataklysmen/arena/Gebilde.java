package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Was in Phase 3 aus dem verdorbenen Boden kommt und worauf man dann kaempft, bei jedem Boss etwas anderes: treibende Schollen,
 * Eiskristalle, Schattenhaende, Riesenblueten. Gemeinsam ist, dass jeder Teil mit allen aufsteigt, die auf ihm stehen, ein immer
 * waches Sprungfeld traegt und im Kampf nach einer Warnung untergeht und spaeter wiederkommt.
 * Die Plaetze (Orte und Zonen {@code pfeiler}) sucht gen/pfeiler.py: Ueber ihnen ist alles frei.
 */
public abstract class Gebilde {
    protected static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** So viele Ticks je Block nach oben, und so lange bleibt ein untergegangener Teil weg. */
    protected static final int TAKT = 3, WEG = 200;

    public enum Stand { WAECHST, STEHT, WARNT, SINKT, UNTEN }

    /** Ein Teil. Die Felder liegen auf der Hoehe des Hallenbodens. */
    protected static class Teil {
        public final int nr, ziel;
        /** Mitte auf Standhoehe des Bodens. */
        public Vec3 mitte;
        public Set<BlockPos> felder;
        /** Feld des Sprungfelds, {@code null} = keins. */
        @Nullable public BlockPos feld;
        public int hoch;
        public Stand stand = Stand.WAECHST;
        /** Ticks in diesem Zustand, und beim Warnen, so viele sind es im Ganzen. */
        public int uhr, warnung;
        /** Alles, was nach dem Aufstieg dazukam: Finger, Blaetter, Kristalle. */
        public final Set<BlockPos> zier = new LinkedHashSet<>();

        Teil(int nr, int ziel, Vec3 mitte, Set<BlockPos> felder) {
            this.nr = nr;
            this.ziel = ziel;
            this.mitte = mitte;
            this.felder = felder;
        }

        public Vec3 oben() {
            return mitte.add(0, ziel, 0);
        }

        /** Abstand eines Felds von der Mitte. */
        public double weit(BlockPos p) {
            return Math.hypot(p.getX() + 0.5 - mitte.x, p.getZ() + 0.5 - mitte.z);
        }

        /** Kann man jetzt und noch eine Weile hier stehen? */
        public boolean traegt() {
            return stand == Stand.STEHT;
        }
    }

    protected final PlanArena a;
    protected final BlockPos o;
    protected final List<Teil> teile = new ArrayList<>();
    protected int t;
    /** Was sie verbindet: Stege, Wurzeln. */
    protected final Set<BlockPos> bruecken = new LinkedHashSet<>();
    private boolean einmal;
    private final List<BlockPos> verdirbt = new ArrayList<>();
    private final int jeTick;
    /** Das Muster eines Sprungfelds dieser Arena, drei mal drei Bloecke. */
    @Nullable private final BlockState[] muster;

    protected Gebilde(ServerLevel l, PlanArena a) {
        this.a = a;
        o = a.ursprung();
        List<Vec3> spitzen = a.plan().punkte().getOrDefault("pfeiler", List.of()), duesen = a.orte("duese");
        Set<BlockPos> alle = new HashSet<>();
        for (int i = 0; i < spitzen.size(); i++) {
            Vec3 s = spitzen.get(i);
            Teil n = new Teil(i, (int) s.y - 1, new Vec3(o.getX() + s.x, o.getY() + 1, o.getZ() + s.z), new HashSet<>(a.zone("pfeiler" + i)));
            alle.addAll(n.felder);
            if (!duesen.isEmpty()) n.feld = feldplatz(n);
            teile.add(n);
        }
        // Der Boden dazwischen verdirbt in Flecken, von innen nach aussen
        for (BlockPos p : a.zone("flur")) if (!alle.contains(p) && Math.floorMod((p.getX() >> 1) * 73 + (p.getZ() >> 1) * 151 + ((p.getX() >> 2) * 31 ^ (p.getZ() >> 2) * 17), 100) < 48) verdirbt.add(p);
        verdirbt.removeIf(p -> duesen.stream().anyMatch(q -> Math.abs(q.x - p.getX() - 0.5) < 2 && Math.abs(q.z - p.getZ() - 0.5) < 2 && Math.abs(q.y - p.getY() - 1) < 1));
        verdirbt.sort(Comparator.comparingDouble(p -> p.distSqr(o)));
        jeTick = verdirbt.size() / 40 + 1;
        if (duesen.isEmpty()) muster = null;
        else {
            muster = new BlockState[9];
            for (int k = 0; k < 9; k++) muster[k] = l.getBlockState(BlockPos.containing(duesen.get(0)).offset(k / 3 - 1, -1, k % 3 - 1));
        }
    }

    /** Von der Mitte weg, denn dort landet man und dort steht der Boss. */
    @Nullable
    private static BlockPos feldplatz(Teil n) {
        BlockPos wahl = null;
        double bester = 0;
        for (BlockPos p : n.felder) {
            double d = n.weit(p);
            int da = 0;
            for (int k = 0; k < 9; k++) if (n.felder.contains(p.offset(k / 3 - 1, 0, k % 3 - 1))) da++;
            double w = da * 2 - Math.abs(d - 2.6) * 3;
            if (d >= 1.95 && (wahl == null || w > bester)) {
                wahl = p;
                bester = w;
            }
        }
        return wahl;
    }

    // ------------------------------------------------------------------ je Arena

    /** Woraus die oberste Lage hier ist. */
    protected abstract BlockState platte(Teil n, BlockPos p);

    /** Was {@code y} Bloecke ueber dem Hallenboden unter der obersten Lage steht, {@code null} = nichts, man kann darunter durch. */
    @Nullable
    protected abstract BlockState stiel(Teil n, BlockPos p, int y);

    /** Ein Teil ist oben angekommen. */
    protected void fertig(ServerLevel l, Teil n) {}

    /** Zum ersten Mal stehen alle: Zeit fuer die Stege dazwischen. */
    protected void alleOben(ServerLevel l) {}

    /** Er geht gleich unter, jeden Tick. */
    protected void warnt(ServerLevel l, Teil n) {}

    /** Er geht unter, jeden Tick. Vorgabe: Er sinkt in den Boden zurueck. @return true = nichts mehr da */
    protected boolean sinkt(ServerLevel l, Teil n) {
        if (n.uhr % TAKT != 0) return false;
        zierWeg(l, n);
        senke(l, n);
        return n.hoch <= 0;
    }

    /** Teile, die stehen, jeden Tick (auch waehrend sie warnen). */
    protected void steht(ServerLevel l, Teil n, boolean kampf) {}

    /** So oft (Ticks) geht einer unter, 0 = nie. */
    public int untergangTakt() {
        return 0;
    }

    /** Geht hier ein Teil unter, statt dass der Boss die ganze mittlere Ebene sperrt? */
    public boolean stattEbene() {
        return false;
    }

    // ------------------------------------------------------------------ Ablauf

    protected void tick(ServerLevel l, boolean kampf) {
        t++;
        BlockState[] neu = a.bodenBloecke();
        for (int i = 0; i < jeTick && !verdirbt.isEmpty(); i++) {
            BlockPos p = verdirbt.remove(0);
            BlockState s = l.getBlockState(p);
            if (s.isCollisionShapeFullBlock(l, p) && !s.hasBlockEntity() && !s.is(Blocks.BARRIER)) l.setBlock(p, neu[l.random.nextInt(neu.length)], STILL);
        }
        for (Teil n : teile) {
            n.uhr++;
            switch (n.stand) {
                case WAECHST -> {
                    if (waechst(l, n)) stelle(n, Stand.STEHT);
                }
                case STEHT -> steht(l, n, kampf);
                case WARNT -> {
                    steht(l, n, kampf);
                    warnt(l, n);
                    if (n.uhr >= n.warnung) stelle(n, kampf ? Stand.SINKT : Stand.STEHT);
                }
                case SINKT -> {
                    if (sinkt(l, n)) {
                        n.hoch = 0;
                        n.zier.clear();
                        stelle(n, Stand.UNTEN);
                    }
                }
                case UNTEN -> {
                    if (kampf && n.uhr >= WEG) stelle(n, Stand.WAECHST);
                }
            }
        }
        if (!einmal && teile.stream().noneMatch(n -> n.stand == Stand.WAECHST)) {
            einmal = true;
            alleOben(l);
        }
    }

    protected static void stelle(Teil n, Stand s) {
        n.stand = s;
        n.uhr = 0;
    }

    /** Ein Block hoeher, mit allen, die darauf stehen. @return true = oben */
    protected boolean waechst(ServerLevel l, Teil n) {
        if (n.uhr % TAKT != 0) return false;
        n.hoch++;
        hebeAlle(l, n.felder, n.hoch);
        for (BlockPos p : n.felder) {
            l.setBlock(p.above(n.hoch), platte(n, p), STILL);
            BlockState s = stiel(n, p, n.hoch - 1);
            if (n.hoch > 1) l.setBlock(p.above(n.hoch - 1), s == null ? Blocks.AIR.defaultBlockState() : s, STILL);
        }
        if (n.hoch % 2 == 0) {
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, platte(n, BlockPos.containing(n.mitte))), n.mitte.x, o.getY() + 1.2, n.mitte.z, 40, 3, 0.2, 3, 0.1);
            l.playSound(null, n.mitte.x, n.mitte.y + n.hoch, n.mitte.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
        }
        if (n.hoch < n.ziel) return false;
        legeFeld(l, n, n.hoch);
        fertig(l, n);
        return true;
    }

    protected void legeFeld(ServerLevel l, Teil n, int hoch) {
        if (n.feld == null || muster == null) return;
        for (int k = 0; k < 9; k++) {
            BlockPos p = n.feld.offset(k / 3 - 1, 0, k % 3 - 1);
            if (n.felder.contains(p) && (k == 4 || n.weit(p) > 1.2)) l.setBlock(p.above(hoch), muster[k], STILL);
        }
    }

    /** Ein Block tiefer. Wer darauf steht, faellt mit. */
    protected void senke(ServerLevel l, Teil n) {
        if (n.hoch <= 0) return;
        for (BlockPos p : n.felder) {
            l.setBlock(p.above(n.hoch), Blocks.AIR.defaultBlockState(), STILL);
            if (n.hoch > 1) l.setBlock(p.above(n.hoch - 1), platte(n, p), STILL);
        }
        n.hoch--;
        for (ServerPlayer p : l.players()) if (n.felder.contains(BlockPos.containing(p.getX(), o.getY(), p.getZ()))) p.fallDistance = 0;
    }

    /** Alles bis zum Hallenboden ist mit einem Schlag weg, nur Truemmer fliegen. */
    protected void zerspringe(ServerLevel l, Teil n, int von) {
        int nr = 0;
        for (BlockPos p : n.felder) for (int y = von; y <= n.hoch; y++) {
            BlockState s = l.getBlockState(p.above(y));
            if (s.isAir()) continue;
            l.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), STILL);
            if (nr++ % 26 == 0) EffektEntity.truemmer(l, Vec3.atCenterOf(p.above(y)), 1, 0.45, s);
        }
        n.hoch = Math.min(n.hoch, von - 1);
    }

    /** Hebt alle auf die oberste Lage, die darauf stehen oder in ihr stecken, etwa ein Boss, der gerade dort landet. */
    protected void hebeAlle(ServerLevel l, Set<BlockPos> f, int bis) {
        AABB k = null;
        for (BlockPos p : f) k = k == null ? new AABB(p) : k.minmax(new AABB(p));
        if (k == null) return;
        double y = o.getY() + bis + 1;
        for (Entity e : l.getEntities((Entity) null, new AABB(k.minX, o.getY() + 0.9, k.minZ, k.maxX, y + 0.1, k.maxZ), Gebilde::faehrtMit)) {
            if (!steht(e, f) || e.getY() >= y - 0.01 || e.getY() < o.getY() + 0.5 || e.getY() < y - 1.6 && stehtDarunter(l, e, y)) continue;
            setze(l, e, e.getX(), y, e.getZ());
        }
    }

    /** Steht er schon frei unter der Platte, etwa neben dem Stiel? Dann bleibt er unten. */
    private boolean stehtDarunter(ServerLevel l, Entity e, double y) {
        return e.getY() < y - 1.6 && e.getY() < o.getY() + 1.2 && e instanceof ServerPlayer && y - 2 > e.getY() + e.getBbHeight();
    }

    protected static boolean faehrtMit(Entity e) {
        return (!e.noPhysics || e instanceof AufgabenBoss) && !(e instanceof EffektEntity) && !e.isSpectator() && !(e instanceof AufgabenBoss u && u.unterwegs());
    }

    /** Auch wer nur mit dem Rand des Koerpers darueber steht, zaehlt, sonst steckt er danach in den Bloecken. */
    protected boolean steht(Entity e, Set<BlockPos> f) {
        AABB b = e.getBoundingBox().deflate(0.05, 0, 0.05);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(b.minX, o.getY(), b.minZ), BlockPos.containing(b.maxX, o.getY(), b.maxZ))) if (f.contains(p)) return true;
        return false;
    }

    protected static void setze(ServerLevel l, Entity e, double x, double y, double z) {
        if (e instanceof ServerPlayer p) p.teleportTo(l, x, y, z, RelativeMovement.ALL, p.getYRot(), p.getXRot());
        else e.setPos(x, y, z);
        e.fallDistance = 0;
    }

    // ------------------------------------------------------------------ Zier

    /** Setzt einen Block dazu, wenn dort Luft ist und er niemandem im Weg waere. */
    protected boolean ziere(ServerLevel l, @Nullable Teil n, BlockPos p, BlockState s, List<Vec3> plaetze) {
        if (!l.getBlockState(p).isAir() || versperrt(plaetze, p) || !l.getEntities((Entity) null, new AABB(p), Gebilde::faehrtMit).isEmpty()) return false;
        l.setBlock(p, s, STILL);
        if (n != null) n.zier.add(p.immutable());
        return true;
    }

    protected void zierWeg(ServerLevel l, Teil n) {
        for (BlockPos p : n.zier) l.setBlock(p, Blocks.AIR.defaultBlockState(), STILL);
        n.zier.clear();
    }

    /** Laege ein Block hier jemandem im Weg, der an einer dieser Stellen steht oder von dort geworfen wird? */
    protected static boolean versperrt(List<Vec3> plaetze, BlockPos p) {
        for (Vec3 q : plaetze) if (p.getY() > q.y - 0.5 && p.getY() < q.y + 4 && Math.abs(q.x - p.getX() - 0.5) < 1.6 && Math.abs(q.z - p.getZ() - 0.5) < 1.6) return true;
        return false;
    }

    /**
     * Ein Steg von einer Stelle zur anderen, mit leichtem Bogen, nur dort, wo Luft ist und man darueber gehen kann.
     * @return seine Bloecke
     */
    protected List<BlockPos> steg(ServerLevel l, Vec3 von, Vec3 nach, double halb, double bogen, java.util.function.BiFunction<BlockPos, Boolean, BlockState> stoff, List<Vec3> plaetze) {
        List<BlockPos> r = new ArrayList<>();
        Vec3 d = nach.subtract(von).multiply(1, 0, 1);
        double weit = d.length();
        if (weit < 2) return r;
        Vec3 v = d.scale(1 / weit), q = new Vec3(-v.z, 0, v.x);
        // Laeuft er gegen eine Wand, gibt es ihn nicht
        for (double s = 1.5; s <= weit - 1.5; s += 0.5) {
            double k = s / weit;
            BlockPos p = BlockPos.containing(von.x + v.x * s, von.y + (nach.y - von.y) * k + bogen * 4 * k * (1 - k) - 0.6, von.z + v.z * s);
            for (int i = 1; i <= 2; i++) {
                BlockPos u = p.above(i);
                if (teile.stream().noneMatch(n -> n.zier.contains(u)) && !l.getBlockState(u).getCollisionShape(l, u).isEmpty()) return r;
            }
        }
        Set<BlockPos> schon = new HashSet<>();
        for (double s = 0; s <= weit; s += 0.5) {
            double k = s / weit, y = von.y + (nach.y - von.y) * k + bogen * 4 * k * (1 - k);
            for (double w = -halb; w <= halb + 1e-6; w += 0.5) {
                BlockPos p = BlockPos.containing(von.x + v.x * s + q.x * w, y - 0.6, von.z + v.z * s + q.z * w);
                if (!schon.add(p.atY(0))) continue;
                // Finger, Splitter und Blaetter weichen dem Weg
                for (int i = 0; i <= 3; i++) for (Teil n : teile) if (n.zier.remove(p.above(i))) l.setBlock(p.above(i), Blocks.AIR.defaultBlockState(), STILL);
                boolean frei = l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty() && l.getBlockState(p.above(2)).getCollisionShape(l, p.above(2)).isEmpty();
                if (frei && ziere(l, null, p, stoff.apply(p, Math.abs(w) > halb - 0.6), plaetze)) r.add(p);
            }
        }
        return r;
    }

    /** Vom Rand des einen Teils zum Rand des anderen. */
    protected static Vec3 rand(Teil n, Vec3 zu) {
        Vec3 v = zu.subtract(n.oben()).multiply(1, 0, 1).normalize();
        double w = 0;
        while (w < 9 && n.felder.contains(BlockPos.containing(n.mitte.x + v.x * (w + 0.5), n.felder.iterator().next().getY(), n.mitte.z + v.z * (w + 0.5)))) w += 0.5;
        return n.oben().add(v.scale(w));
    }

    /** Verbindet die Teile untereinander und jeden mit dem naechsten festen Platz: So kommt man auch zu Fuss von ihnen weg. */
    protected List<BlockPos> stege(ServerLevel l, double halb, double bogen, java.util.function.BiFunction<BlockPos, Boolean, BlockState> stoff) {
        List<BlockPos> r = new ArrayList<>();
        List<Vec3> plaetze = a.wichtigePlaetze(), fest = new ArrayList<>(a.festeLandung());
        fest.removeIf(q -> q.y < o.getY() + 3.5);
        for (Teil n : teile) {
            for (Teil m : teile) if (m.nr > n.nr) {
                Vec3 von = rand(n, m.oben()), nach = rand(m, n.oben());
                double weit = Math.hypot(nach.x - von.x, nach.z - von.z);
                if (weit < 22 && Math.abs(nach.y - von.y) < weit * 0.85) r.addAll(steg(l, von, nach, halb, bogen, stoff, plaetze));
            }
            fest.stream().filter(q -> {
                double w = Math.hypot(q.x - n.mitte.x, q.z - n.mitte.z);
                return w > 7 && w < 20 && Math.abs(q.y - n.oben().y) < (w - 5) * 0.8;
            }).min(Comparator.comparingDouble(q -> q.distanceTo(n.oben()))).ifPresent(q -> r.addAll(steg(l, rand(n, q), q, halb, bogen, stoff, plaetze)));
        }
        return r;
    }

    // ------------------------------------------------------------------ Auskunft

    /** Mitten der Teile, auf denen man stehen kann. Solange sie aufsteigen, zaehlen sie schon. */
    public List<Vec3> spitzen() {
        List<Vec3> r = new ArrayList<>();
        for (Teil n : teile) if (n.traegt() || t < 200 && n.stand == Stand.WAECHST) r.add(n.oben());
        return r;
    }

    /** Sprungfelder auf den Teilen: Sie wirken auch noch, wenn der Teil gleich untergeht. */
    public List<Vec3> felderOben() {
        List<Vec3> r = new ArrayList<>();
        for (Teil n : teile) if (n.feld != null && (n.stand == Stand.STEHT || n.stand == Stand.WARNT)) r.add(Vec3.atBottomCenterOf(n.feld.above(n.ziel + 1)));
        return r;
    }

    /** Dieselbe Stelle, oder die Spitze des Teils, in oder unter dem sie jetzt laege. */
    public Vec3 heben(Vec3 q) {
        if (q.y < o.getY() - 0.5) return q;
        BlockPos u = BlockPos.containing(q.x, o.getY(), q.z);
        for (Teil n : teile) if (q.y < n.oben().y && n.felder.contains(u)) return new Vec3(q.x, n.oben().y, q.z);
        return q;
    }

    /** Liegt diese Stelle auf einem Teil, der gleich untergeht? */
    public boolean gehtUnter(Vec3 q) {
        BlockPos u = BlockPos.containing(q.x, o.getY(), q.z);
        for (Teil n : teile) if ((n.stand == Stand.WARNT || n.stand == Stand.SINKT) && Math.abs(q.y - n.oben().y) < 3 && n.felder.contains(u)) return true;
        return false;
    }

    /** Liegen beide Stellen auf demselben Teil? Ein Feld, das nur dorthin wirft, fuehrt nirgendwohin. */
    public boolean gleicher(Vec3 p, Vec3 q) {
        BlockPos u = BlockPos.containing(p.x, o.getY(), p.z), v = BlockPos.containing(q.x, o.getY(), q.z);
        for (Teil n : teile) if (Math.abs(p.y - n.oben().y) < 1 && Math.abs(q.y - n.oben().y) < 1 && n.felder.contains(u) && n.felder.contains(v)) return true;
        return false;
    }

    /** Liegt diese Stelle auf einem der Teile? */
    public boolean darauf(Vec3 q) {
        BlockPos u = BlockPos.containing(q.x, o.getY(), q.z);
        for (Teil n : teile) if (Math.abs(q.y - n.oben().y) < 2.5 && n.felder.contains(u)) return true;
        return false;
    }

    /** Gehoert dieser Block zu einem der Teile? */
    public boolean gehoert(BlockPos p) {
        if (bruecken.contains(p)) return true;
        for (Teil n : teile) if (n.zier.contains(p) || p.getY() > o.getY() && p.getY() <= o.getY() + n.hoch && n.felder.contains(p.atY(o.getY()))) return true;
        return false;
    }

    /**
     * Der Teil, auf dem die meisten Spieler stehen, geht nach {@code warnung} Ticks unter; steht niemand auf einem, irgendeiner.
     * @param boss dort steht er oder will er hin: Dieser Teil bleibt
     * @return die Mitte des Teils, {@code null} = es bleiben zu wenige
     */
    @Nullable
    public Vec3 untergang(ServerLevel l, List<ServerPlayer> alle, List<Vec3> boss, int warnung) {
        List<Teil> da = new ArrayList<>(teile);
        da.removeIf(n -> !n.traegt());
        if (da.size() < Math.max(2, teile.size() - 1)) return null;
        da.removeIf(n -> boss.stream().anyMatch(b -> Math.hypot(b.x - n.mitte.x, b.z - n.mitte.z) < 7));
        Teil wahl = null;
        double bester = -1;
        for (Teil n : da) {
            double w = l.random.nextDouble();
            for (ServerPlayer p : alle) if (steht(p, n.felder) && Math.abs(p.getY() - n.oben().y) < 4) w += 2;
            if (w > bester) {
                bester = w;
                wahl = n;
            }
        }
        if (wahl == null) return null;
        wahl.warnung = warnung;
        stelle(wahl, Stand.WARNT);
        return wahl.oben();
    }
}
