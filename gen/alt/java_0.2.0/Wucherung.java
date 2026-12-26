package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Wucherung in der Oberwelt (Abschnitt 9). Kein Wetter (M1), Kolonisten arbeiten normal.
 * <ul>
 * <li>Vorzeichen: Pflanzen in Spielernaehe wachsen auffaellig schnell (zusaetzliche Wachstums-Ticks).</li>
 * <li>Pollen steigen ueberall in der Oberwelt ausser im Kolonie-Gebiet und solange kein Raeucherduft wirkt;
 * Niesen und Atemnot im Wald ({@link Pollen}).</li>
 * <li>Ranken und Dornen ({@link RankeEntity}) entstehen in Spielernaehe, nie im Kolonie-Gebiet plus Puffer.</li>
 * <li>Feldfruechte im Kolonie-Gebiet: {@code koloniewachstumWucherung} (Abschnitt 8: Ergebnis DEFAULT, dazu
 * zusaetzliche Wachstums-Ticks). Ausserhalb von Kolonien bleibt es beim normalen Wachstum.</li>
 * </ul>
 */
public final class Wucherung {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Zusaetzliche Wachstums-Ticks, nach dem Tick ausgefuehrt (nicht im CropGrowEvent selbst). */
    private static final List<BlockPos> EXTRA = new ArrayList<>();
    private static boolean extraLaeuft;

    private Wucherung() {}

    public static void init() {
        Debuffs.setCondition(DebuffType.POLLEN, p -> !Pollen.geraeuchert(p));
        Debuffs.setRiseFactor(DebuffType.POLLEN, Pollen::anstiegFaktor);
    }

    public static boolean aktiv(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase == Phase.ACTIVE && d.eventType == EventType.WUCHERUNG;
    }

    static boolean vorzeichen(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase == Phase.WARNING && d.eventType == EventType.WUCHERUNG;
    }

    // ------------------------------------------------------------------ Spieler

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Pollen.sprintSperre(p);
        if (p.tickCount % 20 == 17) sekunde(p);
    }

    public static void sekunde(ServerPlayer p) {
        Pollen.anwenden(p);
        if (!(p.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || p.isSpectator()) return;
        if (vorzeichen(l.getServer())) schnellesWachstum(l, p.blockPosition(), KataklysmenConfig.VORZEICHEN_WACHSTUM.get());
        if (aktiv(l.getServer()) && !p.isCreative() && RANDOM.nextDouble() < KataklysmenConfig.RANKEN_PRO_MINUTE.get() / 60.0) rankeSpawnen(l, p);
    }

    /** Vorzeichen: {@code n} zusaetzliche Wachstums-Ticks auf Pflanzen im Umkreis. */
    public static int schnellesWachstum(ServerLevel l, BlockPos um, int n) {
        int r = KataklysmenConfig.VORZEICHEN_RADIUS.get(), getroffen = 0;
        for (int i = 0; i < n; i++) {
            int x = um.getX() + RANDOM.nextInt(2 * r + 1) - r, z = um.getZ() + RANDOM.nextInt(2 * r + 1) - r;
            for (int dy = -3; dy <= 3; dy++) {
                BlockPos pos = new BlockPos(x, um.getY() + dy, z);
                if (!l.isLoaded(pos)) break;
                BlockState s = l.getBlockState(pos);
                if (s.getBlock() instanceof BonemealableBlock && s.isRandomlyTicking()) {
                    s.randomTick(l, pos, l.random);
                    getroffen++;
                    break;
                }
            }
        }
        return getroffen;
    }

    /** Eine Ranke oder Dornenranke in Spielernaehe, ausserhalb von Kolonien, an Land. */
    public static RankeEntity rankeSpawnen(ServerLevel l, ServerPlayer p) {
        int max = KataklysmenConfig.RANKEN_MAX_PRO_SPIELER.get();
        if (max <= 0 || l.getEntitiesOfClass(RankeEntity.class, p.getBoundingBox().inflate(32), r -> r.besitzer() == null).size() >= max) return null;
        int min = KataklysmenConfig.RANKEN_ABSTAND_MIN.get(), weit = Math.max(min + 1, KataklysmenConfig.RANKEN_ABSTAND_MAX.get());
        for (int versuch = 0; versuch < 6; versuch++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, d = min + RANDOM.nextDouble() * (weit - min);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            BlockPos pos = rankenOrt(l, x, z, p.getBlockY());
            if (pos == null) continue;
            EntityType<RankeEntity> art = RANDOM.nextBoolean() ? ModRegistry.RANKE.get() : ModRegistry.DORNEN.get();
            return RankeEntity.erzeuge(l, art, Vec3.atBottomCenterOf(pos), null, KataklysmenConfig.RANKEN_LEBEN.get());
        }
        return null;
    }

    /** Boden fuer eine Ranke: fester Block, darueber frei, kein Wasser, nicht im Kolonie-Gebiet plus Puffer. */
    static BlockPos rankenOrt(ServerLevel l, int x, int z, int nahY) {
        if (!l.isLoaded(new BlockPos(x, nahY, z))) return null;
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - nahY) > 8) return null;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState unten = l.getBlockState(pos.below());
        if (!unten.isFaceSturdy(l, pos.below(), net.minecraft.core.Direction.UP) || !l.getFluidState(pos).isEmpty()
                || !l.getBlockState(pos).canBeReplaced() || !l.getBlockState(pos.above()).canBeReplaced()) return null;
        if (Colonies.isProtected(l, pos)) return null;
        return pos;
    }

    // ------------------------------------------------------------------ Feldfruechte (Abschnitt 8)

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCropGrow(CropGrowEvent.Pre e) {
        if (extraLaeuft || !(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || !aktiv(l.getServer())) return;
        if (!Colonies.inColony(l, e.getPos())) return;
        e.setResult(CropGrowEvent.Pre.Result.DEFAULT);
        int n = extraTicks(KataklysmenConfig.KOLONIEWACHSTUM_WUCHERUNG.get(), l.random);
        for (int i = 0; i < n; i++) EXTRA.add(e.getPos().immutable());
    }

    /** Zusaetzliche Wachstums-Ticks fuer den Faktor (1,25 = im Mittel 0,25 zusaetzliche je Tick). */
    public static int extraTicks(double faktor, RandomSource r) {
        double extra = Math.max(0.0, faktor - 1.0);
        int n = (int) Math.floor(extra);
        if (r.nextDouble() < extra - n) n++;
        return n;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (EXTRA.isEmpty() || !(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD) return;
        List<BlockPos> jetzt = List.copyOf(EXTRA);
        EXTRA.clear();
        extraLaeuft = true;
        try {
            for (BlockPos pos : jetzt) {
                if (!l.isLoaded(pos)) continue;
                BlockState s = l.getBlockState(pos);
                if (s.isRandomlyTicking()) s.randomTick(l, pos, l.random);
            }
        } finally {
            extraLaeuft = false;
        }
    }
}
