package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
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

    // ------------------------------------------------------------------ Springpilze

    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.TOTEM_OF_UNDYING;
    }

    @Override
    protected BlockState[] pfeilerBloecke() {
        return new BlockState[]{Blocks.ROOTED_DIRT.defaultBlockState(), Blocks.MANGROVE_ROOTS.defaultBlockState(), Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState(), Blocks.ROOTED_DIRT.defaultBlockState(), Blocks.PODZOL.defaultBlockState()};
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
