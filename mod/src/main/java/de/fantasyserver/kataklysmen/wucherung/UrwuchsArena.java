package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.Gebilde;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Das verwilderte Palmenhaus (Abschnitt 17.4, Aufbau in gen/arena_urwuchs.py): Halle mit zwei Fluegeln und fuenf Ebenen, vom
 * trockenen Graben bis zu den Inseln in den Kronen. Der Urwuchs taucht nur an Stellen mit lockerer Erde auf (Orte {@code erde}).
 * Springpilze werfen Spieler eine Ebene hoeher. Ab Phase 2 ueberwuchern Dornen einzelne Zonen und welken spaeter wieder.
 */
public class UrwuchsArena extends PlanArena {
    /** Ohne Nachbar-Updates: Die Buesche stehen auch auf Ziegeln und Kupfer. */
    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState KEIM = Blocks.SWEET_BERRY_BUSH.defaultBlockState(), DORNEN = KEIM.setValue(SweetBerryBushBlock.AGE, 1);

    /** Ueberwucherte Zonen: was vorher in jeder Zelle war. */
    private final Map<Integer, Map<BlockPos, BlockState>> bewachsen = new HashMap<>();

    public UrwuchsArena() {
        this(ArenaPlan.von("urwuchs"));
    }

    public UrwuchsArena(ArenaPlan plan) {
        super(plan);
    }

