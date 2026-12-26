package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Ewige Nacht in der Oberwelt (Abschnitt 9). Nur optisch: Die echte Tageszeit laeuft weiter, kein Wetter, Kolonisten
 * arbeiten normal. Der Kalender wird nicht festgehalten (EventType).
 * <ul>
 * <li>Debuff Schlaflos (steigt ueberall ausser im Kolonie-Gebiet, Framework): Schlafen ist im Event nicht moeglich
 * (der Spawnpunkt wird trotzdem gesetzt), jede Heilung sinkt je Stufe um {@code schlaflosHeilung}. Sichtweite und
 * Schatten am Bildschirmrand macht der Client.</li>
 * <li>Eigener Spawner: Monster aus der Spawnliste des Bioms um Spieler herum, auch bei Licht (seltener), nie im
 * Kolonie-Gebiet plus Puffer. Sie brennen nicht in der echten Sonne.</li>
 * <li>Tageslichtschaden unterdruecken: Origins aus {@code tageslichtOrigins} bekommen unter freiem Himmel keinen
 * {@code in_fire}/{@code on_fire}-Schaden, ihr Feuer wird jeden Tick geloescht, ausser sie stehen in Feuer oder Lava.</li>
 * </ul>
 */
public final class EwigeNacht {
    /** Entity-Tag der Mobs aus dem eigenen Spawner. */
    public static final String MOB_TAG = "kataklysmen_nachtmob";
    private static final RandomSource RANDOM = RandomSource.create();
    /** Nur fuer GameTests (ohne NeoOrigins): ersetzt die Origin-Abfrage fuer den Tageslichtschaden. */
    @Nullable public static Predicate<ServerPlayer> tageslichtTest;

    private EwigeNacht() {}

    public static void init() {
        // Schlaflos steigt ueberall in der Oberwelt (ausser im Kolonie-Gebiet, das regelt das Framework).
        Debuffs.setCondition(DebuffType.SCHLAFLOS, p -> true);
        Debuffs.setRiseFactor(DebuffType.SCHLAFLOS, p -> de.fantasyserver.kataklysmen.item.Talisman.traegt(p, de.fantasyserver.kataklysmen.ModRegistry.TRAUMFAENGER.get())
                ? KataklysmenConfig.TRAUMFAENGER_FAKTOR.get() : 1.0);
    }

    public static boolean aktiv(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase == Phase.ACTIVE && d.eventType == EventType.EWIGE_NACHT;
    }

