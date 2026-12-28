package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.arena.ArenaPlan;
import de.fantasyserver.kataklysmen.arena.PlanArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Der Tempel der erloschenen Sonne (Abschnitt 17.5, Aufbau in gen/arena_lichtschlinger.py): offener Stufentempel von der Grube
 * bis zum Gipfel mit dem angebissenen Sonnenring. Die Altaere (auf Leitsteinen) stehen auf vier Ebenen, der Boss taucht an den
 * Orten {@code schatten} auf und haengt unter dem Balken ueber der Grube ({@code decke}). Alles Licht der Kulisse kann ausgehen
 * und wieder angehen. Whitelist: Lichtquellen (Fackeln, Laternen, Tag {@code arena_whitelist/lichtschlinger}).
 */
public class LichtschlingerArena extends PlanArena {
    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** So hell bleiben die unsichtbaren Lichtbloecke, wenn er das Licht dort gefressen hat. */
    private static final int REST = 3;
    /** Die Halle reicht von der Grube bis ueber den Gipfel (Bloecke ueber dem Ursprung). */
    static final int UNTEN = -6, OBEN = 28;

    private final Set<BlockPos> halle = new HashSet<>();
    private final Map<BlockPos, Integer> hell = new HashMap<>();
    private double weite;

    public LichtschlingerArena() {
        this(ArenaPlan.von("lichtschlinger"));
    }

    public LichtschlingerArena(ArenaPlan plan) {
        super(plan);
        for (BlockPos p : plan.zonen().getOrDefault("halle", List.of())) {
            halle.add(p.atY(0));
            weite = Math.max(weite, Math.hypot(p.getX(), p.getZ()));
        }
    }

    /** Kleiner ebener Platz fuer die GameTests: Altaere auf 0,6 r, vier Stellen zum Auftauchen, ein gedachter Balken in 14 Bloecken Hoehe. */
    public static LichtschlingerArena klein(int r) {
        ArenaPlan p = ArenaPlan.leer();
        List<BlockPos> boden = new ArrayList<>();
        for (int x = -r - 1; x <= r + 1; x++) for (int z = -r - 1; z <= r + 1; z++) if (x * x + z * z <= (r + 1) * (r + 1)) boden.add(new BlockPos(x, 0, z));
        p.zonen().put("halle", boden);
        p.punkte().put("start", List.of(ort(0, 1, -r + 4)));
        for (String n : List.of("mitte", "auftritt", "kern", "gipfel")) p.punkte().put(n, List.of(ort(0, 1, 0)));
        p.punkte().put("schatten", List.of(ort(0, 1, 0), ort(0, 1, -4), ort(4, 1, 0), ort(-4, 1, 0)));
        p.punkte().put("decke", List.of(ort(0, 14, 0)));
        List<Vec3> altar = new ArrayList<>(), frass = new ArrayList<>();
        int n = KataklysmenConfig.ALTAR_ANZAHL.get();
        for (int i = 0; i < n; i++) {
            double w = Math.PI / 4 + Math.PI * 2 * i / n;
            altar.add(ort((int) Math.round(Math.cos(w) * r * 0.6), 1, (int) Math.round(Math.sin(w) * r * 0.6)));
            frass.add(ort((int) Math.round(Math.cos(w) * r * 0.2), 1, (int) Math.round(Math.sin(w) * r * 0.2)));
        }
        p.punkte().put("altar", altar);
        p.punkte().put("frass", frass);
        return new LichtschlingerArena(p);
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
        for (BlockPos p : zone("halle")) arena.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
        for (Vec3 a : altaere()) arena.setBlock(BlockPos.containing(a).below(), Blocks.LODESTONE.defaultBlockState(), 2);
        ArenaLayout.gong(arena, spawn(o));
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        super.vorlageGebaut(arena, o);
        hell.clear();
    }

    /** Stellen der Altaere, verteilt auf mehrere Ebenen: so viele wie eingestellt, hoechstens so viele, wie es gibt. */
    public List<Vec3> altaere() {
        List<Vec3> alle = orte("altar");
        return alle.subList(0, Math.min(alle.size(), KataklysmenConfig.ALTAR_ANZAHL.get()));
    }

    /** Hier steht der Boss, wenn er am Altar mit dieser Nummer saugt. */
    public Vec3 frassOrt(int altar) {
        return orte("frass").get(altar);
    }

    /** Liegt die Stelle in der Halle (fuer den Lichtfrass, der nur hier Bloecke abbaut)? */
    public boolean inHalle(BlockPos p) {
        int y = p.getY() - o.getY();
        return y >= UNTEN && y <= OBEN && halle.contains(new BlockPos(p.getX() - o.getX(), 0, p.getZ() - o.getZ()));
    }

    /** So weit reicht die Halle von der Mitte aus. */
    public double weite() {
        return weite;
    }

    // ------------------------------------------------------------------ Licht der Kulisse

    /** Kerzen, Kupferlampen und Lichtbloecke, die mindestens {@code von} und weniger als {@code bis} Bloecke entfernt sind, gehen an oder aus. @return ihre Zahl */
    public int lampen(ServerLevel l, Vec3 mitte, double von, double bis, boolean an) {
        int n = 0;
        for (String name : new String[]{"lampe", "licht"}) for (Vec3 v : orte(name)) {
            double d = v.distanceTo(mitte);
            if (d < von || d >= bis) continue;
            BlockPos p = BlockPos.containing(v);
            BlockState s = l.getBlockState(p), neu = s;
            if (s.is(Blocks.LIGHT)) {
                int stufe = hell.computeIfAbsent(p, k -> s.getValue(LightBlock.LEVEL));
                neu = s.setValue(LightBlock.LEVEL, an ? stufe : Math.min(stufe, REST));
            } else if (s.hasProperty(BlockStateProperties.LIT)) neu = s.setValue(BlockStateProperties.LIT, an);
            if (neu == s) continue;
            l.setBlock(p, neu, STILL);
            if (!s.is(Blocks.LIGHT)) l.sendParticles(an ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, v.x, p.getY() + 0.7, v.z, 3, 0.15, 0.15, 0.15, 0.01);
            n++;
        }
        return n;
    }

    /** Ein leuchtender Block des Sonnenrings verglimmt. */
    public void verglimmen(ServerLevel l, Vec3 ort) {
        l.setBlock(BlockPos.containing(ort), Blocks.BLACK_CONCRETE.defaultBlockState(), STILL);
    }

    // ------------------------------------------------------------------ Lichtschaechte

    @Override
    protected ParticleOptions aufwindPartikel() {
        return ParticleTypes.END_ROD;
    }

    @Override
    protected BlockState[] pfeilerBloecke() {
        return new BlockState[]{Blocks.DEEPSLATE.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Blocks.SCULK.defaultBlockState()};
    }

    @Override
    protected BlockState[] bodenBloecke() {
        return new BlockState[]{Blocks.SCULK.defaultBlockState(), Blocks.SCULK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState()};
    }

    @Override
    protected String bossOrte() {
        return "schatten";
    }

    @Override
    protected SoundEvent aufwindTon() {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }
}
