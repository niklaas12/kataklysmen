package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.boss.EffektEntity;
import org.jetbrains.annotations.Nullable;
import java.util.Set;
import java.util.HashSet;
import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.Gebilde;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Riesengiesserei des Aschenschmieds (Abschnitt 17.2, Aufbau in gen/arena_glutfuerst.py): Hallenboden aus Platten, die ein
 * Lavaschub ueberflutet, darueber Barrenstapel, Ladebuehnen, Amboss, Laufstege, Tuerme und die Kranbahn mit der Giesspfanne. Die Regel ist einfach zu sehen: Auf
 * Bodenhoehe brennt es, alles darueber ist sicher. Whitelist: Eis und Wasser (Tag arena_whitelist/glutfuerst).
 */
public class GlutfuerstArena extends PlanArena {
    public static final BlockState BODEN = Blocks.SMOOTH_BASALT.defaultBlockState();
    /** Boden, den ein Lavaschub verwandelt. Alles andere (Obsidian und Eis der Spieler) bleibt. */
    public static final TagKey<Block> LAVABODEN = TagKey.create(Registries.BLOCK, Kataklysmen.id("lavaboden"));

    /** Der Boden, wie er vor dem Lavaschub aussah. */
    private final Map<BlockPos, BlockState> vorher = new HashMap<>();

    public GlutfuerstArena() {
        this(ArenaPlan.von("glutfuerst"));
    }

    public GlutfuerstArena(ArenaPlan plan) {
        super(plan);
    }