    // ------------------------------------------------------------------ Schlaflos

    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent e) {
        ServerPlayer p = e.getEntity();
        // Vanilla-Probleme (Monster, zu weit, versperrt) bleiben. Nur "nicht jetzt" (echter Tag) wird zur Nacht-Meldung,
        // denn in der Ewigen Nacht sieht es nach Nacht aus.
        Player.BedSleepingProblem alt = e.getProblem();
        if ((alt != null && alt != Player.BedSleepingProblem.NOT_POSSIBLE_NOW) || p.level().dimension() != Level.OVERWORLD || !aktiv(p.server)) return;
        // Wie Vanilla am Tag: Der Spawnpunkt wird gesetzt (NeoForge setzt ihn schon vor dem Ereignis, ausser bei
        // Betten ohne Ausrichtung), geschlafen wird nicht.
        p.setRespawnPosition(p.level().dimension(), e.getPos(), p.getYRot(), false, true);
        e.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        p.displayClientMessage(Component.translatable("kataklysmen.nacht.kein_schlaf").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    /** Darf der Spieler gerade schlafen? (Fuer Tests und Anzeige.) */
    public static boolean schlafGesperrt(ServerPlayer p) {
        return p.level().dimension() == Level.OVERWORLD && aktiv(p.server);
    }

    /** Faktor auf jede Heilung: 1 - schlaflosHeilung x Stufe. */
    public static float heilFaktor(ServerPlayer p) {
        int st = Debuffs.stage(p, DebuffType.SCHLAFLOS);
        return Math.max(0f, 1f - KataklysmenConfig.SCHLAFLOS_HEILUNG.get().floatValue() * st);
    }

    /** Vor den Aufgaben des Bosses (LOW): Die Heilung kommt schwaecher an, zaehlt aber weiter fuer Buffen. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHeal(LivingHealEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        float f = heilFaktor(p);
        if (f < 1f) e.setAmount(e.getAmount() * f);
    }

    // ------------------------------------------------------------------ Tageslichtschaden

    public static boolean tageslichtOrigin(ServerPlayer p) {
        if (tageslichtTest != null) return tageslichtTest.test(p);
        return Origins.hat(p, KataklysmenConfig.TAGESLICHT_ORIGINS.get());
    }

    /** In der echten Sonne: Tag, freier Himmel ueber den Augen, nicht in Feuer oder Lava. */
    public static boolean inSonne(Entity e) {
        Level l = e.level();
        if (!l.isDay() || !l.canSeeSky(BlockPos.containing(e.getX(), e.getEyeY(), e.getZ()))) return false;
        if (e.isInLava()) return false;
        return l.getBlockStatesIfLoaded(e.getBoundingBox().deflate(1.0E-3)).noneMatch(s -> s.is(BlockTags.FIRE) || s.is(Blocks.LAVA)
                || (s.is(BlockTags.CAMPFIRES) && s.hasProperty(CampfireBlock.LIT) && s.getValue(CampfireBlock.LIT)));
    }

    /** Wird Tageslichtschaden dieses Wesens gerade unterdrueckt (Spieler mit Origin, Event-Mob)? */
    public static boolean geschuetzt(LivingEntity e) {
        if (e.level().isClientSide || e.level().dimension() != Level.OVERWORLD || e.level().getServer() == null || !aktiv(e.level().getServer())) return false;
        boolean wer = e instanceof ServerPlayer p ? tageslichtOrigin(p) : e.getTags().contains(MOB_TAG);
        return wer && inSonne(e);
    }

    static boolean sonnenSchaden(DamageSource s) {
        return s.is(DamageTypes.IN_FIRE) || s.is(DamageTypes.ON_FIRE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDamage(LivingIncomingDamageEvent e) {
        if (sonnenSchaden(e.getSource()) && geschuetzt(e.getEntity())) e.setCanceled(true);
    }

    /** Fuer das Anzuenden selbst gibt es kein Event: Feuer jeden Tick loeschen. */
    public static void feuerLoeschen(LivingEntity e) {
        if (e.getRemainingFireTicks() > 0 && geschuetzt(e)) e.clearFire();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        feuerLoeschen(p);
        if (p.tickCount % 20 == 11) sekunde(p);
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post e) {
        if (e.getEntity() instanceof Mob m && !m.level().isClientSide && m.getRemainingFireTicks() > 0 && m.getTags().contains(MOB_TAG)) feuerLoeschen(m);
    }

    // ------------------------------------------------------------------ Spawner

    public static void sekunde(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || p.isSpectator() || p.isCreative()) return;
        if (!aktiv(l.getServer())) return;
        if (RANDOM.nextDouble() < KataklysmenConfig.SPAWNER_PRO_MINUTE.get() / 60.0) spawnen(l, p);
    }

    /** Ein Monster aus der Spawnliste des Bioms in Spielernaehe. Bei Licht nur mit spawnerLichtFaktor. */
    @Nullable
    public static Mob spawnen(ServerLevel l, ServerPlayer p) {
        int max = KataklysmenConfig.SPAWNER_MAX_NAHE.get();
        if (max <= 0 || naheMobs(l, p) >= max) return null;
        int min = KataklysmenConfig.SPAWNER_ABSTAND_MIN.get(), weit = Math.max(min + 1, KataklysmenConfig.SPAWNER_ABSTAND_MAX.get());
        for (int versuch = 0; versuch < 6; versuch++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, d = min + RANDOM.nextDouble() * (weit - min);
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!l.isLoaded(new BlockPos(x, p.getBlockY(), z))) continue;
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - p.getBlockY()) > 16) continue;
            BlockPos pos = new BlockPos(x, y, z);
            if (Colonies.isProtected(l, pos)) continue;
            if (l.getBrightness(LightLayer.BLOCK, pos) >= KataklysmenConfig.SPAWNER_LICHT_AB.get()
                    && RANDOM.nextDouble() >= KataklysmenConfig.SPAWNER_LICHT_FAKTOR.get()) return null;
            Mob m = erzeuge(l, pos);
            if (m != null) return m;
        }
        return null;
    }

    public static int naheMobs(ServerLevel l, ServerPlayer p) {
        return l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.isAlive() && m.getTags().contains(MOB_TAG)).size();
    }

    /** Erzeugt ein Monster der Biom-Spawnliste an der Stelle, ohne die Licht-Regel der Monster. */
    @Nullable
    public static Mob erzeuge(ServerLevel l, BlockPos pos) {
        WeightedRandomList<MobSpawnSettings.SpawnerData> liste = l.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER);
        MobSpawnSettings.SpawnerData data = liste.getRandom(RANDOM).orElse(null);
        if (data == null) return null;
        EntityType<?> type = data.type;
        if (type.getCategory() != MobCategory.MONSTER || !SpawnPlacements.isSpawnPositionOk(type, l, pos)) return null;
        if (!l.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) return null;
        if (!(type.create(l) instanceof Mob m)) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANDOM.nextFloat() * 360f, 0f);
        EventHooks.finalizeMobSpawn(m, l, l.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        m.addTag(MOB_TAG);
        l.addFreshEntityWithPassengers(m);
        return m;
    }
}