    /** Kleiner ebener Platz fuer die GameTests: sechs Knoten, vier Stellen mit lockerer Erde, vier Dornenzonen in den Ecken. */
    public static UrwuchsArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        List<BlockPos> boden = new ArrayList<>();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) boden.add(new BlockPos(x, 0, z));
        p.zonen().put("boden", boden);
        p.punkte().put("start", List.of(ort(0, 1, -r + 1)));
        p.punkte().put("mitte", List.of(ort(0, 1, 0)));
        p.punkte().put("auftritt", List.of(ort(0, 1, 0)));
        p.punkte().put("erde", List.of(ort(0, 1, 0), ort(0, 1, -4), ort(4, 1, 0), ort(-4, 1, 0)));
        List<Vec3> knoten = new ArrayList<>(), dorn = new ArrayList<>();
        for (int i = 0; i < 6; i++) knoten.add(ort((int) Math.round(Math.cos(i * Math.PI / 3) * (r - 2)), 1, (int) Math.round(Math.sin(i * Math.PI / 3) * (r - 2))));
        p.punkte().put("knoten", knoten);
        for (int i = 0; i < 4; i++) {
            int x = i % 2 == 0 ? r - 1 : 1 - r, z = i < 2 ? r - 1 : 1 - r;
            List<BlockPos> zellen = new ArrayList<>();
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) zellen.add(new BlockPos(x + a, 0, z + b));
            dorn.add(ort(x, 1, z));
            p.zonen().put("dorn" + i, zellen);
        }
        p.punkte().put("dorn", dorn);
        p.punkte().put("duese", List.of(ort(r - 1, 1, 0)));
        return new UrwuchsArena(p);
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
        for (BlockPos p : zone("boden")) arena.setBlock(p, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        super.vorlageGebaut(arena, o);
        bewachsen.clear();
        dornig = false;
    }

    /** Stellen der Wurzelknoten, verteilt auf mehrere Ebenen: so viele wie eingestellt, hoechstens so viele, wie es gibt. */
    public List<Vec3> knoten() {
        List<Vec3> alle = orte("knoten");
        return alle.subList(0, Math.min(alle.size(), KataklysmenConfig.KNOTEN_ANZAHL.get()));
    }

    // ------------------------------------------------------------------ Dornenzonen

    /** Zahl der Zonen, die ueberwuchern koennen. */
    public int zonen() {
        return orte("dorn").size();
    }

    public Vec3 zonenMitte(int i) {
        return orte("dorn").get(i);
    }

    /** Die Zellen der Zone auf Standhoehe. */
    public List<BlockPos> zellen(int i) {
        int y = Mth.floor(zonenMitte(i).y);
        return zone("dorn" + i).stream().map(p -> p.atY(y)).toList();
    }

    /** Keime schiessen aus dem Boden: Sie tun noch nichts und zeigen, wo gleich Dornen stehen. */
    public void keimen(ServerLevel l, int i) {
        Map<BlockPos, BlockState> vorher = new HashMap<>();
        for (BlockPos p : zellen(i)) {
            BlockState s = l.getBlockState(p);
            if (!s.getCollisionShape(l, p).isEmpty() || !s.getFluidState().isEmpty() || !l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP)) continue;
            vorher.put(p, s);
            l.setBlock(p, KEIM, STILL);
        }
        bewachsen.put(i, vorher);
    }

    /** Aus den Keimen werden Dornen. @return ihre Zellen */
    public List<BlockPos> dornen(ServerLevel l, int i) {
        List<BlockPos> z = List.copyOf(bewachsen.getOrDefault(i, Map.of()).keySet());
        for (BlockPos p : z) l.setBlock(p, DORNEN, STILL);
        return z;
    }

    public void welken(ServerLevel l, int i) {
        Map<BlockPos, BlockState> vorher = bewachsen.remove(i);
        if (vorher != null) vorher.forEach((p, s) -> l.setBlock(p, s, STILL));
    }

    /** Steht jemand an dieser Stelle in den Dornen? */
    public boolean inDornen(ServerLevel l, Vec3 p) {
        for (BlockPos q : new BlockPos[]{BlockPos.containing(p.x, p.y + 0.1, p.z), BlockPos.containing(p.x, p.y - 0.6, p.z)}) {
            BlockState s = l.getBlockState(q);
            if (s.is(Blocks.SWEET_BERRY_BUSH) && s.getValue(SweetBerryBushBlock.AGE) > 0) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ Phase 2 und 3: Der Wald holt sich das Palmenhaus

    /** So dicht wachsen Dornen: unten, wo man in Phase 3 nicht bleiben kann, und auf den oberen Ebenen. */
    private static final double DICHT_UNTEN = 0.46, DICHT_OBEN = 0.2;
    private static final int WEIT = 46, TIEF = -4, HOCH = 24;
    private boolean dornig;

    /** Wachsen Dornen auch ausserhalb der Zonen? */
    public boolean dornig() {
        return dornig;
    }

    @Override
    public void umbau(ServerLevel l, int phase) {
        dornig = true;
        List<Vec3> plaetze = wichtigePlaetze();
        double anteil = phase == 3 ? 1 : 0.4;
        int[] nr = {0};
        // Vom Rand her nach innen, in Phase 3 noch lange nach
        durchlaufe(WEIT, 0, phase == 3 ? 190 : 140, p -> -Math.hypot(p.getX(), p.getZ()) + 14 * zufall(p.getX(), 3, p.getZ()), (w, x, z) -> {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int y = TIEF; y <= HOCH; y++) {
                p.setWithOffset(o, x, y, z);
                BlockState s = w.getBlockState(p);
                if (s.isAir() || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.MOSS_CARPET)) {
                    if (fleck(x, y, z) + 0.1 * zufall(x, y, z) < (y < 3 ? DICHT_UNTEN : DICHT_OBEN) * anteil + 0.12 * anteil) dorn(w, p.immutable(), plaetze, nr);
                } else if (fleck(x + 50, y, z + z / 3) < 0.55 * anteil) bewachse(w, p.immutable(), s, plaetze);
            }
        }, () -> {
            if (phase == 3) ranken(l, plaetze);
        });
    }

    private void dorn(ServerLevel l, BlockPos p, List<Vec3> plaetze, int[] nr) {
        BlockPos u = p.below();
        if (!l.getBlockState(u).isFaceSturdy(l, u, Direction.UP) || !l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty() || nah(plaetze, p, 2.6) || gebilde() != null && gebilde().gehoert(u)) return;
        l.setBlock(p, DORNEN, STILL);
        if (nr[0]++ % 25 == 0) {
            l.sendParticles(ParticleTypes.COMPOSTER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.8, 0.3, 0.8, 0.02);
            l.playSound(null, p, SoundEvents.SWEET_BERRY_BUSH_PLACE, net.minecraft.sounds.SoundSource.HOSTILE, 3f, 0.5f);
        }
    }

    /** Moos und Wurzeln ueberziehen Mauern, Kupfer und Boden. Die Form bleibt, nur das Haus verschwindet darunter. */
    private void bewachse(ServerLevel l, BlockPos p, BlockState s, List<Vec3> plaetze) {
        if (!s.isCollisionShapeFullBlock(l, p) || s.hasBlockEntity() || s.is(Blocks.BARRIER) || !s.canOcclude() || s.getLightEmission(l, p) > 0 || nah(sprungfelder(), p.above(), 2.3) || gebilde() != null && gebilde().gehoert(p)) return;
        boolean frei = false;
        for (Direction d : Direction.values()) if (d != Direction.DOWN) frei |= !l.getBlockState(p.relative(d)).canOcclude();
        if (!frei) return;
        // Meist Moos, in Flecken Erde und Wurzeln
        double f = fleck(p.getX() - o.getX() - 70, p.getY(), p.getZ() - o.getZ() + 33);
        l.setBlock(p, (f < 0.66 || l.random.nextInt(4) == 0 ? Blocks.MOSS_BLOCK : f < 0.8 ? Blocks.ROOTED_DIRT : Blocks.MUDDY_MANGROVE_ROOTS).defaultBlockState(), STILL);
    }

    private static boolean nah(List<Vec3> plaetze, BlockPos p, double r) {
        for (Vec3 q : plaetze) if (Math.abs(q.y - p.getY()) < 2.5 && Math.hypot(q.x - p.getX() - 0.5, q.z - p.getZ() - 0.5) < r) return true;
        return false;
    }

    private static final int RANKEN = 9;

    /** Dicke, dornige Ranken brechen aus dem Boden und biegen sich ueber den Kampfplatz, dort, wo niemand landet oder steht. */
    private void ranken(ServerLevel l, List<Vec3> plaetze) {
        java.util.Set<BlockPos> pfeiler = new java.util.HashSet<>();
        for (String s : plan.zonen().keySet()) if (s.startsWith("pfeiler")) for (BlockPos p : plan.zonen().get(s)) pfeiler.add(p.atY(0));
        List<BlockPos> frei = new ArrayList<>(plan.zonen().getOrDefault("flur", List.of()));
        java.util.Collections.shuffle(frei, new java.util.Random(l.random.nextLong()));
        List<BlockPos> fuesse = new ArrayList<>();
        for (BlockPos f : frei) {
            BlockPos p = f.offset(o).atY(o.getY() + 1);
            if (fuesse.size() >= RANKEN || pfeiler.contains(f.atY(0)) || nah(plaetze, p, 3.4) || fuesse.stream().anyMatch(q -> q.distSqr(p) < 100)) continue;
            boolean luft = true;
            for (int i = 1; i < 7; i++) luft &= l.getBlockState(p.above(i)).isAir();
            if (luft) fuesse.add(p);
        }
        for (BlockPos f : fuesse) {
            double w = l.random.nextDouble() * Math.PI * 2;
            int lang = 9 + l.random.nextInt(5);
            // Eine Ranke waechst Glied fuer Glied und neigt sich dabei immer mehr
            int[] glied = {0};
            Vec3[] spitze = {Vec3.atCenterOf(f)};
            durchlaufe(4, l.random.nextInt(20), lang * 4, q -> q.getX() + 4 + (q.getZ() + 4) * 9 < lang ? q.getX() + q.getZ() * 9 : Double.NaN, (lv, x, z) -> {
                double n = glied[0]++ / (double) lang, neigung = 0.25 + 1.5 * n;
                spitze[0] = spitze[0].add(Math.cos(w) * Math.sin(neigung), Math.cos(neigung), Math.sin(w) * Math.sin(neigung));
                BlockPos m = BlockPos.containing(spitze[0]);
                for (int i = 0; i < (n < 0.5 ? 3 : 1); i++) {
                    BlockPos b = i == 0 ? m : i == 1 ? m.offset((int) Math.round(-Math.sin(w)), 0, (int) Math.round(Math.cos(w))) : m.below();
                    ranke(lv, b, plaetze, i == 0 && n > 0.75 ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState() : Blocks.MANGROVE_WOOD.defaultBlockState());
                }
                if (glied[0] % 2 == 0) ranke(lv, m.above(), plaetze, Blocks.AZALEA_LEAVES.defaultBlockState());
                lv.sendParticles(ParticleTypes.CHERRY_LEAVES, spitze[0].x, spitze[0].y, spitze[0].z, 3, 0.5, 0.5, 0.5, 0.02);
                if (glied[0] == 1) lv.playSound(null, f, SoundEvents.MANGROVE_ROOTS_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 4f, 0.4f);
            }, () -> {});
        }
    }

    private void ranke(ServerLevel l, BlockPos p, List<Vec3> plaetze, BlockState s) {
        // Ueber Blueten und Wurzelwegen bleibt Platz zum Gehen
        for (int i = 1; i <= 3; i++) if (gebilde() != null && gebilde().gehoert(p.below(i))) return;
        BlockState da = l.getBlockState(p);
        if (!da.isAir() && !da.is(Blocks.SWEET_BERRY_BUSH) || nah(plaetze, p, 2.2) || !l.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(p), e -> !e.noPhysics).isEmpty()) return;
        l.setBlock(p, s.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT) ? s.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true) : s, STILL);
    }

    // ------------------------------------------------------------------ Springpilze

    @Override
    public boolean verteilt() {
        return true;
    }

    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.TOTEM_OF_UNDYING;
    }

    @Override
    protected Gebilde gebilde(ServerLevel l) {
        return new Blueten(l, this);
    }

    @Override
    protected BlockState[] bodenBloecke() {
        return new BlockState[]{Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState(), Blocks.PODZOL.defaultBlockState(), Blocks.ROOTED_DIRT.defaultBlockState()};
    }

    @Override
    protected String bossOrte() {
        return "erde";
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.SLIME_JUMP;
    }
}