    /** Kleine Halle fuer die GameTests: Boden in vier Platten, ein Turm (+4) im Osten. */
    public static GlutfuerstArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        for (int i = 0; i < 4; i++) {
            List<BlockPos> z = new ArrayList<>();
            for (int x = -r; x <= r; x++) for (int zz = -r; zz <= r; zz++) if ((x < 0) == (i < 2) && (zz < 0) == (i % 2 == 0)) z.add(new BlockPos(x, 0, zz));
            p.zonen().put("platte" + i, z);
        }
        p.punkte().put("start", List.of(new Vec3(0.5, 1, -r + 1.5)));
        p.punkte().put("mitte", List.of(new Vec3(0.5, 1, 0.5)));
        p.punkte().put("boden", List.of(new Vec3(0.5, 1, 0.5), new Vec3(-r / 2 + 0.5, 1, 0.5)));
        p.punkte().put("turm", List.of(new Vec3(r - 0.5, 5, 0.5)));
        p.punkte().put("amboss", List.of(new Vec3(0.5, 1, r - 2.5)));
        return new GlutfuerstArena(p);
    }

    public void planen(BlockPos o) {
        this.o = o;
    }

    /** Zahl der Platten. */
    public int platten() {
        return (int) plan.zonen().keySet().stream().filter(s -> s.startsWith("platte")).count();
    }

    public List<BlockPos> platte(int i) {
        return zone(plan.zonen().keySet().stream().filter(s -> s.startsWith("platte")).skip(i).findFirst().orElse(""));
    }

    public List<BlockPos> alles() {
        List<BlockPos> out = new ArrayList<>();
        for (String s : plan.zonen().keySet()) if (s.startsWith("platte")) out.addAll(zone(s));
        return out;
    }

    /** Bodenzellen um eine Stelle. */
    public List<BlockPos> umkreis(Vec3 m, double r) {
        return alles().stream().filter(p -> Math.hypot(p.getX() + 0.5 - m.x, p.getZ() + 0.5 - m.z) <= r).toList();
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        this.o = o;
        for (BlockPos p : alles()) arena.setBlock(p, BODEN, 2);
        for (Vec3 t : orte("turm"))
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) arena.setBlock(BlockPos.containing(t).offset(x, -1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.CAMPFIRE_COSY_SMOKE;
    }

    @Override
    protected Gebilde gebilde(ServerLevel l) {
        return new Schollen(l, this);
    }

    @Override
    protected BlockState[] bodenBloecke() {
        return new BlockState[]{Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.SMOOTH_BASALT.defaultBlockState()};
    }

    @Override
    protected String bossOrte() {
        return "turm";
    }

    /** Er steht auf dem Boden, auf den Tuermen und spaeter auf den Schollen. */
    @Override
    public List<Vec3> bossPlaetze() {
        List<Vec3> l = super.bossPlaetze();
        l.addAll(orte("boden"));
        return l;
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.FIRE_EXTINGUISH;
    }

    // ------------------------------------------------------------------ Lavaschub

    /** Setzt die Zellen, die noch Boden sind, auf Lava. Obsidian und Plattformen der Spieler bleiben. */
    public int zuLava(ServerLevel l, List<BlockPos> zellen) {
        int n = 0;
        for (BlockPos p : zellen) {
            BlockState s = l.getBlockState(p);
            if (!s.is(LAVABODEN)) continue;
            vorher.put(p.immutable(), s);
            l.setBlock(p, Blocks.LAVA.defaultBlockState(), 3);
            n++;
        }
        return n;
    }

    /** Lava weicht zurueck: Zellen, die noch Lava sind, sehen wieder aus wie vorher. */
    public void zurueck(ServerLevel l, List<BlockPos> zellen) {
        for (BlockPos p : zellen) if (!versunken.contains(p) && l.getFluidState(p).is(net.minecraft.tags.FluidTags.LAVA)) l.setBlock(p, vorher.getOrDefault(p, BODEN), 3);
    }

    // ------------------------------------------------------------------ Zerfall: Platten versinken fuer immer

    private static final int HALLENPLATTEN = 18;
    private final Set<BlockPos> versunken = new HashSet<>();
    @Nullable private List<Integer> bruechig;

    /** Platten, die noch versinken koennen: keine mit Sprungfeld, Eingang oder Platz fuer eine der ersten Schollen. Barren, Saeulen und Roste bleiben als Inseln stehen. */
    public List<Integer> bruechig() {
        if (bruechig == null) {
            bruechig = new ArrayList<>();
            List<BlockPos> bleibt = new ArrayList<>();
            for (String s : List.of("start", "duese")) for (Vec3 q : plan.punkte().getOrDefault(s, List.of())) if (q.y < 3) bleibt.add(BlockPos.containing(q).atY(0).offset(o));
            // Die uebrigen Schollen tauchen notfalls aus der Lava auf
            for (int i = 0; i < 3; i++) bleibt.addAll(zone("pfeiler" + i));
            for (int i = 0; i < HALLENPLATTEN; i++) {
                List<BlockPos> z = zone("platte" + i);
                if (!z.isEmpty() && z.stream().noneMatch(p -> bleibt.stream().anyMatch(q -> p.distSqr(q) < 9))) bruechig.add(i);
            }
        }
        return bruechig;
    }

    /** Der Kasten um eine Platte, wie in {@link ArenaPlan#kaesten}. */
    public int[] kasten(int platte) {
        int[] k = {99, 0, 99, -99, 0, -99};
        for (BlockPos p : plan.zonen().get("platte" + platte)) {
            k[0] = Math.min(k[0], p.getX());
            k[2] = Math.min(k[2], p.getZ());
            k[3] = Math.max(k[3], p.getX());
            k[5] = Math.max(k[5], p.getZ());
        }
        return k;
    }

    /** Diese Platte zerbricht und versinkt in der Lava. @return Zahl der Felder */
    public int versinke(ServerLevel l, int platte) {
        bruechig().remove((Integer) platte);
        int n = 0;
        for (BlockPos p : zone("platte" + platte)) {
            BlockState s = l.getBlockState(p);
            boolean lava = l.getFluidState(p).is(net.minecraft.tags.FluidTags.LAVA);
            if (!lava && !s.is(LAVABODEN)) continue;
            versunken.add(p.immutable());
            l.setBlock(p, Blocks.LAVA.defaultBlockState(), 3);
            if (n++ % 6 == 0) EffektEntity.truemmer(l, Vec3.atCenterOf(p).add(0, 0.6, 0), 1, 0.45, lava ? BODEN : s);
        }
        return n;
    }

    // ------------------------------------------------------------------ Phase 3: Die Lava steigt

    /** Bis zu dieser Schicht steht die Halle unter Lava; wer auf vier oder hoeher steht, ist im Trockenen. */
    private static final int FLUT_HOCH = 2;
    public static final double TROCKEN = FLUT_HOCH + 1.5;
    private static final int FLUT_WARTEN = 70, FLUT_JE_SCHICHT = 55, FLUT_WEIT = 46;
    static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final BlockState[] KRUSTE = {Blocks.BASALT.defaultBlockState(), Blocks.SMOOTH_BASALT.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.SMOOTH_BASALT.defaultBlockState()};

    private final List<BlockPos> flut = new ArrayList<>();
    private final java.util.ArrayDeque<BlockPos> front = new java.util.ArrayDeque<>();
    private final Set<BlockPos> gesehen = new HashSet<>();
    private int flutTick = -1, schicht = 1, jeTick;
    private boolean erstarrt;

    @Override
    public void umbau(ServerLevel l, int phase) {
        if (phase == 3 && flutTick < 0) flutTick = 0;
    }

    /** Steht der Hallenboden unter Lava (oder gleich)? Dann gibt es unten keinen Platz und kein Sprungfeld mehr. */
    public boolean geflutet() {
        return flutTick >= 0;
    }

    @Override
    public boolean bautUm() {
        return super.bautUm() || geflutet() && schicht <= FLUT_HOCH;
    }

    @Override
    public void tick(ServerLevel l, de.fantasyserver.kataklysmen.boss.BossFight f) {
        super.tick(l, f);
        if (geflutet() && !erstarrt) {
            if (f.istBesiegt()) erstarre(l);
            else steige(l);
        }
    }

    /** Steht die Lava schon auf ihrer ganzen Hoehe? Vorher treibt nichts. */
    boolean flutSteht() {
        return geflutet() && schicht > FLUT_HOCH;
    }

    /** Hier ist jetzt auch Lava: Nach dem Sieg erstarrt sie mit. */
    void lava(ServerLevel l, BlockPos p) {
        l.setBlock(p, erstarrt ? KRUSTE[l.random.nextInt(KRUSTE.length)] : Blocks.LAVA.defaultBlockState(), STILL);
        if (!erstarrt) flut.add(p.immutable());
    }

    /** Von der Mitte der Halle aus, Schicht fuer Schicht: Jede Welle fuellt, was in der Halle zusammenhaengt. */
    private void steige(ServerLevel l) {
        if (++flutTick < FLUT_WARTEN || schicht > FLUT_HOCH) return;
        if (front.isEmpty() && gesehen.isEmpty()) {
            BlockPos ab = null;
            for (BlockPos p : BlockPos.betweenClosed(o.offset(-8, schicht, -8), o.offset(8, schicht, 8))) if (durchlaessig(l, p) && (ab == null || p.distSqr(o) < ab.distSqr(o))) ab = p.immutable();
            if (ab == null) {
                schicht++;
                return;
            }
            front.add(ab);
            gesehen.add(ab);
            jeTick = 4800 / FLUT_JE_SCHICHT;
            l.playSound(null, o, SoundEvents.LAVA_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 8f, 0.5f);
            l.playSound(null, o, SoundEvents.WARDEN_DIG, net.minecraft.sounds.SoundSource.HOSTILE, 6f, 0.5f);
        }
        for (int n = 0; n < jeTick && !front.isEmpty(); n++) {
            BlockPos p = front.poll();
            BlockState s = l.getBlockState(p);
            if (s.is(Blocks.BARRIER)) {
                // Die unsichtbare Wand laeuft durch die Halle: Dort steht die Lava an einem gluehenden Damm, dahinter geht sie weiter
                l.setBlock(p, Blocks.MAGMA_BLOCK.defaultBlockState(), STILL);
            } else if (s.isAir() || s.canBeReplaced()) {
                l.setBlock(p, Blocks.LAVA.defaultBlockState(), STILL);
                flut.add(p);
                if (n % 16 == 0) l.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 2, 0.6, 0.1, 0.6, 0.1);
                if (n % 40 == 0) l.playSound(null, p, SoundEvents.LAVA_POP, net.minecraft.sounds.SoundSource.HOSTILE, 3f, 0.4f + l.random.nextFloat() * 0.3f);
            }
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (Math.abs(q.getX() - o.getX()) <= FLUT_WEIT && Math.abs(q.getZ() - o.getZ()) <= FLUT_WEIT && durchlaessig(l, q) && gesehen.add(q)) front.add(q);
            }
        }
        if (front.isEmpty()) {
            schicht++;
            gesehen.clear();
        }
    }

    private static boolean durchlaessig(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return s.is(Blocks.BARRIER) || s.getCollisionShape(l, p).isEmpty();
    }

    /** Nach dem Sieg erkaltet die Oberflaeche: Ueber die Kruste kommt jeder trocken zum Ausgang. */
    private void erstarre(ServerLevel l) {
        erstarrt = true;
        Set<BlockPos> alle = new HashSet<>(flut);
        for (BlockPos p : flut) {
            // Auch was von selbst weitergeflossen ist
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int i = 1; i <= 4; i++) {
                BlockPos q = p.relative(d, i);
                if (l.getFluidState(q).is(net.minecraft.tags.FluidTags.LAVA)) alle.add(q);
            }
        }
        for (BlockPos p : alle) if (!l.getFluidState(p.above()).is(net.minecraft.tags.FluidTags.LAVA)) l.setBlock(p, KRUSTE[l.random.nextInt(KRUSTE.length)], STILL);
        l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, o.getX(), o.getY() + 4, o.getZ(), 200, 20, 1, 20, 0.02);
        for (int i = 0; i < 4; i++) l.playSound(null, o.offset(i % 2 * 24 - 12, 3, i / 2 * 24 - 12), SoundEvents.LAVA_EXTINGUISH, net.minecraft.sounds.SoundSource.HOSTILE, 5f, 0.5f + i * 0.1f);
    }

    /** Solange unten Lava steht, betritt man die Halle auf der Scholle, die dem Eingang am naechsten ist. Danach fuehrt der Ausgang ueber die Kruste. */
    @Override
    public BlockPos spawn(BlockPos o) {
        BlockPos s = super.spawn(o);
        if (!geflutet()) return s;
        if (erstarrt) return s.above(FLUT_HOCH);
        return orte("pfeiler").stream().map(BlockPos::containing).min(java.util.Comparator.comparingDouble(p -> p.distSqr(s))).orElse(s);
    }

    /** Auf versunkenen Platten und unter der Lava landet und steht niemand mehr. */
    @Override
    public List<Vec3> orte(String name) {
        List<Vec3> r = super.orte(name);
        if (geflutet() && !name.equals("start") && !name.equals("mitte")) r.removeIf(q -> q.y - o.getY() < TROCKEN);
        if (!versunken.isEmpty()) r.removeIf(q -> versunken.contains(BlockPos.containing(q.x, q.y - 0.5, q.z)));
        return r;
    }
}
